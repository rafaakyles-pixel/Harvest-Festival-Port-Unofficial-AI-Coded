package harvestfestival.player;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;

/** Immutable per-player history of obtained items, shipped counts, and learned/read notes. */
public record TrackingData(
        Set<Identifier> obtained,
        Map<Identifier, Long> shipped,
        Set<Identifier> learnedNotes,
        Set<Identifier> readNotes
) {
    public static final TrackingData EMPTY = new TrackingData(Set.of(), Map.of(), Set.of(), Set.of());

    private static final Codec<Set<Identifier>> IDENTIFIER_SET_CODEC = Identifier.CODEC.listOf().xmap(
            Set::copyOf,
            set -> set.stream().sorted(Comparator.comparing(Identifier::toString)).toList()
    );
    private static final Codec<Map<Identifier, Long>> SHIPPED_CODEC =
            Codec.unboundedMap(Identifier.CODEC, Codec.LONG);

    public static final MapCodec<TrackingData> MAP_CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            IDENTIFIER_SET_CODEC.optionalFieldOf("obtained", Set.of()).forGetter(TrackingData::obtained),
            SHIPPED_CODEC.optionalFieldOf("shipped", Map.of()).forGetter(TrackingData::shipped),
            IDENTIFIER_SET_CODEC.optionalFieldOf("learned_notes", Set.of()).forGetter(TrackingData::learnedNotes),
            IDENTIFIER_SET_CODEC.optionalFieldOf("read_notes", Set.of()).forGetter(TrackingData::readNotes)
    ).apply(instance, TrackingData::new));
    public static final Codec<TrackingData> CODEC = MAP_CODEC.codec();

    public static final StreamCodec<ByteBuf, TrackingData> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.collection(HashSet::new, Identifier.STREAM_CODEC),
            TrackingData::obtained,
            ByteBufCodecs.map(HashMap::new, Identifier.STREAM_CODEC, ByteBufCodecs.VAR_LONG),
            TrackingData::shipped,
            ByteBufCodecs.collection(HashSet::new, Identifier.STREAM_CODEC),
            TrackingData::learnedNotes,
            ByteBufCodecs.collection(HashSet::new, Identifier.STREAM_CODEC),
            TrackingData::readNotes,
            TrackingData::new
    );

    public TrackingData(Set<Identifier> obtained, Map<Identifier, Long> shipped) {
        this(obtained, shipped, Set.of(), Set.of());
    }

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
        Set<Identifier> cleanLearned = new HashSet<>();
        if (learnedNotes != null) {
            for (Identifier id : learnedNotes) {
                if (id != null) {
                    cleanLearned.add(id);
                }
            }
        }
        Set<Identifier> cleanRead = new HashSet<>();
        if (readNotes != null) {
            for (Identifier id : readNotes) {
                if (id != null && cleanLearned.contains(id)) {
                    cleanRead.add(id);
                }
            }
        }
        obtained = Set.copyOf(cleanObtained);
        shipped = Map.copyOf(cleanShipped);
        learnedNotes = Set.copyOf(cleanLearned);
        readNotes = Set.copyOf(cleanRead);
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

    public boolean hasLearnedNote(Identifier noteId) {
        Objects.requireNonNull(noteId, "noteId");
        return learnedNotes.contains(noteId);
    }

    public boolean hasReadNote(Identifier noteId) {
        Objects.requireNonNull(noteId, "noteId");
        return readNotes.contains(noteId);
    }

    public boolean isNoteUnread(Identifier noteId) {
        Objects.requireNonNull(noteId, "noteId");
        return learnedNotes.contains(noteId) && !readNotes.contains(noteId);
    }

    public TrackingData learnNote(Identifier noteId) {
        Objects.requireNonNull(noteId, "noteId");
        if (learnedNotes.contains(noteId)) {
            return this;
        }
        Set<Identifier> updated = new HashSet<>(learnedNotes);
        updated.add(noteId);
        return new TrackingData(obtained, shipped, updated, readNotes);
    }

    public TrackingData learnNotes(Collection<Identifier> noteIds) {
        Objects.requireNonNull(noteIds, "noteIds");
        if (noteIds.isEmpty()) {
            return this;
        }
        Set<Identifier> updated = null;
        for (Identifier noteId : noteIds) {
            if (noteId != null && !learnedNotes.contains(noteId)) {
                if (updated == null) {
                    updated = new HashSet<>(learnedNotes);
                }
                updated.add(noteId);
            }
        }
        if (updated == null) {
            return this;
        }
        return new TrackingData(obtained, shipped, updated, readNotes);
    }

    public TrackingData markNoteRead(Identifier noteId) {
        Objects.requireNonNull(noteId, "noteId");
        if (!learnedNotes.contains(noteId) || readNotes.contains(noteId)) {
            return this;
        }
        Set<Identifier> updated = new HashSet<>(readNotes);
        updated.add(noteId);
        return new TrackingData(obtained, shipped, learnedNotes, updated);
    }

    public TrackingData clearNotes() {
        if (learnedNotes.isEmpty() && readNotes.isEmpty()) {
            return this;
        }
        return new TrackingData(obtained, shipped, Set.of(), Set.of());
    }

    public TrackingData markObtained(Identifier itemId) {
        Objects.requireNonNull(itemId, "itemId");
        if (obtained.contains(itemId)) {
            return this;
        }
        Set<Identifier> updated = new HashSet<>(obtained);
        updated.add(itemId);
        return new TrackingData(updated, shipped, learnedNotes, readNotes);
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
        return new TrackingData(updatedObtained, updatedShipped, learnedNotes, readNotes);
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
                updatedShipped != null ? updatedShipped : shipped,
                learnedNotes,
                readNotes
        );
    }

    private static long saturatingAdd(long a, long b) {
        if (b <= 0L) {
            return a;
        }
        return Long.MAX_VALUE - a < b ? Long.MAX_VALUE : a + b;
    }
}
