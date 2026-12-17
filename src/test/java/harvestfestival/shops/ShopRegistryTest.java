package harvestfestival.shops;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import harvestfestival.calendar.Season;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.DayOfWeek;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ShopRegistryTest {
    private static final List<String> SHOP_FILES = List.of(
            "general", "carpenter", "miner", "clockmaker", "barn", "poultry"
    );

    private static byte[] readClasspathResource(String path) throws Exception {
        try (InputStream stream = ShopRegistryTest.class.getResourceAsStream(path)) {
            assertNotNull(stream, "Missing classpath resource: " + path);
            return stream.readAllBytes();
        }
    }

    @Test
    void loadsAllSixRealShopsWithExpectedHoursPricesSeasonsAndTranslations() throws Exception {
        Map<Identifier, Resource> entries = new LinkedHashMap<>();
        for (String name : SHOP_FILES) {
            byte[] bytes = readClasspathResource("/data/harvestfestival/shops/" + name + ".json");
            entries.put(
                    Identifier.parse("harvestfestival:shops/" + name + ".json"),
                    new Resource(null, () -> new ByteArrayInputStream(bytes)));
        }

        var warnings = new ArrayList<String>();
        ShopRegistry.Table table = ShopRegistry.read(entries, warnings::add);
        assertTrue(warnings.isEmpty(), () -> "Unexpected shop load warnings: " + warnings);
        assertEquals(6, table.byId().size());
        assertEquals(6, table.byNpc().size());

        JsonObject enUs = new Gson().fromJson(
                new String(readClasspathResource("/assets/harvestfestival/lang/en_us.json"), StandardCharsets.UTF_8),
                JsonObject.class);
        JsonObject ptBr = new Gson().fromJson(
                new String(readClasspathResource("/assets/harvestfestival/lang/pt_br.json"), StandardCharsets.UTF_8),
                JsonObject.class);

        for (ShopDefinition shop : table.byId().values()) {
            assertTrue(enUs.has(shop.nameKey()), "Missing en_us shop name: " + shop.nameKey());
            assertTrue(ptBr.has(shop.nameKey()), "Missing pt_br shop name: " + shop.nameKey());
            readClasspathResource("/data/harvestfestival/npcs/harvestfestival/" + shop.npcId().getPath() + ".json");
        }

        ShopDefinition general = table.byId().get(Identifier.parse("harvestfestival:general"));
        assertNotNull(general);
        assertEquals(Identifier.parse("harvestfestival:jenni"), general.npcId());
        assertEquals(29, general.listings().size());
        assertTrue(general.hours().isOpen(DayOfWeek.MONDAY, 9000));
        assertTrue(general.hours().isOpen(DayOfWeek.TUESDAY, 17000));
        assertFalse(general.hours().isOpen(DayOfWeek.WEDNESDAY, 12000));
        Identifier openWednesdays = Identifier.parse("harvestfestival:open_wednesdays");
        assertTrue(general.hours().isOpen(DayOfWeek.WEDNESDAY, 9000, openWednesdays::equals));
        assertTrue(general.hours().isOpen(DayOfWeek.WEDNESDAY, 17000, openWednesdays::equals));
        assertFalse(general.hours().isOpen(DayOfWeek.WEDNESDAY, 17001, openWednesdays::equals));
        assertFalse(general.hours().isOpen(DayOfWeek.SUNDAY, 12000));
        assertTrue(general.hours().isOpen(DayOfWeek.SATURDAY, 11000));
        assertFalse(general.hours().isOpen(DayOfWeek.SATURDAY, 16000));
        assertEquals(300L, general.findListing("turnip_seeds").orElseThrow().cost());
        assertEquals(List.of(Season.SPRING), general.findListing("turnip_seeds").orElseThrow().seasons());
        assertEquals(3000L, general.findListing("peach_seeds").orElseThrow().cost());
        assertEquals(List.of(Season.SUMMER), general.findListing("peach_seeds").orElseThrow().seasons());
        for (String treeSeedId : List.of("banana_seeds", "orange_seeds", "peach_seeds", "apple_seeds", "grape_seeds")) {
            assertEquals(
                    List.of(Identifier.parse("harvestfestival:trees")),
                    general.findListing(treeSeedId).orElseThrow().notes(),
                    "Missing trees note reward on " + treeSeedId);
        }
        assertEquals(1500L, general.findListing("apple_seeds").orElseThrow().cost());
        assertEquals(List.of(Season.AUTUMN), general.findListing("apple_seeds").orElseThrow().seasons());
        assertEquals(1, general.findListing("hoe").orElseThrow().stock().orElseThrow());
        assertEquals(750L, general.findListing("watering_can").orElseThrow().cost());
        assertEquals(25L, general.findListing("sugar").orElseThrow().cost());
        assertTrue(general.findListing("tutorial_turnip_seeds").isEmpty());
        ShopListing blueFeather = general.findListing("blue_feather").orElseThrow();
        assertEquals(Identifier.parse("harvestfestival:blue_feather"), blueFeather.item());
        assertEquals(1000L, blueFeather.cost());
        assertEquals(java.util.Optional.of(1), blueFeather.stock());
        assertTrue(blueFeather.seasons().isEmpty());
        assertTrue(blueFeather.requiresMarriageEligible());
        assertFalse(blueFeather.isUnlocked(q -> false, false));
        assertTrue(blueFeather.isUnlocked(q -> false, true));

        ShopDefinition carpenter = table.byId().get(Identifier.parse("harvestfestival:carpenter"));
        assertEquals(Identifier.parse("harvestfestival:yulif"), carpenter.npcId());
        assertTrue(carpenter.hours().isOpen(DayOfWeek.SUNDAY, 9000));
        assertTrue(carpenter.hours().isOpen(DayOfWeek.FRIDAY, 17500));
        assertFalse(carpenter.hours().isOpen(DayOfWeek.SATURDAY, 12000));
        assertEquals(5, carpenter.listings().size());
        ShopListing shippingBox = carpenter.findListing("shipping_box").orElseThrow();
        assertEquals(80L, shippingBox.cost());
        assertEquals(List.of(Identifier.parse("harvestfestival:shipping")), shippingBox.notes());
        Identifier sellSprinkler = Identifier.parse("harvestfestival:sell_sprinkler");
        ShopListing ironSprinkler = carpenter.findListing("iron_sprinkler").orElseThrow();
        assertEquals(java.util.Optional.of(sellSprinkler), ironSprinkler.requiresQuest());
        assertFalse(ironSprinkler.isUnlocked(q -> false));
        assertTrue(ironSprinkler.isUnlocked(sellSprinkler::equals));

        ShopDefinition miner = table.byId().get(Identifier.parse("harvestfestival:miner"));
        assertEquals(Identifier.parse("harvestfestival:brandon"), miner.npcId());
        assertTrue(miner.hours().isOpen(DayOfWeek.SATURDAY, 11000));
        assertFalse(miner.hours().isOpen(DayOfWeek.SUNDAY, 12000));
        assertEquals(160, miner.findListing("torch").orElseThrow().stock().orElseThrow());

        ShopDefinition clockmaker = table.byId().get(Identifier.parse("harvestfestival:clockmaker"));
        assertEquals(Identifier.parse("harvestfestival:tiberius"), clockmaker.npcId());
        assertTrue(clockmaker.hours().isOpen(DayOfWeek.FRIDAY, 15000));
        assertFalse(clockmaker.hours().isOpen(DayOfWeek.SATURDAY, 10000));
        assertEquals(500L, clockmaker.findListing("clock").orElseThrow().cost());

        ShopDefinition barn = table.byId().get(Identifier.parse("harvestfestival:barn"));
        assertEquals(Identifier.parse("harvestfestival:jim"), barn.npcId());
        assertTrue(barn.hours().isOpen(DayOfWeek.MONDAY, 10000));
        assertFalse(barn.hours().isOpen(DayOfWeek.SUNDAY, 12000));
        assertEquals(1, barn.findListing("shears").orElseThrow().stock().orElseThrow());

        ShopDefinition poultry = table.byId().get(Identifier.parse("harvestfestival:poultry"));
        assertEquals(Identifier.parse("harvestfestival:ashlee"), poultry.npcId());
        assertTrue(poultry.hours().isOpen(DayOfWeek.MONDAY, 6000));
        assertTrue(poultry.hours().isOpen(DayOfWeek.SATURDAY, 12000));
        assertFalse(poultry.hours().isOpen(DayOfWeek.SUNDAY, 8000));
    }

    @Test
    void rejectsInvalidAndDuplicateShopsWithoutDiscardingValidSiblings() {
        String validJson = """
                {
                  "id": "harvestfestival:alpha",
                  "npc": "harvestfestival:jenni",
                  "hours": [{ "weekday": "monday", "open": 9000, "close": 17000 }],
                  "listings": [{ "id": "turnip", "item": "harvestfestival:turnip_seeds", "cost": 300 }]
                }
                """;
        String duplicateNpcJson = """
                {
                  "id": "harvestfestival:beta",
                  "npc": "harvestfestival:jenni",
                  "hours": [{ "weekday": "monday", "open": 9000, "close": 17000 }],
                  "listings": [{ "id": "turnip", "item": "harvestfestival:turnip_seeds", "cost": 300 }]
                }
                """;
        String duplicateListingJson = """
                {
                  "id": "harvestfestival:gamma",
                  "npc": "harvestfestival:yulif",
                  "hours": [{ "weekday": "monday", "open": 9000, "close": 17000 }],
                  "listings": [
                    { "id": "dup", "item": "minecraft:stone", "cost": 10 },
                    { "id": "dup", "item": "minecraft:oak_log", "cost": 10 }
                  ]
                }
                """;
        String negativeCostJson = """
                {
                  "id": "harvestfestival:delta",
                  "npc": "harvestfestival:brandon",
                  "hours": [{ "weekday": "monday", "open": 9000, "close": 17000 }],
                  "listings": [{ "id": "bad", "item": "minecraft:coal", "cost": -5 }]
                }
                """;
        String badStockJson = """
                {
                  "id": "harvestfestival:epsilon",
                  "npc": "harvestfestival:jim",
                  "hours": [{ "weekday": "monday", "open": 9000, "close": 17000 }],
                  "listings": [{ "id": "bad", "item": "minecraft:shears", "cost": 100, "stock": 0 }]
                }
                """;

        Map<Identifier, Resource> resources = new LinkedHashMap<>();
        resources.put(Identifier.parse("harvestfestival:shops/01_valid.json"), resource(validJson));
        resources.put(Identifier.parse("harvestfestival:shops/02_broken.json"), resource("{"));
        resources.put(Identifier.parse("harvestfestival:shops/03_dup_npc.json"), resource(duplicateNpcJson));
        resources.put(Identifier.parse("harvestfestival:shops/04_dup_listing.json"), resource(duplicateListingJson));
        resources.put(Identifier.parse("harvestfestival:shops/05_neg_cost.json"), resource(negativeCostJson));
        resources.put(Identifier.parse("harvestfestival:shops/06_bad_stock.json"), resource(badStockJson));

        var warnings = new ArrayList<String>();
        ShopRegistry.Table table = ShopRegistry.read(resources, warnings::add);
        assertEquals(1, table.byId().size());
        assertTrue(table.byId().containsKey(Identifier.parse("harvestfestival:alpha")));
        assertEquals("harvestfestival.shop.alpha",
                table.byId().get(Identifier.parse("harvestfestival:alpha")).nameKey());
        assertEquals(5, warnings.size());
    }

    private static Resource resource(String raw) {
        byte[] bytes = raw.getBytes(StandardCharsets.UTF_8);
        return new Resource(null, () -> new ByteArrayInputStream(bytes));
    }
}
