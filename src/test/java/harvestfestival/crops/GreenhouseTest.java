package harvestfestival.crops;

import harvestfestival.calendar.Season;
import harvestfestival.calendar.SeasonService;
import harvestfestival.core.HfTags;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class GreenhouseTest {
    @TempDir Path directory;

    private static final List<String> STAINED_COLORS = List.of(
            "white", "orange", "magenta", "light_blue",
            "yellow", "lime", "pink", "gray",
            "light_gray", "cyan", "purple", "blue",
            "brown", "green", "red", "black");

    private static CropDefinition def(String name) {
        return CropDefinitions.INSTANCE.get(Identifier.parse("harvestfestival:" + name));
    }

    private static Greenhouse.Column mapColumn(
            Map<BlockPos, BlockState> blocks,
            Set<BlockPos> unavailable,
            Set<BlockPos> skyBlocked) {
        return mapColumn(blocks, unavailable, skyBlocked, 0);
    }

    private static Greenhouse.Column mapColumn(
            Map<BlockPos, BlockState> blocks,
            Set<BlockPos> unavailable,
            Set<BlockPos> skyBlocked,
            int blockLight) {
        return new Greenhouse.Column() {
            @Override
            public boolean available(BlockPos pos) {
                return !unavailable.contains(pos);
            }

            @Override
            public BlockState state(BlockPos pos) {
                assertFalse(unavailable.contains(pos), "Unavailable position queried: " + pos);
                return blocks.getOrDefault(pos, Blocks.AIR.defaultBlockState());
            }

            @Override
            public boolean skyAboveGlass(BlockPos glassPos) {
                return !skyBlocked.contains(glassPos);
            }

            @Override
            public int artificialLight(BlockPos origin) {
                return blockLight;
            }
        };
    }

    @Test
    void greenhouseGlassTagContainsAllVanillaGlassAndExcludesNonGlassBlocks() throws Exception {
        try (var fixture = new CropTestSupport(directory)) {
            assertSame(HfTags.GREENHOUSE_GLASS, Greenhouse.GLASS);
            assertEquals("harvestfestival:greenhouse_glass", Greenhouse.GLASS.location().toString());
            assertTrue(Blocks.GLASS.defaultBlockState().is(Greenhouse.GLASS));
            assertTrue(Blocks.TINTED_GLASS.defaultBlockState().is(Greenhouse.GLASS));
            for (String color : STAINED_COLORS) {
                Block stained = BuiltInRegistries.BLOCK.getOptional(
                        Identifier.parse("minecraft:" + color + "_stained_glass")).orElseThrow();
                assertTrue(stained.defaultBlockState().is(Greenhouse.GLASS), "Missing " + color + "_stained_glass");
            }
            assertFalse(Blocks.STONE.defaultBlockState().is(Greenhouse.GLASS));
            assertFalse(Blocks.OAK_PLANKS.defaultBlockState().is(Greenhouse.GLASS));
            assertFalse(Blocks.OAK_LOG.defaultBlockState().is(Greenhouse.GLASS));
            assertFalse(Blocks.GLASS_PANE.defaultBlockState().is(Greenhouse.GLASS));
            assertFalse(Blocks.AIR.defaultBlockState().is(Greenhouse.GLASS));
        }
    }

    @Test
    void coverDetectionChecksHeightBoundsOpacitySkyAccessAndAvailability() throws Exception {
        try (var fixture = new CropTestSupport(directory)) {
            BlockPos origin = new BlockPos(0, 64, 0);

            // Minimum height (y + 1) and maximum height (y + 16) pass; y + 17 and y + 0 fail.
            assertTrue(Greenhouse.hasCover(origin, mapColumn(
                    Map.of(origin.above(1), Blocks.GLASS.defaultBlockState()), Set.of(), Set.of())));
            assertTrue(Greenhouse.hasCover(origin, mapColumn(
                    Map.of(origin.above(16), Blocks.GLASS.defaultBlockState()), Set.of(), Set.of())));
            assertFalse(Greenhouse.hasCover(origin, mapColumn(
                    Map.of(origin.above(17), Blocks.GLASS.defaultBlockState()), Set.of(), Set.of())));
            assertFalse(Greenhouse.hasCover(origin, mapColumn(
                    Map.of(origin, Blocks.GLASS.defaultBlockState()), Set.of(), Set.of())));
            assertFalse(Greenhouse.hasCover(origin, mapColumn(Map.of(), Set.of(), Set.of())));

            // Non-opaque intermediate blocks (crop top, sprinkler, torch) allow cover; tinted glass works as roof.
            assertTrue(Greenhouse.hasCover(origin, mapColumn(Map.of(
                    origin.above(1), CropContent.CROP_TOP.get().defaultBlockState(),
                    origin.above(2), OrchardContent.OLD.get().defaultBlockState(),
                    origin.above(3), Blocks.TORCH.defaultBlockState(),
                    origin.above(4), Blocks.TINTED_GLASS.defaultBlockState()), Set.of(), Set.of())));

            // Opaque intermediate blocks block cover for common crops (including slabs and logs).
            for (BlockState blocker : List.of(
                    Blocks.STONE.defaultBlockState(),
                    Blocks.DIRT.defaultBlockState(),
                    Blocks.OAK_PLANKS.defaultBlockState(),
                    Blocks.OAK_SLAB.defaultBlockState(),
                    Blocks.OAK_LOG.defaultBlockState())) {
                assertFalse(Greenhouse.hasCover(origin, mapColumn(Map.of(
                        origin.above(2), blocker,
                        origin.above(5), Blocks.GLASS.defaultBlockState()), Set.of(), Set.of())),
                        "Expected blocker to deny greenhouse: " + blocker);
            }

            // Obstruction above glass fails sky access check.
            assertFalse(Greenhouse.hasCover(origin, mapColumn(
                    Map.of(origin.above(4), Blocks.GLASS.defaultBlockState()),
                    Set.of(),
                    Set.of(origin.above(4)))));

            // Unavailable position stops the scan without querying state or sky.
            AtomicInteger skyChecks = new AtomicInteger();
            var unavailableColumn = new Greenhouse.Column() {
                @Override public boolean available(BlockPos pos) { return !pos.equals(origin.above(3)); }
                @Override public BlockState state(BlockPos pos) {
                    assertNotEquals(origin.above(3), pos);
                    return pos.equals(origin.above(5)) ? Blocks.GLASS.defaultBlockState() : Blocks.AIR.defaultBlockState();
                }
                @Override public boolean skyAboveGlass(BlockPos glassPos) {
                    skyChecks.incrementAndGet();
                    return true;
                }
                @Override public int artificialLight(BlockPos pos) {
                    return 15;
                }
            };
            assertFalse(Greenhouse.hasCover(origin, unavailableColumn));
            assertEquals(0, skyChecks.get());
        }
    }

    @Test
    void treePassThroughAllowsTrunkAndLeavesUnderGlassButStillBlocksNonTreeSolids() throws Exception {
        try (var fixture = new CropTestSupport(directory)) {
            BlockPos origin = new BlockPos(0, 64, 0);
            Map<BlockPos, BlockState> peachColumn = new HashMap<>();
            for (int dy = 1; dy <= 8; dy++) {
                peachColumn.put(origin.above(dy), Blocks.OAK_LOG.defaultBlockState());
            }
            peachColumn.put(origin.above(9), OrchardContent.TREES.get("peach").leaves().get().defaultBlockState());
            peachColumn.put(origin.above(10), OrchardContent.TREES.get("peach").leaves().get().defaultBlockState());
            peachColumn.put(origin.above(12), Blocks.GLASS.defaultBlockState());

            // Tree pass-through accepts the mature trunk/canopy under glass; common crop cover rejects oak logs.
            assertTrue(Greenhouse.hasCover(origin, mapColumn(peachColumn, Set.of(), Set.of()), Greenhouse::isTreePart));
            assertFalse(Greenhouse.hasCover(origin, mapColumn(peachColumn, Set.of(), Set.of())));

            // Non-tree solid blocks still deny greenhouse cover for trees.
            peachColumn.put(origin.above(11), Blocks.STONE.defaultBlockState());
            assertFalse(Greenhouse.hasCover(origin, mapColumn(peachColumn, Set.of(), Set.of()), Greenhouse::isTreePart));

            peachColumn.put(origin.above(11), Blocks.OAK_PLANKS.defaultBlockState());
            assertFalse(Greenhouse.hasCover(origin, mapColumn(peachColumn, Set.of(), Set.of()), Greenhouse::isTreePart));
        }
    }

    @Test
    void seasonServiceHookSupportsGreenhouseOverrideAndRejectsNullSeasonDimensions() {
        try {
            SeasonService.register(new SeasonService() {
                @Override public Season getSeason(MinecraftServer server) { return Season.WINTER; }
                @Override public Season getSeason(Level level) { return Season.WINTER; }
                @Override public boolean isGreenhouse(LevelReader level, BlockPos pos) { return true; }
            });
            // Non-null season honors the SeasonService bridge (even with null LevelReader short-circuiting before world scan).
            assertTrue(Greenhouse.isProtected(null, BlockPos.ZERO, Season.WINTER) == false);
            // Null agriculturalSeason (Nether/End) must stay unprotected even if SeasonService reports greenhouse.
            assertFalse(Greenhouse.isProtected(null, BlockPos.ZERO, null));
            assertFalse(Greenhouse.isTreeProtected(null, BlockPos.ZERO, null));

            LevelReader dummyLevel = (LevelReader) java.lang.reflect.Proxy.newProxyInstance(
                    LevelReader.class.getClassLoader(),
                    new Class<?>[]{LevelReader.class},
                    (proxy, method, args) -> {
                        throw new AssertionError("Should not query world when SeasonService.isGreenhouse returns true: " + method.getName());
                    });
            assertTrue(Greenhouse.isProtected(dummyLevel, BlockPos.ZERO, Season.WINTER));
            assertTrue(Greenhouse.isTreeProtected(dummyLevel, BlockPos.ZERO, Season.WINTER));
            assertFalse(Greenhouse.isProtected(dummyLevel, BlockPos.ZERO, null));
            assertFalse(Greenhouse.isTreeProtected(dummyLevel, BlockPos.ZERO, null));
        } finally {
            SeasonService.reset();
        }
        assertFalse(SeasonService.defaultService().isGreenhouse(null, BlockPos.ZERO));
    }

    @Test
    void greenhouseProtectsOutOfSeasonCommonCropsWhilePreservingWaterDroughtAndNullSeasonRules() throws Exception {
        try (var fixture = new CropTestSupport(directory)) {
            CropDefinition turnip = def("turnip");
            CropState planted = CropState.planted(turnip.id());

            // Out of season (WINTER): dies without greenhouse, grows with greenhouse when watered.
            assertTrue(CropLifecycle.newDay(planted, turnip, Season.WINTER, true, false, true, false).dead());
            CropState grown = CropLifecycle.newDay(planted, turnip, Season.WINTER, true, false, true, true);
            assertFalse(grown.dead());
            assertEquals(2, grown.stage());
            assertEquals(1, grown.dryDays());

            // Water requirement and drought death stay active inside the greenhouse.
            CropState dryStart = new CropState(turnip.id(), 2, turnip.droughtLimit() + 1, false, 0);
            assertTrue(CropLifecycle.newDay(dryStart, turnip, Season.WINTER, false, false, true, true).dead());
            CropState dryDedicated = CropLifecycle.newDay(dryStart, turnip, Season.WINTER, false, true, true, true);
            assertFalse(dryDedicated.dead());
            assertEquals(2, dryDedicated.stage());

            // growsDaily = false pauses stage advance inside greenhouse without seasonal death, preserving drought.
            CropState paused = CropLifecycle.newDay(planted, turnip, Season.WINTER, true, false, false, true);
            assertFalse(paused.dead());
            assertEquals(1, paused.stage());
            assertTrue(CropLifecycle.newDay(dryStart, turnip, Season.WINTER, false, false, false, true).dead());

            // Grass (no water required) survives and grows in winter under greenhouse.
            CropDefinition grass = def("grass");
            CropState grassGrown = CropLifecycle.newDay(CropState.planted(grass.id()), grass, Season.WINTER, false, false, true, true);
            assertFalse(grassGrown.dead());
            assertEquals(2, grassGrown.stage());

            // Nether/End (season == null) still kills even if greenhouse flag is passed true.
            assertTrue(CropLifecycle.newDay(planted, turnip, null, true, false, true, true).dead());
            assertTrue(CropLifecycle.newDay(CropState.planted(grass.id()), grass, null, false, false, true, true).dead());
        }
    }

    @Test
    void randomTickAndBonemealHonorGreenhouseOnServerAndClientWithoutGhostSwing() throws Exception {
        try (var fixture = new CropTestSupport(directory)) {
            CropDefinition turnip = def("turnip");
            CropState living = CropState.planted(turnip.id());
            CropState dead = new CropState(turnip.id(), 1, 1, true, 0);
            CropState mature = new CropState(turnip.id(), turnip.maturity(), 1, false, 0);

            // randomTick out of season
            assertFalse(CropLifecycle.canRandomGrow(living, turnip, Season.WINTER, 9, false, 0, false));
            assertTrue(CropLifecycle.canRandomGrow(living, turnip, Season.WINTER, 9, false, 0, true));
            assertFalse(CropLifecycle.canRandomGrow(living, turnip, Season.WINTER, 8, false, 0, true));
            assertFalse(CropLifecycle.canRandomGrow(living, turnip, Season.WINTER, 9, false, 1, true));
            assertFalse(CropLifecycle.canRandomGrow(living, turnip, Season.WINTER, 9, true, 0, true));
            assertFalse(CropLifecycle.canRandomGrow(living, turnip, null, 9, false, 0, true));

            // Server bonemeal rules with seasonal_bonemeal = true
            assertFalse(CropLifecycle.canBonemeal(living, turnip, Season.WINTER, false, true, true, false));
            assertTrue(CropLifecycle.canBonemeal(living, turnip, Season.WINTER, false, true, true, true));
            assertFalse(CropLifecycle.canBonemeal(living, turnip, null, false, true, true, true));
            assertFalse(CropLifecycle.canBonemeal(living, turnip, Season.WINTER, true, true, true, true));
            assertFalse(CropLifecycle.canBonemeal(dead, turnip, Season.WINTER, false, true, true, true));
            assertFalse(CropLifecycle.canBonemeal(mature, turnip, Season.WINTER, false, true, true, true));
            assertFalse(CropLifecycle.canBonemeal(living, turnip, Season.WINTER, false, false, true, true));

            // Client bonemeal season guard mirrors server rules
            assertFalse(CropBlock.canClientBonemealSeason(Season.WINTER, turnip.seasons(), false));
            assertTrue(CropBlock.canClientBonemealSeason(Season.WINTER, turnip.seasons(), true));
            assertTrue(CropBlock.canClientBonemealSeason(Season.SPRING, turnip.seasons(), false));
            assertFalse(CropBlock.canClientBonemealSeason(null, turnip.seasons(), false));
            assertFalse(CropBlock.canClientBonemealSeason(null, turnip.seasons(), true));
        }
    }

    @Test
    void fruitTreesGrowAndFruitOutOfSeasonUnderGreenhouseAndPreserveFruitsInDailyCleanup() throws Exception {
        try (var fixture = new CropTestSupport(directory)) {
            for (String species : OrchardContent.TREES.keySet()) {
                TreeDefinition definition = TreeDefinitions.INSTANCE.get(species);
                assertNotNull(definition, species);
                Season offSeason = definition.season().equals("summer") ? Season.AUTUMN : Season.SUMMER;

                // Winter: paused without greenhouse, advances and fruits with greenhouse.
                var pausedSpace = new OrchardTest.Space();
                assertEquals(1, TreeLifecycle.advance(1, definition, Season.WINTER, pausedSpace, false));
                assertEquals(definition.maximum(), TreeLifecycle.advance(definition.maximum(), definition, Season.WINTER, pausedSpace, false));
                assertEquals(0, pausedSpace.fruits);

                var ghSpace = new OrchardTest.Space();
                assertEquals(2, TreeLifecycle.advance(1, definition, Season.WINTER, ghSpace, true));
                assertEquals(definition.regrow(), TreeLifecycle.advance(definition.maximum(), definition, Season.WINTER, ghSpace, true));
                assertEquals(1, ghSpace.fruits);

                // Off-season fruiting via TreeProducers.advanceMature.
                var producer = TreeProducersTest.mature(species, definition.maximum());
                var data = new TreeProducers(List.of(producer));
                var noGhSpace = new OrchardTest.Space();
                data.advanceMature(producer, definition, offSeason, noGhSpace, false);
                assertEquals(0, noGhSpace.fruits);
                assertEquals(definition.maximum(), producer.stage);

                var withGhSpace = new OrchardTest.Space();
                data.advanceMature(producer, definition, offSeason, withGhSpace, true);
                assertEquals(1, withGhSpace.fruits);
                assertEquals(definition.regrow(), producer.stage);

                // Nether/End (season == null): grows up to maximum, never fruits even with greenhouse = true.
                var nullSpace = new OrchardTest.Space();
                assertEquals(2, TreeLifecycle.advance(1, definition, null, nullSpace, true));
                assertEquals(definition.maximum(), TreeLifecycle.advance(definition.maximum(), definition, null, nullSpace, true));
                assertEquals(0, nullSpace.fruits);

                // OrchardDaily.shouldRemoveFruit keeps out-of-season fruit only when greenhouse protected.
                Season fruitingSeason = Season.valueOf(definition.season().toUpperCase(java.util.Locale.ROOT));
                assertFalse(OrchardDaily.shouldRemoveFruit(definition, fruitingSeason, false));
                assertTrue(OrchardDaily.shouldRemoveFruit(definition, offSeason, false));
                assertFalse(OrchardDaily.shouldRemoveFruit(definition, offSeason, true));
                assertTrue(OrchardDaily.shouldRemoveFruit(definition, Season.WINTER, false));
                assertFalse(OrchardDaily.shouldRemoveFruit(definition, Season.WINTER, true));
            }
        }
    }

    @Test
    void hasSkyAboveTreatsMaxYRoofAsOpenSkyAndDelegatesBelowMaxY() {
        BlockPos maxYGlass = new BlockPos(0, 319, 0);
        BlockPos belowMaxYGlass = new BlockPos(0, 100, 0);
        LevelReader proxy = (LevelReader) java.lang.reflect.Proxy.newProxyInstance(
                LevelReader.class.getClassLoader(),
                new Class<?>[]{LevelReader.class},
                (p, method, args) -> switch (method.getName()) {
                    case "getMinY" -> -64;
                    case "getHeight" -> 384;
                    case "getMaxY" -> 319;
                    case "canSeeSky" -> ((BlockPos) args[0]).equals(belowMaxYGlass.above());
                    default -> throw new AssertionError("Unexpected call: " + method.getName());
                });
        assertTrue(Greenhouse.hasSkyAbove(proxy, maxYGlass));
        assertTrue(Greenhouse.hasSkyAbove(proxy, belowMaxYGlass));
        assertFalse(Greenhouse.hasSkyAbove(proxy, new BlockPos(0, 99, 0)));
    }

    @Test
    void undergroundOrStackedGreenhouseAcceptsArtificialLightAtLeastNine() throws Exception {
        try (var fixture = new CropTestSupport(directory)) {
            BlockPos origin = new BlockPos(0, 64, 0);
            BlockPos glass = origin.above(4);
            Map<BlockPos, BlockState> roofed = Map.of(glass, Blocks.GLASS.defaultBlockState());
            Set<BlockPos> blockedSky = Set.of(glass);

            // Without sky access, block light < 9 fails; >= 9 succeeds.
            assertFalse(Greenhouse.hasCover(origin, mapColumn(roofed, Set.of(), blockedSky, 0)));
            assertFalse(Greenhouse.hasCover(origin, mapColumn(roofed, Set.of(), blockedSky, 8)));
            assertTrue(Greenhouse.hasCover(origin, mapColumn(roofed, Set.of(), blockedSky, 9)));
            assertTrue(Greenhouse.hasCover(origin, mapColumn(roofed, Set.of(), blockedSky, 14)));

            // High artificial light does not replace greenhouse glass or bypass opaque blockers.
            assertFalse(Greenhouse.hasCover(origin, mapColumn(Map.of(), Set.of(), Set.of(), 15)));
            assertFalse(Greenhouse.hasCover(origin, mapColumn(Map.of(
                    origin.above(2), Blocks.STONE.defaultBlockState(),
                    glass, Blocks.GLASS.defaultBlockState()), Set.of(), blockedSky, 15)));

            // Nether/End (season == null) remain unprotected even with glass and max artificial light.
            LevelReader litProxy = (LevelReader) java.lang.reflect.Proxy.newProxyInstance(
                    LevelReader.class.getClassLoader(),
                    new Class<?>[]{LevelReader.class},
                    (p, method, args) -> switch (method.getName()) {
                        case "getMinY" -> -64;
                        case "getHeight" -> 384;
                        case "getMaxY" -> 319;
                        case "isOutsideBuildHeight" -> false;
                        case "hasChunkAt" -> !args[0].equals(origin.west());
                        case "getBrightness" -> {
                            assertEquals(LightLayer.BLOCK, args[0]);
                            BlockPos pos = (BlockPos) args[1];
                            if (pos.equals(origin.west())) throw new AssertionError("Unloaded neighbor queried");
                            if (pos.equals(origin.east())) yield 11;
                            if (pos.equals(origin.above())) yield 6;
                            yield 0;
                        }
                        default -> throw new AssertionError("Unexpected call: " + method.getName());
                    });
            assertEquals(6, Greenhouse.artificialLight(litProxy, origin, false));
            assertEquals(11, Greenhouse.artificialLight(litProxy, origin, true));
            assertFalse(Greenhouse.isProtected(litProxy, origin, null));
            assertFalse(Greenhouse.isTreeProtected(litProxy, origin, null));
        }
    }
}
