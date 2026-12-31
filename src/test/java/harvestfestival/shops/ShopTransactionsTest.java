package harvestfestival.shops;

import com.google.gson.Gson;
import harvestfestival.buildings.BuildingDefinition;
import harvestfestival.buildings.BuildingStage;
import harvestfestival.buildings.BuildingTemplate;
import harvestfestival.calendar.CalendarDate;
import harvestfestival.calendar.FestivalDefinition;
import harvestfestival.calendar.Season;
import harvestfestival.shops.ShopOfferSnapshot.MaterialCost;
import harvestfestival.shops.ShopOfferSnapshot.OfferKind;
import harvestfestival.town.Town;
import harvestfestival.town.TownBuildingRecord;
import io.netty.buffer.Unpooled;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.DayOfWeek;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ShopTransactionsTest {
    private static ShopDefinition loadRealShop(String name) throws Exception {
        try (InputStream stream = ShopTransactionsTest.class.getResourceAsStream("/data/harvestfestival/shops/" + name + ".json")) {
            assertNotNull(stream);
            byte[] bytes = stream.readAllBytes();
            return ShopRegistry.read(
                    Map.of(Identifier.parse("harvestfestival:shops/" + name + ".json"),
                            new Resource(null, () -> new ByteArrayInputStream(bytes))),
                    msg -> fail("Unexpected warning: " + msg))
                    .byId()
                    .values()
                    .iterator()
                    .next();
        }
    }

    @Test
    void seasonalListingFilterAndStockDataPersistenceAndDailyReset() throws Exception {
        ShopDefinition general = loadRealShop("general");
        assertEquals(14, general.listingsForSeason(Season.SPRING).size());
        assertEquals(18, general.listingsForSeason(Season.SUMMER).size());
        assertEquals(17, general.listingsForSeason(Season.AUTUMN).size());
        assertEquals(7, general.listingsForSeason(Season.WINTER).size());

        ShopListing hoe = general.findListing("hoe").orElseThrow();
        ShopListing sugar = general.findListing("sugar").orElseThrow();

        var stock = new ShopStockData();
        assertEquals(1, stock.remainingStock(general.id(), hoe));
        assertEquals(-1, stock.remainingStock(general.id(), sugar));

        stock.recordPurchase(general.id(), hoe.id(), 1);
        assertEquals(0, stock.remainingStock(general.id(), hoe));

        Tag nbt = ShopStockData.CODEC.encodeStart(NbtOps.INSTANCE, stock).getOrThrow();
        ShopStockData reloaded = ShopStockData.CODEC.parse(NbtOps.INSTANCE, nbt).getOrThrow();
        assertEquals(1, reloaded.getPurchased(general.id(), hoe.id()));
        assertEquals(0, reloaded.remainingStock(general.id(), hoe));

        assertTrue(reloaded.resetDaily(5L));
        assertEquals(0, reloaded.getPurchased(general.id(), hoe.id()));
        assertEquals(1, reloaded.remainingStock(general.id(), hoe));

        reloaded.recordPurchase(general.id(), hoe.id(), 1);
        // Same or older cycle must not wipe today's purchases again.
        assertFalse(reloaded.resetDaily(5L));
        assertFalse(reloaded.resetDaily(4L));
        assertEquals(1, reloaded.getPurchased(general.id(), hoe.id()));

        assertTrue(reloaded.resetDaily(6L));
        assertEquals(0, reloaded.getPurchased(general.id(), hoe.id()));
    }

    @Test
    void validatePurchaseEnforcesHoursSeasonStockGoldQuantityAndOverflow() {
        var shop = new ShopDefinition(
                Identifier.parse("harvestfestival:test_shop"),
                Identifier.parse("harvestfestival:jenni"),
                "harvestfestival.shop.test",
                new ShopHours(List.of(new ShopHours.OpeningWindow(DayOfWeek.MONDAY, 9000, 17000))),
                List.of(
                        new ShopListing("spring_seed", Identifier.parse("harvestfestival:turnip_seeds"),
                                1, 300L, List.of(Season.SPRING), Optional.of(5)),
                        new ShopListing("free_item", Identifier.parse("minecraft:sugar"),
                                1, 0L, List.of(), Optional.empty()),
                        new ShopListing("huge_cost", Identifier.parse("minecraft:diamond"),
                                1, Long.MAX_VALUE / 2, List.of(), Optional.empty()),
                        new ShopListing("bulk_pack", Identifier.parse("minecraft:torch"),
                                64, 10L, List.of(), Optional.empty())
                )
        );
        CalendarDate springMonday = CalendarDate.of(1, Season.SPRING, 1); // day 1 is Monday
        CalendarDate summerMonday = CalendarDate.of(8, Season.SUMMER, 1); // 37 % 7 == 2 -> Wait check weekday:
        // Find an actual Monday in summer using CalendarDate
        CalendarDate summerDay = CalendarDate.of(1, Season.SUMMER, 1);
        while (summerDay.weekday() != DayOfWeek.MONDAY) {
            summerDay = CalendarDate.of(summerDay.day() + 1, Season.SUMMER, 1);
        }
        CalendarDate tuesdaySpring = CalendarDate.of(2, Season.SPRING, 1);
        assertEquals(DayOfWeek.MONDAY, springMonday.weekday());
        assertEquals(DayOfWeek.TUESDAY, tuesdaySpring.weekday());

        ShopListing springSeed = shop.findListing("spring_seed").orElseThrow();
        ShopListing freeItem = shop.findListing("free_item").orElseThrow();
        ShopListing hugeCost = shop.findListing("huge_cost").orElseThrow();

        var ok = ShopTransactions.validatePurchase(shop, springSeed, springMonday, 12000L, 2, 1000L, 3);
        assertTrue(ok.isAllowed());
        assertEquals(900L, ok.totalCost());

        assertEquals(ShopTransactions.RejectionReason.INVALID_QUANTITY,
                ShopTransactions.validatePurchase(shop, springSeed, springMonday, 12000L, 0, 1000L, 0).reason());
        assertEquals(ShopTransactions.RejectionReason.INVALID_QUANTITY,
                ShopTransactions.validatePurchase(shop, springSeed, springMonday, 12000L, 0, 1000L, 65).reason());
        assertEquals(ShopTransactions.RejectionReason.SHOP_CLOSED,
                ShopTransactions.validatePurchase(shop, springSeed, tuesdaySpring, 12000L, 0, 1000L, 1).reason());
        assertEquals(ShopTransactions.RejectionReason.SHOP_CLOSED,
                ShopTransactions.validatePurchase(shop, springSeed, springMonday, 8999L, 0, 1000L, 1).reason());
        assertEquals(ShopTransactions.RejectionReason.OUT_OF_SEASON,
                ShopTransactions.validatePurchase(shop, springSeed, summerDay, 12000L, 0, 1000L, 1).reason());
        assertEquals(ShopTransactions.RejectionReason.OUT_OF_STOCK,
                ShopTransactions.validatePurchase(shop, springSeed, springMonday, 12000L, 4, 1000L, 2).reason());
        assertEquals(ShopTransactions.RejectionReason.INSUFFICIENT_GOLD,
                ShopTransactions.validatePurchase(shop, springSeed, springMonday, 12000L, 0, 599L, 2).reason());
        assertEquals(ShopTransactions.RejectionReason.INSUFFICIENT_GOLD,
                ShopTransactions.validatePurchase(shop, freeItem, springMonday, 12000L, 0, -1L, 1).reason());
        assertTrue(ShopTransactions.validatePurchase(shop, freeItem, springMonday, 12000L, 0, 0L, 1).isAllowed());
        assertEquals(ShopTransactions.RejectionReason.OVERFLOW,
                ShopTransactions.validatePurchase(shop, hugeCost, springMonday, 12000L, 0, Long.MAX_VALUE, 3).reason());
    }

    @Test
    void questConditionedHoursAndListingsGateSnapshotsAndPurchases() throws Exception {
        ShopDefinition general = loadRealShop("general");
        ShopDefinition carpenter = loadRealShop("carpenter");
        Identifier meetJenni = Identifier.parse("harvestfestival:meet_jenni");
        Identifier openWednesdays = Identifier.parse("harvestfestival:open_wednesdays");
        Identifier tutorialCarpenter = Identifier.parse("harvestfestival:tutorial_carpenter");
        Identifier sellSprinkler = Identifier.parse("harvestfestival:sell_sprinkler");

        CalendarDate wednesdaySpring = CalendarDate.of(3, Season.SPRING, 1);
        assertEquals(DayOfWeek.WEDNESDAY, wednesdaySpring.weekday());
        ShopListing turnipSeeds = general.findListing("turnip_seeds").orElseThrow();
        ShopListing cucumberSeeds = general.findListing("cucumber_seeds").orElseThrow();
        ShopListing strawberrySeeds = general.findListing("strawberry_seeds").orElseThrow();

        assertEquals(ShopTransactions.RejectionReason.SHOP_CLOSED,
                ShopTransactions.validatePurchase(
                        general, turnipSeeds, wednesdaySpring, 12000L, 0, 1000L, 1, q -> false).reason());
        assertEquals(ShopTransactions.RejectionReason.SHOP_CLOSED,
                ShopTransactions.validatePurchase(
                        general, turnipSeeds, wednesdaySpring, 12000L, 0, 1000L, 1, openWednesdays::equals).reason());
        assertTrue(ShopTransactions.validatePurchase(
                general, turnipSeeds, wednesdaySpring, 12000L, 0, 1000L, 1,
                q -> meetJenni.equals(q) || openWednesdays.equals(q)).isAllowed());
        assertEquals(ShopTransactions.RejectionReason.DATE_LOCKED,
                ShopTransactions.validatePurchase(
                        general, cucumberSeeds, wednesdaySpring, 12000L, 0, 1000L, 1,
                        q -> meetJenni.equals(q) || openWednesdays.equals(q)).reason());
        assertTrue(ShopTransactions.validatePurchase(
                general, cucumberSeeds, CalendarDate.of(3, Season.SPRING, 2), 12000L, 0, 1000L, 1,
                q -> meetJenni.equals(q) || openWednesdays.equals(q)).isAllowed());
        assertEquals(ShopTransactions.RejectionReason.DATE_LOCKED,
                ShopTransactions.validatePurchase(
                        general, strawberrySeeds, CalendarDate.of(3, Season.SPRING, 2), 12000L, 0, 1000L, 1,
                        q -> meetJenni.equals(q) || openWednesdays.equals(q)).reason());
        assertTrue(ShopTransactions.validatePurchase(
                general, strawberrySeeds, CalendarDate.of(3, Season.SPRING, 3), 12000L, 0, 1000L, 1,
                q -> meetJenni.equals(q) || openWednesdays.equals(q)).isAllowed());

        assertEquals(20, carpenter.listingsFor(Season.SPRING, q -> false).size());
        assertEquals(21, carpenter.listingsFor(Season.SPRING, sellSprinkler::equals).size());
        // Demolition listings are excluded from buy catalog and exposed separately.
        assertEquals(13, carpenter.buyListingsFor(Season.SPRING, q -> false, false).stream()
                .filter(ShopListing::isBlueprint).count());
        assertEquals(14, carpenter.demolishListingsFor(Season.SPRING, q -> false, false).size());
        assertEquals(20, carpenter.buyListingsFor(Season.SPRING, q -> false, false).size());
        assertEquals(21, carpenter.buyListingsFor(Season.SPRING, sellSprinkler::equals, false).size());
        ShopListing oldSprinkler = carpenter.findListing("old_sprinkler").orElseThrow();
        ShopListing ironSprinkler = carpenter.findListing("iron_sprinkler").orElseThrow();
        CalendarDate mondaySpring = CalendarDate.of(1, Season.SPRING, 1);
        CalendarDate summerDay1 = CalendarDate.of(1, Season.SUMMER, 1);
        assertEquals(ShopTransactions.RejectionReason.SHOP_CLOSED,
                ShopTransactions.validatePurchase(
                        carpenter, ironSprinkler, mondaySpring, 12000L, 0, 5000L, 1, q -> false).reason());
        assertEquals(ShopTransactions.RejectionReason.DATE_LOCKED,
                ShopTransactions.validatePurchase(
                        carpenter, oldSprinkler, mondaySpring, 12000L, 0, 5000L, 1, tutorialCarpenter::equals).reason());
        assertTrue(ShopTransactions.validatePurchase(
                carpenter, oldSprinkler, summerDay1, 12000L, 0, 5000L, 1, tutorialCarpenter::equals).isAllowed());
        assertEquals(ShopTransactions.RejectionReason.QUEST_REQUIRED,
                ShopTransactions.validatePurchase(
                        carpenter, ironSprinkler, mondaySpring, 12000L, 0, 5000L, 1, tutorialCarpenter::equals).reason());
        assertTrue(ShopTransactions.validatePurchase(
                carpenter, ironSprinkler, mondaySpring, 12000L, 0, 5000L, 1,
                q -> tutorialCarpenter.equals(q) || sellSprinkler.equals(q)).isAllowed());
    }

    @Test
    void shopNetworkPayloadsRoundTripStreamCodecs() {
        var openRequestBuy = new RequestOpenShopPayload(77, false);
        var openRequestSell = new RequestOpenShopPayload(77, true);
        var purchaseRequest = new PurchaseShopItemPayload(
                77,
                Identifier.parse("harvestfestival:general"),
                "turnip_seeds",
                5);
        var sellRequest = new SellShopItemPayload(
                77,
                Identifier.parse("harvestfestival:miner"),
                "rule:sell_coal",
                4);
        var openShop = new OpenShopPayload(
                77,
                Identifier.parse("harvestfestival:carpenter"),
                "harvestfestival.shop.carpenter",
                12_345L,
                true,
                true,
                List.of(
                        new ShopOfferSnapshot("turnip_seeds", Identifier.parse("harvestfestival:turnip_seeds"), 1, 300L, -1,
                                OfferKind.ITEM, Optional.empty(), "", "", List.of(), 0L,
                                Optional.empty(), Optional.empty(), 4),
                        new ShopOfferSnapshot(
                                "blueprint_supermarket",
                                ShopListing.BLUEPRINT_ITEM_ID,
                                1,
                                5000L,
                                -1,
                                OfferKind.BLUEPRINT,
                                Optional.of(Identifier.parse("harvestfestival:supermarket")),
                                "harvestfestival.structures.supermarket",
                                "harvestfestival.structures.supermarket.tooltip",
                                List.of(new MaterialCost(Identifier.parse("minecraft:oak_log"), "tag.item.minecraft.logs", 96, 128)),
                                0L),
                        new ShopOfferSnapshot(
                                "cow",
                                Identifier.parse("harvestfestival:cow_spawner"),
                                1,
                                3000L,
                                -1,
                                OfferKind.ENTITY,
                                Optional.empty(),
                                "entity.harvestfestival.cow",
                                "harvestfestival.check.lead",
                                List.of(),
                                0L)
                ),
                List.of(
                        new ShopOfferSnapshot(
                                "demolish_supermarket",
                                ShopListing.BLUEPRINT_ITEM_ID,
                                1,
                                0L,
                                -1,
                                OfferKind.DEMOLISH,
                                Optional.of(Identifier.parse("harvestfestival:supermarket")),
                                "harvestfestival.structures.supermarket",
                                "harvestfestival.structures.supermarket.tooltip",
                                List.of(),
                                3000L)
                ),
                List.of(
                        new ShopSellEntrySnapshot(
                                "rule:sell_logs",
                                Identifier.parse("minecraft:oak_log"),
                                "tag.item.minecraft.logs",
                                1L,
                                32,
                                -1)
                ));
        var emptyShop = new OpenShopPayload(
                88,
                Identifier.parse("harvestfestival:poultry"),
                "harvestfestival.shop.poultry",
                0L,
                List.of());

        var buf = Unpooled.buffer();
        try {
            RequestOpenShopPayload.STREAM_CODEC.encode(buf, openRequestBuy);
            assertEquals(openRequestBuy, RequestOpenShopPayload.STREAM_CODEC.decode(buf));
            assertFalse(buf.isReadable());

            RequestOpenShopPayload.STREAM_CODEC.encode(buf, openRequestSell);
            assertEquals(openRequestSell, RequestOpenShopPayload.STREAM_CODEC.decode(buf));
            assertFalse(buf.isReadable());

            PurchaseShopItemPayload.STREAM_CODEC.encode(buf, purchaseRequest);
            assertEquals(purchaseRequest, PurchaseShopItemPayload.STREAM_CODEC.decode(buf));
            assertFalse(buf.isReadable());

            SellShopItemPayload.STREAM_CODEC.encode(buf, sellRequest);
            assertEquals(sellRequest, SellShopItemPayload.STREAM_CODEC.decode(buf));
            assertFalse(buf.isReadable());

            OpenShopPayload.STREAM_CODEC.encode(buf, openShop);
            assertEquals(openShop, OpenShopPayload.STREAM_CODEC.decode(buf));
            assertFalse(buf.isReadable());

            OpenShopPayload.STREAM_CODEC.encode(buf, emptyShop);
            assertEquals(emptyShop, OpenShopPayload.STREAM_CODEC.decode(buf));
            assertFalse(buf.isReadable());
        } finally {
            buf.release();
        }
    }

    @Test
    void atomicMaterialConsumptionBlueprintEligibilityDemolitionAndSellValidation() {
        for (Item item : List.of(Items.OAK_LOG, Items.BIRCH_LOG, Items.IRON_INGOT)) {
            item.builtInRegistryHolder().bindComponents(
                    DataComponentMap.builder().set(DataComponents.MAX_STACK_SIZE, 64).build());
        }
        ShopMaterialRequirement logsReq = ShopMaterialRequirement.ofTag("minecraft:logs", 8);
        ShopMaterialRequirement ironReq = ShopMaterialRequirement.ofItem(Identifier.parse("minecraft:iron_ingot"), 2);
        java.util.function.BiPredicate<ItemStack, ShopMaterialRequirement> matcher = (stack, req) -> {
            if (req.tag().isPresent() && req.tag().get().location().equals(Identifier.parse("minecraft:logs"))) {
                return stack.is(Items.OAK_LOG) || stack.is(Items.BIRCH_LOG);
            }
            if (req.item().isPresent() && req.item().get().equals(Identifier.parse("minecraft:iron_ingot"))) {
                return stack.is(Items.IRON_INGOT);
            }
            return false;
        };

        // Failure leaves stacks completely untouched
        List<ItemStack> partial = List.of(new ItemStack(Items.OAK_LOG, 10), new ItemStack(Items.IRON_INGOT, 1));
        assertFalse(ShopTransactions.canAffordMaterials(partial, List.of(logsReq, ironReq), 1, matcher));
        assertFalse(ShopTransactions.consumeMaterialsAtomically(partial, List.of(logsReq, ironReq), 1, matcher));
        assertEquals(10, partial.get(0).getCount());
        assertEquals(1, partial.get(1).getCount());

        // Overlapping tag requirements cannot double-count the same stack
        List<ItemStack> singleLogStack = List.of(new ItemStack(Items.OAK_LOG, 10));
        assertFalse(ShopTransactions.canAffordMaterials(singleLogStack, List.of(logsReq, logsReq), 1, matcher));

        // Success consumes exact quantities across split stacks
        List<ItemStack> enough = List.of(
                new ItemStack(Items.OAK_LOG, 5),
                new ItemStack(Items.BIRCH_LOG, 5),
                new ItemStack(Items.IRON_INGOT, 3));
        assertTrue(ShopTransactions.consumeMaterialsAtomically(enough, List.of(logsReq, ironReq), 1, matcher));
        assertEquals(0, enough.get(0).getCount());
        assertEquals(2, enough.get(1).getCount());
        assertEquals(1, enough.get(2).getCount());

        // Blueprint eligibility and demolition eligibility
        BuildingTemplate minimalTemplate = new BuildingTemplate(
                List.of(new BuildingTemplate.BlockEntry(
                        BlockPos.ZERO, Blocks.STONE.defaultBlockState(), BuildingStage.BUILD, List.of(), Optional.empty(), false)),
                List.of(),
                List.of());
        Identifier carpId = Identifier.parse("harvestfestival:carpenter");
        Identifier marketId = Identifier.parse("harvestfestival:supermarket");
        BuildingDefinition marketDef = new BuildingDefinition(
                marketId, "k", "k.t", 0, -1, 0, Direction.EAST, false, 15L,
                List.of(), List.of(carpId), Optional.empty(), Blocks.COBBLESTONE.defaultBlockState(), 64, minimalTemplate);

        assertEquals(ShopTransactions.RejectionReason.UNKNOWN_BUILDING,
                ShopTransactions.checkBlueprintEligibility(Optional.empty(), List.of(), Optional.empty(), false));
        assertEquals(ShopTransactions.RejectionReason.BUILDING_REQUIREMENT_MISSING,
                ShopTransactions.checkBlueprintEligibility(Optional.of(marketDef), List.of(), Optional.empty(), false));

        Town builtCarpOnly = new Town(UUID.randomUUID(), BlockPos.ZERO, Map.of(), Map.of(),
                List.of(new TownBuildingRecord(carpId, BlockPos.ZERO, Rotation.NONE, true)));
        assertEquals(ShopTransactions.RejectionReason.OK,
                ShopTransactions.checkBlueprintEligibility(Optional.of(marketDef), List.of(), Optional.of(builtCarpOnly), false));
        assertEquals(ShopTransactions.RejectionReason.BUILDING_IN_PROGRESS,
                ShopTransactions.checkBlueprintEligibility(Optional.of(marketDef), List.of(), Optional.of(builtCarpOnly), true));
        assertEquals(ShopTransactions.RejectionReason.BUILDING_NOT_BUILT,
                ShopTransactions.checkDemolitionEligibility(Optional.of(marketDef), Optional.of(builtCarpOnly)));

        Town builtBoth = new Town(UUID.randomUUID(), BlockPos.ZERO, Map.of(), Map.of(),
                List.of(
                        new TownBuildingRecord(carpId, BlockPos.ZERO, Rotation.NONE, true),
                        new TownBuildingRecord(marketId, new BlockPos(20, 0, 0), Rotation.NONE, true)));
        assertEquals(ShopTransactions.RejectionReason.BUILDING_ALREADY_BUILT,
                ShopTransactions.checkBlueprintEligibility(Optional.of(marketDef), List.of(), Optional.of(builtBoth), false));
        assertEquals(ShopTransactions.RejectionReason.OK,
                ShopTransactions.checkDemolitionEligibility(Optional.of(marketDef), Optional.of(builtBoth)));

        // Sell validation & stock persistence
        ShopDefinition buyOnly = new ShopDefinition(
                Identifier.parse("harvestfestival:no_sell"),
                Identifier.parse("harvestfestival:ashlee"),
                "harvestfestival.shop.no_sell",
                new ShopHours(List.of(new ShopHours.OpeningWindow(DayOfWeek.MONDAY, 9000, 17000))),
                List.of(new ShopListing("item", Identifier.parse("minecraft:stick"), 1, 10L, List.of(), Optional.empty())));
        ShopDefinition buyer = new ShopDefinition(
                Identifier.parse("harvestfestival:buyer"),
                Identifier.parse("harvestfestival:jenni"),
                "harvestfestival.shop.buyer",
                new ShopHours(List.of(new ShopHours.OpeningWindow(DayOfWeek.MONDAY, 9000, 17000))),
                List.of(new ShopListing("item", Identifier.parse("minecraft:stick"), 1, 10L, List.of(), Optional.empty())),
                true,
                List.of(new ShopSellRule("coal", Optional.empty(), Optional.of(Identifier.parse("minecraft:coal")), 10L, Optional.of(5))));
        CalendarDate springMonday = CalendarDate.of(1, Season.SPRING, 1);

        assertEquals(ShopTransactions.RejectionReason.SHOP_DOES_NOT_BUY,
                ShopTransactions.validateSell(buyOnly, springMonday, 12000L, q -> false, Optional.empty(), 10L, 5, -1, 1).reason());
        assertEquals(ShopTransactions.RejectionReason.ITEM_NOT_SELLABLE,
                ShopTransactions.validateSell(buyer, springMonday, 12000L, q -> false, Optional.empty(), 0L, 5, -1, 1).reason());
        assertEquals(ShopTransactions.RejectionReason.OUT_OF_STOCK,
                ShopTransactions.validateSell(buyer, springMonday, 12000L, q -> false, Optional.empty(), 10L, 5, 2, 3).reason());
        assertEquals(ShopTransactions.RejectionReason.INSUFFICIENT_ITEMS,
                ShopTransactions.validateSell(buyer, springMonday, 12000L, q -> false, Optional.empty(), 10L, 2, 5, 3).reason());
        assertEquals(ShopTransactions.RejectionReason.OVERFLOW,
                ShopTransactions.validateSell(buyer, springMonday, 12000L, q -> false, Optional.empty(), Long.MAX_VALUE, 5, -1, 2).reason());
        var sellOk = ShopTransactions.validateSell(buyer, springMonday, 12000L, q -> false, Optional.empty(), 15L, 10, 5, 4);
        assertTrue(sellOk.isAllowed());
        assertEquals(60L, sellOk.totalGain());

        ShopStockData stockData = new ShopStockData();
        ShopSellRule coalRule = buyer.findSellRule("coal").orElseThrow();
        assertEquals(5, stockData.remainingSellStock(buyer.id(), coalRule));
        stockData.recordSale(buyer.id(), coalRule.id(), 3);
        assertEquals(2, stockData.remainingSellStock(buyer.id(), coalRule));
        assertTrue(stockData.resetDaily(2L));
        assertEquals(5, stockData.remainingSellStock(buyer.id(), coalRule));
    }

    @Test
    void marriageEligibleListingGatesSnapshotAndPurchase() throws Exception {
        ShopDefinition general = loadRealShop("general");
        ShopListing blueFeather = general.findListing("blue_feather").orElseThrow();
        CalendarDate winterMonday = CalendarDate.of(1, Season.WINTER, 1);
        while (winterMonday.weekday() != DayOfWeek.MONDAY) {
            winterMonday = CalendarDate.of(winterMonday.day() + 1, Season.WINTER, 1);
        }

        assertEquals(6, general.listingsFor(Season.WINTER, q -> false, false).size());
        assertTrue(general.listingsFor(Season.WINTER, q -> false, false).stream()
                .noneMatch(l -> "blue_feather".equals(l.id())));
        assertEquals(7, general.listingsFor(Season.WINTER, q -> false, true).size());
        assertTrue(general.listingsFor(Season.WINTER, q -> false, true).stream()
                .anyMatch(l -> "blue_feather".equals(l.id())));

        Identifier meetJenni = Identifier.parse("harvestfestival:meet_jenni");
        assertEquals(ShopTransactions.RejectionReason.MARRIAGE_ELIGIBILITY_REQUIRED,
                ShopTransactions.validatePurchase(
                        general, blueFeather, winterMonday, 12000L, 0, 5000L, 1, meetJenni::equals, false).reason());
        var allowed = ShopTransactions.validatePurchase(
                general, blueFeather, winterMonday, 12000L, 0, 5000L, 1, meetJenni::equals, true);
        assertTrue(allowed.isAllowed());
        assertEquals(1000L, allowed.totalCost());
        assertEquals(ShopTransactions.RejectionReason.OUT_OF_STOCK,
                ShopTransactions.validatePurchase(
                        general, blueFeather, winterMonday, 12000L, 0, 5000L, 2, meetJenni::equals, true).reason());
    }

    @Test
    void festivalsWithShopsOpenFalseBlockShopOpeningAndPurchases() throws Exception {
        ShopDefinition general = loadRealShop("general");
        ShopListing turnipSeeds = general.findListing("turnip_seeds").orElseThrow();
        CalendarDate springMonday = CalendarDate.of(1, Season.SPRING, 1);
        assertEquals(DayOfWeek.MONDAY, springMonday.weekday());

        var closedFestival = new FestivalDefinition(
                Identifier.parse("harvestfestival:new_years"),
                Season.SPRING,
                1,
                "harvestfestival.festival.new_years",
                false);
        var openFestival = new FestivalDefinition(
                Identifier.parse("harvestfestival:open_market"),
                Season.SPRING,
                1,
                "harvestfestival.festival.market",
                true);

        Identifier meetJenni = Identifier.parse("harvestfestival:meet_jenni");
        assertTrue(ShopRegistry.isOpen(general, springMonday, 12000L, meetJenni::equals, Optional.empty()));
        assertFalse(ShopRegistry.isOpen(general, springMonday, 12000L, q -> false, Optional.empty()));
        assertFalse(ShopRegistry.isOpen(general, springMonday, 12000L, meetJenni::equals, Optional.of(closedFestival)));
        assertTrue(ShopRegistry.isOpen(general, springMonday, 12000L, meetJenni::equals, Optional.of(openFestival)));

        assertEquals(ShopTransactions.RejectionReason.SHOP_CLOSED,
                ShopTransactions.validatePurchase(
                        general, turnipSeeds, springMonday, 12000L, 0, 1000L, 1,
                        meetJenni::equals, false, Optional.of(closedFestival)).reason());
        assertTrue(ShopTransactions.validatePurchase(
                general, turnipSeeds, springMonday, 12000L, 0, 1000L, 1,
                meetJenni::equals, false, Optional.of(openFestival)).isAllowed());
    }

    @Test
    void entityListingRequiresSingleQuantity() throws Exception {
        ShopDefinition barn = loadRealShop("barn");
        ShopListing cow = barn.findListing("cow").orElseThrow();
        CalendarDate springMonday = CalendarDate.of(1, Season.SPRING, 1);
        Identifier meetJim = Identifier.parse("harvestfestival:meet_jim");
        assertTrue(cow.isEntity());
        assertEquals(ShopTransactions.RejectionReason.INVALID_QUANTITY,
                ShopTransactions.validatePurchase(barn, cow, springMonday, 12000L, 0, 10_000L, 2, meetJim::equals).reason());
        var ok = ShopTransactions.validatePurchase(barn, cow, springMonday, 12000L, 0, 10_000L, 1, meetJim::equals);
        assertTrue(ok.isAllowed());
        assertEquals(3000L, ok.totalCost());
    }

    @Test
    void minerShopGatesListingsByRequiresObtainedAndSellOresQuest() throws Exception {
        ShopDefinition miner = loadRealShop("miner");
        Identifier meetBrandon = Identifier.parse("harvestfestival:meet_brandon");
        Identifier sellOres = Identifier.parse("harvestfestival:sell_ores");
        Identifier adamantite = Identifier.parse("harvestfestival:adamantite");
        Identifier copper = Identifier.parse("minecraft:copper_ingot");
        Identifier silver = Identifier.parse("harvestfestival:silver");
        Identifier gold = Identifier.parse("minecraft:gold_ingot");
        CalendarDate springMonday = CalendarDate.of(1, Season.SPRING, 1);

        // Fresh player with meet_brandon sees only torch, escape_rope, mine_ladder_decorative
        assertEquals(3, miner.buyListingsFor(springMonday, meetBrandon::equals, false, id -> false).size());
        // Obtaining adamantite unlocks elevator_cable and mine_elevator (3 -> 5)
        assertEquals(5, miner.buyListingsFor(springMonday, meetBrandon::equals, false, adamantite::equals).size());
        // Obtaining adamantite + copper + silver + gold unlocks 8 total
        var allObtained = java.util.Set.of(adamantite, copper, silver, gold);
        assertEquals(8, miner.buyListingsFor(springMonday, meetBrandon::equals, false, allObtained::contains).size());
        // Completing sell_ores unlocks coal and iron_ingot (8 -> 10)
        var allQuests = java.util.Set.of(meetBrandon, sellOres);
        assertEquals(10, miner.buyListingsFor(springMonday, allQuests::contains, false, allObtained::contains).size());

        // Direct purchase validation checks ITEM_NOT_OBTAINED and QUEST_REQUIRED
        ShopListing elevator = miner.findListing("mine_elevator").orElseThrow();
        assertEquals(ShopTransactions.RejectionReason.ITEM_NOT_OBTAINED,
                ShopTransactions.validatePurchase(miner, elevator, springMonday, 12000L, 0, 5000L, 1,
                        meetBrandon::equals, false, Optional.empty(), id -> false).reason());
        assertTrue(ShopTransactions.validatePurchase(miner, elevator, springMonday, 12000L, 0, 5000L, 1,
                meetBrandon::equals, false, Optional.empty(), adamantite::equals).isAllowed());

        ShopListing goldIngot = miner.findListing("gold_ingot").orElseThrow();
        assertEquals(ShopTransactions.RejectionReason.ITEM_NOT_OBTAINED,
                ShopTransactions.validatePurchase(miner, goldIngot, springMonday, 12000L, 0, 5000L, 1,
                        meetBrandon::equals, false, Optional.empty(), id -> false).reason());
        var goldOk = ShopTransactions.validatePurchase(miner, goldIngot, springMonday, 12000L, 0, 5000L, 1,
                meetBrandon::equals, false, Optional.empty(), gold::equals);
        assertTrue(goldOk.isAllowed());
        assertEquals(400L, goldOk.totalCost());

        ShopListing coal = miner.findListing("coal").orElseThrow();
        assertEquals(ShopTransactions.RejectionReason.QUEST_REQUIRED,
                ShopTransactions.validatePurchase(miner, coal, springMonday, 12000L, 0, 5000L, 1,
                        meetBrandon::equals, false, Optional.empty(), id -> false).reason());
        assertTrue(ShopTransactions.validatePurchase(miner, coal, springMonday, 12000L, 0, 5000L, 1,
                allQuests::contains, false, Optional.empty(), id -> false).isAllowed());
    }
}
