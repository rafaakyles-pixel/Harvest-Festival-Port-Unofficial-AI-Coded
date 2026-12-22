package harvestfestival.buildings;

import harvestfestival.npcs.HfNpcEntity;
import harvestfestival.town.Town;
import java.util.EnumSet;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

/** Progressive building AI goal attached to Yulif (modern port of EntityAIBuild). */
public final class BuildingBuilderGoal extends Goal {
    public static final int BUILDING_SPEED = 1;
    public static final int TELEPORT_TIMEOUT_TICKS = 200;
    public static final double FORCE_TELEPORT_DISTANCE_SQR = 4096.0D;
    public static final double FORCE_TELEPORT_FALL_DISTANCE = 32.0D;
    private static final double MOVE_SPEED = 0.6D;
    private static final double BUILD_STEP_HEIGHT = 1.0D;
    private static final double DEFAULT_STEP_HEIGHT = 0.6D;

    private final HfNpcEntity npc;
    private int teleportTimer;
    private int buildingTimer;
    private BlockPos prevNpcPos;

    public BuildingBuilderGoal(HfNpcEntity npc) {
        this.npc = npc;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE));
    }

    /** Pure cadence check matching original {@code timer % tickTime < BUILDING_SPEED}. */
    public static boolean shouldStepOnTick(int timer, long tickTime, int speed) {
        long safeTickTime = Math.max(1L, tickTime);
        return (timer % safeTickTime) < Math.max(1, speed);
    }

    /** Pure teleport check matching original timeout/distance/fall thresholds. */
    public static boolean shouldTeleportToSite(int teleportTimer, double distanceSqr, double fallDistance) {
        return teleportTimer >= TELEPORT_TIMEOUT_TICKS
                || distanceSqr >= FORCE_TELEPORT_DISTANCE_SQR
                || fallDistance > FORCE_TELEPORT_FALL_DISTANCE;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public boolean canUse() {
        return findActiveJob().isPresent() && !npc.isTalking();
    }

    @Override
    public boolean canContinueToUse() {
        return findActiveJob().isPresent() && !npc.isTalking();
    }

    @Override
    public void start() {
        setStepHeight(BUILD_STEP_HEIGHT);
        teleportTimer = 0;
        prevNpcPos = null;
    }

    @Override
    public void stop() {
        setStepHeight(DEFAULT_STEP_HEIGHT);
        teleportTimer = 0;
        prevNpcPos = null;
        npc.getNavigation().stop();
    }

    @Override
    public void tick() {
        if (!(npc.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        Optional<ActiveContext> activeOpt = findActiveJob();
        if (activeOpt.isEmpty()) {
            return;
        }
        ActiveContext active = activeOpt.get();
        BuildingConstructionJob job = active.job();
        BuildingDefinition def = active.definition();

        if (shouldStepOnTick(buildingTimer, def.tickTime(), BUILDING_SPEED)) {
            BlockPos target = job.currentTargetPos(def);
            double distSqr = npc.distanceToSqr(Vec3.atCenterOf(target));
            boolean tooFar = distSqr >= job.reachDistanceSqr(def);
            if (tooFar) {
                if (shouldTeleportToSite(teleportTimer, distSqr, npc.fallDistance)) {
                    npc.fallDistance = 0.0D;
                    teleportTimer = 0;
                    teleportNear(target);
                    tooFar = false;
                } else {
                    BlockPos current = npc.blockPosition();
                    teleportTimer += current.equals(prevNpcPos) ? 10 : 1;
                    prevNpcPos = current;
                    navigateTowards(target);
                }
            } else {
                teleportTimer = 0;
            }

            if (!tooFar) {
                npc.getLookControl().setLookAt(target.getX() + 0.5D, target.getY() + 0.5D, target.getZ() + 0.5D);
                npc.swing(InteractionHand.MAIN_HAND);
                BuildingPlacer.StepResult result = BuildingPlacer.stepConstruction(serverLevel, job, def);
                BuildingQueueSavedData queue = BuildingQueueSavedData.get(serverLevel);
                if (result.finished()) {
                    queue.completeCurrentJob(job.townId());
                    teleportTimer = 0;
                    prevNpcPos = null;
                    setStepHeight(DEFAULT_STEP_HEIGHT);
                } else {
                    queue.updateCurrentJob(job.townId(), result.nextJob());
                    navigateTowards(result.nextJob().currentTargetPos(def));
                }
            }

            if (npc.isInWall()) {
                teleportNear(target);
            }
        }
        buildingTimer++;
    }

    private void navigateTowards(BlockPos target) {
        Path path = npc.getNavigation().createPath(target, 1);
        if (path == null) {
            Vec3 towards = DefaultRandomPos.getPosTowards(
                    npc, 24, 6, Vec3.atBottomCenterOf(target), Math.PI / 2.0D);
            if (towards != null) {
                path = npc.getNavigation().createPath(BlockPos.containing(towards), 0);
            }
        }
        if (path != null) {
            npc.getNavigation().moveTo(path, MOVE_SPEED);
        }
    }

    private void teleportNear(BlockPos target) {
        npc.randomTeleport(target.getX() + 0.5D, target.getY() + 1.0D, target.getZ() + 0.5D, false);
    }

    private void setStepHeight(double value) {
        AttributeInstance stepAttr = npc.getAttribute(Attributes.STEP_HEIGHT);
        if (stepAttr != null) {
            stepAttr.setBaseValue(value);
        }
    }

    private Optional<ActiveContext> findActiveJob() {
        if (!BuildingPlacer.YULIF_ID.equals(npc.getNpcId()) || !(npc.level() instanceof ServerLevel serverLevel)) {
            return Optional.empty();
        }
        Optional<Town> townOpt = npc.resolveTown(serverLevel);
        if (townOpt.isEmpty()) {
            return Optional.empty();
        }
        Optional<BuildingConstructionJob> jobOpt = BuildingQueueSavedData.get(serverLevel).currentJob(townOpt.get().id());
        if (jobOpt.isEmpty()) {
            return Optional.empty();
        }
        BuildingConstructionJob job = jobOpt.get();
        Optional<BuildingDefinition> defOpt = BuildingRegistry.INSTANCE.resolve(job.buildingId());
        if (defOpt.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new ActiveContext(job, defOpt.get()));
    }

    private record ActiveContext(BuildingConstructionJob job, BuildingDefinition definition) {}
}
