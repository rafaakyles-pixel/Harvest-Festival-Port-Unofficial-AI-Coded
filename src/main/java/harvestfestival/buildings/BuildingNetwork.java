package harvestfestival.buildings;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Registers network payloads and datapack/login sync listeners for town buildings. */
public final class BuildingNetwork {
    private BuildingNetwork() {}

    public static void register(IEventBus modBus) {
        modBus.addListener(BuildingNetwork::registerPayloads);
        NeoForge.EVENT_BUS.addListener(BuildingSync::onDatapackSync);
        NeoForge.EVENT_BUS.addListener(BuildingSync::onPlayerLogin);
        NeoForge.EVENT_BUS.addListener(BuildingSync::onPlayerChangedDimension);
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToClient(
                SyncBuildingsPayload.TYPE,
                SyncBuildingsPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> BuildingSync.applyClientDefinitions(payload.definitions())));
        registrar.playToClient(
                SyncTownBuildingsPayload.TYPE,
                SyncTownBuildingsPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> BuildingSync.applyClientTowns(payload.towns())));
        registrar.playToClient(
                BuildingPlacementResponsePayload.TYPE,
                BuildingPlacementResponsePayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> BuildingSync.dispatchPlacementResponse(payload)));
        registrar.playToServer(
                PlaceBuildingRequestPayload.TYPE,
                PlaceBuildingRequestPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (context.player() instanceof ServerPlayer serverPlayer) {
                        BuildingPlacementHandler.handleServer(serverPlayer, payload);
                    }
                }));
    }
}
