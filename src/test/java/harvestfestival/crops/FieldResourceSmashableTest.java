package harvestfestival.crops;

import com.google.gson.JsonParser;
import harvestfestival.core.HfTags;
import harvestfestival.core.SmashableContract;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class FieldResourceSmashableTest {
    @TempDir Path directory;

    private record Expected(String id, SmashableContract.ToolType type, int requiredTier, Item drop, int count) {}

    private static final List<Expected> EXPECTED = List.of(
            new Expected("branch_small", SmashableContract.ToolType.AXE, 0, Items.OAK_LOG, 1),
            new Expected("branch_medium", SmashableContract.ToolType.AXE, 1, Items.OAK_LOG, 2),
            new Expected("branch_large", SmashableContract.ToolType.AXE, 3, Items.OAK_LOG, 6),
            new Expected("stump_small", SmashableContract.ToolType.AXE, 2, Items.OAK_LOG, 3),
            new Expected("stump_medium", SmashableContract.ToolType.AXE, 3, Items.OAK_LOG, 4),
            new Expected("stump_large", SmashableContract.ToolType.AXE, 4, Items.OAK_LOG, 12),
            new Expected("stone_small", SmashableContract.ToolType.HAMMER, 0, Items.STONE, 1),
            new Expected("stone_medium", SmashableContract.ToolType.HAMMER, 0, Items.STONE, 2),
            new Expected("stone_large", SmashableContract.ToolType.HAMMER, 0, Items.STONE, 4),
            new Expected("boulder_small", SmashableContract.ToolType.HAMMER, 1, Items.STONE, 3),
            new Expected("boulder_medium", SmashableContract.ToolType.HAMMER, 1, Items.STONE, 6),
            new Expected("boulder_large", SmashableContract.ToolType.HAMMER, 2, Items.STONE, 12)
    );

    @AfterEach
    void tearDown() {
        SmashableContract.reset();
    }

    @Test
    void allTwelveFieldResourcesMatchOriginalSmashableTiersDropsAndTags() throws Exception {
        try (var fixture = new CropTestSupport(directory)) {
            RandomSource random = RandomSource.create(42);
            for (Expected exp : EXPECTED) {
                var block = FieldResources.ALL.get(exp.id()).get();
                var smashable = assertInstanceOf(FieldResourceBlock.class, block);
                BlockState state = block.defaultBlockState();
                assertEquals(exp.type(), smashable.smashToolType(), exp.id());
                assertEquals(exp.requiredTier(), smashable.requiredSmashTier(state), exp.id());

                List<ItemStack> drops = smashable.smashDrops(state, exp.requiredTier(), random);
                assertEquals(1, drops.size(), exp.id());
                assertTrue(drops.getFirst().is(exp.drop()), exp.id());
                assertEquals(exp.count(), drops.getFirst().getCount(), exp.id());

                if (exp.type() == SmashableContract.ToolType.AXE) {
                    assertTrue(state.is(HfTags.SMASHABLE_AXE), exp.id());
                    assertFalse(state.is(HfTags.SMASHABLE_HAMMER), exp.id());
                    assertTrue(state.is(BlockTags.MINEABLE_WITH_AXE), exp.id());
                } else {
                    assertTrue(state.is(HfTags.SMASHABLE_HAMMER), exp.id());
                    assertFalse(state.is(HfTags.SMASHABLE_AXE), exp.id());
                    assertTrue(state.is(BlockTags.MINEABLE_WITH_PICKAXE), exp.id());
                }
            }
            // Verify vanilla harvest level tags match BlockHFSmashable.getToolLevel
            for (String id : List.of("stone_small", "stone_medium", "stone_large")) {
                assertTrue(FieldResources.ALL.get(id).get().defaultBlockState().is(BlockTags.NEEDS_STONE_TOOL), id);
            }
            for (String id : List.of("boulder_small", "boulder_medium")) {
                assertTrue(FieldResources.ALL.get(id).get().defaultBlockState().is(BlockTags.NEEDS_IRON_TOOL), id);
            }
            assertTrue(FieldResources.ALL.get("boulder_large").get().defaultBlockState().is(BlockTags.NEEDS_DIAMOND_TOOL));

            // Stepped hitboxes (Option B) on all 6 field rocks with collision == shape
            Map<String, Double> rockHeightsPx = Map.of(
                    "stone_small", 2.0D,
                    "stone_medium", 3.0D,
                    "stone_large", 4.5D,
                    "boulder_small", 4.0D,
                    "boulder_medium", 6.0D,
                    "boulder_large", 9.5D
            );
            for (var entry : rockHeightsPx.entrySet()) {
                BlockState state = FieldResources.ALL.get(entry.getKey()).get().defaultBlockState();
                var shape = state.getShape(null, net.minecraft.core.BlockPos.ZERO, CollisionContext.empty());
                var collision = state.getCollisionShape(null, net.minecraft.core.BlockPos.ZERO, CollisionContext.empty());
                assertEquals(entry.getValue(), shape.bounds().maxY * 16.0D, 1e-6D, entry.getKey());
                assertEquals(shape.bounds(), collision.bounds(), entry.getKey() + " collision != shape");
            }
        }
    }

    @Test
    void fruitLeavesExtendVanillaLeavesBlockAndCarryBlockAndItemLeavesTags() throws Exception {
        try (var fixture = new CropTestSupport(directory)) {
            for (var entry : OrchardContent.TREES.entrySet()) {
                var leaves = entry.getValue().leaves().get();
                assertInstanceOf(LeavesBlock.class, leaves, entry.getKey());
                assertTrue(leaves.defaultBlockState().is(BlockTags.LEAVES), entry.getKey());
                assertTrue(new ItemStack(leaves.asItem()).is(ItemTags.LEAVES), entry.getKey());
            }
        }
        // Verify the mod's own data/minecraft/tags/item/leaves.json file (not vanilla's earlier classpath entry)
        Path root = Path.of("").toAbsolutePath().normalize();
        while (root != null && !java.nio.file.Files.isDirectory(root.resolve("src/main/resources"))) {
            root = root.getParent();
        }
        assertNotNull(root);
        Path leavesTagFile = root.resolve("src/main/resources/data/minecraft/tags/item/leaves.json");
        var json = JsonParser.parseString(java.nio.file.Files.readString(leavesTagFile, StandardCharsets.UTF_8)).getAsJsonObject();
        var values = json.getAsJsonArray("values").asList().stream().map(e -> e.getAsString()).toList();
        assertEquals(List.of(
                "harvestfestival:peach_leaves",
                "harvestfestival:orange_leaves",
                "harvestfestival:banana_leaves",
                "harvestfestival:apple_leaves",
                "harvestfestival:grape_leaves"), values);
    }

    @Test
    void smashableBlockDropsMatchContractWithValidToolAndFallbackWithout() throws Exception {
        try (var fixture = new CropTestSupport(directory)) {
            var block = FieldResources.ALL.get("stump_small").get();
            BlockState state = block.defaultBlockState();
            SmashableContract.registerToolResolver(tool ->
                    tool.is(Items.DIAMOND_AXE)
                            ? new SmashableContract.ToolMatch(SmashableContract.ToolType.AXE, 2, true)
                            : null);
            assertTrue(SmashableContract.canSmash(state, new ItemStack(Items.DIAMOND_AXE)));
            assertFalse(SmashableContract.canSmash(state, new ItemStack(Items.IRON_AXE)));
            assertFalse(SmashableContract.canSmash(state, ItemStack.EMPTY));

            var expectedDrops = Map.of(
                    "branch_small", 1,
                    "branch_medium", 2,
                    "branch_large", 6,
                    "stump_small", 3,
                    "stump_medium", 4,
                    "stump_large", 12
            );
            for (var e : expectedDrops.entrySet()) {
                var b = (FieldResourceBlock) FieldResources.ALL.get(e.getKey()).get();
                assertEquals(e.getValue().intValue(),
                        b.smashDrops(b.defaultBlockState(), 4, RandomSource.create(0)).getFirst().getCount());
            }
        }
    }
}
