package harvestfestival.shops;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import harvestfestival.calendar.NewDayEvent;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/** Overworld SavedData tracking daily shop purchase counts and resetting on NewDayEvent. */
public final class ShopStockData extends SavedData {
    public static final String SELL_KEY_PREFIX = "sell:";

    private static final Codec<Map<Identifier, Map<String, Integer>>> PURCHASED_CODEC =
            Codec.unboundedMap(Identifier.CODEC, Codec.unboundedMap(Codec.STRING, Codec.INT));

    public static final Codec<ShopStockData> CODEC = RecordCodecBuilder.create(i -> i.group(
            PURCHASED_CODEC.optionalFieldOf("purchased", Map.of()).forGetter(data -> data.purchased),
            Codec.LONG.optionalFieldOf("last_reset_cycle", -1L).forGetter(data -> data.lastResetCycle)
    ).apply(i, ShopStockData::new));

    public static final SavedDataType<ShopStockData> TYPE = new SavedDataType<>(
            Identifier.parse("harvestfestival:shop_stock"),
            ShopStockData::new,
            CODEC
    );

    private final Map<Identifier, Map<String, Integer>> purchased = new LinkedHashMap<>();
    private long lastResetCycle = -1L;

    public ShopStockData() {}

    private ShopStockData(Map<Identifier, Map<String, Integer>> loaded, long lastResetCycle) {
        for (var entry : loaded.entrySet()) {
            Map<String, Integer> perShop = new LinkedHashMap<>();
            for (var listingEntry : entry.getValue().entrySet()) {
                if (listingEntry.getValue() > 0) {
                    perShop.put(listingEntry.getKey(), listingEntry.getValue());
                }
            }
            if (!perShop.isEmpty()) {
                this.purchased.put(entry.getKey(), perShop);
            }
        }
        this.lastResetCycle = lastResetCycle;
    }

    public static ShopStockData get(ServerLevel overworld) {
        return overworld.getDataStorage().computeIfAbsent(TYPE);
    }

    public int getPurchased(Identifier shopId, String listingId) {
        Map<String, Integer> perShop = purchased.get(shopId);
        return perShop == null ? 0 : perShop.getOrDefault(listingId, 0);
    }

    public int remainingStock(Identifier shopId, ShopListing listing) {
        return listing.remainingStock(getPurchased(shopId, listing.id()));
    }

    public void recordPurchase(Identifier shopId, String listingId, int quantity) {
        if (quantity <= 0) {
            return;
        }
        Map<String, Integer> perShop = purchased.computeIfAbsent(shopId, k -> new LinkedHashMap<>());
        int current = perShop.getOrDefault(listingId, 0);
        int updated = Math.addExact(current, quantity);
        perShop.put(listingId, updated);
        setDirty();
    }

    public int getSold(Identifier shopId, String ruleId) {
        return getPurchased(shopId, SELL_KEY_PREFIX + ruleId);
    }

    public int remainingSellStock(Identifier shopId, ShopSellRule rule) {
        return rule.remainingStock(getSold(shopId, rule.id()));
    }

    public void recordSale(Identifier shopId, String ruleId, int quantity) {
        recordPurchase(shopId, SELL_KEY_PREFIX + ruleId, quantity);
    }

    public long lastResetCycle() {
        return lastResetCycle;
    }

    public boolean resetDaily(long cycle) {
        if (cycle > 0L && cycle <= lastResetCycle) {
            return false;
        }
        boolean hadEntries = !purchased.isEmpty();
        purchased.clear();
        if (cycle > 0L) {
            lastResetCycle = cycle;
        }
        if (hadEntries || cycle > 0L) {
            setDirty();
        }
        return true;
    }

    public static void onNewDay(NewDayEvent event) {
        get(event.getServer().overworld()).resetDaily(event.getCycle());
    }
}
