package harvestfestival.tools;

import harvestfestival.core.HfCommonConfig;
import harvestfestival.core.SmashableContract;
import harvestfestival.core.SoilContract;
import harvestfestival.player.PlayerTracking;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.CommonHooks;

/** Jump-smash area execution for Harvest Festival Axe and Hammer. */
public final class SmashingArea {
    private SmashingArea() {}

    public static boolean isFallingForSmash(double knownDy, double deltaDy, double fallDistance, boolean onGround) {
        return !onGround && (knownDy <= -0.1D || deltaDy <= -0.1D || fallDistance > 0.0D);
    }

    public static List<BlockPos> positions(BlockPos anchor, ToolTier tier) {
        int radius = tier.smashFront();
        var result = new ArrayList<BlockPos>((radius * 2 + 1) * (radius * 2 + 1));
        for (int x = anchor.getX() - radius; x <= anchor.getX() + radius; x++) {
            for (int z = anchor.getZ() - radius; z <= anchor.getZ() + radius; z++) {
                result.add(new BlockPos(x, anchor.getY(), z));
            }
        }
        return List.copyOf(result);
    }

    public interface Target {
        boolean available(BlockPos pos);
        boolean permitted(BlockPos pos);
        BlockState stateAt(BlockPos pos);
        BlockState aboveStateAt(BlockPos pos);
        boolean canBreak(BlockPos pos, BlockState state);
        boolean setBlock(BlockPos pos, BlockState next);
        boolean remove(BlockPos pos);
        void drop(BlockPos pos, List<ItemStack> drops);

        default List<ItemStack> computeSmashDrops(
                BlockPos pos,
                BlockState state,
                SmashableContract.Smashable smashable,
                int toolTierLevel,
                net.minecraft.util.RandomSource random) {
            return smashable.smashDrops(state, toolTierLevel, random);
        }

        default void dropSmashed(
                BlockPos pos,
                BlockState state,
                SmashableContract.Smashable smashable,
                List<ItemStack> drops) {
            drop(pos, drops);
        }
    }

    public static boolean isAnchorEligible(SmashingToolItem tool, BlockState state, ItemStack stack) {
        if (tool instanceof HammerItem && SoilContract.managed(state)) {
            return true;
        }
        return SmashableContract.canSmash(state, stack);
    }

    public static int perform(
            BlockPos anchor,
            SmashingToolItem tool,
            ItemStack stack,
            boolean creative,
            net.minecraft.util.RandomSource random,
            Target target,
            BooleanSupplier task) {
        if (!SmashingToolItem.canUse(stack, tool.tier())) {
            return 0;
        }
        int count = 0;
        for (BlockPos pos : positions(anchor, tool.tier())) {
            if (!SmashingToolItem.canUse(stack, tool.tier())) {
                break;
            }
            if (!target.available(pos) || !target.permitted(pos)) {
                continue;
            }
            BlockState state = target.stateAt(pos);
            if (tool instanceof HammerItem && SoilContract.managed(state)) {
                if (target.aboveStateAt(pos).is(BlockTags.MAINTAINS_FARMLAND)) {
                    continue;
                }
                if (!target.canBreak(pos, state)) {
                    continue;
                }
                if (target.setBlock(pos, Blocks.DIRT.defaultBlockState())) {
                    if (!creative && !task.getAsBoolean()) {
                        break;
                    }
                    count++;
                }
                continue;
            }
            SmashableContract.Smashable smashable = SmashableContract.asSmashable(state);
            if (smashable == null || !smashable.canSmashWith(state, tool.smashToolType(), tool.tier().toolLevel())) {
                continue;
            }
            if (!target.canBreak(pos, state)) {
                continue;
            }
            List<ItemStack> drops = creative
                    ? List.of()
                    : target.computeSmashDrops(pos, state, smashable, tool.tier().toolLevel(), random);
            if (target.remove(pos)) {
                if (!creative) {
                    target.dropSmashed(pos, state, smashable, drops);
                }
                if (!creative && !task.getAsBoolean()) {
                    break;
                }
                count++;
            }
        }
        return count;
    }

    public static BlockPos resolveDropPos(
            HfCommonConfig.SmashDropLocation mode,
            BlockPos brokenPos,
            BlockPos anchorPos,
            BlockPos playerPos) {
        return switch (mode) {
            case BLOCK -> brokenPos;
            case ANCHOR -> anchorPos;
            case PLAYER -> playerPos;
        };
    }

