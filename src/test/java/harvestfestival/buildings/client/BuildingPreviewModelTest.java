package harvestfestival.buildings.client;

import harvestfestival.buildings.BuildingDefinition;
import harvestfestival.buildings.BuildingPlacementError;
import harvestfestival.buildings.BuildingStage;
import harvestfestival.buildings.BuildingTemplate;
import harvestfestival.buildings.BuildingTerrainView;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BuildingPreviewModelTest {
    private static final Identifier TEST_ID = Identifier.parse("harvestfestival:test_house");

    private static BuildingDefinition sampleHouse() {
        List<BuildingTemplate.BlockEntry> blocks = List.of(
                new BuildingTemplate.BlockEntry(new BlockPos(0, 0, 0), Blocks.OAK_PLANKS.defaultBlockState(), BuildingStage.BUILD, List.of(), Optional.empty(), false),
                new BuildingTemplate.BlockEntry(new BlockPos(1, 0, 0), Blocks.OAK_PLANKS.defaultBlockState(), BuildingStage.BUILD, List.of(), Optional.empty(), false),
                new BuildingTemplate.BlockEntry(new BlockPos(0, 0, 1), Blocks.OAK_PLANKS.defaultBlockState(), BuildingStage.BUILD, List.of(), Optional.empty(), false),
                new BuildingTemplate.BlockEntry(new BlockPos(1, 0, 1), Blocks.OAK_PLANKS.defaultBlockState(), BuildingStage.BUILD, List.of(), Optional.empty(), false),
                new BuildingTemplate.BlockEntry(new BlockPos(0, 1, 0), Blocks.AIR.defaultBlockState(), BuildingStage.BUILD, List.of(), Optional.empty(), false),
                new BuildingTemplate.BlockEntry(new BlockPos(1, 1, 0), Blocks.AIR.defaultBlockState(), BuildingStage.BUILD, List.of(), Optional.empty(), false),
                new BuildingTemplate.BlockEntry(new BlockPos(0, 1, 1), Blocks.AIR.defaultBlockState(), BuildingStage.BUILD, List.of(), Optional.empty(), false),
                new BuildingTemplate.BlockEntry(new BlockPos(1, 1, 1), Blocks.AIR.defaultBlockState(), BuildingStage.BUILD, List.of(), Optional.empty(), false)
        );
        List<BuildingTemplate.AnchorEntry> anchors = List.of(
                new BuildingTemplate.AnchorEntry("house.entrance", new BlockPos(1, 1, 0), Direction.EAST, Optional.empty())
        );
        return new BuildingDefinition(
                TEST_ID,
                "harvestfestival.structures.carpenter",
                "harvestfestival.structures.carpenter.tooltip",
                0, -1, 1,
                Direction.EAST,
                false,
                15L,
                List.of(),
                List.of(),
                Optional.of("house.entrance"),
                Blocks.COBBLESTONE.defaultBlockState(),
                4,
                new BuildingTemplate(blocks, anchors, List.of()));
    }

    @Test
    void rotationAndOriginKeepEntranceFacingPlayerInAllFourDirections() {
        BuildingDefinition house = sampleHouse();
        BlockPos hitPos = new BlockPos(10, 63, 10);

        for (Direction look : List.of(Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST)) {
            Rotation rotation = BuildingPreviewModel.rotationForLookDirection(look);
            BlockPos origin = BuildingPreviewModel.originForTarget(house, hitPos, Direction.UP, look);
            Direction entranceFacing = BuildingTemplate.transformFacing(Direction.EAST, rotation);
            assertEquals(look.getOpposite(), entranceFacing, "Entrance should face the player when looking " + look);
            BlockPos entrancePos = house.template().resolveAnchors(origin, rotation).get("house.entrance").pos();
            assertEquals(hitPos.above(1), entrancePos, "Entrance anchor should align with hit block when looking " + look);
        }
    }

    @Test
    void hoverLockLiveRevalidationCancelConfirmAndResetLifecycle() {
        BuildingDefinition house = sampleHouse();
        FakeTerrain terrain = new FakeTerrain(63);
        BuildingPreviewModel model = new BuildingPreviewModel();
        model.syncHeldItem(Optional.of(TEST_ID), 0, InteractionHand.MAIN_HAND);

        // Non-UP face produces no preview
        assertTrue(model.update(house, Level.OVERWORLD, new BlockPos(10, 63, 10), Direction.NORTH,
                Direction.WEST, terrain, List.of(), id -> Optional.of(house)).isEmpty());
        assertEquals(BuildingPreviewModel.Mode.NONE, model.mode());

        // UP face activates HOVERING
        var hoveringOpt = model.update(house, Level.OVERWORLD, new BlockPos(10, 63, 10), Direction.UP,
                Direction.WEST, terrain, List.of(), id -> Optional.of(house));
        assertTrue(hoveringOpt.isPresent());
        assertEquals(BuildingPreviewModel.Mode.HOVERING, hoveringOpt.get().mode());
        assertTrue(hoveringOpt.get().isValid());
        BlockPos lockedOrigin = hoveringOpt.get().target().origin();
        Rotation lockedRotation = hoveringOpt.get().target().rotation();

        // Locking keeps target fixed even when player aims elsewhere
        assertTrue(model.lock());
        assertEquals(BuildingPreviewModel.Mode.LOCKED, model.mode());
        var stillLocked = model.update(house, Level.OVERWORLD, new BlockPos(50, 63, 50), Direction.UP,
                Direction.SOUTH, terrain, List.of(), id -> Optional.of(house));
        assertTrue(stillLocked.isPresent());
        assertEquals(lockedOrigin, stillLocked.get().target().origin());
        assertEquals(lockedRotation, stillLocked.get().target().rotation());

        // Place a lateral solid obstacle inside the locked volume -> live revalidation reports obstruction
        BlockPos obstacle = lockedOrigin.offset(0, 1, 0);
        terrain.overrides.put(obstacle, Blocks.STONE.defaultBlockState());
        var obstructed = model.update(house, Level.OVERWORLD, new BlockPos(50, 63, 50), Direction.UP,
                Direction.SOUTH, terrain, List.of(), id -> Optional.of(house)).orElseThrow();
        assertFalse(obstructed.isValid());
        assertTrue(obstructed.validation().errors().contains(BuildingPlacementError.LATERAL_OBSTRUCTION));
        assertTrue(obstructed.obstructedPositions().contains(obstacle));

        // HUD card reflects invalid state, error list, and locked hint
        var invalidCard = BuildingPreviewHudModel.build(obstructed);
        assertEquals(BuildingPreviewHudModel.COLOR_BORDER_INVALID, invalidCard.borderColor());
        assertTrue(invalidCard.lines().size() >= 4);

        // Confirm request returns locked target; server rejection keeps preview with server errors
        assertEquals(Optional.of(obstructed.target()), model.requestConfirm());
        model.onServerPlacementResult(false, List.of(BuildingPlacementError.TOWN_DISTANCE_CONFLICT));
        assertEquals(BuildingPreviewModel.Mode.LOCKED, model.mode());
        assertEquals(List.of(BuildingPlacementError.TOWN_DISTANCE_CONFLICT),
                model.snapshot().orElseThrow().validation().errors());

        // Server acceptance clears preview
        model.onServerPlacementResult(true, List.of());
        assertEquals(BuildingPreviewModel.Mode.NONE, model.mode());
        assertTrue(model.snapshot().isEmpty());

        // Hover -> lock -> cancel clears preview
        model.update(house, Level.OVERWORLD, new BlockPos(10, 63, 10), Direction.UP,
                Direction.WEST, terrain, List.of(), id -> Optional.of(house));
        assertTrue(model.lock());
        assertTrue(model.cancel());
        assertEquals(BuildingPreviewModel.Mode.NONE, model.mode());
        assertFalse(model.cancel());

        // Switching slot/item or logout clears state
        model.update(house, Level.OVERWORLD, new BlockPos(10, 63, 10), Direction.UP,
                Direction.WEST, terrain, List.of(), id -> Optional.of(house));
        model.lock();
        model.syncHeldItem(Optional.of(TEST_ID), 1, InteractionHand.MAIN_HAND);
        assertEquals(BuildingPreviewModel.Mode.NONE, model.mode());

        model.update(house, Level.OVERWORLD, new BlockPos(10, 63, 10), Direction.UP,
                Direction.WEST, terrain, List.of(), id -> Optional.of(house));
        model.reset();
        assertEquals(BuildingPreviewModel.Mode.NONE, model.mode());
        assertTrue(model.heldBuildingId().isEmpty());
    }

    @Test
    void detectsFoundationAndUnsupportedPillarsAndFormatsHudCards() {
        BuildingDefinition house = sampleHouse();
        FakeTerrain abyss = new FakeTerrain(50);
        BuildingPreviewModel model = new BuildingPreviewModel();
        model.syncHeldItem(Optional.of(TEST_ID), 0, InteractionHand.MAIN_HAND);

        var snap = model.update(house, Level.OVERWORLD, new BlockPos(10, 63, 10), Direction.UP,
                Direction.WEST, abyss, List.of(), id -> Optional.of(house)).orElseThrow();
        assertFalse(snap.isValid());
        assertTrue(snap.validation().errors().contains(BuildingPlacementError.UNEVEN_TERRAIN));
        assertEquals(4, snap.unsupportedPillarBases().size());

        // Raise ground within maxFoundationDepth (4 blocks down from y=64 -> y=59 is 5th step)
        FakeTerrain slope = new FakeTerrain(60);
        var slopeSnap = model.update(house, Level.OVERWORLD, new BlockPos(10, 63, 10), Direction.UP,
                Direction.WEST, slope, List.of(), id -> Optional.of(house)).orElseThrow();
        assertTrue(slopeSnap.isValid());
        assertFalse(slopeSnap.foundation().positions().isEmpty());
        assertTrue(slopeSnap.unsupportedPillarBases().isEmpty());

        var hoverCard = BuildingPreviewHudModel.build(slopeSnap);
        assertEquals(BuildingPreviewHudModel.COLOR_BORDER_VALID, hoverCard.borderColor());
        assertEquals(4, hoverCard.lines().size()); // header, valid, foundation info, hint

        model.lock();
        var lockedCard = BuildingPreviewHudModel.build(model.snapshot().orElseThrow());
        assertEquals(BuildingPreviewHudModel.COLOR_BORDER_LOCKED, lockedCard.borderColor());
    }

    private static final class FakeTerrain implements BuildingTerrainView {
        final int groundY;
        final Map<BlockPos, BlockState> overrides = new HashMap<>();

        FakeTerrain(int groundY) {
            this.groundY = groundY;
        }

        @Override public int minY() { return -64; }
        @Override public int maxY() { return 320; }
        @Override public boolean isInWorldBounds(BlockPos pos) { return pos.getY() >= -64 && pos.getY() <= 320; }
        @Override public boolean isChunkLoaded(int chunkX, int chunkZ) { return true; }

        @Override
        public BlockState getBlockState(BlockPos pos) {
            BlockState override = overrides.get(pos);
            if (override != null) {
                return override;
            }
            return pos.getY() <= groundY ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState();
        }

        @Override
        public boolean isProtected(BlockPos pos, BlockState state) {
            return state.is(Blocks.BEDROCK);
        }

        @Override
        public boolean isSolidSupport(BlockPos pos, BlockState state) {
            return !state.isAir() && state.blocksMotion();
        }
    }
}
