package harvestfestival.shipping;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Overworld SavedData storing per-world shipping price overrides configured via /hf shipping. */
public final class WorldShippingPrices extends SavedData {
    private static final Codec<Map<Identifier, Long>> PRICES_CODEC =
            Codec.unboundedMap(Identifier.CODEC, Codec.LONG);

    public static final Codec<WorldShippingPrices> CODEC = RecordCodecBuilder.create(i -> i.group(
            PRICES_CODEC.optionalFieldOf("prices", Map.of()).forGetter(data -> data.prices)
    ).apply(i, WorldShippingPrices::new));

    public static final SavedDataType<WorldShippingPrices> TYPE = new SavedDataType<>(
            Identifier.parse("harvestfestival:world_shipping_prices"),
            WorldShippingPrices::new,
            CODEC
    );

    private final Map<Identifier, Long> prices = new TreeMap<>(Comparator.comparing(Identifier::toString));

    public WorldShippingPrices() {}

    private WorldShippingPrices(Map<Identifier, Long> loaded) {
        if (loaded != null) {
            for (var entry : loaded.entrySet()) {
                if (entry.getKey() != null && entry.getValue() != null && entry.getValue() > 0L) {
                    this.prices.put(entry.getKey(), entry.getValue());
                }
            }
        }
    }

    public static WorldShippingPrices get(ServerLevel overworld) {
        return overworld.getDataStorage().computeIfAbsent(TYPE);
    }

    public long getPrice(Identifier itemId) {
        return itemId == null ? 0L : prices.getOrDefault(itemId, 0L);
    }

    public void setPrice(Identifier itemId, long price) {
        Objects.requireNonNull(itemId, "itemId");
        if (price <= 0L) {
            throw new IllegalArgumentException("Shipping price must be positive: " + price);
        }
        prices.put(itemId, price);
        setDirty();
        ShippingPrices.setWorldOverrides(all());
    }

    public boolean removePrice(Identifier itemId) {
        if (itemId == null || prices.remove(itemId) == null) {
            return false;
        }
        setDirty();
        ShippingPrices.setWorldOverrides(all());
        return true;
    }

    public Map<Identifier, Long> all() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(prices));
    }

    public static void onServerStarted(ServerStartedEvent event) {
        ShippingPrices.setWorldOverrides(get(event.getServer().overworld()).all());
    }

    public static void onServerStopped(ServerStoppedEvent event) {
        ShippingPrices.clearWorldOverrides();
    }
}
