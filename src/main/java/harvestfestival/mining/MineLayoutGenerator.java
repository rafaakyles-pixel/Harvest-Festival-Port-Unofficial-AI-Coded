package harvestfestival.mining;

import harvestfestival.calendar.Season;
import java.util.Random;
import net.minecraft.core.Direction;

/** Pure, deterministic, thread-safe 10x10-chunk (160x160) mine column layout generator matching MiningChunk. */
public final class MineLayoutGenerator {
    public enum Cell {
        WALL,
        FLOOR,
        ORE,
        LADDER
    }

    public record SectionKey(long seed, int sectionX, int mineId) {}

    public record FloorLayout(
            Cell[][] cells,
            int ladderX,
            int ladderZ,
            int portalX,
            int portalZ,
            boolean portalAxisX) {
        public Cell cell(int localX, int localZ) {
            if (localX < 0 || localX >= MineMath.SECTION_SIZE || localZ < 0 || localZ >= MineMath.SECTION_SIZE) {
                return Cell.WALL;
            }
            return cells[localX][localZ];
        }

        public boolean hasPortal() {
            return portalX >= 0 && portalZ >= 0;
        }
    }

    public record SectionColumn(SectionKey key, FloorLayout[] floors) {
        /** Number of floors in a column (42, indexed by floorIndex = chunkY / FLOOR_HEIGHT, 0..41). */
        public FloorLayout floorByChunkY(int chunkY) {
            return floors[chunkY / MineMath.FLOOR_HEIGHT];
        }

        public Cell cellAt(int sectionLocalX, int chunkY, int sectionLocalZ) {
            int idx = chunkY / MineMath.FLOOR_HEIGHT;
            if (idx < 0 || idx >= floors.length) {
                return Cell.WALL;
            }
            return floors[idx].cell(sectionLocalX, sectionLocalZ);
        }
    }

    private MineLayoutGenerator() {}

    public static SectionColumn generateColumn(long seed, int sectionX, int mineId, Season season) {
        int floorCount = MineMath.MAX_FLOORS;
        FloorLayout[] layouts = new FloorLayout[floorCount];
        Season effectiveSeason = season == null ? Season.SPRING : season;
        int prevLadderX = -1;
        int prevLadderZ = -1;
        int baseChunkX = sectionX * MineMath.CHUNK_BOUNDARY;
        int baseChunkZ = mineId * MineMath.CHUNK_BOUNDARY;
        for (int idx = 0; idx < floorCount; idx++) {
            int chunkY = idx * MineMath.FLOOR_HEIGHT;
            int floor = MineMath.getFloor(baseChunkX, chunkY);
            long mapIndex = MineMath.sectionIndex(baseChunkX, chunkY, baseChunkZ);
            FloorLayout layout = generateFloor(seed, mapIndex, floor, effectiveSeason, prevLadderX, prevLadderZ);
            layouts[idx] = layout;
            prevLadderX = layout.ladderX();
            prevLadderZ = layout.ladderZ();
        }
        return new SectionColumn(new SectionKey(seed, sectionX, mineId), layouts);
    }

