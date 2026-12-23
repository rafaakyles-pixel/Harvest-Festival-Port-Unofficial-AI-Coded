package harvestfestival.buildings.client;

import harvestfestival.buildings.BuildingDefinition;
import harvestfestival.buildings.BuildingFoundation;
import harvestfestival.buildings.BuildingPlacementError;
import harvestfestival.buildings.BuildingPlacementValidator;
import harvestfestival.buildings.BuildingTemplate;
import harvestfestival.buildings.BuildingTerrainView;
import harvestfestival.town.Town;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/** Pure, headless-testable state model for blueprint 3D placement preview. */
public final class BuildingPreviewModel {
    public enum Mode {
        NONE,
        HOVERING,
        LOCKED
    }

    public record PreviewTarget(
            Identifier buildingId,
            BlockPos origin,
            Rotation rotation,
            BlockPos aimedBlock) {}

    public record PreviewSnapshot(
            Mode mode,
            BuildingDefinition definition,
            PreviewTarget target,
            BuildingPlacementValidator.ValidationResult validation,
            BuildingFoundation.FoundationPlan foundation,
            List<BlockPos> obstructedPositions,
            List<BlockPos> unsupportedPillarBases,
            BoundingBox worldBounds) {
        public PreviewSnapshot {
            obstructedPositions = obstructedPositions == null ? List.of() : List.copyOf(obstructedPositions);
            unsupportedPillarBases = unsupportedPillarBases == null ? List.of() : List.copyOf(unsupportedPillarBases);
        }

        public boolean isValid() {
            return validation.isValid();
        }

        public boolean isLocked() {
            return mode == Mode.LOCKED;
        }
    }

    private Mode mode = Mode.NONE;
    private Optional<Identifier> heldBuildingId = Optional.empty();
    private int selectedSlot = -1;
    private InteractionHand heldHand = InteractionHand.MAIN_HAND;
    private PreviewSnapshot snapshot;

    public static Rotation rotationForLookDirection(Direction playerLook) {
        if (playerLook == null || playerLook.getAxis().isVertical()) {
            return Rotation.NONE;
        }
        return switch (playerLook) {
            case NORTH -> Rotation.CLOCKWISE_90;
            case EAST -> Rotation.CLOCKWISE_180;
            case SOUTH -> Rotation.COUNTERCLOCKWISE_90;
            case WEST -> Rotation.NONE;
            default -> Rotation.NONE;
        };
    }

    public static int rotationDegrees(Rotation rotation) {
        if (rotation == null) {
            return 0;
        }
        return switch (rotation) {
            case NONE -> 0;
            case CLOCKWISE_90 -> 90;
            case CLOCKWISE_180 -> 180;
            case COUNTERCLOCKWISE_90 -> 270;
        };
    }

    public static BlockPos originForTarget(
            BuildingDefinition definition,
            BlockPos hitPos,
            Direction hitFace,
            Direction playerLook) {
        Direction horizontal = (playerLook == null || playerLook.getAxis().isVertical()) ? Direction.WEST : playerLook;
        BlockPos base = hitPos.relative(hitFace).offset(0, definition.offsetY(), 0);
        int width = definition.offsetX();
        int length = definition.offsetZ();
        return switch (horizontal) {
            case NORTH -> base.relative(Direction.NORTH, length).relative(Direction.EAST, width);
            case SOUTH -> base.relative(Direction.SOUTH, length).relative(Direction.WEST, width);
            case EAST -> base.relative(Direction.EAST, length).relative(Direction.SOUTH, width);
            case WEST -> base.relative(Direction.WEST, length).relative(Direction.NORTH, width);
            default -> base;
        };
    }

    /** Clears preview state whenever the held blueprint, hotbar slot, or hand changes. */
    public void syncHeldItem(Optional<Identifier> nextBuildingId, int nextSlot, InteractionHand nextHand) {
        Optional<Identifier> normalized = nextBuildingId == null ? Optional.empty() : nextBuildingId;
        InteractionHand normalizedHand = nextHand == null ? InteractionHand.MAIN_HAND : nextHand;
        if (normalized.isEmpty()) {
            reset();
            return;
        }
        if (!normalized.equals(this.heldBuildingId)
                || nextSlot != this.selectedSlot
                || normalizedHand != this.heldHand) {
            reset();
            this.heldBuildingId = normalized;
            this.selectedSlot = nextSlot;
            this.heldHand = normalizedHand;
        }
    }

    /** Refreshes hovering target or re-validates the locked target live against current terrain and towns. */
    public Optional<PreviewSnapshot> update(
            BuildingDefinition definition,
            ResourceKey<Level> dimension,
            BlockPos hitPos,
            Direction hitFace,
            Direction playerLook,
            BuildingTerrainView terrain,
            Collection<Town> towns,
            Function<Identifier, Optional<BuildingDefinition>> definitionLookup) {
        if (definition == null || terrain == null || dimension == null) {
            if (mode != Mode.LOCKED) {
                mode = Mode.NONE;
                snapshot = null;
            }
            return snapshot();
        }

        PreviewTarget target;
        Mode nextMode;
        if (mode == Mode.LOCKED && snapshot != null) {
            target = snapshot.target();
            nextMode = Mode.LOCKED;
        } else {
            if (hitPos == null || hitFace != Direction.UP) {
                mode = Mode.NONE;
                snapshot = null;
                return Optional.empty();
            }
            Rotation rotation = rotationForLookDirection(playerLook);
            BlockPos origin = originForTarget(definition, hitPos, hitFace, playerLook);
            target = new PreviewTarget(definition.id(), origin, rotation, hitPos);
            nextMode = Mode.HOVERING;
        }

        snapshot = evaluate(nextMode, definition, target, dimension, terrain, towns, definitionLookup);
        mode = nextMode;
        return Optional.of(snapshot);
    }

