package harvestfestival.buildings;

import harvestfestival.town.Town;
import harvestfestival.town.TownSavedData;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Synchronizes building definitions and town building records from server to clients. */
public final class BuildingSync {
    private static volatile boolean synced;
    private static volatile Map<Identifier, BuildingDefinition> clientDefinitions = Map.of();
    private static volatile List<Town> clientTowns = List.of();
    private static volatile Runnable definitionsUpdatedHandler;
    private static volatile Consumer<BuildingPlacementResponsePayload> placementResponseHandler;

    private BuildingSync() {}

    static void onDatapackSync(OnDatapackSyncEvent event) {
        SyncBuildingsPayload definitionsPayload = buildDefinitionsSnapshot();
        event.getRelevantPlayers().forEach(player -> {
            PacketDistributor.sendToPlayer(player, definitionsPayload);
            if (player.level() instanceof ServerLevel serverLevel) {
                PacketDistributor.sendToPlayer(player, buildTownsSnapshot(serverLevel));
            }
        });
    }

    static void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && player.level() instanceof ServerLevel serverLevel) {
            PacketDistributor.sendToPlayer(player, buildDefinitionsSnapshot());
            PacketDistributor.sendToPlayer(player, buildTownsSnapshot(serverLevel));
        }
    }

    static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && player.level() instanceof ServerLevel serverLevel) {
            PacketDistributor.sendToPlayer(player, buildTownsSnapshot(serverLevel));
        }
    }

    public static SyncBuildingsPayload buildDefinitionsSnapshot() {
        List<BuildingDefinition> sorted = BuildingRegistry.INSTANCE.all().stream()
                .sorted(Comparator.comparing(def -> def.id().toString()))
                .toList();
        return new SyncBuildingsPayload(sorted);
    }

    public static SyncTownBuildingsPayload buildTownsSnapshot(ServerLevel level) {
        if (level == null) {
            return new SyncTownBuildingsPayload(List.of());
        }
        return new SyncTownBuildingsPayload(List.copyOf(TownSavedData.get(level).all()));
    }

    public static void sendTownsToPlayer(ServerPlayer player) {
        if (player != null && player.level() instanceof ServerLevel serverLevel) {
            PacketDistributor.sendToPlayer(player, buildTownsSnapshot(serverLevel));
        }
    }

    public static void broadcastTowns(ServerLevel level) {
        if (level == null || level.getServer() == null) {
            return;
        }
        SyncTownBuildingsPayload payload = buildTownsSnapshot(level);
        for (ServerPlayer player : level.players()) {
            PacketDistributor.sendToPlayer(player, payload);
        }
    }

    public static void setDefinitionsUpdatedHandler(Runnable handler) {
        definitionsUpdatedHandler = handler;
    }

    public static void setPlacementResponseHandler(Consumer<BuildingPlacementResponsePayload> handler) {
        placementResponseHandler = handler;
    }

    public static void applyClientDefinitions(List<BuildingDefinition> definitions) {
        Map<Identifier, BuildingDefinition> next = new LinkedHashMap<>();
        if (definitions != null) {
            for (BuildingDefinition def : definitions) {
                if (def != null) {
                    next.put(def.id(), def);
                }
            }
        }
        clientDefinitions = Map.copyOf(next);
        synced = true;
        Runnable handler = definitionsUpdatedHandler;
        if (handler != null) {
            handler.run();
        }
    }

    public static void applyClientTowns(List<Town> towns) {
        clientTowns = towns == null ? List.of() : List.copyOf(towns);
    }

    static void dispatchPlacementResponse(BuildingPlacementResponsePayload payload) {
        Consumer<BuildingPlacementResponsePayload> handler = placementResponseHandler;
        if (handler != null && payload != null) {
            handler.accept(payload);
        }
    }

    public static Optional<BuildingDefinition> clientDefinition(Identifier id) {
        if (id == null) {
            return Optional.empty();
        }
        if (synced) {
            return Optional.ofNullable(clientDefinitions.get(id));
        }
        return BuildingRegistry.INSTANCE.get(id);
    }

    public static Optional<BuildingDefinition> resolveForClient(Identifier rawId) {
        if (rawId == null) {
            return Optional.empty();
        }
        if (synced) {
            Optional<BuildingDefinition> direct = Optional.ofNullable(clientDefinitions.get(rawId));
            if (direct.isPresent()) {
                return direct;
            }
            if ("minecraft".equals(rawId.getNamespace())) {
                return Optional.ofNullable(clientDefinitions.get(
                        Identifier.fromNamespaceAndPath(harvestfestival.core.HfCore.MOD_ID, rawId.getPath())));
            }
            return Optional.empty();
        }
        return BuildingRegistry.INSTANCE.resolve(rawId);
    }

    public static Collection<BuildingDefinition> clientDefinitions() {
        return synced ? clientDefinitions.values() : BuildingRegistry.INSTANCE.all();
    }

    public static List<Town> clientTowns() {
        return clientTowns;
    }

    public static boolean isSynced() {
        return synced;
    }

    public static void setClientDefinitionsForTests(List<BuildingDefinition> definitions) {
        applyClientDefinitions(definitions);
    }

    public static void setClientTownsForTests(List<Town> towns) {
        applyClientTowns(towns);
    }

    public static void clearClient() {
        synced = false;
        clientDefinitions = Map.of();
        clientTowns = List.of();
        Runnable handler = definitionsUpdatedHandler;
        if (handler != null) {
            handler.run();
        }
    }
}
