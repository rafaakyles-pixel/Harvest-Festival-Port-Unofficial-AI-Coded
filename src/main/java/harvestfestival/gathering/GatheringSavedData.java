package harvestfestival.gathering;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/** Per-dimension persistent state of daily gathering locations grouped by town UUID and last processed cycle. */
public final class GatheringSavedData extends SavedData {
    public static final Codec<GatheringSavedData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.LONG.optionalFieldOf("last_cycle", 0L).forGetter(GatheringSavedData::lastProcessedCycle),
            TownEntry.CODEC.listOf().optionalFieldOf("towns", List.of()).forGetter(GatheringSavedData::encodeTowns)
    ).apply(instance, GatheringSavedData::new));

    public static final SavedDataType<GatheringSavedData> TYPE = new SavedDataType<>(
            Identifier.parse("harvestfestival:gathering"),
            GatheringSavedData::new,
            CODEC);

    private long lastProcessedCycle;
    private final Map<UUID, List<GatheringLocation>> locationsByTown = new LinkedHashMap<>();

    public GatheringSavedData() {
        this.lastProcessedCycle = 0L;
    }

    private GatheringSavedData(long lastProcessedCycle, List<TownEntry> loaded) {
        this.lastProcessedCycle = lastProcessedCycle;
        for (TownEntry entry : loaded) {
            if (!entry.locations().isEmpty()) {
                locationsByTown.put(entry.townId(), new ArrayList<>(entry.locations()));
            }
        }
    }

    public static GatheringSavedData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(TYPE);
    }

    public long lastProcessedCycle() {
        return lastProcessedCycle;
    }

    public void setLastProcessedCycle(long cycle) {
        if (this.lastProcessedCycle != cycle) {
            this.lastProcessedCycle = cycle;
            setDirty();
        }
    }

    public List<GatheringLocation> locationsFor(UUID townId) {
        List<GatheringLocation> list = locationsByTown.get(townId);
        return list == null ? List.of() : Collections.unmodifiableList(list);
    }

    public void setLocationsFor(UUID townId, List<GatheringLocation> locations) {
        if (locations == null || locations.isEmpty()) {
            if (locationsByTown.remove(townId) != null) {
                setDirty();
            }
            return;
        }
        locationsByTown.put(townId, new ArrayList<>(locations));
        setDirty();
    }

    public void removeTown(UUID townId) {
        if (locationsByTown.remove(townId) != null) {
            setDirty();
        }
    }

    public Map<UUID, List<GatheringLocation>> allTowns() {
        Map<UUID, List<GatheringLocation>> copy = new LinkedHashMap<>();
        for (var entry : locationsByTown.entrySet()) {
            copy.put(entry.getKey(), Collections.unmodifiableList(entry.getValue()));
        }
        return Collections.unmodifiableMap(copy);
    }

    private List<TownEntry> encodeTowns() {
        List<TownEntry> entries = new ArrayList<>(locationsByTown.size());
        for (var entry : locationsByTown.entrySet()) {
            if (!entry.getValue().isEmpty()) {
                entries.add(new TownEntry(entry.getKey(), List.copyOf(entry.getValue())));
            }
        }
        return entries;
    }

    public record TownEntry(UUID townId, List<GatheringLocation> locations) {
        public static final Codec<TownEntry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                UUIDUtil.STRING_CODEC.fieldOf("town_id").forGetter(TownEntry::townId),
                GatheringLocation.CODEC.listOf().optionalFieldOf("locations", List.of()).forGetter(TownEntry::locations)
        ).apply(instance, TownEntry::new));
    }
}
