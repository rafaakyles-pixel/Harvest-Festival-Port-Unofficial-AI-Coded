package harvestfestival.npcs;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

/** Data-driven gift preferences for default or per-NPC overrides. */
public record GiftPreferences(
        Map<GiftCategory, GiftQuality> categories,
        List<ItemRule> items
) {
    public static final GiftPreferences EMPTY = new GiftPreferences(Map.of(), List.of());

    public static final Codec<GiftPreferences> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.unboundedMap(GiftCategory.CODEC, GiftQuality.CODEC)
                    .optionalFieldOf("categories", Map.of())
                    .forGetter(GiftPreferences::categories),
            ItemRule.CODEC.listOf()
                    .optionalFieldOf("items", List.of())
                    .forGetter(GiftPreferences::items)
    ).apply(instance, GiftPreferences::new));

    public GiftPreferences {
        categories = categories == null ? Map.of() : Map.copyOf(categories);
        items = items == null ? List.of() : List.copyOf(items);
    }

    public record ItemMatcher(Optional<TagKey<Item>> tag, Optional<Identifier> item) {
        public static final Codec<ItemMatcher> CODEC = Codec.STRING.comapFlatMap(
                raw -> {
                    if (raw.startsWith("#")) {
                        Identifier id = Identifier.tryParse(raw.substring(1));
                        return id != null
                                ? DataResult.success(new ItemMatcher(Optional.of(TagKey.create(Registries.ITEM, id)), Optional.empty()))
                                : DataResult.error(() -> "Invalid item tag: " + raw);
                    }
                    Identifier id = Identifier.tryParse(raw);
                    return id != null
                            ? DataResult.success(new ItemMatcher(Optional.empty(), Optional.of(id)))
                            : DataResult.error(() -> "Invalid item identifier: " + raw);
                },
                matcher -> matcher.tag()
                        .map(t -> "#" + t.location())
                        .orElseGet(() -> matcher.item().map(Identifier::toString).orElse(""))
        );

        public boolean matches(GiftSubject subject) {
            if (tag.isPresent()) {
                return subject.is(tag.get());
            }
            return item.isPresent() && item.get().equals(subject.itemId());
        }
    }

    public record ItemRule(
            ItemMatcher item,
            GiftQuality quality,
            Optional<Identifier> requiresEffect
    ) {
        public static final Codec<ItemRule> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                ItemMatcher.CODEC.fieldOf("item").forGetter(ItemRule::item),
                GiftQuality.CODEC.fieldOf("quality").forGetter(ItemRule::quality),
                Identifier.CODEC.optionalFieldOf("requires_effect").forGetter(ItemRule::requiresEffect)
        ).apply(instance, ItemRule::new));

        public boolean matches(GiftSubject subject) {
            if (!item.matches(subject)) {
                return false;
            }
            return requiresEffect.isEmpty() || subject.hasEffect(requiresEffect.get());
        }
    }
}
