package harvestfestival.crops;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import harvestfestival.calendar.Season;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class CropGrowthTest {
    @TempDir Path directory;

    private static CropDefinition def(String name) {
        return CropDefinitions.INSTANCE.get(Identifier.parse("harvestfestival:" + name));
    }

    @Test
    void unifiedOrchardSettingsDefaultsAndSyncSnapshotRoundTrip() throws Exception {
        try (var reader = new InputStreamReader(
                getClass().getResourceAsStream("/data/harvestfestival/orchard/settings.json"),
                StandardCharsets.UTF_8)) {
            var parsed = OrchardSettings.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseReader(reader)).getOrThrow();
            assertEquals(OrchardSettings.DEFAULT, parsed);
            assertTrue(parsed.daily());
            assertFalse(parsed.bonemeal());
            assertTrue(parsed.seasonalBonemeal());
            assertEquals(0, parsed.sprinklerConsumption());
        }

        // Each option in orchard/settings.json must be optional and independent.
        assertEquals(OrchardSettings.DEFAULT,
                OrchardSettings.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{}")).getOrThrow());
        assertEquals(new OrchardSettings(true, true, true, 0),
                OrchardSettings.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"enable_bonemeal\":true}")).getOrThrow());
        assertEquals(new OrchardSettings(false, false, true, 0),
                OrchardSettings.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"trees_grow_daily\":false}")).getOrThrow());
        assertEquals(new OrchardSettings(true, true, false, 0),
                OrchardSettings.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(
                        "{\"enable_bonemeal\":true,\"seasonal_bonemeal\":false}")).getOrThrow());
        assertEquals(new OrchardSettings(true, false, true, 100),
                OrchardSettings.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(
                        "{\"sprinkler_daily_consumption\":100}")).getOrThrow());
        assertTrue(OrchardSettings.CODEC.parse(JsonOps.INSTANCE,
                JsonParser.parseString("{\"enable_bonemeal\":\"yes\"}")).isError());

        var full = new OrchardSync.Snapshot(
                Map.of("peach", new OrchardSync.Info(36, 40, 2, "summer")),
                true,
                false);
        var encoded = OrchardSync.Snapshot.CODEC.encodeStart(JsonOps.INSTANCE, full).getOrThrow();
        assertEquals(full, OrchardSync.Snapshot.CODEC.parse(JsonOps.INSTANCE, encoded).getOrThrow());

        var legacyJson = JsonParser.parseString("{\"trees\":{},\"bonemeal\":true}");
        var legacy = OrchardSync.Snapshot.CODEC.parse(JsonOps.INSTANCE, legacyJson).getOrThrow();
        assertTrue(legacy.bonemeal());
        assertTrue(legacy.seasonalBonemeal());

        assertTrue(CropContent.CROP.get().defaultBlockState().isRandomlyTicking());
        assertInstanceOf(BonemealableBlock.class, CropContent.CROP.get());
        assertInstanceOf(BonemealableBlock.class, CropContent.CROP_TOP.get());
    }

    @Test
    void growsDailyFalsePausesAdvanceButKeepsDroughtAndSeasonDeath() throws Exception {
        try (var fixture = new CropTestSupport(directory)) {
            var turnip = def("turnip");
            var watered = CropLifecycle.newDay(CropState.planted(turnip.id()), turnip, Season.SPRING, true, false, false);
            assertEquals(1, watered.stage());
            assertFalse(watered.dead());
            assertEquals(1, watered.dryDays());

            var dryIntegrated = CropLifecycle.newDay(
                    new CropState(turnip.id(), 2, 3, false, 0), turnip, Season.SPRING, false, false, false);
            assertTrue(dryIntegrated.dead());
            assertEquals(2, dryIntegrated.stage());

            var dryDedicated = CropLifecycle.newDay(
                    new CropState(turnip.id(), 2, 3, false, 0), turnip, Season.SPRING, false, true, false);
            assertFalse(dryDedicated.dead());
            assertEquals(2, dryDedicated.stage());
            assertEquals(3, dryDedicated.dryDays());

            assertTrue(CropLifecycle.newDay(CropState.planted(turnip.id()), turnip, Season.SUMMER, true, false, false).dead());
            assertTrue(CropLifecycle.newDay(CropState.planted(turnip.id()), turnip, null, true, false, false).dead());

            var grass = def("grass");
            var pausedGrass = CropLifecycle.newDay(CropState.planted(grass.id()), grass, Season.SPRING, false, false, false);
            assertEquals(1, pausedGrass.stage());
            assertFalse(pausedGrass.dead());
            assertTrue(CropLifecycle.newDay(CropState.planted(grass.id()), grass, null, false, false, false).dead());
        }
    }

    @Test
    void randomTickChecksDailyToggleDeadLightRollAndSeason() throws Exception {
        try (var fixture = new CropTestSupport(directory)) {
            var turnip = def("turnip");
            var living = CropState.planted(turnip.id());
            assertTrue(CropLifecycle.canRandomGrow(living, turnip, Season.SPRING, 9, false, 0));
            assertFalse(CropLifecycle.canRandomGrow(living, turnip, Season.SPRING, 9, true, 0));
            assertFalse(CropLifecycle.canRandomGrow(living, turnip, Season.SPRING, 8, false, 0));
            assertFalse(CropLifecycle.canRandomGrow(living, turnip, Season.SPRING, 9, false, 1));
            assertFalse(CropLifecycle.canRandomGrow(living, turnip, Season.SUMMER, 9, false, 0));
            assertFalse(CropLifecycle.canRandomGrow(living, turnip, null, 9, false, 0));
            assertFalse(CropLifecycle.canRandomGrow(
                    new CropState(turnip.id(), 1, 1, true, 0), turnip, Season.SPRING, 9, false, 0));
            assertFalse(CropLifecycle.canRandomGrow(
                    new CropState(turnip.id(), turnip.maturity(), 1, false, 0), turnip, Season.SPRING, 9, false, 0));
            assertFalse(CropLifecycle.canRandomGrow(living, null, Season.SPRING, 9, false, 0));
        }
    }

    @Test
    void bonemealRulesRespectSettingsNullSeasonWitheredAndMaturityWithoutWater() throws Exception {
        try (var fixture = new CropTestSupport(directory)) {
            var turnip = def("turnip");
            var dryLiving = new CropState(turnip.id(), 1, 3, false, 0);
            var dead = new CropState(turnip.id(), 1, 3, true, 0);
            var mature = new CropState(turnip.id(), turnip.maturity(), 3, false, 0);

            assertFalse(CropLifecycle.canBonemeal(dryLiving, turnip, Season.SPRING, false, false, true));
            assertFalse(CropLifecycle.canBonemeal(dryLiving, turnip, Season.SPRING, true, true, false));
            assertFalse(CropLifecycle.canBonemeal(dead, turnip, Season.SPRING, false, true, false));
            assertFalse(CropLifecycle.canBonemeal(mature, turnip, Season.SPRING, false, true, false));

            assertTrue(CropLifecycle.canBonemeal(dryLiving, turnip, Season.SPRING, false, true, true));
            assertFalse(CropLifecycle.canBonemeal(dryLiving, turnip, Season.WINTER, false, true, true));
            assertFalse(CropLifecycle.canBonemeal(dryLiving, turnip, null, false, true, true));

            assertTrue(CropLifecycle.canBonemeal(dryLiving, turnip, Season.WINTER, false, true, false));
            assertTrue(CropLifecycle.canBonemeal(dryLiving, turnip, null, false, true, false));

            var advanced = CropLifecycle.advanceOneStage(dryLiving, turnip);
            assertEquals(new CropState(turnip.id(), 2, 3, false, 0), advanced);
            assertNull(CropLifecycle.advanceOneStage(mature, turnip));
            assertNull(CropLifecycle.advanceOneStage(dead, turnip));

            var witheredTop = CropContent.CROP_TOP.get().defaultBlockState().setValue(CropBlock.WITHERED, true);
            assertFalse(CropContent.CROP_TOP.get().isValidBonemealTarget(null, BlockPos.ZERO.above(), witheredTop));
            assertTrue(CropContent.CROP_TOP.get().isBonemealSuccess(null, null, BlockPos.ZERO.above(), witheredTop));
        }
    }

    @Test
    void bonemealStepHandlesDoubleGrassObstructionAndFruitTransformWithoutWater() throws Exception {
        try (var fixture = new CropTestSupport(directory)) {
            var grass = def("grass");
            var beforeGrass = new CropState(grass.id(), 5, 3, false, 0);
            var grassEntity = CropRegrowthTest.entity(beforeGrass);
            var target = new SpecialCropTest.Target();
            target.allow = false;
            var nextGrass = CropLifecycle.advanceOneStage(beforeGrass, grass);
            assertFalse(CropGrowth.apply(grassEntity, grass, nextGrass, target));
            assertEquals(beforeGrass, grassEntity.crop());
            assertNull(target.top);
            target.allow = true;
            assertTrue(CropGrowth.apply(grassEntity, grass, nextGrass, target));
            assertEquals(6, grassEntity.crop().stage());
            assertEquals(6, target.top.stage());

            for (String fruit : List.of("watermelon", "pumpkin")) {
                var cropDef = def(fruit);
                var preMature = new CropState(cropDef.id(), cropDef.maturity() - 1, 3, false, 0);
                var entity = CropRegrowthTest.entity(preMature);
                var fruitTarget = new SpecialCropTest.Target();
                assertTrue(CropGrowth.apply(entity, cropDef, CropLifecycle.advanceOneStage(preMature, cropDef), fruitTarget));
                assertEquals(1, fruitTarget.fruits);
                assertEquals(CropState.INVALID, entity.crop());
            }
        }
    }

    @Test
    void snapshotCaptureRollbackRestoresPreviousCropStateOnBaseOrTopMismatch() throws Exception {
        try (var fixture = new CropTestSupport(directory)) {
            BlockPos basePos = new BlockPos(2, 64, 2);
            BlockPos topPos = basePos.above();
            CropState beforeFruit = new CropState(def("watermelon").id(), 10, 2, false, 0);
            BlockState melon = Blocks.MELON.defaultBlockState();
            BlockState cropState = CropContent.CROP.get().defaultBlockState();

            var fruitCaptured = new CropGrowth.CapturedCrop(basePos, beforeFruit, melon, null, null);
            var restored = new AtomicReference<CropState>();
            CropGrowth.finishCaptured(fruitCaptured, pos -> melon, restored::set);
            assertNull(restored.get());
            CropGrowth.finishCaptured(fruitCaptured, pos -> cropState, restored::set);
            assertEquals(beforeFruit, restored.get());

            CropState beforeGrass = new CropState(def("grass").id(), 5, 1, false, 0);
            BlockState expectedTop = CropContent.CROP_TOP.get().defaultBlockState().setValue(CropTopBlock.STAGE, 6);
            var grassCaptured = new CropGrowth.CapturedCrop(basePos, beforeGrass, cropState, topPos, expectedTop);
            restored.set(null);
            CropGrowth.finishCaptured(grassCaptured, pos -> pos.equals(topPos) ? expectedTop : cropState, restored::set);
            assertNull(restored.get());
            CropGrowth.finishCaptured(grassCaptured, pos -> pos.equals(topPos) ? Blocks.AIR.defaultBlockState() : cropState, restored::set);
            assertEquals(beforeGrass, restored.get());
        }
    }

    @Test
    void cropTooltipInfoRoundTripsMaturityAndDoubleFromWithLegacyDefaults() throws Exception {
        try (var fixture = new CropTestSupport(directory)) {
            var grassInfo = CropTooltipInfo.fromDefinition(def("grass"));
            assertEquals(11, grassInfo.maturity());
            assertEquals(6, grassInfo.doubleFrom());
            assertFalse(grassInfo.transforms());
            var encoded = CropTooltipInfo.CODEC.encodeStart(JsonOps.INSTANCE, grassInfo).getOrThrow();
            assertEquals(grassInfo, CropTooltipInfo.CODEC.parse(JsonOps.INSTANCE, encoded).getOrThrow());

            var legacyJson = encoded.getAsJsonObject().deepCopy();
            legacyJson.remove("maturity");
            legacyJson.remove("double_from");
            legacyJson.remove("transforms");
            var legacy = CropTooltipInfo.CODEC.parse(JsonOps.INSTANCE, legacyJson).getOrThrow();
            assertEquals(0, legacy.maturity());
            assertEquals(0, legacy.doubleFrom());
            assertFalse(legacy.transforms());

            for (String fruit : List.of("watermelon", "pumpkin")) {
                var fruitInfo = CropTooltipInfo.fromDefinition(def(fruit));
                assertTrue(fruitInfo.transforms());
                var fruitEncoded = CropTooltipInfo.CODEC.encodeStart(JsonOps.INSTANCE, fruitInfo).getOrThrow();
                assertEquals(fruitInfo, CropTooltipInfo.CODEC.parse(JsonOps.INSTANCE, fruitEncoded).getOrThrow());
            }
            assertFalse(CropTooltipInfo.fromDefinition(def("turnip")).transforms());
        }
    }

    @Test
    void clientHarvestOnlyConsumesRightClickForHarvestableLivingCrops() throws Exception {
        try (var fixture = new CropTestSupport(directory)) {
            BlockState living = CropContent.CROP.get().defaultBlockState();
            BlockState withered = living.setValue(CropBlock.WITHERED, true);

            var turnipDef = def("turnip");
            var turnipInfo = CropTooltipInfo.fromDefinition(turnipDef);
            assertFalse(CropBlock.canClientHarvest(withered, new CropState(turnipDef.id(), 5, 1, false, 0), turnipInfo));
            assertFalse(CropBlock.canClientHarvest(living, new CropState(turnipDef.id(), 5, 1, true, 0), turnipInfo));
            assertFalse(CropBlock.canClientHarvest(living, new CropState(turnipDef.id(), 5, 1, false, 0), null));
            assertFalse(CropBlock.canClientHarvest(living, new CropState(turnipDef.id(), 4, 1, false, 0), turnipInfo));
            assertFalse(CropBlock.canClientHarvest(living, new CropState(turnipDef.id(), 5, 1, false, 1), turnipInfo));
            assertTrue(CropBlock.canClientHarvest(living, new CropState(turnipDef.id(), 5, 1, false, 0), turnipInfo));

            var cucumberDef = def("cucumber");
            var cucumberInfo = CropTooltipInfo.fromDefinition(cucumberDef);
            assertFalse(CropBlock.canClientHarvest(living, new CropState(cucumberDef.id(), 9, 1, false, 0), cucumberInfo));
            assertTrue(CropBlock.canClientHarvest(living, new CropState(cucumberDef.id(), 10, 1, false, 7), cucumberInfo));
            assertFalse(CropBlock.canClientHarvest(living, new CropState(cucumberDef.id(), 10, 1, false, 8), cucumberInfo));

            var grassDef = def("grass");
            var grassInfo = CropTooltipInfo.fromDefinition(grassDef);
            assertFalse(CropBlock.canClientHarvest(living, new CropState(grassDef.id(), 11, 1, false, 0), grassInfo));

            for (String fruit : List.of("watermelon", "pumpkin")) {
                var fruitDef = def(fruit);
                var fruitInfo = CropTooltipInfo.fromDefinition(fruitDef);
                assertFalse(CropBlock.canClientHarvest(living, new CropState(fruitDef.id(), fruitDef.maturity(), 1, false, 0), fruitInfo));
            }
        }
    }

    @Test
    void settleEntriesSkipsUnloadedPositionsReversesMultipleCapturesAndNotifiesOnMatch() throws Exception {
        try (var fixture = new CropTestSupport(directory)) {
            BlockPos basePos = new BlockPos(4, 64, 4);
            BlockPos topPos = basePos.above();
            var turnipId = def("turnip").id();
            var grassId = def("grass").id();
            BlockState cropA = CropContent.CROP.get().defaultBlockState();
            BlockState cropB = cropA.setValue(CropBlock.APPEARANCE, 5);
            BlockState top = CropContent.CROP_TOP.get().defaultBlockState().setValue(CropTopBlock.STAGE, 6);

            // Unloaded base skips stateAt, rollback, and notify.
            var calls = new AtomicInteger();
            var unloadedBase = new CropGrowth.CapturedCrop(basePos, new CropState(turnipId, 1, 1, false, 0), cropB, null, null);
            CropGrowth.settleEntries(List.of(unloadedBase), pos -> false,
                    pos -> { calls.incrementAndGet(); return cropA; },
                    (pos, state) -> calls.incrementAndGet(),
                    pos -> calls.incrementAndGet());
            assertEquals(0, calls.get());

            // Unloaded top skips stateAt, rollback, and notify.
            var unloadedTop = new CropGrowth.CapturedCrop(basePos, new CropState(grassId, 5, 1, false, 0), cropA, topPos, top);
            CropGrowth.settleEntries(List.of(unloadedTop), pos -> pos.equals(basePos),
                    pos -> { calls.incrementAndGet(); return cropA; },
                    (pos, state) -> calls.incrementAndGet(),
                    pos -> calls.incrementAndGet());
            assertEquals(0, calls.get());

            // Two captures on same position settle in reverse order so initial stage 1 wins.
            var stage1 = new CropState(turnipId, 1, 1, false, 0);
            var stage2 = new CropState(turnipId, 2, 1, false, 0);
            var cap1 = new CropGrowth.CapturedCrop(basePos, stage1, cropB, null, null);
            var cap2 = new CropGrowth.CapturedCrop(basePos, stage2, cropB, null, null);
            var restored = new AtomicReference<CropState>();
            var notified = new ArrayList<BlockPos>();
            CropGrowth.settleEntries(List.of(cap1, cap2), pos -> true,
                    pos -> cropA,
                    (pos, state) -> restored.set(state),
                    notified::add);
            assertEquals(stage1, restored.get());
            assertTrue(notified.isEmpty());

            // Matched base + top notifies both positions with zero rollback.
            restored.set(null);
            CropGrowth.settleEntries(List.of(unloadedTop), pos -> true,
                    pos -> pos.equals(topPos) ? top : cropA,
                    (pos, state) -> restored.set(state),
                    notified::add);
            assertNull(restored.get());
            assertEquals(List.of(basePos, topPos), notified);
        }
    }
}
