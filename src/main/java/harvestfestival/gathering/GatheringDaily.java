package harvestfestival.gathering;

import harvestfestival.calendar.NewDayEvent;
import harvestfestival.calendar.Season;
import harvestfestival.calendar.SeasonService;
import harvestfestival.core.HfTags;
import harvestfestival.town.Town;
import harvestfestival.town.TownBuildingRecord;
import harvestfestival.town.TownSavedData;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Persistent daily seasonal wilderness gathering (Modo A):
 * caps active spawns per town and per chunk, refills gradually each day, keeps wood/rock until collected,
 * removes out-of-season flora on season change, and gently ages out old seasonal flora only.
 * Never force-loads unloaded chunks.
 */
public final class GatheringDaily {
    private GatheringDaily() {}

    public interface WorldOps {
        boolean isLoaded(BlockPos pos);

        Optional<Identifier> getBlockId(BlockPos pos);

        void setAir(BlockPos pos);

        BlockPos findSurfaceAirPos(int x, int z);

        boolean isValidGround(BlockPos groundPos);

        boolean isAir(BlockPos pos);

        boolean canSeeSky(BlockPos pos);

        boolean placeBlock(BlockPos pos, Identifier blockId);
    }

    public record TownCycleResult(
            boolean skippedUnloadedCenter,
            int cleanedCount,
            int prunedMissingCount,
            int preservedUnloadedCount,
            int spawnedCount,
            List<GatheringLocation> nextLocations) {}

    public static void onNewDay(NewDayEvent event) {
        long cycle = event.getCycle();
        GatheringRegistry.Table table = GatheringRegistry.INSTANCE.current();
        for (ServerLevel level : event.getServer().getAllLevels()) {
            Optional<Season> maybeSeason = SeasonService.get().getAgriculturalSeason(level);
            if (maybeSeason.isEmpty()) {
                continue;
            }
            GatheringSavedData gatheringData = GatheringSavedData.get(level);
            TownSavedData townData = TownSavedData.get(level);
            processDimension(
                    new ServerLevelWorldOps(level),
                    gatheringData,
                    townData.all(),
                    maybeSeason.get(),
                    table,
                    level.getRandom(),
                    cycle);
        }
    }

    /** Processes all towns in one dimension for a day cycle; idempotent when {@code cycle > 0} matches {@code lastProcessedCycle}. */
    public static boolean processDimension(
            WorldOps world,
            GatheringSavedData gatheringData,
            Collection<Town> towns,
            Season season,
            GatheringRegistry.Table table,
            RandomSource random,
            long cycle) {
        if (cycle > 0L && gatheringData.lastProcessedCycle() == cycle) {
            return false;
        }
        for (Town town : towns) {
            List<GatheringLocation> previous = gatheringData.locationsFor(town.id());
            TownCycleResult result = processTown(world, town, previous, season, table, random, cycle);
            if (!result.skippedUnloadedCenter()) {
                gatheringData.setLocationsFor(town.id(), result.nextLocations());
            }
        }
        if (cycle > 0L) {
            gatheringData.setLastProcessedCycle(cycle);
        }
        return true;
    }

