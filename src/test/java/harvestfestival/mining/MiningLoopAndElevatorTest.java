package harvestfestival.mining;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import harvestfestival.calendar.Season;
import harvestfestival.calendar.SeasonService;
import harvestfestival.core.SmashableContract;
import harvestfestival.crops.CropTestSupport;
import harvestfestival.tools.SmashingArea;
import harvestfestival.tools.SmashingToolItem;
import harvestfestival.tools.ToolContent;
import java.awt.image.BufferedImage;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import javax.imageio.ImageIO;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.resources.MultiPackResourceManager;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.tags.TagLoader;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

/** Tests for Fatia 49-B2: MiningDaily, 8 loot conditions + gems/junk tables, manual elevator, and assets. */
class MiningLoopAndElevatorTest {
    @TempDir Path directory;

    @AfterEach
    void tearDown() {
        MineOreRegistry.INSTANCE.reset();
        MineSavedData.clearCache();
        MineChunkGenerator.clearAllCaches();
        MineElevatorManager.clearAll();
        MiningDaily.clearForTest();
        MiningContent.resetObtainedCheck();
        MiningContent.resetElevatorNoteListener();
        MiningContent.resetMiningNoteListener();
        SeasonService.reset();
        SmashableContract.reset();
    }

    @Test
    void miningDailyRegeneratesNodesPreservesStructuresAndPersistsChunkDays() throws Exception {
        CropTestSupport.bindItems();
        loadRealOreTable();

        // Regenerable node classification
        for (OreBlock ore : MiningContent.ALL_ORES.values().stream().map(b -> b.get()).toList()) {
            assertTrue(MiningDaily.isRegenerableNode(ore.defaultBlockState()), ore.toString());
        }
        OreRockBlock rock = assertInstanceOf(OreRockBlock.class, MiningContent.ORE_ROCK.get());
        for (int v = 0; v < OreRockBlock.VARIANT_COUNT; v++) {
            assertTrue(MiningDaily.isRegenerableNode(rock.stateForVariant(v)));
        }
        Block weed = BuiltInRegistries.BLOCK.getOptional(MiningDaily.WEED_BLOCK_ID).orElseThrow();
        assertTrue(MiningDaily.isRegenerableNode(weed.defaultBlockState()));

        // Non-regenerable blocks must NEVER be cleared
        assertFalse(MiningDaily.isRegenerableNode(MiningContent.MINE_PORTAL.get().defaultBlockState()));
        assertFalse(MiningDaily.isRegenerableNode(MiningContent.MINE_LADDER.get().defaultBlockState()));
        assertFalse(MiningDaily.isRegenerableNode(MiningContent.MINE_ELEVATOR.get().defaultBlockState()));
        assertFalse(MiningDaily.isRegenerableNode(MiningContent.MINE_STONE.get().defaultBlockState()));
        assertFalse(MiningDaily.isRegenerableNode(MiningContent.MINE_DIRT.get().defaultBlockState()));
        assertFalse(MiningDaily.isRegenerableNode(Blocks.TORCH.defaultBlockState()));
        assertFalse(MiningDaily.isRegenerableNode(Blocks.CHEST.defaultBlockState()));
        assertFalse(MiningDaily.isRegenerableNode(Blocks.AIR.defaultBlockState()));

        // Build an in-memory 16x256x16 chunk at (0, 0)
        BlockState[][][] grid = new BlockState[16][MineMath.WORLD_HEIGHT][16];
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockState dirt = MiningContent.MINE_DIRT.get().defaultBlockState();
        BlockState stone = MiningContent.MINE_STONE.get().defaultBlockState();
        for (int x = 0; x < 16; x++) {
            for (int y = 0; y < MineMath.WORLD_HEIGHT; y++) {
                for (int z = 0; z < 16; z++) {
                    grid[x][y][z] = air;
                }
            }
        }
        // Floor at y=0 (node layer y=1) covered with mine_dirt except x=15 (mine_stone)
        for (int x = 0; x < 15; x++) {
            for (int z = 0; z < 16; z++) {
                grid[x][0][z] = dirt;
            }
        }
        for (int z = 0; z < 16; z++) {
            grid[15][0][z] = stone;
        }
        // Place old nodes (all 5 rock variants, copper, weed) and preserved structures at y=1
        grid[0][1][0] = rock.stateForVariant(0);
        grid[1][1][0] = rock.stateForVariant(1);
        grid[2][1][0] = rock.stateForVariant(2);
        grid[3][1][0] = rock.stateForVariant(3);
        grid[4][1][0] = rock.stateForVariant(4);
        grid[5][1][0] = MiningContent.ORE_COPPER.get().defaultBlockState();
        grid[6][1][0] = weed.defaultBlockState();
        grid[7][1][0] = MiningContent.MINE_PORTAL.get().defaultBlockState();
        grid[8][1][0] = MiningContent.MINE_LADDER.get().defaultBlockState();
        grid[9][1][0] = MiningContent.MINE_ELEVATOR.get().defaultBlockState();
        grid[10][1][0] = Blocks.TORCH.defaultBlockState();
        grid[11][1][0] = Blocks.CHEST.defaultBlockState();
        // Place a rock on floor y=246 (y=247) as well
        grid[0][246][0] = dirt;
        grid[0][247][0] = rock.stateForVariant(3);

        MiningDaily.ChunkGrid adapter = new MiningDaily.ChunkGrid() {
            @Override public BlockState get(int lx, int y, int lz) { return grid[lx][y][lz]; }
            @Override public void set(int lx, int y, int lz, BlockState state) { grid[lx][y][lz] = state; }
        };

        var stats = MiningDaily.regenerateChunk(0, 0, Season.SPRING, new Random(42L), adapter);
        assertEquals(8, stats.cleared());
        assertTrue(stats.spawned() > 0);

        // Preserved structures remain untouched
        assertTrue(grid[7][1][0].is(MiningContent.MINE_PORTAL.get()));
        assertTrue(grid[8][1][0].is(MiningContent.MINE_LADDER.get()));
        assertTrue(grid[9][1][0].is(MiningContent.MINE_ELEVATOR.get()));
        assertTrue(grid[10][1][0].is(Blocks.TORCH));
        assertTrue(grid[11][1][0].is(Blocks.CHEST));

        // Nothing spawns above mine_stone (x=15)
        for (int z = 0; z < 16; z++) {
            assertTrue(grid[15][1][z].isAir(), "Ore must not spawn over mine_stone");
        }
        // Any spawned OreRockBlock matches deterministic variantForPos
        for (int x = 0; x < 15; x++) {
            for (int z = 0; z < 16; z++) {
                BlockState state = grid[x][1][z];
                if (state.getBlock() instanceof OreRockBlock) {
                    assertEquals(OreRockBlock.variantForPos(new BlockPos(x, 1, z)),
                            state.getValue(OreRockBlock.VARIANT));
                }
            }
        }

        // MineSavedData retrocompat + chunk_regen_days persistence
        var data = new MineSavedData();
        long ck = ChunkPos.pack(2, 5);
        assertEquals(OptionalLong.empty(), data.getChunkRegenDay(ck));
        data.setChunkRegenDay(ck, 7L);
        assertEquals(OptionalLong.of(7L), data.getChunkRegenDay(ck));
        Tag encoded = MineSavedData.CODEC.encodeStart(NbtOps.INSTANCE, data).getOrThrow();
        MineSavedData decoded = MineSavedData.CODEC.parse(NbtOps.INSTANCE, encoded).getOrThrow();
        assertEquals(OptionalLong.of(7L), decoded.getChunkRegenDay(ck));

        // Legacy NBT without chunk_regen_days loads cleanly
        var legacyJson = JsonParser.parseString("{\"portals\":[],\"generated_miners\":[0]}");
        MineSavedData legacy = MineSavedData.CODEC.parse(JsonOps.INSTANCE, legacyJson).getOrThrow();
        assertTrue(legacy.hasGeneratedMiner(0));
        assertEquals(OptionalLong.empty(), legacy.getChunkRegenDay(ck));
    }

