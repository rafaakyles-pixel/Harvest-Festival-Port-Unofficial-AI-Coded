package harvestfestival.buildings;

import harvestfestival.town.Town;
import harvestfestival.town.TownBuildingRecord;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BuildingValidationAndFoundationTest {
    private static final Identifier SHED_ID = Identifier.parse("harvestfestival:shed");

    private static BuildingDefinition simpleDefinition(
            Identifier id,
            boolean canHaveMultiple,
            BlockState foundationBlock,
            int maxFoundationDepth) {
        BuildingTemplate template = new BuildingTemplate(
                List.of(
                        new BuildingTemplate.BlockEntry(new BlockPos(0, 0, 0), Blocks.OAK_PLANKS.defaultBlockState(), BuildingStage.BUILD, List.of(), Optional.empty(), false),
                        new BuildingTemplate.BlockEntry(new BlockPos(1, 0, 0), Blocks.OAK_PLANKS.defaultBlockState(), BuildingStage.BUILD, List.of(), Optional.empty(), false),
                        new BuildingTemplate.BlockEntry(new BlockPos(0, 1, 0), Blocks.AIR.defaultBlockState(), BuildingStage.BUILD, List.of(), Optional.empty(), false),
                        new BuildingTemplate.BlockEntry(new BlockPos(1, 1, 0), Blocks.AIR.defaultBlockState(), BuildingStage.BUILD, List.of(), Optional.empty(), false)
                ),
                List.of(new BuildingTemplate.AnchorEntry("shed.door", new BlockPos(0, 1, 0), Direction.EAST, Optional.empty())),
                List.of());
        return new BuildingDefinition(
                id,
                BuildingDefinition.defaultNameKey(id),
                BuildingDefinition.defaultTooltipKey(id),
                0, -1, 0,
                Direction.EAST,
                canHaveMultiple,
                15L,
                List.of(),
                List.of(),
                Optional.of("shed.door"),
                foundationBlock,
                maxFoundationDepth,
                template);
    }

    private static BuildingDefinition platformDefinition(
            Identifier id,
            BlockState foundationBlock,
            int maxFoundationDepth) {
        List<BuildingTemplate.BlockEntry> blocks = new ArrayList<>();
        for (int x = 0; x < 3; x++) {
            for (int z = 0; z < 3; z++) {
                blocks.add(new BuildingTemplate.BlockEntry(
                        new BlockPos(x, 0, z), Blocks.OAK_PLANKS.defaultBlockState(),
                        BuildingStage.BUILD, List.of(), Optional.empty(), false));
                blocks.add(new BuildingTemplate.BlockEntry(
                        new BlockPos(x, 1, z), Blocks.AIR.defaultBlockState(),
                        BuildingStage.BUILD, List.of(), Optional.empty(), false));
            }
        }
        BuildingTemplate template = new BuildingTemplate(
                blocks,
                List.of(new BuildingTemplate.AnchorEntry("plat.door", new BlockPos(1, 1, 0), Direction.NORTH, Optional.empty())),
                List.of());
        return new BuildingDefinition(
                id,
                BuildingDefinition.defaultNameKey(id),
                BuildingDefinition.defaultTooltipKey(id),
                0, -1, 0,
                Direction.NORTH,
                false,
                15L,
                List.of(),
                List.of(),
                Optional.of("plat.door"),
                foundationBlock,
                maxFoundationDepth,
                template);
    }

    @Test
    void validatorReportsEveryRejectionReasonAndAllowsMountainOverhangs() {
        BuildingDefinition shed = simpleDefinition(SHED_ID, false, Blocks.COBBLESTONE.defaultBlockState(), 4);
        BlockPos origin = new BlockPos(10, 64, 10);

        // UNKNOWN_BUILDING
        var unknown = BuildingPlacementValidator.validate(
                Optional.empty(), Level.OVERWORLD, origin, Rotation.NONE,
                new FakeTerrain(63), List.of(), id -> Optional.empty());
        assertEquals(List.of(BuildingPlacementError.UNKNOWN_BUILDING), unknown.errors());

        // Valid baseline on flat terrain
        var valid = BuildingPlacementValidator.validate(
                Optional.of(shed), Level.OVERWORLD, origin, Rotation.NONE,
                new FakeTerrain(63), List.of(), id -> Optional.of(shed));
        assertTrue(valid.isValid(), "Expected valid placement, got: " + valid.errors());

        // WRONG_DIMENSION
        var wrongDim = BuildingPlacementValidator.validate(
                Optional.of(shed), Level.NETHER, origin, Rotation.NONE,
                new FakeTerrain(63), List.of(), id -> Optional.of(shed));
        assertTrue(wrongDim.errors().contains(BuildingPlacementError.WRONG_DIMENSION));

        // OUT_OF_WORLD_BOUNDS
        var outOfBounds = BuildingPlacementValidator.validate(
                Optional.of(shed), Level.OVERWORLD, new BlockPos(10, 319, 10), Rotation.NONE,
                new FakeTerrain(318), List.of(), id -> Optional.of(shed));
        assertTrue(outOfBounds.errors().contains(BuildingPlacementError.OUT_OF_WORLD_BOUNDS));

        // UNLOADED_CHUNK
        FakeTerrain unloaded = new FakeTerrain(63);
        unloaded.unloadedChunks.add(packChunk(0, 0));
        var chunkRes = BuildingPlacementValidator.validate(
                Optional.of(shed), Level.OVERWORLD, origin, Rotation.NONE,
                unloaded, List.of(), id -> Optional.of(shed));
        assertTrue(chunkRes.errors().contains(BuildingPlacementError.UNLOADED_CHUNK));

        // TOWN_DISTANCE_CONFLICT (already built in town)
        Town townWithBuilt = new Town(
                UUID.randomUUID(),
                new BlockPos(0, 64, 0),
                Map.of(),
                Map.of(),
                List.of(new TownBuildingRecord(SHED_ID, new BlockPos(50, 64, 50), Rotation.NONE, true)));
        var dupRes = BuildingPlacementValidator.validate(
                Optional.of(shed), Level.OVERWORLD, origin, Rotation.NONE,
                new FakeTerrain(63), List.of(townWithBuilt), id -> Optional.of(shed));
        assertTrue(dupRes.errors().contains(BuildingPlacementError.TOWN_DISTANCE_CONFLICT));

        // canHaveMultiple bypasses duplicate rejection
        BuildingDefinition multiShed = simpleDefinition(SHED_ID, true, Blocks.COBBLESTONE.defaultBlockState(), 4);
        var multiRes = BuildingPlacementValidator.validate(
                Optional.of(multiShed), Level.OVERWORLD, origin, Rotation.NONE,
                new FakeTerrain(63), List.of(townWithBuilt), id -> Optional.of(multiShed));
        assertTrue(multiRes.isValid());

        // TOWN_DISTANCE_CONFLICT (footprint touches two different towns)
        Town leftTown = new Town(UUID.randomUUID(), new BlockPos(-245, 64, 0), Map.of());
        Town rightTown = new Town(UUID.randomUUID(), new BlockPos(267, 64, 0), Map.of());
        var borderRes = BuildingPlacementValidator.validate(
                Optional.of(multiShed), Level.OVERWORLD, new BlockPos(10, 64, 0), Rotation.NONE,
                new FakeTerrain(63), List.of(leftTown, rightTown), id -> Optional.of(multiShed));
        assertTrue(borderRes.errors().contains(BuildingPlacementError.TOWN_DISTANCE_CONFLICT));

        // BUILDING_IN_PROGRESS
        Town townQueued = new Town(
                UUID.randomUUID(),
                new BlockPos(0, 64, 0),
                Map.of(),
                Map.of(),
                List.of(new TownBuildingRecord(SHED_ID, new BlockPos(50, 64, 50), Rotation.NONE, false)));
        var queuedRes = BuildingPlacementValidator.validate(
                Optional.of(shed), Level.OVERWORLD, origin, Rotation.NONE,
                new FakeTerrain(63), List.of(townQueued), id -> Optional.of(shed));
        assertTrue(queuedRes.errors().contains(BuildingPlacementError.BUILDING_IN_PROGRESS));

        // OVERLAPS_EXISTING_BUILDING
        Town townOverlap = new Town(
                UUID.randomUUID(),
                new BlockPos(0, 64, 0),
                Map.of(),
                Map.of(),
                List.of(new TownBuildingRecord(Identifier.parse("harvestfestival:other"), new BlockPos(11, 64, 10), Rotation.NONE, true)));
        var overlapRes = BuildingPlacementValidator.validate(
                Optional.of(multiShed), Level.OVERWORLD, origin, Rotation.NONE,
                new FakeTerrain(63), List.of(townOverlap), id -> Optional.of(shed));
        assertTrue(overlapRes.errors().contains(BuildingPlacementError.OVERLAPS_EXISTING_BUILDING));

        // PROTECTED_OBSTRUCTION
        FakeTerrain protectedTerrain = new FakeTerrain(63);
        protectedTerrain.set(new BlockPos(10, 64, 10), Blocks.BEDROCK.defaultBlockState());
        var protectedRes = BuildingPlacementValidator.validate(
                Optional.of(shed), Level.OVERWORLD, origin, Rotation.NONE,
                protectedTerrain, List.of(), id -> Optional.of(shed));
        assertTrue(protectedRes.errors().contains(BuildingPlacementError.PROTECTED_OBSTRUCTION));

        // LATERAL_OBSTRUCTION: solid block invading above floor level (y > minY) is rejected
        FakeTerrain lateralWall = new FakeTerrain(63);
        lateralWall.set(new BlockPos(10, 65, 10), Blocks.STONE.defaultBlockState());
        var lateralRes = BuildingPlacementValidator.validate(
                Optional.of(shed), Level.OVERWORLD, origin, Rotation.NONE,
                lateralWall, List.of(), id -> Optional.of(shed));
        assertTrue(lateralRes.errors().contains(BuildingPlacementError.LATERAL_OBSTRUCTION));

        // Floor-level solid replacement (y == minY) and replaceable block above (y > minY) are allowed
        FakeTerrain floorAndGrass = new FakeTerrain(63);
        floorAndGrass.set(new BlockPos(10, 64, 10), Blocks.DIRT.defaultBlockState());
        floorAndGrass.set(new BlockPos(10, 65, 10), Blocks.SHORT_GRASS.defaultBlockState());
        var allowedFloorRes = BuildingPlacementValidator.validate(
                Optional.of(shed), Level.OVERWORLD, origin, Rotation.NONE,
                floorAndGrass, List.of(), id -> Optional.of(shed));
        assertTrue(allowedFloorRes.isValid(), "Expected replaceable grass and floor-level dirt to be allowed: " + allowedFloorRes.errors());

        // Steep mountain drop-off within maxFoundationDepth (25 blocks) is ALLOWED
        BuildingDefinition mountainPlat = platformDefinition(SHED_ID, Blocks.COBBLESTONE.defaultBlockState(), 64);
        FakeTerrain cliffTerrain = new FakeTerrain(63);
        for (int x = 11; x <= 12; x++) {
            for (int z = 10; z <= 12; z++) {
                cliffTerrain.columnGround.put(packColumn(x, z), 38);
            }
        }
        var cliffRes = BuildingPlacementValidator.validate(
                Optional.of(mountainPlat), Level.OVERWORLD, origin, Rotation.NONE,
                cliffTerrain, List.of(), id -> Optional.of(mountainPlat));
        assertTrue(cliffRes.isValid(), "Expected cliff overhang within depth 64 to be allowed, got: " + cliffRes.errors());

        // UNEVEN_TERRAIN (pillar gap deeper than maxFoundationDepth = 4)
        FakeTerrain abyssTerrain = new FakeTerrain(63);
        abyssTerrain.columnGround.put(packColumn(11, 10), 50);
        var abyssRes = BuildingPlacementValidator.validate(
                Optional.of(shed), Level.OVERWORLD, origin, Rotation.NONE,
                abyssTerrain, List.of(), id -> Optional.of(shed));
        assertTrue(abyssRes.errors().contains(BuildingPlacementError.UNEVEN_TERRAIN));
    }

    @Test
    void foundationBuildsShallowPlatformPlusVerticalPillarsOnlyAtSupports() {
        BuildingDefinition plat = platformDefinition(SHED_ID, Blocks.STONE_BRICKS.defaultBlockState(), 10);
        BlockPos origin = new BlockPos(0, 64, 0);

        // Flat ground -> 0 foundation blocks, fully supported
        FakeTerrain flat = new FakeTerrain(63);
        var flatPlan = BuildingFoundation.compute(plat, origin, Rotation.NONE, flat);
        assertTrue(flatPlan.positions().isEmpty());
        assertEquals(0, flatPlan.maxDepthUsed());
        assertTrue(flatPlan.fullySupported());
        assertEquals(Blocks.STONE_BRICKS.defaultBlockState(), flatPlan.block());

        // 3x3 platform hanging over a 4-block drop: all 9 cells get 1-block platform at y=63;
        // ONLY the 4 corner pillars extend down through y=62, 61, 60 (non-corner edge/center stay shallow!)
        FakeTerrain overhang = new FakeTerrain(59);
        var overhangPlan = BuildingFoundation.compute(plat, origin, Rotation.NONE, overhang);
        assertTrue(overhangPlan.fullySupported());
        assertEquals(4, overhangPlan.maxDepthUsed());
        assertEquals(9 + 4 * 3, overhangPlan.positions().size());

        Set<BlockPos> placed = new HashSet<>(overhangPlan.positions());
        // Center (1, *, 1) and mid-edge (1, *, 0) must only have platform block at y=63
        assertTrue(placed.contains(new BlockPos(1, 63, 1)));
        assertFalse(placed.contains(new BlockPos(1, 62, 1)));
        assertTrue(placed.contains(new BlockPos(1, 63, 0)));
        assertFalse(placed.contains(new BlockPos(1, 62, 0)));
        // Corners (0,*,0), (2,*,0), (0,*,2), (2,*,2) extend down to y=60
        for (int cx : new int[]{0, 2}) {
            for (int cz : new int[]{0, 2}) {
                for (int y = 63; y >= 60; y--) {
                    assertTrue(placed.contains(new BlockPos(cx, y, cz)),
                            "Expected pillar block at (" + cx + "," + y + "," + cz + ")");
                }
                assertFalse(placed.contains(new BlockPos(cx, 59, cz)));
            }
        }

        // Deep gap beyond maxFoundationDepth=3 -> stops at 3 blocks on pillars, marks unsupported
        BuildingDefinition shallowMax = simpleDefinition(SHED_ID, false, Blocks.STONE_BRICKS.defaultBlockState(), 3);
        FakeTerrain deep = new FakeTerrain(63);
        deep.columnGround.put(packColumn(1, 0), 50);
        var deepPlan = BuildingFoundation.compute(shallowMax, origin, Rotation.NONE, deep);
        assertEquals(List.of(new BlockPos(1, 63, 0), new BlockPos(1, 62, 0), new BlockPos(1, 61, 0)), deepPlan.positions());
        assertEquals(3, deepPlan.maxDepthUsed());
        assertFalse(deepPlan.fullySupported());

        // Protected block below stops pillar column without overwriting it
        FakeTerrain protectedBelow = new FakeTerrain(63);
        protectedBelow.columnGround.put(packColumn(1, 0), 50);
        protectedBelow.set(new BlockPos(1, 62, 0), Blocks.BEDROCK.defaultBlockState());
        var protectedPlan = BuildingFoundation.compute(shallowMax, origin, Rotation.NONE, protectedBelow);
        assertEquals(List.of(new BlockPos(1, 63, 0)), protectedPlan.positions());
        assertEquals(1, protectedPlan.maxDepthUsed());
        assertTrue(protectedPlan.fullySupported());
    }

    @Test
    void townBuildingServiceSupportsReplaceableRegistrationAndReset() {
        TownBuildingService defaultSvc = TownBuildingService.defaultService();
        assertSame(defaultSvc, TownBuildingService.get());

        TownBuildingService stub = new TownBuildingService() {
            @Override public Optional<BuildingDefinition> getDefinition(Identifier buildingId) { return Optional.empty(); }
            @Override public Collection<BuildingDefinition> allDefinitions() { return List.of(); }
            @Override public BuildingPlacementValidator.ValidationResult validatePlacement(ServerLevel level, Identifier buildingId, BlockPos origin, Rotation rotation) {
                return new BuildingPlacementValidator.ValidationResult(List.of(BuildingPlacementError.UNKNOWN_BUILDING));
            }
            @Override public PlacementResult placeInstant(ServerLevel level, Identifier buildingId, BlockPos origin, Rotation rotation) {
                return new PlacementResult(false, List.of(BuildingPlacementError.UNKNOWN_BUILDING), Optional.empty(), Optional.empty(), 0, 0, 0);
            }
            @Override public List<TownBuildingRecord> getTownBuildings(ServerLevel level, BlockPos pos) { return List.of(); }
            @Override public boolean hasBuilding(ServerLevel level, BlockPos pos, Identifier buildingId) { return false; }
        };

        try {
            TownBuildingService.register(stub);
            assertSame(stub, TownBuildingService.get());
        } finally {
            TownBuildingService.reset();
        }
        assertSame(defaultSvc, TownBuildingService.get());
    }

    private static long packChunk(int cx, int cz) {
        return (((long) cx) << 32) ^ (cz & 0xFFFFFFFFL);
    }

    private static long packColumn(int x, int z) {
        return (((long) x) << 32) ^ (z & 0xFFFFFFFFL);
    }

    private static final class FakeTerrain implements BuildingTerrainView {
        final int defaultGroundY;
        final Map<Long, Integer> columnGround = new HashMap<>();
        final Map<BlockPos, BlockState> overrides = new HashMap<>();
        final Set<Long> unloadedChunks = new HashSet<>();

        FakeTerrain(int defaultGroundY) {
            this.defaultGroundY = defaultGroundY;
        }

        void set(BlockPos pos, BlockState state) {
            overrides.put(pos, state);
        }

        @Override public int minY() { return -64; }
        @Override public int maxY() { return 319; }
        @Override public boolean isInWorldBounds(BlockPos pos) { return pos.getY() >= minY() && pos.getY() <= maxY(); }
        @Override public boolean isChunkLoaded(int chunkX, int chunkZ) { return !unloadedChunks.contains(packChunk(chunkX, chunkZ)); }

        @Override
        public BlockState getBlockState(BlockPos pos) {
            BlockState override = overrides.get(pos);
            if (override != null) {
                return override;
            }
            int ground = columnGround.getOrDefault(packColumn(pos.getX(), pos.getZ()), defaultGroundY);
            return pos.getY() <= ground ? Blocks.DIRT.defaultBlockState() : Blocks.AIR.defaultBlockState();
        }

        @Override
        public boolean isProtected(BlockPos pos, BlockState state) {
            return state.is(Blocks.BEDROCK) || state.is(Blocks.BARRIER);
        }

        @Override
        public boolean isSolidSupport(BlockPos pos, BlockState state) {
            return !state.isAir() && state.blocksMotion() && !state.canBeReplaced();
        }
    }
}
