package harvestfestival.shops;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import harvestfestival.shops.NpcShopModel.Availability;
import harvestfestival.shops.NpcShopModel.ScrollbarMetrics;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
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
                "harvestfestival.shop.tooltip.insufficient_gold",
                "harvestfestival.shop.tooltip.out_of_stock"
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
