package harvestfestival.shops;

import harvestfestival.buildings.BlueprintItem;
import harvestfestival.buildings.BuildingConstructionJob;
import harvestfestival.buildings.BuildingDefinition;
import harvestfestival.buildings.TownBuildingService;
import harvestfestival.calendar.CalendarDate;
import harvestfestival.calendar.FestivalData;
import harvestfestival.calendar.FestivalDefinition;
import harvestfestival.calendar.WorldCalendar;
import harvestfestival.core.HfCore;
import harvestfestival.economy.EconomyService;
import harvestfestival.npcs.HfNpcEntity;
import harvestfestival.npcs.NpcDefinition;
import harvestfestival.npcs.NpcRegistry;
import harvestfestival.player.PlayerRelationships;
import harvestfestival.player.PlayerTracking;
import harvestfestival.quests.PlayerQuests;
import harvestfestival.shipping.ShippingValueService;
import harvestfestival.shops.ShopOfferSnapshot.MaterialCost;
import harvestfestival.shops.ShopOfferSnapshot.OfferKind;
import harvestfestival.town.Town;
import harvestfestival.town.TownSavedData;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.function.Predicate;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.network.PacketDistributor;

/** Authoritative server-side validation and execution for opening shops, purchasing, building blueprints, demolitions, and selling. */
public final class ShopTransactions {
    public static final Identifier SHOPPING_NOTE_ID = Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "shops");
    public static final String SELL_ENTRY_RULE_PREFIX = "rule:";
    public static final String SELL_ENTRY_ITEM_PREFIX = "item:";
    public static final double MAX_INTERACT_DISTANCE_SQR = 64.0D;
    public static final int MAX_PURCHASE_QUANTITY = 64;

    @FunctionalInterface
    public interface EntityPurchaseHandler {
        boolean spawnPurchasedEntity(ServerPlayer player, Identifier entityId);
    }

    @FunctionalInterface
    public interface SeedGrowthDaysProvider {
        int resolveGrowthDays(ItemStack stack);
    }

    private static volatile EntityPurchaseHandler entityPurchaseHandler;
    private static volatile SeedGrowthDaysProvider seedGrowthDaysProvider;

    private ShopTransactions() {}

    public static void setEntityPurchaseHandler(EntityPurchaseHandler handler) {
        entityPurchaseHandler = handler;
    }

    public static void setSeedGrowthDaysProvider(SeedGrowthDaysProvider provider) {
        seedGrowthDaysProvider = provider;
    }

    public static int resolveGrowthDays(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return 0;
        }
        SeedGrowthDaysProvider provider = seedGrowthDaysProvider;
        if (provider == null) {
            return 0;
        }
        return Math.max(0, provider.resolveGrowthDays(stack));
    }

    public enum RejectionReason {
        OK,
        INVALID_QUANTITY,
        SHOP_CLOSED,
        OUT_OF_SEASON,
        DATE_LOCKED,
        QUEST_REQUIRED,
        MARRIAGE_ELIGIBILITY_REQUIRED,
        ITEM_NOT_OBTAINED,
        OUT_OF_STOCK,
        INSUFFICIENT_GOLD,
        INSUFFICIENT_MATERIALS,
        UNKNOWN_BUILDING,
        BUILDING_REQUIREMENT_MISSING,
        BUILDING_ALREADY_BUILT,
        BUILDING_IN_PROGRESS,
        BUILDING_NOT_BUILT,
        SHOP_DOES_NOT_BUY,
        INVALID_SELL_ENTRY,
        ITEM_NOT_SELLABLE,
        INSUFFICIENT_ITEMS,
        OVERFLOW,
        UNKNOWN_LISTING,
        UNKNOWN_ITEM,
        UNKNOWN_ENTITY
    }

    public record PurchaseCheck(RejectionReason reason, long totalCost) {
        public boolean isAllowed() {
            return reason == RejectionReason.OK;
        }
    }

    public record SellCheck(RejectionReason reason, long totalGain) {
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
        return validatePurchase(
                shop, listing, date, timeOfDay, purchasedToday, playerGold, quantity,
                completedQuests, marriageEligible, activeFestival, id -> false);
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
            Optional<FestivalDefinition> activeFestival,
            Predicate<Identifier> obtainedItems) {
        if (quantity < 1 || quantity > MAX_PURCHASE_QUANTITY) {
            return new PurchaseCheck(RejectionReason.INVALID_QUANTITY, 0L);
        }
        if ((listing.isBlueprint() || listing.isDemolition() || listing.isEntity()) && quantity != 1) {
            return new PurchaseCheck(RejectionReason.INVALID_QUANTITY, 0L);
        }
        if (!ShopRegistry.isOpen(shop, date, timeOfDay, completedQuests, activeFestival)) {
            return new PurchaseCheck(RejectionReason.SHOP_CLOSED, 0L);
        }
        if (!listing.isAvailableIn(date.season())) {
            return new PurchaseCheck(RejectionReason.OUT_OF_SEASON, 0L);
        }
        if (!listing.isAvailableOn(date)) {
            return new PurchaseCheck(RejectionReason.DATE_LOCKED, 0L);
        }
        if (listing.requiresQuest().isPresent() && !completedQuests.test(listing.requiresQuest().get())) {
            return new PurchaseCheck(RejectionReason.QUEST_REQUIRED, 0L);
        }
        if (listing.requiresMarriageEligible() && !marriageEligible) {
            return new PurchaseCheck(RejectionReason.MARRIAGE_ELIGIBILITY_REQUIRED, 0L);
        }
        if (listing.requiresObtained().isPresent()
                && (obtainedItems == null || !obtainedItems.test(listing.requiresObtained().get()))) {
            return new PurchaseCheck(RejectionReason.ITEM_NOT_OBTAINED, 0L);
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

    public static RejectionReason checkBlueprintEligibility(
            Optional<BuildingDefinition> defOpt,
            List<Identifier> extraRequirements,
            Optional<Town> townOpt,
            boolean inConstructionQueue) {
        if (defOpt == null || defOpt.isEmpty()) {
            return RejectionReason.UNKNOWN_BUILDING;
        }
        BuildingDefinition def = defOpt.get();
        Set<Identifier> combined = new LinkedHashSet<>(def.requirements());
        if (extraRequirements != null) {
            combined.addAll(extraRequirements);
        }
        for (Identifier req : combined) {
            if (townOpt.isEmpty() || !townOpt.get().hasBuiltBuilding(req)) {
                return RejectionReason.BUILDING_REQUIREMENT_MISSING;
            }
        }
        if (!def.requirementsAny().isEmpty()) {
            boolean anyBuilt = townOpt.isPresent()
                    && def.requirementsAny().stream().anyMatch(townOpt.get()::hasBuiltBuilding);
            if (!anyBuilt) {
                return RejectionReason.BUILDING_REQUIREMENT_MISSING;
            }
        }
        if (def.minBuildings() > 0) {
            if (townOpt.isEmpty() || townOpt.get().builtBuildingsCount() < def.minBuildings()) {
                return RejectionReason.BUILDING_REQUIREMENT_MISSING;
            }
        }
        if (def.minInhabitants() > 0) {
            if (townOpt.isEmpty() || townOpt.get().inhabitants().size() < def.minInhabitants()) {
                return RejectionReason.BUILDING_REQUIREMENT_MISSING;
            }
        }
        if (!def.canHaveMultiple()) {
            if (inConstructionQueue || townOpt.map(t -> t.isBuildingInProgress(def.id())).orElse(false)) {
                return RejectionReason.BUILDING_IN_PROGRESS;
            }
            if (townOpt.map(t -> t.hasBuiltBuilding(def.id())).orElse(false)) {
                return RejectionReason.BUILDING_ALREADY_BUILT;
            }
        }
        return RejectionReason.OK;
    }

    public static RejectionReason checkRequiredBuildings(List<Identifier> requiredBuildings, Optional<Town> townOpt) {
        if (requiredBuildings == null || requiredBuildings.isEmpty()) {
            return RejectionReason.OK;
        }
        for (Identifier req : requiredBuildings) {
            if (townOpt.isEmpty() || !townOpt.get().hasBuiltBuilding(req)) {
                return RejectionReason.BUILDING_REQUIREMENT_MISSING;
            }
        }
        return RejectionReason.OK;
    }

    public static RejectionReason checkDemolitionEligibility(
            Optional<BuildingDefinition> defOpt,
            Optional<Town> townOpt) {
        if (defOpt == null || defOpt.isEmpty()) {
            return RejectionReason.UNKNOWN_BUILDING;
        }
        if (townOpt.isEmpty() || !townOpt.get().hasBuiltBuilding(defOpt.get().id())) {
            return RejectionReason.BUILDING_NOT_BUILT;
        }
        return RejectionReason.OK;
    }

    public static SellCheck validateSell(
            ShopDefinition shop,
            CalendarDate date,
            long timeOfDay,
            Predicate<Identifier> completedQuests,
            Optional<FestivalDefinition> activeFestival,
            long unitPrice,
            int ownedCount,
            int remainingStock,
            int quantity) {
        if (quantity < 1 || quantity > MAX_PURCHASE_QUANTITY) {
            return new SellCheck(RejectionReason.INVALID_QUANTITY, 0L);
        }
        if (!ShopRegistry.isOpen(shop, date, timeOfDay, completedQuests, activeFestival)) {
            return new SellCheck(RejectionReason.SHOP_CLOSED, 0L);
        }
        if (!shop.canSell()) {
            return new SellCheck(RejectionReason.SHOP_DOES_NOT_BUY, 0L);
        }
        if (unitPrice <= 0L) {
            return new SellCheck(RejectionReason.ITEM_NOT_SELLABLE, 0L);
        }
        if (remainingStock >= 0 && quantity > remainingStock) {
            return new SellCheck(RejectionReason.OUT_OF_STOCK, 0L);
        }
        if (ownedCount < quantity) {
            return new SellCheck(RejectionReason.INSUFFICIENT_ITEMS, 0L);
        }
        long totalGain;
        try {
            totalGain = Math.multiplyExact(unitPrice, (long) quantity);
        } catch (ArithmeticException ex) {
            return new SellCheck(RejectionReason.OVERFLOW, 0L);
        }
        return new SellCheck(RejectionReason.OK, totalGain);
    }

    /** Pure atomic affordability check simulating slot consumption so overlapping tags are never double-counted. */
    public static boolean canAffordMaterials(
            List<ItemStack> stacks,
            List<ShopMaterialRequirement> requirements,
            int quantity,
            BiPredicate<ItemStack, ShopMaterialRequirement> matcher) {
        if (requirements == null || requirements.isEmpty()) {
            return true;
        }
        if (quantity <= 0) {
            return false;
        }
        int[] available = new int[stacks.size()];
        for (int i = 0; i < stacks.size(); i++) {
            ItemStack s = stacks.get(i);
            available[i] = (s == null || s.isEmpty()) ? 0 : s.getCount();
        }
        for (ShopMaterialRequirement req : requirements) {
            int needed;
            try {
                needed = Math.multiplyExact(req.count(), quantity);
            } catch (ArithmeticException ex) {
                return false;
            }
            for (int i = 0; i < stacks.size() && needed > 0; i++) {
                if (available[i] <= 0) {
                    continue;
                }
                ItemStack stack = stacks.get(i);
                if (matcher.test(stack, req)) {
                    int take = Math.min(needed, available[i]);
                    available[i] -= take;
                    needed -= take;
                }
            }
            if (needed > 0) {
                return false;
            }
        }
        return true;
    }

    /** Atomically consumes all material requirements across stacks, mutating nothing if any requirement cannot be met. */
    public static boolean consumeMaterialsAtomically(
            List<ItemStack> stacks,
            List<ShopMaterialRequirement> requirements,
            int quantity,
            BiPredicate<ItemStack, ShopMaterialRequirement> matcher) {
        if (!canAffordMaterials(stacks, requirements, quantity, matcher)) {
            return false;
        }
        if (requirements == null || requirements.isEmpty()) {
            return true;
        }
        for (ShopMaterialRequirement req : requirements) {
            int needed = Math.multiplyExact(req.count(), quantity);
            for (ItemStack stack : stacks) {
                if (needed <= 0) {
                    break;
                }
                if (stack == null || stack.isEmpty() || !matcher.test(stack, req)) {
                    continue;
                }
                int take = Math.min(needed, stack.getCount());
                stack.shrink(take);
                needed -= take;
            }
        }
        return true;
    }

    public static int countMatchingStacks(List<ItemStack> stacks, Predicate<ItemStack> matcher) {
        int total = 0;
        for (ItemStack stack : stacks) {
            if (stack != null && !stack.isEmpty() && matcher.test(stack)) {
                total += stack.getCount();
            }
        }
        return total;
    }

    public static boolean consumeMatchingStacks(List<ItemStack> stacks, Predicate<ItemStack> matcher, int requiredCount) {
        if (requiredCount <= 0) {
            return true;
        }
        if (countMatchingStacks(stacks, matcher) < requiredCount) {
            return false;
        }
        int remaining = requiredCount;
        for (ItemStack stack : stacks) {
            if (remaining <= 0) {
                break;
            }
            if (stack == null || stack.isEmpty() || !matcher.test(stack)) {
                continue;
            }
            int take = Math.min(remaining, stack.getCount());
            stack.shrink(take);
            remaining -= take;
        }
        return remaining == 0;
    }

    public static void handleOpenShop(ServerPlayer player, int entityId) {
        handleOpenShop(player, entityId, false);
    }

    public static void handleOpenShop(ServerPlayer player, int entityId, boolean sellMode) {
        HfNpcEntity npc = resolveReachableNpc(player, entityId);
        if (npc == null) {
            return;
        }
        MinecraftServer server = player.level().getServer();
        if (server == null) {
            return;
        }
        Optional<FestivalDefinition> activeFestival = FestivalData.getActiveAt(player.level(), npc.blockPosition());
        var shopOpt = ShopRegistry.INSTANCE.findForNpc(npc.getNpcId(), activeFestival);
        if (shopOpt.isEmpty()) {
            return;
        }
        ShopDefinition shop = shopOpt.get();
        CalendarDate date = WorldCalendar.get(server);
        long timeOfDay = WorldCalendar.timeOfDay(server);
        Predicate<Identifier> completedQuests = questId -> PlayerQuests.isCompleted(player, questId);
        if (!ShopRegistry.isOpen(shop, date, timeOfDay, completedQuests, activeFestival)) {
            return;
        }
        PlayerTracking.learnNote(player, SHOPPING_NOTE_ID);
        boolean startInSellMode = sellMode && shop.canSell();
        sendOpenShopSnapshot(player, npc, server, shop, date, completedQuests, startInSellMode);
    }

    public static void handlePurchase(ServerPlayer player, PurchaseShopItemPayload payload) {
        HfNpcEntity npc = resolveReachableNpc(player, payload.entityId());
        if (npc == null) {
            return;
        }
        MinecraftServer server = player.level().getServer();
        if (server == null || !(player.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        Optional<FestivalDefinition> activeFestival = FestivalData.getActiveAt(serverLevel, npc.blockPosition());
        var shopOpt = ShopRegistry.INSTANCE.findForNpc(npc.getNpcId(), activeFestival);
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
            if (ShopRegistry.isOpen(shop, date, timeOfDay, completedQuests, activeFestival)) {
                sendOpenShopSnapshot(player, npc, server, shop, date, completedQuests, false);
            }
            return;
        }
        ShopListing listing = listingOpt.get();

        // Handle demolition listing
        if (listing.isDemolition()) {
            handleDemolition(player, npc, server, serverLevel, shop, listing, date, timeOfDay, completedQuests, activeFestival, payload.quantity());
            return;
        }

        ShopStockData stockData = ShopStockData.get(server.overworld());
        int purchasedToday = stockData.getPurchased(shop.id(), listing.id());
        boolean marriageEligible = isMarriageEligible(player);
        Predicate<Identifier> obtainedItems = itemId -> PlayerTracking.hasObtained(player, itemId);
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
                activeFestival,
                obtainedItems);
        if (!check.isAllowed()) {
            if (ShopRegistry.isOpen(shop, date, timeOfDay, completedQuests, activeFestival)) {
                sendOpenShopSnapshot(player, npc, server, shop, date, completedQuests, false);
            }
            return;
        }

        if (listing.isEntity()) {
            Optional<Town> townOpt = TownSavedData.get(serverLevel).findClosest(player.blockPosition());
            if (checkRequiredBuildings(listing.requiresBuildings(), townOpt) != RejectionReason.OK) {
                sendOpenShopSnapshot(player, npc, server, shop, date, completedQuests, false);
                return;
            }
            Identifier entityId = listing.spawnEntity().orElseThrow();
            if (BuiltInRegistries.ENTITY_TYPE.getOptional(entityId).isEmpty()) {
                sendOpenShopSnapshot(player, npc, server, shop, date, completedQuests, false);
                return;
            }
            Inventory inventory = player.getInventory();
            List<ItemStack> inventoryStacks = collectInventoryStacks(inventory);
            if (!canAffordMaterials(inventoryStacks, listing.materials(), payload.quantity(), (stack, req) -> req.matches(stack))) {
                sendOpenShopSnapshot(player, npc, server, shop, date, completedQuests, false);
                return;
            }
            EntityPurchaseHandler handler = entityPurchaseHandler;
            boolean spawned = handler != null
                    ? handler.spawnPurchasedEntity(player, entityId)
                    : spawnFallbackEntity(player, serverLevel, entityId);
            if (!spawned) {
                sendOpenShopSnapshot(player, npc, server, shop, date, completedQuests, false);
                return;
            }
            if (listing.hasMaterials()) {
                consumeMaterialsAtomically(inventoryStacks, listing.materials(), payload.quantity(), (stack, req) -> req.matches(stack));
                inventory.setChanged();
                player.inventoryMenu.broadcastChanges();
            }
            if (listing.hasStockLimit()) {
                stockData.recordPurchase(shop.id(), listing.id(), payload.quantity());
            }
            if (check.totalCost() > 0L) {
                EconomyService.get().addGold(player, -check.totalCost());
            }
            if (!listing.notes().isEmpty()) {
                PlayerTracking.learnNotes(player, listing.notes());
            }
            sendOpenShopSnapshot(player, npc, server, shop, date, completedQuests, false);
            return;
        }

        ItemStack deliveredStack;
        int deliveredCount = 0;
        if (listing.isBlueprint()) {
            Identifier buildingId = listing.buildingId().orElseThrow();
            Optional<BuildingDefinition> defOpt = TownBuildingService.get().getDefinition(buildingId);
            Optional<Town> townOpt = TownSavedData.get(serverLevel).findClosest(player.blockPosition());
            boolean inQueue = townOpt.map(t -> isBuildingQueued(serverLevel, t.id(), buildingId)).orElse(false);
            if (checkBlueprintEligibility(defOpt, listing.requiresBuildings(), townOpt, inQueue) != RejectionReason.OK) {
                sendOpenShopSnapshot(player, npc, server, shop, date, completedQuests, false);
                return;
            }
            deliveredStack = BlueprintItem.createStack(defOpt.get().id());
        } else {
            Optional<Town> townOpt = TownSavedData.get(serverLevel).findClosest(player.blockPosition());
            if (checkRequiredBuildings(listing.requiresBuildings(), townOpt) != RejectionReason.OK) {
                sendOpenShopSnapshot(player, npc, server, shop, date, completedQuests, false);
                return;
            }
            Item item = BuiltInRegistries.ITEM.getOptional(listing.item()).orElse(Items.AIR);
            if (item == Items.AIR) {
                sendOpenShopSnapshot(player, npc, server, shop, date, completedQuests, false);
                return;
            }
            deliveredCount = Math.multiplyExact(listing.count(), payload.quantity());
            deliveredStack = listing.createItemStack(item, 1);
        }

        Inventory inventory = player.getInventory();
        List<ItemStack> inventoryStacks = collectInventoryStacks(inventory);
        if (!consumeMaterialsAtomically(inventoryStacks, listing.materials(), payload.quantity(), (stack, req) -> req.matches(stack))) {
            sendOpenShopSnapshot(player, npc, server, shop, date, completedQuests, false);
            return;
        }
        if (listing.hasMaterials()) {
            inventory.setChanged();
            player.inventoryMenu.broadcastChanges();
        }
        if (listing.hasStockLimit()) {
            stockData.recordPurchase(shop.id(), listing.id(), payload.quantity());
        }
        if (check.totalCost() > 0L) {
            EconomyService.get().addGold(player, -check.totalCost());
        }
        if (listing.isBlueprint()) {
            deliverStack(player, deliveredStack);
        } else {
            deliverConfiguredStacks(player, deliveredStack, deliveredCount);
        }
        if (!listing.notes().isEmpty()) {
            PlayerTracking.learnNotes(player, listing.notes());
        }
        sendOpenShopSnapshot(player, npc, server, shop, date, completedQuests, false);
    }

    private static void handleDemolition(
            ServerPlayer player,
            HfNpcEntity npc,
            MinecraftServer server,
            ServerLevel serverLevel,
            ShopDefinition shop,
            ShopListing listing,
            CalendarDate date,
            long timeOfDay,
            Predicate<Identifier> completedQuests,
            Optional<FestivalDefinition> activeFestival,
            int quantity) {
        boolean marriageEligible = isMarriageEligible(player);
        Predicate<Identifier> obtainedItems = itemId -> PlayerTracking.hasObtained(player, itemId);
        PurchaseCheck check = validatePurchase(
                shop, listing, date, timeOfDay, 0, EconomyService.get().getGold(player),
                quantity, completedQuests, marriageEligible, activeFestival, obtainedItems);
        if (!check.isAllowed()) {
            if (ShopRegistry.isOpen(shop, date, timeOfDay, completedQuests, activeFestival)) {
                sendOpenShopSnapshot(player, npc, server, shop, date, completedQuests, true);
            }
            return;
        }
        Identifier buildingId = listing.demolishBuilding().orElseThrow();
        Optional<BuildingDefinition> defOpt = TownBuildingService.get().getDefinition(buildingId);
        Optional<Town> townOpt = TownSavedData.get(serverLevel).findClosest(player.blockPosition());
        if (checkDemolitionEligibility(defOpt, townOpt) != RejectionReason.OK) {
            sendOpenShopSnapshot(player, npc, server, shop, date, completedQuests, true);
            return;
        }
        TownBuildingService.DemolitionResult result = TownBuildingService.get().demolishBuilding(
                serverLevel, townOpt.get().id(), defOpt.get().id());
        if (result.success() && listing.refund() > 0L) {
            EconomyService.get().addGold(player, listing.refund());
        }
        if (npc.isAlive() && !npc.isRemoved()) {
            sendOpenShopSnapshot(player, npc, server, shop, date, completedQuests, true);
        }
    }

    public static void handleSell(ServerPlayer player, SellShopItemPayload payload) {
        HfNpcEntity npc = resolveReachableNpc(player, payload.entityId());
        if (npc == null) {
            return;
        }
        MinecraftServer server = player.level().getServer();
        if (server == null) {
            return;
        }
        Optional<FestivalDefinition> activeFestival = FestivalData.getActiveAt(player.level(), npc.blockPosition());
        var shopOpt = ShopRegistry.INSTANCE.findForNpc(npc.getNpcId(), activeFestival);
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
        if (!ShopRegistry.isOpen(shop, date, timeOfDay, completedQuests, activeFestival) || !shop.canSell()) {
            return;
        }

        String entryId = payload.entryId();
        Inventory inventory = player.getInventory();
        List<ItemStack> inventoryStacks = collectInventoryStacks(inventory);
        ShopStockData stockData = ShopStockData.get(server.overworld());

        if (entryId != null && entryId.startsWith(SELL_ENTRY_RULE_PREFIX)) {
            String ruleId = entryId.substring(SELL_ENTRY_RULE_PREFIX.length());
            Optional<ShopSellRule> ruleOpt = shop.findSellRule(ruleId);
            if (ruleOpt.isEmpty()) {
                sendOpenShopSnapshot(player, npc, server, shop, date, completedQuests, true);
                return;
            }
            ShopSellRule rule = ruleOpt.get();
            int remaining = stockData.remainingSellStock(shop.id(), rule);
            int owned = countMatchingStacks(inventoryStacks, rule::matches);
            SellCheck check = validateSell(
                    shop, date, timeOfDay, completedQuests, activeFestival,
                    rule.price(), owned, remaining, payload.quantity());
            if (!check.isAllowed()) {
                sendOpenShopSnapshot(player, npc, server, shop, date, completedQuests, true);
                return;
            }
            if (!consumeMatchingStacks(inventoryStacks, rule::matches, payload.quantity())) {
                sendOpenShopSnapshot(player, npc, server, shop, date, completedQuests, true);
                return;
            }
            inventory.setChanged();
            player.inventoryMenu.broadcastChanges();
            if (rule.hasStockLimit()) {
                stockData.recordSale(shop.id(), rule.id(), payload.quantity());
            }
            EconomyService.get().addGold(player, check.totalGain());
            sendOpenShopSnapshot(player, npc, server, shop, date, completedQuests, true);
            return;
        }

        if (entryId != null && entryId.startsWith(SELL_ENTRY_ITEM_PREFIX) && shop.acceptsShippingItems()) {
            Identifier itemId = Identifier.tryParse(entryId.substring(SELL_ENTRY_ITEM_PREFIX.length()));
            Item item = itemId == null ? Items.AIR : BuiltInRegistries.ITEM.getOptional(itemId).orElse(Items.AIR);
            if (item == Items.AIR) {
                sendOpenShopSnapshot(player, npc, server, shop, date, completedQuests, true);
                return;
            }
            ItemStack probe = new ItemStack(item);
            // Explicit buyback rules take precedence over shipping value fallback.
            if (shop.sellRules().stream().anyMatch(rule -> rule.matches(probe))) {
                sendOpenShopSnapshot(player, npc, server, shop, date, completedQuests, true);
                return;
            }
            long unitPrice = ShippingValueService.get().getSellValue(probe);
            Predicate<ItemStack> matcher = stack -> stack != null && !stack.isEmpty() && stack.is(item);
            int owned = countMatchingStacks(inventoryStacks, matcher);
            SellCheck check = validateSell(
                    shop, date, timeOfDay, completedQuests, activeFestival,
                    unitPrice, owned, -1, payload.quantity());
            if (!check.isAllowed()) {
                sendOpenShopSnapshot(player, npc, server, shop, date, completedQuests, true);
                return;
            }
            if (!consumeMatchingStacks(inventoryStacks, matcher, payload.quantity())) {
                sendOpenShopSnapshot(player, npc, server, shop, date, completedQuests, true);
                return;
            }
            inventory.setChanged();
            player.inventoryMenu.broadcastChanges();
            EconomyService.get().addGold(player, check.totalGain());
            sendOpenShopSnapshot(player, npc, server, shop, date, completedQuests, true);
            return;
        }

        sendOpenShopSnapshot(player, npc, server, shop, date, completedQuests, true);
    }

    public static boolean recordShopOpened(IAttachmentHolder holder) {
        return PlayerTracking.learnNoteOn(holder, SHOPPING_NOTE_ID);
    }

    public static boolean recordPurchasedNotes(IAttachmentHolder holder, ShopListing listing) {
        return !listing.notes().isEmpty() && PlayerTracking.learnNotesOn(holder, listing.notes());
    }

    private static List<ItemStack> collectInventoryStacks(Inventory inventory) {
        List<ItemStack> stacks = new ArrayList<>(Inventory.INVENTORY_SIZE + 1);
        for (int slot = 0; slot < Inventory.INVENTORY_SIZE; slot++) {
            stacks.add(inventory.getItem(slot));
        }
        stacks.add(inventory.getItem(Inventory.SLOT_OFFHAND));
        return stacks;
    }

    private static boolean spawnFallbackEntity(ServerPlayer player, ServerLevel serverLevel, Identifier entityId) {
        Optional<EntityType<?>> typeOpt = BuiltInRegistries.ENTITY_TYPE.getOptional(entityId);
        if (typeOpt.isEmpty()) {
            return false;
        }
        Entity entity = typeOpt.get().create(serverLevel, EntitySpawnReason.EVENT);
        if (entity == null) {
            return false;
        }
        entity.setPos(player.getX(), player.getY(), player.getZ());
        if (!serverLevel.addFreshEntity(entity)) {
            return false;
        }
        if (entity instanceof Leashable leashable && leashable.canBeLeashed()) {
            leashable.setLeashedTo(player, true);
        }
        return true;
    }

    private static boolean isBuildingQueued(ServerLevel level, java.util.UUID townId, Identifier buildingId) {
        List<BuildingConstructionJob> jobs = TownBuildingService.get().getConstructionQueue(level, townId);
        for (BuildingConstructionJob job : jobs) {
            if (buildingId.equals(job.buildingId())) {
                return true;
            }
        }
        return false;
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

    private static void deliverStack(ServerPlayer player, ItemStack stack) {
        if (stack.isEmpty()) {
            return;
        }
        if (!player.addItem(stack) && !stack.isEmpty()) {
            player.drop(stack, false);
        }
    }

    private static void deliverConfiguredStacks(ServerPlayer player, ItemStack template, int totalItems) {
        if (template.isEmpty() || totalItems <= 0) {
            return;
        }
        int maxStackSize = Math.max(1, template.getMaxStackSize());
        int remaining = totalItems;
        while (remaining > 0) {
            int batchSize = Math.min(remaining, maxStackSize);
            deliverStack(player, template.copyWithCount(batchSize));
            remaining -= batchSize;
        }
    }

    private static boolean isMarriageEligible(ServerPlayer player) {
        return PlayerRelationships.get(player).hasMarriageEligibleCandidate(NpcRegistry.INSTANCE::isMarriageCandidate);
    }

    private static List<MaterialCost> buildMaterialCosts(List<ItemStack> inventoryStacks, List<ShopMaterialRequirement> requirements) {
        if (requirements.isEmpty()) {
            return List.of();
        }
        List<MaterialCost> costs = new ArrayList<>(requirements.size());
        for (ShopMaterialRequirement req : requirements) {
            int owned = countMatchingStacks(inventoryStacks, req::matches);
            costs.add(new MaterialCost(req.resolveIcon(), req.labelKey(), req.count(), owned));
        }
        return List.copyOf(costs);
    }

    private static void sendOpenShopSnapshot(
            ServerPlayer player,
            HfNpcEntity npc,
            MinecraftServer server,
            ShopDefinition shop,
            CalendarDate date,
            Predicate<Identifier> completedQuests,
            boolean startInSellMode) {
        ShopStockData stockData = ShopStockData.get(server.overworld());
        boolean marriageEligible = isMarriageEligible(player);
        Predicate<Identifier> obtainedItems = itemId -> PlayerTracking.hasObtained(player, itemId);
        List<ItemStack> inventoryStacks = collectInventoryStacks(player.getInventory());
        Optional<Town> townOpt = player.level() instanceof ServerLevel serverLevel
                ? TownSavedData.get(serverLevel).findClosest(player.blockPosition())
                : Optional.empty();
        ServerLevel serverLevel = player.level() instanceof ServerLevel sl ? sl : null;

        List<ShopOfferSnapshot> offers = new ArrayList<>();
        for (ShopListing listing : shop.buyListingsFor(date, completedQuests, marriageEligible, obtainedItems)) {
            List<MaterialCost> materials = buildMaterialCosts(inventoryStacks, listing.materials());
            if (listing.isBlueprint()) {
                Identifier buildingId = listing.buildingId().orElseThrow();
                Optional<BuildingDefinition> defOpt = TownBuildingService.get().getDefinition(buildingId);
                boolean inQueue = serverLevel != null && townOpt.isPresent()
                        && isBuildingQueued(serverLevel, townOpt.get().id(), buildingId);
                if (checkBlueprintEligibility(defOpt, listing.requiresBuildings(), townOpt, inQueue) != RejectionReason.OK) {
                    continue;
                }
                BuildingDefinition def = defOpt.get();
                offers.add(new ShopOfferSnapshot(
                        listing.id(),
                        ShopListing.BLUEPRINT_ITEM_ID,
                        1,
                        listing.cost(),
                        stockData.remainingStock(shop.id(), listing),
                        OfferKind.BLUEPRINT,
                        Optional.of(def.id()),
                        def.nameKey(),
                        def.tooltipKey(),
                        materials,
                        0L));
            } else if (listing.isEntity()) {
                if (checkRequiredBuildings(listing.requiresBuildings(), townOpt) != RejectionReason.OK) {
                    continue;
                }
                Identifier entityId = listing.spawnEntity().orElseThrow();
                if (BuiltInRegistries.ENTITY_TYPE.getOptional(entityId).isEmpty()) {
                    continue;
                }
                Item item = BuiltInRegistries.ITEM.getOptional(listing.item()).orElse(Items.AIR);
                if (item == Items.AIR) {
                    continue;
                }
                Identifier itemId = BuiltInRegistries.ITEM.getKey(item);
                offers.add(new ShopOfferSnapshot(
                        listing.id(),
                        itemId,
                        1,
                        listing.cost(),
                        stockData.remainingStock(shop.id(), listing),
                        OfferKind.ENTITY,
                        Optional.empty(),
                        listing.displayNameKey(),
                        listing.tooltipKey(),
                        materials,
                        0L));
            } else {
                if (checkRequiredBuildings(listing.requiresBuildings(), townOpt) != RejectionReason.OK) {
                    continue;
                }
                Item item = BuiltInRegistries.ITEM.getOptional(listing.item()).orElse(Items.AIR);
                if (item == Items.AIR) {
                    continue;
                }
                Identifier itemId = BuiltInRegistries.ITEM.getKey(item);
                int growthDays = resolveGrowthDays(listing.createItemStack(item, 1));
                offers.add(new ShopOfferSnapshot(
                        listing.id(),
                        itemId,
                        listing.count(),
                        listing.cost(),
                        stockData.remainingStock(shop.id(), listing),
                        OfferKind.ITEM,
                        Optional.empty(),
                        listing.displayNameKey(),
                        listing.tooltipKey(),
                        materials,
                        0L,
                        listing.dyeColor(),
                        listing.sizeableSize(),
                        growthDays));
            }
        }

        List<ShopOfferSnapshot> demolishOffers = new ArrayList<>();
        for (ShopListing listing : shop.demolishListingsFor(date.season(), completedQuests, marriageEligible, obtainedItems)) {
            Identifier buildingId = listing.demolishBuilding().orElseThrow();
            Optional<BuildingDefinition> defOpt = TownBuildingService.get().getDefinition(buildingId);
            if (checkDemolitionEligibility(defOpt, townOpt) != RejectionReason.OK) {
                continue;
            }
            BuildingDefinition def = defOpt.get();
            demolishOffers.add(new ShopOfferSnapshot(
                    listing.id(),
                    ShopListing.BLUEPRINT_ITEM_ID,
                    1,
                    0L,
                    -1,
                    OfferKind.DEMOLISH,
                    Optional.of(def.id()),
                    def.nameKey(),
                    def.tooltipKey(),
                    List.of(),
                    listing.refund()));
        }

        List<ShopSellEntrySnapshot> sellEntries = buildSellEntries(shop, stockData, inventoryStacks);
        String npcNameKey = NpcRegistry.INSTANCE.get(npc.getNpcId())
                .map(NpcDefinition::nameKey)
                .orElseGet(() -> npc.getNpcId().getNamespace() + ".npc." + npc.getNpcId().getPath() + ".name");

        PacketDistributor.sendToPlayer(player, new OpenShopPayload(
                npc.getId(),
                shop.id(),
                shop.nameKey(),
                EconomyService.get().getGold(player),
                shop.canSell(),
                startInSellMode,
                offers,
                demolishOffers,
                sellEntries,
                npcNameKey,
                shop.greetings()));
    }

    private static List<ShopSellEntrySnapshot> buildSellEntries(
            ShopDefinition shop, ShopStockData stockData, List<ItemStack> inventoryStacks) {
        if (!shop.canSell()) {
            return List.of();
        }
        List<ShopSellEntrySnapshot> entries = new ArrayList<>();
        for (ShopSellRule rule : shop.sellRules()) {
            int owned = countMatchingStacks(inventoryStacks, rule::matches);
            int remaining = stockData.remainingSellStock(shop.id(), rule);
            entries.add(new ShopSellEntrySnapshot(
                    SELL_ENTRY_RULE_PREFIX + rule.id(),
                    rule.resolveIcon(),
                    rule.labelKey(),
                    rule.price(),
                    owned,
                    remaining));
        }

        if (shop.acceptsShippingItems()) {
            Map<Item, Integer> ownedByItem = new LinkedHashMap<>();
            for (ItemStack stack : inventoryStacks) {
                if (stack == null || stack.isEmpty()) {
                    continue;
                }
                if (shop.sellRules().stream().anyMatch(rule -> rule.matches(stack))) {
                    continue;
                }
                long value = ShippingValueService.get().getSellValue(stack);
                if (value <= 0L) {
                    continue;
                }
                ownedByItem.merge(stack.getItem(), stack.getCount(), Integer::sum);
            }
            List<ShopSellEntrySnapshot> shippingEntries = new ArrayList<>(ownedByItem.size());
            for (var entry : ownedByItem.entrySet()) {
                Item item = entry.getKey();
                ItemStack probe = new ItemStack(item);
                long unitPrice = ShippingValueService.get().getSellValue(probe);
                if (unitPrice <= 0L) {
                    continue;
                }
                Identifier itemId = BuiltInRegistries.ITEM.getKey(item);
                shippingEntries.add(new ShopSellEntrySnapshot(
                        SELL_ENTRY_ITEM_PREFIX + itemId,
                        itemId,
                        item.getDescriptionId(),
                        unitPrice,
                        entry.getValue(),
                        -1));
            }
            shippingEntries.sort(Comparator.comparing(ShopSellEntrySnapshot::entryId));
            entries.addAll(shippingEntries);
        }

        return List.copyOf(entries);
    }
}