    @Test
    void allEightLootConditionsParseRoundTripAndEvaluateAccurately() throws Exception {
        CropTestSupport.bindItems();
        var registry = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        var ops = RegistryOps.create(JsonOps.INSTANCE, registry);

        // 1. from
        var from = parseCondition(ops, "{\"condition\":\"harvestfestival:from\",\"from\":10}");
        assertFalse(from.test(floorContext(registry, 9)));
        assertTrue(from.test(floorContext(registry, 10)));
        assertTrue(from.test(floorContext(registry, 100)));

        // 2. between
        var between = parseCondition(ops, "{\"condition\":\"harvestfestival:between\",\"from\":43,\"to\":84}");
        assertFalse(between.test(floorContext(registry, 42)));
        assertTrue(between.test(floorContext(registry, 43)));
        assertTrue(between.test(floorContext(registry, 84)));
        assertFalse(between.test(floorContext(registry, 85)));

        // 3. between100 (incl. exact multiple of 100 when to == 100)
        var b100 = parseCondition(ops, "{\"condition\":\"harvestfestival:between100\",\"from\":50,\"to\":100}");
        assertFalse(b100.test(floorContext(registry, 49)));
        assertTrue(b100.test(floorContext(registry, 50)));
        assertTrue(b100.test(floorContext(registry, 100)));
        assertFalse(b100.test(floorContext(registry, 101)));
        assertTrue(b100.test(floorContext(registry, 150)));
        assertTrue(b100.test(floorContext(registry, 200)));
        var b100Low = parseCondition(ops, "{\"condition\":\"harvestfestival:between100\",\"from\":1,\"to\":40}");
        assertTrue(b100Low.test(floorContext(registry, 1)));
        assertTrue(b100Low.test(floorContext(registry, 140)));
        assertFalse(b100Low.test(floorContext(registry, 100)));

        // 4. ends
        var ends = parseCondition(ops, "{\"condition\":\"harvestfestival:ends\",\"in\":9}");
        assertTrue(ends.test(floorContext(registry, 9)));
        assertTrue(ends.test(floorContext(registry, 39)));
        assertFalse(ends.test(floorContext(registry, 38)));

        // 5. exact (single int, value array, and values array)
        var exactSingle = parseCondition(ops, "{\"condition\":\"harvestfestival:exact\",\"value\":30}");
        assertTrue(exactSingle.test(floorContext(registry, 30)));
        assertFalse(exactSingle.test(floorContext(registry, 31)));
        var exactValArray = parseCondition(ops, "{\"condition\":\"harvestfestival:exact\",\"value\":[10,20,30]}");
        assertTrue(exactValArray.test(floorContext(registry, 20)));
        assertFalse(exactValArray.test(floorContext(registry, 25)));
        var exactValuesArray = parseCondition(ops, "{\"condition\":\"harvestfestival:exact\",\"values\":[5,15]}");
        assertTrue(exactValuesArray.test(floorContext(registry, 15)));
        assertFalse(exactValuesArray.test(floorContext(registry, 10)));
        // Round-trip
        JsonElement exactEncoded = LootItemCondition.DIRECT_CODEC.encodeStart(ops, exactValuesArray).getOrThrow();
        assertTrue(LootItemCondition.DIRECT_CODEC.parse(ops, exactEncoded).getOrThrow().test(floorContext(registry, 5)));

        // 6. multiple (normal, reverse, of=0)
        var mult = parseCondition(ops, "{\"condition\":\"harvestfestival:multiple\",\"of\":10}");
        assertTrue(mult.test(floorContext(registry, 110)));
        assertFalse(mult.test(floorContext(registry, 111)));
        var multRev = parseCondition(ops, "{\"condition\":\"harvestfestival:multiple\",\"of\":10,\"reverse\":true}");
        assertFalse(multRev.test(floorContext(registry, 110)));
        assertTrue(multRev.test(floorContext(registry, 111)));
        var multZero = parseCondition(ops, "{\"condition\":\"harvestfestival:multiple\",\"of\":0}");
        assertFalse(multZero.test(floorContext(registry, 10)));

        // 7. obtained (unregistered item safely returns false; registered checks hook)
        var obtainedMissing = parseCondition(ops, "{\"condition\":\"harvestfestival:obtained\",\"item\":\"harvestfestival:nonexistent_tool_item\"}");
        assertFalse(obtainedMissing.test(floorContext(registry, 30)));
        var obtainedReal = parseCondition(ops, "{\"condition\":\"harvestfestival:obtained\",\"item\":\"harvestfestival:silver\"}");
        MiningContent.setObtainedCheck((p, id) -> true);
        // No player in context -> false
        assertFalse(obtainedReal.test(floorContext(registry, 30)));

        // 8. season (reads SeasonService)
        var seasonCond = parseCondition(ops, "{\"condition\":\"harvestfestival:season\",\"season\":\"winter\"}");
        SeasonService.register(new SeasonService() {
            @Override public Season getSeason(MinecraftServer server) { return Season.SPRING; }
            @Override public Season getSeason(Level level) { return Season.SPRING; }
        });
        assertFalse(seasonCond.test(floorContext(registry, 30)));
        SeasonService.register(new SeasonService() {
            @Override public Season getSeason(MinecraftServer server) { return Season.WINTER; }
            @Override public Season getSeason(Level level) { return Season.WINTER; }
        });
        assertTrue(seasonCond.test(floorContext(registry, 30)));
    }

