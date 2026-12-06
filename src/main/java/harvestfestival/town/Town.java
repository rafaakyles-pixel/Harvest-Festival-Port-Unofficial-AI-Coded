package harvestfestival.town;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;

/** Persistent town record holding center coordinates and named location anchors. */
public record Town(UUID id, BlockPos center, Map<String, TownAnchor> anchors) {
    public static final double DEFAULT_RANGE = 256.0D;

    public static final Codec<Town> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            UUIDUtil.STRING_CODEC.fieldOf("id").forGetter(Town::id),
            BlockPos.CODEC.fieldOf("center").forGetter(Town::center),
            Codec.unboundedMap(Codec.STRING, TownAnchor.CODEC).optionalFieldOf("anchors", Map.of()).forGetter(Town::anchors)
    ).apply(instance, Town::new));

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
}