    /** Runs reconciliation (prune missing, clean out-of-season/aged flora) and gradual daily refill without force-loading. */
    public static TownCycleResult processTown(
            WorldOps world,
            Town town,
            List<GatheringLocation> previousLocations,
            Season season,
            GatheringRegistry.Table table,
            RandomSource random,
            long currentCycle) {
        if (!world.isLoaded(town.center())) {
            return new TownCycleResult(true, 0, 0, previousLocations.size(), 0, previousLocations);
        }

        GatheringSettings settings = table.settings();
        boolean hasSeasonTable = table.hasAnyEntries(season);

        List<GatheringLocation> retained = new ArrayList<>();
        Map<Long, Integer> chunkCounts = new HashMap<>();
        int cleaned = 0;
        int prunedMissing = 0;
        int preservedUnloaded = 0;

        for (GatheringLocation loc : previousLocations) {
            long chunkKey = ChunkPos.pack(loc.pos());
            if (!world.isLoaded(loc.pos())) {
                retained.add(loc);
                chunkCounts.merge(chunkKey, 1, Integer::sum);
                preservedUnloaded++;
                continue;
            }
            Optional<Identifier> existing = world.getBlockId(loc.pos());
            if (existing.isEmpty() || !existing.get().equals(loc.blockId())) {
                // Player already collected or replaced this block; drop tracking without touching the world.
                prunedMissing++;
                continue;
            }
            boolean isSeasonal = loc.seasonal() || table.isSeasonalBlock(loc.blockId());
            if (hasSeasonTable && !table.isAllowedInSeason(loc.blockId(), season)) {
                world.setAir(loc.pos());
                cleaned++;
                continue;
            }
            if (isSeasonal
                    && settings.seasonalMaxAgeDays() > 0
                    && currentCycle > 0L
                    && loc.spawnedCycle() > 0L
                    && (currentCycle - loc.spawnedCycle()) >= settings.seasonalMaxAgeDays()) {
                world.setAir(loc.pos());
                cleaned++;
                continue;
            }
            GatheringLocation kept = (loc.spawnedCycle() <= 0L && currentCycle > 0L)
                    ? new GatheringLocation(loc.pos(), loc.blockId(), currentCycle, isSeasonal)
                    : loc;
            retained.add(kept);
            chunkCounts.merge(chunkKey, 1, Integer::sum);
        }

        GatheringRegistry.WeightedPool pool = table.pool(season);
        int remainingCapacity = Math.max(0, settings.maxActive() - retained.size());
        int targetSpawns = Math.min(settings.dailySpawns(), remainingCapacity);
        int spawned = 0;

        if (!pool.isEmpty() && targetSpawns > 0 && settings.maxAttempts() > 0) {
            List<BlockPos> buildingOrigins = town.buildings().stream()
                    .map(TownBuildingRecord::origin)
                    .toList();
            int maxDist = settings.maxDistance();
            int maxHalf = settings.maxHalf();
            int minDist = settings.minDistance();
            double minDistSqr = (double) minDist * (double) minDist;

            for (int i = 0; i < settings.maxAttempts() && spawned < targetSpawns; i++) {
                int x = town.center().getX() + maxHalf - random.nextInt(maxDist);
                int z = town.center().getZ() + maxHalf - random.nextInt(maxDist);
                BlockPos columnProbe = new BlockPos(x, town.center().getY(), z);
                if (!world.isLoaded(columnProbe)) {
                    continue;
                }
                long chunkKey = ChunkPos.pack(x >> 4, z >> 4);
                if (settings.maxPerChunk() > 0 && chunkCounts.getOrDefault(chunkKey, 0) >= settings.maxPerChunk()) {
                    continue;
                }
                BlockPos pos = world.findSurfaceAirPos(x, z);
                if (!world.isLoaded(pos)) {
                    continue;
                }
                if (!world.isValidGround(pos.below())
                        || !world.isAir(pos)
                        || !world.canSeeSky(pos)
                        || !isNotTooClose(pos, buildingOrigins, minDistSqr)) {
                    continue;
                }
                Optional<Identifier> chosen = pool.pick(random);
                if (chosen.isPresent() && world.placeBlock(pos, chosen.get())) {
                    boolean isSeasonal = table.isSeasonalBlock(chosen.get());
                    retained.add(new GatheringLocation(pos, chosen.get(), currentCycle, isSeasonal));
                    chunkCounts.merge(chunkKey, 1, Integer::sum);
                    spawned++;
                }
            }
        }

        return new TownCycleResult(false, cleaned, prunedMissing, preservedUnloaded, spawned, List.copyOf(retained));
    }

    public static boolean isNotTooClose(BlockPos pos, List<BlockPos> buildingOrigins, double minDistSqr) {
        if (minDistSqr <= 0.0D || buildingOrigins.isEmpty()) {
            return true;
        }
        for (BlockPos origin : buildingOrigins) {
            if (origin.distSqr(pos) < minDistSqr) {
                return false;
            }
        }
        return true;
    }

    private static final class ServerLevelWorldOps implements WorldOps {
        private final ServerLevel level;

        private ServerLevelWorldOps(ServerLevel level) {
            this.level = level;
        }

        @Override
        public boolean isLoaded(BlockPos pos) {
            return level.isLoaded(pos);
        }

        @Override
        public Optional<Identifier> getBlockId(BlockPos pos) {
            Block block = level.getBlockState(pos).getBlock();
            return Optional.ofNullable(BuiltInRegistries.BLOCK.getKey(block));
        }

        @Override
        public void setAir(BlockPos pos) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }

        @Override
        public BlockPos findSurfaceAirPos(int x, int z) {
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            return new BlockPos(x, y, z);
        }

        @Override
        public boolean isValidGround(BlockPos groundPos) {
            return level.getBlockState(groundPos).is(HfTags.GATHERING_SPAWN_SOIL);
        }

        @Override
        public boolean isAir(BlockPos pos) {
            return level.getBlockState(pos).isAir();
        }

        @Override
        public boolean canSeeSky(BlockPos pos) {
            return level.canSeeSky(pos);
        }

        @Override
        public boolean placeBlock(BlockPos pos, Identifier blockId) {
            Optional<Block> blockOpt = BuiltInRegistries.BLOCK.getOptional(blockId);
            if (blockOpt.isEmpty()) {
                return false;
            }
            BlockState state = blockOpt.get().defaultBlockState();
            return level.setBlock(pos, state, Block.UPDATE_CLIENTS);
        }
    }
}
