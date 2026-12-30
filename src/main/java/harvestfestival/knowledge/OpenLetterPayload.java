package harvestfestival.knowledge;

import harvestfestival.core.HfCore;
import io.netty.buffer.ByteBuf;
import java.util.function.Consumer;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/** Server-to-client payload instructing the client to open {@code LetterScreen} for the given letter. */
public record OpenLetterPayload(LetterSnapshot snapshot) implements CustomPacketPayload {
    public static final Type<OpenLetterPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "open_letter"));

    public static final StreamCodec<ByteBuf, OpenLetterPayload> STREAM_CODEC = StreamCodec.composite(
            LetterSnapshot.STREAM_CODEC,
            OpenLetterPayload::snapshot,
            OpenLetterPayload::new);

    private static volatile @Nullable Consumer<OpenLetterPayload> clientHandler;

    public static void setClientHandler(@Nullable Consumer<OpenLetterPayload> handler) {
        clientHandler = handler;
    }

    public static void dispatchClient(OpenLetterPayload payload) {
        Consumer<OpenLetterPayload> handler = clientHandler;
        if (handler != null) {
            handler.accept(payload);
        }
    }

    @Override
    public Type<OpenLetterPayload> type() {
        return TYPE;
    }
}
