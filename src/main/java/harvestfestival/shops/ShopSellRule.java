package harvestfestival.shops;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Explicit buyback rule defining items or tags a shop purchases from the player. */
public record ShopSellRule(
        String id,
        Optional<TagKey<Item>> tag,
        Optional<Identifier> item,
        long price,
        Optional<Integer> stock
) {
    public static final int MAX_STOCK = 10_000;

    public static final Codec<ShopSellRule> CODEC = RecordCodecBuilder.<ShopSellRule>create(i -> i.group(
            Codec.STRING.validate(raw -> raw.isBlank()
                    ? DataResult.error(() -> "Shop sell rule id cannot be blank")
                    : DataResult.success(raw))
                    .fieldOf("id").forGetter(ShopSellRule::id),
            ShopMaterialRequirement.ITEM_TAG_CODEC.optionalFieldOf("tag").forGetter(ShopSellRule::tag),
            Identifier.CODEC.optionalFieldOf("item").forGetter(ShopSellRule::item),
            Codec.LONG.validate(v -> v >= 1L
                    ? DataResult.success(v)
                    : DataResult.error(() -> "Shop sell rule price must be positive: " + v))
                    .fieldOf("price").forGetter(ShopSellRule::price),
            Codec.intRange(1, MAX_STOCK).optionalFieldOf("stock").forGetter(ShopSellRule::stock)
    ).apply(i, ShopSellRule::new)).validate(rule -> {
        if (rule.tag().isPresent() == rule.item().isPresent()) {
            return DataResult.error(() -> "Shop sell rule must specify exactly one of 'tag' or 'item': " + rule.id());
        }
        return DataResult.success(rule);
    });

    public ShopSellRule {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Shop sell rule id cannot be blank");
        }
        tag = tag == null ? Optional.empty() : tag;
        item = item == null ? Optional.empty() : item;
        stock = stock == null ? Optional.empty() : stock;
        if (tag.isPresent() == item.isPresent()) {
            throw new IllegalArgumentException("Shop sell rule must specify exactly one of 'tag' or 'item': " + id);
        }
        if (price < 1L) {
            throw new IllegalArgumentException("Shop sell rule price must be positive: " + price);
        }
        if (stock.isPresent() && (stock.get() < 1 || stock.get() > MAX_STOCK)) {
            throw new IllegalArgumentException("Shop sell rule stock out of range [1.." + MAX_STOCK + "]: " + stock.get());
        }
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
        return new ShopMaterialRequirement(tag, item, 1, Optional.empty()).resolveIcon();
    }

    public String labelKey() {
        return new ShopMaterialRequirement(tag, item, 1, Optional.empty()).labelKey();
    }

    public boolean hasStockLimit() {
        return stock.isPresent();
    }

    /** Returns remaining daily buyback stock, or -1 if unlimited. */
    public int remainingStock(int soldToday) {
        return stock.map(max -> Math.max(0, max - Math.max(0, soldToday))).orElse(-1);
    }
}
