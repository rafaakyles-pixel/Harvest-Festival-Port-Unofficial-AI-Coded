package harvestfestival.knowledge.client;

import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.core.Direction;

/** Extracted render state for the floating unread-mail indicator over a mailbox block. */
final class MailboxRenderState extends BlockEntityRenderState {
    Direction facing = Direction.NORTH;
    boolean showMail;
    float bobOffset;
}
