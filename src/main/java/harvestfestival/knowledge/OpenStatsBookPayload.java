package harvestfestival.knowledge;

import harvestfestival.core.HfCore;
import io.netty.buffer.ByteBuf;
import java.util.Objects;
import java.util.function.Consumer;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Server-to-client payload carrying the Book of Statistics snapshot to open StatsBookScreen. */
public record OpenStatsBookPayload(StatsBookSnapshot snapshot) implements CustomPacketPayload {
    public static final Type<OpenStatsBookPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "open_stats_book"));

    public static final StreamCodec<ByteBuf, OpenStatsBookPayload> STREAM_CODEC =
            StatsBookSnapshot.STREAM_CODEC.map(OpenStatsBookPayload::new, OpenStatsBookPayload::snapshot);

    private static volatile Consumer<OpenStatsBookPayload> clientHandler = payload -> {};

    public OpenStatsBookPayload {
        Objects.requireNonNull(snapshot, "snapshot");
    }

    public static void setClientHandler(Consumer<OpenStatsBookPayload> handler) {
        clientHandler = handler != null ? handler : payload -> {};
    }

    public static void dispatchClient(OpenStatsBookPayload payload) {
        clientHandler.accept(payload);
    }

    @Override
    public Type<OpenStatsBookPayload> type() {
        return TYPE;
    }
}
