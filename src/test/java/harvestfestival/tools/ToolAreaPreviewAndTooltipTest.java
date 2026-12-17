package harvestfestival.tools;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import harvestfestival.crops.CropContent;
import harvestfestival.crops.CropTestSupport;
import harvestfestival.crops.FieldResources;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class ToolAreaPreviewAndTooltipTest {
    @TempDir Path directory;

    private static ToolAreaPreview.BlockView mapView(Map<BlockPos, BlockState> map) {
        return new ToolAreaPreview.BlockView() {
            @Override
            public boolean hasChunkAt(BlockPos pos) {
                return true;
            }

            @Override
            public BlockState stateAt(BlockPos pos) {
                return map.getOrDefault(pos, Blocks.AIR.defaultBlockState());
            }

            @Override
            public boolean isEmptyAt(BlockPos pos) {
                return stateAt(pos).isAir();
            }
        };
    }

    @Test
    void hoeWireframeTargetsMatchToolAreaAndFilterTillableBlocksWithAirAbove() throws Exception {
        try (var fixture = new CropTestSupport(directory)) {
            var rules = new ToolActionRules();
            rules.apply(rules.prepare(fixture.manager, null), fixture.manager, null);

            BlockPos anchor = new BlockPos(10, 64, 20);
            ItemStack hoe = new ItemStack(ToolContent.HOE_SILVER.get());
            hoe.set(ToolContent.FARM_TOOL_STATE.get(), new FarmToolState(10.0, 2, false));

            for (Direction dir : List.of(Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST)) {
                List<BlockPos> expectedPositions = ToolArea.positions(anchor, dir, ToolAction.HOE, ToolTier.SILVER);
                Map<BlockPos, BlockState> world = new HashMap<>();
                for (BlockPos p : expectedPositions) {
                    world.put(p, Blocks.DIRT.defaultBlockState());
                }
                // Block air above the last position and mark one as already tilled farmland.
                BlockPos blockedPos = expectedPositions.getLast();
                world.put(blockedPos.above(), Blocks.STONE.defaultBlockState());

                ToolAreaPreview.Result result = ToolAreaPreview.compute(
                        hoe, anchor, Direction.UP, dir, false, false, 0, false, mapView(world), rules.rules());
                assertEquals(ToolAreaPreview.Kind.HOE, result.kind());
                assertEquals(ToolAreaPreview.HOE_COLOR, result.argbColor());
                assertEquals(expectedPositions.stream().filter(p -> !p.equals(blockedPos)).toList(), result.targets());

                // Sneaking when not actively using suppresses preview (will discharge on click).
                assertTrue(ToolAreaPreview.compute(
                        hoe, anchor, Direction.UP, dir, true, false, 0, false, mapView(world), rules.rules()).isEmpty());
                // Down face never tills.
                assertTrue(ToolAreaPreview.compute(
                        hoe, anchor, Direction.DOWN, dir, false, false, 0, false, mapView(world), rules.rules()).isEmpty());
            }

            // Live charging progression during right-click hold (0->19: 0, 20: 1x2, 40: 1x3)
            ItemStack freshGoldHoe = new ItemStack(ToolContent.HOE_GOLD.get());
            Map<BlockPos, BlockState> line = new HashMap<>();
            for (int i = 0; i < 6; i++) {
                line.put(anchor.relative(Direction.SOUTH, i), Blocks.GRASS_BLOCK.defaultBlockState());
            }
            assertEquals(1, ToolAreaPreview.compute(
                    freshGoldHoe, anchor, Direction.UP, Direction.SOUTH, false, true, 0, false, mapView(line), rules.rules()).targets().size());
            assertEquals(2, ToolAreaPreview.compute(
                    freshGoldHoe, anchor, Direction.UP, Direction.SOUTH, false, true, 20, false, mapView(line), rules.rules()).targets().size());
            assertEquals(3, ToolAreaPreview.compute(
                    freshGoldHoe, anchor, Direction.UP, Direction.SOUTH, false, true, 40, false, mapView(line), rules.rules()).targets().size());
            assertEquals(4, ToolAreaPreview.compute(
                    freshGoldHoe, anchor, Direction.UP, Direction.SOUTH, false, true, 60, false, mapView(line), rules.rules()).targets().size());
        }
    }

    @Test
    void wateringCanWireframeResolvesCropsDeduplicatesAndRespectsWaterReserve() throws Exception {
        try (var fixture = new CropTestSupport(directory)) {
            var rules = new ToolActionRules();
            rules.apply(rules.prepare(fixture.manager, null), fixture.manager, null);

            BlockPos anchor = new BlockPos(0, 70, 0);
            ItemStack can = new ItemStack(ToolContent.WATERING_CAN_COPPER.get());
            // Empty can shows no wireframe
            assertTrue(ToolAreaPreview.compute(
                    can, anchor, Direction.UP, Direction.SOUTH, false, false, 0, false, mapView(Map.of()), rules.rules()).isEmpty());

            Map<BlockPos, BlockState> world = new HashMap<>();
            for (BlockPos p : ToolArea.positions(anchor, Direction.SOUTH, ToolAction.WATER, ToolTier.COPPER)) {
                if (p.getY() == 69) {
                    world.put(p, Blocks.FARMLAND.defaultBlockState().setValue(FarmlandBlock.MOISTURE, 0));
                } else {
                    world.put(p, CropContent.CROP.get().defaultBlockState());
                }
            }
            // Also place one already-wet farmland that should be excluded
            world.put(anchor.below(), Blocks.FARMLAND.defaultBlockState().setValue(FarmlandBlock.MOISTURE, 7));

            can.set(ToolContent.WATER_STATE.get(), new WateringCanState(10));
            ToolAreaPreview.Result full = ToolAreaPreview.compute(
                    can, anchor, Direction.UP, Direction.SOUTH, false, false, 0, false, mapView(world), rules.rules());
            assertEquals(ToolAreaPreview.Kind.WATERING_CAN, full.kind());
            // Copper has 3x1 -> 3 soil positions, 1 already wet -> 2 unique dry soils (crops resolve to y=69 without duplicates)
            assertEquals(2, full.targets().size());
            assertEquals(full.targets().size(), new HashSet<>(full.targets()).size());
            assertTrue(full.targets().stream().allMatch(p -> p.getY() == 69));

            // With only 1 water left in survival, preview stops at 1; creative shows all 2
            can.set(ToolContent.WATER_STATE.get(), new WateringCanState(1));
            assertEquals(1, ToolAreaPreview.compute(
                    can, anchor, Direction.UP, Direction.SOUTH, false, false, 0, false, mapView(world), rules.rules()).targets().size());
            assertEquals(2, ToolAreaPreview.compute(
                    can, anchor, Direction.UP, Direction.SOUTH, false, false, 0, true, mapView(world), rules.rules()).targets().size());
        }
    }

    @Test
    void sickleWireframeMatchesSickleAreaAcrossDirectionsAndFiltersCropsAndWeeds() throws Exception {
        try (var fixture = new CropTestSupport(directory)) {
            BlockPos anchor = new BlockPos(5, 64, 5);
            ItemStack sickle = new ItemStack(ToolContent.SICKLE_GOLD.get());
            sickle.set(ToolContent.SICKLE_STATE.get(), new SickleState(50.0, 2, false)); // silver charge -> 3x2

            for (Direction dir : List.of(Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST)) {
                List<BlockPos> expected = SickleArea.positions(anchor, dir, ToolTier.SILVER);
                Map<BlockPos, BlockState> world = new HashMap<>();
                for (int i = 0; i < expected.size(); i++) {
                    BlockPos pos = expected.get(i);
                    world.put(pos, i % 2 == 0 ? CropContent.CROP.get().defaultBlockState() : FieldResources.WEED.get().defaultBlockState());
                }
                // Replace one non-anchor block with stone (must be filtered out)
                BlockPos stonePos = expected.stream().filter(p -> !p.equals(anchor)).findFirst().orElseThrow();
                world.put(stonePos, Blocks.STONE.defaultBlockState());

                ToolAreaPreview.Result result = ToolAreaPreview.compute(
                        sickle, anchor, Direction.UP, dir, true, false, 0, false, mapView(world), List.of());
                assertEquals(ToolAreaPreview.Kind.SICKLE, result.kind());
                assertEquals(expected.stream().filter(p -> !p.equals(stonePos)).toList(), result.targets());

                // Hovering non-crop/non-weed anchor yields empty preview, matching SickleArea.perform
                world.put(anchor, Blocks.DIRT.defaultBlockState());
                assertTrue(ToolAreaPreview.compute(
                        sickle, anchor, Direction.UP, dir, false, false, 0, false, mapView(world), List.of()).isEmpty());
            }
        }
    }

    @Test
    void toolActionSyncRoundTripsAndToolTooltipFormatterProducesTierMasteryAreaAndWaterLines() throws Exception {
        try (var fixture = new CropTestSupport(directory)) {
            var rules = new ToolActionRules();
            rules.apply(rules.prepare(fixture.manager, null), fixture.manager, null);
            List<ToolActionRules.Rule> originalRules = rules.rules();
            assertEquals(2, originalRules.size());

            var snapshot = new ToolActionSync.Snapshot(
                    originalRules.stream().map(ToolActionSync.SyncedRule::fromRule).toList());
            var json = ToolActionSync.Snapshot.CODEC.encodeStart(JsonOps.INSTANCE, snapshot).getOrThrow();
            var decoded = ToolActionSync.Snapshot.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
            assertEquals(snapshot, decoded);
            ToolActionSync.applyClientSnapshot(decoded);
            assertEquals(2, ToolActionSync.clientRules().size());
            ToolActionSync.clearClient();
        }

        List<Component> hoeLines = ToolTooltipFormatter.formatHoe(
                ToolTier.COPPER, new FarmToolState(45.8, 1, false), true);
        assertEquals("tooltip.harvestfestival.tool.tier",
                assertInstanceOf(TranslatableContents.class, hoeLines.get(0).getContents()).getKey());
        var lvl = assertInstanceOf(TranslatableContents.class, hoeLines.get(1).getContents());
        assertEquals("tooltip.harvestfestival.tool.level", lvl.getKey());
        assertEquals(45, lvl.getArgs()[0]);
        assertEquals("tooltip.harvestfestival.hoe.area",
                assertInstanceOf(TranslatableContents.class, hoeLines.get(2).getContents()).getKey());

        List<Component> brokenSickle = ToolTooltipFormatter.formatSickle(
                ToolTier.BASIC, new SickleState(100.0, 0, false), false);
        assertEquals("tooltip.harvestfestival.tool.broken",
                assertInstanceOf(TranslatableContents.class, brokenSickle.get(2).getContents()).getKey());
        assertEquals("tooltip.harvestfestival.sickle.area_basic",
                assertInstanceOf(TranslatableContents.class, brokenSickle.get(3).getContents()).getKey());

        List<Component> canLines = ToolTooltipFormatter.formatWateringCan(
                ToolTier.MYSTRIL, new FarmToolState(12.0, 0, false), new WateringCanState(64));
        var waterArg = assertInstanceOf(TranslatableContents.class, canLines.get(2).getContents());
        assertEquals("tooltip.harvestfestival.watering_can.water", waterArg.getKey());
        assertEquals(64, waterArg.getArgs()[0]);
        var areaArg = assertInstanceOf(TranslatableContents.class, canLines.get(3).getContents());
        assertEquals(7, areaArg.getArgs()[0]);
        assertEquals(3, areaArg.getArgs()[1]);

        ClassLoader cl = ToolAreaPreviewAndTooltipTest.class.getClassLoader();
        for (String langFile : List.of("assets/harvestfestival/lang/en_us.json", "assets/harvestfestival/lang/pt_br.json")) {
            try (var stream = cl.getResourceAsStream(langFile)) {
                assertNotNull(stream, "Missing lang file: " + langFile);
                JsonObject json = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
                for (String key : List.of(
                        "harvestfestival.tool.tier.basic",
                        "harvestfestival.tool.tier.copper",
                        "harvestfestival.tool.tier.silver",
                        "harvestfestival.tool.tier.gold",
                        "harvestfestival.tool.tier.mystril",
                        "tooltip.harvestfestival.tool.tier",
                        "tooltip.harvestfestival.tool.level",
                        "tooltip.harvestfestival.tool.broken",
                        "tooltip.harvestfestival.hoe.area_basic",
                        "tooltip.harvestfestival.sickle.area_basic")) {
                    assertTrue(json.has(key), "Missing translation key " + key + " in " + langFile);
                }
            }
        }
    }
}
