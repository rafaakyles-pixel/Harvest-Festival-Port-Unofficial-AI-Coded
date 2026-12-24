package harvestfestival.shops;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import harvestfestival.buildings.BuildingDefinition;
import harvestfestival.calendar.Season;
import harvestfestival.town.Town;
import harvestfestival.town.TownBuildingRecord;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.DayOfWeek;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.world.level.block.Rotation;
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
        assertEquals(Optional.of(Identifier.parse("harvestfestival:meet_jenni")), general.requiresQuest());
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
        assertEquals(2, general.findListing("cucumber_seeds").orElseThrow().minYear());
        assertEquals(3, general.findListing("strawberry_seeds").orElseThrow().minYear());
        assertEquals(2, general.findListing("tomato_seeds").orElseThrow().minYear());
        assertEquals(3, general.findListing("corn_seeds").orElseThrow().minYear());
        assertEquals(2, general.findListing("orange_seeds").orElseThrow().minYear());
        assertEquals(3, general.findListing("banana_seeds").orElseThrow().minYear());
        assertEquals(3, general.findListing("peach_seeds").orElseThrow().minYear());
        assertEquals(2, general.findListing("eggplant_seeds").orElseThrow().minYear());
        assertEquals(3, general.findListing("green_pepper_seeds").orElseThrow().minYear());
        assertEquals(2, general.findListing("apple_seeds").orElseThrow().minYear());
        assertEquals(3, general.findListing("grape_seeds").orElseThrow().minYear());
        assertEquals(List.of(Identifier.parse("harvestfestival:barn")),
                general.findListing("grass_seeds").orElseThrow().requiresBuildings());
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
        assertEquals(Optional.of(Identifier.parse("harvestfestival:tutorial_carpenter")), carpenter.requiresQuest());
        assertTrue(carpenter.hours().isOpen(DayOfWeek.SUNDAY, 9000));
        assertTrue(carpenter.hours().isOpen(DayOfWeek.FRIDAY, 17500));
        assertFalse(carpenter.hours().isOpen(DayOfWeek.SATURDAY, 12000));
        assertEquals(32, carpenter.listings().size());
        assertEquals(2, carpenter.sellRules().size());
        assertTrue(carpenter.canSell());
        ShopListing superBp = carpenter.findListing("blueprint_supermarket").orElseThrow();
        assertTrue(superBp.isBlueprint());
        assertEquals(java.util.Optional.of(Identifier.parse("harvestfestival:supermarket")), superBp.buildingId());
        assertEquals(5000L, superBp.cost());
        assertEquals(2, superBp.materials().size());

        // Verify all 12 new blueprints and 12 demolitions across Slices 44-A and 44-B
        record ExpectedBlueprint(String id, long cost, List<Map.Entry<String, Integer>> materials) {}
        List<ExpectedBlueprint> newBlueprints = List.of(
                new ExpectedBlueprint("barn", 4000L, List.of(Map.entry("minecraft:logs", 96))),
                new ExpectedBlueprint("poultry_farm", 3000L, List.of(Map.entry("minecraft:logs", 96))),
                new ExpectedBlueprint("fishing_hut", 12000L, List.of(
                        Map.entry("minecraft:logs", 96), Map.entry("c:glass_blocks", 16))),
                new ExpectedBlueprint("fishing_hole", 3000L, List.of(Map.entry("minecraft:logs", 16))),
                new ExpectedBlueprint("mining_hill", 3000L, List.of(Map.entry("minecraft:logs", 16))),
                new ExpectedBlueprint("blacksmith", 9000L, List.of(
                        Map.entry("minecraft:logs", 32), Map.entry("c:stones", 248))),
                new ExpectedBlueprint("festivals", 1000L, List.of(
                        Map.entry("minecraft:logs", 16), Map.entry("minecraft:saplings", 4))),
                new ExpectedBlueprint("cafe", 10000L, List.of(
                        Map.entry("minecraft:logs", 200), Map.entry("c:stones", 48),
                        Map.entry("c:glass_blocks", 32), Map.entry("c:bricks/normal", 32))),
                new ExpectedBlueprint("clockmaker", 15000L, List.of(
                        Map.entry("minecraft:logs", 128), Map.entry("c:stones", 64))),
                new ExpectedBlueprint("goddess_pond", 7000L, List.of(
                        Map.entry("minecraft:logs", 32), Map.entry("c:stones", 64))),
                new ExpectedBlueprint("church", 25000L, List.of(
                        Map.entry("minecraft:logs", 160), Map.entry("c:stones", 128),
                        Map.entry("c:glass_blocks", 8))),
                new ExpectedBlueprint("townhall", 50000L, List.of(
                        Map.entry("minecraft:logs", 640), Map.entry("c:stones", 256),
                        Map.entry("c:glass_blocks", 48), Map.entry("c:bricks/normal", 32)))
        );
        for (ExpectedBlueprint expected : newBlueprints) {
            ShopListing bp = carpenter.findListing("blueprint_" + expected.id()).orElseThrow();
            assertTrue(bp.isBlueprint());
            assertEquals(Optional.of(Identifier.parse("harvestfestival:" + expected.id())), bp.buildingId());
            assertEquals(expected.cost(), bp.cost(), expected.id() + " cost");
            assertEquals(expected.materials().size(), bp.materials().size(), expected.id() + " materials count");
            for (int i = 0; i < expected.materials().size(); i++) {
                var mat = bp.materials().get(i);
                var want = expected.materials().get(i);
                assertEquals(want.getKey(), mat.tag().orElseThrow().location().toString());
                assertEquals(want.getValue().intValue(), mat.count());
            }
        }

        Map<String, Long> newDemolitions = Map.ofEntries(
                Map.entry("barn", 2000L),
                Map.entry("poultry_farm", 2000L),
                Map.entry("fishing_hut", 6000L),
                Map.entry("fishing_hole", 2000L),
                Map.entry("mining_hill", 2000L),
                Map.entry("blacksmith", 5000L),
                Map.entry("festivals", 500L),
                Map.entry("cafe", 5000L),
                Map.entry("clockmaker", 10000L),
                Map.entry("goddess_pond", 5000L),
                Map.entry("church", 15000L),
                Map.entry("townhall", 30000L)
        );
        for (var demo : newDemolitions.entrySet()) {
            ShopListing d = carpenter.findListing("demolish_" + demo.getKey()).orElseThrow();
            assertTrue(d.isDemolition());
            assertEquals(Optional.of(Identifier.parse("harvestfestival:" + demo.getKey())), d.demolishBuilding());
            assertEquals(demo.getValue().longValue(), d.refund());
        }

        // Verify blueprint eligibility against real BuildingDefinition unlock rules
        Gson gson = new Gson();
        Map<String, BuildingDefinition> realBuildings = new LinkedHashMap<>();
        for (String bId : List.of(
                "barn", "poultry_farm", "fishing_hut", "fishing_hole", "mining_hill", "blacksmith", "supermarket",
                "cafe", "festivals", "clockmaker", "goddess_pond", "church", "townhall")) {
            String raw = new String(readClasspathResource("/data/harvestfestival/buildings/" + bId + ".json"), StandardCharsets.UTF_8);
            BuildingDefinition def = BuildingDefinition.CODEC.parse(JsonOps.INSTANCE, gson.fromJson(raw, JsonObject.class)).getOrThrow();
            realBuildings.put(bId, def);
        }
        Town emptyTown = new Town(UUID.randomUUID(), BlockPos.ZERO, Map.of(), Map.of(), List.of());
        assertEquals(ShopTransactions.RejectionReason.OK, ShopTransactions.checkBlueprintEligibility(
                Optional.of(realBuildings.get("barn")), List.of(), Optional.of(emptyTown), false));
        assertEquals(ShopTransactions.RejectionReason.OK, ShopTransactions.checkBlueprintEligibility(
                Optional.of(realBuildings.get("poultry_farm")), List.of(), Optional.of(emptyTown), false));
        assertEquals(ShopTransactions.RejectionReason.BUILDING_REQUIREMENT_MISSING, ShopTransactions.checkBlueprintEligibility(
                Optional.of(realBuildings.get("fishing_hut")), List.of(), Optional.of(emptyTown), false));
        assertEquals(ShopTransactions.RejectionReason.BUILDING_REQUIREMENT_MISSING, ShopTransactions.checkBlueprintEligibility(
                Optional.of(realBuildings.get("fishing_hole")), List.of(), Optional.of(emptyTown), false));
        assertEquals(ShopTransactions.RejectionReason.BUILDING_REQUIREMENT_MISSING, ShopTransactions.checkBlueprintEligibility(
                Optional.of(realBuildings.get("mining_hill")), List.of(), Optional.of(emptyTown), false));
        assertEquals(ShopTransactions.RejectionReason.BUILDING_REQUIREMENT_MISSING, ShopTransactions.checkBlueprintEligibility(
                Optional.of(realBuildings.get("blacksmith")), List.of(), Optional.of(emptyTown), false));
        assertEquals(ShopTransactions.RejectionReason.BUILDING_REQUIREMENT_MISSING, ShopTransactions.checkBlueprintEligibility(
                Optional.of(realBuildings.get("cafe")), List.of(), Optional.of(emptyTown), false));
        assertEquals(ShopTransactions.RejectionReason.BUILDING_REQUIREMENT_MISSING, ShopTransactions.checkBlueprintEligibility(
                Optional.of(realBuildings.get("festivals")), List.of(), Optional.of(emptyTown), false));
        assertEquals(ShopTransactions.RejectionReason.BUILDING_REQUIREMENT_MISSING, ShopTransactions.checkBlueprintEligibility(
                Optional.of(realBuildings.get("clockmaker")), List.of(), Optional.of(emptyTown), false));
        assertEquals(ShopTransactions.RejectionReason.BUILDING_REQUIREMENT_MISSING, ShopTransactions.checkBlueprintEligibility(
                Optional.of(realBuildings.get("goddess_pond")), List.of(), Optional.of(emptyTown), false));
        assertEquals(ShopTransactions.RejectionReason.BUILDING_REQUIREMENT_MISSING, ShopTransactions.checkBlueprintEligibility(
                Optional.of(realBuildings.get("church")), List.of(), Optional.of(emptyTown), false));
        assertEquals(ShopTransactions.RejectionReason.BUILDING_REQUIREMENT_MISSING, ShopTransactions.checkBlueprintEligibility(
                Optional.of(realBuildings.get("townhall")), List.of(), Optional.of(emptyTown), false));

        // Partial prereq: only barn built -> fishing_hut still missing poultry_farm, festivals OK (requirements_any!)
        Town barnOnly = new Town(UUID.randomUUID(), BlockPos.ZERO, Map.of(), Map.of(), List.of(
                new TownBuildingRecord(Identifier.parse("harvestfestival:barn"), BlockPos.ZERO, Rotation.NONE, true)));
        assertEquals(ShopTransactions.RejectionReason.BUILDING_REQUIREMENT_MISSING, ShopTransactions.checkBlueprintEligibility(
                Optional.of(realBuildings.get("fishing_hut")), List.of(), Optional.of(barnOnly), false));
        assertEquals(ShopTransactions.RejectionReason.OK, ShopTransactions.checkBlueprintEligibility(
                Optional.of(realBuildings.get("festivals")), List.of(), Optional.of(barnOnly), false));

        // Each alternative in festivals.requirements_any unlocks it independently
        for (String alt : List.of("supermarket", "barn", "poultry_farm")) {
            Town altTown = new Town(UUID.randomUUID(), BlockPos.ZERO, Map.of(), Map.of(), List.of(
                    new TownBuildingRecord(Identifier.parse("harvestfestival:" + alt), BlockPos.ZERO, Rotation.NONE, true)));
            assertEquals(ShopTransactions.RejectionReason.OK, ShopTransactions.checkBlueprintEligibility(
                    Optional.of(realBuildings.get("festivals")), List.of(), Optional.of(altTown), false),
                    "Expected festivals unlocked by " + alt);
        }

        // clockmaker requires festivals, cafe requires supermarket
        Town festivalsBuilt = new Town(UUID.randomUUID(), BlockPos.ZERO, Map.of(), Map.of(), List.of(
                new TownBuildingRecord(Identifier.parse("harvestfestival:festivals"), BlockPos.ZERO, Rotation.NONE, true)));
        assertEquals(ShopTransactions.RejectionReason.OK, ShopTransactions.checkBlueprintEligibility(
                Optional.of(realBuildings.get("clockmaker")), List.of(), Optional.of(festivalsBuilt), false));

        // goddess_pond requires min_buildings = 5 (unbuilt records must NOT count)
        List<TownBuildingRecord> fourBuiltOnePending = List.of(
                new TownBuildingRecord(Identifier.parse("harvestfestival:carpenter"), BlockPos.ZERO, Rotation.NONE, true),
                new TownBuildingRecord(Identifier.parse("harvestfestival:supermarket"), new BlockPos(20, 0, 0), Rotation.NONE, true),
                new TownBuildingRecord(Identifier.parse("harvestfestival:barn"), new BlockPos(40, 0, 0), Rotation.NONE, true),
                new TownBuildingRecord(Identifier.parse("harvestfestival:poultry_farm"), new BlockPos(60, 0, 0), Rotation.NONE, true),
                new TownBuildingRecord(Identifier.parse("harvestfestival:mining_hill"), new BlockPos(80, 0, 0), Rotation.NONE, false));
        Town fourBuiltTown = new Town(UUID.randomUUID(), BlockPos.ZERO, Map.of(), Map.of(), fourBuiltOnePending);
        assertEquals(4, fourBuiltTown.builtBuildingsCount());
        assertEquals(ShopTransactions.RejectionReason.BUILDING_REQUIREMENT_MISSING, ShopTransactions.checkBlueprintEligibility(
                Optional.of(realBuildings.get("goddess_pond")), List.of(), Optional.of(fourBuiltTown), false));

        List<TownBuildingRecord> fiveBuilt = new ArrayList<>(fourBuiltOnePending);
        fiveBuilt.set(4, new TownBuildingRecord(Identifier.parse("harvestfestival:mining_hill"), new BlockPos(80, 0, 0), Rotation.NONE, true));
        Town fiveBuiltTown = new Town(UUID.randomUUID(), BlockPos.ZERO, Map.of(), Map.of(), fiveBuilt);
        assertEquals(5, fiveBuiltTown.builtBuildingsCount());
        assertEquals(ShopTransactions.RejectionReason.OK, ShopTransactions.checkBlueprintEligibility(
                Optional.of(realBuildings.get("goddess_pond")), List.of(), Optional.of(fiveBuiltTown), false));

        // church requires min_inhabitants = 9
        Map<Identifier, Optional<UUID>> eightNpcs = new LinkedHashMap<>();
        for (int i = 1; i <= 8; i++) {
            eightNpcs.put(Identifier.parse("harvestfestival:npc" + i), Optional.empty());
        }
        Town eightNpcTown = new Town(UUID.randomUUID(), BlockPos.ZERO, Map.of(), eightNpcs, List.of());
        assertEquals(ShopTransactions.RejectionReason.BUILDING_REQUIREMENT_MISSING, ShopTransactions.checkBlueprintEligibility(
                Optional.of(realBuildings.get("church")), List.of(), Optional.of(eightNpcTown), false));
        Map<Identifier, Optional<UUID>> nineNpcs = new LinkedHashMap<>(eightNpcs);
        nineNpcs.put(Identifier.parse("harvestfestival:npc9"), Optional.empty());
        Town nineNpcTown = new Town(UUID.randomUUID(), BlockPos.ZERO, Map.of(), nineNpcs, List.of());
        assertEquals(ShopTransactions.RejectionReason.OK, ShopTransactions.checkBlueprintEligibility(
                Optional.of(realBuildings.get("church")), List.of(), Optional.of(nineNpcTown), false));

        // townhall requires min_buildings = 9
        List<TownBuildingRecord> eightBuilt = new ArrayList<>();
        for (int i = 1; i <= 8; i++) {
            eightBuilt.add(new TownBuildingRecord(Identifier.parse("harvestfestival:b" + i), new BlockPos(i * 20, 0, 0), Rotation.NONE, true));
        }
        Town eightBuiltTown = new Town(UUID.randomUUID(), BlockPos.ZERO, Map.of(), Map.of(), eightBuilt);
        assertEquals(ShopTransactions.RejectionReason.BUILDING_REQUIREMENT_MISSING, ShopTransactions.checkBlueprintEligibility(
                Optional.of(realBuildings.get("townhall")), List.of(), Optional.of(eightBuiltTown), false));
        eightBuilt.add(new TownBuildingRecord(Identifier.parse("harvestfestival:b9"), new BlockPos(180, 0, 0), Rotation.NONE, true));
        Town nineBuiltTown = new Town(UUID.randomUUID(), BlockPos.ZERO, Map.of(), Map.of(), eightBuilt);
        assertEquals(ShopTransactions.RejectionReason.OK, ShopTransactions.checkBlueprintEligibility(
                Optional.of(realBuildings.get("townhall")), List.of(), Optional.of(nineBuiltTown), false));

        // Both barn + poultry_farm -> fishing_hut OK, fishing_hole still missing fishing_hut
        Town barnAndPoultry = new Town(UUID.randomUUID(), BlockPos.ZERO, Map.of(), Map.of(), List.of(
                new TownBuildingRecord(Identifier.parse("harvestfestival:barn"), BlockPos.ZERO, Rotation.NONE, true),
                new TownBuildingRecord(Identifier.parse("harvestfestival:poultry_farm"), new BlockPos(30, 0, 0), Rotation.NONE, true)));
        assertEquals(ShopTransactions.RejectionReason.OK, ShopTransactions.checkBlueprintEligibility(
                Optional.of(realBuildings.get("fishing_hut")), List.of(), Optional.of(barnAndPoultry), false));
        assertEquals(ShopTransactions.RejectionReason.BUILDING_REQUIREMENT_MISSING, ShopTransactions.checkBlueprintEligibility(
                Optional.of(realBuildings.get("fishing_hole")), List.of(), Optional.of(barnAndPoultry), false));

        // All built -> requirements OK, already-built rejected
        Town supermarketAndMine = new Town(UUID.randomUUID(), BlockPos.ZERO, Map.of(), Map.of(), List.of(
                new TownBuildingRecord(Identifier.parse("harvestfestival:supermarket"), BlockPos.ZERO, Rotation.NONE, true),
                new TownBuildingRecord(Identifier.parse("harvestfestival:mining_hill"), new BlockPos(40, 0, 0), Rotation.NONE, true),
                new TownBuildingRecord(Identifier.parse("harvestfestival:fishing_hut"), new BlockPos(80, 0, 0), Rotation.NONE, true)));
        assertEquals(ShopTransactions.RejectionReason.OK, ShopTransactions.checkBlueprintEligibility(
                Optional.of(realBuildings.get("blacksmith")), List.of(), Optional.of(supermarketAndMine), false));
        assertEquals(ShopTransactions.RejectionReason.OK, ShopTransactions.checkBlueprintEligibility(
                Optional.of(realBuildings.get("fishing_hole")), List.of(), Optional.of(supermarketAndMine), false));
        assertEquals(ShopTransactions.RejectionReason.OK, ShopTransactions.checkBlueprintEligibility(
                Optional.of(realBuildings.get("cafe")), List.of(), Optional.of(supermarketAndMine), false));
        assertEquals(ShopTransactions.RejectionReason.BUILDING_ALREADY_BUILT, ShopTransactions.checkBlueprintEligibility(
                Optional.of(realBuildings.get("mining_hill")), List.of(), Optional.of(supermarketAndMine), false));
        ShopListing shippingBox = carpenter.findListing("shipping_box").orElseThrow();
        assertEquals(0L, shippingBox.cost());
        assertEquals(1, shippingBox.materials().size());
        assertEquals(List.of(Identifier.parse("harvestfestival:shipping")), shippingBox.notes());
        ShopListing oldSprinkler = carpenter.findListing("old_sprinkler").orElseThrow();
        assertEquals(0L, oldSprinkler.cost());
        assertEquals(30L, oldSprinkler.minElapsedDays());
        assertEquals(2, oldSprinkler.materials().size());
        Identifier sellSprinkler = Identifier.parse("harvestfestival:sell_sprinkler");
        ShopListing ironSprinkler = carpenter.findListing("iron_sprinkler").orElseThrow();
        assertEquals(0L, ironSprinkler.cost());
        assertEquals(2, ironSprinkler.materials().size());
        assertEquals(java.util.Optional.of(sellSprinkler), ironSprinkler.requiresQuest());
        assertFalse(ironSprinkler.isUnlocked(q -> false));
        assertTrue(ironSprinkler.isUnlocked(sellSprinkler::equals));
        ShopListing demoCarpenter = carpenter.findListing("demolish_carpenter").orElseThrow();
        assertTrue(demoCarpenter.isDemolition());
        assertEquals(10L, demoCarpenter.refund());
        ShopListing demoMarket = carpenter.findListing("demolish_supermarket").orElseThrow();
        assertTrue(demoMarket.isDemolition());
        assertEquals(3000L, demoMarket.refund());

        assertFalse(general.acceptsShippingItems());
        assertFalse(general.canSell());

        ShopDefinition miner = table.byId().get(Identifier.parse("harvestfestival:miner"));
        assertEquals(Identifier.parse("harvestfestival:brandon"), miner.npcId());
        assertEquals(Optional.of(Identifier.parse("harvestfestival:meet_brandon")), miner.requiresQuest());
        assertTrue(miner.hours().isOpen(DayOfWeek.SATURDAY, 11000));
        assertFalse(miner.hours().isOpen(DayOfWeek.SUNDAY, 12000));
        assertEquals(160, miner.findListing("torch").orElseThrow().stock().orElseThrow());
        assertEquals(6, miner.sellRules().size());
        assertTrue(miner.canSell());

        ShopDefinition clockmaker = table.byId().get(Identifier.parse("harvestfestival:clockmaker"));
        assertEquals(Identifier.parse("harvestfestival:tiberius"), clockmaker.npcId());
        assertTrue(clockmaker.hours().isOpen(DayOfWeek.FRIDAY, 15000));
        assertFalse(clockmaker.hours().isOpen(DayOfWeek.SATURDAY, 10000));
        assertEquals(500L, clockmaker.findListing("clock").orElseThrow().cost());
        assertEquals(750L, clockmaker.findListing("calendar").orElseThrow().cost());
        assertEquals(Identifier.parse("harvestfestival:calendar"),
                clockmaker.findListing("calendar").orElseThrow().item());

        ShopDefinition barn = table.byId().get(Identifier.parse("harvestfestival:barn"));
        assertEquals(Identifier.parse("harvestfestival:jim"), barn.npcId());
        assertEquals(Optional.of(Identifier.parse("harvestfestival:meet_jim")), barn.requiresQuest());
        assertTrue(barn.hours().isOpen(DayOfWeek.MONDAY, 10000));
        assertFalse(barn.hours().isOpen(DayOfWeek.SUNDAY, 12000));
        assertEquals(1, barn.findListing("shears").orElseThrow().stock().orElseThrow());

        ShopDefinition poultry = table.byId().get(Identifier.parse("harvestfestival:poultry"));
        assertEquals(Identifier.parse("harvestfestival:ashlee"), poultry.npcId());
        assertEquals(Optional.of(Identifier.parse("harvestfestival:meet_ashlee")), poultry.requiresQuest());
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

    @Test
    void rejectsInvalidMaterialBuildingDemolishAndSellRuleDefinitions() {
        String validMaterialsJson = """
                {
                  "id": "harvestfestival:mat_shop",
                  "npc": "harvestfestival:yulif",
                  "hours": [{ "weekday": "monday", "open": 9000, "close": 17000 }],
                  "listings": [
                    {
                      "id": "custom_item",
                      "item": "minecraft:stick",
                      "cost": 5,
                      "materials": [
                        { "tag": "#minecraft:logs", "count": 2 },
                        { "item": "minecraft:stone", "count": 3 }
                      ]
                    },
                    {
                      "id": "bp_market",
                      "building_id": "harvestfestival:supermarket",
                      "requires_buildings": ["harvestfestival:carpenter"],
                      "cost": 100
                    },
                    {
                      "id": "demo_market",
                      "demolish_building": "harvestfestival:supermarket",
                      "refund": 50
                    }
                  ],
                  "sell_rules": [
                    { "id": "sell_log", "tag": "minecraft:logs", "price": 2 }
                  ]
                }
                """;
        String bothTagAndItem = """
                {
                  "id": "harvestfestival:bad_mat",
                  "npc": "harvestfestival:jenni",
                  "hours": [{ "weekday": "monday", "open": 9000, "close": 17000 }],
                  "listings": [{
                    "id": "x", "item": "minecraft:stick", "cost": 1,
                    "materials": [{ "tag": "minecraft:logs", "item": "minecraft:oak_log", "count": 1 }]
                  }]
                }
                """;
        String bothBuildAndDemolish = """
                {
                  "id": "harvestfestival:bad_build",
                  "npc": "harvestfestival:brandon",
                  "hours": [{ "weekday": "monday", "open": 9000, "close": 17000 }],
                  "listings": [{
                    "id": "x",
                    "building_id": "harvestfestival:supermarket",
                    "demolish_building": "harvestfestival:supermarket",
                    "cost": 1
                  }]
                }
                """;
        String badRefund = """
                {
                  "id": "harvestfestival:bad_refund",
                  "npc": "harvestfestival:jim",
                  "hours": [{ "weekday": "monday", "open": 9000, "close": 17000 }],
                  "listings": [{
                    "id": "x", "item": "minecraft:stick", "cost": 1, "refund": 10
                  }]
                }
                """;
        String dupSellRule = """
                {
                  "id": "harvestfestival:bad_sell",
                  "npc": "harvestfestival:ashlee",
                  "hours": [{ "weekday": "monday", "open": 9000, "close": 17000 }],
                  "listings": [{ "id": "x", "item": "minecraft:stick", "cost": 1 }],
                  "sell_rules": [
                    { "id": "dup", "item": "minecraft:coal", "price": 5 },
                    { "id": "dup", "item": "minecraft:charcoal", "price": 5 }
                  ]
                }
                """;

        Map<Identifier, Resource> resources = new LinkedHashMap<>();
        resources.put(Identifier.parse("harvestfestival:shops/01_ok.json"), resource(validMaterialsJson));
        resources.put(Identifier.parse("harvestfestival:shops/02_bad_mat.json"), resource(bothTagAndItem));
        resources.put(Identifier.parse("harvestfestival:shops/03_bad_build.json"), resource(bothBuildAndDemolish));
        resources.put(Identifier.parse("harvestfestival:shops/04_bad_refund.json"), resource(badRefund));
        resources.put(Identifier.parse("harvestfestival:shops/05_dup_sell.json"), resource(dupSellRule));

        var warnings = new ArrayList<String>();
        ShopRegistry.Table table = ShopRegistry.read(resources, warnings::add);
        assertEquals(1, table.byId().size());
        assertEquals(4, warnings.size());
        ShopDefinition ok = table.byId().get(Identifier.parse("harvestfestival:mat_shop"));
        assertNotNull(ok);
        assertEquals(2, ok.findListing("custom_item").orElseThrow().materials().size());
        assertEquals(List.of(Identifier.parse("harvestfestival:carpenter")),
                ok.findListing("bp_market").orElseThrow().requiresBuildings());
        assertEquals(50L, ok.findListing("demo_market").orElseThrow().refund());
        assertEquals(1, ok.sellRules().size());
    }

    private static Resource resource(String raw) {
        byte[] bytes = raw.getBytes(StandardCharsets.UTF_8);
        return new Resource(null, () -> new ByteArrayInputStream(bytes));
    }
}
