package harvestfestival.knowledge;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import harvestfestival.core.HfCore;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

/** Data-driven collection category definition for StatsBookScreen loaded from stats_collections/*.json. */
public record StatsCollectionCategory(
        Identifier id,
        String titleKey,
        Identifier iconItem,
        int order,
        boolean includePricedItems,
        List<TagKey<Item>> itemTags,
        List<TagKey<Item>> excludeTags
) {
    public static final Identifier DEFAULT_ICON =
            Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "strawberry");

    public static final StatsCollectionCategory DEFAULT_SHIPPING = new StatsCollectionCategory(
            Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "shipping"),
            "harvestfestival.stats.collection.shipping",
            DEFAULT_ICON,
            0,
            true,
            List.of(),
            List.of()
    );

    public static final Codec<TagKey<Item>> ITEM_TAG_CODEC = Codec.STRING.comapFlatMap(
            raw -> {
                String trimmed = raw == null ? "" : raw.trim();
                String normalized = trimmed.startsWith("#") ? trimmed.substring(1) : trimmed;
                Identifier tagId = Identifier.tryParse(normalized);
                return tagId != null
                        ? DataResult.success(TagKey.create(Registries.ITEM, tagId))
                        : DataResult.error(() -> "Invalid item tag identifier: " + raw);
            },
            tag -> tag.location().toString()
    );

    public static final Codec<StatsCollectionCategory> CODEC = RecordCodecBuilder.<RawCategory>create(i -> i.group(
            Identifier.CODEC.fieldOf("id").forGetter(RawCategory::id),
            Codec.STRING.optionalFieldOf("title_key").forGetter(RawCategory::titleKey),
            Identifier.CODEC.optionalFieldOf("icon", DEFAULT_ICON).forGetter(RawCategory::iconItem),
            Codec.INT.optionalFieldOf("order", 0).forGetter(RawCategory::order),
            Codec.BOOL.optionalFieldOf("include_priced_items", false).forGetter(RawCategory::includePricedItems),
            ITEM_TAG_CODEC.listOf().optionalFieldOf("item_tags", List.of()).forGetter(RawCategory::itemTags),
            ITEM_TAG_CODEC.listOf().optionalFieldOf("exclude_tags", List.of()).forGetter(RawCategory::excludeTags)
    ).apply(i, RawCategory::new)).flatXmap(
            raw -> DataResult.success(new StatsCollectionCategory(
                    raw.id(),
                    raw.titleKey()
                            .filter(s -> !s.isBlank())
                            .orElseGet(() -> defaultTitleKey(raw.id())),
                    raw.iconItem(),
                    raw.order(),
                    raw.includePricedItems(),
                    raw.itemTags(),
                    raw.excludeTags()
            )),
            category -> DataResult.success(new RawCategory(
                    category.id(),
                    Optional.of(category.titleKey()),
                    category.iconItem(),
                    category.order(),
                    category.includePricedItems(),
                    category.itemTags(),
                    category.excludeTags()
            ))
    );

    public StatsCollectionCategory {
        Objects.requireNonNull(id, "id");
        titleKey = (titleKey == null || titleKey.isBlank()) ? defaultTitleKey(id) : titleKey;
        iconItem = iconItem == null ? DEFAULT_ICON : iconItem;
        itemTags = itemTags == null ? List.of() : List.copyOf(itemTags);
        excludeTags = excludeTags == null ? List.of() : List.copyOf(excludeTags);
    }

    public static String defaultTitleKey(Identifier id) {
        return id.getNamespace() + ".stats.collection." + id.getPath();
    }

    private record RawCategory(
            Identifier id,
            Optional<String> titleKey,
            Identifier iconItem,
            int order,
            boolean includePricedItems,
            List<TagKey<Item>> itemTags,
            List<TagKey<Item>> excludeTags
    ) {}
}
