package harvestfestival;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import harvestfestival.calendar.CalendarDate;
import harvestfestival.calendar.FestivalDefinition;
import harvestfestival.calendar.Season;
import harvestfestival.core.SizeableContract;
import harvestfestival.core.SizeableSize;
import harvestfestival.crops.CropDefinition;
import harvestfestival.crops.CropDefinitions;
import harvestfestival.crops.CropTestSupport;
import harvestfestival.crops.CropTooltipInfo;
import harvestfestival.crops.TreeDefinition;
import harvestfestival.crops.TreeDefinitions;
import harvestfestival.crops.TreeSeedItem;
import harvestfestival.shops.ShopDefinition;
import harvestfestival.shops.ShopHours;
import harvestfestival.shops.ShopListing;
import harvestfestival.shops.ShopOfferSnapshot;
import harvestfestival.shops.ShopOfferSnapshot.OfferKind;
import harvestfestival.shops.ShopRegistry;
import harvestfestival.shops.ShopTransactions;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.DayOfWeek;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class HolidayShopsTest {
    private static final List<String> REGULAR_SHOPS = List.of(
            "general", "carpenter", "miner", "clockmaker", "barn", "poultry"
    );
    private static final List<String> HOLIDAY_SHOPS = List.of(
            "cow_bargains", "cow_dairy", "sheep_sale", "sheep_knitting", "chicken_mfc"
    );
    private static final List<String> LEGACY_NAMES = List.of(
            "Déborah", "Jéssica", "Jonas", "Mônica", "Rafael", "Gustavo", "Helena", "Clara"
    );

    private static byte[] readResource(String path) throws Exception {
        try (InputStream stream = HolidayShopsTest.class.getResourceAsStream(path)) {
            assertNotNull(stream, "Missing classpath resource: " + path);
            return stream.readAllBytes();
        }
    }

    private static Resource resource(String json) {
        return new Resource(null, () -> new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8)));
    }

    private static ShopRegistry.Table loadAllRealShops() throws Exception {
        Map<Identifier, Resource> entries = new LinkedHashMap<>();
        List<String> all = new ArrayList<>(REGULAR_SHOPS);
        all.addAll(HOLIDAY_SHOPS);
        for (String name : all) {
            byte[] bytes = readResource("/data/harvestfestival/shops/" + name + ".json");
            entries.put(
                    Identifier.parse("harvestfestival:shops/" + name + ".json"),
                    new Resource(null, () -> new ByteArrayInputStream(bytes)));
        }
        var warnings = new ArrayList<String>();
        ShopRegistry.Table table = ShopRegistry.read(entries, warnings::add);
        assertTrue(warnings.isEmpty(), () -> "Unexpected shop load warnings: " + warnings);
        return table;
    }

    private static FestivalDefinition loadFestival(String name) throws Exception {
        String raw = new String(readResource("/data/harvestfestival/festivals/" + name + ".json"), StandardCharsets.UTF_8);
        return FestivalDefinition.CODEC.parse(JsonOps.INSTANCE, new Gson().fromJson(raw, JsonObject.class)).getOrThrow();
    }

    @Test
    void loadsAllElevenRealShopsWithValidReferencesAndTranslations() throws Exception {
        CropTestSupport.bindItems();
        ShopRegistry.Table table = loadAllRealShops();
        assertEquals(11, table.byId().size());
        assertEquals(6, table.byNpc().size());
        assertEquals(5, table.holidayByNpc().size());

        JsonObject enUs = new Gson().fromJson(
                new String(readResource("/assets/harvestfestival/lang/en_us.json"), StandardCharsets.UTF_8),
                JsonObject.class);
        JsonObject ptBr = new Gson().fromJson(
                new String(readResource("/assets/harvestfestival/lang/pt_br.json"), StandardCharsets.UTF_8),
                JsonObject.class);

        for (String name : HOLIDAY_SHOPS) {
            ShopDefinition shop = table.byId().get(Identifier.parse("harvestfestival:" + name));
            assertNotNull(shop, "Missing holiday shop: " + name);
            assertTrue(shop.isHolidayShop(), "Expected holiday shop flag on " + name);
            assertTrue(shop.festival().isPresent());
            // Referenced NPC and festival JSONs must exist.
            readResource("/data/harvestfestival/npcs/harvestfestival/" + shop.npcId().getPath() + ".json");
            readResource("/data/harvestfestival/festivals/" + shop.festival().get().getPath() + ".json");
            assertValidTranslationPair(enUs, ptBr, shop.nameKey());

            for (ShopListing listing : shop.listings()) {
                Item item = BuiltInRegistries.ITEM.getOptional(listing.item()).orElse(Items.AIR);
                assertNotEquals(Items.AIR, item, "Unregistered item " + listing.item() + " in " + name + "/" + listing.id());
                if (!listing.displayNameKey().isEmpty()) {
                    assertValidTranslationPair(enUs, ptBr, listing.displayNameKey());
                }
            }
        }

        // Verify expected listing counts and key items
        ShopDefinition cowBargains = table.byId().get(Identifier.parse("harvestfestival:cow_bargains"));
        assertEquals(8, cowBargains.listings().size());
        assertEquals(16, cowBargains.findListing("treat_cow").orElseThrow().count());
        assertEquals(100L, cowBargains.findListing("treat_cow").orElseThrow().cost());

        ShopDefinition cowDairy = table.byId().get(Identifier.parse("harvestfestival:cow_dairy"));
        assertEquals(8, cowDairy.listings().size());
        assertEquals(Optional.of(SizeableSize.SMALL), cowDairy.findListing("milk_small").orElseThrow().sizeableSize());
        assertEquals(Optional.of(SizeableSize.MEDIUM), cowDairy.findListing("milk_medium").orElseThrow().sizeableSize());
        assertEquals(Optional.of(SizeableSize.LARGE), cowDairy.findListing("milk_large").orElseThrow().sizeableSize());

        ShopDefinition sheepSale = table.byId().get(Identifier.parse("harvestfestival:sheep_sale"));
        assertEquals(8, sheepSale.listings().size());
        assertEquals(16, sheepSale.findListing("treat_sheep").orElseThrow().count());

        ShopDefinition sheepKnitting = table.byId().get(Identifier.parse("harvestfestival:sheep_knitting"));
        assertEquals(7, sheepKnitting.listings().size());
        for (String piece : List.of("wooly_hat", "wooly_coat", "wooly_pants", "wooly_boots")) {
            ShopListing listing = sheepKnitting.findListing(piece).orElseThrow();
            assertEquals(Optional.of(0xFFFFFF), listing.dyeColor(), piece + " should be dyed white");
            assertEquals(Optional.of(1), listing.stock(), piece + " should have stock 1");
            assertEquals("item.harvestfestival." + piece, listing.displayNameKey());
            Item item = BuiltInRegistries.ITEM.getOptional(listing.item()).orElseThrow();
            item.builtInRegistryHolder().bindComponents(
                    DataComponentMap.builder().set(DataComponents.MAX_STACK_SIZE, 1).build());
            ItemStack stack = listing.createItemStack(item, 1);
            DyedItemColor dyed = stack.get(DataComponents.DYED_COLOR);
            assertNotNull(dyed, piece + " stack missing DYED_COLOR");
            assertEquals(0xFFFFFF, dyed.rgb());
            assertNotNull(stack.get(DataComponents.CUSTOM_NAME), piece + " stack missing CUSTOM_NAME");
            assertInstanceOf(TranslatableContents.class, stack.get(DataComponents.CUSTOM_NAME).getContents());
        }

        ShopDefinition chickenMfc = table.byId().get(Identifier.parse("harvestfestival:chicken_mfc"));
        assertEquals(7, chickenMfc.listings().size());
        assertEquals(Optional.of(SizeableSize.SMALL), chickenMfc.findListing("egg_small").orElseThrow().sizeableSize());
        assertEquals(Optional.of(SizeableSize.MEDIUM), chickenMfc.findListing("egg_medium").orElseThrow().sizeableSize());
        assertEquals(Identifier.parse("minecraft:apple"), chickenMfc.findListing("apple").orElseThrow().item());
        Item eggItem = BuiltInRegistries.ITEM.getOptional(Identifier.parse("harvestfestival:egg")).orElseThrow();
        ItemStack mediumEgg = chickenMfc.findListing("egg_medium").orElseThrow().createItemStack(eggItem, 1);
        assertEquals(SizeableSize.MEDIUM, SizeableContract.getSize(mediumEgg));
    }

    @Test
    void routesNpcToMatchingHolidayShopAndFallsBackToRegularShop() throws Exception {
        ShopRegistry.Table table = loadAllRealShops();
        FestivalDefinition cow = loadFestival("cow");
        FestivalDefinition sheep = loadFestival("sheep");
        FestivalDefinition chicken = loadFestival("chicken");

        Identifier jim = Identifier.parse("harvestfestival:jim");
        Identifier liara = Identifier.parse("harvestfestival:liara");
        Identifier candice = Identifier.parse("harvestfestival:candice");
        Identifier katlin = Identifier.parse("harvestfestival:katlin");

        // Jim: regular barn normally or during chicken, Cheap Cow during cow
        assertEquals(Identifier.parse("harvestfestival:barn"),
                ShopRegistry.findForNpc(table, jim, Optional.empty()).orElseThrow().id());
        assertEquals(Identifier.parse("harvestfestival:barn"),
                ShopRegistry.findForNpc(table, jim, Optional.of(chicken)).orElseThrow().id());
        assertEquals(Identifier.parse("harvestfestival:cow_bargains"),
                ShopRegistry.findForNpc(table, jim, Optional.of(cow)).orElseThrow().id());

        // Liara: no shop normally or during sheep; Dairy Queen on cow; MFC on chicken
        assertTrue(ShopRegistry.findForNpc(table, liara, Optional.empty()).isEmpty());
        assertTrue(ShopRegistry.findForNpc(table, liara, Optional.of(sheep)).isEmpty());
        assertEquals(Identifier.parse("harvestfestival:cow_dairy"),
                ShopRegistry.findForNpc(table, liara, Optional.of(cow)).orElseThrow().id());
        assertEquals(Identifier.parse("harvestfestival:chicken_mfc"),
                ShopRegistry.findForNpc(table, liara, Optional.of(chicken)).orElseThrow().id());

        // Candice & Katlin: only during sheep festival
        assertTrue(ShopRegistry.findForNpc(table, candice, Optional.empty()).isEmpty());
        assertTrue(ShopRegistry.findForNpc(table, candice, Optional.of(cow)).isEmpty());
        assertEquals(Identifier.parse("harvestfestival:sheep_sale"),
                ShopRegistry.findForNpc(table, candice, Optional.of(sheep)).orElseThrow().id());

        assertTrue(ShopRegistry.findForNpc(table, katlin, Optional.empty()).isEmpty());
        assertTrue(ShopRegistry.findForNpc(table, katlin, Optional.of(chicken)).isEmpty());
        assertEquals(Identifier.parse("harvestfestival:sheep_knitting"),
                ShopRegistry.findForNpc(table, katlin, Optional.of(sheep)).orElseThrow().id());
    }

    @Test
    void enforcesFestivalOpeningHoursAndKeepsRegularShopsClosedOnHolidays() throws Exception {
        ShopRegistry.Table table = loadAllRealShops();
        FestivalDefinition cow = loadFestival("cow");
        FestivalDefinition sheep = loadFestival("sheep");
        FestivalDefinition chicken = loadFestival("chicken");
        assertFalse(chicken.shopsOpen(), "Chicken festival should close regular shops");

        ShopDefinition cowBargains = table.byId().get(Identifier.parse("harvestfestival:cow_bargains"));
        ShopDefinition barn = table.byId().get(Identifier.parse("harvestfestival:barn"));
        Identifier meetJim = Identifier.parse("harvestfestival:meet_jim");

        for (int day = 1; day <= 7; day++) {
            CalendarDate date = new CalendarDate(day - 1L);
            // Holiday shop closed without matching festival
            assertFalse(ShopRegistry.isOpen(cowBargains, date, 10000L, id -> false, Optional.empty()));
            assertFalse(ShopRegistry.isOpen(cowBargains, date, 10000L, id -> false, Optional.of(sheep)));
            // Holiday shop open 6000..18000 on matching festival even if shopsOpen == false
            assertTrue(ShopRegistry.isOpen(cowBargains, date, 6000L, id -> false, Optional.of(cow)));
            assertTrue(ShopRegistry.isOpen(cowBargains, date, 18000L, id -> false, Optional.of(cow)));
            assertFalse(ShopRegistry.isOpen(cowBargains, date, 5999L, id -> false, Optional.of(cow)));
            assertFalse(ShopRegistry.isOpen(cowBargains, date, 18001L, id -> false, Optional.of(cow)));
        }

        // Purchase validation agrees with isOpen
        CalendarDate monday = new CalendarDate(0L);
        ShopListing treatCow = cowBargains.findListing("treat_cow").orElseThrow();
        assertEquals(ShopTransactions.RejectionReason.SHOP_CLOSED,
                ShopTransactions.validatePurchase(cowBargains, treatCow, monday, 10000L, 0, 5000L, 1,
                        id -> false, false, Optional.empty()).reason());
        assertEquals(ShopTransactions.RejectionReason.OK,
                ShopTransactions.validatePurchase(cowBargains, treatCow, monday, 10000L, 0, 5000L, 1,
                        id -> false, false, Optional.of(cow)).reason());

        // Regular shop (barn) stays closed during festivals with shopsOpen == false
        assertTrue(ShopRegistry.isOpen(barn, monday, 12000L, meetJim::equals, Optional.empty()));
        assertFalse(ShopRegistry.isOpen(barn, monday, 12000L, meetJim::equals, Optional.of(chicken)));
    }

    @Test
    void rejectsDuplicateNpcFestivalPairAndInvalidDyeColor() {
        String first = """
                {
                  "id": "harvestfestival:fest_a",
                  "npc": "harvestfestival:liara",
                  "festival": "harvestfestival:cow",
                  "hours": [{ "weekday": "monday", "open": 6000, "close": 18000 }],
                  "listings": [{ "id": "x", "item": "minecraft:milk_bucket", "cost": 100 }]
                }
                """;
        String duplicatePair = """
                {
                  "id": "harvestfestival:fest_b",
                  "npc": "harvestfestival:liara",
                  "festival": "harvestfestival:cow",
                  "hours": [{ "weekday": "monday", "open": 6000, "close": 18000 }],
                  "listings": [{ "id": "y", "item": "minecraft:cake", "cost": 200 }]
                }
                """;
        String otherFestivalSameNpc = """
                {
                  "id": "harvestfestival:fest_c",
                  "npc": "harvestfestival:liara",
                  "festival": "harvestfestival:chicken",
                  "hours": [{ "weekday": "monday", "open": 6000, "close": 18000 }],
                  "listings": [{ "id": "z", "item": "minecraft:cooked_chicken", "cost": 250 }]
                }
                """;
        String badDye = """
                {
                  "id": "harvestfestival:bad_dye",
                  "npc": "harvestfestival:katlin",
                  "festival": "harvestfestival:sheep",
                  "hours": [{ "weekday": "monday", "open": 6000, "close": 18000 }],
                  "listings": [{ "id": "h", "item": "minecraft:leather_helmet", "cost": 100, "dye_color": 16777216 }]
                }
                """;

        Map<Identifier, Resource> resources = new LinkedHashMap<>();
        resources.put(Identifier.parse("harvestfestival:shops/01_a.json"), resource(first));
        resources.put(Identifier.parse("harvestfestival:shops/02_b.json"), resource(duplicatePair));
        resources.put(Identifier.parse("harvestfestival:shops/03_c.json"), resource(otherFestivalSameNpc));
        resources.put(Identifier.parse("harvestfestival:shops/04_bad.json"), resource(badDye));

        var warnings = new ArrayList<String>();
        ShopRegistry.Table table = ShopRegistry.read(resources, warnings::add);
        assertEquals(2, table.byId().size());
        assertEquals(0, table.byNpc().size());
        assertEquals(2, table.holidayByNpc().size());
        assertEquals(2, warnings.size());
    }

    @Test
    void codecsRoundTripFestivalDyeColorAndSizeableFields() {
        ShopDefinition original = new ShopDefinition(
                Identifier.parse("harvestfestival:test_holiday"),
                Identifier.parse("harvestfestival:katlin"),
                "harvestfestival.shop.knitting",
                new ShopHours(List.of(new ShopHours.OpeningWindow(DayOfWeek.MONDAY, 6000, 18000))),
                List.of(new ShopListing(
                        "wooly_hat",
                        Identifier.parse("minecraft:leather_helmet"),
                        1,
                        500L,
                        List.of(),
                        Optional.of(1),
                        Optional.empty(),
                        false,
                        List.of(),
                        List.of(),
                        Optional.empty(),
                        List.of(),
                        Optional.empty(),
                        0L,
                        ShopListing.DateGate.NONE,
                        new ShopListing.Presentation(
                                Optional.empty(),
                                "item.harvestfestival.wooly_hat",
                                "",
                                Optional.of(0xFFFFFF),
                                Optional.of(SizeableSize.LARGE)))),
                false,
                List.of(),
                Optional.empty(),
                Optional.of(Identifier.parse("harvestfestival:sheep")));

        var encoded = ShopDefinition.CODEC.encodeStart(JsonOps.INSTANCE, original).getOrThrow();
        ShopDefinition decoded = ShopDefinition.CODEC.parse(JsonOps.INSTANCE, encoded).getOrThrow();
        assertEquals(original.festival(), decoded.festival());
        assertEquals(Optional.of(0xFFFFFF), decoded.listings().get(0).dyeColor());
        assertEquals(Optional.of(SizeableSize.LARGE), decoded.listings().get(0).sizeableSize());

        ShopOfferSnapshot offer = new ShopOfferSnapshot(
                "wooly_hat",
                Identifier.parse("minecraft:leather_helmet"),
                1,
                500L,
                1,
                OfferKind.ITEM,
                Optional.empty(),
                "item.harvestfestival.wooly_hat",
                "",
                List.of(),
                0L,
                Optional.of(0xFFFFFF),
                Optional.of(SizeableSize.MEDIUM),
                0);
        ShopOfferSnapshot seedOffer = new ShopOfferSnapshot(
                "turnip_seeds",
                Identifier.parse("harvestfestival:turnip_seeds"),
                1,
                300L,
                -1,
                OfferKind.ITEM,
                Optional.empty(),
                "",
                "",
                List.of(),
                0L,
                Optional.empty(),
                Optional.empty(),
                4);
        ShopOfferSnapshot treeOffer = new ShopOfferSnapshot(
                "peach_seeds",
                Identifier.parse("harvestfestival:peach_seeds"),
                1,
                3000L,
                -1,
                OfferKind.ITEM,
                Optional.empty(),
                "",
                "",
                List.of(),
                0L,
                Optional.empty(),
                Optional.empty(),
                35);
        ByteBuf buf = Unpooled.buffer();
        try {
            for (ShopOfferSnapshot sample : List.of(offer, seedOffer, treeOffer)) {
                ShopOfferSnapshot.STREAM_CODEC.encode(buf, sample);
                ShopOfferSnapshot roundTripped = ShopOfferSnapshot.STREAM_CODEC.decode(buf);
                assertEquals(sample, roundTripped);
                assertEquals(0, buf.readableBytes());
            }
        } finally {
            buf.release();
        }
    }

    @Test
    void generalShopResolvesGrowthDaysForAllCropsTreesAndNonSeeds(@TempDir Path tempDir) throws Exception {
        try (var support = new CropTestSupport(tempDir)) {
            Items.SUGAR.builtInRegistryHolder().bindComponents(
                    DataComponentMap.builder().set(DataComponents.MAX_STACK_SIZE, 64).build());
            ShopTransactions.setSeedGrowthDaysProvider(CropTooltipInfo::resolveSeedGrowthDays);
            try {
                ShopDefinition general = loadAllRealShops().byId().get(Identifier.parse("harvestfestival:general"));
                assertNotNull(general);
                assertEquals(31, general.listings().size());

                int cropSeeds = 0;
                int treeSeeds = 0;
                int nonSeeds = 0;

                for (ShopListing listing : general.listings()) {
                    Item item = BuiltInRegistries.ITEM.getOptional(listing.item()).orElse(Items.AIR);
                    assertNotEquals(Items.AIR, item, "Unregistered item in general.json: " + listing.item());
                    ItemStack stack = listing.createItemStack(item, 1);
                    int resolved = ShopTransactions.resolveGrowthDays(stack);

                    if (item instanceof TreeSeedItem treeSeed) {
                        treeSeeds++;
                        TreeDefinition def = TreeDefinitions.INSTANCE.get(treeSeed.species());
                        assertNotNull(def, "Missing tree definition for " + treeSeed.species());
                        int expected = Math.max(1, def.maturity() - 1);
                        assertEquals(expected, resolved, "Growth days mismatch for tree seed " + listing.id());
                    } else {
                        CropDefinition cropDef = CropDefinitions.INSTANCE.forSeed(stack);
                        if (cropDef != null) {
                            cropSeeds++;
                            int expected = CropTooltipInfo.fromDefinition(cropDef).growthDays();
                            assertTrue(expected > 0);
                            assertEquals(expected, resolved, "Growth days mismatch for crop seed " + listing.id());
                        } else {
                            nonSeeds++;
                            assertEquals(0, resolved, "Non-seed item must resolve to 0 growth days: " + listing.id());
                        }
                    }
                }

                assertEquals(19, cropSeeds, "Expected 19 HF crop seeds in general.json");
                assertEquals(5, treeSeeds, "Expected 5 fruit tree seeds in general.json");
                assertEquals(7, nonSeeds, "Expected 7 non-seed items in general.json");

                // Spot-check canonical values from JSON data.
                assertEquals(4, ShopTransactions.resolveGrowthDays(new ItemStack(
                        BuiltInRegistries.ITEM.getOptional(Identifier.parse("harvestfestival:turnip_seeds")).orElseThrow())));
                assertEquals(27, ShopTransactions.resolveGrowthDays(new ItemStack(
                        BuiltInRegistries.ITEM.getOptional(Identifier.parse("harvestfestival:wheat_seeds")).orElseThrow())));
                assertEquals(10, ShopTransactions.resolveGrowthDays(new ItemStack(
                        BuiltInRegistries.ITEM.getOptional(Identifier.parse("harvestfestival:grass_seeds")).orElseThrow())));
                assertEquals(20, ShopTransactions.resolveGrowthDays(new ItemStack(
                        BuiltInRegistries.ITEM.getOptional(Identifier.parse("harvestfestival:pineapple_seeds")).orElseThrow())));
                assertEquals(54, ShopTransactions.resolveGrowthDays(new ItemStack(
                        BuiltInRegistries.ITEM.getOptional(Identifier.parse("harvestfestival:banana_seeds")).orElseThrow())));
                assertEquals(48, ShopTransactions.resolveGrowthDays(new ItemStack(
                        BuiltInRegistries.ITEM.getOptional(Identifier.parse("harvestfestival:orange_seeds")).orElseThrow())));
                assertEquals(35, ShopTransactions.resolveGrowthDays(new ItemStack(
                        BuiltInRegistries.ITEM.getOptional(Identifier.parse("harvestfestival:peach_seeds")).orElseThrow())));
                assertEquals(35, ShopTransactions.resolveGrowthDays(new ItemStack(
                        BuiltInRegistries.ITEM.getOptional(Identifier.parse("harvestfestival:apple_seeds")).orElseThrow())));
                assertEquals(48, ShopTransactions.resolveGrowthDays(new ItemStack(
                        BuiltInRegistries.ITEM.getOptional(Identifier.parse("harvestfestival:grape_seeds")).orElseThrow())));

                // Null and empty stack fallbacks.
                assertEquals(0, ShopTransactions.resolveGrowthDays(null));
                assertEquals(0, ShopTransactions.resolveGrowthDays(ItemStack.EMPTY));
            } finally {
                ShopTransactions.setSeedGrowthDaysProvider(null);
            }

            // Clearing the provider restores safe 0 fallback.
            ItemStack turnipSeeds = new ItemStack(
                    BuiltInRegistries.ITEM.getOptional(Identifier.parse("harvestfestival:turnip_seeds")).orElseThrow());
            assertEquals(0, ShopTransactions.resolveGrowthDays(turnipSeeds));
        }
    }

    private static void assertValidTranslationPair(JsonObject enUs, JsonObject ptBr, String key) {
        assertTrue(enUs.has(key), "Missing en_us key: " + key);
        assertTrue(ptBr.has(key), "Missing pt_br key: " + key);
        assertFalse(enUs.get(key).getAsString().isBlank(), "Blank en_us key: " + key);
        String pt = ptBr.get(key).getAsString();
        assertFalse(pt.isBlank(), "Blank pt_br key: " + key);
        for (String legacy : LEGACY_NAMES) {
            assertFalse(pt.contains(legacy), "Legacy NPC name " + legacy + " found in " + key);
        }
    }
}
