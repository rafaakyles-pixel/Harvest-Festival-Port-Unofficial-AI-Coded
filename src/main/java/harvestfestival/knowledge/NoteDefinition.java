package harvestfestival.knowledge;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

/** Data-driven Notebook entry definition loaded from data/<namespace>/notes/*.json. */
public record NoteDefinition(
        Identifier id,
        NoteCategory category,
        String titleKey,
        String textKey,
        NoteIcon icon,
        boolean secret,
        int order
) {
    public static final Codec<NoteDefinition> CODEC = RecordCodecBuilder.<RawNote>create(i -> i.group(
            Identifier.CODEC.fieldOf("id").forGetter(RawNote::id),
            NoteCategory.CODEC.fieldOf("category").forGetter(RawNote::category),
            Codec.STRING.optionalFieldOf("title_key").forGetter(RawNote::titleKey),
            Codec.STRING.optionalFieldOf("text_key").forGetter(RawNote::textKey),
            NoteIcon.CODEC.optionalFieldOf("icon", NoteIcon.PAPER).forGetter(RawNote::icon),
            Codec.BOOL.optionalFieldOf("secret", false).forGetter(RawNote::secret),
            Codec.INT.optionalFieldOf("order", 0).forGetter(RawNote::order)
    ).apply(i, RawNote::new)).flatXmap(
            raw -> DataResult.success(new NoteDefinition(
                    raw.id(),
                    raw.category(),
                    raw.titleKey().filter(s -> !s.isBlank()).orElseGet(() -> defaultTitleKey(raw.id())),
                    raw.textKey().filter(s -> !s.isBlank()).orElseGet(() -> defaultTextKey(raw.id())),
                    raw.icon(),
                    raw.secret(),
                    raw.order()
            )),
            def -> DataResult.success(new RawNote(
                    def.id(),
                    def.category(),
                    Optional.of(def.titleKey()),
                    Optional.of(def.textKey()),
                    def.icon(),
                    def.secret(),
                    def.order()
            ))
    );

    public NoteDefinition {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(category, "category");
        titleKey = (titleKey == null || titleKey.isBlank()) ? defaultTitleKey(id) : titleKey;
        textKey = (textKey == null || textKey.isBlank()) ? defaultTextKey(id) : textKey;
        icon = icon == null ? NoteIcon.PAPER : icon;
    }

    public static String defaultTitleKey(Identifier id) {
        return id.getNamespace() + ".note." + id.getPath() + ".title";
    }

    public static String defaultTextKey(Identifier id) {
        return id.getNamespace() + ".note." + id.getPath() + ".description";
    }

    public static Component buildLearnedMessage(Identifier noteId, Optional<NoteDefinition> definition) {
        boolean secret = definition.map(NoteDefinition::secret).orElse(false);
        String titleKey = definition.map(NoteDefinition::titleKey).orElseGet(() -> defaultTitleKey(noteId));
        String prefixKey = secret ? "harvestfestival.note.discovered" : "harvestfestival.note.learnt";
        ChatFormatting color = secret ? ChatFormatting.AQUA : ChatFormatting.YELLOW;
        return Component.translatable(prefixKey)
                .append(" ")
                .append(Component.translatable(titleKey).withStyle(color));
    }

    public static void notifyLearned(ServerPlayer player, Identifier noteId) {
        if (player == null || noteId == null) {
            return;
        }
        player.sendSystemMessage(buildLearnedMessage(noteId, NoteRegistry.INSTANCE.get(noteId)));
    }

    private record RawNote(
            Identifier id,
            NoteCategory category,
            Optional<String> titleKey,
            Optional<String> textKey,
            NoteIcon icon,
            boolean secret,
            int order
    ) {}
}
