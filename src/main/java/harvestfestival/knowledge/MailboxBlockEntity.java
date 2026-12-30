package harvestfestival.knowledge;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Marker block entity for the mailbox block, enabling the floating unread-mail indicator renderer. */
public final class MailboxBlockEntity extends BlockEntity {
    public MailboxBlockEntity(BlockPos pos, BlockState state) {
        super(KnowledgeContent.MAILBOX_BE.get(), pos, state);
    }
}
