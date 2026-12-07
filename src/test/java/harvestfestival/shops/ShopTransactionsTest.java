package harvestfestival.shops;

import com.google.gson.Gson;
import harvestfestival.calendar.CalendarDate;
import harvestfestival.calendar.FestivalDefinition;
import harvestfestival.calendar.Season;
import io.netty.buffer.Unpooled;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.DayOfWeek;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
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
        assertEquals(12, general.listingsForSeason(Season.SPRING).size());
        assertEquals(16, general.listingsForSeason(Season.SUMMER).size());
        assertEquals(15, general.listingsForSeason(Season.AUTUMN).size());
        assertEquals(5, general.listingsForSeason(Season.WINTER).size());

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
        Identifier openWednesdays = Identifier.parse("harvestfestival:open_wednesdays");
        Identifier sellSprinkler = Identifier.parse("harvestfestival:sell_sprinkler");

        CalendarDate wednesdaySpring = CalendarDate.of(3, Season.SPRING, 1);
        assertEquals(DayOfWeek.WEDNESDAY, wednesdaySpring.weekday());
        ShopListing turnipSeeds = general.findListing("turnip_seeds").orElseThrow();

        assertEquals(ShopTransactions.RejectionReason.SHOP_CLOSED,
                ShopTransactions.validatePurchase(
                        general, turnipSeeds, wednesdaySpring, 12000L, 0, 1000L, 1, q -> false).reason());
        assertTrue(ShopTransactions.validatePurchase(
                general, turnipSeeds, wednesdaySpring, 12000L, 0, 1000L, 1, openWednesdays::equals).isAllowed());

        assertEquals(4, carpenter.listingsFor(Season.SPRING, q -> false).size());
        assertEquals(5, carpenter.listingsFor(Season.SPRING, sellSprinkler::equals).size());
        ShopListing ironSprinkler = carpenter.findListing("iron_sprinkler").orElseThrow();
        CalendarDate mondaySpring = CalendarDate.of(1, Season.SPRING, 1);
        assertEquals(ShopTransactions.RejectionReason.QUEST_REQUIRED,
                ShopTransactions.validatePurchase(
                        carpenter, ironSprinkler, mondaySpring, 12000L, 0, 5000L, 1, q -> false).reason());
        assertTrue(ShopTransactions.validatePurchase(
                carpenter, ironSprinkler, mondaySpring, 12000L, 0, 5000L, 1, sellSprinkler::equals).isAllowed());
    }

    @Test
    void shopNetworkPayloadsRoundTripStreamCodecs() {
        var openRequest = new RequestOpenShopPayload(77);
        var purchaseRequest = new PurchaseShopItemPayload(
                77,
                Identifier.parse("harvestfestival:general"),
                "turnip_seeds",
                5);
        var openShop = new OpenShopPayload(
                77,
                Identifier.parse("harvestfestival:general"),
                "harvestfestival.shop.general",
                12_345L,
                List.of(
                        new ShopOfferSnapshot("turnip_seeds", Identifier.parse("harvestfestival:turnip_seeds"), 1, 300L, -1),
                        new ShopOfferSnapshot("hoe", Identifier.parse("harvestfestival:hoe"), 1, 500L, 1),
                        new ShopOfferSnapshot("sickle", Identifier.parse("harvestfestival:sickle"), 1, 500L, 0)
                ));
        var emptyShop = new OpenShopPayload(
                88,
                Identifier.parse("harvestfestival:poultry"),
                "harvestfestival.shop.poultry",
                0L,
                List.of());

        var buf = Unpooled.buffer();
        try {
            RequestOpenShopPayload.STREAM_CODEC.encode(buf, openRequest);
            assertEquals(openRequest, RequestOpenShopPayload.STREAM_CODEC.decode(buf));
            assertFalse(buf.isReadable());

            PurchaseShopItemPayload.STREAM_CODEC.encode(buf, purchaseRequest);
            assertEquals(purchaseRequest, PurchaseShopItemPayload.STREAM_CODEC.decode(buf));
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
    void marriageEligibleListingGatesSnapshotAndPurchase() throws Exception {
        ShopDefinition general = loadRealShop("general");
        ShopListing blueFeather = general.findListing("blue_feather").orElseThrow();
        CalendarDate winterMonday = CalendarDate.of(1, Season.WINTER, 1);
        while (winterMonday.weekday() != DayOfWeek.MONDAY) {
            winterMonday = CalendarDate.of(winterMonday.day() + 1, Season.WINTER, 1);
        }

        assertEquals(4, general.listingsFor(Season.WINTER, q -> false, false).size());
        assertTrue(general.listingsFor(Season.WINTER, q -> false, false).stream()
                .noneMatch(l -> "blue_feather".equals(l.id())));
        assertEquals(5, general.listingsFor(Season.WINTER, q -> false, true).size());
        assertTrue(general.listingsFor(Season.WINTER, q -> false, true).stream()
                .anyMatch(l -> "blue_feather".equals(l.id())));

        assertEquals(ShopTransactions.RejectionReason.MARRIAGE_ELIGIBILITY_REQUIRED,
                ShopTransactions.validatePurchase(
                        general, blueFeather, winterMonday, 12000L, 0, 5000L, 1, q -> false, false).reason());
        var allowed = ShopTransactions.validatePurchase(
                general, blueFeather, winterMonday, 12000L, 0, 5000L, 1, q -> false, true);
        assertTrue(allowed.isAllowed());
        assertEquals(1000L, allowed.totalCost());
        assertEquals(ShopTransactions.RejectionReason.OUT_OF_STOCK,
                ShopTransactions.validatePurchase(
                        general, blueFeather, winterMonday, 12000L, 0, 5000L, 2, q -> false, true).reason());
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

        assertTrue(ShopRegistry.isOpen(general, springMonday, 12000L, q -> false, Optional.empty()));
        assertFalse(ShopRegistry.isOpen(general, springMonday, 12000L, q -> false, Optional.of(closedFestival)));
        assertTrue(ShopRegistry.isOpen(general, springMonday, 12000L, q -> false, Optional.of(openFestival)));

        assertEquals(ShopTransactions.RejectionReason.SHOP_CLOSED,
                ShopTransactions.validatePurchase(
                        general, turnipSeeds, springMonday, 12000L, 0, 1000L, 1,
                        q -> false, false, Optional.of(closedFestival)).reason());
        assertTrue(ShopTransactions.validatePurchase(
                general, turnipSeeds, springMonday, 12000L, 0, 1000L, 1,
                q -> false, false, Optional.of(openFestival)).isAllowed());
    }
}
