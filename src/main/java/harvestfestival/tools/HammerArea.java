package harvestfestival.tools;

import harvestfestival.core.HfTags;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;

/** 3D stone mining area for Hammer, matching original ItemHammer dimensions and sneak override. */
public final class HammerArea {
    private static final ThreadLocal<Boolean> BREAKING_AREA = ThreadLocal.withInitial(() -> false);

    private HammerArea() {}

    public static boolean isBreakingArea() {
        return BREAKING_AREA.get();
    }

    public interface Candidate {
        boolean canHarvest();
        boolean remove(boolean harvest);
        void destroyed();
        void harvest();
    }

    public interface Target {
        boolean isStone(BlockPos pos);
        /** Checks permissions/break event and returns a snapshot, or null if unavailable/denied. */
        Candidate prepare(BlockPos pos, boolean center);
    }

    public static List<BlockPos> positions(BlockPos anchor, Direction hitFace, Direction playerFacing, ToolTier tier) {
        if (tier == ToolTier.BASIC) {
            return List.of(anchor);
        }
        int wh = tier.hammerWidthHeight();
        int maxDepth = tier.hammerDepth();
        var result = new ArrayList<BlockPos>();
        for (int horizontal = -wh; horizontal <= wh; horizontal++) {
            for (int vertical = -1; vertical <= wh; vertical++) {
                for (int depth = 0; depth <= maxDepth; depth++) {
                    BlockPos pos;
                    if (hitFace == Direction.EAST || hitFace == Direction.WEST) {
                        int dx = hitFace == Direction.WEST ? depth : -depth;
                        pos = new BlockPos(anchor.getX() + dx, anchor.getY() + vertical, anchor.getZ() + horizontal);
                    } else if (hitFace == Direction.NORTH || hitFace == Direction.SOUTH) {
                        int dz = hitFace == Direction.NORTH ? depth : -depth;
                        pos = new BlockPos(anchor.getX() + horizontal, anchor.getY() + vertical, anchor.getZ() + dz);
                    } else {
                        int dy = hitFace == Direction.UP ? -depth : depth;
                        pos = switch (playerFacing) {
                            case EAST -> new BlockPos(anchor.getX() + vertical, anchor.getY() + dy, anchor.getZ() + horizontal);
                            case WEST -> new BlockPos(anchor.getX() - vertical, anchor.getY() + dy, anchor.getZ() + horizontal);
                            case SOUTH -> new BlockPos(anchor.getX() + horizontal, anchor.getY() + dy, anchor.getZ() + vertical);
                            case NORTH -> new BlockPos(anchor.getX() + horizontal, anchor.getY() + dy, anchor.getZ() - vertical);
                            default -> anchor;
                        };
                    }
                    result.add(pos);
                }
            }
        }
        return List.copyOf(result);
    }

    public static int perform(
            BlockPos anchor,
            List<BlockPos> positions,
            ItemStack stack,
            boolean creative,
            Target target,
            BooleanSupplier task) {
        if (!SmashingToolItem.canUse(stack) || BREAKING_AREA.get()) {
            return 0;
        }
        BREAKING_AREA.set(true);
        try {
            int count = 0;
            for (BlockPos pos : positions) {
                if (!SmashingToolItem.canUse(stack)) {
                    break;
                }
                if (!target.isStone(pos)) {
                    continue;
                }
                boolean center = pos.equals(anchor);
                if (center) {
                    if (!creative) {
                        if (!task.getAsBoolean()) {
                            break;
                        }
                        count++;
                    }
                    continue;
                }
                Candidate candidate = target.prepare(pos, false);
                if (candidate == null) {
                    continue;
                }
                if (!creative && !task.getAsBoolean()) {
                    break;
                }
                count++;
                if ((creative || candidate.canHarvest()) && candidate.remove(!creative)) {
                    candidate.destroyed();
                    if (!creative) {
                        candidate.harvest();
                    }
                }
            }
            return count;
        } finally {
            BREAKING_AREA.remove();
        }
    }

    public static int performSurvival(
            ServerLevel level,
            ServerPlayer player,
            ItemStack stack,
            ToolTier tier,
            BlockPos anchor,
            Direction hitFace,
            Direction playerFacing) {
        List<BlockPos> area = positions(anchor, hitFace, playerFacing, tier);
        return perform(
                anchor,
                area,
                stack,
                false,
                world(level, player, stack),
                () -> SmashingToolItem.performTask(
                        stack,
                        tier,
                        false,
                        ToolEffortSettings.INSTANCE.rule(),
                        damage -> EnchantmentHelper.processDurabilityChange(level, stack, damage),
                        amount -> ToolEffort.consume(player, amount)));
    }

    public static void creativeBreak(BreakBlockEvent event) {
        if (event.isCanceled() || BREAKING_AREA.get()) {
            return;
        }
        if (!(event.getLevel() instanceof ServerLevel level)
                || !(event.getPlayer() instanceof ServerPlayer player)
                || !player.isCreative()
                || player.isShiftKeyDown()) {
            return;
        }
        ItemStack stack = player.getMainHandItem();
        if (!(stack.getItem() instanceof HammerItem hammer)
                || hammer.tier() == ToolTier.BASIC
                || !SmashingToolItem.canUse(stack, hammer.tier())) {
            return;
        }
        if (!event.getState().is(HfTags.HAMMER_MINEABLE_STONE)) {
            return;
        }
        BlockPos anchor = event.getPos();
        Direction hitFace = HammerItem.resolveHitFace(level, player, anchor);
        List<BlockPos> area = positions(anchor, hitFace, Direction.fromYRot(player.getYRot()), hammer.tier());
        perform(anchor, area, stack, true, world(level, player, stack), () -> false);
    }

    private static Target world(ServerLevel level, ServerPlayer player, ItemStack stack) {
        return new Target() {
            @Override
            public boolean isStone(BlockPos pos) {
                return level.hasChunkAt(pos) && level.getBlockState(pos).is(HfTags.HAMMER_MINEABLE_STONE);
            }

            @Override
            public Candidate prepare(BlockPos pos, boolean center) {
                if (!isStone(pos)
                        || !level.mayInteract(player, pos)
                        || !player.mayUseItemAt(pos, Direction.UP, stack)
                        || player.blockActionRestricted(level, pos, player.gameMode.getGameModeForPlayer())) {
                    return null;
                }
                BlockState state = level.getBlockState(pos);
                var entity = level.getBlockEntity(pos);
                if (!center && CommonHooks.fireBlockBreak(
                        level, player.gameMode.getGameModeForPlayer(), player, pos, state).isCanceled()) {
                    return null;
                }
                if (level.getBlockState(pos) != state || level.getBlockEntity(pos) != entity) {
                    return null;
                }
                return new Candidate() {
                    private ItemStack tool;

                    private boolean unchanged() {
                        return level.getBlockState(pos) == state && level.getBlockEntity(pos) == entity;
                    }

                    @Override
                    public boolean canHarvest() {
                        return unchanged() && state.canHarvestBlock(level, pos, player);
                    }

                    @Override
                    public boolean remove(boolean harvest) {
                        if (!unchanged()) {
                            return false;
                        }
                        tool = stack.copy();
                        return state.onDestroyedByPlayer(level, pos, player, tool, harvest, level.getFluidState(pos));
                    }

                    @Override
                    public void destroyed() {
                        state.getBlock().destroy(level, pos, state);
                    }

                    @Override
                    public void harvest() {
                        state.getBlock().playerDestroy(level, player, pos, state, entity, tool);
                    }
                };
            }
        };
    }
}
