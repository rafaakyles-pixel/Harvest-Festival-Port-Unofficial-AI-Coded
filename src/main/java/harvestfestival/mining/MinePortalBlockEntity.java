package harvestfestival.mining;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Lightweight block entity backing the custom End-portal-style shader renderer on 1x2 mine portals. */
public class MinePortalBlockEntity extends BlockEntity {
    public MinePortalBlockEntity(BlockPos worldPosition, BlockState blockState) {
        super(MiningContent.MINE_PORTAL_BE.get(), worldPosition, blockState);
    }
}
