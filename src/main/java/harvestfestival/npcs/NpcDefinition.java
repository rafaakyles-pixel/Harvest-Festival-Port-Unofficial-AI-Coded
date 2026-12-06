package harvestfestival.npcs;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.resources.Identifier;

/** Data-driven NPC definition and dialogue catalog entry. */
public record NpcDefinition(
        Identifier id,
        Age age,
        float height,
        float offset,
        boolean slim,
        Identifier texture,
        List<DialogueEntry> dialogues
) {
    public static final Codec<NpcDefinition> CODEC = RecordCodecBuilder.create(i -> i.group(
            Identifier.CODEC.fieldOf("id").forGetter(NpcDefinition::id),
            Age.CODEC.optionalFieldOf("age", Age.ADULT).forGetter(NpcDefinition::age),
            Codec.FLOAT.optionalFieldOf("height", 1.0F).forGetter(NpcDefinition::height),
            Codec.FLOAT.optionalFieldOf("offset", 0.0F).forGetter(NpcDefinition::offset),
            Codec.BOOL.optionalFieldOf("slim", false).forGetter(NpcDefinition::slim),
            Identifier.CODEC.fieldOf("texture").forGetter(NpcDefinition::texture),
            DialogueEntry.CODEC.listOf().optionalFieldOf("dialogues", List.of()).forGetter(NpcDefinition::dialogues)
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
            Optional<String> requiresSystem
    ) {
        public static final Codec<DialogueEntry> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("key").forGetter(DialogueEntry::key),
                Codec.STRING.optionalFieldOf("type", "greeting").forGetter(DialogueEntry::type),
                Codec.STRING.optionalFieldOf("weather").forGetter(DialogueEntry::weather),
                Codec.STRING.optionalFieldOf("requires_system").forGetter(DialogueEntry::requiresSystem)
        ).apply(i, DialogueEntry::new));

        public boolean isAvailable() {
            return requiresSystem.isEmpty();
        }
    }
}