    static FloorLayout generateFloor(
            long seed,
            long mapIndex,
            int floor,
            Season season,
            int prevLadderX,
            int prevLadderZ) {
        int size = MineMath.SECTION_SIZE;
        Cell[][] map = new Cell[size][size];
        for (int x = 0; x < size; x++) {
            for (int z = 0; z < size; z++) {
                map[x][z] = Cell.WALL;
            }
        }

        Random rand = new Random(mapIndex * seed);
        boolean hasLadder = false;
        int ladderX = -1;
        int ladderZ = -1;

        int startX = 15 + rand.nextInt(75);
        int endX = 15 + rand.nextInt(75);
        int startZ = 15 + rand.nextInt(75);
        int endZ = 15 + rand.nextInt(75);
        int ladderDistance = 5 + rand.nextInt(20);
        int differenceMin = 5 + rand.nextInt(15);
        int endDistance = (differenceMin * 3) - 1;
        int maxLoop = 1 + rand.nextInt(5);
        int endChangeChanceX = 10 + rand.nextInt(15);
        int endChangeChanceZ = 10 + rand.nextInt(15);
        int changeMinX = 10 + rand.nextInt(25);
        int changeMinZ = 10 + rand.nextInt(25);
        int randXChange = 5 + rand.nextInt(30);
        int randZChange = 5 + rand.nextInt(30);
        int randXTime = 7 + rand.nextInt(10);
        int randZTime = 7 + rand.nextInt(10);
        int radius = 1 + rand.nextInt(3);
        int oreChance = MineMath.getOreChance(season, floor, rand);

        boolean first = true;
        for (int k = 0; k < maxLoop; k++) {
            if (first) {
                first = false;
            } else {
                startX = endX;
                startZ = endZ;
            }

            int diffX = Math.abs(startX - endX);
            int diffZ = Math.abs(startZ - endZ);
            int tries = 0;
            while ((endX == endZ || diffX < differenceMin || diffZ < differenceMin) && tries++ < 1024) {
                endX = rand.nextInt(endDistance);
                endZ = rand.nextInt(endDistance);
                diffX = Math.abs(startX - endX);
                diffZ = Math.abs(startZ - endZ);
            }

            if (prevLadderX >= 0 && prevLadderZ >= 0) {
                startX = prevLadderX;
                startZ = prevLadderZ;
            }

            map[startX][startZ] = Cell.FLOOR;
            float maxRadiusSq = (radius + 0.50F) * (radius + 0.50F);
            for (int i = -radius; i <= radius; i++) {
                for (int l = -radius; l <= radius; l++) {
                    if (i * i + l * l >= maxRadiusSq) {
                        continue;
                    }
                    int x2 = clamp(startX + i);
                    int z2 = clamp(startZ + l);
                    map[x2][z2] = rand.nextInt(oreChance) == 0 ? Cell.ORE : Cell.FLOOR;
                }
            }

            int x = startX;
            int z = startZ;
            int sameXTime = 0;
            int sameZTime = 0;
            int stepLimit = 10000;
            while ((x != endX || z != endZ) && stepLimit-- > 0) {
                int option = rand.nextInt(4);
                if (option == 0 && x < endX) {
                    x++;
                } else if (option == 1 && x > endX) {
                    x--;
                } else if (option == 2 && z < endZ) {
                    z++;
                } else if (option == 3 && z > endZ) {
                    z--;
                }

                int cx = clamp(x);
                int cz = clamp(z);
                if (map[cx][cz] != Cell.LADDER) {
                    map[cx][cz] = rand.nextInt(oreChance) == 0 ? Cell.ORE : Cell.FLOOR;
                }

                option = rand.nextInt(16);
                if (option == 0 && x > endX) {
                    x++;
                } else if (option == 1 && x < endX) {
                    x--;
                } else if (option == 2 && z > endZ) {
                    z++;
                } else if (option == 3 && z < endZ) {
                    z--;
                }

                cx = clamp(x);
                cz = clamp(z);
                if (map[cx][cz] != Cell.LADDER) {
                    map[cx][cz] = rand.nextInt(oreChance) == 0 ? Cell.ORE : Cell.FLOOR;
                }

                boolean regenEndX = false;
                boolean regenEndZ = false;
                if (x == endX) {
                    sameXTime++;
                    if (sameXTime >= randXTime) {
                        sameXTime = 0;
                        regenEndX = true;
                    }
                }
                if (z == endZ) {
                    sameZTime++;
                    if (sameZTime >= randZTime) {
                        sameZTime = 0;
                        regenEndZ = true;
                    }
                }
                if (regenEndX || rand.nextInt(endChangeChanceX) == 0) {
                    endX = changeMinX + rand.nextInt(randXChange);
                }
                if (regenEndZ || rand.nextInt(endChangeChanceZ) == 0) {
                    endZ = changeMinZ + rand.nextInt(randZChange);
                }

                int x2 = clamp(x);
                int z2 = clamp(z);
                for (Direction dir : Direction.Plane.HORIZONTAL) {
                    int nx = x + dir.getStepX();
                    int nz = z + dir.getStepZ();
                    if (nx < 0 || nx >= size || nz < 0 || nz >= size) {
                        continue;
                    }
                    Cell neighbor = map[nx][nz];
                    if (neighbor == Cell.FLOOR || neighbor == Cell.ORE) {
                        int wStart = rand.nextInt(2);
                        int wEnd = rand.nextInt(2);
                        int lStart = rand.nextInt(2);
                        int lEnd = rand.nextInt(2);
                        for (int x4 = -wStart; x4 <= wEnd; x4++) {
                            for (int z4 = -lStart; z4 <= lEnd; z4++) {
                                if (x4 != z4) {
                                    int tx = clamp(x2 + x4);
                                    int tz = clamp(z2 + z4);
                                    if (map[tx][tz] != Cell.LADDER) {
                                        map[tx][tz] = rand.nextInt(oreChance) == 0 ? Cell.ORE : Cell.FLOOR;
                                        diffX = Math.abs(startX - x);
                                        diffZ = Math.abs(startZ - z);
                                        if ((diffX >= ladderDistance || diffZ >= ladderDistance) && !hasLadder) {
                                            map[tx][tz] = Cell.LADDER;
                                            for (int x5 = -1; x5 <= 1; x5++) {
                                                for (int z5 = -1; z5 <= 1; z5++) {
                                                    int fx = clamp(tx + x5);
                                                    int fz = clamp(tz + z5);
                                                    if (map[fx][fz] != Cell.LADDER) {
                                                        map[fx][fz] = Cell.FLOOR;
                                                    }
                                                }
                                            }
                                            ladderX = tx;
                                            ladderZ = tz;
                                            hasLadder = true;
                                        }
                                    }
                                }
                            }
                        }
                        break;
                    }
                }
            }

            if (!hasLadder && k == maxLoop - 1) {
                map[startX][startZ] = Cell.LADDER;
                ladderX = startX;
                ladderZ = startZ;
                hasLadder = true;
            }
        }

        int portalX = -1;
        int portalZ = -1;
        boolean portalAxisX = false;
        if (MineMath.isFloorWithPortal(floor)) {
            int[] chosen = choosePortalPosition(map, ladderX, ladderZ);
            portalX = chosen[0];
            portalZ = chosen[1];
            portalAxisX = chosen[2] == 1;
        }

        return new FloorLayout(map, ladderX, ladderZ, portalX, portalZ, portalAxisX);
    }

