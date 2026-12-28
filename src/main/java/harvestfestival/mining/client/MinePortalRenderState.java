package harvestfestival.mining.client;

import harvestfestival.mining.MinePortalBlock;
import java.util.EnumSet;
import java.util.Set;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.core.Direction;

/** Render state snapshot for {@link MinePortalRenderer}. */
final class MinePortalRenderState extends BlockEntityRenderState {
    MinePortalBlock.PortalKind kind = MinePortalBlock.PortalKind.OVERWORLD;
    Direction.Axis axis = Direction.Axis.Z;
    final Set<Direction> facesToShow = EnumSet.noneOf(Direction.class);
}
