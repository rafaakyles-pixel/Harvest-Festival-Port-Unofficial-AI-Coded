package harvestfestival;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import harvestfestival.animals.AnimalSpecies;
import harvestfestival.animals.AnimalStats;
import harvestfestival.calendar.Season;
import harvestfestival.core.HfCore;
import harvestfestival.core.SizeableSize;
import harvestfestival.crops.CropTestSupport;
import harvestfestival.npcs.NpcDefinition;
import harvestfestival.quests.AnimalContestService;
import harvestfestival.quests.AnimalContestService.ContestEntry;
import harvestfestival.quests.AnimalContestService.ContestKind;
import harvestfestival.quests.AnimalContestService.ContestPlace;
import harvestfestival.quests.AnimalContestService.ScoredEntry;
import harvestfestival.quests.QuestWorldBridge;
import harvestfestival.quests.QuestWorldBridge.ContestAnimalSnapshot;
import harvestfestival.quests.QuestWorldBridge.ContestSpecies;
import harvestfestival.shipping.PlayerShipping;
import harvestfestival.shipping.ShippingPrices;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.DayOfWeek;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AnimalContestTest {
    private static final List<String> LEGACY_NAMES = List.of(
            "Déborah", "Jéssica", "Jonas", "Mônica", "Rafael", "Gustavo", "Helena", "Clara");

    @Test
    void animalStatsWithGoldenMarksContestWinnerAndRoundTripsCodec() {
        AnimalStats normal = AnimalStats.createDefault(AnimalSpecies.COW, UUID.randomUUID());
        assertFalse(normal.golden());
        AnimalStats golden = normal.withGolden();
        assertTrue(golden.golden());
        assertSame(golden, golden.withGolden());
        assertSame(AnimalStats.UNMANAGED, AnimalStats.UNMANAGED.withGolden());

        Tag encoded = AnimalStats.CODEC.encodeStart(NbtOps.INSTANCE, golden).getOrThrow();
        AnimalStats decoded = AnimalStats.CODEC.parse(NbtOps.INSTANCE, encoded).getOrThrow();
        assertTrue(decoded.golden());
    }

    @Test
    void scoringTiersRankingTimeWindowAndPrizesMatchReference() {
        // Time window 6000..18000
        assertFalse(AnimalContestService.isContestTime(5999L));
        assertTrue(AnimalContestService.isContestTime(6000L));
        assertTrue(AnimalContestService.isContestTime(12000L));
        assertTrue(AnimalContestService.isContestTime(18000L));
        assertFalse(AnimalContestService.isContestTime(18001L));

        // Livestock (COW / SHEEP): +1000 eaten +3000 treat +3000 clean +2000 loved = +9000 max
        ContestAnimalSnapshot perfectCow = new ContestAnimalSnapshot(
                UUID.randomUUID(), "Daisy", 18000, true, true, true, true, true, false);
        assertEquals(27000, AnimalContestService.computeScore(perfectCow));
        assertEquals(9, AnimalContestService.judgeTextTier(27000));

        // Sick penalty: -25000
        ContestAnimalSnapshot sickCow = new ContestAnimalSnapshot(
                UUID.randomUUID(), "Sick", 5000, true, false, false, false, false, true);
        assertEquals(-20000, AnimalContestService.computeScore(sickCow));
        assertEquals(0, AnimalContestService.judgeTextTier(-20000));

        // Poultry (CHICKEN): +1000 eaten +5000 treat +3000 loved = +9000 max
        ContestAnimalSnapshot perfectChicken = new ContestAnimalSnapshot(
                UUID.randomUUID(), "Nugget", 18000, false, true, true, false, true, false);
        assertEquals(27000, AnimalContestService.computeScore(perfectChicken));
        assertEquals(9, AnimalContestService.judgeTextTier(99999));

        // Place bonuses
        assertEquals(2500, ContestPlace.FIRST.happiness);
        assertEquals(1000, ContestPlace.SECOND.happiness);
        assertEquals(250, ContestPlace.THIRD.happiness);

        // Ranking descending with stall tie-break
        ScoredEntry e1 = new ScoredEntry(new ContestEntry(1, Optional.of(UUID.randomUUID()), Optional.empty(), UUID.randomUUID(), "A", false), 5000, "A");
        ScoredEntry e2 = new ScoredEntry(new ContestEntry(2, Optional.empty(), Optional.of(id("yulif")), UUID.randomUUID(), "B", true), 15000, "B");
        ScoredEntry e3 = new ScoredEntry(new ContestEntry(3, Optional.empty(), Optional.of(id("jade")), UUID.randomUUID(), "C", true), 15000, "C");
        ScoredEntry e4 = new ScoredEntry(new ContestEntry(4, Optional.empty(), Optional.of(id("jenni")), UUID.randomUUID(), "D", true), 9000, "D");
        List<ScoredEntry> ranked = AnimalContestService.rankEntries(List.of(e1, e2, e3, e4));
        assertEquals(List.of("B", "C", "D", "A"), ranked.stream().map(ScoredEntry::animalName).toList());

        // Prizes (including Cashmere Sweater SellValue = 3000L + white dye)
        CropTestSupport.bindItems();
        Items.LEATHER_CHESTPLATE.builtInRegistryHolder().bindComponents(
                DataComponentMap.builder().set(DataComponents.MAX_STACK_SIZE, 1).build());
        Items.MUSHROOM_STEW.builtInRegistryHolder().bindComponents(
                DataComponentMap.builder().set(DataComponents.MAX_STACK_SIZE, 1).build());
        Items.WHEAT.builtInRegistryHolder().bindComponents(
                DataComponentMap.builder().set(DataComponents.MAX_STACK_SIZE, 64).build());

        ItemStack sweater = AnimalContestService.createCashmereSweater();
        assertEquals(Items.LEATHER_CHESTPLATE, sweater.getItem());
        assertEquals("Cashmere Sweater", sweater.get(DataComponents.CUSTOM_NAME).getString());
        assertEquals(0xFFFFFF, sweater.get(DataComponents.DYED_COLOR).rgb());
        assertEquals(3000L, PlayerShipping.testPrice(sweater));
        assertEquals(3000L, ShippingPrices.INSTANCE.price(sweater));

        QuestWorldBridge stubBridge = new QuestWorldBridge() {
            @Override public Optional<TownRef> resolveTown(ServerLevel level, BlockPos pos) { return Optional.empty(); }
            @Override public List<UUID> allTownIds(ServerLevel level) { return List.of(); }
            @Override public boolean townHasInhabitant(ServerLevel level, UUID townId, Identifier npcId) { return false; }
            @Override public boolean townHasAllBuiltBuildings(ServerLevel level, UUID townId, List<Identifier> buildingIds) { return false; }
            @Override public TownBoardState getTownBoardState(ServerLevel level, UUID townId) { return TownBoardState.EMPTY; }
            @Override public void setTownBoardState(ServerLevel level, UUID townId, TownBoardState state) {}
            @Override public List<Identifier> collectableCropsForSeason(Season season) { return List.of(); }
            @Override public List<Identifier> shippableCropsForSeason(Season season) { return List.of(); }
            @Override public ItemStack createToolReward(boolean wood, boolean silver) { return ItemStack.EMPTY; }
            @Override public ItemStack createSizeableReward(ContestSpecies species, SizeableSize size, int count) {
                return new ItemStack(Items.WHEAT, count);
            }
        };
        assertEquals(3, AnimalContestService.createPrize(ContestKind.CHICKEN, ContestPlace.FIRST, stubBridge).getCount());
        assertEquals(2, AnimalContestService.createPrize(ContestKind.CHICKEN, ContestPlace.SECOND, stubBridge).getCount());
        assertEquals(1, AnimalContestService.createPrize(ContestKind.CHICKEN, ContestPlace.THIRD, stubBridge).getCount());
        assertEquals(3, AnimalContestService.createPrize(ContestKind.COW, ContestPlace.FIRST, stubBridge).getCount());
        assertEquals(2, AnimalContestService.createPrize(ContestKind.COW, ContestPlace.SECOND, stubBridge).getCount());
        assertEquals(Items.WHEAT, AnimalContestService.createPrize(ContestKind.COW, ContestPlace.THIRD, stubBridge).getItem());
        assertEquals(Items.LEATHER_CHESTPLATE, AnimalContestService.createPrize(ContestKind.SHEEP, ContestPlace.FIRST, stubBridge).getItem());
        assertEquals(Items.MUSHROOM_STEW, AnimalContestService.createPrize(ContestKind.SHEEP, ContestPlace.SECOND, stubBridge).getItem());
        assertEquals(Items.WHEAT, AnimalContestService.createPrize(ContestKind.SHEEP, ContestPlace.THIRD, stubBridge).getItem());
    }

    @Test
    void allScheduledNpcsGatherAtParkForChickenFestivalAndTranslationsMatch() throws Exception {
        Path root = findProjectRoot();
        JsonObject parkJson = readJson(root.resolve("src/main/resources/data/harvestfestival/buildings/festivals.json"));
        Set<String> parkAnchors = new HashSet<>();
        for (JsonElement elem : parkJson.getAsJsonObject("template").getAsJsonArray("anchors")) {
            parkAnchors.add(elem.getAsJsonObject().get("name").getAsString());
        }

        Path npcDir = root.resolve("src/main/resources/data/harvestfestival/npcs/harvestfestival");
        int scheduledCount = 0;
        String ashleeAnchor = "";
        try (var stream = Files.list(npcDir)) {
            for (Path file : stream.filter(p -> p.toString().endsWith(".json")).sorted().toList()) {
                NpcDefinition def = NpcDefinition.CODEC.parse(JsonOps.INSTANCE, readJson(file)).getOrThrow();
                if (def.schedule().isEmpty()) {
                    continue;
                }
                scheduledCount++;
                var schedule = def.schedule().get();
                var during = schedule.resolve(Season.SUMMER, DayOfWeek.TUESDAY, 10000L, Optional.of(id("chicken")));
                assertTrue(during.isPresent(), "Missing chicken target for " + def.id());
                assertTrue(parkAnchors.contains(during.get().location()),
                        "Invalid park anchor '" + during.get().location() + "' for " + def.id());
                if (def.id().equals(id("ashlee"))) {
                    ashleeAnchor = during.get().location();
                }
                var after = schedule.resolve(Season.SUMMER, DayOfWeek.TUESDAY, 18000L, Optional.of(id("chicken")));
                assertTrue(after.isPresent());
                assertEquals(schedule.defaultTarget().orElseThrow().location(), after.get().location());
            }
        }
        assertEquals(17, scheduledCount);
        assertEquals("festival.sheep.jim", ashleeAnchor);

        // Translation parity & no legacy NPC names
        JsonObject enUs = readJson(root.resolve("src/main/resources/assets/harvestfestival/lang/en_us.json"));
        JsonObject ptBr = readJson(root.resolve("src/main/resources/assets/harvestfestival/lang/pt_br.json"));
        for (String commonKey : List.of("harvestfestival.contest.entered", "harvestfestival.contest.no_other")) {
            assertHasValidPair(enUs, ptBr, commonKey);
        }
        for (ContestKind kind : ContestKind.values()) {
            String p = kind.prefix;
            for (String suffix : List.of("how", "ready", "yes", "change", "start", "explain", "none", "selected", "judging")) {
                assertHasValidPair(enUs, ptBr, "harvestfestival.quest.festival." + p + "." + suffix);
            }
            for (String suffix : List.of("judge", "judge.none", "finish", "winner")) {
                assertHasValidPair(enUs, ptBr, "harvestfestival.script." + p + "." + suffix);
            }
            for (int tier = 0; tier <= 9; tier++) {
                assertHasValidPair(enUs, ptBr, "harvestfestival.script." + p + ".judge." + tier);
            }
        }
    }

    private static void assertHasValidPair(JsonObject enUs, JsonObject ptBr, String key) {
        assertTrue(enUs.has(key), "Missing en_us key: " + key);
        assertTrue(ptBr.has(key), "Missing pt_br key: " + key);
        String pt = ptBr.get(key).getAsString();
        assertFalse(pt.isBlank(), "Blank pt_br key: " + key);
        for (String legacy : LEGACY_NAMES) {
            assertFalse(pt.contains(legacy), "Legacy NPC name " + legacy + " found in " + key);
        }
    }

    private static JsonObject readJson(Path path) throws Exception {
        try (var reader = new InputStreamReader(Files.newInputStream(path), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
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