    /** Chooses a deterministic wall cell for a 1x2 portal: {portalX, portalZ, isAxisX(1/0)}. */
    private static int[] choosePortalPosition(Cell[][] map, int ladderX, int ladderZ) {
        int size = MineMath.SECTION_SIZE;
        // Pass 1: 3-wide straight wall with 3-wide open space in front, inside a single chunk interior
        for (int pass = 0; pass < 2; pass++) {
            boolean interiorOnly = pass == 0;
            for (int x = 1; x < size - 1; x++) {
                if (interiorOnly && (x % 16 == 0 || x % 16 == 15)) {
                    continue;
                }
                for (int z = 1; z < size - 1; z++) {
                    if (interiorOnly && (z % 16 == 0 || z % 16 == 15)) {
                        continue;
                    }
                    if (map[x][z] != Cell.WALL) {
                        continue;
                    }
                    // Wall along X (axis=X), opening along Z
                    if (map[x - 1][z] == Cell.WALL && map[x + 1][z] == Cell.WALL) {
                        boolean northOpen = map[x - 1][z - 1] != Cell.WALL
                                && map[x][z - 1] != Cell.WALL
                                && map[x + 1][z - 1] != Cell.WALL;
                        boolean southOpen = map[x - 1][z + 1] != Cell.WALL
                                && map[x][z + 1] != Cell.WALL
                                && map[x + 1][z + 1] != Cell.WALL;
                        if (northOpen || southOpen) {
                            return new int[]{x, z, 1};
                        }
                    }
                    // Wall along Z (axis=Z), opening along X
                    if (map[x][z - 1] == Cell.WALL && map[x][z + 1] == Cell.WALL) {
                        boolean westOpen = map[x - 1][z - 1] != Cell.WALL
                                && map[x - 1][z] != Cell.WALL
                                && map[x - 1][z + 1] != Cell.WALL;
                        boolean eastOpen = map[x + 1][z - 1] != Cell.WALL
                                && map[x + 1][z] != Cell.WALL
                                && map[x + 1][z + 1] != Cell.WALL;
                        if (westOpen || eastOpen) {
                            return new int[]{x, z, 0};
                        }
                    }
                }
            }
        }
        // Pass 2: any single WALL cell adjacent to an open floor/ore cell
        for (int x = 1; x < size - 1; x++) {
            for (int z = 1; z < size - 1; z++) {
                if (map[x][z] != Cell.WALL) {
                    continue;
                }
                if (map[x][z - 1] != Cell.WALL || map[x][z + 1] != Cell.WALL) {
                    return new int[]{x, z, 1};
                }
                if (map[x - 1][z] != Cell.WALL || map[x + 1][z] != Cell.WALL) {
                    return new int[]{x, z, 0};
                }
            }
        }
        // Guaranteed fallback near ladder (or section interior)
        int fx = clamp(ladderX >= 0 ? ladderX + 1 : 8);
        int fz = clamp(ladderZ >= 0 ? ladderZ : 8);
        if (fx == ladderX && fz == ladderZ) {
            fx = clamp(ladderX - 1);
        }
        return new int[]{fx, fz, 0};
    }

    private static int clamp(int value) {
        return Math.max(0, Math.min(MineMath.SECTION_SIZE - 1, value));
    }
}
