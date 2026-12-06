package harvestfestival.shops;

import harvestfestival.calendar.CalendarDate;
import harvestfestival.calendar.WorldCalendar;
import harvestfestival.npcs.HfNpcEntity;
import harvestfestival.player.PlayerGold;
import harvestfestival.quests.PlayerQuests;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.network.PacketDistributor;

/** Authoritative server-side validation and execution for opening shops and purchasing items. */
public final class ShopTransactions {
    public static final double MAX_INTERACT_DISTANCE_SQR = 64.0D;
    public static final int MAX_PURCHASE_QUANTITY = 64;

    private ShopTransactions() {}

    public enum RejectionReason {
        OK,
        INVALID_QUANTITY,
        SHOP_CLOSED,
        OUT_OF_SEASON,
        QUEST_REQUIRED,
        OUT_OF_STOCK,
        INSUFFICIENT_GOLD,
        OVERFLOW,
        UNKNOWN_LISTING,
        UNKNOWN_ITEM
    }

    public record PurchaseCheck(RejectionReason reason, long totalCost) {
        public boolean isAllowed() {
            return reason == RejectionReason.OK;
        }
    }

    public static PurchaseCheck validatePurchase(
            ShopDefinition shop,
            ShopListing listing,
            CalendarDate date,
            long timeOfDay,
            int purchasedToday,
            long playerGold,
            int quantity) {
        return validatePurchase(shop, listing, date, timeOfDay, purchasedToday, playerGold, quantity, id -> false);
    }

    public static PurchaseCheck validatePurchase(
            ShopDefinition shop,
            ShopListing listing,
            CalendarDate date,
            long timeOfDay,
            int purchasedToday,
            long playerGold,
            int quantity,
            Predicate<Identifier> completedQuests) {
        if (quantity < 1 || quantity > MAX_PURCHASE_QUANTITY) {
            return new PurchaseCheck(RejectionReason.INVALID_QUANTITY, 0L);
        }
        if (!shop.hours().isOpen(date.weekday(), timeOfDay, completedQuests)) {
            return new PurchaseCheck(RejectionReason.SHOP_CLOSED, 0L);
        }
        if (!listing.isAvailableIn(date.season())) {
            return new PurchaseCheck(RejectionReason.OUT_OF_SEASON, 0L);
        }
        if (!listing.isUnlocked(completedQuests)) {
            return new PurchaseCheck(RejectionReason.QUEST_REQUIRED, 0L);
        }
        if (listing.hasStockLimit()) {
            int remaining = listing.remainingStock(purchasedToday);
            if (quantity > remaining) {
                return new PurchaseCheck(RejectionReason.OUT_OF_STOCK, 0L);
            }
        }
        try {
            Math.multiplyExact(listing.count(), quantity);
        } catch (ArithmeticException ex) {
            return new PurchaseCheck(RejectionReason.OVERFLOW, 0L);
        }
        long totalCost;
        try {
            totalCost = Math.multiplyExact(listing.cost(), (long) quantity);
        } catch (ArithmeticException ex) {
            return new PurchaseCheck(RejectionReason.OVERFLOW, 0L);
        }
        if (playerGold < totalCost) {
            return new PurchaseCheck(RejectionReason.INSUFFICIENT_GOLD, totalCost);
        }
        return new PurchaseCheck(RejectionReason.OK, totalCost);
    }

    public static void handleOpenShop(ServerPlayer player, int entityId) {
        HfNpcEntity npc = resolveReachableNpc(player, entityId);
        if (npc == null) {
            return;
        }
        MinecraftServer server = player.level().getServer();
        if (server == null) {
            return;
        }
        var shopOpt = ShopRegistry.INSTANCE.findByNpc(npc.getNpcId());
        if (shopOpt.isEmpty()) {
            return;
        }
        ShopDefinition shop = shopOpt.get();
        CalendarDate date = WorldCalendar.get(server);
        long timeOfDay = WorldCalendar.timeOfDay(server);
        Predicate<Identifier> completedQuests = questId -> PlayerQuests.isCompleted(player, questId);
        if (!shop.hours().isOpen(date.weekday(), timeOfDay, completedQuests)) {
            return;
        }
        sendOpenShopSnapshot(player, npc, server, shop, date, completedQuests);
    }

