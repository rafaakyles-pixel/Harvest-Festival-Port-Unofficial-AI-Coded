package harvestfestival.knowledge;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import harvestfestival.calendar.CalendarDate;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;

/** Immutable persistent container mapping pending letter IDs to days spent in the mailbox. */
public record LetterData(Map<Identifier, Integer> letters) {
    public static final LetterData EMPTY = new LetterData(Map.of());

    public record LetterEntry(Identifier id, int days) {
        public static final Codec<LetterEntry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Identifier.CODEC.fieldOf("id").forGetter(LetterEntry::id),
                Codec.INT.optionalFieldOf("days", 0).forGetter(LetterEntry::days)
        ).apply(instance, LetterEntry::new));

        public static final StreamCodec<ByteBuf, LetterEntry> STREAM_CODEC = StreamCodec.composite(
                Identifier.STREAM_CODEC, LetterEntry::id,
                ByteBufCodecs.VAR_INT, LetterEntry::days,
                LetterEntry::new);
    }

    public static final MapCodec<LetterData> MAP_CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            LetterEntry.CODEC.listOf().optionalFieldOf("letters", List.of()).forGetter(LetterData::encodeEntries)
    ).apply(instance, LetterData::fromEntries));

    public static final Codec<LetterData> CODEC = MAP_CODEC.codec();

    public static final StreamCodec<ByteBuf, LetterData> STREAM_CODEC = StreamCodec.composite(
            LetterEntry.STREAM_CODEC.apply(ByteBufCodecs.list()),
            LetterData::encodeEntries,
            LetterData::fromEntries);

    public LetterData {
        Map<Identifier, Integer> normalized = new LinkedHashMap<>();
        if (letters != null) {
            for (var entry : letters.entrySet()) {
                if (entry.getKey() != null && entry.getValue() != null) {
                    normalized.put(entry.getKey(), Math.max(0, entry.getValue()));
                }
            }
        }
        letters = Collections.unmodifiableMap(normalized);
    }

    private static LetterData fromEntries(List<LetterEntry> entries) {
        if (entries == null || entries.isEmpty()) {
            return EMPTY;
        }
        Map<Identifier, Integer> map = new LinkedHashMap<>(entries.size());
        for (LetterEntry entry : entries) {
            if (entry != null && entry.id() != null) {
                map.put(entry.id(), Math.max(0, entry.days()));
            }
        }
        return map.isEmpty() ? EMPTY : new LetterData(map);
    }

    private List<LetterEntry> encodeEntries() {
        if (letters.isEmpty()) {
            return List.of();
        }
        List<LetterEntry> entries = new ArrayList<>(letters.size());
        for (var entry : letters.entrySet()) {
            entries.add(new LetterEntry(entry.getKey(), entry.getValue()));
        }
        return entries;
    }

    public boolean isEmpty() {
        return letters.isEmpty();
    }

    public boolean hasUnread() {
        return !letters.isEmpty();
    }

    public boolean contains(Identifier id) {
        return id != null && letters.containsKey(id);
    }

    public int daysOf(Identifier id) {
        return id == null ? -1 : letters.getOrDefault(id, -1);
    }

    public LetterData withAdded(Identifier id) {
        if (id == null) {
            return this;
        }
        Map<Identifier, Integer> updated = new LinkedHashMap<>(letters);
        updated.put(id, 0);
        return new LetterData(updated);
    }

    public LetterData withRemoved(Identifier id) {
        if (id == null || !letters.containsKey(id)) {
            return this;
        }
        Map<Identifier, Integer> updated = new LinkedHashMap<>(letters);
        updated.remove(id);
        return updated.isEmpty() ? EMPTY : new LetterData(updated);
    }

    public LetterData cleared() {
        return letters.isEmpty() ? this : EMPTY;
    }

    public LetterData advanceDay(CalendarDate today, Function<Identifier, Optional<LetterDefinition>> lookup) {
        if (letters.isEmpty()) {
            return this;
        }
        Map<Identifier, Integer> updated = new LinkedHashMap<>();
        for (var entry : letters.entrySet()) {
            Identifier id = entry.getKey();
            int nextDays = Math.max(0, entry.getValue()) + 1;
            Optional<LetterDefinition> def = lookup.apply(id);
            if (def.isPresent() && def.get().isExpired(today, nextDays)) {
                continue;
            }
            updated.put(id, nextDays);
        }
        return updated.isEmpty() ? EMPTY : new LetterData(updated);
    }
}
