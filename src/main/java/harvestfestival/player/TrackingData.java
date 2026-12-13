package harvestfestival.player;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;

/** Immutable per-player history of obtained items and shipped item counts. */
public record TrackingData(Set<Identifier> obtained, Map<Identifier, Long> shipped) {
    public static final TrackingData EMPTY = new TrackingData(Set.of(), Map.of());

    private static final Codec<Set<Identifier>> OBTAINED_CODEC = Identifier.CODEC.listOf().xmap(
            Set::copyOf,
            set -> set.stream().sorted(Comparator.comparing(Identifier::toString)).toList()
    );
    private static final Codec<Map<Identifier, Long>> SHIPPED_CODEC =
            Codec.unboundedMap(Identifier.CODEC, Codec.LONG);

    public static final MapCodec<TrackingData> MAP_CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            OBTAINED_CODEC.optionalFieldOf("obtained", Set.of()).forGetter(TrackingData::obtained),
            SHIPPED_CODEC.optionalFieldOf("shipped", Map.of()).forGetter(TrackingData::shipped)
    ).apply(instance, TrackingData::new));
    public static final Codec<TrackingData> CODEC = MAP_CODEC.codec();

    public static final StreamCodec<ByteBuf, TrackingData> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.collection(HashSet::new, Identifier.STREAM_CODEC),
            TrackingData::obtained,
            ByteBufCodecs.map(HashMap::new, Identifier.STREAM_CODEC, ByteBufCodecs.VAR_LONG),
            TrackingData::shipped,
            TrackingData::new
    );

    public TrackingData {
        Set<Identifier> cleanObtained = new HashSet<>();
        if (obtained != null) {
            for (Identifier id : obtained) {
                if (id != null) {
                    cleanObtained.add(id);
                }
            }
        }
        Map<Identifier, Long> cleanShipped = new HashMap<>();
        if (shipped != null) {
            for (var entry : shipped.entrySet()) {
                if (entry.getKey() != null && entry.getValue() != null && entry.getValue() > 0L) {
                    cleanShipped.put(entry.getKey(), entry.getValue());
                }
            }
        }
        obtained = Set.copyOf(cleanObtained);
        shipped = Map.copyOf(cleanShipped);
    }

    public boolean hasObtained(Identifier itemId) {
        Objects.requireNonNull(itemId, "itemId");
        return obtained.contains(itemId);
    }

    public long shippedCount(Identifier itemId) {
        Objects.requireNonNull(itemId, "itemId");
        return shipped.getOrDefault(itemId, 0L);
    }

    public int obtainedCount() {
        return obtained.size();
    }

    public long totalShippedCount() {
        long total = 0L;
        for (long count : shipped.values()) {
            total = saturatingAdd(total, count);
        }
        return total;
    }

    public TrackingData markObtained(Identifier itemId) {
        Objects.requireNonNull(itemId, "itemId");
        if (obtained.contains(itemId)) {
            return this;
        }
        Set<Identifier> updated = new HashSet<>(obtained);
        updated.add(itemId);
        return new TrackingData(updated, shipped);
    }

    public TrackingData recordShipped(Identifier itemId, long count) {
        Objects.requireNonNull(itemId, "itemId");
        if (count <= 0L) {
            return this;
        }
        long current = shipped.getOrDefault(itemId, 0L);
        long next = saturatingAdd(current, count);
        if (next == current && obtained.contains(itemId)) {
            return this;
        }
        Set<Identifier> updatedObtained = obtained.contains(itemId) ? obtained : new HashSet<>(obtained);
        if (!obtained.contains(itemId)) {
            updatedObtained.add(itemId);
        }
        Map<Identifier, Long> updatedShipped = new HashMap<>(shipped);
        updatedShipped.put(itemId, next);
        return new TrackingData(updatedObtained, updatedShipped);
    }

    public TrackingData recordShippedBatch(Map<Identifier, Long> shippedCounts) {
        Objects.requireNonNull(shippedCounts, "shippedCounts");
        if (shippedCounts.isEmpty()) {
            return this;
        }
        Set<Identifier> updatedObtained = null;
        Map<Identifier, Long> updatedShipped = null;
        for (var entry : shippedCounts.entrySet()) {
            Identifier itemId = entry.getKey();
            Long rawCount = entry.getValue();
            if (itemId == null || rawCount == null || rawCount <= 0L) {
                continue;
            }
            if (!obtained.contains(itemId)) {
                if (updatedObtained == null) {
                    updatedObtained = new HashSet<>(obtained);
                }
                updatedObtained.add(itemId);
            }
            long current = (updatedShipped != null ? updatedShipped : shipped).getOrDefault(itemId, 0L);
            long next = saturatingAdd(current, rawCount);
            if (next != current) {
                if (updatedShipped == null) {
                    updatedShipped = new HashMap<>(shipped);
                }
                updatedShipped.put(itemId, next);
            }
        }
        if (updatedObtained == null && updatedShipped == null) {
            return this;
        }
        return new TrackingData(
                updatedObtained != null ? updatedObtained : obtained,
                updatedShipped != null ? updatedShipped : shipped
        );
    }

    private static long saturatingAdd(long a, long b) {
        if (b <= 0L) {
            return a;
        }
        return Long.MAX_VALUE - a < b ? Long.MAX_VALUE : a + b;
    }
}
