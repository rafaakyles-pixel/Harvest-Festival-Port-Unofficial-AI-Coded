package harvestfestival.buildings;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Rotation;

/** Persistent state of a single progressive building job executed by Yulif. */
public record BuildingConstructionJob(
        UUID townId,
        Identifier buildingId,
        BlockPos origin,
        Rotation rotation,
        BuildingConstructionPhase phase,
        int stepIndex,
        List<BlockPos> foundationPositions) {
    public static final double FLOOR_REACH_DISTANCE_SQR = 256.0D;
    public static final double UPPER_REACH_DISTANCE_SQR = 96.0D;

    public static final Codec<BuildingConstructionJob> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            UUIDUtil.STRING_CODEC.fieldOf("town_id").forGetter(BuildingConstructionJob::townId),
            Identifier.CODEC.fieldOf("building_id").forGetter(BuildingConstructionJob::buildingId),
            BlockPos.CODEC.fieldOf("origin").forGetter(BuildingConstructionJob::origin),
            Rotation.CODEC.optionalFieldOf("rotation", Rotation.NONE).forGetter(BuildingConstructionJob::rotation),
            BuildingConstructionPhase.CODEC.optionalFieldOf("phase", BuildingConstructionPhase.BUILD)
                    .forGetter(BuildingConstructionJob::phase),
            Codec.INT.optionalFieldOf("step_index", 0).forGetter(BuildingConstructionJob::stepIndex),
            BlockPos.CODEC.listOf().optionalFieldOf("foundation_positions", List.of())
                    .forGetter(BuildingConstructionJob::foundationPositions)
    ).apply(instance, BuildingConstructionJob::new));

    public BuildingConstructionJob {
        Objects.requireNonNull(townId, "townId");
        Objects.requireNonNull(buildingId, "buildingId");
        Objects.requireNonNull(origin, "origin");
        rotation = rotation == null ? Rotation.NONE : rotation;
        phase = phase == null ? BuildingConstructionPhase.BUILD : phase;
        stepIndex = Math.max(0, stepIndex);
        foundationPositions = foundationPositions == null ? List.of() : List.copyOf(foundationPositions);
    }

    public static BuildingConstructionJob start(
            UUID townId,
            Identifier buildingId,
            BlockPos origin,
            Rotation rotation,
            List<BlockPos> foundationPositions) {
        List<BlockPos> cleanFoundation = foundationPositions == null ? List.of() : List.copyOf(foundationPositions);
        BuildingConstructionPhase initialPhase = cleanFoundation.isEmpty()
                ? BuildingConstructionPhase.BUILD
                : BuildingConstructionPhase.FOUNDATION;
        return new BuildingConstructionJob(townId, buildingId, origin, rotation, initialPhase, 0, cleanFoundation);
    }

    public boolean isFinished() {
        return phase == BuildingConstructionPhase.FINISHED;
    }

    public BuildingConstructionJob withStep(BuildingConstructionPhase nextPhase, int nextStepIndex) {
        return new BuildingConstructionJob(
                townId, buildingId, origin, rotation, nextPhase, Math.max(0, nextStepIndex), foundationPositions);
    }

    /** Advances past the current step, skipping empty phases cleanly through FINISHED. */
    public BuildingConstructionJob advance(int buildCount, int decorateCount, int entityCount) {
        return normalize(phase, stepIndex + 1, foundationPositions.size(), buildCount, decorateCount, entityCount);
    }

    /** Ensures the job points at a valid entry within a non-empty phase (or MOVE_IN/FINISHED). */
    public BuildingConstructionJob normalize(BuildingDefinition def) {
        return normalize(
                phase,
                stepIndex,
                foundationPositions.size(),
                def.template().blocksForStage(BuildingStage.BUILD).size(),
                def.template().blocksForStage(BuildingStage.DECORATE).size(),
                def.template().entities().size());
    }

    private BuildingConstructionJob normalize(
            BuildingConstructionPhase currentPhase,
            int index,
            int foundationCount,
            int buildCount,
            int decorateCount,
            int entityCount) {
        BuildingConstructionPhase p = currentPhase;
        int idx = Math.max(0, index);
        while (true) {
            switch (p) {
                case FOUNDATION -> {
                    if (idx < foundationCount) {
                        return withStep(p, idx);
                    }
                    p = BuildingConstructionPhase.BUILD;
                    idx = 0;
                }
                case BUILD -> {
                    if (idx < buildCount) {
                        return withStep(p, idx);
                    }
                    p = BuildingConstructionPhase.DECORATE;
                    idx = 0;
                }
                case DECORATE -> {
                    if (idx < decorateCount) {
                        return withStep(p, idx);
                    }
                    p = BuildingConstructionPhase.ENTITIES;
                    idx = 0;
                }
                case ENTITIES -> {
                    if (idx < entityCount) {
                        return withStep(p, idx);
                    }
                    p = BuildingConstructionPhase.MOVE_IN;
                    idx = 0;
                }
                case MOVE_IN -> {
                    if (idx == 0) {
                        return withStep(BuildingConstructionPhase.MOVE_IN, 0);
                    }
                    return withStep(BuildingConstructionPhase.FINISHED, 0);
                }
                case FINISHED -> {
                    return withStep(BuildingConstructionPhase.FINISHED, 0);
                }
            }
        }
    }

    public int totalSteps(BuildingDefinition def) {
        return foundationPositions.size()
                + def.template().blocksForStage(BuildingStage.BUILD).size()
                + def.template().blocksForStage(BuildingStage.DECORATE).size()
                + def.template().entities().size()
                + 1;
    }

    public int completedSteps(BuildingDefinition def) {
        int foundationCount = foundationPositions.size();
        int buildCount = def.template().blocksForStage(BuildingStage.BUILD).size();
        int decorateCount = def.template().blocksForStage(BuildingStage.DECORATE).size();
        int entityCount = def.template().entities().size();
        return switch (phase) {
            case FOUNDATION -> Math.min(stepIndex, foundationCount);
            case BUILD -> foundationCount + Math.min(stepIndex, buildCount);
            case DECORATE -> foundationCount + buildCount + Math.min(stepIndex, decorateCount);
            case ENTITIES -> foundationCount + buildCount + decorateCount + Math.min(stepIndex, entityCount);
            case MOVE_IN -> foundationCount + buildCount + decorateCount + entityCount;
            case FINISHED -> foundationCount + buildCount + decorateCount + entityCount + 1;
        };
    }

    public int progressPercent(BuildingDefinition def) {
        int total = totalSteps(def);
        if (total <= 0) {
            return 100;
        }
        return Math.clamp(Math.round(completedSteps(def) * 100.0F / total), 0, 100);
    }

    public BlockPos currentTargetPos(BuildingDefinition def) {
        BuildingConstructionJob normalized = normalize(def);
        return switch (normalized.phase()) {
            case FOUNDATION -> normalized.foundationPositions().get(normalized.stepIndex());
            case BUILD -> {
                var entry = def.template().blocksForStage(BuildingStage.BUILD).get(normalized.stepIndex());
                yield BuildingTemplate.transformPos(origin, entry.pos(), rotation);
            }
            case DECORATE -> {
                var entry = def.template().blocksForStage(BuildingStage.DECORATE).get(normalized.stepIndex());
                yield BuildingTemplate.transformPos(origin, entry.pos(), rotation);
            }
            case ENTITIES -> {
                var entry = def.template().entities().get(normalized.stepIndex());
                yield BuildingTemplate.transformPos(origin, entry.pos(), rotation);
            }
            case MOVE_IN, FINISHED -> origin.above();
        };
    }

    public double reachDistanceSqr(BuildingDefinition def) {
        BuildingConstructionJob normalized = normalize(def);
        int localY = switch (normalized.phase()) {
            case FOUNDATION -> -1;
            case BUILD -> def.template().blocksForStage(BuildingStage.BUILD).get(normalized.stepIndex()).pos().getY();
            case DECORATE -> def.template().blocksForStage(BuildingStage.DECORATE).get(normalized.stepIndex()).pos().getY();
            case ENTITIES -> def.template().entities().get(normalized.stepIndex()).pos().getY();
            case MOVE_IN, FINISHED -> 0;
        };
        return localY <= -def.offsetY() ? FLOOR_REACH_DISTANCE_SQR : UPPER_REACH_DISTANCE_SQR;
    }
}
