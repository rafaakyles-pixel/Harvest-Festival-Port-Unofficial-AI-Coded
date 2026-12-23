package harvestfestival.buildings;

import harvestfestival.town.Town;
import harvestfestival.town.TownBuildingRecord;
import harvestfestival.town.TownSavedData;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Rotation;

final class DefaultTownBuildingService implements TownBuildingService {
    @Override
    public Optional<BuildingDefinition> getDefinition(Identifier buildingId) {
        return BuildingRegistry.INSTANCE.resolve(buildingId);
    }

    @Override
    public Collection<BuildingDefinition> allDefinitions() {
        return BuildingRegistry.INSTANCE.all();
    }

    @Override
    public BuildingPlacementValidator.ValidationResult validatePlacement(
            ServerLevel level, Identifier buildingId, BlockPos origin, Rotation rotation) {
        Optional<BuildingDefinition> defOpt = BuildingRegistry.INSTANCE.resolve(buildingId);
        BuildingTerrainView terrain = BuildingTerrainView.forLevel(level);
        TownSavedData townData = TownSavedData.get(level);
        return BuildingPlacementValidator.validate(
                defOpt,
                level.dimension(),
                origin,
                rotation == null ? Rotation.NONE : rotation,
                terrain,
                townData.all(),
                BuildingRegistry.INSTANCE::get);
    }

    @Override
    public PlacementResult placeInstant(
            ServerLevel level, Identifier buildingId, BlockPos origin, Rotation rotation) {
        Rotation effectiveRotation = rotation == null ? Rotation.NONE : rotation;
        Optional<BuildingDefinition> defOpt = BuildingRegistry.INSTANCE.resolve(buildingId);
        BuildingTerrainView terrain = BuildingTerrainView.forLevel(level);
        TownSavedData townData = TownSavedData.get(level);

        BuildingPlacementValidator.ValidationResult validation = BuildingPlacementValidator.validate(
                defOpt,
                level.dimension(),
                origin,
                effectiveRotation,
                terrain,
                townData.all(),
                BuildingRegistry.INSTANCE::get);
        if (!validation.isValid() || defOpt.isEmpty()) {
            return new PlacementResult(false, validation.errors(), Optional.empty(), Optional.empty(), 0, 0, 0);
        }

        BuildingDefinition definition = defOpt.get();
        BuildingFoundation.FoundationPlan foundation =
                BuildingFoundation.compute(definition, origin, effectiveRotation, terrain);
        int foundationPlaced = 0;
        for (BlockPos foundationPos : foundation.positions()) {
            if (BuildingPlacer.placeFoundationBlock(level, foundationPos, foundation.block(), false)) {
                foundationPlaced++;
            }
        }

        int blocksPlaced = 0;
        for (BuildingStage stage : List.of(BuildingStage.BUILD, BuildingStage.DECORATE)) {
            for (BuildingTemplate.BlockEntry entry : definition.template().blocksForStage(stage)) {
                if (BuildingPlacer.placeTemplateBlock(level, origin, effectiveRotation, entry, false)) {
                    blocksPlaced++;
                }
            }
        }

        int entitiesPlaced = 0;
        for (BuildingTemplate.DecorationEntityEntry entry : definition.template().entities()) {
            if (BuildingPlacer.spawnDecorationEntity(level, origin, effectiveRotation, entry)) {
                entitiesPlaced++;
            }
        }

        Town town = townData.getOrCreateTown(origin);
        TownBuildingRecord record = new TownBuildingRecord(
                definition.id(), origin, effectiveRotation, true, foundation.positions());
        townData.addBuilding(town.id(), record);
        BuildingPlacer.bindAnchorsAndInhabitants(level, townData, town, definition, origin, effectiveRotation);
        if (BuildingFestivalGrounds.FESTIVALS_BUILDING_ID.equals(definition.id())) {
            BuildingFestivalGrounds.applyActiveOverlay(level, origin, effectiveRotation);
        }
        BuildingSync.broadcastTowns(level);

        return new PlacementResult(
                true,
                List.of(),
                Optional.of(town.id()),
                Optional.of(record),
                blocksPlaced,
                foundationPlaced,
                entitiesPlaced);
    }

