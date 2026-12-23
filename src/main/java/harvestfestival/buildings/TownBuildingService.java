package harvestfestival.buildings;

import harvestfestival.town.TownBuildingRecord;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Rotation;

/** Replaceable Level 2 service bridge for town building definitions, validation, and placement. */
public interface TownBuildingService {
    record PlacementResult(
            boolean success,
            List<BuildingPlacementError> errors,
            Optional<UUID> townId,
            Optional<TownBuildingRecord> record,
            int placedBlocks,
            int foundationBlocks,
            int placedEntities) {
        public PlacementResult {
            errors = errors == null ? List.of() : List.copyOf(errors);
            townId = townId == null ? Optional.empty() : townId;
            record = record == null ? Optional.empty() : record;
        }
    }

    record DemolitionResult(
            boolean success,
            Optional<UUID> townId,
            Optional<TownBuildingRecord> removedRecord,
            int removedBlocks,
            int removedEntities,
            int removedInhabitants,
            int removedAnchors) {
        public DemolitionResult {
            townId = townId == null ? Optional.empty() : townId;
            removedRecord = removedRecord == null ? Optional.empty() : removedRecord;
        }

        public static DemolitionResult failed(Optional<UUID> townId) {
            return new DemolitionResult(false, townId, Optional.empty(), 0, 0, 0, 0);
        }
    }

    Optional<BuildingDefinition> getDefinition(Identifier buildingId);

    Collection<BuildingDefinition> allDefinitions();

    BuildingPlacementValidator.ValidationResult validatePlacement(
            ServerLevel level, Identifier buildingId, BlockPos origin, Rotation rotation);

    PlacementResult placeInstant(
            ServerLevel level, Identifier buildingId, BlockPos origin, Rotation rotation);

    default PlacementResult queueConstruction(
            ServerLevel level, Identifier buildingId, BlockPos origin, Rotation rotation) {
        return placeInstant(level, buildingId, origin, rotation);
    }

    default List<BuildingConstructionJob> getConstructionQueue(ServerLevel level, UUID townId) {
        return List.of();
    }

    default DemolitionResult demolishBuilding(ServerLevel level, BlockPos nearPos, Identifier buildingId) {
        return DemolitionResult.failed(Optional.empty());
    }

    default DemolitionResult demolishBuilding(ServerLevel level, UUID townId, Identifier buildingId) {
        return DemolitionResult.failed(Optional.ofNullable(townId));
    }

    List<TownBuildingRecord> getTownBuildings(ServerLevel level, BlockPos pos);

    boolean hasBuilding(ServerLevel level, BlockPos pos, Identifier buildingId);

    static TownBuildingService get() {
        return TownBuildingServiceHolder.get();
    }

    static TownBuildingService defaultService() {
        return TownBuildingServiceHolder.DEFAULT;
    }

    static void register(TownBuildingService service) {
        TownBuildingServiceHolder.register(service);
    }

    static void reset() {
        TownBuildingServiceHolder.reset();
    }
}
