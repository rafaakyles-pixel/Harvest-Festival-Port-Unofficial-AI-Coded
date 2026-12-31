package harvestfestival.town;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/** Per-dimension persistent storage of towns and their named building location anchors. */
public final class TownSavedData extends SavedData {
    public static final int MAX_MINE_ID = 32000;

    public record MineIdEntry(UUID townId, int mineId) {
        public static final Codec<MineIdEntry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                UUIDUtil.STRING_CODEC.fieldOf("town_id").forGetter(MineIdEntry::townId),
                Codec.intRange(0, MAX_MINE_ID - 1).fieldOf("mine_id").forGetter(MineIdEntry::mineId)
        ).apply(instance, MineIdEntry::new));
    }

    public record TownLetterEntry(UUID townId, Identifier letterId, int days) {
        public static final Codec<TownLetterEntry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                UUIDUtil.STRING_CODEC.fieldOf("town_id").forGetter(TownLetterEntry::townId),
                Identifier.CODEC.fieldOf("letter_id").forGetter(TownLetterEntry::letterId),
                Codec.INT.optionalFieldOf("days", 0).forGetter(TownLetterEntry::days)
        ).apply(instance, TownLetterEntry::new));
    }

    public record TownDailyQuestEntry(UUID townId, TownDailyQuestData data) {
        public static final Codec<TownDailyQuestEntry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                UUIDUtil.STRING_CODEC.fieldOf("town_id").forGetter(TownDailyQuestEntry::townId),
                TownDailyQuestData.CODEC.fieldOf("data").forGetter(TownDailyQuestEntry::data)
        ).apply(instance, TownDailyQuestEntry::new));
    }

    public record TownFestivalEntry(UUID townId, TownFestivalData data) {
        public static final Codec<TownFestivalEntry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                UUIDUtil.STRING_CODEC.fieldOf("town_id").forGetter(TownFestivalEntry::townId),
                TownFestivalData.CODEC.fieldOf("data").forGetter(TownFestivalEntry::data)
        ).apply(instance, TownFestivalEntry::new));
    }

    public static final Codec<TownSavedData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Town.CODEC.listOf().optionalFieldOf("towns", List.of()).forGetter(data -> List.copyOf(data.towns.values())),
            MineIdEntry.CODEC.listOf().optionalFieldOf("mine_ids", List.of()).forGetter(TownSavedData::encodeMineIds),
            TownLetterEntry.CODEC.listOf().optionalFieldOf("town_letters", List.of()).forGetter(TownSavedData::encodeTownLetters),
            TownDailyQuestEntry.CODEC.listOf().optionalFieldOf("daily_quests", List.of()).forGetter(TownSavedData::encodeDailyQuests),
            TownFestivalEntry.CODEC.listOf().optionalFieldOf("town_festivals", List.of()).forGetter(TownSavedData::encodeTownFestivals)
    ).apply(instance, TownSavedData::new));

    public static final SavedDataType<TownSavedData> TYPE = new SavedDataType<>(
            Identifier.parse("harvestfestival:towns"),
            TownSavedData::new,
            CODEC);

    private final Map<UUID, Town> towns = new LinkedHashMap<>();
    private final Map<UUID, Integer> townToMineId = new LinkedHashMap<>();
    private final Map<Integer, UUID> mineIdToTown = new LinkedHashMap<>();
    private final Map<UUID, Map<Identifier, Integer>> townLetters = new LinkedHashMap<>();
    private final Map<UUID, TownDailyQuestData> dailyQuests = new LinkedHashMap<>();
    private final Map<UUID, TownFestivalData> townFestivals = new LinkedHashMap<>();

    public TownSavedData() {}

    private TownSavedData(
            List<Town> loaded,
            List<MineIdEntry> mineIds,
            List<TownLetterEntry> loadedLetters,
            List<TownDailyQuestEntry> loadedDailyQuests,
            List<TownFestivalEntry> loadedFestivals) {
        for (Town town : loaded) {
            this.towns.put(town.id(), town);
        }
        for (MineIdEntry entry : mineIds) {
            if (this.towns.containsKey(entry.townId())
                    && entry.mineId() >= 0
                    && entry.mineId() < MAX_MINE_ID
                    && !this.townToMineId.containsKey(entry.townId())
                    && !this.mineIdToTown.containsKey(entry.mineId())) {
                this.townToMineId.put(entry.townId(), entry.mineId());
                this.mineIdToTown.put(entry.mineId(), entry.townId());
            }
        }
        for (TownLetterEntry entry : loadedLetters) {
            if (this.towns.containsKey(entry.townId()) && entry.letterId() != null) {
                this.townLetters.computeIfAbsent(entry.townId(), k -> new LinkedHashMap<>())
                        .put(entry.letterId(), Math.max(0, entry.days()));
            }
        }
        for (TownDailyQuestEntry entry : loadedDailyQuests) {
            if (this.towns.containsKey(entry.townId()) && entry.data() != null && !entry.data().isEmpty()) {
                this.dailyQuests.put(entry.townId(), entry.data());
            }
        }
        for (TownFestivalEntry entry : loadedFestivals) {
            if (this.towns.containsKey(entry.townId()) && entry.data() != null && !entry.data().isEmpty()) {
                this.townFestivals.put(entry.townId(), entry.data());
            }
        }
    }

    private List<TownFestivalEntry> encodeTownFestivals() {
        List<TownFestivalEntry> entries = new ArrayList<>(townFestivals.size());
        for (var entry : townFestivals.entrySet()) {
            if (!entry.getValue().isEmpty()) {
                entries.add(new TownFestivalEntry(entry.getKey(), entry.getValue()));
            }
        }
        return entries;
    }

    private List<TownDailyQuestEntry> encodeDailyQuests() {
        List<TownDailyQuestEntry> entries = new ArrayList<>(dailyQuests.size());
        for (var entry : dailyQuests.entrySet()) {
            if (!entry.getValue().isEmpty()) {
                entries.add(new TownDailyQuestEntry(entry.getKey(), entry.getValue()));
            }
        }
        return entries;
    }

    private List<TownLetterEntry> encodeTownLetters() {
        List<TownLetterEntry> entries = new ArrayList<>();
        for (var townEntry : townLetters.entrySet()) {
            UUID townId = townEntry.getKey();
            for (var letterEntry : townEntry.getValue().entrySet()) {
                entries.add(new TownLetterEntry(townId, letterEntry.getKey(), Math.max(0, letterEntry.getValue())));
            }
        }
        return entries;
    }

    private List<MineIdEntry> encodeMineIds() {
        List<MineIdEntry> entries = new ArrayList<>(townToMineId.size());
        for (var entry : townToMineId.entrySet()) {
            entries.add(new MineIdEntry(entry.getKey(), entry.getValue()));
        }
        return entries;
    }

    public static TownSavedData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(TYPE);
    }

    public Collection<Town> all() {
        return Collections.unmodifiableCollection(towns.values());
    }

    public Optional<Town> findById(UUID id) {
        return Optional.ofNullable(towns.get(id));
    }

    /** Returns the closest town within range of {@code pos}, or empty if none is in range. */
    public Optional<Town> findClosest(BlockPos pos) {
        Town closest = null;
        double closestDistSqr = Double.MAX_VALUE;
        for (Town town : towns.values()) {
            double distSqr = town.center().distSqr(pos);
            double maxRange = town.range();
            if (distSqr <= maxRange * maxRange && (closest == null || distSqr < closestDistSqr)) {
                closest = town;
                closestDistSqr = distSqr;
            }
        }
        return Optional.ofNullable(closest);
    }

    public Town createTown(BlockPos center) {
        Town town = new Town(UUID.randomUUID(), center, Map.of());
        towns.put(town.id(), town);
        assignNextMineId(town.id());
        setDirty();
        return town;
    }

    public OptionalInt findMineId(UUID townId) {
        if (townId == null) {
            return OptionalInt.empty();
        }
        Integer id = townToMineId.get(townId);
        return id == null ? OptionalInt.empty() : OptionalInt.of(id);
    }

    public Optional<UUID> findTownIdByMineId(int mineId) {
        return Optional.ofNullable(mineIdToTown.get(mineId));
    }

    public Optional<Town> findTownByMineId(int mineId) {
        UUID townId = mineIdToTown.get(mineId);
        return townId == null ? Optional.empty() : Optional.ofNullable(towns.get(townId));
    }

    /** Returns the mapped mine ID for {@code townId}, assigning the lowest free ID in {@code 0..31999} if absent. */
    public int getOrAssignMineId(UUID townId) {
        if (townId == null || !towns.containsKey(townId)) {
            return -1;
        }
        Integer existing = townToMineId.get(townId);
        if (existing != null) {
            return existing;
        }
        int assigned = assignNextMineId(townId);
        if (assigned >= 0) {
            setDirty();
        }
        return assigned;
    }

    /** Resolves the mine ID of the closest town containing {@code buildingId}, or {@code -1} if unavailable. */
    public int getMineIdForBuilding(BlockPos pos, Identifier buildingId) {
        if (pos == null || buildingId == null) {
            return -1;
        }
        Optional<Town> closest = findClosest(pos);
        if (closest.isEmpty() || !closest.get().hasBuilding(buildingId)) {
            return -1;
        }
        return getOrAssignMineId(closest.get().id());
    }

    private int assignNextMineId(UUID townId) {
        for (int i = 0; i < MAX_MINE_ID; i++) {
            if (!mineIdToTown.containsKey(i)) {
                townToMineId.put(townId, i);
                mineIdToTown.put(i, townId);
                return i;
            }
        }
        return -1;
    }

    public Town getOrCreateTown(BlockPos pos) {
        return findClosest(pos).orElseGet(() -> createTown(pos));
    }

    public boolean setCenter(UUID townId, BlockPos newCenter) {
        Town existing = towns.get(townId);
        if (existing == null) {
            return false;
        }
        towns.put(townId, new Town(existing.id(), newCenter, existing.anchors(), existing.inhabitants(), existing.buildings()));
        setDirty();
        return true;
    }

    public boolean setAnchor(UUID townId, String location, BlockPos pos, Direction facing) {
        Town existing = towns.get(townId);
        if (existing == null) {
            return false;
        }
        String normalized = Town.normalizeLocation(location);
        Map<String, TownAnchor> updated = new LinkedHashMap<>(existing.anchors());
        updated.put(normalized, new TownAnchor(pos, facing));
        towns.put(townId, new Town(existing.id(), existing.center(), updated, existing.inhabitants(), existing.buildings()));
        setDirty();
        return true;
    }

    public boolean removeAnchor(UUID townId, String location) {
        Town existing = towns.get(townId);
        if (existing == null) {
            return false;
        }
        String normalized = Town.normalizeLocation(location);
        if (!existing.anchors().containsKey(normalized)) {
            return false;
        }
        Map<String, TownAnchor> updated = new LinkedHashMap<>(existing.anchors());
        updated.remove(normalized);
        towns.put(townId, new Town(existing.id(), existing.center(), updated, existing.inhabitants(), existing.buildings()));
        setDirty();
        return true;
    }

    public boolean ensureInhabitant(UUID townId, Identifier npcId) {
        if (townId == null || npcId == null) {
            return false;
        }
        Town existing = towns.get(townId);
        if (existing == null || existing.hasInhabitant(npcId)) {
            return false;
        }
        Map<Identifier, Optional<UUID>> updated = new LinkedHashMap<>(existing.inhabitants());
        updated.put(npcId, Optional.empty());
        towns.put(townId, new Town(existing.id(), existing.center(), existing.anchors(), updated, existing.buildings()));
        setDirty();
        return true;
    }

    public boolean registerInhabitant(UUID townId, Identifier npcId, UUID entityUuid) {
        if (townId == null || npcId == null || entityUuid == null) {
            return false;
        }
        Town existing = towns.get(townId);
        if (existing == null) {
            return false;
        }
        Optional<UUID> next = Optional.of(entityUuid);
        if (next.equals(existing.inhabitants().get(npcId))) {
            return false;
        }
        Map<Identifier, Optional<UUID>> updated = new LinkedHashMap<>(existing.inhabitants());
        updated.put(npcId, next);
        towns.put(townId, new Town(existing.id(), existing.center(), existing.anchors(), updated, existing.buildings()));
        setDirty();
        return true;
    }

    public boolean markInhabitantDead(UUID townId, Identifier npcId, UUID expectedEntityUuid) {
        if (townId == null || npcId == null) {
            return false;
        }
        Town existing = towns.get(townId);
        if (existing == null || !existing.hasInhabitant(npcId)) {
            return false;
        }
        Optional<UUID> current = existing.inhabitantUuid(npcId);
        if (current.isEmpty()) {
            return false;
        }
        if (expectedEntityUuid != null && !expectedEntityUuid.equals(current.get())) {
            return false;
        }
        Map<Identifier, Optional<UUID>> updated = new LinkedHashMap<>(existing.inhabitants());
        updated.put(npcId, Optional.empty());
        towns.put(townId, new Town(existing.id(), existing.center(), existing.anchors(), updated, existing.buildings()));
        setDirty();
        return true;
    }

    public boolean removeInhabitant(UUID townId, Identifier npcId) {
        if (townId == null || npcId == null) {
            return false;
        }
        Town existing = towns.get(townId);
        if (existing == null || !existing.hasInhabitant(npcId)) {
            return false;
        }
        Map<Identifier, Optional<UUID>> updated = new LinkedHashMap<>(existing.inhabitants());
        updated.remove(npcId);
        towns.put(townId, new Town(existing.id(), existing.center(), existing.anchors(), updated, existing.buildings()));
        setDirty();
        return true;
    }

    public boolean addBuilding(UUID townId, TownBuildingRecord record) {
        if (townId == null || record == null) {
            return false;
        }
        Town existing = towns.get(townId);
        if (existing == null) {
            return false;
        }
        List<TownBuildingRecord> updated = new ArrayList<>(existing.buildings());
        boolean replaced = false;
        for (int i = 0; i < updated.size(); i++) {
            TownBuildingRecord current = updated.get(i);
            if (current.buildingId().equals(record.buildingId()) && current.origin().equals(record.origin())) {
                if (current.equals(record)) {
                    return false;
                }
                updated.set(i, record);
                replaced = true;
                break;
            }
        }
        if (!replaced) {
            updated.add(record);
        }
        towns.put(townId, new Town(existing.id(), existing.center(), existing.anchors(), existing.inhabitants(), updated));
        setDirty();
        return true;
    }

    public boolean setBuildingBuilt(UUID townId, Identifier buildingId, BlockPos origin, boolean built) {
        if (townId == null || buildingId == null || origin == null) {
            return false;
        }
        Town existing = towns.get(townId);
        if (existing == null) {
            return false;
        }
        List<TownBuildingRecord> updated = new ArrayList<>(existing.buildings());
        for (int i = 0; i < updated.size(); i++) {
            TownBuildingRecord current = updated.get(i);
            if (current.buildingId().equals(buildingId) && current.origin().equals(origin)) {
                if (current.built() == built) {
                    return false;
                }
                updated.set(i, new TownBuildingRecord(
                        current.buildingId(), current.origin(), current.rotation(), built, current.foundationPositions()));
                towns.put(townId, new Town(existing.id(), existing.center(), existing.anchors(), existing.inhabitants(), updated));
                setDirty();
                return true;
            }
        }
        return false;
    }

    public boolean removeBuilding(UUID townId, Identifier buildingId) {
        if (townId == null || buildingId == null) {
            return false;
        }
        Town existing = towns.get(townId);
        if (existing == null) {
            return false;
        }
        List<TownBuildingRecord> updated = new ArrayList<>(existing.buildings());
        boolean removed = updated.removeIf(record -> record.buildingId().equals(buildingId));
        if (!removed) {
            return false;
        }
        towns.put(townId, new Town(existing.id(), existing.center(), existing.anchors(), existing.inhabitants(), updated));
        setDirty();
        return true;
    }

    public boolean removeBuilding(UUID townId, Identifier buildingId, BlockPos origin) {
        if (townId == null || buildingId == null || origin == null) {
            return false;
        }
        Town existing = towns.get(townId);
        if (existing == null) {
            return false;
        }
        List<TownBuildingRecord> updated = new ArrayList<>(existing.buildings());
        boolean removed = updated.removeIf(record ->
                record.buildingId().equals(buildingId) && record.origin().equals(origin));
        if (!removed) {
            return false;
        }
        towns.put(townId, new Town(existing.id(), existing.center(), existing.anchors(), existing.inhabitants(), updated));
        setDirty();
        return true;
    }

    public Map<Identifier, Integer> getLetters(UUID townId) {
        if (townId == null) {
            return Map.of();
        }
        Map<Identifier, Integer> current = townLetters.get(townId);
        return current == null || current.isEmpty() ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(current));
    }

    public boolean hasLetters(UUID townId) {
        if (townId == null) {
            return false;
        }
        Map<Identifier, Integer> current = townLetters.get(townId);
        return current != null && !current.isEmpty();
    }

    public boolean addLetter(UUID townId, Identifier letterId) {
        if (townId == null || letterId == null || !towns.containsKey(townId)) {
            return false;
        }
        townLetters.computeIfAbsent(townId, k -> new LinkedHashMap<>()).put(letterId, 0);
        setDirty();
        return true;
    }

    public boolean removeLetter(UUID townId, Identifier letterId) {
        if (townId == null || letterId == null) {
            return false;
        }
        Map<Identifier, Integer> current = townLetters.get(townId);
        if (current == null || current.remove(letterId) == null) {
            return false;
        }
        if (current.isEmpty()) {
            townLetters.remove(townId);
        }
        setDirty();
        return true;
    }

    public boolean clearLetters(UUID townId) {
        if (townId == null) {
            return false;
        }
        Map<Identifier, Integer> removed = townLetters.remove(townId);
        if (removed == null || removed.isEmpty()) {
            return false;
        }
        setDirty();
        return true;
    }

    public boolean updateLetters(UUID townId, Map<Identifier, Integer> updated) {
        if (townId == null || !towns.containsKey(townId)) {
            return false;
        }
        Map<Identifier, Integer> normalized = new LinkedHashMap<>();
        if (updated != null) {
            for (var entry : updated.entrySet()) {
                if (entry.getKey() != null && entry.getValue() != null) {
                    normalized.put(entry.getKey(), Math.max(0, entry.getValue()));
                }
            }
        }
        Map<Identifier, Integer> current = townLetters.getOrDefault(townId, Map.of());
        if (current.equals(normalized)) {
            return false;
        }
        if (normalized.isEmpty()) {
            townLetters.remove(townId);
        } else {
            townLetters.put(townId, normalized);
        }
        setDirty();
        return true;
    }

    public TownDailyQuestData getDailyQuestData(UUID townId) {
        if (townId == null) {
            return TownDailyQuestData.EMPTY;
        }
        return dailyQuests.getOrDefault(townId, TownDailyQuestData.EMPTY);
    }

    public boolean setDailyQuestData(UUID townId, TownDailyQuestData data) {
        if (townId == null || !towns.containsKey(townId)) {
            return false;
        }
        TownDailyQuestData normalized = data == null ? TownDailyQuestData.EMPTY : data;
        TownDailyQuestData current = dailyQuests.getOrDefault(townId, TownDailyQuestData.EMPTY);
        if (current.equals(normalized)) {
            return false;
        }
        if (normalized.isEmpty()) {
            dailyQuests.remove(townId);
        } else {
            dailyQuests.put(townId, normalized);
        }
        setDirty();
        return true;
    }

    public boolean clearDailyQuestData(UUID townId) {
        if (townId == null || dailyQuests.remove(townId) == null) {
            return false;
        }
        setDirty();
        return true;
    }

    public TownFestivalData getFestivalData(UUID townId) {
        if (townId == null) {
            return TownFestivalData.EMPTY;
        }
        return townFestivals.getOrDefault(townId, TownFestivalData.EMPTY);
    }

    public boolean setFestivalData(UUID townId, TownFestivalData data) {
        if (townId == null || !towns.containsKey(townId)) {
            return false;
        }
        TownFestivalData normalized = data == null ? TownFestivalData.EMPTY : data;
        TownFestivalData current = townFestivals.getOrDefault(townId, TownFestivalData.EMPTY);
        if (current.equals(normalized)) {
            return false;
        }
        if (normalized.isEmpty()) {
            townFestivals.remove(townId);
        } else {
            townFestivals.put(townId, normalized);
        }
        setDirty();
        return true;
    }

    public boolean scheduleFestival(UUID townId, Identifier festivalId, int length) {
        if (townId == null || festivalId == null || !towns.containsKey(townId)) {
            return false;
        }
        TownFestivalData current = getFestivalData(townId);
        return setFestivalData(townId, current.withScheduled(festivalId, length));
    }

    public boolean markFestivalCompletedToday(UUID townId) {
        if (townId == null || !towns.containsKey(townId)) {
            return false;
        }
        TownFestivalData current = getFestivalData(townId);
        return setFestivalData(townId, current.withCompletedToday());
    }

    public boolean clearFestivalData(UUID townId) {
        if (townId == null || townFestivals.remove(townId) == null) {
            return false;
        }
        setDirty();
        return true;
    }
}
