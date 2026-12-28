package harvestfestival.tools;

import harvestfestival.player.PlayerTracking;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/** Multi-hit tree felling for Harvest Festival axes only (works on vanilla and mature HF fruit trees). */
public final class TreeTasks {
    public static final int LOGS_PER_TICK = 4;
    public static final int MAX_LOGS = 512;

    private static final Direction[] HORIZONTAL = {
            Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST
    };
    private static final ThreadLocal<Boolean> FELLING = ThreadLocal.withInitial(() -> false);
    private static final Map<ServerLevel, List<ActiveChop>> ACTIVE = new WeakHashMap<>();

    private TreeTasks() {}

    public static boolean isFelling() {
        return FELLING.get();
    }

    public static boolean findTree(ServerLevel level, BlockPos origin) {
        return findTree(
                origin,
                pos -> level.hasChunkAt(pos) && level.getBlockState(pos).is(BlockTags.LOGS),
                pos -> level.hasChunkAt(pos) && level.getBlockState(pos).is(BlockTags.LEAVES));
    }

    public static boolean findTree(BlockPos origin, Predicate<BlockPos> isLog, Predicate<BlockPos> isLeaf) {
        if (!isLog.test(origin)) {
            return false;
        }
        BlockPos top = null;
        Deque<BlockPos> candidates = new ArrayDeque<>();
        Set<BlockPos> visited = new HashSet<>();
        candidates.push(origin.immutable());
        while (!candidates.isEmpty() && visited.size() < MAX_LOGS) {
            BlockPos candidate = candidates.pop();
            if (!visited.add(candidate)) {
                continue;
            }
            if ((top == null || candidate.getY() > top.getY()) && isLog.test(candidate)) {
                BlockPos current = candidate.above();
                while (visited.size() < MAX_LOGS && isLog.test(current)) {
                    visited.add(current);
                    current = current.above();
                }
                top = current;
                for (Direction dir : HORIZONTAL) {
                    BlockPos neighbor = top.relative(dir);
                    if (!visited.contains(neighbor)) {
                        candidates.push(neighbor);
                    }
                }
            }
        }
        if (top == null) {
            return false;
        }
        int leaves = 0;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dy = -1; dy <= 3; dy++) {
                for (int dz = -2; dz <= 2; dz++) {
                    if (isLeaf.test(top.offset(dx, dy, dz))) {
                        if (++leaves >= 5) {
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }

    public interface WorldAdapter {
        boolean available(BlockPos pos);
        boolean isLog(BlockPos pos);
        boolean permitted(BlockPos pos);
        boolean canBreak(BlockPos pos);
        List<ItemStack> collectDrops(BlockPos pos);
        boolean remove(BlockPos pos);
        void spawnDropsAtPlayer(List<ItemStack> drops);
    }

    public static final class ChopSession {
        private final Deque<BlockPos> queue = new ArrayDeque<>();
        private final Set<BlockPos> visited = new HashSet<>();
        private final List<ItemStack> drops = new ArrayList<>();
        private boolean finished;

        public ChopSession(BlockPos start) {
            queue.add(start.immutable());
        }

        public boolean isFinished() {
            return finished;
        }

        public List<ItemStack> accumulatedDrops() {
            return List.copyOf(drops);
        }

        public int step(int maxBlocks, BooleanSupplier canUse, WorldAdapter world, BooleanSupplier task) {
            if (finished) {
                return 0;
            }
            int broken = 0;
            int remaining = maxBlocks;
            while (remaining > 0) {
                if (queue.isEmpty() || !canUse.getAsBoolean() || visited.size() >= MAX_LOGS) {
                    finish(world);
                    return broken;
                }
                BlockPos pos = queue.remove();
                if (!visited.add(pos)) {
                    continue;
                }
                if (!world.available(pos) || !world.isLog(pos) || !world.permitted(pos)) {
                    continue;
                }
                if (!world.canBreak(pos)) {
                    continue;
                }
                // Queue horizontal neighbors and the 3x3 layer above, matching original TreeTasks.ChopTree.
                for (Direction dir : HORIZONTAL) {
                    BlockPos neighbor = pos.relative(dir);
                    if (!visited.contains(neighbor)) {
                        queue.add(neighbor);
                    }
                }
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        BlockPos above = pos.offset(dx, 1, dz);
                        if (!visited.contains(above)) {
                            queue.add(above);
                        }
                    }
                }
                List<ItemStack> blockDrops = world.collectDrops(pos);
                if (!world.remove(pos)) {
                    continue;
                }
                drops.addAll(blockDrops);
                broken++;
                remaining--;
                if (!task.getAsBoolean()) {
                    finish(world);
                    return broken;
                }
            }
            return broken;
        }

        public void finish(WorldAdapter world) {
            if (!finished) {
                finished = true;
                if (!drops.isEmpty()) {
                    world.spawnDropsAtPlayer(drops);
                    drops.clear();
                }
            }
        }
    }

    private static final class ActiveChop {
        final ServerLevel level;
        final ServerPlayer player;
        final ItemStack stack;
        final AxeItem axe;
        final ChopSession session;

        ActiveChop(ServerLevel level, ServerPlayer player, ItemStack stack, AxeItem axe, BlockPos start) {
            this.level = level;
            this.player = player;
            this.stack = stack;
            this.axe = axe;
            this.session = new ChopSession(start);
        }

        boolean tick() {
            boolean validPlayer = !player.isRemoved()
                    && player.isAlive()
                    && player.level() == level
                    && !player.hasDisconnected();
            WorldAdapter adapter = worldAdapter(level, player, stack);
            if (!validPlayer) {
                session.finish(adapter);
                return true;
            }
            FELLING.set(true);
            try {
                session.step(
                        LOGS_PER_TICK,
                        () -> SmashingToolItem.canUse(stack, axe.tier()),
                        adapter,
                        () -> SmashingToolItem.performTask(
                                stack,
                                axe.tier(),
                                false,
                                ToolEffortSettings.INSTANCE.rule(),
                                damage -> EnchantmentHelper.processDurabilityChange(level, stack, damage),
                                amount -> ToolEffort.consume(player, amount)));
            } finally {
                FELLING.remove();
            }
            return session.isFinished();
        }
    }

    public static void enqueue(ServerLevel level, ServerPlayer player, ItemStack stack, AxeItem axe, BlockPos start) {
        ACTIVE.computeIfAbsent(level, ignored -> new ArrayList<>())
                .add(new ActiveChop(level, player, stack, axe, start));
    }

    public static void onBreakBlock(BreakBlockEvent event) {
        if (event.isCanceled() || isFelling()) {
            return;
        }
        if (!(event.getLevel() instanceof ServerLevel level)
                || !(event.getPlayer() instanceof ServerPlayer player)) {
            return;
        }
        if (player.isCreative() || player.isShiftKeyDown()) {
            return;
        }
        ItemStack stack = player.getMainHandItem();
        if (!(stack.getItem() instanceof AxeItem axe) || !SmashingToolItem.canUse(stack, axe.tier())) {
            return;
        }
        BlockPos pos = event.getPos();
        if (!findTree(level, pos)) {
            return;
        }
        PlayerTracking.learnNote(player, AxeItem.AXE_NOTE_ID);
        int hits = AxeChopState.hit(stack, pos);
        int required = axe.tier().axeTreeHits();
        event.setCanceled(true);
        if (hits < required) {
            float volume = Math.min(2.0F, Math.max(0.25F, level.getRandom().nextFloat() * 0.25F * hits));
            level.playSound(
                    null,
                    pos,
                    ToolContent.TREE_CHOP_SOUND.get(),
                    SoundSource.BLOCKS,
                    volume,
                    level.getRandom().nextFloat() + 0.5F);
            return;
        }
        AxeChopState.clear(stack);
        level.playSound(
                null,
                pos,
                ToolContent.TREE_FALL_SOUND.get(),
                SoundSource.BLOCKS,
                Math.max(0.2F, level.getRandom().nextFloat() * 0.25F),
                level.getRandom().nextFloat() + 0.5F);
        enqueue(level, player, stack, axe, pos);
    }

    public static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        List<ActiveChop> list = ACTIVE.get(level);
        if (list == null || list.isEmpty()) {
            return;
        }
        Iterator<ActiveChop> it = list.iterator();
        while (it.hasNext()) {
            if (it.next().tick()) {
                it.remove();
            }
        }
        if (list.isEmpty()) {
            ACTIVE.remove(level);
        }
    }

