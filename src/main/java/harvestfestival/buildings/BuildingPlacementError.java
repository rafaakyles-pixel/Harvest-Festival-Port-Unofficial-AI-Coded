package harvestfestival.buildings;

import java.util.Locale;

/** Structured validation error codes returned when checking a building placement location. */
public enum BuildingPlacementError {
    UNKNOWN_BUILDING,
    WRONG_DIMENSION,
    OUT_OF_WORLD_BOUNDS,
    UNLOADED_CHUNK,
    TOWN_DISTANCE_CONFLICT,
    BUILDING_IN_PROGRESS,
    OVERLAPS_EXISTING_BUILDING,
    PROTECTED_OBSTRUCTION,
    LATERAL_OBSTRUCTION,
    UNEVEN_TERRAIN;

    public String translationKey() {
        return "harvestfestival.building.error." + name().toLowerCase(Locale.ROOT);
    }
}