    @Test
    void gemsAndJunkLootTablesDecodeRollByFloorAndRouteJumpSmashEmptyDrops() throws Exception {
        CropTestSupport.bindItems();
        SmashableContract.registerToolResolver(SmashingToolItem::resolve);
        var registry = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        var ops = RegistryOps.create(JsonOps.INSTANCE, registry);

        Path root = findProjectRoot();
        LootTable gemsTable = LootTable.DIRECT_CODEC.parse(ops,
                readJson(root.resolve("src/main/resources/data/harvestfestival/loot_table/gameplay/mining/gems.json"))).getOrThrow();
        LootTable junkTable = LootTable.DIRECT_CODEC.parse(ops,
                readJson(root.resolve("src/main/resources/data/harvestfestival/loot_table/gameplay/mining/junk.json"))).getOrThrow();

        // Roll gems across floor 1 vs floor 110 vs floor 102
        Set<Item> f1Gems = rollMany(gemsTable, registry, 1, 150);
        assertTrue(f1Gems.contains(MiningContent.AGATE.get()));
        assertTrue(f1Gems.contains(Items.AMETHYST_SHARD));
        assertFalse(f1Gems.contains(Items.DIAMOND));
        assertFalse(f1Gems.contains(Items.EMERALD));
        assertFalse(f1Gems.contains(MiningContent.ALEXANDRITE.get()));
        assertFalse(f1Gems.contains(MiningContent.PINK_DIAMOND.get()));

        Set<Item> f81Gems = rollMany(gemsTable, registry, 81, 400);
        assertTrue(f81Gems.contains(Items.DIAMOND));
        assertTrue(f81Gems.contains(Items.EMERALD));
        assertTrue(f81Gems.contains(MiningContent.MOON_STONE.get()));
        assertTrue(f81Gems.contains(MiningContent.SAND_ROSE.get()));
        assertTrue(f81Gems.contains(MiningContent.JADE.get()));

        // Verify rare alexandrite (floor 110) and pink_diamond (floor 102) are eligible on those exact floors
        Set<Item> f110Gems = rollMany(gemsTable, registry, 110, 4000);
        assertTrue(f110Gems.contains(MiningContent.ALEXANDRITE.get()), "Expected alexandrite on floor 110");
        Set<Item> f102Gems = rollMany(gemsTable, registry, 102, 4000);
        assertTrue(f102Gems.contains(MiningContent.PINK_DIAMOND.get()), "Expected pink_diamond on floor 102");

        // Roll junk across floor 1 vs floor 127 vs floor 255
        Set<Item> f1Junk = rollMany(junkTable, registry, 1, 150);
        assertTrue(f1Junk.contains(MiningContent.JUNK_ORE.get()));
        assertFalse(f1Junk.contains(MiningContent.ADAMANTITE.get()));
        assertFalse(f1Junk.contains(MiningContent.ORICHALC.get()));
        assertFalse(f1Junk.contains(MiningContent.COIN_COPPER.get()));
        assertFalse(f1Junk.contains(MiningContent.COIN_SILVER.get()));
        assertFalse(f1Junk.contains(MiningContent.COIN_GOLD.get()));
        assertFalse(f1Junk.contains(MiningContent.MYTHIC_STONE.get()));

        Set<Item> f127Junk = rollMany(junkTable, registry, 127, 2500);
        assertTrue(f127Junk.contains(MiningContent.ADAMANTITE.get()));
        assertTrue(f127Junk.contains(MiningContent.ORICHALC.get()));
        assertTrue(f127Junk.contains(MiningContent.COIN_COPPER.get()));
        assertTrue(f127Junk.contains(MiningContent.COIN_SILVER.get()));
        assertTrue(f127Junk.contains(MiningContent.COIN_GOLD.get()));
        // mythic_stone remains strictly locked without blessed tools obtained
        assertFalse(f127Junk.contains(MiningContent.MYTHIC_STONE.get()));
        Set<Item> f255Junk = rollMany(junkTable, registry, 255, 500);
        assertFalse(f255Junk.contains(MiningContent.MYTHIC_STONE.get()));

        // Verify junk.json reactivates the 5 cursed tools and omits fishing_rod_{cursed,blessed}
        String junkRaw = Files.readString(
                root.resolve("src/main/resources/data/harvestfestival/loot_table/gameplay/mining/junk.json"),
                StandardCharsets.UTF_8);
        for (String id : List.of(
                "harvestfestival:hoe_cursed",
                "harvestfestival:axe_cursed",
                "harvestfestival:hammer_cursed",
                "harvestfestival:watering_can_cursed",
                "harvestfestival:sickle_cursed")) {
            assertTrue(junkRaw.contains(id), "Missing reactivated entry " + id + " in junk.json");
        }
        assertFalse(junkRaw.contains("fishing_rod_cursed"));
        assertFalse(junkRaw.contains("fishing_rod_blessed"));

        // Verify real rolling of the 5 *_cursed tools (winter, floors 39/49/59/69/79, all 5 *_mystril obtained)
        net.minecraft.server.level.ServerPlayer dummyPlayer = allocateDummyServerPlayer();
        Set<Identifier> mystrilSet = Set.of(
                Identifier.parse("harvestfestival:hoe_mystril"),
                Identifier.parse("harvestfestival:axe_mystril"),
                Identifier.parse("harvestfestival:hammer_mystril"),
                Identifier.parse("harvestfestival:watering_can_mystril"),
                Identifier.parse("harvestfestival:sickle_mystril"));
        Set<Identifier> blessedSet = Set.of(
                Identifier.parse("harvestfestival:hoe_blessed"),
                Identifier.parse("harvestfestival:axe_blessed"),
                Identifier.parse("harvestfestival:hammer_blessed"),
                Identifier.parse("harvestfestival:watering_can_blessed"),
                Identifier.parse("harvestfestival:sickle_blessed"));

        Map<Integer, Item> cursedByFloor = Map.of(
                39, ToolContent.HOE_CURSED.get(),
                49, ToolContent.AXE_CURSED.get(),
                59, ToolContent.HAMMER_CURSED.get(),
                69, ToolContent.WATERING_CAN_CURSED.get(),
                79, ToolContent.SICKLE_CURSED.get());

        // Set WINTER + all 5 mystril obtained -> each cursed tool drops on its exact floor only
        SeasonService.register(new SeasonService() {
            @Override public Season getSeason(MinecraftServer server) { return Season.WINTER; }
            @Override public Season getSeason(Level level) { return Season.WINTER; }
        });
        MiningContent.setObtainedCheck((p, id) -> mystrilSet.contains(id));
        for (var entry : cursedByFloor.entrySet()) {
            int floor = entry.getKey();
            Item expected = entry.getValue();
            Set<Item> rolled = rollManyWithPlayer(junkTable, registry, floor, dummyPlayer, 2500);
            assertTrue(rolled.contains(expected), "Expected " + expected + " on winter floor " + floor);
            // Wrong floor must not drop it
            Set<Item> wrongFloor = rollManyWithPlayer(junkTable, registry, floor + 1, dummyPlayer, 1000);
            assertFalse(wrongFloor.contains(expected), "Unexpected " + expected + " on floor " + (floor + 1));
        }

        // Missing any one mystril tool blocks cursed drops
        Set<Identifier> incompleteMystril = new HashSet<>(mystrilSet);
        incompleteMystril.remove(Identifier.parse("harvestfestival:sickle_mystril"));
        MiningContent.setObtainedCheck((p, id) -> incompleteMystril.contains(id));
        assertFalse(rollManyWithPlayer(junkTable, registry, 39, dummyPlayer, 1500).contains(ToolContent.HOE_CURSED.get()));

        // Wrong season blocks cursed drops even with all mystril obtained
        SeasonService.register(new SeasonService() {
            @Override public Season getSeason(MinecraftServer server) { return Season.SPRING; }
            @Override public Season getSeason(Level level) { return Season.SPRING; }
        });
        MiningContent.setObtainedCheck((p, id) -> mystrilSet.contains(id));
        assertFalse(rollManyWithPlayer(junkTable, registry, 39, dummyPlayer, 1500).contains(ToolContent.HOE_CURSED.get()));

        // mythic_stone unlocks with all 5 *_blessed obtained and stays locked if one is missing
        MiningContent.setObtainedCheck((p, id) -> blessedSet.contains(id));
        assertTrue(rollManyWithPlayer(junkTable, registry, 30, dummyPlayer, 2500).contains(MiningContent.MYTHIC_STONE.get()));
        assertTrue(rollManyWithPlayer(junkTable, registry, 255, dummyPlayer, 500).contains(MiningContent.MYTHIC_STONE.get()));
        Set<Identifier> incompleteBlessed = new HashSet<>(blessedSet);
        incompleteBlessed.remove(Identifier.parse("harvestfestival:hammer_blessed"));
        MiningContent.setObtainedCheck((p, id) -> incompleteBlessed.contains(id));
        assertFalse(rollManyWithPlayer(junkTable, registry, 255, dummyPlayer, 500).contains(MiningContent.MYTHIC_STONE.get()));

        // Verify SmashingArea routes computeSmashDrops and calls dropSmashed even when drops are empty (min: 0)
        BlockPos anchor = BlockPos.ZERO;
        Map<BlockPos, BlockState> world = new HashMap<>();
        world.put(anchor, MiningContent.ORE_ROCK.get().defaultBlockState());
        AtomicInteger computeCalls = new AtomicInteger();
        AtomicInteger dropSmashedCalls = new AtomicInteger();
        SmashingArea.perform(
                anchor,
                ToolContent.HAMMER.get(),
                new ItemStack(ToolContent.HAMMER.get()),
                false,
                RandomSource.create(1),
                new SmashingArea.Target() {
                    @Override public boolean available(BlockPos pos) { return true; }
                    @Override public boolean permitted(BlockPos pos) { return true; }
                    @Override public BlockState stateAt(BlockPos pos) { return world.getOrDefault(pos, Blocks.AIR.defaultBlockState()); }
                    @Override public BlockState aboveStateAt(BlockPos pos) { return Blocks.AIR.defaultBlockState(); }
                    @Override public boolean canBreak(BlockPos pos, BlockState state) { return true; }
                    @Override public boolean setBlock(BlockPos pos, BlockState next) { world.put(pos, next); return true; }
                    @Override public boolean remove(BlockPos pos) { world.put(pos, Blocks.AIR.defaultBlockState()); return true; }
                    @Override public void drop(BlockPos pos, List<ItemStack> drops) {}
                    @Override public List<ItemStack> computeSmashDrops(
                            BlockPos pos, BlockState state, SmashableContract.Smashable smashable, int tier, RandomSource rng) {
                        computeCalls.incrementAndGet();
                        return List.of(); // simulate set_count 0..1 rolling 0
                    }
                    @Override public void dropSmashed(
                            BlockPos pos, BlockState state, SmashableContract.Smashable smashable, List<ItemStack> drops) {
                        dropSmashedCalls.incrementAndGet();
                        assertTrue(drops.isEmpty());
                    }
                },
                () -> true);
        assertEquals(1, computeCalls.get());
        assertEquals(1, dropSmashedCalls.get(), "dropSmashed must still run on 0-item rolls to emit particles");
    }

