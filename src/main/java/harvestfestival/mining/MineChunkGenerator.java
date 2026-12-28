package harvestfestival.mining;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import harvestfestival.calendar.Season;
import harvestfestival.calendar.SeasonService;
import harvestfestival.calendar.WorldCalendar;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;

/** Procedural chunk generator for harvestfestival:mine (42 floors per 10x10-chunk column). */
public final class MineChunkGenerator extends ChunkGenerator {
    public static final MapCodec<MineChunkGenerator> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            BiomeSource.CODEC.fieldOf("biome_source").forGetter(ChunkGenerator::getBiomeSource)
    ).apply(instance, MineChunkGenerator::new));

    private static final Set<MineChunkGenerator> ACTIVE_INSTANCES =
            Collections.synchronizedSet(Collections.newSetFromMap(new WeakHashMap<>()));

    private static final Direction[] HORIZONTAL_FACINGS = {
            Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST
    };

    private final ConcurrentHashMap<MineLayoutGenerator.SectionKey, MineLayoutGenerator.SectionColumn> sectionCache =
            new ConcurrentHashMap<>();

    public MineChunkGenerator(BiomeSource biomeSource) {
        super(biomeSource);
        ACTIVE_INSTANCES.add(this);
    }

    public static void clearAllCaches() {
        synchronized (ACTIVE_INSTANCES) {
            for (MineChunkGenerator generator : ACTIVE_INSTANCES) {
                generator.clearCache();
            }
        }
    }

    public void clearCache() {
        sectionCache.clear();
    }

    public int cachedSectionCount() {
        return sectionCache.size();
    }

    public MineLayoutGenerator.SectionColumn getOrGenerateSection(
            long seed, int sectionX, int mineId, Season season) {
        MineLayoutGenerator.SectionKey key = new MineLayoutGenerator.SectionKey(seed, sectionX, mineId);
        return sectionCache.computeIfAbsent(
                key, k -> MineLayoutGenerator.generateColumn(k.seed(), k.sectionX(), k.mineId(), season));
    }

    @Override
    protected MapCodec<? extends ChunkGenerator> codec() {
        return CODEC;
    }

    @Override
    public void applyCarvers(
            WorldGenRegion region,
            long seed,
            RandomState randomState,
            BiomeManager biomeManager,
            StructureManager structureManager,
            ChunkAccess chunk) {}

    @Override
    public void applyBiomeDecoration(WorldGenLevel level, ChunkAccess chunk, StructureManager structureManager) {}

    @Override
    public void spawnOriginalMobs(WorldGenRegion worldGenRegion) {}

    @Override
    public CompletableFuture<ChunkAccess> fillFromNoise(
            Blender blender,
            RandomState randomState,
            StructureManager structureManager,
            ChunkAccess centerChunk) {
        return CompletableFuture.completedFuture(centerChunk);
    }

    @Override
    public void buildSurface(
            WorldGenRegion region,
            StructureManager structureManager,
            RandomState randomState,
            ChunkAccess chunk) {
        ServerLevel level = region.getLevel();
        long seed = region.getSeed();
        Season season = SeasonService.get().getSeason(level);
        if (season == null) {
            season = Season.SPRING;
        }
        int chunkX = chunk.getPos().x();
        int chunkZ = chunk.getPos().z();
        MineSavedData mineData = MineSavedData.get(level);

        BlockState wallState = MiningContent.MINE_STONE.get().defaultBlockState();
        BlockState dirtState = MiningContent.MINE_DIRT.get().defaultBlockState();
        BlockState ladderBase = MiningContent.MINE_LADDER.get().defaultBlockState();
        BlockState ladderHoleState = MiningContent.MINE_LADDER_HOLE.get().defaultBlockState();
        BlockState airState = Blocks.AIR.defaultBlockState();

        BlockState[][][] buffer = new BlockState[16][MineMath.WORLD_HEIGHT][16];
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                for (int y = 0; y < MineMath.WORLD_HEIGHT; y++) {
                    buffer[x][y][z] = wallState;
                }
            }
        }

        if (chunkX >= 0 && chunkZ >= 0) {
            mineData.setChunkRegenDay(ChunkPos.pack(chunkX, chunkZ), WorldCalendar.get(level).elapsedDays());
            int sectionX = Math.floorDiv(chunkX, MineMath.CHUNK_BOUNDARY);
            int mineId = MineMath.getMineId(chunkZ);
            MineLayoutGenerator.SectionColumn column = getOrGenerateSection(seed, sectionX, mineId, season);
            int localChunkOffsetX = (chunkX % MineMath.CHUNK_BOUNDARY) * 16;
            int localChunkOffsetZ = (chunkZ % MineMath.CHUNK_BOUNDARY) * 16;
            Random rand = new Random(chunkX * 341873128712L + chunkZ * 132897987541L);

            boolean up = true;
            int been = 0;
            for (int chunkY = 0; chunkY < MineMath.MAX_LOOP; chunkY += MineMath.FLOOR_HEIGHT) {
                MineLayoutGenerator.FloorLayout floorLayout = column.floorByChunkY(chunkY);
                long mapIndex = MineMath.sectionIndex(chunkX, chunkY, chunkZ);
                rand.setSeed(mapIndex * seed);
                int floor = MineMath.getFloor(chunkX, chunkY);
                int height = rand.nextInt(3);

                for (int x = 0; x < 16; x++) {
                    for (int z = 0; z < 16; z++) {
                        MineLayoutGenerator.Cell cell = floorLayout.cell(localChunkOffsetX + x, localChunkOffsetZ + z);
                        if (cell == MineLayoutGenerator.Cell.FLOOR || cell == MineLayoutGenerator.Cell.ORE) {
                            BlockPos worldPos = new BlockPos((chunkX << 4) + x, chunkY + 1, (chunkZ << 4) + z);
                            placeCell(buffer, x, chunkY, z, cell, season, floor, worldPos, rand,
                                    wallState, dirtState, airState);
                            if (been >= 10 + rand.nextInt(16) && rand.nextInt(8) == 0) {
                                if (up) {
                                    height++;
                                } else {
                                    height--;
                                }
                                if (height > 2) {
                                    height = 2;
                                    up = false;
                                } else if (height < 0) {
                                    height = 0;
                                    up = true;
                                }
                                been = 0;
                            } else {
                                been++;
                            }

                            for (int k = 0; k < 3; k++) {
                                for (int x4 = -1; x4 <= 1; x4++) {
                                    for (int z4 = -1; z4 < 1; z4++) {
                                        if (x4 == z4) {
                                            continue;
                                        }
                                        int tx = x + x4;
                                        int tz = z + z4;
                                        for (Direction dir : HORIZONTAL_FACINGS) {
                                            int ox = clampLocal(tx + dir.getStepX());
                                            int oz = clampLocal(tz + dir.getStepZ());
                                            BlockState existing = buffer[ox][chunkY][oz];
                                            boolean match = cell == MineLayoutGenerator.Cell.FLOOR
                                                    ? existing.is(MiningContent.MINE_DIRT.get())
                                                    : existing.is(MiningContent.MINE_DIRT.get())
                                                            && !buffer[ox][Math.min(MineMath.MAX_Y, chunkY + 1)][oz].isAir();
                                            if (match && rand.nextBoolean()) {
                                                BlockPos smoothPos = new BlockPos(
                                                        (chunkX << 4) + clampLocal(tx),
                                                        chunkY + 1,
                                                        (chunkZ << 4) + clampLocal(tz));
                                                placeCell(buffer, tx, chunkY, tz, cell, season, floor, smoothPos, rand,
                                                        wallState, dirtState, airState);
                                                for (int y = 1; y <= MineMath.FLOOR_HEIGHT - 4; y++) {
                                                    setBuffer(buffer, tx, chunkY + y, tz, airState);
                                                }
                                                break;
                                            }
                                        }
                                    }
                                }
                            }

                            for (int y = 1; y <= MineMath.FLOOR_HEIGHT - 1 - height; y++) {
                                setBuffer(buffer, x, chunkY + y, z, airState);
                            }
                        }
                    }
                }

                // Place ladders rising from the floor below
                int belowY = chunkY - MineMath.FLOOR_HEIGHT;
                if (belowY >= 0) {
                    MineLayoutGenerator.FloorLayout belowLayout = column.floorByChunkY(belowY);
                    for (int x = 0; x < 16; x++) {
                        for (int z = 0; z < 16; z++) {
                            if (belowLayout.cell(localChunkOffsetX + x, localChunkOffsetZ + z)
                                    == MineLayoutGenerator.Cell.LADDER) {
                                Rotation rotation = Rotation.values()[rand.nextInt(Rotation.values().length)];
                                BlockState ladderState = ladderBase.rotate(rotation);
                                BlockState baseState = buffer[x][belowY][z];
                                if (!(baseState.getBlock() instanceof MineLadderBlock)
                                        && !baseState.is(MiningContent.MINE_LADDER_HOLE.get())) {
                                    setBuffer(buffer, x, belowY, z, dirtState);
                                }
                                for (int y = 1; y <= MineMath.FLOOR_HEIGHT; y++) {
                                    setBuffer(buffer, x, belowY + y, z, ladderState);
                                    setBuffer(buffer, x, belowY + y + 4, z, airState);
                                }
                                int upperFloor = MineMath.getFloor(chunkX, belowY + MineMath.FLOOR_HEIGHT);
                                if (MineMath.isHoleFloor(upperFloor, rand)) {
                                    setBuffer(buffer, x, belowY + MineMath.FLOOR_HEIGHT, z, ladderHoleState);
                                }
                            }
                        }
                    }
                }
            }

            // Close the ceiling solidly at y = 251..255
            for (int x = 0; x < 16; x++) {
                for (int z = 0; z < 16; z++) {
                    for (int y = MineMath.CEILING_Y; y <= MineMath.MAX_Y; y++) {
                        buffer[x][y][z] = wallState;
                    }
                }
            }

            // Place precomputed 1x2 portals on portal floors (1, 42, 43, 84, ...)
            for (int chunkY = 0; chunkY < MineMath.MAX_LOOP; chunkY += MineMath.FLOOR_HEIGHT) {
                MineLayoutGenerator.FloorLayout floorLayout = column.floorByChunkY(chunkY);
                if (!floorLayout.hasPortal()) {
                    continue;
                }
                int lx = floorLayout.portalX() - localChunkOffsetX;
                int lz = floorLayout.portalZ() - localChunkOffsetZ;
                if (lx >= 0 && lx < 16 && lz >= 0 && lz < 16) {
                    int floor = MineMath.getFloor(chunkX, chunkY);
                    int portalY = chunkY + 1;
                    int realX = (chunkX << 4) + lx;
                    int realZ = (chunkZ << 4) + lz;
                    placePortal1x2(buffer, lx, portalY, lz, floor == 1, floorLayout.portalAxisX());
                    ensurePortalClearance(buffer, floorLayout, lx, lz, localChunkOffsetX, localChunkOffsetZ,
                            chunkY, dirtState, airState, floorLayout.portalAxisX());
                    mineData.setPortalIfAbsent(mineId, floor, new BlockPos(realX, portalY, realZ));
                }
            }

            // Compute connected corner states for mine_dirt in a single pass
            MineDirtBlock dirtBlock = MiningContent.MINE_DIRT.get();
            for (int chunkY = 0; chunkY < MineMath.CEILING_Y; chunkY += MineMath.FLOOR_HEIGHT) {
                final int yLayer = chunkY;
                MineLayoutGenerator.FloorLayout floorLayout = column.floorByChunkY(yLayer);
                for (int x = 0; x < 16; x++) {
                    for (int z = 0; z < 16; z++) {
                        if (buffer[x][yLayer][z].is(dirtBlock)) {
                            BlockState connected = dirtBlock.computeConnectedState(pos -> {
                                int tx = pos.getX();
                                int tz = pos.getZ();
                                if (tx >= 0 && tx < 16 && tz >= 0 && tz < 16) {
                                    return buffer[tx][yLayer][tz].is(dirtBlock);
                                }
                                int sx = localChunkOffsetX + tx;
                                int sz = localChunkOffsetZ + tz;
                                return floorLayout.cell(sx, sz) != MineLayoutGenerator.Cell.WALL;
                            }, new BlockPos(x, yLayer, z));
                            buffer[x][yLayer][z] = connected;
                        }
                    }
                }
            }
        }

        // Commit buffer to chunk sections directly + create MinePortalBlockEntity instances
        MinePortalBlock portalBlock = MiningContent.MINE_PORTAL.get();
        Heightmap oceanFloor = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
        Heightmap worldSurface = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);
        int worldChunkX = chunkX << 4;
        int worldChunkZ = chunkZ << 4;
        int sectionCount = chunk.getSectionsCount();
        for (int sectionIdx = 0; sectionIdx < sectionCount; sectionIdx++) {
            LevelChunkSection section = chunk.getSection(sectionIdx);
            int baseY = sectionIdx * 16;
            for (int x = 0; x < 16; x++) {
                for (int z = 0; z < 16; z++) {
                    for (int ly = 0; ly < 16; ly++) {
                        int y = baseY + ly;
                        BlockState state = buffer[x][y][z];
                        section.setBlockState(x, ly, z, state, false);
                        if (state.is(portalBlock)) {
                            chunk.setBlockEntity(new MinePortalBlockEntity(
                                    new BlockPos(worldChunkX + x, y, worldChunkZ + z), state));
                        }
                    }
                }
            }
        }
        for (int x = 0; x < 16; x++) {
            for (int z = 0; z < 16; z++) {
                BlockState top = buffer[x][MineMath.MAX_Y][z];
                oceanFloor.update(x, MineMath.MAX_Y, z, top);
                worldSurface.update(x, MineMath.MAX_Y, z, top);
            }
        }
    }

    private static void placeCell(
            BlockState[][][] buffer,
            int rawX,
            int rawY,
            int rawZ,
            MineLayoutGenerator.Cell cell,
            Season season,
            int floor,
            BlockPos worldPos,
            Random rand,
            BlockState wallState,
            BlockState dirtState,
            BlockState airState) {
        int x = clampLocal(rawX);
        int y = clampY(rawY);
        int z = clampLocal(rawZ);
        if (cell == MineLayoutGenerator.Cell.ORE) {
            BlockState existing = buffer[x][y][z];
            if (!(existing.getBlock() instanceof MineLadderBlock)
                    && !existing.is(MiningContent.MINE_PORTAL.get())) {
                buffer[x][y][z] = dirtState;
                int aboveY = clampY(y + 1);
                if (!(buffer[x][aboveY][z].getBlock() instanceof MineLadderBlock)) {
                    MineOreRegistry.INSTANCE.pickBlockState(season, floor, worldPos, rand)
                            .ifPresent(oreState -> buffer[x][aboveY][z] = oreState);
                }
            }
        } else if (cell == MineLayoutGenerator.Cell.FLOOR) {
            setBuffer(buffer, x, y, z, dirtState);
        } else {
            setBuffer(buffer, x, y, z, wallState);
        }
    }

    private static void setBuffer(BlockState[][][] buffer, int rawX, int rawY, int rawZ, BlockState state) {
        int x = clampLocal(rawX);
        int y = clampY(rawY);
        int z = clampLocal(rawZ);
        if (state.is(MiningContent.MINE_PORTAL.get())) {
            buffer[x][y][z] = state;
            return;
        }
        if (state.isAir() && isIrreplaceableByAir(buffer[x][y][z])) {
            return;
        }
        buffer[x][y][z] = state;
    }

    static boolean isIrreplaceableByAir(BlockState state) {
        return !state.isAir()
                && !state.is(MiningContent.MINE_STONE.get())
                && !state.is(MiningContent.MINE_DIRT.get())
                && !state.is(MiningContent.MINE_LADDER_HOLE.get())
                && !(state.getBlock() instanceof MineLadderBlock);
    }

    private static void ensurePortalClearance(
            BlockState[][][] buffer,
            MineLayoutGenerator.FloorLayout floorLayout,
            int lx,
            int lz,
            int localChunkOffsetX,
            int localChunkOffsetZ,
            int chunkY,
            BlockState dirtState,
            BlockState airState,
            boolean isAxisX) {
        int[][] offsets = isAxisX ? new int[][]{{0, -1}, {0, 1}} : new int[][]{{-1, 0}, {1, 0}};
        for (int[] off : offsets) {
            int sx = localChunkOffsetX + lx + off[0];
            int sz = localChunkOffsetZ + lz + off[1];
            if (floorLayout.cell(sx, sz) != MineLayoutGenerator.Cell.WALL) {
                int nx = lx + off[0];
                int nz = lz + off[1];
                if (nx >= 0 && nx < 16 && nz >= 0 && nz < 16) {
                    buffer[nx][chunkY][nz] = dirtState;
                    if (!buffer[nx][chunkY + 1][nz].is(MiningContent.MINE_PORTAL.get())) {
                        buffer[nx][chunkY + 1][nz] = airState;
                    }
                    if (!buffer[nx][chunkY + 2][nz].is(MiningContent.MINE_PORTAL.get())) {
                        buffer[nx][chunkY + 2][nz] = airState;
                    }
                }
            }
        }
    }

    static void placePortal1x2(BlockState[][][] buffer, int x, int y, int z, boolean exitPortal, boolean isAxisX) {
        BlockState state = MiningContent.MINE_PORTAL.get().defaultBlockState()
                .setValue(MinePortalBlock.KIND, exitPortal ? MinePortalBlock.PortalKind.EXIT : MinePortalBlock.PortalKind.INTERNAL)
                .setValue(MinePortalBlock.AXIS, isAxisX ? Direction.Axis.X : Direction.Axis.Z);
        setBuffer(buffer, x, y, z, state);
        setBuffer(buffer, x, y + 1, z, state);
    }

    static boolean isXLineWall(BlockState[][][] buffer, int x, int y, int z, Block wallBlock) {
        return x + 1 < 16 && x - 1 >= 0
                && buffer[x][y][z].is(wallBlock)
                && buffer[x + 1][y][z].is(wallBlock)
                && buffer[x - 1][y][z].is(wallBlock);
    }

    static boolean isXLineAir(BlockState[][][] buffer, int x, int y, int z) {
        return (z + 1 < 16
                        && buffer[x][y][z + 1].isAir()
                        && buffer[x + 1][y][z + 1].isAir()
                        && buffer[x - 1][y][z + 1].isAir())
                || (z - 1 >= 0
                        && buffer[x][y][z - 1].isAir()
                        && buffer[x + 1][y][z - 1].isAir()
                        && buffer[x - 1][y][z - 1].isAir());
    }

    static boolean isZLineWall(BlockState[][][] buffer, int x, int y, int z, Block wallBlock) {
        return z + 1 < 16 && z - 1 >= 0
                && buffer[x][y][z].is(wallBlock)
                && buffer[x][y][z + 1].is(wallBlock)
                && buffer[x][y][z - 1].is(wallBlock);
    }

    /** Fixes original MiningChunk.java:244 bug where {@code x - 1 >= 16} was always false. */
    static boolean isZLineAir(BlockState[][][] buffer, int x, int y, int z) {
        return (x + 1 < 16
                        && buffer[x + 1][y][z].isAir()
                        && buffer[x + 1][y][z + 1].isAir()
                        && buffer[x + 1][y][z - 1].isAir())
                || (x - 1 >= 0
                        && buffer[x - 1][y][z].isAir()
                        && buffer[x - 1][y][z + 1].isAir()
                        && buffer[x - 1][y][z - 1].isAir());
    }

    private static int clampLocal(int value) {
        return Math.max(0, Math.min(15, value));
    }

    private static int clampY(int value) {
        return Math.max(0, Math.min(MineMath.MAX_Y, value));
    }

    @Override
    public int getMinY() {
        return 0;
    }

    @Override
    public int getGenDepth() {
        return MineMath.WORLD_HEIGHT;
    }

    @Override
    public int getSeaLevel() {
        return 0;
    }

    @Override
    public int getBaseHeight(
            int x,
            int z,
            Heightmap.Types type,
            LevelHeightAccessor heightAccessor,
            RandomState randomState) {
        return MineMath.WORLD_HEIGHT;
    }

    @Override
    public NoiseColumn getBaseColumn(
            int x,
            int z,
            LevelHeightAccessor heightAccessor,
            RandomState randomState) {
        BlockState[] column = new BlockState[heightAccessor.getHeight()];
        BlockState wall = MiningContent.MINE_STONE.get().defaultBlockState();
        for (int i = 0; i < column.length; i++) {
            column[i] = wall;
        }
        return new NoiseColumn(heightAccessor.getMinY(), column);
    }

    @Override
    public void addDebugScreenInfo(List<String> result, RandomState randomState, BlockPos feetPos) {
        int floor = MineMath.getFloor(feetPos);
        int mineId = MineMath.getMineId(feetPos);
        result.add("HF Mine: id=" + mineId + " floor=" + floor);
    }
}
