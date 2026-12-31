package harvestfestival;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import harvestfestival.buildings.BuildingFestivalGrounds;
import harvestfestival.buildings.FestivalOverlayDefinition;
import harvestfestival.calendar.CalendarDate;
import harvestfestival.calendar.FestivalData;
import harvestfestival.calendar.FestivalDefinition;
import harvestfestival.calendar.Season;
import harvestfestival.calendar.WorldCalendar;
import harvestfestival.core.HfCore;
import harvestfestival.crops.CropTestSupport;
import harvestfestival.knowledge.FestivalLifecycleManager;
import harvestfestival.knowledge.FestivalLifecycleManager.DayTransition;
import harvestfestival.npcs.GiftCategory;
import harvestfestival.npcs.NpcDefinition;
import harvestfestival.quests.FestivalPotBlockEntity;
import harvestfestival.quests.FestivalService;
import harvestfestival.shipping.PlayerShipping;
import harvestfestival.shipping.ShippingPrices;
import harvestfestival.town.Town;
import harvestfestival.town.TownBuildingRecord;
import harvestfestival.town.TownFestivalData;
import harvestfestival.town.TownSavedData;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Rotation;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FestivalLifecycleAndSocialTest {
    private static final List<String> FESTIVAL_IDS = List.of(
            "new_years", "cooking", "chicken", "cow",
            "harvest", "sheep", "starry_night", "new_years_eve");

    private static final List<String> LEGACY_NAMES = List.of(
            "Déborah", "Jéssica", "Jonas", "Mônica", "Rafael", "Gustavo", "Helena", "Clara");

    @Test
    void festivalDefinitionsLoadNewFieldsAndComputeEveLetterDatesAcrossSeasonLengths() throws Exception {
        Map<Identifier, FestivalDefinition> defs = loadAllFestivals();
        assertEquals(8, defs.size());

        FestivalDefinition newYears = defs.get(id("new_years"));
        assertEquals(1, newYears.length());
        assertTrue(newYears.requiresBuilding().isEmpty());
        assertEquals(Optional.of(id("festival_new_years")), newYears.note());
        assertTrue(newYears.playable());

        FestivalDefinition cooking = defs.get(id("cooking"));
        assertEquals(2, cooking.length());
        assertEquals(Optional.of(id("cafe")), cooking.requiresBuilding());
        assertEquals(Optional.of(id("festival_cooking")), cooking.note());
        assertFalse(cooking.playable());

        FestivalDefinition chicken = defs.get(id("chicken"));
        assertEquals(2, chicken.length());
        assertEquals(Optional.of(id("poultry_farm")), chicken.requiresBuilding());
        assertTrue(chicken.playable());

        FestivalDefinition cow = defs.get(id("cow"));
        assertEquals(2, cow.length());
        assertEquals(Optional.of(id("barn")), cow.requiresBuilding());
        assertTrue(cow.playable());

        FestivalDefinition harvest = defs.get(id("harvest"));
        assertEquals(1, harvest.length());
        assertTrue(harvest.playable());

        FestivalDefinition sheep = defs.get(id("sheep"));
        assertEquals(2, sheep.length());
        assertEquals(Optional.of(id("barn")), sheep.requiresBuilding());
        assertTrue(sheep.playable());

        FestivalDefinition starry = defs.get(id("starry_night"));
        assertEquals(1, starry.length());
        assertTrue(starry.playable());

        FestivalDefinition nye = defs.get(id("new_years_eve"));
        assertEquals(1, nye.length());
        assertTrue(nye.playable());

        // Eve wrapping across variable season lengths (especially Spring 1 -> Winter <dps>)
        for (int dps : new int[]{30, 60, 300, 3000}) {
            assertEquals(Season.WINTER, newYears.letterSeason());
            assertEquals(dps, newYears.letterDayFor(dps));
            assertTrue(newYears.isLetterDay(CalendarDate.of(dps, Season.WINTER, 1, dps)));
            assertFalse(newYears.isLetterDay(CalendarDate.of(1, Season.SPRING, 1, dps)));

            assertEquals(Season.WINTER, nye.letterSeason());
            assertEquals(dps - 1, nye.letterDayFor(dps));
            assertTrue(nye.isLetterDay(CalendarDate.of(dps - 1, Season.WINTER, 1, dps)));

            assertEquals(Season.AUTUMN, harvest.letterSeason());
            assertEquals(harvest.dayFor(dps) - 1, harvest.letterDayFor(dps));
            assertTrue(harvest.isLetterDay(CalendarDate.of(harvest.dayFor(dps) - 1, Season.AUTUMN, 1, dps)));
        }
    }

    @Test
    void townFestivalDataPersistsRetrocompatiblyAndFollowsDurationAndNyeRules() {
        TownFestivalData empty = TownFestivalData.EMPTY;
        assertTrue(empty.isEmpty());

        TownSavedData saved = new TownSavedData();
        Town town = saved.createTown(BlockPos.ZERO);
        assertTrue(saved.scheduleFestival(town.id(), id("cow"), 2));
        assertEquals(Optional.of(id("cow")), saved.getFestivalData(town.id()).scheduledFestival());
        assertEquals(2, saved.getFestivalData(town.id()).scheduledDays());

        Tag encoded = TownSavedData.CODEC.encodeStart(NbtOps.INSTANCE, saved).getOrThrow();
        TownSavedData decoded = TownSavedData.CODEC.parse(NbtOps.INSTANCE, encoded).getOrThrow();
        TownFestivalData loaded = decoded.getFestivalData(town.id());
        assertEquals(Optional.of(id("cow")), loaded.scheduledFestival());
        assertEquals(2, loaded.scheduledDays());

        // Retrocompatibility: omit town_festivals completely
        CompoundTag legacyTag = (CompoundTag) encoded.copy();
        legacyTag.remove("town_festivals");
        TownSavedData legacyDecoded = TownSavedData.CODEC.parse(NbtOps.INSTANCE, legacyTag).getOrThrow();
        assertEquals(TownFestivalData.EMPTY, legacyDecoded.getFestivalData(town.id()));

        // 2-day festival lifecycle
        TownFestivalData day1 = loaded.advanceDay(20, id("new_years_eve"));
        assertEquals(Optional.of(id("cow")), day1.activeFestival());
        assertEquals(2, day1.daysRemaining());
        assertTrue(day1.scheduledFestival().isEmpty());

        TownFestivalData day2 = day1.advanceDay(21, id("new_years_eve"));
        assertEquals(Optional.of(id("cow")), day2.activeFestival());
        assertEquals(1, day2.daysRemaining());

        TownFestivalData day3 = day2.advanceDay(22, id("new_years_eve"));
        assertTrue(day3.isEmpty());

        // Early expiration via completedToday
        TownFestivalData completed = day1.withCompletedToday().advanceDay(21, id("new_years_eve"));
        assertTrue(completed.isEmpty());

        // New Year's Eve stays active on Spring day 1 unless completed or replaced
        TownFestivalData nyeActive = TownFestivalData.EMPTY
                .withScheduled(id("new_years_eve"), 1)
                .advanceDay(30, id("new_years_eve"));
        TownFestivalData nyeMorning = nyeActive.advanceDay(1, id("new_years_eve"));
        assertEquals(Optional.of(id("new_years_eve")), nyeMorning.activeFestival());
        TownFestivalData nyeClearedByNextDay = nyeMorning.advanceDay(2, id("new_years_eve"));
        assertTrue(nyeClearedByNextDay.isEmpty());
        TownFestivalData nyeReplacedByNewYears = nyeActive
                .withScheduled(id("new_years"), 1)
                .advanceDay(1, id("new_years_eve"));
        assertEquals(Optional.of(id("new_years")), nyeReplacedByNewYears.activeFestival());
    }

    @Test
    void lifecycleDeliversEveLettersOnlyWhenBuiltAndPlayableAndTransitionsTownState() throws Exception {
        Map<Identifier, FestivalDefinition> defs = loadAllFestivals();
        java.util.function.Function<CalendarDate, Optional<FestivalDefinition>> byLetter =
                date -> defs.values().stream().filter(d -> d.isLetterDay(date)).findFirst();

        TownSavedData townData = new TownSavedData();
        Town noPark = townData.createTown(BlockPos.ZERO);
        CalendarDate harvestEve = CalendarDate.of(8, Season.AUTUMN, 1);
        assertTrue(FestivalLifecycleManager.findEligibleEveFestival(noPark, harvestEve, byLetter).isEmpty());

        // Build park -> playable social festival letter delivered
        townData.addBuilding(noPark.id(), new TownBuildingRecord(
                BuildingFestivalGrounds.FESTIVALS_BUILDING_ID, BlockPos.ZERO, Rotation.NONE, true));
        Town withPark = townData.findById(noPark.id()).orElseThrow();
        assertEquals(Optional.of(defs.get(id("harvest"))),
                FestivalLifecycleManager.findEligibleEveFestival(withPark, harvestEve, byLetter));

        // Cooking (unplayable) skipped even if cafe is built
        townData.addBuilding(noPark.id(), new TownBuildingRecord(
                id("cafe"), new BlockPos(20, 0, 0), Rotation.NONE, true));
        Town withCafe = townData.findById(noPark.id()).orElseThrow();
        assertTrue(FestivalLifecycleManager.findEligibleEveFestival(
                withCafe, CalendarDate.of(21, Season.SPRING, 1), byLetter).isEmpty());

        // Chicken (playable=true since 52-B) requires poultry_farm built
        CalendarDate chickenEve = CalendarDate.of(6, Season.SUMMER, 1);
        assertTrue(FestivalLifecycleManager.findEligibleEveFestival(withPark, chickenEve, byLetter).isEmpty());
        townData.addBuilding(noPark.id(), new TownBuildingRecord(
                id("poultry_farm"), new BlockPos(40, 0, 0), Rotation.NONE, true));
        Town withPoultry = townData.findById(noPark.id()).orElseThrow();
        assertEquals(Optional.of(defs.get(id("chicken"))),
                FestivalLifecycleManager.findEligibleEveFestival(withPoultry, chickenEve, byLetter));

        // Advance day on Harvest eve delivers letter
        DayTransition eveTransition = FestivalLifecycleManager.advanceTownStateAndLetters(
                townData, withPark, CalendarDate.of(7, Season.AUTUMN, 1), harvestEve, byLetter);
        assertTrue(eveTransition.lettersChanged());
        assertTrue(townData.getLetters(withPark.id()).containsKey(id("harvest")));

        // Accept schedules harvest; next day activates it
        townData.removeLetter(withPark.id(), id("harvest"));
        townData.scheduleFestival(withPark.id(), id("harvest"), 1);
        DayTransition festivalDay = FestivalLifecycleManager.advanceTownStateAndLetters(
                townData, withPark, harvestEve, CalendarDate.of(9, Season.AUTUMN, 1), byLetter);
        assertTrue(festivalDay.festivalChanged());
        assertEquals(Optional.empty(), festivalDay.previousActive());
        assertEquals(Optional.of(id("harvest")), festivalDay.currentActive());

        // Day after expires harvest
        DayTransition afterDay = FestivalLifecycleManager.advanceTownStateAndLetters(
                townData, withPark, CalendarDate.of(9, Season.AUTUMN, 1), CalendarDate.of(10, Season.AUTUMN, 1), byLetter);
        assertTrue(afterDay.festivalChanged());
        assertEquals(Optional.of(id("harvest")), afterDay.previousActive());
        assertEquals(Optional.empty(), afterDay.currentActive());

        // TownFestivalResolver hook is respected and cleared
        FestivalData.resetTownResolver();
    }

    @Test
    void npcDefinitionsLoadInvitableAndFamilyGraphAccurately() throws Exception {
        Path npcDir = findProjectRoot().resolve("src/main/resources/data/harvestfestival/npcs/harvestfestival");
        Map<Identifier, NpcDefinition> npcs = new LinkedHashMap<>();
        try (var stream = Files.list(npcDir)) {
            for (Path file : stream.filter(p -> p.toString().endsWith(".json")).sorted().toList()) {
                JsonObject json = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject();
                NpcDefinition def = NpcDefinition.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
                npcs.put(def.id(), def);
            }
        }
        assertEquals(19, npcs.size());

        // Uninvitable adults + children + elders
        for (String blocked : List.of("goddess", "girafi", "brandon", "abi", "fenn", "katlin", "thomas", "jamie")) {
            assertFalse(npcs.get(id(blocked)).canInvite(), "Expected canInvite()=false for " + blocked);
        }
        // Eligible adults
        for (String eligible : List.of("yulif", "jade", "jenni", "candice", "jim", "ashlee",
                "jacob", "liara", "daniel", "tiberius", "cloe")) {
            assertTrue(npcs.get(id(eligible)).canInvite(), "Expected canInvite()=true for " + eligible);
        }

        // Exact family graph from HFNPCs.java:149-160
        assertEquals(List.of(id("jade")), npcs.get(id("yulif")).family());
        assertEquals(List.of(id("yulif")), npcs.get(id("jade")).family());
        assertEquals(List.of(id("candice"), id("girafi")), npcs.get(id("jenni")).family());
        assertEquals(List.of(id("jenni"), id("jade")), npcs.get(id("candice")).family());
        assertEquals(List.of(id("yulif")), npcs.get(id("jim")).family());
        assertEquals(List.of(id("jade")), npcs.get(id("ashlee")).family());
        assertEquals(List.of(id("jim"), id("ashlee")), npcs.get(id("jacob")).family());
        assertEquals(List.of(id("katlin")), npcs.get(id("liara")).family());
        assertEquals(List.of(id("fenn")), npcs.get(id("tiberius")).family());
        assertEquals(List.of(id("candice"), id("jenni")), npcs.get(id("girafi")).family());
        assertEquals(List.of(id("jenni"), id("yulif")), npcs.get(id("daniel")).family());
        assertEquals(List.of(id("jamie"), id("abi")), npcs.get(id("cloe")).family());

        // All 17 scheduled NPCs gather at valid Park anchors during Harvest Festival (8000..19999)
        JsonObject parkJson = readJson(findProjectRoot().resolve("src/main/resources/data/harvestfestival/buildings/festivals.json"));
        Set<String> parkAnchors = new java.util.HashSet<>();
        for (JsonElement anchorElem : parkJson.getAsJsonObject("template").getAsJsonArray("anchors")) {
            parkAnchors.add(anchorElem.getAsJsonObject().get("name").getAsString());
        }
        int scheduledCount = 0;
        for (NpcDefinition def : npcs.values()) {
            if (def.schedule().isEmpty()) {
                continue;
            }
            scheduledCount++;
            var schedule = def.schedule().get();
            var during = schedule.resolve(Season.AUTUMN, java.time.DayOfWeek.TUESDAY, 10000L, Optional.of(id("harvest")));
            assertTrue(during.isPresent(), "Missing harvest target for " + def.id());
            assertTrue(parkAnchors.contains(during.get().location()),
                    "Invalid park anchor '" + during.get().location() + "' for " + def.id());
            var after = schedule.resolve(Season.AUTUMN, java.time.DayOfWeek.TUESDAY, 20000L, Optional.of(id("harvest")));
            assertTrue(after.isPresent(), "Missing post-harvest target for " + def.id());
            assertEquals(schedule.defaultTarget().orElseThrow().location(), after.get().location(),
                    "Expected " + def.id() + " to return to default location at 20000");
        }
        assertEquals(17, scheduledCount);
        assertEquals("noodles", npcs.get(id("jade")).schedule().orElseThrow()
                .resolve(Season.AUTUMN, java.time.DayOfWeek.TUESDAY, 10000L, Optional.of(id("harvest")))
                .orElseThrow().location());
    }

    @Test
    void festivalPotScoringCustomSellValueAndSocialRulesMatchReference() {
        // Pot category scores
        assertEquals(1, FestivalPotBlockEntity.scoreForCategory(GiftCategory.BUILDING));
        assertEquals(1, FestivalPotBlockEntity.scoreForCategory(GiftCategory.MONSTER));
        assertEquals(1, FestivalPotBlockEntity.scoreForCategory(GiftCategory.JUNK));
        assertEquals(2, FestivalPotBlockEntity.scoreForCategory(GiftCategory.GEM));
        assertEquals(2, FestivalPotBlockEntity.scoreForCategory(GiftCategory.MINERAL));
        assertEquals(3, FestivalPotBlockEntity.scoreForCategory(GiftCategory.KNOWLEDGE));
        assertEquals(3, FestivalPotBlockEntity.scoreForCategory(GiftCategory.MAGIC));
        assertEquals(3, FestivalPotBlockEntity.scoreForCategory(GiftCategory.WOOL));
        assertEquals(4, FestivalPotBlockEntity.scoreForCategory(GiftCategory.FLOWER));
        assertEquals(4, FestivalPotBlockEntity.scoreForCategory(GiftCategory.PLANT));
        assertEquals(5, FestivalPotBlockEntity.scoreForCategory(GiftCategory.FISH));
        assertEquals(6, FestivalPotBlockEntity.scoreForCategory(GiftCategory.MEAT));
        assertEquals(6, FestivalPotBlockEntity.scoreForCategory(GiftCategory.EGG));
        assertEquals(6, FestivalPotBlockEntity.scoreForCategory(GiftCategory.MILK));
        assertEquals(7, FestivalPotBlockEntity.scoreForCategory(GiftCategory.COOKING));
        assertEquals(8, FestivalPotBlockEntity.scoreForCategory(GiftCategory.VEGETABLE));
        assertEquals(8, FestivalPotBlockEntity.scoreForCategory(GiftCategory.MUSHROOM));
        assertEquals(9, FestivalPotBlockEntity.scoreForCategory(GiftCategory.FRUIT));
        assertEquals(10, FestivalPotBlockEntity.scoreForCategory(GiftCategory.HERB));
        assertEquals(5, FestivalPotBlockEntity.scoreForCategory(null));
        assertEquals(5, FestivalPotBlockEntity.computeAverageScore(List.of()));

        // Post-tasting pot lock (cannot add ingredients after tasting finished)
        FestivalPotBlockEntity pot = new FestivalPotBlockEntity(BlockPos.ZERO,
                harvestfestival.quests.QuestContent.FESTIVAL_POT.get().defaultBlockState());
        CropTestSupport.bindItems();
        Items.APPLE.builtInRegistryHolder().bindComponents(
                DataComponentMap.builder().set(DataComponents.MAX_STACK_SIZE, 64).build());
        UUID playerId = UUID.randomUUID();
        assertFalse(pot.isTastingFinished());
        assertTrue(pot.addIngredient(playerId, new ItemStack(Items.APPLE, 1)));
        assertFalse(pot.addIngredient(playerId, new ItemStack(Items.APPLE, 1)));
        pot.markTastingFinished();
        assertTrue(pot.isTastingFinished());
        assertEquals(0, pot.contributionCount());
        assertFalse(pot.addIngredient(UUID.randomUUID(), new ItemStack(Items.APPLE, 1)));

        // Harvest RP delta formula
        assertEquals(-2000, FestivalService.harvestRelationshipDelta(1));
        assertEquals(0, FestivalService.harvestRelationshipDelta(5));
        assertEquals(2500, FestivalService.harvestRelationshipDelta(10));

        // Time windows
        assertFalse(FestivalService.isNewYearsTime(9999L));
        assertTrue(FestivalService.isNewYearsTime(10000L));
        assertTrue(FestivalService.isNewYearsTime(18000L));
        assertFalse(FestivalService.isNewYearsTime(18001L));

        assertTrue(FestivalService.isNewYearsEveTime(0L));
        assertTrue(FestivalService.isNewYearsEveTime(5999L));
        assertFalse(FestivalService.isNewYearsEveTime(6000L));
        assertFalse(FestivalService.isNewYearsEveTime(17999L));
        assertTrue(FestivalService.isNewYearsEveTime(18000L));
        assertTrue(FestivalService.isNewYearsEveTime(23999L));

        assertFalse(FestivalService.isHarvestTime(7999L));
        assertTrue(FestivalService.isHarvestTime(8000L));
        assertTrue(FestivalService.isHarvestTime(20000L));
        assertFalse(FestivalService.isHarvestTime(20001L));

        assertTrue(FestivalService.isStarryNightDinnerTime(18000L));
        assertTrue(FestivalService.isStarryNightDinnerTime(5999L));
        assertFalse(FestivalService.isStarryNightDinnerTime(12000L));

        // Canard-Duchêne custom SellValue = 5000L
        CropTestSupport.bindItems();
        Items.HONEY_BOTTLE.builtInRegistryHolder().bindComponents(
                DataComponentMap.builder().set(DataComponents.MAX_STACK_SIZE, 16).build());
        ItemStack wine = FestivalService.createCanardDucheneGift();
        assertEquals(5000L, PlayerShipping.testPrice(wine));
        assertEquals(5000L, ShippingPrices.INSTANCE.price(wine));
        assertEquals("Canard-Duchêne", wine.get(DataComponents.CUSTOM_NAME).getString());
        assertEquals(5000L, wine.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY)
                .copyTag().getLongOr(HfCore.SELL_VALUE_TAG, 0L));

        // Next New Year target tick (1 tick before Spring 1 of year + 1)
        CalendarDate winter30Y1 = CalendarDate.of(30, Season.WINTER, 1, 30);
        long target = WorldCalendar.nextNewYearEveLastTick(winter30Y1);
        CalendarDate targetDate = CalendarDate.fromTicks(target, 30);
        CalendarDate nextTickDate = CalendarDate.fromTicks(target + 1L, 30);
        assertEquals(Season.WINTER, targetDate.season());
        assertEquals(30, targetDate.day());
        assertEquals(1L, targetDate.year());
        assertEquals(Season.SPRING, nextTickDate.season());
        assertEquals(1, nextTickDate.day());
        assertEquals(2L, nextTickDate.year());
    }

    @Test
    void festivalPotAssetsHarvestOverlayAndTranslationsAreValidAndComplete() throws Exception {
        Path root = findProjectRoot();
        Path refTex = root.resolve("reference/original-1.12.2/src/main/resources/assets/harvestfestival/textures/blocks");
        Path dstTex = root.resolve("src/main/resources/assets/harvestfestival/textures/block");
        for (String name : List.of("festival_pot_bottom.png", "festival_pot_side.png", "festival_pot_top.png")) {
            Path src = refTex.resolve(name);
            Path dst = dstTex.resolve(name);
            assertTrue(Files.isRegularFile(src));
            assertTrue(Files.isRegularFile(dst));
            assertEquals(sha256(src), sha256(dst), "SHA-256 mismatch for " + name);
        }

        // Model JSON uses modern block/ paths
        JsonObject model = readJson(root.resolve("src/main/resources/assets/harvestfestival/models/block/festival_pot.json"));
        JsonObject textures = model.getAsJsonObject("textures");
        assertEquals("harvestfestival:block/festival_pot_side", textures.get("texture").getAsString());
        assertEquals("harvestfestival:block/festival_pot_top", textures.get("texture1").getAsString());
        assertEquals("harvestfestival:block/festival_pot_bottom", textures.get("texture2").getAsString());

        // Blockstate / item / loot table exist and parse
        assertNotNull(readJson(root.resolve("src/main/resources/assets/harvestfestival/blockstates/festival_pot.json")));
        assertNotNull(readJson(root.resolve("src/main/resources/assets/harvestfestival/items/festival_pot.json")));
        assertNotNull(readJson(root.resolve("src/main/resources/data/harvestfestival/loot_table/blocks/festival_pot.json")));

        // harvest overlay keeps 24 blocks and places festival_pot at [13,2,14]
        JsonObject harvestOverlayJson = readJson(
                root.resolve("src/main/resources/data/harvestfestival/festival_overlays/harvest.json"));
        FestivalOverlayDefinition harvestOverlay = FestivalOverlayDefinition.CODEC
                .parse(JsonOps.INSTANCE, harvestOverlayJson).getOrThrow();
        assertEquals(24, harvestOverlay.template().blocks().size());
        boolean hasPotAtCenter = harvestOverlay.template().blocks().stream()
                .anyMatch(e -> e.pos().equals(FestivalService.HARVEST_POT_OFFSET)
                        && e.state().getBlock() == harvestfestival.quests.QuestContent.FESTIVAL_POT.get());
        assertTrue(hasPotAtCenter, "Expected harvestfestival:festival_pot at [13,2,14] in harvest overlay");

        // festival_pot must NOT be in protected_blocks (otherwise overlay cleanup cannot remove it)
        Path protectedPath = root.resolve("src/main/resources/data/harvestfestival/tags/block/protected_blocks.json");
        if (Files.isRegularFile(protectedPath)) {
            String protectedText = Files.readString(protectedPath, StandardCharsets.UTF_8);
            assertFalse(protectedText.contains("festival_pot"), "festival_pot must not be in protected_blocks");
        }

        // Translation parity & no legacy NPC names
        JsonObject enUs = readJson(root.resolve("src/main/resources/assets/harvestfestival/lang/en_us.json"));
        JsonObject ptBr = readJson(root.resolve("src/main/resources/assets/harvestfestival/lang/pt_br.json"));
        List<String> keys = List.of(
                "block.harvestfestival.festival_pot",
                "harvestfestival.festival.scheduled",
                "harvestfestival.festival.new_years.option",
                "harvestfestival.quest.festival.new.years.riceballs",
                "harvestfestival.quest.festival.new.years.rice",
                "harvestfestival.quest.festival.new.years.gold",
                "harvestfestival.quest.festival.new.years.wine",
                "harvestfestival.quest.festival.new.years.eve.question",
                "harvestfestival.quest.festival.new.years.eve.option1",
                "harvestfestival.script.new.years.eve.intro",
                "harvestfestival.script.new.years.eve.5",
                "harvestfestival.script.new.years.eve.4",
                "harvestfestival.script.new.years.eve.3",
                "harvestfestival.script.new.years.eve.2",
                "harvestfestival.script.new.years.eve.1",
                "harvestfestival.script.new.years.eve.0",
                "harvestfestival.quest.festival.harvest.ready",
                "harvestfestival.quest.festival.harvest.yes",
                "harvestfestival.festival.harvest.pot.added",
                "harvestfestival.festival.harvest.pot.already",
                "harvestfestival.festival.harvest.pot.status",
                "harvestfestival.festival.harvest.pot.finished",
                "harvestfestival.quest.festival.harvest.decide.1",
                "harvestfestival.quest.festival.harvest.decide.2",
                "harvestfestival.quest.festival.harvest.decide.3",
                "harvestfestival.quest.festival.harvest.decide.4",
                "harvestfestival.quest.festival.harvest.decide.5",
                "harvestfestival.quest.festival.harvest.decide.6",
                "harvestfestival.quest.festival.harvest.decide.7",
                "harvestfestival.quest.festival.harvest.decide.8",
                "harvestfestival.quest.festival.harvest.decide.9",
                "harvestfestival.quest.festival.harvest.decide.10",
                "harvestfestival.quest.festival.starry.night.invite",
                "harvestfestival.quest.festival.starry.night.ready",
                "harvestfestival.quest.festival.starry.night.go",
                "harvestfestival.festival.starry_night.wait_option",
                "harvestfestival.festival.starry_night.invited",
                "harvestfestival.festival.starry_night.wait_evening",
                "harvestfestival.festival.starry_night.welcome",
                "harvestfestival.festival.starry_night.goodbye");
        for (String key : keys) {
            assertTrue(enUs.has(key), "Missing en_us key: " + key);
            assertTrue(ptBr.has(key), "Missing pt_br key: " + key);
            String ptVal = ptBr.get(key).getAsString();
            assertFalse(ptVal.isBlank(), "Blank pt_br key: " + key);
            for (String legacy : LEGACY_NAMES) {
                assertFalse(ptVal.contains(legacy), "Legacy NPC name " + legacy + " found in " + key);
            }
        }
    }

    private static Map<Identifier, FestivalDefinition> loadAllFestivals() throws Exception {
        Path dir = findProjectRoot().resolve("src/main/resources/data/harvestfestival/festivals");
        Map<Identifier, FestivalDefinition> out = new LinkedHashMap<>();
        for (String name : FESTIVAL_IDS) {
            JsonObject json = readJson(dir.resolve(name + ".json"));
            FestivalDefinition def = FestivalDefinition.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
            out.put(def.id(), def);
        }
        return out;
    }

    private static JsonObject readJson(Path path) throws Exception {
        try (var reader = new InputStreamReader(Files.newInputStream(path), StandardCharsets.UTF_8)) {
            JsonElement elem = JsonParser.parseReader(reader);
            return elem.getAsJsonObject();
        }
    }

    private static String sha256(Path path) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(path)));
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(HfCore.MOD_ID, path);
    }

    private static Path findProjectRoot() {
        Path dir = Path.of("").toAbsolutePath().normalize();
        while (dir != null) {
            if (Files.isDirectory(dir.resolve("reference/original-1.12.2"))
                    && Files.isDirectory(dir.resolve("src/main/resources"))) {
                return dir;
            }
            dir = dir.getParent();
        }
        fail("Could not locate project root");
        return null;
    }
}