    public static int performJumpSmash(
            ServerLevel level,
            ServerPlayer player,
            ItemStack stack,
            SmashingToolItem tool,
            BlockPos anchor) {
        boolean creative = player.isCreative();
        int count = perform(
                anchor,
                tool,
                stack,
                creative,
                level.getRandom(),
                world(level, player, stack, anchor),
                () -> SmashingToolItem.performTask(
                        stack,
                        tool.tier(),
                        creative,
                        ToolEffortSettings.INSTANCE.rule(),
                        damage -> EnchantmentHelper.processDurabilityChange(level, stack, damage),
                        amount -> ToolEffort.consume(player, amount)));
        if (count > 0) {
            level.sendParticles(
                    ParticleTypes.POOF,
                    anchor.getX() + 0.5D,
                    anchor.getY() + 0.5D,
                    anchor.getZ() + 0.5D,
                    1,
                    0.0D,
                    0.0D,
                    0.0D,
                    0.0D);
            var sound = tool.smashToolType() == SmashableContract.ToolType.AXE
                    ? ToolContent.SMASH_WOOD_SOUND.get()
                    : ToolContent.SMASH_ROCK_SOUND.get();
            float volume = tool.smashToolType() == SmashableContract.ToolType.AXE
                    ? Math.max(0.15F, level.getRandom().nextFloat() * 0.25F)
                    : Math.max(0.25F, level.getRandom().nextFloat() * 0.45F);
            level.playSound(
                    null,
                    anchor,
                    sound,
                    SoundSource.BLOCKS,
                    volume,
                    level.getRandom().nextFloat() + 0.5F);
            PlayerTracking.learnNote(
                    player,
                    tool.smashToolType() == SmashableContract.ToolType.AXE
                            ? AxeItem.AXE_NOTE_ID
                            : HammerItem.HAMMER_NOTE_ID);
        }
        return count;
    }

    private static Target world(ServerLevel level, ServerPlayer player, ItemStack stack, BlockPos anchor) {
        return new Target() {
            @Override
            public boolean available(BlockPos pos) {
                return level.hasChunkAt(pos);
            }

            @Override
            public boolean permitted(BlockPos pos) {
                return level.mayInteract(player, pos)
                        && player.mayUseItemAt(pos, Direction.UP, stack)
                        && !player.blockActionRestricted(level, pos, player.gameMode.getGameModeForPlayer());
            }

            @Override
            public BlockState stateAt(BlockPos pos) {
                return level.getBlockState(pos);
            }

            @Override
            public BlockState aboveStateAt(BlockPos pos) {
                return level.getBlockState(pos.above());
            }

            @Override
            public boolean canBreak(BlockPos pos, BlockState state) {
                return !CommonHooks.fireBlockBreak(
                        level, player.gameMode.getGameModeForPlayer(), player, pos, state).isCanceled();
            }

            @Override
            public boolean setBlock(BlockPos pos, BlockState next) {
                return level.setBlock(pos, next, Block.UPDATE_ALL);
            }

            @Override
            public boolean remove(BlockPos pos) {
                return level.removeBlock(pos, false);
            }

            @Override
            public void drop(BlockPos pos, List<ItemStack> drops) {
                BlockPos dropPos = resolveDropPos(
                        HfCommonConfig.smashDropLocation(), pos, anchor, player.blockPosition());
                for (ItemStack drop : drops) {
                    if (!drop.isEmpty()) {
                        Block.popResource(level, dropPos, drop.copy());
                    }
                }
            }

            @Override
            public List<ItemStack> computeSmashDrops(
                    BlockPos pos,
                    BlockState state,
                    SmashableContract.Smashable smashable,
                    int toolTierLevel,
                    net.minecraft.util.RandomSource random) {
                return smashable.smashDrops(level, player, pos, state, toolTierLevel, random);
            }

            @Override
            public void dropSmashed(
                    BlockPos pos,
                    BlockState state,
                    SmashableContract.Smashable smashable,
                    List<ItemStack> drops) {
                drop(pos, smashable.onSmashedDrops(level, player, pos, state, drops));
            }
        };
    }
}