    @Test
    void elevatorPlacementCostLinkingCountdownTickAndCleanupWorkCorrectly() {
        CropTestSupport.bindItems();

        MineElevatorBlock elevator = MiningContent.MINE_ELEVATOR.get();
        assertEquals(8, elevator.getStateDefinition().getPossibleStates().size());
        assertEquals(-1.0F, elevator.defaultBlockState().getDestroySpeed(null, BlockPos.ZERO));
        assertFalse(elevator.canEntityDestroy(elevator.defaultBlockState(), null, BlockPos.ZERO, null));
        assertTrue(elevator.defaultBlockState().getCollisionShape(null, BlockPos.ZERO, CollisionContext.empty()).isEmpty());
        assertNotNull(elevator.newBlockEntity(BlockPos.ZERO, elevator.defaultBlockState().setValue(MineElevatorBlock.PART, MineElevatorBlock.Part.BOTTOM)));
        assertNull(elevator.newBlockEntity(BlockPos.ZERO, elevator.defaultBlockState().setValue(MineElevatorBlock.PART, MineElevatorBlock.Part.TOP)));

        // basePos resolves both bottom & top to bottom
        BlockPos bottom = new BlockPos(5, 10, 5);
        assertEquals(bottom, MineElevatorBlock.basePos(bottom, elevator.defaultBlockState().setValue(MineElevatorBlock.PART, MineElevatorBlock.Part.BOTTOM)));
        assertEquals(bottom, MineElevatorBlock.basePos(bottom.above(), elevator.defaultBlockState().setValue(MineElevatorBlock.PART, MineElevatorBlock.Part.TOP)));

        // Tooltips (AQUA) & maxStackSize = 1 on elevator item
        ItemStack elevStack = new ItemStack(MiningContent.MINE_ELEVATOR_ITEM.get());
        assertEquals(1, elevStack.getMaxStackSize());
        List<Component> elevTip = new ArrayList<>();
        MiningContent.MINE_ELEVATOR_ITEM.get().appendHoverText(elevStack, Item.TooltipContext.EMPTY, TooltipDisplay.DEFAULT, elevTip::add, TooltipFlag.NORMAL);
        assertTrue(elevTip.stream().anyMatch(c -> TextColor.fromLegacyFormat(ChatFormatting.AQUA).equals(c.getStyle().getColor())
                && c.toString().contains(MineElevatorBlockItem.PLACE_TOOLTIP_KEY)));

        ItemStack cableStack = new ItemStack(MiningContent.ELEVATOR_CABLE.get());
        List<Component> cableTip = new ArrayList<>();
        MiningContent.ELEVATOR_CABLE.get().appendHoverText(cableStack, Item.TooltipContext.EMPTY, TooltipDisplay.DEFAULT, cableTip::add, TooltipFlag.NORMAL);
        assertTrue(cableTip.stream().anyMatch(c -> TextColor.fromLegacyFormat(ChatFormatting.AQUA).equals(c.getStyle().getColor())
                && c.toString().contains(ElevatorCableItem.TOOLTIP_KEY)));

        // Placement validator
        Map<BlockPos, BlockState> blocks = new HashMap<>();
        BlockPos wall = new BlockPos(10, 10, 10);
        BlockGetter getter = new MapBlockGetter(blocks);
        assertFalse(MineElevatorBlockItem.canPlaceElevatorAt(getter, wall, Direction.UP));
        assertFalse(MineElevatorBlockItem.canPlaceElevatorAt(getter, wall, Direction.DOWN));
        blocks.put(wall, MiningContent.MINE_STONE.get().defaultBlockState());
        blocks.put(wall.above(), MiningContent.MINE_STONE.get().defaultBlockState());
        assertFalse(MineElevatorBlockItem.canPlaceElevatorAt(getter, wall, Direction.NORTH)); // no mine_dirt below neighbor
        blocks.put(wall.north().below(), MiningContent.MINE_DIRT.get().defaultBlockState());
        assertTrue(MineElevatorBlockItem.canPlaceElevatorAt(getter, wall, Direction.NORTH));
        blocks.put(wall.above(), Blocks.STONE.defaultBlockState());
        assertFalse(MineElevatorBlockItem.canPlaceElevatorAt(getter, wall, Direction.NORTH));

        // Cable cost formula: sum(1 + f / 42) for f in [min..max-1]
        assertEquals(1, ElevatorCableItem.costForFloor(1));
        assertEquals(1, ElevatorCableItem.costForFloor(41));
        assertEquals(2, ElevatorCableItem.costForFloor(42));
        assertEquals(2, ElevatorCableItem.costForFloor(83));
        assertEquals(3, ElevatorCableItem.costForFloor(84));
        assertEquals(1, ElevatorCableItem.calculateCableCost(1, 2));
        assertEquals(1, ElevatorCableItem.calculateCableCost(2, 1));
        assertEquals(41, ElevatorCableItem.calculateCableCost(1, 42));
        assertEquals(5, ElevatorCableItem.calculateCableCost(41, 44)); // f=41(1)+42(2)+43(2)
        assertEquals(3, ElevatorCableItem.calculateCableCost(84, 85));

        // Link, re-link (unlinks old twin & resets sign), and break-unlink
        BlockPos a = new BlockPos(0, 247, 0); // floor 1
        BlockPos b = new BlockPos(0, 1, 0);   // floor 42
        BlockPos c = new BlockPos(160, 247, 0); // floor 43
        Map<BlockPos, MineElevatorBlockEntity.LinkNode> nodes = new HashMap<>();
        nodes.put(a, new MineElevatorBlockEntity.LinkNode());
        nodes.put(b, new MineElevatorBlockEntity.LinkNode());
        nodes.put(c, new MineElevatorBlockEntity.LinkNode());
        var graph = new MineElevatorBlockEntity.LinkGraph(nodes);
        assertFalse(graph.link(a, a));
        assertTrue(graph.link(a, b));
        assertEquals(b, nodes.get(a).twin());
        assertEquals(a, nodes.get(b).twin());
        assertEquals(42, nodes.get(a).signFloor());
        assertEquals(1, nodes.get(b).signFloor());

        // Re-link a <-> c must unlink b and clear b's sign
        assertTrue(graph.link(a, c));
        assertEquals(c, nodes.get(a).twin());
        assertEquals(a, nodes.get(c).twin());
        assertNull(nodes.get(b).twin());
        assertNull(nodes.get(b).signFloor());
        assertEquals(43, nodes.get(a).signFloor());
        assertEquals(1, nodes.get(c).signFloor());

        // Breaking c must unlink a and clear a's sign
        graph.breakElevator(c);
        assertNull(nodes.get(a).twin());
        assertNull(nodes.get(a).signFloor());

        // Countdown formula: clamp(5 * |f1 - f2|, 60, 600)
        assertEquals(60, MineElevatorManager.countdownTicks(1, 2));
        assertEquals(60, MineElevatorManager.countdownTicks(1, 13));
        assertEquals(100, MineElevatorManager.countdownTicks(1, 21));
        assertEquals(600, MineElevatorManager.countdownTicks(1, 200));

        // Exit yaw for all 4 directions
        assertEquals(0.0F, MineElevatorManager.elevatorExitYaw(Direction.SOUTH));
        assertEquals(90.0F, MineElevatorManager.elevatorExitYaw(Direction.WEST));
        assertEquals(180.0F, MineElevatorManager.elevatorExitYaw(Direction.NORTH));
        assertEquals(270.0F, MineElevatorManager.elevatorExitYaw(Direction.EAST));

        // Box intersection check
        assertTrue(MineElevatorManager.isBoxInsideElevator(new AABB(5.2, 10.0, 5.2, 5.8, 11.8, 5.8), bottom));
        assertTrue(MineElevatorManager.isBoxInsideElevator(new AABB(5.2, 11.2, 5.2, 5.8, 12.8, 5.8), bottom));
        assertFalse(MineElevatorManager.isBoxInsideElevator(new AABB(6.2, 10.0, 5.2, 6.8, 11.8, 5.8), bottom));

        // Ride step state machine: warning every 20 ticks, cancel on exit, complete at 0
        var ride = new MineElevatorManager.ActiveRide(a, b, 21);
        var warn = MineElevatorManager.stepRide(ride, true);
        assertEquals(MineElevatorManager.RideOutcome.WARN_SECONDS, warn.outcome());
        assertEquals(20, warn.remainingTicks());
        assertEquals(1, warn.warnSeconds());
        var cancel = MineElevatorManager.stepRide(ride, false);
        assertEquals(MineElevatorManager.RideOutcome.CANCEL, cancel.outcome());
        var done = MineElevatorManager.stepRide(new MineElevatorManager.ActiveRide(a, b, 1), true);
        assertEquals(MineElevatorManager.RideOutcome.COMPLETE, done.outcome());

        // Selection cleanup
        UUID p1 = UUID.randomUUID();
        MineElevatorManager.setSelection(p1, a);
        assertEquals(a, MineElevatorManager.getSelection(p1));
        MineElevatorManager.clearPlayer(p1);
        assertNull(MineElevatorManager.getSelection(p1));
        MineElevatorManager.setSelection(p1, b);
        MineElevatorManager.clearAll();
        assertEquals(0, MineElevatorManager.selectionCount());
        assertEquals(0, MineElevatorManager.activeRideCount());
    }

