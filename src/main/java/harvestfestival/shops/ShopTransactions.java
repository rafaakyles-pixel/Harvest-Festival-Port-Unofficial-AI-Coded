package harvestfestival.shops;

import harvestfestival.calendar.CalendarDate;
import harvestfestival.calendar.FestivalData;
import harvestfestival.calendar.FestivalDefinition;
import harvestfestival.calendar.WorldCalendar;
import harvestfestival.core.HfCore;
import harvestfestival.economy.EconomyService;
import harvestfestival.npcs.HfNpcEntity;
import harvestfestival.npcs.NpcRegistry;
import harvestfestival.player.PlayerRelationships;
import harvestfestival.player.PlayerTracking;
import harvestfestival.quests.PlayerQuests;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.network.PacketDistributor;

/** Authoritative server-side validation and execution for opening shops and purchasing items. */
public final class ShopTransactions {
    public static final Identifier SHOPPING_NOTE_ID = Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "shops");
    public static final double MAX_INTERACT_DISTANCE_SQR = 64.0D;
    public static final int MAX_PURCHASE_QUANTITY = 64;

    private ShopTransactions() {}

    public enum RejectionReason {
        OK,
        INVALID_QUANTITY,
        SHOP_CLOSED,
        OUT_OF_SEASON,
        QUEST_REQUIRED,
        MARRIAGE_ELIGIBILITY_REQUIRED,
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
        return validatePurchase(shop, listing, date, timeOfDay, purchasedToday, playerGold, quantity, completedQuests, false);
    }

    public static PurchaseCheck validatePurchase(
            ShopDefinition shop,
            ShopListing listing,
            CalendarDate date,
            long timeOfDay,
            int purchasedToday,
            long playerGold,
            int quantity,
            Predicate<Identifier> completedQuests,
            boolean marriageEligible) {
        return validatePurchase(
                shop, listing, date, timeOfDay, purchasedToday, playerGold, quantity,
                completedQuests, marriageEligible, Optional.empty());
    }

    public static PurchaseCheck validatePurchase(
            ShopDefinition shop,
            ShopListing listing,
            CalendarDate date,
            long timeOfDay,
            int purchasedToday,
            long playerGold,
            int quantity,
            Predicate<Identifier> completedQuests,
            boolean marriageEligible,
            Optional<FestivalDefinition> activeFestival) {
        if (quantity < 1 || quantity > MAX_PURCHASE_QUANTITY) {
            return new PurchaseCheck(RejectionReason.INVALID_QUANTITY, 0L);
        }
        if (!ShopRegistry.isOpen(shop, date, timeOfDay, completedQuests, activeFestival)) {
            return new PurchaseCheck(RejectionReason.SHOP_CLOSED, 0L);
        }
        if (!listing.isAvailableIn(date.season())) {
            return new PurchaseCheck(RejectionReason.OUT_OF_SEASON, 0L);
        }
        if (listing.requiresQuest().isPresent() && !completedQuests.test(listing.requiresQuest().get())) {
            return new PurchaseCheck(RejectionReason.QUEST_REQUIRED, 0L);
        }
        if (listing.requiresMarriageEligible() && !marriageEligible) {
            return new PurchaseCheck(RejectionReason.MARRIAGE_ELIGIBILITY_REQUIRED, 0L);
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
        Optional<FestivalDefinition> activeFestival = FestivalData.getActive(server);
        if (!ShopRegistry.isOpen(shop, date, timeOfDay, completedQuests, activeFestival)) {
            return;
        }
        PlayerTracking.learnNote(player, SHOPPING_NOTE_ID);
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
        Optional<FestivalDefinition> activeFestival = FestivalData.getActive(server);
        var listingOpt = shop.findListing(payload.listingId());
        if (listingOpt.isEmpty()) {
            if (ShopRegistry.isOpen(shop, date, timeOfDay, completedQuests, activeFestival)) {
                sendOpenShopSnapshot(player, npc, server, shop, date, completedQuests);
            }
            return;
        }
        ShopListing listing = listingOpt.get();
        Item item = BuiltInRegistries.ITEM.getOptional(listing.item()).orElse(Items.AIR);
        if (item == Items.AIR) {
            if (ShopRegistry.isOpen(shop, date, timeOfDay, completedQuests, activeFestival)) {
                sendOpenShopSnapshot(player, npc, server, shop, date, completedQuests);
            }
            return;
        }

        ShopStockData stockData = ShopStockData.get(server.overworld());
        int purchasedToday = stockData.getPurchased(shop.id(), listing.id());
        boolean marriageEligible = isMarriageEligible(player);
        PurchaseCheck check = validatePurchase(
                shop,
                listing,
                date,
                timeOfDay,
                purchasedToday,
                EconomyService.get().getGold(player),
                payload.quantity(),
                completedQuests,
                marriageEligible,
                activeFestival);
        if (!check.isAllowed()) {
            if (ShopRegistry.isOpen(shop, date, timeOfDay, completedQuests, activeFestival)) {
                sendOpenShopSnapshot(player, npc, server, shop, date, completedQuests);
            }
            return;
        }

        int totalItems = Math.multiplyExact(listing.count(), payload.quantity());
        if (listing.hasStockLimit()) {
            stockData.recordPurchase(shop.id(), listing.id(), payload.quantity());
        }
        if (check.totalCost() > 0L) {
            EconomyService.get().addGold(player, -check.totalCost());
        }
        deliverItems(player, item, totalItems);
        if (!listing.notes().isEmpty()) {
            PlayerTracking.learnNotes(player, listing.notes());
        }
        sendOpenShopSnapshot(player, npc, server, shop, date, completedQuests);
    }

    public static boolean recordShopOpened(IAttachmentHolder holder) {
        return PlayerTracking.learnNoteOn(holder, SHOPPING_NOTE_ID);
    }

    public static boolean recordPurchasedNotes(IAttachmentHolder holder, ShopListing listing) {
        return !listing.notes().isEmpty() && PlayerTracking.learnNotesOn(holder, listing.notes());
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

    private static boolean isMarriageEligible(ServerPlayer player) {
        return PlayerRelationships.get(player).hasMarriageEligibleCandidate(NpcRegistry.INSTANCE::isMarriageCandidate);
    }

    private static void sendOpenShopSnapshot(
            ServerPlayer player,
            HfNpcEntity npc,
            MinecraftServer server,
            ShopDefinition shop,
            CalendarDate date,
            Predicate<Identifier> completedQuests) {
        ShopStockData stockData = ShopStockData.get(server.overworld());
        boolean marriageEligible = isMarriageEligible(player);
        List<ShopOfferSnapshot> offers = new ArrayList<>();
        for (ShopListing listing : shop.listingsFor(date.season(), completedQuests, marriageEligible)) {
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
                EconomyService.get().getGold(player),
                List.copyOf(offers)
        ));
    }
}
