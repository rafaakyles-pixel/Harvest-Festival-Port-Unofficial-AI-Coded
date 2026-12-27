package harvestfestival.animals;

import harvestfestival.core.HfCore;
import io.netty.buffer.ByteBuf;
import java.util.function.Consumer;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Server-to-client payload triggering heart or hurt particles when an animal's happiness changes. */
public record AnimalHappinessPayload(int entityId, int delta) implements CustomPacketPayload {
    public static final Type<AnimalHappinessPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "animal_happiness"));

    public static final StreamCodec<ByteBuf, AnimalHappinessPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, AnimalHappinessPayload::entityId,
            ByteBufCodecs.VAR_INT, AnimalHappinessPayload::delta,
            AnimalHappinessPayload::new);

    private static volatile Consumer<AnimalHappinessPayload> clientHandler = payload -> {};

    public static void setClientHandler(Consumer<AnimalHappinessPayload> handler) {
        clientHandler = handler != null ? handler : payload -> {};
    }

    static void dispatchClient(AnimalHappinessPayload payload) {
        clientHandler.accept(payload);
    }

    @Override
    public Type<AnimalHappinessPayload> type() {
        return TYPE;
    }
}
