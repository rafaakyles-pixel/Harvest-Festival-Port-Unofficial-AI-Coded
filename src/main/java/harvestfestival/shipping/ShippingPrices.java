package harvestfestival.shipping;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.Strictness;
import com.mojang.logging.LogUtils;
import harvestfestival.core.HfCore;
import harvestfestival.core.SizeableContract;
import java.io.IOException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.AddServerReloadListenersEvent;

public final class ShippingPrices extends SimplePreparableReloadListener<ShippingPrices.Table>
        implements ShippingValueService {
    public static final ShippingPrices INSTANCE = new ShippingPrices();
    private static final String DIRECTORY = "shipping_prices";
    private static final Gson JSON = new GsonBuilder().setStrictness(Strictness.STRICT).create();
    private static final Consumer<String> WARN = message -> LogUtils.getLogger().warn(message);
    private volatile Table active = new Table(Map.of(), Map.of());
    private volatile Map<Identifier, Long> worldOverrides = Map.of();

    public static void register(AddServerReloadListenersEvent event) {
        event.addListener(Identifier.fromNamespaceAndPath(HfCore.MOD_ID, DIRECTORY), INSTANCE);
    }

    public static void setWorldOverrides(Map<Identifier, Long> overrides) {
        if (overrides == null || overrides.isEmpty()) {
            INSTANCE.worldOverrides = Map.of();
            return;
        }
        Map<Identifier, Long> clean = new HashMap<>();
        for (var entry : overrides.entrySet()) {
            if (entry.getKey() != null && entry.getValue() != null && entry.getValue() > 0L) {
                clean.put(entry.getKey(), entry.getValue());
            }
        }
        INSTANCE.worldOverrides = Map.copyOf(clean);
    }

    public static void clearWorldOverrides() {
        INSTANCE.worldOverrides = Map.of();
    }

    @Override
    protected Table prepare(ResourceManager manager, ProfilerFiller profiler) {
        return read(manager.listResources(DIRECTORY, id -> id.getNamespace().equals(HfCore.MOD_ID)
                && id.getPath().endsWith(".json")), WARN);
    }

    static Table read(Map<Identifier, Resource> resources, Consumer<String> warn) {
        Map<Item, PriceRule> items = new HashMap<>();
        Map<TagKey<Item>, TagPrice> tags = new HashMap<>();
        for (var entry : resources.entrySet()) {
            var path = entry.getKey().getPath();
            try (var reader = entry.getValue().openAsReader()) {
                String[] parts = path.substring(DIRECTORY.length() + 1, path.length() - 5).split("/", 3);
                if (parts.length != 3) throw new IllegalArgumentException("expected kind/namespace/path");
                var target = Identifier.fromNamespaceAndPath(parts[1], parts[2]);
                var rule = JSON.fromJson(reader, JsonObject.class);
                PriceRule priceRule = parseRule(rule);
                switch (parts[0]) {
                    case "items" -> {
                        var item = BuiltInRegistries.ITEM.getOptional(target)
                                .orElseThrow(() -> new IllegalArgumentException("unknown item " + target));
                        items.put(item, priceRule);
                    }
                    case "tags" -> tags.put(TagKey.create(Registries.ITEM, target),
                            new TagPrice(priceRule, Integer.parseInt(integer(rule, "priority"))));
                    default -> throw new IllegalArgumentException("expected items or tags");
                }
            } catch (IOException | RuntimeException ex) {
                warn.accept("Ignoring shipping price " + entry.getKey() + ": " + ex.getMessage());
            }
        }
        return new Table(Map.copyOf(items), Map.copyOf(tags));
    }

    private static PriceRule parseRule(JsonObject rule) {
        if (rule == null) {
            throw new IllegalArgumentException("empty rule object");
        }
        var sizedNode = rule.get("sized_prices");
        if (sizedNode != null) {
            if (!sizedNode.isJsonObject()) {
                throw new IllegalArgumentException("expected object sized_prices");
            }
            var sized = sizedNode.getAsJsonObject();
            long small = positiveLong(sized, "small");
            long medium = positiveLong(sized, "medium");
            long large = positiveLong(sized, "large");
            return new PriceRule(small, new SizedPrice(small, medium, large));
        }
        long price = positiveLong(rule, "price");
        return new PriceRule(price, null);
    }

    private static long positiveLong(JsonObject obj, String field) {
        long value = Long.parseLong(integer(obj, field));
        if (value <= 0L) {
            throw new IllegalArgumentException(field + " must be positive");
        }
        return value;
    }

    private static String integer(JsonObject rule, String field) {
        var value = rule == null ? null : rule.get(field);
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) {
            throw new IllegalArgumentException("expected integer " + field);
        }
        return value.getAsString();
    }

    @Override
    protected void apply(Table prices, ResourceManager manager, ProfilerFiller profiler) {
        active = prices;
    }

    @Override
    public long getSellValue(ItemStack stack) {
        return price(stack);
    }

    public long price(ItemStack stack) {
        if (stack.isEmpty()) {
            return 0L;
        }
        long customValue = PlayerShipping.testPrice(stack);
        if (customValue > 0L) {
            return customValue;
        }
        if (!worldOverrides.isEmpty()) {
            Identifier itemId = BuiltInRegistries.ITEM.getKey(stack.getItem());
            Long override = worldOverrides.get(itemId);
            if (override != null && override > 0L) {
                return override;
            }
        }
        return active.price(stack, WARN);
    }

    public Optional<SizedPrice> sizedPriceOf(ItemStack stack) {
        if (stack.isEmpty()) {
            return Optional.empty();
        }
        if (!worldOverrides.isEmpty()) {
            Identifier itemId = BuiltInRegistries.ITEM.getKey(stack.getItem());
            Long override = worldOverrides.get(itemId);
            if (override != null && override > 0L) {
                return Optional.empty();
            }
        }
        return active.sizedPriceOf(stack);
    }

    private record PriceRule(long fixedPrice, @Nullable SizedPrice sizedPrice) {
        long resolve(ItemStack stack) {
            return sizedPrice != null ? sizedPrice.forSize(SizeableContract.getSize(stack)) : fixedPrice;
        }

        long tieBreakValue() {
            return sizedPrice != null ? sizedPrice.large() : fixedPrice;
        }
    }

    private record TagPrice(PriceRule rule, int priority) {}

    static final class Table {
        private final Map<Item, PriceRule> items;
        private final Map<TagKey<Item>, TagPrice> tags;
        private final Set<Item> warned = new HashSet<>();

        private Table(Map<Item, PriceRule> items, Map<TagKey<Item>, TagPrice> tags) {
            this.items = items;
            this.tags = tags;
        }

        Optional<SizedPrice> sizedPriceOf(ItemStack stack) {
            var specific = items.get(stack.getItem());
            if (specific != null) {
                return Optional.ofNullable(specific.sizedPrice());
            }
            TagPrice best = bestTag(stack, null);
            return best == null ? Optional.empty() : Optional.ofNullable(best.rule().sizedPrice());
        }

        long price(ItemStack stack, Consumer<String> warn) {
            if (stack.isEmpty()) return 0;
            var specific = items.get(stack.getItem());
            if (specific != null) return specific.resolve(stack);
            TagPrice best = bestTag(stack, warn);
            if (best == null) return PlayerShipping.testPrice(stack);
            return best.rule().resolve(stack);
        }

        @Nullable
        private TagPrice bestTag(ItemStack stack, @Nullable Consumer<String> warn) {
            TagPrice best = null;
            var winners = new TreeSet<Identifier>();
            for (var entry : tags.entrySet()) {
                var candidate = entry.getValue();
                if (!stack.typeHolder().is(entry.getKey())) continue;
                if (best != null && candidate.priority < best.priority) continue;
                if (best == null || candidate.priority > best.priority) {
                    winners.clear();
                    best = candidate;
                }
                winners.add(entry.getKey().location());
                if (candidate.rule().tieBreakValue() > best.rule().tieBreakValue()) best = candidate;
            }
            if (best != null && warn != null && winners.size() > 1 && warned.add(stack.getItem())) {
                warn.accept("Tied shipping tags " + winners + " for " + stack.typeHolder()
                        + " at priority " + best.priority + "; using " + best.rule().tieBreakValue());
            }
            return best;
        }
    }
}
