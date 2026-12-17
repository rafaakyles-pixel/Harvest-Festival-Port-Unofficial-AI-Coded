package harvestfestival.npcs;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import harvestfestival.calendar.Season;
import harvestfestival.calendar.Weather;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.resources.Identifier;

/** Data-driven NPC definition and dialogue catalog entry. */
public record NpcDefinition(
        Identifier id,
        Age age,
        float height,
        float offset,
        Optional<Float> eyeHeight,
        boolean slim,
        Identifier texture,
        List<DialogueEntry> dialogues,
        Optional<NpcSchedule> schedule,
        boolean marriageCandidate
) {
    public NpcDefinition(
            Identifier id,
            Age age,
            float height,
            float offset,
            Optional<Float> eyeHeight,
            boolean slim,
            Identifier texture,
            List<DialogueEntry> dialogues) {
        this(id, age, height, offset, eyeHeight, slim, texture, dialogues, Optional.empty(), false);
    }

    public NpcDefinition(
            Identifier id,
            Age age,
            float height,
            float offset,
            Optional<Float> eyeHeight,
            boolean slim,
            Identifier texture,
            List<DialogueEntry> dialogues,
            Optional<NpcSchedule> schedule) {
        this(id, age, height, offset, eyeHeight, slim, texture, dialogues, schedule, false);
    }

    public static final Codec<NpcDefinition> CODEC = RecordCodecBuilder.create(i -> i.group(
            Identifier.CODEC.fieldOf("id").forGetter(NpcDefinition::id),
            Age.CODEC.optionalFieldOf("age", Age.ADULT).forGetter(NpcDefinition::age),
            Codec.FLOAT.optionalFieldOf("height", 1.0F).forGetter(NpcDefinition::height),
            Codec.FLOAT.optionalFieldOf("offset", 0.0F).forGetter(NpcDefinition::offset),
            Codec.floatRange(0.1F, 10.0F).optionalFieldOf("eye_height").forGetter(NpcDefinition::eyeHeight),
            Codec.BOOL.optionalFieldOf("slim", false).forGetter(NpcDefinition::slim),
            Identifier.CODEC.fieldOf("texture").forGetter(NpcDefinition::texture),
            DialogueEntry.CODEC.listOf().optionalFieldOf("dialogues", List.of()).forGetter(NpcDefinition::dialogues),
            NpcSchedule.CODEC.optionalFieldOf("schedule").forGetter(NpcDefinition::schedule),
            Codec.BOOL.optionalFieldOf("marriage_candidate", false).forGetter(NpcDefinition::marriageCandidate)
    ).apply(i, NpcDefinition::new));

    public String nameKey() {
        return id.getNamespace() + ".npc." + id.getPath() + ".name";
    }

    public enum Age {
        CHILD, ADULT, ELDER;

        public static final Codec<Age> CODEC = Codec.STRING.comapFlatMap(
                raw -> switch (raw.toLowerCase(Locale.ROOT)) {
                    case "child" -> DataResult.success(CHILD);
                    case "adult" -> DataResult.success(ADULT);
                    case "elder" -> DataResult.success(ELDER);
                    default -> DataResult.error(() -> "Invalid NPC age: " + raw);
                },
                age -> age.name().toLowerCase(Locale.ROOT)
        );
    }

    public record DialogueEntry(
            String key,
            String type,
            Optional<String> weather,
            Optional<String> season,
            Optional<String> requiresSystem,
            Optional<Identifier> requiresQuest,
            Optional<Identifier> requiresNotQuest,
            Optional<Identifier> festival
    ) {
        public DialogueEntry(
                String key,
                String type,
                Optional<String> weather,
                Optional<String> requiresSystem) {
            this(key, type, weather, Optional.empty(), requiresSystem, Optional.empty(), Optional.empty(), Optional.empty());
        }

        public DialogueEntry(
                String key,
                String type,
                Optional<String> weather,
                Optional<String> requiresSystem,
                Optional<Identifier> requiresQuest,
                Optional<Identifier> requiresNotQuest) {
            this(key, type, weather, Optional.empty(), requiresSystem, requiresQuest, requiresNotQuest, Optional.empty());
        }

        public DialogueEntry(
                String key,
                String type,
                Optional<String> weather,
                Optional<String> requiresSystem,
                Optional<Identifier> requiresQuest,
                Optional<Identifier> requiresNotQuest,
                Optional<Identifier> festival) {
            this(key, type, weather, Optional.empty(), requiresSystem, requiresQuest, requiresNotQuest, festival);
        }

        public static final Codec<DialogueEntry> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("key").forGetter(DialogueEntry::key),
                Codec.STRING.optionalFieldOf("type", "greeting").forGetter(DialogueEntry::type),
                Codec.STRING.optionalFieldOf("weather").forGetter(DialogueEntry::weather),
                Codec.STRING.optionalFieldOf("season").forGetter(DialogueEntry::season),
                Codec.STRING.optionalFieldOf("requires_system").forGetter(DialogueEntry::requiresSystem),
                Identifier.CODEC.optionalFieldOf("requires_quest").forGetter(DialogueEntry::requiresQuest),
                Identifier.CODEC.optionalFieldOf("requires_not_quest").forGetter(DialogueEntry::requiresNotQuest),
                Identifier.CODEC.optionalFieldOf("festival").forGetter(DialogueEntry::festival)
        ).apply(i, DialogueEntry::new));

        public boolean isAvailable() {
            return requiresSystem.isEmpty();
        }

        public boolean matchesQuests(Predicate<Identifier> completedQuests) {
            if (requiresQuest.isPresent() && !completedQuests.test(requiresQuest.get())) {
                return false;
            }
            if (requiresNotQuest.isPresent() && completedQuests.test(requiresNotQuest.get())) {
                return false;
            }
            return true;
        }

        public boolean matchesEnvironment(Optional<Season> currentSeason, Optional<Weather> currentWeather) {
            if (season.isPresent()) {
                if (currentSeason.isEmpty() || !season.get().equalsIgnoreCase(currentSeason.get().getSerializedName())) {
                    return false;
                }
            }
            if (weather.isPresent()) {
                if (currentWeather.isEmpty() || !weather.get().equalsIgnoreCase(currentWeather.get().getSerializedName())) {
                    return false;
                }
            }
            return true;
        }

        public boolean isSelectable(Predicate<Identifier> completedQuests) {
            return isAvailable() && matchesQuests(completedQuests);
        }

        public boolean isSelectable(
                Predicate<Identifier> completedQuests,
                Optional<Season> currentSeason,
                Optional<Weather> currentWeather) {
            return isSelectable(completedQuests) && matchesEnvironment(currentSeason, currentWeather);
        }
    }
}
