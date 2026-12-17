package harvestfestival.knowledge;

import harvestfestival.core.HfCore;
import io.netty.buffer.ByteBuf;
import java.util.Objects;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Client-to-server payload requesting to mark an already-learned note as read. */
public record MarkNoteReadPayload(Identifier noteId) implements CustomPacketPayload {
    public static final Type<MarkNoteReadPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "mark_note_read"));

    public static final StreamCodec<ByteBuf, MarkNoteReadPayload> STREAM_CODEC =
            Identifier.STREAM_CODEC.map(MarkNoteReadPayload::new, MarkNoteReadPayload::noteId);

    public MarkNoteReadPayload {
        Objects.requireNonNull(noteId, "noteId");
    }

    @Override
    public Type<MarkNoteReadPayload> type() {
        return TYPE;
    }
}
