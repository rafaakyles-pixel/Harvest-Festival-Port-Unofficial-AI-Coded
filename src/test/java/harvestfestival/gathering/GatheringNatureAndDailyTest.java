package harvestfestival.gathering;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import harvestfestival.calendar.Season;
import harvestfestival.town.Town;
import harvestfestival.town.TownBuildingRecord;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Rotation;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class GatheringNatureAndDailyTest {
    private static final List<String> NATURE_IDS = List.of(
            "matsutake", "bamboo", "mint", "chamomile", "lavender");

    private static final Map<String, Long> EXPECTED_PRICES = Map.of(
            "matsutake", 350L,
            "bamboo", 50L,
            "mint", 20L,
            "chamomile", 30L,
            "lavender", 40L);

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        for (var nature : GatheringContent.ALL_NATURE) {
            nature.get().asItem().builtInRegistryHolder()
                    .bindComponents(DataComponentMap.builder().set(DataComponents.MAX_STACK_SIZE, 64).build());
        }
    }

    @Test
    void blockNatureVariantsHaveExpectedDropsPricesTagsGiftsNonEdibilityAssetsAndTranslations() throws Exception {
        assertEquals(5, GatheringContent.ALL_NATURE.size());
        assertEquals(NATURE_IDS, GatheringContent.ALL_NATURE.stream()
                .map(b -> BuiltInRegistries.BLOCK.getKey(b.get()).getPath()).toList());

        // Hitbox matches original BlockNature.GRASS_AABB (0.3..0.7 x 0..0.6)
        var bounds = HfNatureBlock.SHAPE.bounds();
        assertEquals(0.3D, bounds.minX, 1e-6);
        assertEquals(0.0D, bounds.minY, 1e-6);
        assertEquals(0.3D, bounds.minZ, 1e-6);
        assertEquals(0.7D, bounds.maxX, 1e-6);
        assertEquals(0.6D, bounds.maxY, 1e-6);
        assertEquals(0.7D, bounds.maxZ, 1e-6);

        JsonObject en = readJson("assets/harvestfestival/lang/en_us.json");
        JsonObject pt = readJson("assets/harvestfestival/lang/pt_br.json");

        for (var blockHolder : GatheringContent.ALL_NATURE) {
            String id = BuiltInRegistries.BLOCK.getKey(blockHolder.get()).getPath();
            ItemStack stack = new ItemStack(blockHolder.get().asItem());
            // Faithful to original 1.12.2 BlockNature: non-edible directly
            assertNull(stack.get(DataComponents.FOOD), id + " must not be directly edible");

            assertResourceExists("assets/harvestfestival/textures/block/" + id + ".png");
            assertResourceExists("assets/harvestfestival/blockstates/" + id + ".json");
            assertResourceExists("assets/harvestfestival/models/block/" + id + ".json");
            assertResourceExists("assets/harvestfestival/models/item/" + id + ".json");
            assertResourceExists("assets/harvestfestival/items/" + id + ".json");

            JsonObject loot = readJson("data/harvestfestival/loot_table/blocks/" + id + ".json");
            String droppedItem = loot.getAsJsonArray("pools").get(0).getAsJsonObject()
                    .getAsJsonArray("entries").get(0).getAsJsonObject().get("name").getAsString();
            assertEquals("harvestfestival:" + id, droppedItem);

            JsonObject priceJson = readJson("data/harvestfestival/shipping_prices/items/harvestfestival/" + id + ".json");
            assertEquals(EXPECTED_PRICES.get(id).longValue(), priceJson.get("price").getAsLong(), id);

            assertTrue(en.has("block.harvestfestival." + id), "Missing en_us block." + id);
            assertTrue(pt.has("block.harvestfestival." + id), "Missing pt_br block." + id);
            assertTrue(en.has("item.harvestfestival." + id), "Missing en_us item." + id);
            assertTrue(pt.has("item.harvestfestival." + id), "Missing pt_br item." + id);
        }

        // Tags: nature, gathering_spawn_soil, and gift categories (HFGiftsGathering.java)
        List<String> fullNatureIds = NATURE_IDS.stream().map(id -> "harvestfestival:" + id).toList();
        assertTagContains("data/harvestfestival/tags/block/nature.json", fullNatureIds);
        assertTagContains("data/harvestfestival/tags/item/nature.json", fullNatureIds);
        assertTagContains("data/harvestfestival/tags/block/gathering_spawn_soil.json", List.of("minecraft:grass_block"));
        assertTagContains("data/harvestfestival/tags/item/gifts/vegetable.json", List.of("harvestfestival:bamboo"));
        assertTagContains("data/harvestfestival/tags/item/gifts/mushroom.json", List.of("harvestfestival:matsutake"));
        assertTagContains("data/harvestfestival/tags/item/gifts/herb.json",
                List.of("harvestfestival:chamomile", "harvestfestival:mint", "harvestfestival:lavender"));

        // Specific NPC gift overrides (GiftsJade/Candice/Jamie/Tiberius)
        assertGiftOverride("jade", "harvestfestival:lavender", "awesome");
        assertGiftOverride("candice", "harvestfestival:lavender", "dislike");
        assertGiftOverride("jamie", "harvestfestival:matsutake", "terrible");
        assertGiftOverride("tiberius", "harvestfestival:bamboo", "bad");
    }

    @Test
    void gatheringRegistryLoadsExactSeasonalTablesAndIsolatesInvalidEntries() throws Exception {
        Optional<Resource> settingsRes = Optional.of(classpathResource("data/harvestfestival/gathering/settings.json"));
        Map<Identifier, Resource> spawnFiles = new LinkedHashMap<>();
        for (String name : List.of("spring", "summer", "autumn", "winter", "all_seasons")) {
            spawnFiles.put(
                    Identifier.parse("harvestfestival:gathering/spawns/" + name + ".json"),
                    classpathResource("data/harvestfestival/gathering/spawns/" + name + ".json"));
        }

        List<String> warnings = new ArrayList<>();
        GatheringRegistry.Table table = GatheringRegistry.read(
                settingsRes,
                spawnFiles,
                id -> BuiltInRegistries.BLOCK.containsKey(id),
                warnings::add);
        assertTrue(warnings.isEmpty(), () -> "Unexpected gathering load warnings: " + warnings);

        // Modo A defaults in settings.json
        assertEquals(48, table.settings().minDistance());
        assertEquals(512, table.settings().maxDistance());
        assertEquals(256, table.settings().maxActive());
        assertEquals(24, table.settings().dailySpawns());
        assertEquals(4, table.settings().maxPerChunk());
        assertEquals(10, table.settings().seasonalMaxAgeDays());
        assertEquals(2048, table.settings().maxAttempts());

        // Every season sums to exactly 256.0 (64 seasonal + 192 common), faithful to HFGathering.java
        for (Season season : Season.values()) {
            assertEquals(256.0D, table.pool(season).totalWeight(), 1e-6, "Total weight for " + season);
            assertTrue(table.hasAnyEntries(season));
            assertTrue(table.pickRandom(season, RandomSource.create(123L)).isPresent());
        }

        // Verify seasonal exclusivity & isSeasonalBlock / isAllowedInSeason helpers
        assertTrue(containsBlock(table, Season.SPRING, "harvestfestival:bamboo"));
        assertFalse(containsBlock(table, Season.SUMMER, "harvestfestival:bamboo"));
        assertTrue(containsBlock(table, Season.SUMMER, "harvestfestival:pinkcat_flower"));
        assertFalse(containsBlock(table, Season.AUTUMN, "harvestfestival:pinkcat_flower"));
        assertTrue(containsBlock(table, Season.AUTUMN, "harvestfestival:matsutake"));
        assertFalse(containsBlock(table, Season.SPRING, "harvestfestival:matsutake"));
        assertTrue(containsBlock(table, Season.WINTER, "harvestfestival:lavender"));
        assertFalse(containsBlock(table, Season.WINTER, "harvestfestival:weed"));
        assertTrue(containsBlock(table, Season.WINTER, "harvestfestival:branch_small"));
        assertTrue(containsBlock(table, Season.WINTER, "harvestfestival:boulder_large"));

        for (String seasonalId : List.of("mint", "lavender", "matsutake", "bamboo", "weed", "moondrop_flower")) {
            assertTrue(table.isSeasonalBlock(Identifier.parse("harvestfestival:" + seasonalId)),
                    seasonalId + " should be classified as seasonal");
        }
        for (String commonId : List.of("branch_small", "stump_large", "stone_medium", "boulder_large")) {
            Identifier id = Identifier.parse("harvestfestival:" + commonId);
            assertFalse(table.isSeasonalBlock(id), commonId + " should be classified as all-season");
            for (Season s : Season.values()) {
                assertTrue(table.isAllowedInSeason(id, s), commonId + " must be allowed in " + s);
            }
        }
        assertTrue(table.isAllowedInSeason(Identifier.parse("harvestfestival:mint"), Season.SPRING));
        assertFalse(table.isAllowedInSeason(Identifier.parse("harvestfestival:mint"), Season.WINTER));
        assertTrue(table.isAllowedInSeason(Identifier.parse("harvestfestival:lavender"), Season.WINTER));
        assertFalse(table.isAllowedInSeason(Identifier.parse("harvestfestival:lavender"), Season.SPRING));

        // Invalid entries are isolated with warnings without discarding valid siblings
        Map<Identifier, Resource> mixed = new LinkedHashMap<>();
        mixed.put(Identifier.parse("harvestfestival:gathering/spawns/01_ok.json"), jsonResource("""
                {
                  "seasons": ["spring"],
                  "entries": [
                    { "block": "harvestfestival:mint", "weight": 10.0 },
                    { "block": "harvestfestival:nonexistent_block", "weight": 5.0 },
                    { "block": "harvestfestival:bamboo", "weight": 0.0 }
                  ]
                }
                """));
        mixed.put(Identifier.parse("harvestfestival:gathering/spawns/02_broken.json"), jsonResource("{"));

        List<String> mixedWarnings = new ArrayList<>();
        GatheringRegistry.Table mixedTable = GatheringRegistry.read(
                Optional.empty(), mixed, id -> BuiltInRegistries.BLOCK.containsKey(id), mixedWarnings::add);
        assertEquals(3, mixedWarnings.size());
        assertEquals(10.0D, mixedTable.pool(Season.SPRING).totalWeight(), 1e-6);
        assertEquals(0.0D, mixedTable.pool(Season.SUMMER).totalWeight(), 1e-6);
        assertFalse(mixedTable.hasAnyEntries(Season.SUMMER));
    }

    @Test
    void gatheringDailyModoAPersistsPrunesCapsRefillsCleansBySeasonAndAgesSeasonalOnly() {
        UUID townId = UUID.randomUUID();
        BlockPos center = new BlockPos(0, 64, 0);
        BlockPos buildingOrigin = new BlockPos(10, 64, 10);
        Town town = new Town(
                townId,
                center,
                Map.of(),
                Map.of(),
                List.of(new TownBuildingRecord(
                        Identifier.parse("harvestfestival:carpenter"), buildingOrigin, Rotation.NONE, true)));

        Identifier mintId = Identifier.parse("harvestfestival:mint");
        Identifier lavenderId = Identifier.parse("harvestfestival:lavender");
        Identifier branchId = Identifier.parse("harvestfestival:branch_small");
        Identifier stoneId = Identifier.parse("minecraft:stone");

        EnumMap<Season, GatheringRegistry.WeightedPool> pools = new EnumMap<>(Season.class);
        GatheringRegistry.WeightedPool.Builder springBuilder = new GatheringRegistry.WeightedPool.Builder();
        springBuilder.add(mintId, 10.0D);
        springBuilder.add(branchId, 10.0D);
        pools.put(Season.SPRING, springBuilder.build());
        GatheringRegistry.WeightedPool.Builder summerBuilder = new GatheringRegistry.WeightedPool.Builder();
        summerBuilder.add(mintId, 10.0D);
        summerBuilder.add(branchId, 10.0D);
        pools.put(Season.SUMMER, summerBuilder.build());
        GatheringRegistry.WeightedPool.Builder autumnBuilder = new GatheringRegistry.WeightedPool.Builder();
        autumnBuilder.add(mintId, 10.0D);
        autumnBuilder.add(branchId, 10.0D);
        pools.put(Season.AUTUMN, autumnBuilder.build());
        GatheringRegistry.WeightedPool.Builder winterBuilder = new GatheringRegistry.WeightedPool.Builder();
        winterBuilder.add(lavenderId, 10.0D);
        winterBuilder.add(branchId, 10.0D);
        pools.put(Season.WINTER, winterBuilder.build());

        // Small deterministic settings to verify caps and decay
        GatheringSettings settings = new GatheringSettings(48, 200, 10, 4, 2, 10, 800);
        GatheringRegistry.Table table = new GatheringRegistry.Table(settings, pools);

        FakeWorldOps world = new FakeWorldOps();
        world.loadArea(-96, 96, -96, 96);

        // Intact seasonal mint spawned on cycle 10
        BlockPos intactMintPos = new BlockPos(60, 64, 0);
        world.blocks.put(intactMintPos, mintId);
        // Intact all-season branch spawned on cycle 10
        BlockPos intactBranchPos = new BlockPos(62, 64, 0);
        world.blocks.put(intactBranchPos, branchId);
        // Player-replaced block -> must be pruned without erasing cobblestone/stone
        BlockPos replacedPos = new BlockPos(64, 64, 0);
        world.blocks.put(replacedPos, stoneId);
        // Unloaded location -> must be preserved without touching chunk and count toward caps
        BlockPos unloadedPos = new BlockPos(150, 64, 150);

        GatheringSavedData savedData = new GatheringSavedData();
        savedData.setLocationsFor(townId, List.of(
                new GatheringLocation(intactMintPos, mintId, 10L, true),
                new GatheringLocation(intactBranchPos, branchId, 10L, false),
                new GatheringLocation(replacedPos, mintId, 10L, true),
                new GatheringLocation(unloadedPos, mintId, 10L, true)));

        // Unloaded town center skips town completely
        world.unloadedOverride.add(center);
        assertTrue(GatheringDaily.processDimension(
                world, savedData, List.of(town), Season.SPRING, table, RandomSource.create(7L), 11L));
        assertEquals(4, savedData.locationsFor(townId).size());
        assertEquals(mintId, world.blocks.get(intactMintPos));

        // Same cycle 11 is idempotent even after loading town center
        world.unloadedOverride.remove(center);
        assertFalse(GatheringDaily.processDimension(
                world, savedData, List.of(town), Season.SPRING, table, RandomSource.create(7L), 11L));
        assertEquals(4, savedData.locationsFor(townId).size());

        // Cycle 12 (same season SPRING):
        // - intact mint & branch MUST STAY (not wiped!)
        // - replacedPos pruned without erasing stone
        // - unloadedPos preserved without force-load
        // - refills up to dailySpawns=4 (total = 3 retained + 4 new = 7 <= maxActive=10)
        // - respects maxPerChunk=2
        assertTrue(GatheringDaily.processDimension(
                world, savedData, List.of(town), Season.SPRING, table, RandomSource.create(42L), 12L));
        assertEquals(mintId, world.blocks.get(intactMintPos), "Intact mint must persist on next day");
        assertEquals(branchId, world.blocks.get(intactBranchPos), "Intact branch must persist on next day");
        assertEquals(stoneId, world.blocks.get(replacedPos), "Player-modified block must never be erased");
        assertTrue(world.touchedUnloaded.isEmpty(), "Must never touch unloaded positions (no force-load)");

        List<GatheringLocation> afterDay12 = savedData.locationsFor(townId);
        assertTrue(afterDay12.contains(new GatheringLocation(unloadedPos, mintId, 10L, true)));
        assertTrue(afterDay12.stream().noneMatch(loc -> loc.pos().equals(replacedPos)));
        assertEquals(7, afterDay12.size(), "Expected 3 retained + 4 gradual daily spawns");

        // Verify chunk cap (<= 2 per chunk) and building distance (>= 48)
        Map<Long, Integer> chunkCounts = new HashMap<>();
        for (GatheringLocation loc : afterDay12) {
            long chunkKey = ChunkPos.pack(loc.pos());
            int count = chunkCounts.merge(chunkKey, 1, Integer::sum);
            assertTrue(count <= settings.maxPerChunk(),
                    "Chunk " + chunkKey + " exceeded maxPerChunk=" + settings.maxPerChunk() + ": " + count);
            if (!loc.pos().equals(unloadedPos)) {
                assertTrue(buildingOrigin.distSqr(loc.pos()) >= 48.0D * 48.0D,
                        "Spawned block too close to building: " + loc.pos());
            }
        }

        // Cycle 13: fills remaining 3 slots to reach maxActive=10 (capped by maxActive, not dailySpawns=4)
        assertTrue(GatheringDaily.processDimension(
                world, savedData, List.of(town), Season.SPRING, table, RandomSource.create(43L), 13L));
        assertEquals(10, savedData.locationsFor(townId).size(), "Population should cap cleanly at maxActive=10");

        // Cycle 14: already at maxActive=10 -> spawns 0 new blocks
        List<GatheringLocation> beforeDay14 = savedData.locationsFor(townId);
        assertTrue(GatheringDaily.processDimension(
                world, savedData, List.of(town), Season.SPRING, table, RandomSource.create(44L), 14L));
        assertEquals(beforeDay14, savedData.locationsFor(townId), "At maxActive, new day must spawn 0 blocks");

        // Codec persistence round-trip preserves spawnedCycle and seasonal
        JsonElement encoded = GatheringSavedData.CODEC.encodeStart(JsonOps.INSTANCE, savedData).getOrThrow();
        GatheringSavedData decoded = GatheringSavedData.CODEC.parse(JsonOps.INSTANCE, encoded).getOrThrow();
        assertEquals(14L, decoded.lastProcessedCycle());
        assertEquals(beforeDay14, decoded.locationsFor(townId));

        // Legacy JSON without spawned_cycle / seasonal decodes cleanly
        JsonObject legacyLocJson = new JsonObject();
        JsonArray posArr = new JsonArray();
        posArr.add(60);
        posArr.add(64);
        posArr.add(0);
        legacyLocJson.add("pos", posArr);
        legacyLocJson.addProperty("block", "harvestfestival:mint");
        GatheringLocation legacyLoc = GatheringLocation.CODEC.parse(JsonOps.INSTANCE, legacyLocJson).getOrThrow();
        assertEquals(0L, legacyLoc.spawnedCycle());
        assertFalse(legacyLoc.seasonal());

        // Cycle 20 (same season SPRING, age of intactMintPos = 20 - 10 = 10 >= seasonalMaxAgeDays=10):
        // - intactMintPos (seasonal) decays and is removed
        // - intactBranchPos (all-season) NEVER decays!
        assertTrue(GatheringDaily.processDimension(
                world, decoded, List.of(town), Season.SPRING, table, RandomSource.create(45L), 20L));
        assertFalse(world.blocks.containsKey(intactMintPos), "Seasonal mint should decay after 10 days");
        assertEquals(branchId, world.blocks.get(intactBranchPos), "All-season branch must NEVER decay by age");

        // Cycle 35 (all-season branch age = 25 days) STILL stays; season switch SPRING -> WINTER cleans remaining seasonal flora
        assertTrue(GatheringDaily.processDimension(
                world, decoded, List.of(town), Season.WINTER, table, RandomSource.create(99L), 35L));
        assertEquals(branchId, world.blocks.get(intactBranchPos), "All-season branch must survive winter transition");
        List<GatheringLocation> afterWinter = decoded.locationsFor(townId);
        // No loaded mint should survive winter
        for (GatheringLocation loc : afterWinter) {
            if (!loc.pos().equals(unloadedPos)) {
                assertNotEquals(mintId, loc.blockId(), "Out-of-season mint must be cleared in winter");
            }
        }
        assertTrue(afterWinter.stream().anyMatch(loc -> loc.blockId().equals(lavenderId)),
                "Winter should begin spawning lavender");
    }

    @Test
    void legacyEntryWithoutSpawnCycleGetsNormalizedOnFirstReconciliationAndThenAges() {
        UUID townId = UUID.randomUUID();
        BlockPos center = new BlockPos(0, 64, 0);
        Town town = new Town(townId, center, Map.of(), Map.of(), List.of());

        Identifier mintId = Identifier.parse("harvestfestival:mint");
        Identifier branchId = Identifier.parse("harvestfestival:branch_small");
        EnumMap<Season, GatheringRegistry.WeightedPool> pools = new EnumMap<>(Season.class);
        GatheringRegistry.WeightedPool.Builder spring = new GatheringRegistry.WeightedPool.Builder();
        spring.add(mintId, 10.0D);
        spring.add(branchId, 10.0D);
        pools.put(Season.SPRING, spring.build());
        for (Season other : List.of(Season.SUMMER, Season.AUTUMN, Season.WINTER)) {
            GatheringRegistry.WeightedPool.Builder b = new GatheringRegistry.WeightedPool.Builder();
            b.add(branchId, 10.0D);
            pools.put(other, b.build());
        }
        GatheringSettings settings = new GatheringSettings(48, 200, 10, 0, 4, 10, 100);
        GatheringRegistry.Table table = new GatheringRegistry.Table(settings, pools);

        FakeWorldOps world = new FakeWorldOps();
        world.loadArea(-80, 80, -80, 80);
        BlockPos pos = new BlockPos(60, 64, 0);
        world.blocks.put(pos, mintId);

        GatheringSavedData saved = new GatheringSavedData();
        saved.setLocationsFor(townId, List.of(new GatheringLocation(pos, mintId))); // legacy: cycle=0, seasonal=false

        GatheringDaily.processDimension(world, saved, List.of(town), Season.SPRING, table, RandomSource.create(1L), 5L);
        assertEquals(List.of(new GatheringLocation(pos, mintId, 5L, true)), saved.locationsFor(townId));
        assertEquals(mintId, world.blocks.get(pos));

        // 10 days later (cycle 15): normalized legacy seasonal entry expires
        GatheringDaily.processDimension(world, saved, List.of(town), Season.SPRING, table, RandomSource.create(1L), 15L);
        assertFalse(world.blocks.containsKey(pos));
        assertTrue(saved.locationsFor(townId).isEmpty());
    }

    private static boolean containsBlock(GatheringRegistry.Table table, Season season, String id) {
        Identifier target = Identifier.parse(id);
        return table.pool(season).entries().stream().anyMatch(e -> e.blockId().equals(target));
    }

    private static void assertGiftOverride(String npc, String itemId, String expectedQuality) throws Exception {
        JsonObject json = readJson("data/harvestfestival/gift_preferences/harvestfestival/" + npc + ".json");
        JsonArray items = json.getAsJsonArray("items");
        boolean matched = false;
        for (JsonElement elem : items) {
            JsonObject obj = elem.getAsJsonObject();
            if (itemId.equals(obj.get("item").getAsString())) {
                assertEquals(expectedQuality, obj.get("quality").getAsString(), npc + " -> " + itemId);
                matched = true;
            }
        }
        assertTrue(matched, "Missing gift preference override for " + npc + ": " + itemId);
    }

    private static void assertTagContains(String path, List<String> expected) throws Exception {
        JsonObject tag = readJson(path);
        List<String> actual = new ArrayList<>();
        for (JsonElement elem : tag.getAsJsonArray("values")) {
            actual.add(elem.isJsonPrimitive() ? elem.getAsString() : elem.getAsJsonObject().get("id").getAsString());
        }
        for (String req : expected) {
            assertTrue(actual.contains(req), "Tag " + path + " missing " + req + " (found: " + actual + ")");
        }
    }

    private static void assertResourceExists(String path) throws Exception {
        try (InputStream in = GatheringNatureAndDailyTest.class.getClassLoader().getResourceAsStream(path)) {
            assertNotNull(in, "Missing resource: " + path);
            assertTrue(in.readAllBytes().length > 0, "Empty resource: " + path);
        }
    }

    private static JsonObject readJson(String path) throws Exception {
        try (InputStream in = GatheringNatureAndDailyTest.class.getClassLoader().getResourceAsStream(path)) {
            assertNotNull(in, "Missing JSON resource: " + path);
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    private static Resource classpathResource(String path) throws Exception {
        try (InputStream in = GatheringNatureAndDailyTest.class.getClassLoader().getResourceAsStream(path)) {
            assertNotNull(in, "Missing resource: " + path);
            byte[] bytes = in.readAllBytes();
            return new Resource((PackResources) null, () -> new ByteArrayInputStream(bytes));
        }
    }

    private static Resource jsonResource(String json) {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        return new Resource((PackResources) null, () -> new ByteArrayInputStream(bytes));
    }

    private static final class FakeWorldOps implements GatheringDaily.WorldOps {
        int minX, maxX, minZ, maxZ;
        final Set<BlockPos> unloadedOverride = new HashSet<>();
        final Set<BlockPos> touchedUnloaded = new HashSet<>();
        final Map<BlockPos, Identifier> blocks = new HashMap<>();

        void loadArea(int minX, int maxX, int minZ, int maxZ) {
            this.minX = minX;
            this.maxX = maxX;
            this.minZ = minZ;
            this.maxZ = maxZ;
        }

        @Override
        public boolean isLoaded(BlockPos pos) {
            if (unloadedOverride.contains(pos)) {
                return false;
            }
            return pos.getX() >= minX && pos.getX() <= maxX && pos.getZ() >= minZ && pos.getZ() <= maxZ;
        }

        @Override
        public Optional<Identifier> getBlockId(BlockPos pos) {
            if (!isLoaded(pos)) touchedUnloaded.add(pos);
            return Optional.ofNullable(blocks.get(pos));
        }

        @Override
        public void setAir(BlockPos pos) {
            if (!isLoaded(pos)) touchedUnloaded.add(pos);
            blocks.remove(pos);
        }

        @Override
        public BlockPos findSurfaceAirPos(int x, int z) {
            return new BlockPos(x, 64, z);
        }

        @Override
        public boolean isValidGround(BlockPos groundPos) {
            if (!isLoaded(groundPos)) touchedUnloaded.add(groundPos);
            return groundPos.getY() == 63;
        }

        @Override
        public boolean isAir(BlockPos pos) {
            if (!isLoaded(pos)) touchedUnloaded.add(pos);
            return !blocks.containsKey(pos);
        }

        @Override
        public boolean canSeeSky(BlockPos pos) {
            if (!isLoaded(pos)) touchedUnloaded.add(pos);
            return true;
        }

        @Override
        public boolean placeBlock(BlockPos pos, Identifier blockId) {
            if (!isLoaded(pos)) touchedUnloaded.add(pos);
            blocks.put(pos.immutable(), blockId);
            return true;
        }
    }
}
