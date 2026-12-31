package harvestfestival.shops;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import harvestfestival.calendar.Season;
import harvestfestival.shops.NpcShopModel.Availability;
import harvestfestival.shops.NpcShopModel.FeedbackKind;
import harvestfestival.shops.NpcShopModel.Mode;
import harvestfestival.shops.NpcShopModel.OfferSubtitle;
import harvestfestival.shops.NpcShopModel.OfferSubtitleKind;
import harvestfestival.shops.NpcShopModel.ScrollbarMetrics;
import harvestfestival.shops.NpcShopModel.ShopTheme;
import harvestfestival.shops.ShopOfferSnapshot.MaterialCost;
import harvestfestival.shops.ShopOfferSnapshot.OfferKind;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;
import javax.imageio.ImageIO;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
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
        assertEquals(NpcShopModel.NO_SELECTION, model.selectedIndex());
        assertFalse(model.hasSelection());
        assertFalse(model.moveSelection(1, 0));
        assertFalse(model.scroll(1, 4));

        model.syncOffers(10);
        assertEquals(NpcShopModel.NO_SELECTION, model.selectedIndex());
        assertEquals(4, NpcShopModel.maxScrollOffset(10));

        // First moveSelection enters the first visible row, then advancing past the window scrolls smoothly.
        assertTrue(model.moveSelection(1, 10));
        assertEquals(0, model.selectedIndex());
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
                "harvestfestival.shop.greeting.default",
                "harvestfestival.shop.hint.controls",
                "harvestfestival.shop.purchased",
                "harvestfestival.shop.tooltip.buy",
                "harvestfestival.shop.tooltip.buy_free",
                "harvestfestival.shop.tooltip.buy_materials",
                "harvestfestival.shop.tooltip.insufficient_gold",
                "harvestfestival.shop.tooltip.out_of_stock",
                "harvestfestival.shop.growth_day",
                "harvestfestival.shop.growth_days",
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
                if (langFile.endsWith("en_us.json")) {
                    assertEquals("Grows in 1 day", json.get("harvestfestival.shop.growth_day").getAsString());
                    assertEquals("Grows in %s days", json.get("harvestfestival.shop.growth_days").getAsString());
                } else {
                    assertEquals("Cresce em 1 dia", json.get("harvestfestival.shop.growth_day").getAsString());
                    assertEquals("Cresce em %s dias", json.get("harvestfestival.shop.growth_days").getAsString());
                }
            }
        }
    }

    @Test
    void offerSubtitleResolvesGrowthSingularPluralStockPriorityAndCodecRoundTrip() {
        ShopOfferSnapshot sugar = offer("sugar", 25L, -1);
        ShopOfferSnapshot demo = new ShopOfferSnapshot(
                "demolish_barn", ShopListing.BLUEPRINT_ITEM_ID, 1, 0L, -1,
                OfferKind.DEMOLISH, Optional.of(Identifier.parse("harvestfestival:barn")),
                "harvestfestival.structures.barn", "", List.of(), 2000L);
        ShopOfferSnapshot hoe = offer("hoe", 500L, 1);
        ShopOfferSnapshot soldOutTool = offer("sickle", 500L, 0);
        ShopOfferSnapshot fastSeed = new ShopOfferSnapshot(
                "fast_seeds", Identifier.parse("harvestfestival:turnip_seeds"), 1, 100L, -1,
                OfferKind.ITEM, Optional.empty(), "", "", List.of(), 0L,
                Optional.empty(), Optional.empty(), 1);
        ShopOfferSnapshot turnipSeeds = new ShopOfferSnapshot(
                "turnip_seeds", Identifier.parse("harvestfestival:turnip_seeds"), 1, 300L, -1,
                OfferKind.ITEM, Optional.empty(), "", "", List.of(), 0L,
                Optional.empty(), Optional.empty(), 4);
        ShopOfferSnapshot limitedBanana = new ShopOfferSnapshot(
                "banana_seeds", Identifier.parse("harvestfestival:banana_seeds"), 1, 2500L, 3,
                OfferKind.ITEM, Optional.empty(), "", "", List.of(), 0L,
                Optional.empty(), Optional.empty(), 54);
        ShopOfferSnapshot soldOutSeed = new ShopOfferSnapshot(
                "sold_out_seeds", Identifier.parse("harvestfestival:turnip_seeds"), 1, 300L, 0,
                OfferKind.ITEM, Optional.empty(), "", "", List.of(), 0L,
                Optional.empty(), Optional.empty(), 4);
        ShopOfferSnapshot clampedNegative = new ShopOfferSnapshot(
                "clamped", Identifier.parse("minecraft:sugar"), 1, 25L, -1,
                OfferKind.ITEM, Optional.empty(), "", "", List.of(), 0L,
                Optional.empty(), Optional.empty(), -5);

        assertEquals(0, clampedNegative.growthDays());
        assertFalse(clampedNegative.hasGrowthDays());
        assertTrue(turnipSeeds.hasGrowthDays());

        OfferSubtitle noneSugar = NpcShopModel.resolveOfferSubtitle(sugar);
        assertEquals(OfferSubtitleKind.NONE, noneSugar.kind());
        assertFalse(noneSugar.isPresent());
        assertEquals("", noneSugar.growthTranslationKey());

        assertEquals(OfferSubtitleKind.NONE, NpcShopModel.resolveOfferSubtitle(demo).kind());

        OfferSubtitle stockOnly = NpcShopModel.resolveOfferSubtitle(hoe);
        assertEquals(OfferSubtitleKind.STOCK_ONLY, stockOnly.kind());
        assertTrue(stockOnly.isPresent());
        assertFalse(stockOnly.isError());
        assertEquals(1, stockOnly.remainingStock());

        OfferSubtitle outTool = NpcShopModel.resolveOfferSubtitle(soldOutTool);
        assertEquals(OfferSubtitleKind.OUT_OF_STOCK, outTool.kind());
        assertTrue(outTool.isPresent());
        assertTrue(outTool.isError());

        OfferSubtitle outSeed = NpcShopModel.resolveOfferSubtitle(soldOutSeed);
        assertEquals(OfferSubtitleKind.OUT_OF_STOCK, outSeed.kind());
        assertTrue(outSeed.isError());

        OfferSubtitle singular = NpcShopModel.resolveOfferSubtitle(fastSeed);
        assertEquals(OfferSubtitleKind.GROWTH_ONLY, singular.kind());
        assertFalse(singular.isError());
        assertEquals(1, singular.growthDays());
        assertEquals("harvestfestival.shop.growth_day", singular.growthTranslationKey());

        OfferSubtitle plural = NpcShopModel.resolveOfferSubtitle(turnipSeeds);
        assertEquals(OfferSubtitleKind.GROWTH_ONLY, plural.kind());
        assertEquals(4, plural.growthDays());
        assertEquals("harvestfestival.shop.growth_days", plural.growthTranslationKey());

        OfferSubtitle combined = NpcShopModel.resolveOfferSubtitle(limitedBanana);
        assertEquals(OfferSubtitleKind.GROWTH_AND_STOCK, combined.kind());
        assertTrue(combined.isPresent());
        assertFalse(combined.isError());
        assertEquals(54, combined.growthDays());
        assertEquals(3, combined.remainingStock());
        assertEquals("harvestfestival.shop.growth_days", combined.growthTranslationKey());

        // Round-trip ShopOfferSnapshot.STREAM_CODEC and OpenShopPayload.STREAM_CODEC preserving growthDays.
        List<ShopOfferSnapshot> samples = List.of(sugar, fastSeed, turnipSeeds, limitedBanana, soldOutSeed);
        for (ShopOfferSnapshot sample : samples) {
            ByteBuf buf = Unpooled.buffer();
            try {
                ShopOfferSnapshot.STREAM_CODEC.encode(buf, sample);
                ShopOfferSnapshot decoded = ShopOfferSnapshot.STREAM_CODEC.decode(buf);
                assertEquals(sample, decoded);
                assertEquals(0, buf.readableBytes());
            } finally {
                buf.release();
            }
        }

        OpenShopPayload payload = new OpenShopPayload(
                5, Identifier.parse("harvestfestival:general"), "harvestfestival.shop.general", 5000L,
                samples);
        ByteBuf buf = Unpooled.buffer();
        try {
            OpenShopPayload.STREAM_CODEC.encode(buf, payload);
            OpenShopPayload decoded = OpenShopPayload.STREAM_CODEC.decode(buf);
            assertEquals(payload, decoded);
            assertEquals(0, buf.readableBytes());
        } finally {
            buf.release();
        }
    }

    @Test
    void shopThemeSelectionCoversAllElevenShopsAndFallbackAndThumbDrag() {
        assertEquals(ShopTheme.CROPS_SEASONAL, NpcShopModel.themeForShop(Identifier.parse("harvestfestival:general")));
        assertEquals(ShopTheme.CROPS_SEASONAL, NpcShopModel.themeForShop(Identifier.parse("harvestfestival:clockmaker")));
        assertEquals(ShopTheme.CROPS_SEASONAL, NpcShopModel.themeForShop(Identifier.parse("harvestfestival:unknown_shop")));
        assertEquals(ShopTheme.CROPS_SEASONAL, NpcShopModel.themeForShop(null));

        assertEquals(ShopTheme.BLACKSMITH, NpcShopModel.themeForShop(Identifier.parse("harvestfestival:miner")));
        assertEquals(ShopTheme.BLACKSMITH, NpcShopModel.themeForShop(Identifier.parse("harvestfestival:blacksmith")));
        assertEquals(ShopTheme.CARPENTER, NpcShopModel.themeForShop(Identifier.parse("harvestfestival:carpenter")));

        for (String animalShop : List.of(
                "barn", "poultry", "cow_bargains", "cow_dairy", "sheep_sale", "sheep_knitting", "chicken_mfc")) {
            assertEquals(ShopTheme.ANIMALS,
                    NpcShopModel.themeForShop(Identifier.parse("harvestfestival:" + animalShop)),
                    "Expected ANIMALS theme for " + animalShop);
        }

        assertTrue(ShopTheme.BLACKSMITH.usesIronFrame());
        assertEquals("shop/panel_frame_iron", ShopTheme.BLACKSMITH.panelFrameSpritePath());
        assertEquals("shop/title_plaque_iron", ShopTheme.BLACKSMITH.titlePlaqueSpritePath());
        assertEquals("shop/portrait_frame_iron", ShopTheme.BLACKSMITH.portraitFrameSpritePath());
        assertFalse(ShopTheme.BLACKSMITH.usesSeasonalCorners());

        for (ShopTheme woodTheme : List.of(ShopTheme.CROPS_SEASONAL, ShopTheme.CARPENTER, ShopTheme.ANIMALS)) {
            assertFalse(woodTheme.usesIronFrame());
            assertEquals("shop/panel_frame_wood", woodTheme.panelFrameSpritePath());
            assertEquals("shop/title_plaque_wood", woodTheme.titlePlaqueSpritePath());
            assertEquals("shop/portrait_frame_wood", woodTheme.portraitFrameSpritePath());
        }

        assertTrue(ShopTheme.CROPS_SEASONAL.usesSeasonalCorners());
        for (Season season : Season.values()) {
            for (String corner : List.of("corner_tl", "corner_tr", "corner_bl", "corner_br")) {
                assertEquals("calendar/seasons/" + season.serializedName() + "/" + corner,
                        ShopTheme.CROPS_SEASONAL.cornerSpritePath(corner, season));
            }
        }
        assertEquals("calendar/seasons/spring/corner_tl",
                ShopTheme.CROPS_SEASONAL.cornerSpritePath("corner_tl", null));
        assertEquals("shop/themes/blacksmith/corner_tl",
                ShopTheme.BLACKSMITH.cornerSpritePath("corner_tl", Season.WINTER));
        assertEquals("shop/themes/carpenter/corner_br",
                ShopTheme.CARPENTER.cornerSpritePath("corner_br", Season.AUTUMN));
        assertEquals("shop/themes/animals/corner_tr",
                ShopTheme.ANIMALS.cornerSpritePath("corner_tr", Season.SUMMER));

        // Scrollbar thumb drag mapping and bounds
        assertEquals(0, NpcShopModel.scrollOffsetForThumbDrag(50, 142, 4, NpcShopModel.VISIBLE_ROWS, 100));
        assertEquals(0, NpcShopModel.scrollOffsetForThumbDrag(50, 0, 20, NpcShopModel.VISIBLE_ROWS, 100));
        assertEquals(0, NpcShopModel.scrollOffsetForThumbDrag(50, 142, 20, NpcShopModel.VISIBLE_ROWS, -50));
        assertEquals(14, NpcShopModel.scrollOffsetForThumbDrag(50, 142, 20, NpcShopModel.VISIBLE_ROWS, 999));
        int mid = NpcShopModel.scrollOffsetForThumbDrag(50, 142, 20, NpcShopModel.VISIBLE_ROWS, 50 + 71);
        assertTrue(mid >= 6 && mid <= 8, "Expected midpoint offset near 7, got " + mid);
    }

    @Test
    void shopSpritesAreMigratedValidHaveActiveConsumersAndNoFarmshopLeftovers() throws Exception {
        ClassLoader cl = NpcShopModelTest.class.getClassLoader();
        String base = "assets/harvestfestival/textures/gui/sprites/shop/";

        Map<String, int[]> expectedPngs = new LinkedHashMap<>();
        expectedPngs.put("panel_frame_wood.png", new int[]{32, 32});
        expectedPngs.put("panel_frame_iron.png", new int[]{32, 32});
        expectedPngs.put("title_plaque_wood.png", new int[]{32, 22});
        expectedPngs.put("title_plaque_iron.png", new int[]{32, 22});
        expectedPngs.put("portrait_frame_wood.png", new int[]{32, 32});
        expectedPngs.put("portrait_frame_iron.png", new int[]{32, 32});
        expectedPngs.put("dialogue_box.png", new int[]{24, 24});
        expectedPngs.put("dialogue_tail.png", new int[]{8, 9});
        expectedPngs.put("coin_squircle.png", new int[]{24, 18});
        expectedPngs.put("coin_icon.png", new int[]{12, 12});
        expectedPngs.put("shop_list_container.png", new int[]{24, 24});
        expectedPngs.put("item_row.png", new int[]{24, 22});
        expectedPngs.put("item_row_hover.png", new int[]{24, 22});
        expectedPngs.put("item_row_disabled.png", new int[]{24, 22});
        expectedPngs.put("scrollbar_track.png", new int[]{8, 24});
        expectedPngs.put("scrollbar_thumb.png", new int[]{8, 18});
        expectedPngs.put("btn_close.png", new int[]{16, 16});
        expectedPngs.put("btn_close_highlighted.png", new int[]{16, 16});

        expectedPngs.put("themes/animals/corner_tl.png", new int[]{16, 6});
        expectedPngs.put("themes/animals/corner_tr.png", new int[]{16, 6});
        expectedPngs.put("themes/animals/corner_bl.png", new int[]{16, 6});
        expectedPngs.put("themes/animals/corner_br.png", new int[]{16, 9});
        expectedPngs.put("themes/blacksmith/corner_tl.png", new int[]{16, 10});
        expectedPngs.put("themes/blacksmith/corner_tr.png", new int[]{16, 10});
        expectedPngs.put("themes/blacksmith/corner_bl.png", new int[]{16, 11});
        expectedPngs.put("themes/blacksmith/corner_br.png", new int[]{16, 11});
        expectedPngs.put("themes/carpenter/corner_tl.png", new int[]{16, 9});
        expectedPngs.put("themes/carpenter/corner_tr.png", new int[]{16, 9});
        expectedPngs.put("themes/carpenter/corner_bl.png", new int[]{16, 9});
        expectedPngs.put("themes/carpenter/corner_br.png", new int[]{16, 9});

        List<String> nineSliceSprites = List.of(
                "panel_frame_wood.png", "panel_frame_iron.png",
                "title_plaque_wood.png", "title_plaque_iron.png",
                "portrait_frame_wood.png", "portrait_frame_iron.png",
                "dialogue_box.png", "coin_squircle.png", "shop_list_container.png",
                "item_row.png", "item_row_hover.png", "item_row_disabled.png",
                "scrollbar_track.png", "scrollbar_thumb.png");

        assertEquals(30, expectedPngs.size());
        assertEquals(14, nineSliceSprites.size());

        for (var entry : expectedPngs.entrySet()) {
            String rel = entry.getKey();
            int[] dim = entry.getValue();
            try (var stream = cl.getResourceAsStream(base + rel)) {
                assertNotNull(stream, "Missing shop sprite: " + base + rel);
                BufferedImage img = ImageIO.read(stream);
                assertNotNull(img, "Unreadable shop sprite: " + base + rel);
                assertEquals(dim[0], img.getWidth(), "Unexpected width for " + rel);
                assertEquals(dim[1], img.getHeight(), "Unexpected height for " + rel);
            }
        }

        for (String rel : nineSliceSprites) {
            int[] dim = expectedPngs.get(rel);
            try (var stream = cl.getResourceAsStream(base + rel + ".mcmeta")) {
                assertNotNull(stream, "Missing mcmeta for " + rel);
                JsonObject meta = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
                JsonObject scaling = meta.getAsJsonObject("gui").getAsJsonObject("scaling");
                assertEquals("nine_slice", scaling.get("type").getAsString(), "Invalid scaling type for " + rel);
                assertEquals(dim[0], scaling.get("width").getAsInt(), "mcmeta width mismatch for " + rel);
                assertEquals(dim[1], scaling.get("height").getAsInt(), "mcmeta height mismatch for " + rel);
            }
        }

        // Seasonal corners reused by CROPS_SEASONAL theme must exist on classpath.
        for (Season season : Season.values()) {
            for (String corner : List.of("corner_tl", "corner_tr", "corner_bl", "corner_br")) {
                String path = "assets/harvestfestival/textures/gui/sprites/"
                        + ShopTheme.CROPS_SEASONAL.cornerSpritePath(corner, season) + ".png";
                assertNotNull(cl.getResource(path), "Missing seasonal corner sprite: " + path);
            }
        }

        Path projectRoot = findProjectRoot();
        Path shopSpritesDir = projectRoot.resolve("src/main/resources/" + base);
        Set<String> actualPngs = new TreeSet<>();
        try (Stream<Path> walk = Files.walk(shopSpritesDir)) {
            walk.filter(Files::isRegularFile)
                    .filter(p -> p.toString().endsWith(".png"))
                    .forEach(p -> actualPngs.add(shopSpritesDir.relativize(p).toString().replace('\\', '/')));
        }
        assertEquals(new TreeSet<>(expectedPngs.keySet()), actualPngs,
                "Shop sprites directory must match exact active sprite set");

        assertFalse(Files.exists(projectRoot.resolve("ui-staging/farm_shop_sprites_26_2")),
                "Migrated ui-staging/farm_shop_sprites_26_2 should be removed");
        assertTrue(Files.isDirectory(projectRoot.resolve("ui-staging/farm_journal_sprites_26_2")),
                "ui-staging/farm_journal_sprites_26_2 must remain untouched");

        Path resourcesDir = projectRoot.resolve("src/main/resources");
        try (Stream<Path> walk = Files.walk(resourcesDir)) {
            for (Path p : walk.toList()) {
                String fileName = p.getFileName().toString();
                assertFalse(fileName.contains("farmshop"), "Unexpected farmshop path in resources: " + p);
                if (Files.isRegularFile(p) && (fileName.endsWith(".json") || fileName.endsWith(".mcmeta"))) {
                    String content = Files.readString(p, StandardCharsets.UTF_8);
                    assertFalse(content.contains("farmshop:"), "Unexpected farmshop: reference in " + p);
                }
            }
        }

        // Verify parity of all harvestfestival.shop.* keys between en_us and pt_br.
        JsonObject enLang;
        JsonObject ptLang;
        try (var en = cl.getResourceAsStream("assets/harvestfestival/lang/en_us.json");
             var pt = cl.getResourceAsStream("assets/harvestfestival/lang/pt_br.json")) {
            assertNotNull(en);
            assertNotNull(pt);
            enLang = JsonParser.parseReader(new InputStreamReader(en, StandardCharsets.UTF_8)).getAsJsonObject();
            ptLang = JsonParser.parseReader(new InputStreamReader(pt, StandardCharsets.UTF_8)).getAsJsonObject();
        }
        Set<String> enShopKeys = new TreeSet<>();
        enLang.keySet().stream().filter(k -> k.startsWith("harvestfestival.shop.")).forEach(enShopKeys::add);
        Set<String> ptShopKeys = new TreeSet<>();
        ptLang.keySet().stream().filter(k -> k.startsWith("harvestfestival.shop.")).forEach(ptShopKeys::add);
        assertEquals(enShopKeys, ptShopKeys, "Shop translation keys must match between en_us.json and pt_br.json");
    }

    @Test
    void adaptiveLayoutCoversResolutionAndScaleMatrixWithoutOverlap() {
        int[][] resolutions = {
                {854, 480},
                {1280, 720},
                {1366, 768},
                {1920, 1080}
        };
        int[] scales = {1, 2, 3, 4, 0}; // 0 = Auto

        for (int[] res : resolutions) {
            for (int requestedScale : scales) {
                int[] logical = logicalViewport(res[0], res[1], requestedScale);
                for (boolean hasTabs : new boolean[]{false, true}) {
                    String label = res[0] + "x" + res[1] + " scale=" + requestedScale
                            + " logical=" + logical[0] + "x" + logical[1] + " hasTabs=" + hasTabs;
                    assertValidLayout(logical[0], logical[1], hasTabs, label);
                }
            }
        }

        // Explicit boundary viewports around COMPACT_HEIGHT_THRESHOLD (248) and minimum supported size.
        for (int[] logical : new int[][]{{455, 256}, {427, 248}, {427, 249}, {320, 240}}) {
            for (boolean hasTabs : new boolean[]{false, true}) {
                assertValidLayout(logical[0], logical[1], hasTabs,
                        "edge logical=" + logical[0] + "x" + logical[1] + " hasTabs=" + hasTabs);
            }
        }

        assertEquals(4, NpcShopLayout.visibleRowsFor(240, true));
        assertEquals(4, NpcShopLayout.visibleRowsFor(248, true));
        assertEquals(5, NpcShopLayout.visibleRowsFor(249, true));
        assertEquals(5, NpcShopLayout.visibleRowsFor(256, true));
        assertEquals(5, NpcShopLayout.visibleRowsFor(270, true));
        assertEquals(5, NpcShopLayout.visibleRowsFor(240, false));
        assertEquals(5, NpcShopLayout.visibleRowsFor(248, false));
        assertEquals(6, NpcShopLayout.visibleRowsFor(249, false));
        assertEquals(6, NpcShopLayout.visibleRowsFor(256, false));
        assertEquals(6, NpcShopLayout.visibleRowsFor(270, false));
    }

    @Test
    void scrollingAndSelectionSupportVariableVisibleRows() {
        int offerCount = 12;
        for (int rows : new int[]{4, 5, 6}) {
            var model = new NpcShopModel();
            assertEquals(offerCount - rows, NpcShopModel.maxScrollOffset(offerCount, rows));
            model.syncOffers(offerCount, rows);
            assertEquals(0, model.scrollOffset());
            assertEquals(NpcShopModel.NO_SELECTION, model.selectedIndex());

            assertTrue(model.moveSelection(1, offerCount, rows));
            assertEquals(0, model.selectedIndex());
            for (int i = 0; i < rows; i++) {
                assertTrue(model.moveSelection(1, offerCount, rows));
            }
            assertEquals(rows, model.selectedIndex());
            assertEquals(1, model.scrollOffset());

            assertTrue(model.selectLast(offerCount, rows));
            assertEquals(offerCount - 1, model.selectedIndex());
            assertEquals(offerCount - rows, model.scrollOffset());

            assertTrue(model.pageScroll(-1, offerCount, rows));
            assertEquals(offerCount - 2 * rows, model.scrollOffset());

            assertTrue(model.selectFirst(offerCount, rows));
            assertEquals(0, model.selectedIndex());
            assertEquals(0, model.scrollOffset());

            ScrollbarMetrics top = NpcShopModel.computeScrollbar(80, 100, offerCount, rows, 0);
            ScrollbarMetrics bottom = NpcShopModel.computeScrollbar(80, 100, offerCount, rows, offerCount - rows);
            assertEquals(80, top.thumbY());
            assertEquals(80 + 100 - bottom.thumbHeight(), bottom.thumbY());
            assertEquals(0, NpcShopModel.scrollOffsetForThumbDrag(80, 100, offerCount, rows, -20));
            assertEquals(offerCount - rows, NpcShopModel.scrollOffsetForThumbDrag(80, 100, offerCount, rows, 500));
        }

        // Dynamic resize: 6 -> 4 -> 6 keeps selected index inside visible window.
        var model = new NpcShopModel();
        assertTrue(model.selectIndex(5, offerCount, 6));
        assertEquals(0, model.scrollOffset());
        model.syncOffers(offerCount, 4);
        assertEquals(5, model.selectedIndex());
        assertEquals(2, model.scrollOffset());
        model.syncOffers(offerCount, 6);
        assertEquals(5, model.selectedIndex());
        assertTrue(model.scrollOffset() <= 5 && 5 < model.scrollOffset() + 6);

        // Mode toggle and snapshot refresh honor explicit visibleRows.
        Identifier shopId = Identifier.parse("harvestfestival:miner");
        List<ShopOfferSnapshot> buyOffers = List.of(
                offer("o1", 10, -1), offer("o2", 10, -1), offer("o3", 10, -1),
                offer("o4", 10, -1), offer("o5", 10, -1), offer("o6", 10, -1));
        OpenShopPayload payload = new OpenShopPayload(
                1, shopId, "harvestfestival.shop.miner", 500L, true, false,
                buyOffers, List.of(),
                List.of(
                        new ShopSellEntrySnapshot("rule:a", Identifier.parse("minecraft:coal"), "item.minecraft.coal", 10L, 5, -1),
                        new ShopSellEntrySnapshot("rule:b", Identifier.parse("minecraft:iron_ingot"), "item.minecraft.iron_ingot", 40L, 5, -1),
                        new ShopSellEntrySnapshot("rule:c", Identifier.parse("minecraft:gold_ingot"), "item.minecraft.gold_ingot", 60L, 5, -1),
                        new ShopSellEntrySnapshot("rule:d", Identifier.parse("minecraft:quartz"), "item.minecraft.quartz", 20L, 5, -1),
                        new ShopSellEntrySnapshot("rule:e", Identifier.parse("minecraft:charcoal"), "item.minecraft.charcoal", 10L, 5, -1)));
        assertTrue(model.toggleMode(true, buyOffers.size(), NpcShopModel.sellRowCount(payload), 4));
        assertEquals(Mode.SELL, model.mode());
        assertEquals(0, model.scrollOffset());
        assertEquals(NpcShopModel.NO_SELECTION, model.selectedIndex());
        assertTrue(model.selectLast(5, 4));
        assertEquals(1, model.scrollOffset());
        assertFalse(model.onSnapshotRefreshed(payload, payload, 4));
        assertEquals(1, model.scrollOffset());
        assertTrue(model.setMode(Mode.BUY, buyOffers.size(), 4));
        assertEquals(Mode.BUY, model.mode());
        assertEquals(NpcShopModel.NO_SELECTION, model.selectedIndex());
    }

    @Test
    void noSelectionLifecycleAcrossOpenTabsScrollRefreshKeyboardAndClick() {
        var model = new NpcShopModel();
        assertEquals(NpcShopModel.NO_SELECTION, model.selectedIndex());
        assertFalse(model.hasSelection());
        assertFalse(model.clearSelection());

        // syncOffers keeps NO_SELECTION on both empty and populated lists.
        model.syncOffers(0, 6);
        assertEquals(NpcShopModel.NO_SELECTION, model.selectedIndex());
        model.syncOffers(10, 6);
        assertEquals(NpcShopModel.NO_SELECTION, model.selectedIndex());

        // Scrolling and page scrolling never force a selection when NO_SELECTION is active.
        assertTrue(model.scroll(2, 10, 6));
        assertEquals(2, model.scrollOffset());
        assertEquals(NpcShopModel.NO_SELECTION, model.selectedIndex());
        assertTrue(model.pageScroll(1, 10, 6));
        assertEquals(4, model.scrollOffset());
        assertEquals(NpcShopModel.NO_SELECTION, model.selectedIndex());
        assertTrue(model.scroll(-2, 10, 6));
        assertEquals(2, model.scrollOffset());
        assertEquals(NpcShopModel.NO_SELECTION, model.selectedIndex());

        // Keyboard down from NO_SELECTION selects first visible row (scrollOffset).
        assertTrue(model.moveSelection(1, 10, 6));
        assertTrue(model.hasSelection());
        assertEquals(2, model.selectedIndex());

        // Keyboard up from NO_SELECTION selects last visible row (scrollOffset + visibleRows - 1).
        var upModel = new NpcShopModel();
        assertTrue(upModel.scroll(2, 10, 6));
        assertEquals(NpcShopModel.NO_SELECTION, upModel.selectedIndex());
        assertTrue(upModel.moveSelection(-1, 10, 6));
        assertEquals(7, upModel.selectedIndex());

        // When offerCount < visibleRows, keyboard up selects offerCount - 1 and down selects 0.
        var shortModel = new NpcShopModel();
        assertTrue(shortModel.moveSelection(-1, 3, 6));
        assertEquals(2, shortModel.selectedIndex());
        assertTrue(shortModel.clearSelection());
        assertEquals(NpcShopModel.NO_SELECTION, shortModel.selectedIndex());
        assertTrue(shortModel.moveSelection(1, 3, 6));
        assertEquals(0, shortModel.selectedIndex());

        // Click (selectIndex), Home (selectFirst), End (selectLast), and clearSelection transitions.
        assertTrue(model.clearSelection());
        assertTrue(model.selectIndex(5, 10, 6));
        assertEquals(5, model.selectedIndex());
        assertTrue(model.clearSelection());
        assertTrue(model.selectFirst(10, 6));
        assertEquals(0, model.selectedIndex());
        assertTrue(model.clearSelection());
        assertTrue(model.selectLast(10, 6));
        assertEquals(9, model.selectedIndex());

        // Mode switches reset selection to NO_SELECTION.
        assertTrue(model.setMode(Mode.SELL, 5, 6));
        assertEquals(NpcShopModel.NO_SELECTION, model.selectedIndex());
        assertTrue(model.selectIndex(1, 5, 6));
        assertTrue(model.toggleMode(true, 10, 5, 6));
        assertEquals(Mode.BUY, model.mode());
        assertEquals(NpcShopModel.NO_SELECTION, model.selectedIndex());

        // Refresh preserves NO_SELECTION (normal & post-buy), clamps active selection, resets on empty/lost sell tab.
        Identifier shopId = Identifier.parse("harvestfestival:carpenter");
        List<ShopOfferSnapshot> fiveOffers = List.of(
                offer("a", 10, -1), offer("b", 10, -1), offer("c", 10, -1), offer("d", 10, -1), offer("e", 10, -1));
        List<ShopOfferSnapshot> twoOffers = List.of(offer("a", 10, -1), offer("b", 10, -1));
        ShopSellEntrySnapshot sellItem = new ShopSellEntrySnapshot(
                "rule:log", Identifier.parse("minecraft:oak_log"), "tag.item.minecraft.logs", 1L, 5, -1);

        OpenShopPayload sellPayload = new OpenShopPayload(
                1, shopId, "harvestfestival.shop.carpenter", 500L, true, false,
                fiveOffers, List.of(), List.of(sellItem));
        OpenShopPayload afterBuy = new OpenShopPayload(
                1, shopId, "harvestfestival.shop.carpenter", 490L, true, false,
                fiveOffers, List.of(), List.of(sellItem));
        OpenShopPayload shrunkPayload = new OpenShopPayload(
                1, shopId, "harvestfestival.shop.carpenter", 490L, true, false,
                twoOffers, List.of(), List.of(sellItem));
        OpenShopPayload emptyPayload = new OpenShopPayload(
                1, shopId, "harvestfestival.shop.carpenter", 490L, false, false,
                List.of(), List.of(), List.of());
        OpenShopPayload noSellTabPayload = new OpenShopPayload(
                1, shopId, "harvestfestival.shop.carpenter", 490L, false, false,
                fiveOffers, List.of(), List.of());

        assertEquals(NpcShopModel.NO_SELECTION, model.selectedIndex());
        assertFalse(model.onSnapshotRefreshed(sellPayload, sellPayload, 6));
        assertEquals(NpcShopModel.NO_SELECTION, model.selectedIndex());
        model.recordPurchaseAttempt("a", 1);
        assertTrue(model.onSnapshotRefreshed(sellPayload, afterBuy, 6));
        assertEquals(NpcShopModel.NO_SELECTION, model.selectedIndex());

        // Active selection clamps when list shrinks, and resets when list becomes empty.
        assertTrue(model.selectIndex(4, 5, 6));
        assertFalse(model.onSnapshotRefreshed(afterBuy, shrunkPayload, 6));
        assertEquals(1, model.selectedIndex());
        assertFalse(model.onSnapshotRefreshed(shrunkPayload, emptyPayload, 6));
        assertEquals(NpcShopModel.NO_SELECTION, model.selectedIndex());

        // Losing sell tab resets mode to BUY, scrollOffset to 0, and selectedIndex to NO_SELECTION.
        assertTrue(model.setMode(Mode.SELL, 1, 6));
        assertTrue(model.selectIndex(0, 1, 6));
        assertFalse(model.onSnapshotRefreshed(sellPayload, noSellTabPayload, 6));
        assertEquals(Mode.BUY, model.mode());
        assertEquals(0, model.scrollOffset());
        assertEquals(NpcShopModel.NO_SELECTION, model.selectedIndex());
    }

    private static void assertValidLayout(int screenW, int screenH, boolean hasTabs, String label) {
        NpcShopLayout l = NpcShopLayout.compute(screenW, screenH, hasTabs);
        boolean expectedCompact = screenH <= NpcShopLayout.COMPACT_HEIGHT_THRESHOLD;
        int expectedRows = hasTabs ? (expectedCompact ? 4 : 5) : (expectedCompact ? 5 : 6);
        assertEquals(expectedCompact, l.compact(), "compact flag mismatch for " + label);
        assertEquals(hasTabs, l.hasTabs(), "hasTabs mismatch for " + label);
        assertEquals(expectedRows, l.visibleRows(), "visibleRows mismatch for " + label);

        if (screenW >= 640 && screenH >= 360) {
            assertEquals(NpcShopLayout.MAX_PANEL_WIDTH, l.panelW(), "panel should not stretch for " + label);
            assertEquals((screenW - l.panelW()) / 2, l.panelX(), "panel should be horizontally centered for " + label);
        }

        // Panel + overhanging title plaque strictly inside viewport.
        assertTrue(l.panelX() >= 0 && l.panelX() + l.panelW() <= screenW, "panel X out of bounds for " + label);
        assertTrue(l.titlePlaqueY() >= 0, "title plaque clipped at top for " + label);
        assertTrue(l.panelBottom() <= screenH, "panel clipped at bottom for " + label);

        int plaqueW = l.titlePlaqueWidth(400);
        Rect titlePlaque = new Rect(l.titlePlaqueX(plaqueW), l.titlePlaqueY(), plaqueW, NpcShopLayout.TITLE_PLAQUE_HEIGHT);
        Rect portrait = new Rect(l.portraitX(), l.portraitY(), l.portraitW(), l.portraitH());
        Rect dialogue = new Rect(l.dialogueX(), l.dialogueY(), l.dialogueW(), l.dialogueH());
        Rect dialogueTail = new Rect(l.dialogueTailX(), l.dialogueTailY(),
                NpcShopLayout.DIALOGUE_TAIL_WIDTH, NpcShopLayout.DIALOGUE_TAIL_HEIGHT);
        Rect closeBtn = new Rect(l.closeX(), l.closeY(),
                NpcShopLayout.CLOSE_BUTTON_SIZE, NpcShopLayout.CLOSE_BUTTON_SIZE);
        Rect listBox = new Rect(l.listBoxX(), l.listBoxY(), l.listBoxW(), l.listBoxH());
        Rect rows = new Rect(l.rowsX(), l.rowsY(), l.rowWidth(), l.listInnerHeight());
        Rect scrollbar = new Rect(l.scrollX(), l.trackY(), NpcShopLayout.SCROLLBAR_WIDTH, l.trackHeight());
        Rect actionBtn = new Rect(l.actionX(), l.rowsY() + 3,
                NpcShopLayout.ACTION_BUTTON_WIDTH, NpcShopLayout.ACTION_BUTTON_HEIGHT);

        assertFalse(titlePlaque.intersects(portrait), "title plaque overlaps portrait for " + label);
        assertFalse(titlePlaque.intersects(dialogue), "title plaque overlaps dialogue for " + label);
        assertFalse(titlePlaque.intersects(closeBtn), "title plaque overlaps close button for " + label);
        assertFalse(portrait.intersects(dialogue), "portrait overlaps dialogue for " + label);
        assertFalse(portrait.intersects(dialogueTail), "portrait overlaps dialogue tail for " + label);
        assertFalse(portrait.intersects(listBox), "portrait overlaps listBox for " + label);
        assertFalse(dialogue.intersects(listBox), "dialogue overlaps listBox for " + label);
        assertFalse(rows.intersects(scrollbar), "rows overlap scrollbar for " + label);
        assertTrue(listBox.contains(rows), "rows escape listBox for " + label);
        assertTrue(listBox.contains(scrollbar), "scrollbar escapes listBox for " + label);
        assertTrue(rows.contains(actionBtn), "action button escapes rows for " + label);
        assertFalse(actionBtn.intersects(scrollbar), "action button overlaps scrollbar for " + label);
        assertTrue(l.dialogueW() >= 100, "dialogue too narrow for " + label);

        for (int testGoldTextW : new int[]{10, 80}) {
            int pillW = l.goldPillWidth(testGoldTextW);
            Rect goldPill = new Rect(l.goldPillX(pillW), l.goldPillY(), pillW, NpcShopLayout.GOLD_PILL_HEIGHT);
            assertFalse(goldPill.intersects(titlePlaque), "gold pill overlaps title plaque for " + label);
            assertFalse(goldPill.intersects(portrait), "gold pill overlaps portrait for " + label);
            assertFalse(goldPill.intersects(dialogue), "gold pill overlaps dialogue for " + label);
            assertFalse(goldPill.intersects(closeBtn), "gold pill overlaps close button for " + label);
            assertFalse(goldPill.intersects(listBox), "gold pill overlaps listBox for " + label);

            for (int testNameW : new int[]{18, 60, 140}) {
                int labelW = l.npcLabelWidth(testNameW, pillW);
                assertTrue(labelW >= NpcShopLayout.NPC_LABEL_MIN_RENDER_WIDTH,
                        "npc label too narrow (" + labelW + ") for goldW=" + testGoldTextW
                                + " nameW=" + testNameW + " in " + label);
                Rect npcLabel = new Rect(l.npcLabelX(), l.npcLabelY(), labelW, NpcShopLayout.NPC_LABEL_HEIGHT);
                assertTrue(npcLabel.x() >= l.panelX() && npcLabel.right() <= l.panelX() + l.panelW(),
                        "npc label escapes panel X for " + label);
                assertFalse(npcLabel.intersects(titlePlaque), "npc label overlaps title plaque for " + label);
                assertFalse(npcLabel.intersects(portrait), "npc label overlaps portrait for " + label);
                assertFalse(npcLabel.intersects(dialogue), "npc label overlaps dialogue for " + label);
                assertFalse(npcLabel.intersects(goldPill), "npc label overlaps gold pill for " + label);
                assertFalse(npcLabel.intersects(closeBtn), "npc label overlaps close button for " + label);
                assertFalse(npcLabel.intersects(listBox), "npc label overlaps listBox for " + label);
            }
        }

        NpcShopLayout.PortraitFraming adultFraming = l.portraitFraming(false);
        NpcShopLayout.PortraitFraming babyFraming = l.portraitFraming(true);
        assertTrue(adultFraming.size() >= 50 && adultFraming.offsetY() > 0.0F,
                "adult portrait framing invalid for " + label);
        assertTrue(babyFraming.size() >= 50 && babyFraming.offsetY() > 0.0F,
                "baby portrait framing invalid for " + label);

        if (hasTabs) {
            Rect buyTab = new Rect(l.tabsX(), l.tabsY(),
                    NpcShopLayout.TAB_BUTTON_WIDTH, NpcShopLayout.TAB_BUTTON_HEIGHT);
            Rect sellTab = new Rect(l.sellTabX(), l.tabsY(),
                    NpcShopLayout.TAB_BUTTON_WIDTH, NpcShopLayout.TAB_BUTTON_HEIGHT);
            assertFalse(buyTab.intersects(sellTab), "tabs overlap each other for " + label);
            assertFalse(buyTab.intersects(listBox), "buy tab overlaps listBox for " + label);
            assertFalse(sellTab.intersects(listBox), "sell tab overlaps listBox for " + label);
            assertTrue(buyTab.y() >= listBox.bottom(), "tabs must sit below listBox for " + label);
            assertTrue(buyTab.bottom() <= l.panelBottom() - 8, "tabs crowd bottom border for " + label);
            assertTrue(buyTab.x() >= l.panelX() + 12 && sellTab.right() <= l.panelX() + l.panelW() - 12,
                    "tabs escape horizontal panel margins for " + label);
        }
    }

    /** Exact MC 26.2 {@code Window.calculateScale(requestedScale, false)} + {@code ceil} viewport size. */
    private static int[] logicalViewport(int fbWidth, int fbHeight, int requestedScale) {
        int scale = 1;
        while (scale != requestedScale
                && scale < fbWidth
                && scale < fbHeight
                && fbWidth / (scale + 1) >= 320
                && fbHeight / (scale + 1) >= 240) {
            scale++;
        }
        int logicalW = (int) Math.ceil((double) fbWidth / scale);
        int logicalH = (int) Math.ceil((double) fbHeight / scale);
        return new int[]{logicalW, logicalH};
    }

    private record Rect(int x, int y, int w, int h) {
        int right() {
            return x + w;
        }

        int bottom() {
            return y + h;
        }

        boolean intersects(Rect other) {
            return x < other.right() && right() > other.x && y < other.bottom() && bottom() > other.y;
        }

        boolean contains(Rect inner) {
            return inner.x >= x && inner.y >= y && inner.right() <= right() && inner.bottom() <= bottom();
        }
    }

    @Test
    void greetingSelectionFallbackRefreshStabilityAndPayloadRoundTrip() {
        // Fallback safety for empty/null/blank greeting lists.
        assertEquals(NpcShopModel.DEFAULT_GREETING_KEY, NpcShopModel.pickGreeting(null, 0));
        assertEquals(NpcShopModel.DEFAULT_GREETING_KEY, NpcShopModel.pickGreeting(List.of(), 5));
        assertEquals(NpcShopModel.DEFAULT_GREETING_KEY, NpcShopModel.pickGreeting(List.of("", "   "), -3));

        // Deterministic modulo selection across positive, negative, and large rolls.
        List<String> keys = List.of("g1", " ", "g2", "g3");
        assertEquals("g1", NpcShopModel.pickGreeting(keys, 0));
        assertEquals("g2", NpcShopModel.pickGreeting(keys, 1));
        assertEquals("g3", NpcShopModel.pickGreeting(keys, 2));
        assertEquals("g1", NpcShopModel.pickGreeting(keys, 3));
        assertEquals("g3", NpcShopModel.pickGreeting(keys, -1));
        assertEquals("g2", NpcShopModel.pickGreeting(keys, 100));

        // Greeting remains stable across purchase, sale, demolition, tab switch, and rejection refreshes.
        var model = new NpcShopModel();
        Identifier shopId = Identifier.parse("harvestfestival:carpenter");
        ShopOfferSnapshot itemOffer = offer("oak_log", 10L, -1);
        ShopOfferSnapshot demoOffer = new ShopOfferSnapshot(
                "demolish_barn", ShopListing.BLUEPRINT_ITEM_ID, 1, 0L, -1,
                OfferKind.DEMOLISH, Optional.of(Identifier.parse("harvestfestival:barn")),
                "harvestfestival.structures.barn", "", List.of(), 2000L);
        ShopSellEntrySnapshot sellEntry = new ShopSellEntrySnapshot(
                "rule:sell_logs", Identifier.parse("minecraft:oak_log"), "tag.item.minecraft.logs", 1L, 10, -1);

        OpenShopPayload initial = new OpenShopPayload(
                1, shopId, "harvestfestival.shop.carpenter", 500L, true, false,
                List.of(itemOffer), List.of(demoOffer), List.of(sellEntry),
                "harvestfestival.npc.yulif.name", List.of("g1", "g2", "g3"));
        model.initGreeting(initial.greetingKeys(), 2);
        assertEquals("g3", model.activeGreetingKey());

        // Rejected refresh preserves greeting.
        model.recordPurchaseAttempt("oak_log", 1);
        assertFalse(model.onSnapshotRefreshed(initial, initial));
        assertEquals("g3", model.activeGreetingKey());
        assertNull(model.activeFeedback());

        // Confirmed buy triggers temporary feedback while preserving greeting.
        OpenShopPayload afterBuy = new OpenShopPayload(
                1, shopId, "harvestfestival.shop.carpenter", 490L, true, false,
                List.of(itemOffer), List.of(demoOffer), List.of(sellEntry),
                "harvestfestival.npc.yulif.name", List.of("g1", "g2", "g3"));
        model.recordPurchaseAttempt("oak_log", 1);
        assertTrue(model.onSnapshotRefreshed(initial, afterBuy));
        assertEquals("g3", model.activeGreetingKey());
        assertNotNull(model.activeFeedback());
        assertEquals(FeedbackKind.BUY, model.activeFeedback().kind());
        for (int i = 0; i < NpcShopModel.FEEDBACK_DURATION_TICKS; i++) {
            model.tickFeedback();
        }
        assertNull(model.activeFeedback());
        assertEquals("g3", model.activeGreetingKey());

        // Mode switch, sale, and demolition preserve greeting.
        assertTrue(model.setMode(Mode.SELL, NpcShopModel.sellRowCount(afterBuy)));
        OpenShopPayload afterSell = new OpenShopPayload(
                1, shopId, "harvestfestival.shop.carpenter", 495L, true, true,
                List.of(itemOffer), List.of(demoOffer),
                List.of(new ShopSellEntrySnapshot("rule:sell_logs", Identifier.parse("minecraft:oak_log"), "tag.item.minecraft.logs", 1L, 5, -1)),
                "harvestfestival.npc.yulif.name", List.of("g1", "g2", "g3"));
        model.recordSaleAttempt("rule:sell_logs", 5, 5L);
        assertTrue(model.onSnapshotRefreshed(afterBuy, afterSell));
        assertEquals("g3", model.activeGreetingKey());
        assertEquals(FeedbackKind.SELL, model.activeFeedback().kind());

        OpenShopPayload afterDemo = new OpenShopPayload(
                1, shopId, "harvestfestival.shop.carpenter", 2495L, true, true,
                List.of(itemOffer), List.of(), afterSell.sellEntries(),
                "harvestfestival.npc.yulif.name", List.of("g1", "g2", "g3"));
        model.recordDemolitionAttempt("demolish_barn", 2000L);
        assertTrue(model.onSnapshotRefreshed(afterSell, afterDemo));
        assertEquals("g3", model.activeGreetingKey());
        assertEquals(FeedbackKind.DEMOLISH, model.activeFeedback().kind());

        // OpenShopPayload STREAM_CODEC round-trips npcNameKey and greetingKeys, including empty backwards-compat overload.
        OpenShopPayload compat = new OpenShopPayload(
                2, Identifier.parse("harvestfestival:general"), "harvestfestival.shop.general", 100L, List.of(itemOffer));
        assertEquals("", compat.npcNameKey());
        assertEquals(List.of(), compat.greetingKeys());

        for (OpenShopPayload sample : List.of(initial, compat)) {
            ByteBuf buf = Unpooled.buffer();
            try {
                OpenShopPayload.STREAM_CODEC.encode(buf, sample);
                OpenShopPayload decoded = OpenShopPayload.STREAM_CODEC.decode(buf);
                assertEquals(sample, decoded);
                assertEquals(0, buf.readableBytes());
            } finally {
                buf.release();
            }
        }
    }

    @Test
    void allElevenShopsDefineReferenceGreetingsWithValidEnUsAndPtBrTranslations() throws Exception {
        ClassLoader cl = NpcShopModelTest.class.getClassLoader();
        Map<String, Integer> expectedCounts = new LinkedHashMap<>();
        expectedCounts.put("general", 3);
        expectedCounts.put("carpenter", 6);
        expectedCounts.put("miner", 3);
        expectedCounts.put("clockmaker", 3);
        expectedCounts.put("barn", 3);
        expectedCounts.put("poultry", 3);
        expectedCounts.put("cow_bargains", 3);
        expectedCounts.put("cow_dairy", 3);
        expectedCounts.put("sheep_sale", 3);
        expectedCounts.put("sheep_knitting", 3);
        expectedCounts.put("chicken_mfc", 3);

        Map<Identifier, Resource> resources = new LinkedHashMap<>();
        for (String shopFile : expectedCounts.keySet()) {
            try (var stream = cl.getResourceAsStream("data/harvestfestival/shops/" + shopFile + ".json")) {
                assertNotNull(stream, "Missing shop JSON: " + shopFile);
                byte[] bytes = stream.readAllBytes();
                resources.put(
                        Identifier.parse("harvestfestival:shops/" + shopFile + ".json"),
                        new Resource(null, () -> new ByteArrayInputStream(bytes)));
            }
        }
        var warnings = new ArrayList<String>();
        ShopRegistry.Table table = ShopRegistry.read(resources, warnings::add);
        assertTrue(warnings.isEmpty(), "Unexpected shop load warnings: " + warnings);
        assertEquals(11, table.byId().size());

        JsonObject enUs;
        JsonObject ptBr;
        try (var en = cl.getResourceAsStream("assets/harvestfestival/lang/en_us.json");
             var pt = cl.getResourceAsStream("assets/harvestfestival/lang/pt_br.json")) {
            assertNotNull(en);
            assertNotNull(pt);
            enUs = JsonParser.parseReader(new InputStreamReader(en, StandardCharsets.UTF_8)).getAsJsonObject();
            ptBr = JsonParser.parseReader(new InputStreamReader(pt, StandardCharsets.UTF_8)).getAsJsonObject();
        }

        List<String> legacyNames = List.of("Déborah", "Jéssica", "Jonas", "Mônica", "Rafael", "Gustavo", "Helena", "Clara");
        assertTrue(enUs.has(NpcShopModel.DEFAULT_GREETING_KEY) && !enUs.get(NpcShopModel.DEFAULT_GREETING_KEY).getAsString().isBlank());
        assertTrue(ptBr.has(NpcShopModel.DEFAULT_GREETING_KEY) && !ptBr.get(NpcShopModel.DEFAULT_GREETING_KEY).getAsString().isBlank());

        for (var entry : expectedCounts.entrySet()) {
            String shopFile = entry.getKey();
            int expectedCount = entry.getValue();
            ShopDefinition shop = table.byId().get(Identifier.parse("harvestfestival:" + shopFile));
            assertNotNull(shop, "Missing shop definition: " + shopFile);
            assertEquals(expectedCount, shop.greetings().size(), "Unexpected greetings count for " + shopFile);
            for (int i = 0; i < expectedCount; i++) {
                String expectedKey = shop.nameKey() + ".greeting" + (i + 1);
                String actualKey = shop.greetings().get(i);
                assertEquals(expectedKey, actualKey, "Unexpected greeting key in " + shopFile);
                assertTrue(enUs.has(actualKey) && !enUs.get(actualKey).getAsString().isBlank(),
                        "Missing/blank en_us greeting: " + actualKey);
                assertTrue(ptBr.has(actualKey) && !ptBr.get(actualKey).getAsString().isBlank(),
                        "Missing/blank pt_br greeting: " + actualKey);
                String ptText = ptBr.get(actualKey).getAsString();
                for (String legacy : legacyNames) {
                    assertFalse(ptText.contains(legacy), "Legacy NPC name " + legacy + " found in " + actualKey);
                }
            }

            // Round-trip ShopDefinition.CODEC preserving greetings.
            var encoded = ShopDefinition.CODEC.encodeStart(JsonOps.INSTANCE, shop).getOrThrow();
            ShopDefinition decoded = ShopDefinition.CODEC.parse(JsonOps.INSTANCE, encoded).getOrThrow();
            assertEquals(shop.greetings(), decoded.greetings(), "CODEC did not preserve greetings for " + shopFile);
        }
    }

    private static Path findProjectRoot() {
        Path dir = Path.of("").toAbsolutePath().normalize();
        while (dir != null) {
            if (Files.isDirectory(dir.resolve("src/main/resources/assets/harvestfestival"))) {
                return dir;
            }
            dir = dir.getParent();
        }
        fail("Could not locate project root from " + Path.of("").toAbsolutePath());
        return null;
    }
}
