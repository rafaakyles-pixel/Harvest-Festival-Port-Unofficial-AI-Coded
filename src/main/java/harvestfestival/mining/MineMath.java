package harvestfestival.mining;

import harvestfestival.calendar.Season;
import java.util.Random;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Rotation;

/** Floor, section, hole, ore-chance, and Overworld return math matching original MiningHelper. */
public final class MineMath {
    public static final int WORLD_HEIGHT = 256;
    public static final int MAX_Y = WORLD_HEIGHT - 1;
    public static final int FLOOR_HEIGHT = 6;
    public static final int MAX_FLOORS = WORLD_HEIGHT / FLOOR_HEIGHT; // 42
    public static final int MAX_LOOP = WORLD_HEIGHT - FLOOR_HEIGHT; // 250
    public static final int CHUNK_BOUNDARY = 10;
    public static final int SECTION_SIZE = CHUNK_BOUNDARY * 16; // 160
    public static final int CEILING_Y = 251;

    public static final int COPPER_FLOOR = 0;
    public static final int SILVER_FLOOR = 43;
    public static final int GOLD_FLOOR = 85;
    public static final int MYSTRIL_FLOOR = 127;

    public static final int CHICK_FLOORS = 7;
    public static final int CHICKEN_FLOORS = 11;
    public static final int SHEEP_FLOORS = 13;
    public static final int COW_FLOORS = 17;

    /** Exact 29 fixed ladder-hole floors from MiningHelper.java:53-57. */
    public static final Set<Integer> HOLE_FLOORS = Set.of(
            21, 41,
            51, 61, 71, 81,
            90, 95, 100, 105, 110, 115, 120, 125,
            127, 129, 131, 133, 136, 140, 143, 145, 149, 150, 152, 156, 157, 163, 166
    );

    private MineMath() {}

    public static int getMineId(BlockPos pos) {
        return getMineId(pos.getZ() >> 4);
    }

    public static int getMineId(int chunkZ) {
        return Math.floorDiv(chunkZ, CHUNK_BOUNDARY);
    }

    public static int getFloor(BlockPos pos) {
        return getFloor(pos.getX() >> 4, pos.getY());
    }

    public static int getFloor(int chunkX, int posY) {
        int chunkIndex = Math.floorDiv(chunkX, CHUNK_BOUNDARY);
        int floorIndex = MAX_FLOORS - Math.floorDiv(posY, FLOOR_HEIGHT);
        return (chunkIndex * MAX_FLOORS) + floorIndex;
    }

    public static boolean isHoleFloor(int floor, Random rand) {
        return HOLE_FLOORS.contains(floor) || (floor > MYSTRIL_FLOOR && rand.nextInt(4) == 0);
    }

    public static boolean isFloorWithPortal(int floor) {
        return floor > 0 && (floor % MAX_FLOORS == 1 || floor % MAX_FLOORS == 0);
    }

    public static boolean isTopPortalFloor(int floor) {
        return floor > 0 && floor % MAX_FLOORS == 1;
    }

    public static int portalBaseYForFloor(int floor) {
        return (floor - 1) % MAX_FLOORS == 0 ? 247 : 1;
    }

    public static int sectionChunkXStart(int floor) {
        return Math.floorDiv(floor - 1, MAX_FLOORS) * CHUNK_BOUNDARY;
    }

    public static int sectionChunkZStart(int mineId) {
        return mineId * CHUNK_BOUNDARY;
    }

    public static long sectionIndex(int chunkX, int chunkY, int chunkZ) {
        int x = Math.floorDiv(chunkX, CHUNK_BOUNDARY);
        int y = Math.floorDiv(chunkY, FLOOR_HEIGHT);
        int z = Math.floorDiv(chunkZ, CHUNK_BOUNDARY);
        return BlockPos.asLong(x, y, z);
    }

    /** Exact ore spawn inverse-chance roll from MiningHelper.java:219-243 (lower = more ores). */
    public static int getOreChance(Season season, int floor, Random rand) {
        boolean winter = season == Season.WINTER;
        int lowerLimit = winter ? 6 : 8;
        int upperLimit = winter ? 14 : 18;
        int chance = winter ? 7 + rand.nextInt(9) : 10 + rand.nextInt(11);
        if (floor % COW_FLOORS == 0) {
            chance -= 5;
        } else if (floor % SHEEP_FLOORS == 0) {
            chance -= 3;
        } else if (floor % CHICKEN_FLOORS == 0) {
            chance -= 2;
        } else if (floor % CHICK_FLOORS == 0) {
            chance--;
        }
        if (chance >= upperLimit) {
            chance = upperLimit;
        }
        if (chance <= lowerLimit) {
            chance = lowerLimit;
        }
        return chance;
    }

    /** Safe Overworld return coordinate derived from {@code mine.front} matching TownTrackerServer.java:81-91. */
    public static BlockPos overworldReturnPos(BlockPos mineFrontPos, Rotation rotation) {
        Rotation effective = rotation == null ? Rotation.NONE : rotation;
        return switch (effective) {
            case NONE -> mineFrontPos.west(12).below(3);
            case CLOCKWISE_90 -> mineFrontPos.north(12).below(3);
            case CLOCKWISE_180 -> mineFrontPos.east(12).below(3);
            case COUNTERCLOCKWISE_90 -> mineFrontPos.south(12).below(3);
        };
    }

    /** Fallback Overworld return coordinate directly in front of the mining_hill portal from building origin. */
    public static BlockPos overworldReturnPosFromOrigin(BlockPos origin, Rotation rotation) {
        Rotation effective = rotation == null ? Rotation.NONE : rotation;
        return origin.offset(new BlockPos(3, 0, 10).rotate(effective));
    }

    /** Exact player yaw on returning to Overworld matching MiningHelper.java:149-157. */
    public static float overworldReturnYaw(Rotation rotation) {
        Rotation effective = rotation == null ? Rotation.NONE : rotation;
        return switch (effective) {
            case NONE -> 270.0F;
            case CLOCKWISE_90 -> 0.0F;
            case CLOCKWISE_180 -> 90.0F;
            case COUNTERCLOCKWISE_90 -> 180.0F;
        };
    }
}