    @Test
    void elevatorMitTexturesModelsTagsAndTranslationsAreValid() throws Exception {
        CropTestSupport.bindItems();
        Path root = findProjectRoot();
        Path refAssets = root.resolve("reference/original-1.12.2/src/main/resources/assets/harvestfestival");
        Path portAssets = root.resolve("src/main/resources/assets/harvestfestival");
        Path portData = root.resolve("src/main/resources/data");

        var sha = MessageDigest.getInstance("SHA-256");
        assertMitTexture(sha, refAssets.resolve("textures/models/elevator.png"),
                portAssets.resolve("textures/block/mine/elevator.png"), 32, 32);
        assertMitTexture(sha, refAssets.resolve("textures/models/elevator_internal.png"),
                portAssets.resolve("textures/block/mine/elevator_internal.png"), 32, 32);
        assertMitTexture(sha, refAssets.resolve("textures/items/elevator_cable.png"),
                portAssets.resolve("textures/item/elevator_cable.png"), 16, 16);

        // Blockstate (8 variants) and models (no legacy fridge_top)
        JsonObject bs = readJson(portAssets.resolve("blockstates/mine_elevator.json"));
        assertEquals(8, bs.getAsJsonObject("variants").size());
        assertFalse(Files.readString(portAssets.resolve("blockstates/mine_elevator.json"), StandardCharsets.UTF_8)
                .contains("fridge_top"));
        assertTrue(Files.isRegularFile(portAssets.resolve("models/block/mine/elevator.json")));
        assertTrue(Files.isRegularFile(portAssets.resolve("models/block/mine/elevator_top.json")));
        assertTrue(Files.isRegularFile(portAssets.resolve("items/mine_elevator.json")));
        assertTrue(Files.isRegularFile(portAssets.resolve("models/item/mine_elevator.json")));
        assertTrue(Files.isRegularFile(portAssets.resolve("items/elevator_cable.json")));
        assertTrue(Files.isRegularFile(portAssets.resolve("models/item/elevator_cable.json")));

        // Tags
        Path tagDir = directory.resolve("data");
        for (String rel : List.of("minecraft/tags/block/wither_immune.json", "minecraft/tags/block/dragon_immune.json")) {
            Path dst = tagDir.resolve(rel);
            Files.createDirectories(dst.getParent());
            Files.copy(portData.resolve(rel), dst);
        }
        var prevTags = new HashMap<TagKey<Block>, List<net.minecraft.core.Holder<Block>>>();
        BuiltInRegistries.BLOCK.listTags().forEach(t -> prevTags.put(t.key(), t.stream().toList()));
        try (var manager = new MultiPackResourceManager(
                PackType.SERVER_DATA,
                List.of(new PathPackResources(
                        new PackLocationInfo("elev-test", Component.literal("Elev test"), PackSource.DEFAULT, Optional.empty()),
                        directory)))) {
            BuiltInRegistries.BLOCK.prepareTagReload(new TagLoader.LoadResult<>(
                    Registries.BLOCK,
                    TagLoader.loadTagsForRegistry(manager, Registries.BLOCK, (id, req) -> BuiltInRegistries.BLOCK.get(id)))).apply();
            assertTrue(MiningContent.MINE_ELEVATOR.get().defaultBlockState().is(BlockTags.WITHER_IMMUNE));
            assertTrue(MiningContent.MINE_ELEVATOR.get().defaultBlockState().is(BlockTags.DRAGON_IMMUNE));
        } finally {
            BuiltInRegistries.BLOCK.prepareTagReload(new TagLoader.LoadResult<>(Registries.BLOCK, prevTags)).apply();
        }
        String blacklist = Files.readString(portData.resolve("harvestfestival/tags/item/gifts/blacklist.json"), StandardCharsets.UTF_8);
        assertTrue(blacklist.contains("harvestfestival:mine_elevator"));
        assertTrue(blacklist.contains("harvestfestival:elevator_cable"));

        // Translations in both en_us.json and pt_br.json
        List<String> keys = List.of(
                "block.harvestfestival.mine_elevator",
                "item.harvestfestival.elevator_cable",
                "harvestfestival.elevator.tooltip",
                "harvestfestival.elevator.place",
                "harvestfestival.elevator.to",
                "harvestfestival.elevator.none",
                "harvestfestival.elevator.done",
                "harvestfestival.elevator.wait",
                "harvestfestival.elevator.start",
                "harvestfestival.elevator.success",
                "harvestfestival.elevator.cost",
                "harvestfestival.elevator.link",
                "harvestfestival.elevator.go",
                "harvestfestival.elevator.cannot.floor",
                "harvestfestival.elevator.cannot.mine",
                "harvestfestival.elevator.cannot.self",
                "harvestfestival.note.elevator.title",
                "harvestfestival.note.elevator.description"
        );
        for (String lang : List.of("en_us.json", "pt_br.json")) {
            JsonObject obj = readJson(portAssets.resolve("lang/" + lang));
            for (String key : keys) {
                assertTrue(obj.has(key), "Missing " + key + " in " + lang);
                assertFalse(obj.get(key).getAsString().isBlank(), "Blank " + key + " in " + lang);
            }
            assertTrue(obj.get("harvestfestival.elevator.success").getAsString().contains("%1$s"),
                    "Missing %1$s placeholder in " + lang);
            assertTrue(obj.get("harvestfestival.elevator.success").getAsString().contains("%2$s"),
                    "Missing %2$s placeholder in " + lang);
        }
    }

