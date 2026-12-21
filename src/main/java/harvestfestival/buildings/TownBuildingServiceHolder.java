package harvestfestival.buildings;

import java.util.Objects;

final class TownBuildingServiceHolder {
    static final TownBuildingService DEFAULT = new DefaultTownBuildingService();
    private static volatile TownBuildingService active = DEFAULT;

    private TownBuildingServiceHolder() {}

    static TownBuildingService get() {
        return active;
    }

    static void register(TownBuildingService service) {
        active = Objects.requireNonNull(service, "TownBuildingService cannot be null");
    }

    static void reset() {
        active = DEFAULT;
    }
}
