package harvestfestival.knowledge;

import harvestfestival.player.PlayerTracking;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.attachment.IAttachmentHolder;

/** Server-side validation and persistence for marking a learned Notebook note as read. */
public final class NoteReadSelection {
    private NoteReadSelection() {}

    public static boolean handleServer(ServerPlayer player, MarkNoteReadPayload payload) {
        if (player == null || payload == null || player.isSpectator()) {
            return false;
        }
        return tryMarkReadOn(player, payload.noteId());
    }

    public static boolean tryMarkReadOn(IAttachmentHolder holder, Identifier noteId) {
        if (holder == null || noteId == null) {
            return false;
        }
        return PlayerTracking.markNoteReadOn(holder, noteId);
    }
}
