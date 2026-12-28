package harvestfestival.mining;

import harvestfestival.calendar.NewDayEvent;
import harvestfestival.calendar.Season;
import harvestfestival.calendar.SeasonService;
import harvestfestival.calendar.WorldCalendar;
import harvestfestival.core.HfCore;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.OptionalLong;
import java.util.Random;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Daily regeneration of ore nodes and weeds inside {@code harvestfestival:mine} without chunk force-loading.
 * Matches original {@code MiningDaily}: clears regenerable nodes at {@code y = loopY + 1} (0..246, step 6)
 * and repopulates air cells resting on {@code mine_dirt} using {@link MineMath#getOreChance} and {@link MineOreRegistry}.
 */
public final class MiningDaily {
    public static final Identifier WEED_BLOCK_ID = Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "weed");

    private static final WeakHashMap<ServerLevel, Set<LevelChunk>> LOADED_CHUNKS = new WeakHashMap<>();
    private static final Set<LevelChunk> PENDING_LOAD_REGEN = ConcurrentHashMap.newKeySet();

    public record RegenStats(int cleared, int spawned) {}

    public interface ChunkGrid {
        BlockState get(int localX, int y, int localZ);

        void set(int localX, int y, int localZ, BlockState state);
    }

    private MiningDaily() {}

    public static void onChunkLoad(ChunkEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel level
                && MiningDimension.isMine(level)
                && event.getChunk() instanceof LevelChunk chunk) {
            LOADED_CHUNKS.computeIfAbsent(level, ignored -> Collections.newSetFromMap(new WeakHashMap<>())).add(chunk);
            PENDING_LOAD_REGEN.add(chunk);
        }
    }

    public static void onChunkUnload(ChunkEvent.Unload event) {
        if (event.getChunk() instanceof LevelChunk chunk) {
            PENDING_LOAD_REGEN.remove(chunk);
            if (event.getLevel() instanceof ServerLevel level) {
                Set<LevelChunk> set = LOADED_CHUNKS.get(level);
                if (set != null) {
                    set.remove(chunk);
                }
            }
        }
    }

    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) {
            Set<LevelChunk> removed = LOADED_CHUNKS.remove(level);
            if (removed != null) {
                PENDING_LOAD_REGEN.removeAll(removed);
            }
        }
    }

    public static void onServerStopped(ServerStoppedEvent event) {
        MinecraftServer server = event.getServer();
        LOADED_CHUNKS.entrySet().removeIf(entry -> {
            if (entry.getKey().getServer() == server) {
                PENDING_LOAD_REGEN.removeAll(entry.getValue());
                return true;
            }
            return false;
        });
        PENDING_LOAD_REGEN.removeIf(
                chunk -> chunk.getLevel() instanceof ServerLevel level && level.getServer() == server);
    }

    public static void onServerTick(ServerTickEvent.Post event) {
        if (PENDING_LOAD_REGEN.isEmpty()) {
            return;
        }
        MinecraftServer server = event.getServer();
        List<LevelChunk> snapshot = new ArrayList<>(PENDING_LOAD_REGEN);
        for (LevelChunk chunk : snapshot) {
            if (!(chunk.getLevel() instanceof ServerLevel level) || level.getServer() != server) {
                continue;
            }
            if (!MiningDimension.isMine(level)) {
                PENDING_LOAD_REGEN.remove(chunk);
                continue;
            }
            ChunkPos pos = chunk.getPos();
            if (level.getChunkSource().getChunkNow(pos.x(), pos.z()) != chunk) {
                continue;
            }
            PENDING_LOAD_REGEN.remove(chunk);
            if (pos.x() < 0 || pos.z() < 0) {
                continue;
            }
            long currentDay = WorldCalendar.get(level).elapsedDays();
            long chunkKey = ChunkPos.pack(pos.x(), pos.z());
            MineSavedData data = MineSavedData.get(level);
            OptionalLong lastDay = data.getChunkRegenDay(chunkKey);
            if (lastDay.isEmpty()) {
                data.setChunkRegenDay(chunkKey, currentDay);
            } else if (lastDay.getAsLong() < currentDay) {
                Season season = SeasonService.get().getSeason(level);
                regenerateLiveChunk(level, chunk, season);
                data.setChunkRegenDay(chunkKey, currentDay);
            }
        }
    }

    public static void onNewDay(NewDayEvent event) {
        MinecraftServer server = event.getServer();
        ServerLevel mineLevel = server.getLevel(MiningDimension.DIMENSION);
        if (mineLevel == null) {
            return;
        }
        Set<LevelChunk> tracked = LOADED_CHUNKS.get(mineLevel);
        if (tracked == null || tracked.isEmpty()) {
            return;
        }
        long currentDay = event.getCurrentDate().elapsedDays();
        Season season = event.getCurrentDate().season();
        MineSavedData data = MineSavedData.get(mineLevel);

        List<LevelChunk> snapshot = new ArrayList<>(tracked);
        for (LevelChunk chunk : snapshot) {
            ChunkPos pos = chunk.getPos();
            if (pos.x() < 0 || pos.z() < 0) {
                PENDING_LOAD_REGEN.remove(chunk);
                continue;
            }
            if (mineLevel.getChunkSource().getChunkNow(pos.x(), pos.z()) != chunk) {
                continue;
            }
            PENDING_LOAD_REGEN.remove(chunk);
            long chunkKey = ChunkPos.pack(pos.x(), pos.z());
            OptionalLong lastDay = data.getChunkRegenDay(chunkKey);
            if (lastDay.isEmpty() || lastDay.getAsLong() < currentDay) {
                regenerateLiveChunk(mineLevel, chunk, season);
                data.setChunkRegenDay(chunkKey, currentDay);
            }
        }
    }

    /** True iff the block is a regenerable mine ore node (all 12 OreBlocks incl. OreRockBlock variants) or HF weed. */
    public static boolean isRegenerableNode(BlockState state) {
        if (state == null || state.isAir()) {
            return false;
        }
        Block block = state.getBlock();
        return block instanceof OreBlock || WEED_BLOCK_ID.equals(BuiltInRegistries.BLOCK.getKey(block));
    }

    public static RegenStats regenerateLiveChunk(ServerLevel level, LevelChunk chunk, Season season) {
        ChunkPos pos = chunk.getPos();
        int baseX = pos.getMinBlockX();
        int baseZ = pos.getMinBlockZ();
        Random rand = new Random(level.getRandom().nextLong());
        BlockPos.MutableBlockPos mutable = new BlockPos.MutableBlockPos();
        return regenerateChunk(pos.x(), pos.z(), season, rand, new ChunkGrid() {
            @Override
            public BlockState get(int localX, int y, int localZ) {
                mutable.set(baseX + localX, y, baseZ + localZ);
                return chunk.getBlockState(mutable);
            }

            @Override
            public void set(int localX, int y, int localZ, BlockState state) {
                mutable.set(baseX + localX, y, baseZ + localZ);
                level.setBlock(mutable, state, Block.UPDATE_CLIENTS);
            }
        });
    }

    /** Pure regeneration pass over a single 16x16 mine chunk (testable without a live ServerLevel). */
    public static RegenStats regenerateChunk(
            int chunkX, int chunkZ, Season season, Random rand, ChunkGrid grid) {
        Season effectiveSeason = season == null ? Season.SPRING : season;
        BlockState air = Blocks.AIR.defaultBlockState();
        Block dirtBlock = MiningContent.MINE_DIRT.get();
        int cleared = 0;

        // Pass 1: remove all regenerable ore nodes and weeds at y = loopY + 1 (0..246, step 6)
        for (int loopY = 0; loopY < MineMath.MAX_LOOP; loopY += MineMath.FLOOR_HEIGHT) {
            int y = loopY + 1;
            for (int x = 0; x < 16; x++) {
                for (int z = 0; z < 16; z++) {
                    BlockState existing = grid.get(x, y, z);
                    if (isRegenerableNode(existing)) {
                        grid.set(x, y, z, air);
                        cleared++;
                    }
                }
            }
        }

        // Pass 2: repopulate air cells directly above mine_dirt using floor- and season-aware ore weights
        int spawned = 0;
        for (int loopY = 0; loopY < MineMath.MAX_LOOP; loopY += MineMath.FLOOR_HEIGHT) {
            int floor = MineMath.getFloor(chunkX, loopY);
            int oreChance = MineMath.getOreChance(effectiveSeason, floor, rand);
            int y = loopY + 1;
            for (int x = 0; x < 16; x++) {
                for (int z = 0; z < 16; z++) {
                    if (grid.get(x, y, z).isAir()
                            && grid.get(x, loopY, z).is(dirtBlock)
                            && rand.nextInt(oreChance) == 0) {
                        BlockPos worldPos = new BlockPos((chunkX << 4) + x, y, (chunkZ << 4) + z);
                        var picked = MineOreRegistry.INSTANCE.pickBlockState(effectiveSeason, floor, worldPos, rand);
                        if (picked.isPresent()) {
                            grid.set(x, y, z, picked.get());
                            spawned++;
                        }
                    }
                }
            }
        }

        return new RegenStats(cleared, spawned);
    }

    /** Clears tracking maps (for tests). */
    static void clearForTest() {
        LOADED_CHUNKS.clear();
        PENDING_LOAD_REGEN.clear();
    }
}
