package harvestfestival.animals;

import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Registers animal-scoped network payloads and provides tracking sync helpers. */
public final class AnimalNetwork {
    private AnimalNetwork() {}

    public static void register(IEventBus modBus) {
        modBus.addListener(AnimalNetwork::registerPayloads);
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToClient(
                SyncAnimalStatsPayload.TYPE,
                SyncAnimalStatsPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> SyncAnimalStatsPayload.dispatchClient(payload)));
        registrar.playToClient(
                AnimalHappinessPayload.TYPE,
                AnimalHappinessPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> AnimalHappinessPayload.dispatchClient(payload)));
        registrar.playToClient(
                CarriedPoultryPayload.TYPE,
                CarriedPoultryPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> CarriedPoultryPayload.dispatchClient(payload)));
    }

    public static void syncToTracking(Entity entity, AnimalStats stats) {
        if (entity != null && !entity.level().isClientSide() && stats != null) {
            PacketDistributor.sendToPlayersTrackingEntity(entity, new SyncAnimalStatsPayload(entity.getId(), stats));
        }
    }

    public static void syncToPlayer(ServerPlayer player, Entity entity, AnimalStats stats) {
        if (player != null && entity != null && stats != null) {
            PacketDistributor.sendToPlayer(player, new SyncAnimalStatsPayload(entity.getId(), stats));
        }
    }

    public static void broadcastHappiness(Entity entity, int delta) {
        if (entity != null && !entity.level().isClientSide() && delta != 0) {
            PacketDistributor.sendToPlayersTrackingEntity(entity, new AnimalHappinessPayload(entity.getId(), delta));
        }
    }

    public static void syncCarriedPoultry(ServerPlayer carrier, int poultryEntityId) {
        syncCarriedPoultry(carrier, poultryEntityId, Optional.empty());
    }

    public static void syncCarriedPoultry(ServerPlayer carrier, int poultryEntityId, Optional<Vec3> dropPos) {
        if (carrier != null && !carrier.level().isClientSide()) {
            CarriedPoultryPayload payload = new CarriedPoultryPayload(carrier.getId(), poultryEntityId, dropPos);
            PacketDistributor.sendToPlayersTrackingEntity(carrier, payload);
            PacketDistributor.sendToPlayer(carrier, payload);
        }
    }

    public static void syncCarriedPoultryToPlayer(ServerPlayer viewer, int carrierEntityId, int poultryEntityId) {
        if (viewer != null) {
            PacketDistributor.sendToPlayer(viewer, new CarriedPoultryPayload(carrierEntityId, poultryEntityId));
        }
    }
}