    private static void loadRealOreTable() throws Exception {
        Path oresDir = findProjectRoot().resolve("src/main/resources/data/harvestfestival/mining/ores");
        Map<Identifier, Resource> resources = new java.util.LinkedHashMap<>();
        try (var walk = Files.list(oresDir)) {
            for (Path file : walk.filter(p -> p.toString().endsWith(".json")).sorted().toList()) {
                Identifier id = Identifier.fromNamespaceAndPath("harvestfestival", "mining/ores/" + file.getFileName());
                byte[] bytes = Files.readAllBytes(file);
                resources.put(id, new Resource(null, () -> new java.io.ByteArrayInputStream(bytes)));
            }
        }
        MineOreRegistry.INSTANCE.setForTest(
                MineOreRegistry.read(resources, id -> BuiltInRegistries.BLOCK.containsKey(id), s -> fail(s)));
    }

    private static LootItemCondition parseCondition(RegistryOps<JsonElement> ops, String json) {
        return LootItemCondition.DIRECT_CODEC.parse(ops, JsonParser.parseString(json)).getOrThrow();
    }

    private static BlockPos posForFloor(int floor) {
        int sectionX = MineMath.sectionChunkXStart(floor);
        int floorIndex = (floor - 1) % MineMath.MAX_FLOORS;
        int y = (MineMath.MAX_FLOORS - 1 - floorIndex) * MineMath.FLOOR_HEIGHT + 1;
        return new BlockPos(sectionX * 16 + 1, y, 1);
    }