    public static void handlePurchase(ServerPlayer player, PurchaseShopItemPayload payload) {
        HfNpcEntity npc = resolveReachableNpc(player, payload.entityId());
        if (npc == null) {
            return;
        }
        MinecraftServer server = player.level().getServer();
        if (server == null) {
            return;
        }
        var shopOpt = ShopRegistry.INSTANCE.findByNpc(npc.getNpcId());
        if (shopOpt.isEmpty()) {
            return;
        }
        ShopDefinition shop = shopOpt.get();
        if (!shop.id().equals(payload.shopId())) {
            return;
        }
        CalendarDate date = WorldCalendar.get(server);
        long timeOfDay = WorldCalendar.timeOfDay(server);
        Predicate<Identifier> completedQuests = questId -> PlayerQuests.isCompleted(player, questId);
        var listingOpt = shop.findListing(payload.listingId());
        if (listingOpt.isEmpty()) {
            if (shop.hours().isOpen(date.weekday(), timeOfDay, completedQuests)) {
                sendOpenShopSnapshot(player, npc, server, shop, date, completedQuests);
            }
            return;
        }
        ShopListing listing = listingOpt.get();
        Item item = BuiltInRegistries.ITEM.getOptional(listing.item()).orElse(Items.AIR);
        if (item == Items.AIR) {
            if (shop.hours().isOpen(date.weekday(), timeOfDay, completedQuests)) {
                sendOpenShopSnapshot(player, npc, server, shop, date, completedQuests);
            }
            return;
        }

        ShopStockData stockData = ShopStockData.get(server.overworld());
        int purchasedToday = stockData.getPurchased(shop.id(), listing.id());
        PurchaseCheck check = validatePurchase(
                shop,
                listing,
                date,
                timeOfDay,
                purchasedToday,
                PlayerGold.get(player),
                payload.quantity(),
                completedQuests);
        if (!check.isAllowed()) {
            if (shop.hours().isOpen(date.weekday(), timeOfDay, completedQuests)) {
                sendOpenShopSnapshot(player, npc, server, shop, date, completedQuests);
            }
            return;
        }

        int totalItems = Math.multiplyExact(listing.count(), payload.quantity());
        if (listing.hasStockLimit()) {
            stockData.recordPurchase(shop.id(), listing.id(), payload.quantity());
        }
        if (check.totalCost() > 0L) {
            PlayerGold.add(player, -check.totalCost());
        }
        deliverItems(player, item, totalItems);
        sendOpenShopSnapshot(player, npc, server, shop, date, completedQuests);
    }

    private static HfNpcEntity resolveReachableNpc(ServerPlayer player, int entityId) {
        if (player.isSpectator()) {
            return null;
        }
        Entity target = player.level().getEntity(entityId);
        if (!(target instanceof HfNpcEntity npc) || !npc.isAlive()) {
            return null;
        }
        if (player.distanceToSqr(npc) > MAX_INTERACT_DISTANCE_SQR) {
            return null;
        }
        return npc;
    }

    private static void deliverItems(ServerPlayer player, Item item, int totalItems) {
        int maxStackSize = Math.max(1, new ItemStack(item).getMaxStackSize());
        int remaining = totalItems;
        while (remaining > 0) {
            int batchSize = Math.min(remaining, maxStackSize);
            ItemStack batch = new ItemStack(item, batchSize);
            if (!player.addItem(batch) && !batch.isEmpty()) {
                player.drop(batch, false);
            }
            remaining -= batchSize;
        }
    }

    private static void sendOpenShopSnapshot(
            ServerPlayer player,
            HfNpcEntity npc,
            MinecraftServer server,
            ShopDefinition shop,
            CalendarDate date,
            Predicate<Identifier> completedQuests) {
        ShopStockData stockData = ShopStockData.get(server.overworld());
        List<ShopOfferSnapshot> offers = new ArrayList<>();
        for (ShopListing listing : shop.listingsFor(date.season(), completedQuests)) {
            Item item = BuiltInRegistries.ITEM.getOptional(listing.item()).orElse(Items.AIR);
            if (item == Items.AIR) {
                continue;
            }
            Identifier itemId = BuiltInRegistries.ITEM.getKey(item);
            offers.add(new ShopOfferSnapshot(
                    listing.id(),
                    itemId,
                    listing.count(),
                    listing.cost(),
                    stockData.remainingStock(shop.id(), listing)
            ));
        }
        PacketDistributor.sendToPlayer(player, new OpenShopPayload(
                npc.getId(),
                shop.id(),
                shop.nameKey(),
                PlayerGold.get(player),
                List.copyOf(offers)
        ));
    }
}
