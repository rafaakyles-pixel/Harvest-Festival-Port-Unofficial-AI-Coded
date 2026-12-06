package harvestfestival.tools;

import harvestfestival.crops.CropContent;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.CommonHooks;

/** Sickle callbacks are intentionally separate from the hoe/watering change-then-pay path. */
public final class SickleArea {
    public static final TagKey<Block> SICKLE_WEEDS = TagKey.create(Registries.BLOCK, Identifier.parse("harvestfestival:sickle_weeds"));
    private static final ThreadLocal<Boolean> CREATIVE_CUT = ThreadLocal.withInitial(() -> false);
    private SickleArea() {}
    public static boolean isTarget(BlockState state) {
        return state.is(CropContent.CROPS) || state.is(SICKLE_WEEDS);
    }
    public interface Candidate {
        boolean canHarvest();
        boolean remove();
        void destroyed();
        void harvest();
    }
    public interface Target {
        boolean isCrop(BlockPos pos);
        /** Checks permissions and returns a snapshot, or null for an unavailable/denied target. */
        Candidate prepare(BlockPos pos, boolean center);
    }

    public static List<BlockPos> positions(BlockPos anchor, Direction facing, ToolTier charged) {
        int front = charged.sickleFront(), sides = charged.sickleSides();
        int minX = anchor.getX(), maxX = minX, minZ = anchor.getZ(), maxZ = minZ;
        switch (facing) {
            case SOUTH -> { minX -= sides; maxX += sides; maxZ += front; }
            case NORTH -> { minX -= sides; maxX += sides; minZ -= front; }
            case EAST -> { maxX += front; minZ -= sides; maxZ += sides; }
            case WEST -> { minX -= front; minZ -= sides; maxZ += sides; }
            default -> throw new IllegalArgumentException("Horizontal facing required");
        }
        var result = new ArrayList<BlockPos>();
        for (int x=minX;x<=maxX;x++) for (int z=minZ;z<=maxZ;z++) result.add(new BlockPos(x,anchor.getY(),z));
        return List.copyOf(result);
    }

    public static int perform(BlockPos anchor, Direction facing, ItemStack stack, boolean creative,
            Target target, BooleanSupplier task) {
        if (!SickleItem.canUse(stack) || !target.isCrop(anchor)) return 0;
        var positions = positions(anchor,facing,ToolTier.charged(SickleState.get(stack).charge()));
        int count = 0;
        for (var pos : positions) {
            if (!SickleItem.canUse(stack)) break;
            if (!target.isCrop(pos)) continue;
            boolean center = pos.equals(anchor);
            var candidate = target.prepare(pos,center);
            if (candidate == null) continue;
            if (!creative && !task.getAsBoolean()) break;
            count++;
            // Paying the last durability point still permits this candidate's callbacks.
            // The outer game mode owns the center removal and its eventual drop pass.
            if (!center && (creative || candidate.canHarvest()) && candidate.remove()) {
                candidate.destroyed();
                if (!creative) candidate.harvest();
            }
        }
        return count;
    }

    /** Called by HF blocks after engine authorization; nested neighbors and upper-half delegation cannot start another area. */
    public static boolean creativeBreak(ServerLevel level, BlockPos pos, net.minecraft.world.entity.player.Player owner,
            ItemStack tool, BooleanSupplier remove) {
        if (!(owner instanceof ServerPlayer player) || !player.isCreative() || CREATIVE_CUT.get()
                || !SickleItem.canUse(tool) || !harvestfestival.crops.CropPair.permitted(level, pos, player, tool))
            return remove.getAsBoolean();
        CREATIVE_CUT.set(true);
        try {
            perform(pos, Direction.fromYRot(player.getYRot()), tool, true, world(level, player, tool), () -> false);
            return remove.getAsBoolean();
        } finally { CREATIVE_CUT.remove(); }
    }

    static Target world(ServerLevel level, ServerPlayer player, ItemStack stack) {
        return new Target() {
            @Override public boolean isCrop(BlockPos pos) {
                return level.hasChunkAt(pos) && isTarget(level.getBlockState(pos));
            }
            @Override public Candidate prepare(BlockPos pos, boolean center) {
                if (!isCrop(pos) || !level.mayInteract(player,pos) || !player.mayUseItemAt(pos,Direction.UP,stack)
                        || player.blockActionRestricted(level,pos,player.gameMode.getGameModeForPlayer())) return null;
                var state = level.getBlockState(pos);
                var entity = level.getBlockEntity(pos);
                if (!harvestfestival.crops.CropPair.permitted(level, pos, player, stack)) return null;
                var partner = harvestfestival.crops.CropPair.partner(level, pos);
                var partnerState = level.getBlockState(partner);
                var partnerEntity = level.getBlockEntity(partner);
                // Center already passed the engine's break event. Never post it twice.
                if (!center && CommonHooks.fireBlockBreak(level,player.gameMode.getGameModeForPlayer(),player,pos,state).isCanceled()) return null;
                if (level.getBlockState(pos) != state || level.getBlockEntity(pos) != entity
                        || level.getBlockState(partner) != partnerState || level.getBlockEntity(partner) != partnerEntity
                        || !harvestfestival.crops.CropPair.permitted(level, pos, player, stack)) return null;
                return new Candidate() {
                    private ItemStack tool;
                    private boolean unchanged() { return level.getBlockState(pos) == state && level.getBlockEntity(pos) == entity
                            && level.getBlockState(partner) == partnerState && level.getBlockEntity(partner) == partnerEntity; }
                    @Override public boolean canHarvest() { return unchanged() && state.canHarvestBlock(level,pos,player); }
                    @Override public boolean remove() {
                        if (!unchanged()) return false;
                        tool = stack.copy();
                        return state.onDestroyedByPlayer(level,pos,player,tool,!player.isCreative(),level.getFluidState(pos));
                    }
                    @Override public void destroyed() { state.getBlock().destroy(level,pos,state); }
                    @Override public void harvest() {
                        // Reuses the same entity: HF invalidates it during special harvest removal.
                        // Ordinary single-harvest crops retain their normal playerDestroy loot path.
                        state.getBlock().playerDestroy(level,player,pos,state,entity,tool);
                    }
                };
            }
        };
    }
}
