package harvestfestival.mining;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import harvestfestival.crops.CropTestSupport;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.RegistryOps;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Tests for Fatia 49-D: Brandon's camp generation, idempotency, sign text, and chests/miner.json loot table. */
class MineCampAndProgressionTest {
    @Test
    void campPlanPreservesAllMineBlocksAndReturnsEmptyWhenNoSafeSpace() {
        CropTestSupport.bindItems();
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockState dirt = MiningContent.MINE_DIRT.get().defaultBlockState();
        BlockState stone = MiningContent.MINE_STONE.get().defaultBlockState();
        BlockState portal = MiningContent.MINE_PORTAL.get().defaultBlockState();
        BlockState ladder = MiningContent.MINE_LADDER.get().defaultBlockState();
        BlockState elevator = MiningContent.MINE_ELEVATOR.get().defaultBlockState();
        BlockState ore = MiningContent.ORE_COPPER.get().defaultBlockState();

        assertTrue(MineCampGenerator.isProtectedMineBlock(portal));
        assertTrue(MineCampGenerator.isProtectedMineBlock(ladder));
        assertTrue(MineCampGenerator.isProtectedMineBlock(MiningContent.MINE_LADDER_DECORATIVE.get().defaultBlockState()));
        assertTrue(MineCampGenerator.isProtectedMineBlock(elevator));
        assertTrue(MineCampGenerator.isProtectedMineBlock(stone));
        assertTrue(MineCampGenerator.isProtectedMineBlock(MiningContent.MINE_LADDER_HOLE.get().defaultBlockState()));
        assertTrue(MineCampGenerator.isProtectedMineBlock(dirt));
        assertTrue(MineCampGenerator.isProtectedMineBlock(ore));
        assertFalse(MineCampGenerator.isProtectedMineBlock(air));

        // Build a 7x7 cavern floor with portal, ladder, elevator, and ore nodes placed on it
        BlockPos portalPos = new BlockPos(0, 247, 0);
        Map<BlockPos, BlockState> world = new HashMap<>();
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                world.put(new BlockPos(dx, 246, dz), dirt);
                world.put(new BlockPos(dx, 247, dz), air);
                world.put(new BlockPos(dx, 248, dz), air);
            }
        }
        world.put(portalPos, portal);
        world.put(portalPos.above(), portal);
        BlockPos ladderPos = new BlockPos(1, 247, 0);
        BlockPos elevatorPos = new BlockPos(-1, 247, 0);
        BlockPos orePos = new BlockPos(0, 247, 1);
        world.put(ladderPos, ladder);
        world.put(elevatorPos, elevator);
        world.put(orePos, ore);
        Set<BlockPos> protectedCoords = Set.of(portalPos, ladderPos, elevatorPos, orePos);

        var planOpt = MineCampGenerator.planCamp(
                portalPos,
                portalPos, // portal itself is protected; must pick a nearby safe spot
                pos -> world.getOrDefault(pos, stone),
                RandomSource.create(42L));
        assertTrue(planOpt.isPresent());
        var plan = planOpt.get();
        assertTrue(plan.torchPos().isPresent());
        assertTrue(plan.chestPos().isPresent());
        assertTrue(plan.chestFacing().isPresent());
        assertTrue(plan.signPos().isPresent());
        assertTrue(plan.signRotation() >= 0 && plan.signRotation() < 16);

        // All 4 placed positions must be distinct, safe, and never overlap protected blocks
        Set<BlockPos> chosen = new HashSet<>(List.of(
                plan.brandonPos(), plan.torchPos().get(), plan.chestPos().get(), plan.signPos().get()));
        assertEquals(4, chosen.size());
        for (BlockPos pos : chosen) {
            assertFalse(protectedCoords.contains(pos), "Camp overwrote protected block at " + pos);
            assertTrue(MineCampGenerator.isSafeCampPos(p -> world.getOrDefault(p, stone), pos));
        }

        // All stone cavern -> returns Optional.empty()
        assertTrue(MineCampGenerator.planCamp(
                portalPos, portalPos, pos -> stone, RandomSource.create(1L)).isEmpty());
    }

    @Test
    void chooseChestFacingMatchesOriginalCardinalWallPriority() {
        CropTestSupport.bindItems();
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockState stone = MiningContent.MINE_STONE.get().defaultBlockState();
        BlockPos chest = new BlockPos(10, 247, 10);
        RandomSource rng = RandomSource.create(7L);

        assertEquals(Direction.WEST, MineCampGenerator.chooseChestFacing(
                p -> p.equals(chest.east()) ? stone : air, chest, rng));
        assertEquals(Direction.EAST, MineCampGenerator.chooseChestFacing(
                p -> p.equals(chest.west()) ? stone : air, chest, rng));
        assertEquals(Direction.SOUTH, MineCampGenerator.chooseChestFacing(
                p -> p.equals(chest.north()) ? stone : air, chest, rng));
        assertEquals(Direction.NORTH, MineCampGenerator.chooseChestFacing(
                p -> p.equals(chest.south()) ? stone : air, chest, rng));
        assertTrue(MineCampGenerator.chooseChestFacing(p -> air, chest, rng).getAxis().isHorizontal());
    }

    @Test
    void campGenerationIsIdempotentPerMineIdAndDoesNotMarkOnFailure() {
        MineSavedData data = new MineSavedData();
        var dummyPlan = Optional.of(new MineCampGenerator.CampPlan(
                new BlockPos(2, 247, 2),
                Optional.of(new BlockPos(3, 247, 2)),
                Optional.of(new BlockPos(2, 247, 3)),
                Optional.of(Direction.NORTH),
                Optional.of(new BlockPos(3, 247, 3)),
                4));
        AtomicInteger runs = new AtomicInteger();

        // Empty plan must NOT mark generated_miners
        assertFalse(MineCampGenerator.runCampGeneration(data, 0, Optional::empty, p -> {
            runs.incrementAndGet();
            return true;
        }));
        assertFalse(data.hasGeneratedMiner(0));
        assertEquals(0, runs.get());

        // Failed executor (e.g. spawn rejected) must NOT mark generated_miners
        assertFalse(MineCampGenerator.runCampGeneration(data, 0, () -> dummyPlan, p -> {
            runs.incrementAndGet();
            return false;
        }));
        assertFalse(data.hasGeneratedMiner(0));
        assertEquals(1, runs.get());

        // Successful run marks mineId 0
        assertTrue(MineCampGenerator.runCampGeneration(data, 0, () -> dummyPlan, p -> {
            runs.incrementAndGet();
            return true;
        }));
        assertTrue(data.hasGeneratedMiner(0));
        assertEquals(2, runs.get());

        // Re-entering mineId 0 is strictly a no-op
        assertFalse(MineCampGenerator.runCampGeneration(data, 0, () -> dummyPlan, p -> {
            runs.incrementAndGet();
            return true;
        }));
        assertEquals(2, runs.get());

        // A different mineId (1) generates independently
        assertTrue(MineCampGenerator.runCampGeneration(data, 1, () -> dummyPlan, p -> {
            runs.incrementAndGet();
            return true;
        }));
        assertTrue(data.hasGeneratedMiner(1));
        assertEquals(3, runs.get());
    }

    @Test
    void minerSignTextAndTranslationsMatchAllFourLines() throws Exception {
        SignText sign = MineCampGenerator.applyMinerSignText(new SignText());
        for (int i = 0; i < 4; i++) {
            String expectedKey = MineCampGenerator.SIGN_LINE_KEYS.get(i);
            assertTrue(sign.getMessage(i, false).toString().contains(expectedKey),
                    "Sign line " + i + " missing key " + expectedKey);
        }

        Path langDir = findProjectRoot().resolve("src/main/resources/assets/harvestfestival/lang");
        for (String langFile : List.of("en_us.json", "pt_br.json")) {
            JsonObject lang = readJson(langDir.resolve(langFile));
            for (String key : MineCampGenerator.SIGN_LINE_KEYS) {
                assertTrue(lang.has(key), "Missing " + key + " in " + langFile);
                assertFalse(lang.get(key).getAsString().isBlank(), "Blank " + key + " in " + langFile);
            }
            for (String key : List.of(
                    "harvestfestival.quest.meet_brandon.start",
                    "harvestfestival.quest.meet_brandon.reminder",
                    "harvestfestival.quest.meet_brandon.complete",
                    "harvestfestival.quest.sell_ores.title",
                    "harvestfestival.quest.sell_ores.complete")) {
                assertTrue(lang.has(key), "Missing " + key + " in " + langFile);
                assertFalse(lang.get(key).getAsString().isBlank(), "Blank " + key + " in " + langFile);
            }
        }
    }

    @Test
    void minerChestLootTableDecodesViaDirectCodecAndRollsAllSixEntries() throws Exception {
        CropTestSupport.bindItems();
        for (Item item : List.of(
                Items.IRON_ORE,
                Items.DIAMOND_ORE,
                Items.GOLD_ORE,
                Items.COAL_ORE,
                Items.LAPIS_ORE,
                Items.STONE)) {
            item.builtInRegistryHolder().bindComponents(
                    net.minecraft.core.component.DataComponentMap.builder()
                            .set(net.minecraft.core.component.DataComponents.MAX_STACK_SIZE, 64)
                            .build());
        }
        Path lootPath = findProjectRoot().resolve("src/main/resources/data/harvestfestival/loot_table/chests/miner.json");
        assertTrue(Files.isRegularFile(lootPath), "Missing chests/miner.json");

        JsonObject raw = readJson(lootPath);
        assertEquals("minecraft:chest", raw.get("type").getAsString());
        assertEquals(1, raw.getAsJsonArray("pools").size());
        JsonObject pool = raw.getAsJsonArray("pools").get(0).getAsJsonObject();
        assertEquals(7, pool.get("rolls").getAsInt());
        assertEquals(6, pool.getAsJsonArray("entries").size());

        var registry = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        var ops = RegistryOps.create(JsonOps.INSTANCE, registry);
        LootTable table = LootTable.DIRECT_CODEC.parse(ops, raw).getOrThrow();

        Set<Item> seen = new HashSet<>();
        var ctor = LootContext.class.getDeclaredConstructor(LootParams.class, RandomSource.class, HolderGetter.Provider.class);
        ctor.setAccessible(true);
        for (int i = 0; i < 300; i++) {
            LootParams params = new LootParams.Builder(null).create(LootContextParamSets.EMPTY);
            LootContext ctx = ctor.newInstance(params, RandomSource.create(5000L + i), registry);
            List<ItemStack> drops = new ArrayList<>();
            table.getRandomItemsRaw(ctx, drops::add);
            for (ItemStack stack : drops) {
                if (!stack.isEmpty()) {
                    seen.add(stack.getItem());
                }
            }
        }
        assertEquals(Set.of(
                Items.IRON_ORE,
                Items.DIAMOND_ORE,
                Items.GOLD_ORE,
                Items.COAL_ORE,
                Items.LAPIS_ORE,
                Items.STONE), seen);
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
}
