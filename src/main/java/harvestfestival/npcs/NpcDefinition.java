package harvestfestival.npcs;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import harvestfestival.calendar.Season;
import harvestfestival.calendar.Weather;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;

/** Data-driven NPC definition, optional dialogue box theme, and dialogue catalog entry. */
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
        boolean marriageCandidate,
        Optional<ChatTheme> chatTheme,
        boolean invitable,
        List<Identifier> family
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
        this(id, age, height, offset, eyeHeight, slim, texture, dialogues, Optional.empty(), false, Optional.empty(), true, List.of());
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
        this(id, age, height, offset, eyeHeight, slim, texture, dialogues, schedule, false, Optional.empty(), true, List.of());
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
            Optional<NpcSchedule> schedule,
            boolean marriageCandidate) {
        this(id, age, height, offset, eyeHeight, slim, texture, dialogues, schedule, marriageCandidate, Optional.empty(), true, List.of());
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
            Optional<NpcSchedule> schedule,
            boolean marriageCandidate,
            Optional<ChatTheme> chatTheme) {
        this(id, age, height, offset, eyeHeight, slim, texture, dialogues, schedule, marriageCandidate, chatTheme, true, List.of());
    }

    public NpcDefinition {
        chatTheme = chatTheme == null ? Optional.empty() : chatTheme;
        family = (family == null || family.isEmpty()) ? List.of() : List.copyOf(family);
    }

    public boolean canInvite() {
        return age == Age.ADULT && invitable;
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
            Codec.BOOL.optionalFieldOf("marriage_candidate", false).forGetter(NpcDefinition::marriageCandidate),
            ChatTheme.CODEC.optionalFieldOf("chat_theme").forGetter(NpcDefinition::chatTheme),
            Codec.BOOL.optionalFieldOf("invitable", true).forGetter(NpcDefinition::invitable),
            Identifier.CODEC.listOf().optionalFieldOf("family", List.of()).forGetter(NpcDefinition::family)
    ).apply(i, NpcDefinition::new));

    /** Optional per-NPC dialogue box frame and thematic corner icon override. */
    public record ChatTheme(
            Optional<Identifier> dialogueBoxSprite,
            Optional<Identifier> nameTagSprite,
            Optional<Identifier> portraitFrameSprite,
            Optional<Integer> borderTint,
            Optional<Identifier> cornerIcon,
            Optional<Identifier> cornerItem
    ) {
        public static final ChatTheme DEFAULT = new ChatTheme(
                Optional.empty(), Optional.empty(), Optional.empty(),
                Optional.empty(), Optional.empty(), Optional.empty());

        private static final Codec<Integer> HEX_COLOR_CODEC = Codec.STRING.comapFlatMap(
                ChatTheme::parseHexColor,
                color -> String.format(Locale.ROOT, "#%08X", color));

        public static final Codec<ChatTheme> CODEC = RecordCodecBuilder.create(i -> i.group(
                Identifier.CODEC.optionalFieldOf("dialogue_box_sprite").forGetter(ChatTheme::dialogueBoxSprite),
                Identifier.CODEC.optionalFieldOf("name_tag_sprite").forGetter(ChatTheme::nameTagSprite),
                Identifier.CODEC.optionalFieldOf("portrait_frame_sprite").forGetter(ChatTheme::portraitFrameSprite),
                HEX_COLOR_CODEC.optionalFieldOf("border_tint").forGetter(ChatTheme::borderTint),
                Identifier.CODEC.optionalFieldOf("corner_icon").forGetter(ChatTheme::cornerIcon),
                Identifier.CODEC.optionalFieldOf("corner_item").forGetter(ChatTheme::cornerItem)
        ).apply(i, ChatTheme::new));

        public static final StreamCodec<ByteBuf, ChatTheme> STREAM_CODEC = StreamCodec.of(
                (buf, theme) -> {
                    encodeOptId(buf, theme.dialogueBoxSprite);
                    encodeOptId(buf, theme.nameTagSprite);
                    encodeOptId(buf, theme.portraitFrameSprite);
                    ByteBufCodecs.BOOL.encode(buf, theme.borderTint.isPresent());
                    if (theme.borderTint.isPresent()) {
                        ByteBufCodecs.INT.encode(buf, theme.borderTint.get());
                    }
                    encodeOptId(buf, theme.cornerIcon);
                    encodeOptId(buf, theme.cornerItem);
                },
                buf -> new ChatTheme(
                        decodeOptId(buf),
                        decodeOptId(buf),
                        decodeOptId(buf),
                        ByteBufCodecs.BOOL.decode(buf) ? Optional.of(ByteBufCodecs.INT.decode(buf)) : Optional.empty(),
                        decodeOptId(buf),
                        decodeOptId(buf)
                )
        );

        public ChatTheme {
            dialogueBoxSprite = dialogueBoxSprite == null ? Optional.empty() : dialogueBoxSprite;
            nameTagSprite = nameTagSprite == null ? Optional.empty() : nameTagSprite;
            portraitFrameSprite = portraitFrameSprite == null ? Optional.empty() : portraitFrameSprite;
            borderTint = borderTint == null ? Optional.empty() : borderTint;
            cornerIcon = cornerIcon == null ? Optional.empty() : cornerIcon;
            cornerItem = cornerItem == null ? Optional.empty() : cornerItem;
        }

        public boolean isDefault() {
            return dialogueBoxSprite.isEmpty()
                    && nameTagSprite.isEmpty()
                    && portraitFrameSprite.isEmpty()
                    && borderTint.isEmpty()
                    && cornerIcon.isEmpty()
                    && cornerItem.isEmpty();
        }

        private static void encodeOptId(ByteBuf buf, Optional<Identifier> opt) {
            ByteBufCodecs.STRING_UTF8.encode(buf, opt.map(Identifier::toString).orElse(""));
        }

        private static Optional<Identifier> decodeOptId(ByteBuf buf) {
            String raw = ByteBufCodecs.STRING_UTF8.decode(buf);
            if (raw.isEmpty()) {
                return Optional.empty();
            }
            return Optional.ofNullable(Identifier.tryParse(raw));
        }

        private static DataResult<Integer> parseHexColor(String raw) {
            if (raw == null || raw.isBlank()) {
                return DataResult.error(() -> "Empty hex color");
            }
            String hex = raw.trim();
            if (hex.startsWith("#")) {
                hex = hex.substring(1);
            } else if (hex.startsWith("0x") || hex.startsWith("0X")) {
                hex = hex.substring(2);
            }
            if (hex.length() != 6 && hex.length() != 8) {
                return DataResult.error(() -> "Expected #RRGGBB or #AARRGGBB hex color: " + raw);
            }
            try {
                int parsed = (int) Long.parseLong(hex, 16);
                if (hex.length() == 6) {
                    parsed |= 0xFF000000;
                }
                return DataResult.success(parsed);
            } catch (NumberFormatException ex) {
                return DataResult.error(() -> "Invalid hex color: " + raw);
            }
        }
    }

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