    public static void onServerStopped(ServerStoppedEvent event) {
        ACTIVE.clear();
    }

    private static WorldAdapter worldAdapter(ServerLevel level, ServerPlayer player, ItemStack stack) {
        return new WorldAdapter() {
            @Override
            public boolean available(BlockPos pos) {
                return level.hasChunkAt(pos);
            }

            @Override
            public boolean isLog(BlockPos pos) {
                return level.getBlockState(pos).is(BlockTags.LOGS);
            }

            @Override
            public boolean permitted(BlockPos pos) {
                return level.mayInteract(player, pos)
                        && player.mayUseItemAt(pos, Direction.UP, stack)
                        && !player.blockActionRestricted(level, pos, player.gameMode.getGameModeForPlayer());
            }

            @Override
            public boolean canBreak(BlockPos pos) {
                BlockState state = level.getBlockState(pos);
                return !CommonHooks.fireBlockBreak(
                        level, player.gameMode.getGameModeForPlayer(), player, pos, state).isCanceled();
            }

            @Override
            public List<ItemStack> collectDrops(BlockPos pos) {
                BlockState state = level.getBlockState(pos);
                return Block.getDrops(state, level, pos, level.getBlockEntity(pos), player, stack);
            }

            @Override
            public boolean remove(BlockPos pos) {
                return level.removeBlock(pos, false);
            }

            @Override
            public void spawnDropsAtPlayer(List<ItemStack> drops) {
                BlockPos target = player.blockPosition();
                for (ItemStack drop : drops) {
                    if (!drop.isEmpty()) {
                        Block.popResource(level, target, drop.copy());
                    }
                }
            }
        };
    }
}
