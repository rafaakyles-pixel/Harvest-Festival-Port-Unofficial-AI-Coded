package harvestfestival.animals;

import harvestfestival.core.HfCore;
import io.netty.buffer.ByteBuf;
import java.util.function.Consumer;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Server-to-client synchronization payload for an animal's persistent {@link AnimalStats}. */
public record SyncAnimalStatsPayload(int entityId, AnimalStats stats) implements CustomPacketPayload {
    public static final Type<SyncAnimalStatsPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "sync_animal_stats"));

    public static final StreamCodec<ByteBuf, SyncAnimalStatsPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SyncAnimalStatsPayload::entityId,
            AnimalStats.STREAM_CODEC, SyncAnimalStatsPayload::stats,
            SyncAnimalStatsPayload::new);

    private static volatile Consumer<SyncAnimalStatsPayload> clientHandler = payload -> {};

    public static void setClientHandler(Consumer<SyncAnimalStatsPayload> handler) {
        clientHandler = handler != null ? handler : payload -> {};
    }

    static void dispatchClient(SyncAnimalStatsPayload payload) {
        clientHandler.accept(payload);
    }

    @Override
    public Type<SyncAnimalStatsPayload> type() {
        return TYPE;
    }
}