    private static LootContext floorContext(RegistryAccess registry, int floor) throws Exception {
        return floorContext(registry, floor, RandomSource.create(1L));
    }

    private static LootContext floorContext(RegistryAccess registry, int floor, RandomSource random) throws Exception {
        BlockPos pos = posForFloor(floor);
        assertEquals(floor, MineMath.getFloor(pos), "posForFloor mismatch for floor " + floor);
        var params = new LootParams.Builder(null)
                .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(pos))
                .create(LootContextParamSets.COMMAND);
        var ctor = LootContext.class.getDeclaredConstructor(LootParams.class, RandomSource.class, HolderGetter.Provider.class);
        ctor.setAccessible(true);
        return ctor.newInstance(params, random, registry);
    }

    private static Set<Item> rollMany(LootTable table, RegistryAccess registry, int floor, int rolls) throws Exception {
        return rollManyWithPlayer(table, registry, floor, null, rolls);
    }

    private static Set<Item> rollManyWithPlayer(
            LootTable table,
            RegistryAccess registry,
            int floor,
            net.minecraft.world.entity.player.Player player,
            int rolls) throws Exception {
        Set<Item> seen = new HashSet<>();
        RandomSource rng = RandomSource.create(123456L);
        BlockPos pos = posForFloor(floor);
        assertEquals(floor, MineMath.getFloor(pos), "posForFloor mismatch for floor " + floor);
        var ctor = LootContext.class.getDeclaredConstructor(LootParams.class, RandomSource.class, HolderGetter.Provider.class);
        ctor.setAccessible(true);
        for (int i = 0; i < rolls; i++) {
            var params = new LootParams.Builder(null)
                    .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(pos))
                    .withOptionalParameter(LootContextParams.THIS_ENTITY, player)
                    .create(LootContextParamSets.COMMAND);
            LootContext ctx = ctor.newInstance(params, rng, registry);
            List<ItemStack> out = new ArrayList<>();
            table.getRandomItemsRaw(ctx, out::add);
            for (ItemStack stack : out) {
                if (!stack.isEmpty()) {
                    seen.add(stack.getItem());
                }
            }
        }
        return seen;
    }

    private static net.minecraft.server.level.ServerPlayer allocateDummyServerPlayer() throws Exception {
        Class<?> unsafeClass = Class.forName("sun.misc.Unsafe");
        var field = unsafeClass.getDeclaredField("theUnsafe");
        field.setAccessible(true);
        Object unsafe = field.get(null);
        return (net.minecraft.server.level.ServerPlayer) unsafeClass
                .getMethod("allocateInstance", Class.class)
                .invoke(unsafe, net.minecraft.server.level.ServerPlayer.class);
    }

    private static void assertMitTexture(MessageDigest sha, Path orig, Path port, int w, int h) throws Exception {
        assertTrue(Files.isRegularFile(orig), "Missing ref texture: " + orig);
        assertTrue(Files.isRegularFile(port), "Missing port texture: " + port);
        BufferedImage img = ImageIO.read(port.toFile());
        assertNotNull(img, "Unreadable texture: " + port);
        assertEquals(w, img.getWidth(), "Width mismatch for " + port);
        assertEquals(h, img.getHeight(), "Height mismatch for " + port);
        String origHash = HexFormat.of().formatHex(sha.digest(Files.readAllBytes(orig)));
        String portHash = HexFormat.of().formatHex(sha.digest(Files.readAllBytes(port)));
        assertEquals(origHash, portHash, "SHA-256 mismatch for " + port.getFileName());
    }

    private static JsonObject readJson(Path path) throws Exception {
        try (var reader = new InputStreamReader(Files.newInputStream(path), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }

    private static Path findProjectRoot() {
        Path dir = Path.of("").toAbsolutePath().normalize();
        while (dir != null) {
            if (Files.isDirectory(dir.resolve("src/main/java/harvestfestival"))) {
                return dir;
            }
            dir = dir.getParent();
        }
        fail("Could not locate project root");
        return null;
    }

    private static final class MapBlockGetter implements BlockGetter {
        private final Map<BlockPos, BlockState> blocks;
        MapBlockGetter(Map<BlockPos, BlockState> blocks) { this.blocks = blocks; }
        @Override public BlockEntity getBlockEntity(BlockPos pos) { return null; }
        @Override public BlockState getBlockState(BlockPos pos) { return blocks.getOrDefault(pos, Blocks.AIR.defaultBlockState()); }
        @Override public FluidState getFluidState(BlockPos pos) { return Fluids.EMPTY.defaultFluidState(); }
        @Override public int getHeight() { return MineMath.WORLD_HEIGHT; }
        @Override public int getMinY() { return 0; }
    }
}
