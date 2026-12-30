package harvestfestival.town;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Backward-compatible persisted daily quest state for a single town. */
public record TownDailyQuestData(
        Optional<Entry> offered,
        List<Entry> active,
        Map<String, Long> lastCompletedDay
) {
    public record Entry(
            String questType,
            int targetAmount,
            int progress,
            boolean wood,
            boolean silver,
            String targetId,
            long generatedDay
    ) {
        public static final Codec<Entry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.STRING.fieldOf("quest_type").forGetter(Entry::questType),
                Codec.INT.optionalFieldOf("target_amount", 0).forGetter(Entry::targetAmount),
                Codec.INT.optionalFieldOf("progress", 0).forGetter(Entry::progress),
                Codec.BOOL.optionalFieldOf("wood", false).forGetter(Entry::wood),
                Codec.BOOL.optionalFieldOf("silver", false).forGetter(Entry::silver),
                Codec.STRING.optionalFieldOf("target_id", "").forGetter(Entry::targetId),
                Codec.LONG.optionalFieldOf("generated_day", 0L).forGetter(Entry::generatedDay)
        ).apply(instance, Entry::new));

        public Entry {
            questType = questType == null ? "" : questType;
            targetAmount = Math.max(0, targetAmount);
            progress = Math.max(0, Math.min(progress, targetAmount));
            targetId = targetId == null ? "" : targetId;
        }
    }

    public static final TownDailyQuestData EMPTY = new TownDailyQuestData(Optional.empty(), List.of(), Map.of());

    public static final Codec<TownDailyQuestData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Entry.CODEC.optionalFieldOf("offered").forGetter(TownDailyQuestData::offered),
            Entry.CODEC.listOf().optionalFieldOf("active", List.of()).forGetter(TownDailyQuestData::active),
            Codec.unboundedMap(Codec.STRING, Codec.LONG)
                    .optionalFieldOf("last_completed_day", Map.of())
                    .forGetter(TownDailyQuestData::lastCompletedDay)
    ).apply(instance, TownDailyQuestData::new));

    public TownDailyQuestData {
        offered = offered == null ? Optional.empty() : offered;
        if (active == null || active.isEmpty()) {
            active = List.of();
        } else {
            List<Entry> copy = new ArrayList<>();
            for (Entry entry : active) {
                if (entry != null && !entry.questType().isEmpty()) {
                    copy.add(entry);
                }
            }
            active = copy.isEmpty() ? List.of() : List.copyOf(copy);
        }
        if (lastCompletedDay == null || lastCompletedDay.isEmpty()) {
            lastCompletedDay = Map.of();
        } else {
            Map<String, Long> copy = new LinkedHashMap<>();
            for (var entry : lastCompletedDay.entrySet()) {
                if (entry.getKey() != null && !entry.getKey().isEmpty() && entry.getValue() != null) {
                    copy.put(entry.getKey(), entry.getValue());
                }
            }
            lastCompletedDay = copy.isEmpty() ? Map.of() : Map.copyOf(copy);
        }
    }

    public boolean isEmpty() {
        return offered.isEmpty() && active.isEmpty() && lastCompletedDay.isEmpty();
    }
}
