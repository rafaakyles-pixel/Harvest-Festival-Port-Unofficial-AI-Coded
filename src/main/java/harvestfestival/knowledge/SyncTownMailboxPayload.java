package harvestfestival.knowledge;

import harvestfestival.core.HfCore;
import io.netty.buffer.ByteBuf;
import java.util.function.Consumer;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/** Server-to-client payload indicating whether the player's closest town currently has unread town letters. */
public record SyncTownMailboxPayload(boolean hasTownUnreadLetters) implements CustomPacketPayload {
    public static final Type<SyncTownMailboxPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "sync_town_mailbox"));

    public static final StreamCodec<ByteBuf, SyncTownMailboxPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL,
            SyncTownMailboxPayload::hasTownUnreadLetters,
            SyncTownMailboxPayload::new);

    private static volatile @Nullable Consumer<SyncTownMailboxPayload> clientHandler;

    public static void setClientHandler(@Nullable Consumer<SyncTownMailboxPayload> handler) {
        clientHandler = handler;
    }

    public static void dispatchClient(SyncTownMailboxPayload payload) {
        Consumer<SyncTownMailboxPayload> handler = clientHandler;
        if (handler != null) {
            handler.accept(payload);
        }
    }

    @Override
    public Type<SyncTownMailboxPayload> type() {
        return TYPE;
    }
}