    private static PreviewSnapshot evaluate(
            Mode nextMode,
            BuildingDefinition definition,
            PreviewTarget target,
            ResourceKey<Level> dimension,
            BuildingTerrainView terrain,
            Collection<Town> towns,
            Function<Identifier, Optional<BuildingDefinition>> definitionLookup) {
        BlockPos origin = target.origin();
        Rotation rotation = target.rotation();
        BuildingPlacementValidator.ValidationResult validation = BuildingPlacementValidator.validate(
                Optional.of(definition),
                dimension,
                origin,
                rotation,
                terrain,
                towns == null ? List.of() : towns,
                definitionLookup);
        BuildingFoundation.FoundationPlan foundation =
                BuildingFoundation.compute(definition, origin, rotation, terrain);
        BoundingBox worldBounds = definition.worldBounds(origin, rotation);

        List<BlockPos> obstructed = new ArrayList<>();
        if (!validation.errors().contains(BuildingPlacementError.OUT_OF_WORLD_BOUNDS)
                && !validation.errors().contains(BuildingPlacementError.UNLOADED_CHUNK)) {
            int floorY = definition.groundFloorLocalY();
            for (BuildingTemplate.BlockEntry entry : definition.template().blocks()) {
                BlockPos worldPos = BuildingTemplate.transformPos(origin, entry.pos(), rotation);
                if (!terrain.isInWorldBounds(worldPos)) {
                    continue;
                }
                BlockState existing = terrain.getBlockState(worldPos);
                if (terrain.isProtected(worldPos, existing)
                        || (entry.pos().getY() > floorY && terrain.isSolidSupport(worldPos, existing))) {
                    obstructed.add(worldPos);
                }
            }
        }

        List<BlockPos> unsupportedPillars = new ArrayList<>();
        if (!foundation.fullySupported()) {
            int maxDepth = definition.maxFoundationDepth();
            for (BlockPos pillarBase : definition.worldPillarBase(origin, rotation)) {
                boolean supported = false;
                for (int step = 1; step <= maxDepth + 1; step++) {
                    BlockPos check = pillarBase.below(step);
                    if (check.getY() < terrain.minY() || !terrain.isInWorldBounds(check)) {
                        break;
                    }
                    BlockState state = terrain.getBlockState(check);
                    if (terrain.isSolidSupport(check, state) || terrain.isProtected(check, state)) {
                        supported = true;
                        break;
                    }
                }
                if (!supported) {
                    unsupportedPillars.add(pillarBase);
                }
            }
        }

        return new PreviewSnapshot(
                nextMode,
                definition,
                target,
                validation,
                foundation,
                obstructed,
                unsupportedPillars,
                worldBounds);
    }

    public boolean lock() {
        if (mode == Mode.HOVERING && snapshot != null) {
            mode = Mode.LOCKED;
            snapshot = new PreviewSnapshot(
                    Mode.LOCKED,
                    snapshot.definition(),
                    snapshot.target(),
                    snapshot.validation(),
                    snapshot.foundation(),
                    snapshot.obstructedPositions(),
                    snapshot.unsupportedPillarBases(),
                    snapshot.worldBounds());
            return true;
        }
        return false;
    }

    public boolean cancel() {
        if (mode == Mode.LOCKED) {
            mode = Mode.NONE;
            snapshot = null;
            return true;
        }
        return false;
    }

    public Optional<PreviewTarget> requestConfirm() {
        if (mode == Mode.LOCKED && snapshot != null) {
            return Optional.of(snapshot.target());
        }
        return Optional.empty();
    }

    public void onServerPlacementResult(boolean accepted, List<BuildingPlacementError> serverErrors) {
        if (accepted) {
            mode = Mode.NONE;
            snapshot = null;
            return;
        }
        if (snapshot != null && serverErrors != null && !serverErrors.isEmpty()) {
            snapshot = new PreviewSnapshot(
                    snapshot.mode(),
                    snapshot.definition(),
                    snapshot.target(),
                    new BuildingPlacementValidator.ValidationResult(serverErrors),
                    snapshot.foundation(),
                    snapshot.obstructedPositions(),
                    snapshot.unsupportedPillarBases(),
                    snapshot.worldBounds());
        }
    }

    public void reset() {
        mode = Mode.NONE;
        heldBuildingId = Optional.empty();
        selectedSlot = -1;
        heldHand = InteractionHand.MAIN_HAND;
        snapshot = null;
    }

    public Mode mode() {
        return mode;
    }

    public Optional<PreviewSnapshot> snapshot() {
        return Optional.ofNullable(snapshot);
    }

    public Optional<Identifier> heldBuildingId() {
        return heldBuildingId;
    }
}
