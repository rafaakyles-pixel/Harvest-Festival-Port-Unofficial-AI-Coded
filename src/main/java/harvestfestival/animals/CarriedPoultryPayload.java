package harvestfestival.animals;

import harvestfestival.core.HfCore;
import io.netty.buffer.ByteBuf;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

/**
 * Server-to-client sync payload associating a player with a carried poultry entity.
 * {@code poultryEntityId == -1} clears carried state and optionally carries the exact ground {@code dropPos}.
 */
public record CarriedPoultryPayload(
        int playerEntityId,
        int poultryEntityId,
        Optional<Vec3> dropPos) implements CustomPacketPayload {
    public static final Type<CarriedPoultryPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "carried_poultry"));

    public static final StreamCodec<ByteBuf, CarriedPoultryPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, CarriedPoultryPayload::playerEntityId,
            ByteBufCodecs.VAR_INT, CarriedPoultryPayload::poultryEntityId,
            ByteBufCodecs.optional(Vec3.STREAM_CODEC), CarriedPoultryPayload::dropPos,
            CarriedPoultryPayload::new);

    private static volatile Consumer<CarriedPoultryPayload> clientHandler = payload -> {};

    public CarriedPoultryPayload(int playerEntityId, int poultryEntityId) {
        this(playerEntityId, poultryEntityId, Optional.empty());
    }

    public static void setClientHandler(Consumer<CarriedPoultryPayload> handler) {
        clientHandler = handler != null ? handler : payload -> {};
    }

    static void dispatchClient(CarriedPoultryPayload payload) {
        clientHandler.accept(payload);
    }

    @Override
    public Type<CarriedPoultryPayload> type() {
        return TYPE;
    }
}
