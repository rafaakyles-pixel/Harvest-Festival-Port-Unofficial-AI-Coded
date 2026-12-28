package harvestfestival.mining;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import harvestfestival.core.HfCore;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.neoforged.neoforge.event.level.LevelEvent;

/** Thread-safe per-world mine portal coordinates and Brandon camp generation flags (hook reserved for 49-D). */
public final class MineSavedData extends SavedData {
    public record PortalEntry(int mineId, int floor, BlockPos pos) {
        public static final Codec<PortalEntry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.fieldOf("mine_id").forGetter(PortalEntry::mineId),
                Codec.INT.fieldOf("floor").forGetter(PortalEntry::floor),
                BlockPos.CODEC.fieldOf("pos").forGetter(PortalEntry::pos)
        ).apply(instance, PortalEntry::new));
    }

    public record ChunkRegenEntry(long chunkKey, long lastDay) {
        public static final Codec<ChunkRegenEntry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.LONG.fieldOf("chunk_key").forGetter(ChunkRegenEntry::chunkKey),
                Codec.LONG.fieldOf("last_day").forGetter(ChunkRegenEntry::lastDay)
        ).apply(instance, ChunkRegenEntry::new));
    }

    public static final Codec<MineSavedData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            PortalEntry.CODEC.listOf().optionalFieldOf("portals", List.of()).forGetter(MineSavedData::encodePortals),
            Codec.INT.listOf().optionalFieldOf("generated_miners", List.of()).forGetter(MineSavedData::encodeGeneratedMiners),
            ChunkRegenEntry.CODEC.listOf().optionalFieldOf("chunk_regen_days", List.of()).forGetter(MineSavedData::encodeChunkRegenDays)
    ).apply(instance, MineSavedData::new));

    public static final SavedDataType<MineSavedData> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "mine"),
            MineSavedData::new,
            CODEC);

    private static final ConcurrentHashMap<ServerLevel, MineSavedData> LEVEL_CACHE = new ConcurrentHashMap<>();

    private final Map<Integer, Map<Integer, BlockPos>> portals = new HashMap<>();
    private final Set<Integer> generatedMiners = new HashSet<>();
    private final Map<Long, Long> chunkRegenDays = new HashMap<>();

    public MineSavedData() {}

    private MineSavedData(
            List<PortalEntry> loadedPortals,
            List<Integer> loadedMiners,
            List<ChunkRegenEntry> loadedChunkRegenDays) {
        for (PortalEntry entry : loadedPortals) {
            portals.computeIfAbsent(entry.mineId(), ignored -> new HashMap<>())
                    .put(entry.floor(), entry.pos().immutable());
        }
        generatedMiners.addAll(loadedMiners);
        for (ChunkRegenEntry entry : loadedChunkRegenDays) {
            chunkRegenDays.put(entry.chunkKey(), entry.lastDay());
        }
    }

    private synchronized List<PortalEntry> encodePortals() {
        List<PortalEntry> entries = new ArrayList<>();
        for (var mineEntry : portals.entrySet()) {
            int mineId = mineEntry.getKey();
            for (var floorEntry : mineEntry.getValue().entrySet()) {
                entries.add(new PortalEntry(mineId, floorEntry.getKey(), floorEntry.getValue()));
            }
        }
        return entries;
    }

    private synchronized List<Integer> encodeGeneratedMiners() {
        return List.copyOf(generatedMiners);
    }

    private synchronized List<ChunkRegenEntry> encodeChunkRegenDays() {
        List<ChunkRegenEntry> entries = new ArrayList<>(chunkRegenDays.size());
        for (var entry : chunkRegenDays.entrySet()) {
            entries.add(new ChunkRegenEntry(entry.getKey(), entry.getValue()));
        }
        return entries;
    }

    public static MineSavedData get(ServerLevel level) {
        MineSavedData cached = LEVEL_CACHE.get(level);
        if (cached != null) {
            return cached;
        }
        MineSavedData data = level.getDataStorage().computeIfAbsent(TYPE);
        LEVEL_CACHE.put(level, data);
        return data;
    }

    public static void onLevelLoad(LevelEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel serverLevel && MiningDimension.isMine(serverLevel)) {
            get(serverLevel);
        }
    }

    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel serverLevel) {
            LEVEL_CACHE.remove(serverLevel);
        }
    }

    public static void clearCache() {
        LEVEL_CACHE.clear();
    }

    public synchronized boolean hasPortal(int mineId, int floor) {
        Map<Integer, BlockPos> map = portals.get(mineId);
        return map != null && map.containsKey(floor);
    }

    public synchronized Optional<BlockPos> getPortal(int mineId, int floor) {
        Map<Integer, BlockPos> map = portals.get(mineId);
        return map == null ? Optional.empty() : Optional.ofNullable(map.get(floor));
    }

    /** Atomically records a portal centre if absent; returns true if this call claimed the slot. */
    public synchronized boolean setPortalIfAbsent(int mineId, int floor, BlockPos pos) {
        Map<Integer, BlockPos> map = portals.computeIfAbsent(mineId, ignored -> new HashMap<>());
        if (map.containsKey(floor)) {
            return false;
        }
        map.put(floor, pos.immutable());
        setDirty();
        return true;
    }

    public synchronized void setPortal(int mineId, int floor, BlockPos pos) {
        portals.computeIfAbsent(mineId, ignored -> new HashMap<>()).put(floor, pos.immutable());
        setDirty();
    }

    public synchronized boolean hasGeneratedMiner(int mineId) {
        return generatedMiners.contains(mineId);
    }

    public synchronized boolean markGeneratedMiner(int mineId) {
        boolean added = generatedMiners.add(mineId);
        if (added) {
            setDirty();
        }
        return added;
    }

    public synchronized OptionalLong getChunkRegenDay(long chunkKey) {
        Long day = chunkRegenDays.get(chunkKey);
        return day == null ? OptionalLong.empty() : OptionalLong.of(day);
    }

    public synchronized void setChunkRegenDay(long chunkKey, long day) {
        Long previous = chunkRegenDays.put(chunkKey, day);
        if (previous == null || previous != day) {
            setDirty();
        }
    }

    /** Dispatches the reserved 49-D entry hook (Brandon camp, chest, sign) when a player enters a mine. */
    public void onTeleportToMine(ServerLevel mineLevel, int mineId) {
        MiningContent.notifyMineEntry(mineLevel, mineId);
    }
}
