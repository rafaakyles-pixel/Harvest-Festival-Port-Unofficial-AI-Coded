package harvestfestival.buildings;

import harvestfestival.town.Town;
import harvestfestival.town.TownBuildingRecord;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/** Pure placement validator checking dimension, bounds, loaded chunks, town rules, overlaps, and terrain. */
public final class BuildingPlacementValidator {
    private BuildingPlacementValidator() {}

    public record ValidationResult(List<BuildingPlacementError> errors) {
        public ValidationResult {
            errors = List.copyOf(errors);
        }

        public boolean isValid() {
            return errors.isEmpty();
        }
    }

    public static ValidationResult validate(
            Optional<BuildingDefinition> definitionOpt,
            ResourceKey<Level> dimension,
            BlockPos origin,
            Rotation rotation,
            BuildingTerrainView terrain,
            Collection<Town> towns,
            Function<Identifier, Optional<BuildingDefinition>> definitionLookup) {
        if (definitionOpt == null || definitionOpt.isEmpty()) {
            return new ValidationResult(List.of(BuildingPlacementError.UNKNOWN_BUILDING));
        }
        BuildingDefinition definition = definitionOpt.get();
        List<BuildingPlacementError> errors = new ArrayList<>();

        if (!Level.OVERWORLD.equals(dimension)) {
            errors.add(BuildingPlacementError.WRONG_DIMENSION);
        }

        BoundingBox bounds = definition.worldBounds(origin, rotation);
        boolean outOfBounds = isOutOfWorldBounds(bounds, terrain);
        if (outOfBounds) {
            errors.add(BuildingPlacementError.OUT_OF_WORLD_BOUNDS);
        }

        boolean unloadedChunk = hasUnloadedChunk(bounds, terrain);
        if (unloadedChunk) {
            errors.add(BuildingPlacementError.UNLOADED_CHUNK);
        }

        validateTownRules(definition, origin, bounds, towns, errors);

        if (hasOverlap(bounds, towns, definitionLookup)) {
            errors.add(BuildingPlacementError.OVERLAPS_EXISTING_BUILDING);
        }

        if (!outOfBounds && !unloadedChunk) {
            if (hasProtectedObstruction(definition, origin, rotation, terrain)) {
                errors.add(BuildingPlacementError.PROTECTED_OBSTRUCTION);
            }
            if (hasLateralObstruction(definition, origin, rotation, terrain)) {
                errors.add(BuildingPlacementError.LATERAL_OBSTRUCTION);
            }
            if (!BuildingFoundation.compute(definition, origin, rotation, terrain).fullySupported()) {
                errors.add(BuildingPlacementError.UNEVEN_TERRAIN);
            }
        }

        return new ValidationResult(errors);
    }

    private static boolean isOutOfWorldBounds(BoundingBox bounds, BuildingTerrainView terrain) {
        if (bounds.minY() < terrain.minY() || bounds.maxY() > terrain.maxY()) {
            return true;
        }
        int[] xs = {bounds.minX(), bounds.maxX()};
        int[] ys = {bounds.minY(), bounds.maxY()};
        int[] zs = {bounds.minZ(), bounds.maxZ()};
        for (int x : xs) {
            for (int y : ys) {
                for (int z : zs) {
                    if (!terrain.isInWorldBounds(new BlockPos(x, y, z))) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static boolean hasUnloadedChunk(BoundingBox bounds, BuildingTerrainView terrain) {
        int minChunkX = SectionPos.blockToSectionCoord(bounds.minX());
        int maxChunkX = SectionPos.blockToSectionCoord(bounds.maxX());
        int minChunkZ = SectionPos.blockToSectionCoord(bounds.minZ());
        int maxChunkZ = SectionPos.blockToSectionCoord(bounds.maxZ());
        for (int cx = minChunkX; cx <= maxChunkX; cx++) {
            for (int cz = minChunkZ; cz <= maxChunkZ; cz++) {
                if (!terrain.isChunkLoaded(cx, cz)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static void validateTownRules(
            BuildingDefinition definition,
            BlockPos origin,
            BoundingBox bounds,
            Collection<Town> towns,
            List<BuildingPlacementError> errors) {
        Town closest = findClosestTown(origin, towns);
        if (closest != null) {
            for (Town other : towns) {
                if (!other.id().equals(closest.id()) && footprintTouchesTown(bounds, other)) {
                    errors.add(BuildingPlacementError.TOWN_DISTANCE_CONFLICT);
                    break;
                }
            }
            if (!definition.canHaveMultiple()) {
                if (closest.isBuildingInProgress(definition.id())) {
                    errors.add(BuildingPlacementError.BUILDING_IN_PROGRESS);
                } else if (closest.hasBuilding(definition.id())
                        && !errors.contains(BuildingPlacementError.TOWN_DISTANCE_CONFLICT)) {
                    errors.add(BuildingPlacementError.TOWN_DISTANCE_CONFLICT);
                }
            }
        }
    }

    private static Town findClosestTown(BlockPos origin, Collection<Town> towns) {
        Town closest = null;
        double closestDistSqr = Double.MAX_VALUE;
        for (Town town : towns) {
            double distSqr = town.center().distSqr(origin);
            double maxRange = town.range();
            if (distSqr <= maxRange * maxRange && (closest == null || distSqr < closestDistSqr)) {
                closest = town;
                closestDistSqr = distSqr;
            }
        }
        return closest;
    }

    private static boolean footprintTouchesTown(BoundingBox bounds, Town town) {
        int y = bounds.minY();
        BlockPos[] corners = {
                new BlockPos(bounds.minX(), y, bounds.minZ()),
                new BlockPos(bounds.maxX(), y, bounds.minZ()),
                new BlockPos(bounds.minX(), y, bounds.maxZ()),
                new BlockPos(bounds.maxX(), y, bounds.maxZ())
        };
        for (BlockPos corner : corners) {
            if (town.isWithinRange(corner)) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasOverlap(
            BoundingBox candidateBounds,
            Collection<Town> towns,
            Function<Identifier, Optional<BuildingDefinition>> definitionLookup) {
        for (Town town : towns) {
            for (TownBuildingRecord existing : town.buildings()) {
                BoundingBox existingBounds = definitionLookup.apply(existing.buildingId())
                        .map(def -> def.worldBounds(existing.origin(), existing.rotation()))
                        .orElseGet(() -> new BoundingBox(existing.origin()));
                if (candidateBounds.intersects(existingBounds)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean hasProtectedObstruction(
            BuildingDefinition definition,
            BlockPos origin,
            Rotation rotation,
            BuildingTerrainView terrain) {
        for (BuildingTemplate.BlockEntry entry : definition.template().blocks()) {
            BlockPos worldPos = BuildingTemplate.transformPos(origin, entry.pos(), rotation);
            if (terrain.isProtected(worldPos, terrain.getBlockState(worldPos))) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasLateralObstruction(
            BuildingDefinition definition,
            BlockPos origin,
            Rotation rotation,
            BuildingTerrainView terrain) {
        int floorY = definition.groundFloorLocalY();
        for (BuildingTemplate.BlockEntry entry : definition.template().blocks()) {
            if (entry.pos().getY() <= floorY) {
                continue;
            }
            BlockPos worldPos = BuildingTemplate.transformPos(origin, entry.pos(), rotation);
            BlockState existing = terrain.getBlockState(worldPos);
            if (terrain.isSolidSupport(worldPos, existing)) {
                return true;
            }
        }
        return false;
    }
}
