package harvestfestival.shops;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Tag- or item-based material requirement consumed alongside gold when purchasing a shop listing. */
public record ShopMaterialRequirement(
        Optional<TagKey<Item>> tag,
        Optional<Identifier> item,
        int count,
        Optional<Identifier> icon
) {
    public static final int MAX_COUNT = 10_000;
    private static final Identifier FALLBACK_ICON = Identifier.parse("minecraft:oak_log");

    private static final Map<Identifier, Identifier> DEFAULT_TAG_ICONS = Map.ofEntries(
            Map.entry(Identifier.parse("minecraft:logs"), Identifier.parse("minecraft:oak_log")),
            Map.entry(Identifier.parse("c:stones"), Identifier.parse("minecraft:stone")),
            Map.entry(Identifier.parse("c:ingots/iron"), Identifier.parse("minecraft:iron_ingot")),
            Map.entry(Identifier.parse("c:ingots/copper"), Identifier.parse("minecraft:copper_ingot")),
            Map.entry(Identifier.parse("c:ingots/silver"), Identifier.parse("harvestfestival:silver")),
            Map.entry(Identifier.parse("c:ingots/gold"), Identifier.parse("minecraft:gold_ingot")),
            Map.entry(Identifier.parse("c:gems/adamantite"), Identifier.parse("harvestfestival:adamantite")),
            Map.entry(Identifier.parse("c:glass_blocks"), Identifier.parse("minecraft:glass")),
            Map.entry(Identifier.parse("minecraft:planks"), Identifier.parse("minecraft:oak_planks")),
            Map.entry(Identifier.parse("c:bricks/normal"), Identifier.parse("minecraft:brick")),
            Map.entry(Identifier.parse("c:bricks"), Identifier.parse("minecraft:brick")),
            Map.entry(Identifier.parse("minecraft:saplings"), Identifier.parse("minecraft:oak_sapling"))
    );

    public static final Codec<TagKey<Item>> ITEM_TAG_CODEC = Codec.STRING.comapFlatMap(
            raw -> {
                String clean = raw.startsWith("#") ? raw.substring(1) : raw;
                Identifier tagId = Identifier.tryParse(clean);
                return tagId != null
                        ? DataResult.success(TagKey.create(Registries.ITEM, tagId))
                        : DataResult.error(() -> "Invalid item tag identifier: " + raw);
            },
            tag -> tag.location().toString()
    );

    public static final Codec<ShopMaterialRequirement> CODEC = RecordCodecBuilder.<ShopMaterialRequirement>create(i -> i.group(
            ITEM_TAG_CODEC.optionalFieldOf("tag").forGetter(ShopMaterialRequirement::tag),
            Identifier.CODEC.optionalFieldOf("item").forGetter(ShopMaterialRequirement::item),
            Codec.intRange(1, MAX_COUNT).fieldOf("count").forGetter(ShopMaterialRequirement::count),
            Identifier.CODEC.optionalFieldOf("icon").forGetter(ShopMaterialRequirement::icon)
    ).apply(i, ShopMaterialRequirement::new)).validate(req -> {
        if (req.tag().isPresent() == req.item().isPresent()) {
            return DataResult.error(() -> "Shop material requirement must specify exactly one of 'tag' or 'item'");
        }
        return DataResult.success(req);
    });

    public ShopMaterialRequirement {
        tag = tag == null ? Optional.empty() : tag;
        item = item == null ? Optional.empty() : item;
        icon = icon == null ? Optional.empty() : icon;
        if (tag.isPresent() == item.isPresent()) {
            throw new IllegalArgumentException("Shop material requirement must specify exactly one of 'tag' or 'item'");
        }
        if (count < 1 || count > MAX_COUNT) {
            throw new IllegalArgumentException("Shop material requirement count out of range [1.." + MAX_COUNT + "]: " + count);
        }
    }

    public static ShopMaterialRequirement ofTag(String tagId, int count) {
        String clean = tagId.startsWith("#") ? tagId.substring(1) : tagId;
        return new ShopMaterialRequirement(
                Optional.of(TagKey.create(Registries.ITEM, Identifier.parse(clean))),
                Optional.empty(),
                count,
                Optional.empty());
    }

    public static ShopMaterialRequirement ofItem(Identifier itemId, int count) {
        return new ShopMaterialRequirement(Optional.empty(), Optional.of(itemId), count, Optional.empty());
    }

    public boolean matches(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        if (tag.isPresent()) {
            return stack.is(tag.get());
        }
        return item.isPresent() && item.get().equals(BuiltInRegistries.ITEM.getKey(stack.getItem()));
    }

    public boolean matches(Identifier itemId, Predicate<TagKey<Item>> tagCheck) {
        if (itemId == null) {
            return false;
        }
        if (tag.isPresent()) {
            return tagCheck.test(tag.get());
        }
        return item.isPresent() && item.get().equals(itemId);
    }

    public Identifier resolveIcon() {
        if (icon.isPresent()) {
            return icon.get();
        }
        if (item.isPresent()) {
            return item.get();
        }
        if (tag.isPresent()) {
            Identifier loc = tag.get().location();
            Identifier mapped = DEFAULT_TAG_ICONS.get(loc);
            if (mapped != null) {
                return mapped;
            }
            try {
                for (var holder : BuiltInRegistries.ITEM.getTagOrEmpty(tag.get())) {
                    return BuiltInRegistries.ITEM.getKey(holder.value());
                }
            } catch (RuntimeException ignored) {
                // Safe fallback when tags are unbound in pure unit tests.
            }
        }
        return FALLBACK_ICON;
    }

    public String labelKey() {
        if (tag.isPresent()) {
            Identifier loc = tag.get().location();
            return "tag.item." + loc.getNamespace() + "." + loc.getPath().replace('/', '.');
        }
        Identifier id = item.orElse(FALLBACK_ICON);
        try {
            var opt = BuiltInRegistries.ITEM.getOptional(id);
            if (opt.isPresent()) {
                return opt.get().getDescriptionId();
            }
        } catch (RuntimeException ignored) {
            // Safe fallback when registries are uninitialized in pure unit tests.
        }
        return "item." + id.getNamespace() + "." + id.getPath();
    }
}