    @Override
    public PlacementResult queueConstruction(
            ServerLevel level, Identifier buildingId, BlockPos origin, Rotation rotation) {
        Rotation effectiveRotation = rotation == null ? Rotation.NONE : rotation;
        Optional<BuildingDefinition> defOpt = BuildingRegistry.INSTANCE.resolve(buildingId);
        BuildingTerrainView terrain = BuildingTerrainView.forLevel(level);
        TownSavedData townData = TownSavedData.get(level);

        BuildingPlacementValidator.ValidationResult validation = BuildingPlacementValidator.validate(
                defOpt,
                level.dimension(),
                origin,
                effectiveRotation,
                terrain,
                townData.all(),
                BuildingRegistry.INSTANCE::get);
        if (!validation.isValid() || defOpt.isEmpty()) {
            return new PlacementResult(false, validation.errors(), Optional.empty(), Optional.empty(), 0, 0, 0);
        }

        BuildingDefinition definition = defOpt.get();
        BuildingFoundation.FoundationPlan foundation =
                BuildingFoundation.compute(definition, origin, effectiveRotation, terrain);
        Town town = townData.getOrCreateTown(origin);
        BuildingQueueSavedData queue = BuildingQueueSavedData.get(level);
        if (!definition.canHaveMultiple() && queue.isBuildingInProgress(town.id(), definition.id())) {
            return new PlacementResult(
                    false,
                    List.of(BuildingPlacementError.BUILDING_IN_PROGRESS),
                    Optional.of(town.id()),
                    Optional.empty(),
                    0,
                    0,
                    0);
        }

        if (BuildingPlacer.CARPENTER_ID.equals(definition.id())) {
            townData.setCenter(town.id(), origin);
            town = townData.findById(town.id()).orElse(town);
        }

        TownBuildingRecord record = new TownBuildingRecord(
                definition.id(), origin, effectiveRotation, false, foundation.positions());
        townData.addBuilding(town.id(), record);
        BuildingConstructionJob job = BuildingConstructionJob.start(
                town.id(), definition.id(), origin, effectiveRotation, foundation.positions());
        queue.enqueue(job);
        BuildingPlacer.ensureBuilderPresent(level, townData, town, origin);
        BuildingSync.broadcastTowns(level);

        return new PlacementResult(
                true,
                List.of(),
                Optional.of(town.id()),
                Optional.of(record),
                0,
                foundation.positions().size(),
                0);
    }

    @Override
    public List<BuildingConstructionJob> getConstructionQueue(ServerLevel level, UUID townId) {
        return BuildingQueueSavedData.get(level).jobsForTown(townId);
    }

    @Override
    public List<TownBuildingRecord> getTownBuildings(ServerLevel level, BlockPos pos) {
        return TownSavedData.get(level).findClosest(pos).map(Town::buildings).orElse(List.of());
    }

    @Override
    public boolean hasBuilding(ServerLevel level, BlockPos pos, Identifier buildingId) {
        return TownSavedData.get(level).findClosest(pos)
                .map(town -> town.hasBuilding(buildingId))
                .orElse(false);
    }

    @Override
    public DemolitionResult demolishBuilding(ServerLevel level, BlockPos nearPos, Identifier buildingId) {
        Optional<Town> townOpt = TownSavedData.get(level).findClosest(nearPos);
        if (townOpt.isEmpty()) {
            return DemolitionResult.failed(Optional.empty());
        }
        return demolishBuilding(level, townOpt.get().id(), buildingId);
    }

    @Override
    public DemolitionResult demolishBuilding(ServerLevel level, UUID townId, Identifier buildingId) {
        if (level == null || townId == null || buildingId == null) {
            return DemolitionResult.failed(Optional.ofNullable(townId));
        }
        Optional<BuildingDefinition> defOpt = BuildingRegistry.INSTANCE.resolve(buildingId);
        if (defOpt.isEmpty()) {
            return DemolitionResult.failed(Optional.of(townId));
        }
        BuildingDefinition def = defOpt.get();
        TownSavedData townData = TownSavedData.get(level);
        Optional<Town> townOpt = townData.findById(townId);
        if (townOpt.isEmpty()) {
            return DemolitionResult.failed(Optional.of(townId));
        }
        Town town = townOpt.get();
        Optional<TownBuildingRecord> recordOpt = town.building(def.id());
        if (recordOpt.isEmpty()) {
            return DemolitionResult.failed(Optional.of(townId));
        }
        TownBuildingRecord record = recordOpt.get();
        if (BuildingFestivalGrounds.FESTIVALS_BUILDING_ID.equals(def.id()) && record.built()) {
            BuildingFestivalGrounds.removeActiveOverlayForDemolition(level, record);
        }
        BuildingPlacer.DemolitionCleanupPlan plan = BuildingPlacer.collectDemolitionCleanupPlan(
                town, def, record, BuildingRegistry.INSTANCE::resolve);
        BuildingPlacer.WorldDemolitionResult worldResult =
                BuildingPlacer.clearWorldForDemolition(level, town, plan);
        BuildingQueueSavedData queueData = BuildingQueueSavedData.get(level);
        BuildingPlacer.MetadataDemolitionResult metaResult =
                BuildingPlacer.applyTownMetadataDemolition(townData, queueData, townId, record, plan);
        BuildingSync.broadcastTowns(level);
        return new DemolitionResult(
                true,
                Optional.of(townId),
                Optional.of(record),
                worldResult.removedBlocks(),
                worldResult.removedEntities(),
                Math.max(worldResult.discardedInhabitants(), metaResult.removedInhabitants()),
                metaResult.removedAnchors());
    }
}
