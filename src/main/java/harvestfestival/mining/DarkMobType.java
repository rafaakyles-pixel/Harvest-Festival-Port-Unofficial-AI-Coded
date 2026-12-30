package harvestfestival.mining;

/** Spawn and identity parameters for Harvest Festival dark mine creatures matching EntityDark*.java. */
public enum DarkMobType {
    COW("dark_cow", MineMath.MYSTRIL_FLOOR, -8, MineMath.COW_FLOORS, 32.0D, 1),
    SHEEP("dark_sheep", MineMath.GOLD_FLOOR, 6, MineMath.SHEEP_FLOORS, 24.0D, 1),
    CHICKEN("dark_chicken", MineMath.SILVER_FLOOR, 1, MineMath.CHICKEN_FLOORS, 16.0D, 1),
    CHICK("dark_chick", 10, -3, MineMath.CHICK_FLOORS, 16.0D, 2);

    private final String id;
    private final int minFloor;
    private final int floorOffset;
    private final int floorModulus;
    private final double densityRadius;
    private final int maxNearbyExclusive;

    DarkMobType(
            String id,
            int minFloor,
            int floorOffset,
            int floorModulus,
            double densityRadius,
            int maxNearbyExclusive) {
        this.id = id;
        this.minFloor = minFloor;
        this.floorOffset = floorOffset;
        this.floorModulus = floorModulus;
        this.densityRadius = densityRadius;
        this.maxNearbyExclusive = maxNearbyExclusive;
    }

    public String id() {
        return this.id;
    }

    public int minFloor() {
        return this.minFloor;
    }

    public int floorOffset() {
        return this.floorOffset;
    }

    public int floorModulus() {
        return this.floorModulus;
    }

    public double densityRadius() {
        return this.densityRadius;
    }

    public int maxNearbyExclusive() {
        return this.maxNearbyExclusive;
    }
}
