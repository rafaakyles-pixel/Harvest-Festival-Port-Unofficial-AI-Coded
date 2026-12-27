package harvestfestival.shops;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import harvestfestival.shops.NpcShopModel.Availability;
import harvestfestival.shops.NpcShopModel.FeedbackKind;
import harvestfestival.shops.NpcShopModel.Mode;
import harvestfestival.shops.NpcShopModel.ScrollbarMetrics;
import harvestfestival.shops.ShopOfferSnapshot.MaterialCost;
import harvestfestival.shops.ShopOfferSnapshot.OfferKind;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NpcShopModelTest {
    private static ShopOfferSnapshot offer(String id, long cost, int stock) {
        return new ShopOfferSnapshot(id, Identifier.parse("harvestfestival:turnip_seeds"), 1, cost, stock);
    }

    @Test
    void selectionScrollingScrollbarAndBulkQuantityRespectBoundsAndStock() {
        var model = new NpcShopModel();
        assertEquals(0, model.scrollOffset());
        assertEquals(0, model.selectedIndex());
        assertFalse(model.moveSelection(1, 0));
        assertFalse(model.scroll(1, 4));

        model.syncOffers(10);
        assertEquals(4, NpcShopModel.maxScrollOffset(10));

        // Moving down past visible window scrolls smoothly
        for (int i = 0; i < 6; i++) {
            assertTrue(model.moveSelection(1, 10));
        }
        assertEquals(6, model.selectedIndex());
        assertEquals(1, model.scrollOffset());

        assertTrue(model.selectLast(10));
        assertEquals(9, model.selectedIndex());
        assertEquals(4, model.scrollOffset());

        assertTrue(model.pageScroll(-1, 10));
        assertEquals(0, model.scrollOffset());
        assertTrue(model.selectedIndex() <= 5);

        assertTrue(model.selectFirst(10));
        assertEquals(0, model.selectedIndex());

        ScrollbarMetrics top = NpcShopModel.computeScrollbar(100, 120, 10, NpcShopModel.VISIBLE_ROWS, 0);
        ScrollbarMetrics bottom = NpcShopModel.computeScrollbar(100, 120, 10, NpcShopModel.VISIBLE_ROWS, 4);
        assertEquals(100, top.thumbY());
        assertTrue(top.thumbHeight() >= 14);
        assertEquals(100 + 120 - bottom.thumbHeight(), bottom.thumbY());

        ShopOfferSnapshot limited = offer("hoe", 500L, 1);
        ShopOfferSnapshot unlimited = offer("turnip_seeds", 300L, -1);
        ShopOfferSnapshot free = offer("sample", 0L, 4);
        ShopOfferSnapshot empty = offer("sold_out", 100L, 0);

        assertEquals(Availability.OUT_OF_STOCK, NpcShopModel.availability(empty, 10_000L));
        assertEquals(Availability.INSUFFICIENT_GOLD, NpcShopModel.availability(unlimited, 299L));
        assertEquals(Availability.AVAILABLE, NpcShopModel.availability(unlimited, 300L));

        assertEquals(0, NpcShopModel.computePurchaseQuantity(empty, 10_000L, true));
        assertEquals(0, NpcShopModel.computePurchaseQuantity(unlimited, 200L, false));
        assertEquals(1, NpcShopModel.computePurchaseQuantity(unlimited, 10_000L, false));
        assertEquals(10, NpcShopModel.computePurchaseQuantity(unlimited, 10_000L, true));
        assertEquals(3, NpcShopModel.computePurchaseQuantity(unlimited, 1_000L, true));
        assertEquals(1, NpcShopModel.computePurchaseQuantity(limited, 10_000L, true));
        assertEquals(4, NpcShopModel.computePurchaseQuantity(free, 0L, true));
        assertEquals(3000L, NpcShopModel.totalCost(unlimited, 10));
        assertEquals("1,250", NpcShopModel.formatGold(1250L));
    }

    @Test
    void purchaseFeedbackDetectsServerSnapshotConfirmationAndExpiresByTicks() {
        var model = new NpcShopModel();
        Identifier shopId = Identifier.parse("harvestfestival:general");
        OpenShopPayload initial = new OpenShopPayload(
                1, shopId, "harvestfestival.shop.general", 1000L,
                List.of(offer("turnip_seeds", 300L, -1), offer("hoe", 500L, 1)));
        OpenShopPayload afterBuy = new OpenShopPayload(
                1, shopId, "harvestfestival.shop.general", 400L,
                List.of(offer("turnip_seeds", 300L, -1), offer("hoe", 500L, 1)));
        OpenShopPayload rejectedNoChange = new OpenShopPayload(
                1, shopId, "harvestfestival.shop.general", 1000L,
                List.of(offer("turnip_seeds", 300L, -1), offer("hoe", 500L, 1)));

        model.recordPurchaseAttempt("turnip_seeds", 2);
        assertFalse(model.onSnapshotRefreshed(initial, rejectedNoChange));
        assertNull(model.activeFeedback());

        model.recordPurchaseAttempt("turnip_seeds", 2);
        assertTrue(model.onSnapshotRefreshed(initial, afterBuy));
        assertNotNull(model.activeFeedback());
        assertEquals("turnip_seeds", model.activeFeedback().listingId());
        assertEquals(2, model.activeFeedback().quantity());
        assertEquals(NpcShopModel.FEEDBACK_DURATION_TICKS, model.activeFeedback().remainingTicks());

        for (int i = 0; i < NpcShopModel.FEEDBACK_DURATION_TICKS; i++) {
            model.tickFeedback();
        }
        assertNull(model.activeFeedback());
    }

    @Test
    void materialsDemolitionConfirmationAndSellModeWorkInPureModel() {
        var model = new NpcShopModel();
        ShopOfferSnapshot matOffer = new ShopOfferSnapshot(
                "shipping_box",
                Identifier.parse("harvestfestival:shipping_box"),
                1, 0L, -1, OfferKind.ITEM, Optional.empty(), "", "",
                List.of(new MaterialCost(Identifier.parse("minecraft:oak_log"), "tag.item.minecraft.logs", 8, 20)),
                0L);
        ShopOfferSnapshot matMissing = new ShopOfferSnapshot(
                "old_sprinkler",
                Identifier.parse("harvestfestival:old_sprinkler"),
                1, 0L, -1, OfferKind.ITEM, Optional.empty(), "", "",
                List.of(
                        new MaterialCost(Identifier.parse("minecraft:iron_ingot"), "tag.item.c.ingots.iron", 1, 1),
                        new MaterialCost(Identifier.parse("minecraft:copper_ingot"), "tag.item.c.ingots.copper", 5, 3)),
                0L);
        ShopOfferSnapshot blueprintOffer = new ShopOfferSnapshot(
                "blueprint_supermarket",
                ShopListing.BLUEPRINT_ITEM_ID,
                1, 5000L, -1, OfferKind.BLUEPRINT,
                Optional.of(Identifier.parse("harvestfestival:supermarket")),
                "harvestfestival.structures.supermarket",
                "harvestfestival.structures.supermarket.tooltip",
                List.of(new MaterialCost(Identifier.parse("minecraft:oak_log"), "tag.item.minecraft.logs", 96, 100)),
                0L);
        ShopOfferSnapshot demoOffer = new ShopOfferSnapshot(
                "demolish_supermarket",
                ShopListing.BLUEPRINT_ITEM_ID,
                1, 0L, -1, OfferKind.DEMOLISH,
                Optional.of(Identifier.parse("harvestfestival:supermarket")),
                "harvestfestival.structures.supermarket",
                "harvestfestival.structures.supermarket.tooltip",
                List.of(),
                3000L);
        ShopSellEntrySnapshot coalSell = new ShopSellEntrySnapshot(
                "rule:sell_coal", Identifier.parse("minecraft:coal"), "item.minecraft.coal", 10L, 7, 4);
        ShopSellEntrySnapshot emptySell = new ShopSellEntrySnapshot(
                "rule:sell_gold", Identifier.parse("minecraft:gold_ingot"), "item.minecraft.gold_ingot", 60L, 0, 5);

        assertEquals(Availability.AVAILABLE, NpcShopModel.availability(matOffer, 0L));
        assertFalse(NpcShopModel.shouldDisplayFreeLabel(matOffer));
        assertFalse(NpcShopModel.shouldDisplayFreeLabel(blueprintOffer));
        assertFalse(NpcShopModel.shouldDisplayFreeLabel(demoOffer));
        assertTrue(NpcShopModel.shouldDisplayFreeLabel(new ShopOfferSnapshot(
                "free_sample", Identifier.parse("minecraft:wheat_seeds"), 1, 0L, 1)));
        assertEquals(2, NpcShopModel.computePurchaseQuantity(matOffer, 0L, true)); // 20 / 8 = 2
        assertEquals(Availability.INSUFFICIENT_MATERIALS, NpcShopModel.availability(matMissing, 10_000L));
        assertEquals(0, NpcShopModel.computePurchaseQuantity(matMissing, 10_000L, true));
        assertEquals(1, NpcShopModel.computePurchaseQuantity(blueprintOffer, 20_000L, true)); // always 1

        ShopOfferSnapshot entityOffer = new ShopOfferSnapshot(
                "cow", Identifier.parse("harvestfestival:cow_spawner"),
                1, 3000L, -1, OfferKind.ENTITY, Optional.empty(),
                "entity.harvestfestival.cow", "harvestfestival.check.lead", List.of(), 0L);
        assertTrue(entityOffer.isEntity());
        assertEquals(1, NpcShopModel.computePurchaseQuantity(entityOffer, 50_000L, true)); // always 1

        assertEquals(Availability.AVAILABLE, NpcShopModel.sellAvailability(coalSell));
        assertEquals(Availability.INSUFFICIENT_ITEMS, NpcShopModel.sellAvailability(emptySell));
        assertEquals(1, NpcShopModel.computeSellQuantity(coalSell, false));
        assertEquals(4, NpcShopModel.computeSellQuantity(coalSell, true)); // limited by stock 4 < owned 7
        assertEquals(40L, NpcShopModel.totalSellGain(coalSell, 4));

        // Mode switching and demolition modal confirmation
        Identifier shopId = Identifier.parse("harvestfestival:carpenter");
        OpenShopPayload beforeDemo = new OpenShopPayload(
                1, shopId, "harvestfestival.shop.carpenter", 500L, true, true,
                List.of(matOffer), List.of(demoOffer), List.of(coalSell));
        assertTrue(model.setMode(Mode.SELL, NpcShopModel.sellRowCount(beforeDemo)));
        model.requestDemolitionConfirmation(demoOffer);
        assertTrue(model.hasPendingDemolition());
        assertEquals(Optional.of(demoOffer), model.consumeDemolitionConfirmation());
        assertFalse(model.hasPendingDemolition());

        // Switching back to BUY cancels modal
        model.requestDemolitionConfirmation(demoOffer);
        assertTrue(model.setMode(Mode.BUY, 1));
        assertFalse(model.hasPendingDemolition());

        // Sell feedback
        assertTrue(model.setMode(Mode.SELL, NpcShopModel.sellRowCount(beforeDemo)));
        OpenShopPayload afterSell = new OpenShopPayload(
                1, shopId, "harvestfestival.shop.carpenter", 540L, true, true,
                List.of(matOffer), List.of(demoOffer),
                List.of(new ShopSellEntrySnapshot("rule:sell_coal", Identifier.parse("minecraft:coal"), "item.minecraft.coal", 10L, 3, 0)));
        model.recordSaleAttempt("rule:sell_coal", 4, 40L);
        assertTrue(model.onSnapshotRefreshed(beforeDemo, afterSell));
        assertEquals(FeedbackKind.SELL, model.activeFeedback().kind());
        assertEquals(40L, model.activeFeedback().goldDelta());

        // Demolition feedback
        OpenShopPayload afterDemo = new OpenShopPayload(
                1, shopId, "harvestfestival.shop.carpenter", 3540L, true, true,
                List.of(matOffer), List.of(), afterSell.sellEntries());
        model.recordDemolitionAttempt("demolish_supermarket", 3000L);
        assertTrue(model.onSnapshotRefreshed(afterSell, afterDemo));
        assertEquals(FeedbackKind.DEMOLISH, model.activeFeedback().kind());
        assertEquals(3000L, model.activeFeedback().goldDelta());
    }

    @Test
    void polishedShopTranslationKeysExistInEnUsAndPtBr() throws Exception {
        ClassLoader cl = NpcShopModelTest.class.getClassLoader();
        List<String> keys = List.of(
                "harvestfestival.shop.button.buy",
                "harvestfestival.shop.button.buy_bulk",
                "harvestfestival.shop.button.close",
                "harvestfestival.shop.range",
                "harvestfestival.shop.hint.shift",
                "harvestfestival.shop.hint.controls",
                "harvestfestival.shop.purchased",
                "harvestfestival.shop.tooltip.buy",
                "harvestfestival.shop.tooltip.buy_free",
                "harvestfestival.shop.tooltip.buy_materials",
                "harvestfestival.shop.tooltip.insufficient_gold",
                "harvestfestival.shop.tooltip.out_of_stock",
                "harvestfestival.shop.general.options.sell",
                "harvestfestival.shop.tab.buy",
                "harvestfestival.shop.tab.sell",
                "harvestfestival.shop.button.sell",
                "harvestfestival.shop.button.sell_bulk",
                "harvestfestival.shop.button.demolish",
                "harvestfestival.shop.owned",
                "harvestfestival.shop.owned_stock",
                "harvestfestival.shop.sell_empty",
                "harvestfestival.shop.sold",
                "harvestfestival.shop.demolished",
                "harvestfestival.shop.hint.shift_sell",
                "harvestfestival.shop.hint.controls_sell",
                "harvestfestival.shop.tooltip.materials",
                "harvestfestival.shop.tooltip.material_line",
                "harvestfestival.shop.tooltip.insufficient_materials",
                "harvestfestival.shop.tooltip.sell",
                "harvestfestival.shop.tooltip.insufficient_items",
                "harvestfestival.shop.demolish.confirm_title",
                "harvestfestival.shop.demolish.refund",
                "harvestfestival.shop.demolish.confirm",
                "harvestfestival.shop.demolish.cancel",
                "harvestfestival.structures.demolish",
                "harvestfestival.structures.warning1",
                "harvestfestival.structures.warning2",
                "harvestfestival.structures.warning3",
                "tag.item.minecraft.logs",
                "tag.item.c.stones",
                "tag.item.c.ingots.iron",
                "tag.item.c.ingots.copper",
                "tag.item.c.ingots.gold",
                "tag.item.c.glass_blocks",
                "tag.item.minecraft.planks",
                "tag.item.c.bricks.normal",
                "tag.item.minecraft.saplings"
        );
        for (String langFile : List.of("assets/harvestfestival/lang/en_us.json", "assets/harvestfestival/lang/pt_br.json")) {
            try (var stream = cl.getResourceAsStream(langFile)) {
                assertNotNull(stream, "Missing lang file: " + langFile);
                JsonObject json = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
                for (String key : keys) {
                    assertTrue(json.has(key), "Missing translation key " + key + " in " + langFile);
                }
            }
        }
    }
}
