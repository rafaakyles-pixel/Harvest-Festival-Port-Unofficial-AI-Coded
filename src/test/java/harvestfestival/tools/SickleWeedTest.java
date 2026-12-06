package harvestfestival.tools;

import com.google.gson.JsonParser;
import harvestfestival.crops.CropContent;
import harvestfestival.crops.CropDefinitions;
import harvestfestival.crops.CropState;
import harvestfestival.crops.CropTestSupport;
import harvestfestival.crops.FieldResources;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class SickleWeedTest {
    @TempDir Path directory;
    static final SickleRules.Rule RULE = new SickleRules.Rule(true, 27);

    private static final class MixedField implements SickleArea.Target {
        final Set<BlockPos> weeds = new HashSet<>();
        final Map<BlockPos, CropState> crops = new HashMap<>();
        final Set<BlockPos> denied = new HashSet<>();
        final List<String> calls = new ArrayList<>();
        final List<ItemStack> output = new ArrayList<>();
        final ItemStack tool;

        MixedField(ItemStack tool) { this.tool = tool; }

        void weed(BlockPos pos) { weeds.add(pos); }

        void crop(BlockPos pos, String species, int stage) {
            crops.put(pos, new CropState(Identifier.parse("harvestfestival:" + species), stage, 1, false, 0));
        }

        @Override public boolean isCrop(BlockPos pos) {
            return weeds.contains(pos) || crops.containsKey(pos);
        }

        @Override public SickleArea.Candidate prepare(BlockPos pos, boolean center) {
            calls.add("authorize:" + pos.getX() + "," + pos.getZ());
            if (denied.contains(pos)) return null;
            if (weeds.contains(pos)) {
                return new SickleArea.Candidate() {
                    @Override public boolean canHarvest() { calls.add("canHarvest"); return true; }
                    @Override public boolean remove() { calls.add("remove"); return weeds.remove(pos); }
                    @Override public void destroyed() { calls.add("destroyed"); }
                    @Override public void harvest() {
                        calls.add("harvest");
                        output.add(new ItemStack(FieldResources.WEED.get()));
                    }
                };
            }
            var expected = crops.get(pos);
            var def = CropDefinitions.INSTANCE.get(expected.crop());
            return new SickleArea.Candidate() {
                @Override public boolean canHarvest() { calls.add("canHarvest"); return true; }
                @Override public boolean remove() {
                    calls.add("remove");
                    if (crops.remove(pos) == null) return false;
                    if (!expected.dead() && expected.stage() >= def.maturity()) {
                        output.add(new ItemStack(BuiltInRegistries.ITEM.getValue(expected.crop())));
                    }
                    return true;
                }
                @Override public void destroyed() { calls.add("destroyed"); }
                @Override public void harvest() { calls.add("harvest"); }
            };
        }

        boolean task(SickleRules.Rule rule) {
            calls.add("task");
            return SickleItem.performTask(tool, false, rule, x -> x, x -> calls.add("effort"));
        }
    }

    @Test void tagSelectsOnlyHfWeedAndExcludesVanillaAndOtherFieldResources() throws Exception {
        try (var stream = SickleWeedTest.class.getResourceAsStream("/data/harvestfestival/tags/block/sickle_weeds.json")) {
            assertNotNull(stream);
            var json = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
            var values = json.getAsJsonArray("values");
            assertEquals(1, values.size());
            assertEquals("harvestfestival:weed", values.get(0).getAsString());
        }
        try (var resources = new CropTestSupport(directory)) {
            assertTrue(SickleArea.isTarget(FieldResources.WEED.get().defaultBlockState()));
            assertTrue(SickleArea.isTarget(CropContent.CROP.get().defaultBlockState()));
            assertTrue(SickleArea.isTarget(CropContent.CROP_TOP.get().defaultBlockState()));
            for (var excluded : List.of(Blocks.POPPY, Blocks.DANDELION, Blocks.OAK_LEAVES, Blocks.SHORT_GRASS, Blocks.TALL_GRASS, Blocks.FERN, Blocks.OAK_LOG, Blocks.STONE)) {
                assertFalse(SickleArea.isTarget(excluded.defaultBlockState()), () -> "Unexpected target: " + excluded);
            }
            for (var entry : FieldResources.ALL.entrySet()) {
                boolean expected = entry.getKey().equals("weed");
                assertEquals(expected, SickleArea.isTarget(entry.getValue().get().defaultBlockState()), entry.getKey());
            }
        }
    }

    @Test void weedLootTableDropsSingleWeedWithoutFortuneOrSilkTouch() throws Exception {
        try (var stream = SickleWeedTest.class.getResourceAsStream("/data/harvestfestival/loot_table/blocks/weed.json")) {
            assertNotNull(stream);
            var json = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
            var pools = json.getAsJsonArray("pools");
            assertEquals(1, pools.size());
            var pool = pools.get(0).getAsJsonObject();
            assertEquals(1, pool.get("rolls").getAsInt());
            var entries = pool.getAsJsonArray("entries");
            assertEquals(1, entries.size());
            var entry = entries.get(0).getAsJsonObject();
            assertEquals("harvestfestival:weed", entry.get("name").getAsString());
            assertFalse(entry.has("functions"));
            assertFalse(pool.has("functions"));
        }
    }

    @Test void allTiersChargesAndDirectionsCutWeedsInSurvivalAndCreative() throws Exception {
        try (var resources = new CropTestSupport(directory)) {
            for (var item : List.of(ToolContent.SICKLE.get(), ToolContent.SICKLE_COPPER.get(),
                    ToolContent.SICKLE_SILVER.get(), ToolContent.SICKLE_GOLD.get(), ToolContent.SICKLE_MYSTRIL.get())) {
                var tier = ((SickleItem) item).tier();
                for (int charge = 0; charge <= tier.chargeLimit(); charge++) {
                    for (var facing : Direction.Plane.HORIZONTAL) {
                        var positions = SickleArea.positions(BlockPos.ZERO, facing, ToolTier.charged(charge));
                        var outside = BlockPos.ZERO.relative(facing.getOpposite());

                        // Survival
                        var survivalTool = new ItemStack(item);
                        survivalTool.set(ToolContent.SICKLE_STATE.get(), new SickleState(0, charge, false));
                        var survival = new MixedField(survivalTool);
                        for (var pos : positions) survival.weed(pos);
                        survival.weed(outside);
                        assertEquals(positions.size(), SickleArea.perform(BlockPos.ZERO, facing, survivalTool, false, survival, () -> survival.task(RULE)));
                        assertEquals(Set.of(BlockPos.ZERO, outside), survival.weeds);
                        assertEquals(positions.size() - 1, survival.output.size());
                        assertTrue(survival.output.stream().allMatch(s -> s.is(FieldResources.WEED.get().asItem()) && s.getCount() == 1));
                        assertEquals(positions.size(), survivalTool.getDamageValue());
                        assertEquals(positions.size() * tier.levelIncrease(), SickleState.get(survivalTool).level(), 1e-12);
                        assertEquals(positions.size(), survival.calls.stream().filter("effort"::equals).count());
                        assertEquals(positions.size() - 1, survival.calls.stream().filter("harvest"::equals).count());

                        // Creative
                        var creativeTool = new ItemStack(item);
                        var before = new SickleState(42, charge, false);
                        creativeTool.set(ToolContent.SICKLE_STATE.get(), before);
                        creativeTool.setDamageValue(5);
                        var creative = new MixedField(creativeTool);
                        for (var pos : positions) creative.weed(pos);
                        creative.weed(outside);
                        assertEquals(positions.size(), SickleArea.perform(BlockPos.ZERO, facing, creativeTool, true, creative, () -> fail("creative task")));
                        assertEquals(Set.of(BlockPos.ZERO, outside), creative.weeds);
                        assertTrue(creative.output.isEmpty());
                        assertFalse(creative.calls.contains("harvest"));
                        assertFalse(creative.calls.contains("canHarvest"));
                        assertEquals(5, creativeTool.getDamageValue());
                        assertEquals(before, SickleState.get(creativeTool));
                    }
                }
            }
        }
    }

    @Test void denialsDepletedToolAndMixedWeedCropAreaRespectContract() throws Exception {
        try (var resources = new CropTestSupport(directory)) {
            // Denied target does not charge; outside untouched
            var tool = new ItemStack(ToolContent.SICKLE_COPPER.get());
            tool.set(ToolContent.SICKLE_STATE.get(), new SickleState(0, 1, false));
            var field = new MixedField(tool);
            var left = new BlockPos(-1, 0, 0);
            var right = new BlockPos(1, 0, 0);
            var outside = new BlockPos(0, 0, -1);
            field.weed(left);
            field.weed(BlockPos.ZERO);
            field.crop(right, "cucumber", 10);
            field.weed(outside);
            field.denied.add(left);
            assertEquals(2, SickleArea.perform(BlockPos.ZERO, Direction.SOUTH, tool, false, field, () -> field.task(RULE)));
            assertEquals(Set.of(left, BlockPos.ZERO, outside), field.weeds);
            assertTrue(field.crops.isEmpty());
            assertEquals(1, field.output.size());
            assertEquals(2, tool.getDamageValue());

            // Depleted tool stops after final durability point
            var almostBroken = new ItemStack(ToolContent.SICKLE_COPPER.get());
            almostBroken.set(ToolContent.SICKLE_STATE.get(), new SickleState(0, 1, false));
            almostBroken.setDamageValue(ToolTier.COPPER.durability() - 1);
            var depleted = new MixedField(almostBroken);
            for (var pos : SickleArea.positions(BlockPos.ZERO, Direction.SOUTH, ToolTier.COPPER)) depleted.weed(pos);
            assertEquals(1, SickleArea.perform(BlockPos.ZERO, Direction.SOUTH, almostBroken, false, depleted, () -> depleted.task(RULE)));
            assertEquals(ToolTier.COPPER.durability(), almostBroken.getDamageValue());
            assertFalse(SickleItem.canUse(almostBroken));
            assertEquals(2, depleted.weeds.size());

            // Already broken tool cuts nothing
            assertEquals(0, SickleArea.perform(BlockPos.ZERO, Direction.SOUTH, almostBroken, false, depleted, () -> fail("broken tool")));

            // Mixed area cuts both weed and crop and pays per candidate
            var mixedTool = new ItemStack(ToolContent.SICKLE_COPPER.get());
            mixedTool.set(ToolContent.SICKLE_STATE.get(), new SickleState(0, 1, false));
            var mixed = new MixedField(mixedTool);
            mixed.weed(left);
            mixed.weed(BlockPos.ZERO);
            mixed.crop(right, "cucumber", 10);
            assertEquals(3, SickleArea.perform(BlockPos.ZERO, Direction.SOUTH, mixedTool, false, mixed, () -> mixed.task(RULE)));
            assertEquals(Set.of(BlockPos.ZERO), mixed.weeds);
            assertTrue(mixed.crops.isEmpty());
            assertEquals(2, mixed.output.size());
            assertEquals(3, mixedTool.getDamageValue());
        }
    }
}
