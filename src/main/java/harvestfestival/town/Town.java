package harvestfestival.town;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;

/** Persistent town record holding center coordinates, named location anchors, inhabitants, and buildings. */
public record Town(
        UUID id,
        BlockPos center,
        Map<String, TownAnchor> anchors,
        Map<Identifier, Optional<UUID>> inhabitants,
        List<TownBuildingRecord> buildings) {
    public static final double DEFAULT_RANGE = 256.0D;

    public static final Codec<Town> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            UUIDUtil.STRING_CODEC.fieldOf("id").forGetter(Town::id),
            BlockPos.CODEC.fieldOf("center").forGetter(Town::center),
            Codec.unboundedMap(Codec.STRING, TownAnchor.CODEC).optionalFieldOf("anchors", Map.of()).forGetter(Town::anchors),
            InhabitantEntry.CODEC.listOf().optionalFieldOf("inhabitants", List.of()).forGetter(Town::encodeInhabitants),
            TownBuildingRecord.CODEC.listOf().optionalFieldOf("buildings", List.of()).forGetter(Town::buildings)
    ).apply(instance, Town::fromCodec));

    public Town(UUID id, BlockPos center, Map<String, TownAnchor> anchors) {
        this(id, center, anchors, Map.of(), List.of());
    }

    public Town(
            UUID id,
            BlockPos center,
            Map<String, TownAnchor> anchors,
            Map<Identifier, Optional<UUID>> inhabitants) {
        this(id, center, anchors, inhabitants, List.of());
    }

    public Town {
        Objects.requireNonNull(id, "Town id cannot be null");
        Objects.requireNonNull(center, "Town center cannot be null");
        Map<String, TownAnchor> normalized = new LinkedHashMap<>();
        if (anchors != null) {
            for (var entry : anchors.entrySet()) {
                normalized.put(normalizeLocation(entry.getKey()), Objects.requireNonNull(entry.getValue()));
            }
        }
        anchors = Collections.unmodifiableMap(normalized);
        Map<Identifier, Optional<UUID>> normalizedInhabitants = new LinkedHashMap<>();
        if (inhabitants != null) {
            for (var entry : inhabitants.entrySet()) {
                Identifier npcId = Objects.requireNonNull(entry.getKey(), "Inhabitant npcId cannot be null");
                Optional<UUID> entityUuid = entry.getValue() == null ? Optional.empty() : entry.getValue();
                normalizedInhabitants.put(npcId, entityUuid);
            }
        }
        inhabitants = Collections.unmodifiableMap(normalizedInhabitants);
        buildings = buildings == null ? List.of() : List.copyOf(buildings);
    }

    private static Town fromCodec(
            UUID id,
            BlockPos center,
            Map<String, TownAnchor> anchors,
            List<InhabitantEntry> entries,
            List<TownBuildingRecord> buildings) {
        Map<Identifier, Optional<UUID>> loaded = new LinkedHashMap<>();
        for (InhabitantEntry entry : entries) {
            loaded.put(entry.npcId(), entry.entityUuid());
        }
        return new Town(id, center, anchors, loaded, buildings);
    }

    private List<InhabitantEntry> encodeInhabitants() {
        return inhabitants.entrySet().stream()
                .map(entry -> new InhabitantEntry(entry.getKey(), entry.getValue()))
                .toList();
    }

    /** Normalizes a location anchor key (trimmed lowercase without whitespace). */
    public static String normalizeLocation(String raw) {
        if (raw == null) {
            throw new IllegalArgumentException("Location cannot be null");
        }
        String trimmed = raw.trim().toLowerCase(Locale.ROOT);
        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException("Location cannot be blank");
        }
        for (int i = 0; i < trimmed.length(); i++) {
            if (Character.isWhitespace(trimmed.charAt(i))) {
                throw new IllegalArgumentException("Location cannot contain whitespace: " + raw);
            }
        }
        return trimmed;
    }

    public double range() {
        return DEFAULT_RANGE;
    }

    public Optional<TownAnchor> anchor(String location) {
        if (location == null || location.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(anchors.get(location.trim().toLowerCase(Locale.ROOT)));
    }

    public Optional<BlockPos> anchorPos(String location) {
        return anchor(location).map(TownAnchor::pos);
    }

    public boolean isWithinRange(BlockPos pos) {
        double maxDist = range();
        return center.distSqr(pos) <= maxDist * maxDist;
    }

    public boolean hasInhabitant(Identifier npcId) {
        return npcId != null && inhabitants.containsKey(npcId);
    }

    public Optional<UUID> inhabitantUuid(Identifier npcId) {
        if (npcId == null) {
            return Optional.empty();
        }
        return inhabitants.getOrDefault(npcId, Optional.empty());
    }

    public boolean hasBuilding(Identifier buildingId) {
        if (buildingId == null) {
            return false;
        }
        return buildings.stream().anyMatch(record -> record.buildingId().equals(buildingId));
    }

    public boolean hasBuiltBuilding(Identifier buildingId) {
        if (buildingId == null) {
            return false;
        }
        return buildings.stream().anyMatch(record -> record.built() && record.buildingId().equals(buildingId));
    }

    public int builtBuildingsCount() {
        int count = 0;
        for (TownBuildingRecord record : buildings) {
            if (record.built()) {
                count++;
            }
        }
        return count;
    }

    public boolean isBuildingInProgress(Identifier buildingId) {
        if (buildingId == null) {
            return false;
        }
        return buildings.stream().anyMatch(record -> !record.built() && record.buildingId().equals(buildingId));
    }

    public Optional<TownBuildingRecord> building(Identifier buildingId) {
        if (buildingId == null) {
            return Optional.empty();
        }
        return buildings.stream().filter(record -> record.buildingId().equals(buildingId)).findFirst();
    }

    public List<TownBuildingRecord> buildings(Identifier buildingId) {
        if (buildingId == null) {
            return List.of();
        }
        return buildings.stream().filter(record -> record.buildingId().equals(buildingId)).toList();
    }

    public record InhabitantEntry(Identifier npcId, Optional<UUID> entityUuid) {
        public static final Codec<InhabitantEntry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Identifier.CODEC.fieldOf("npc").forGetter(InhabitantEntry::npcId),
                UUIDUtil.STRING_CODEC.optionalFieldOf("entity_uuid").forGetter(InhabitantEntry::entityUuid)
        ).apply(instance, InhabitantEntry::new));
    }
}
