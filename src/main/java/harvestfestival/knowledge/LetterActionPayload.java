package harvestfestival.knowledge;

import harvestfestival.core.HfCore;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Client-to-server authoritative payload to accept or reject a mailbox letter. */
public record LetterActionPayload(Identifier letterId, boolean accept) implements CustomPacketPayload {
    public static final Type<LetterActionPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "letter_action"));

    public static final StreamCodec<ByteBuf, LetterActionPayload> STREAM_CODEC = StreamCodec.composite(
            Identifier.STREAM_CODEC, LetterActionPayload::letterId,
            ByteBufCodecs.BOOL, LetterActionPayload::accept,
            LetterActionPayload::new);

    @Override
    public Type<LetterActionPayload> type() {
        return TYPE;
    }
}
