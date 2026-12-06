package harvestfestival.npcs;

import harvestfestival.calendar.CalendarDate;
import harvestfestival.calendar.WorldCalendar;
import harvestfestival.town.Town;
import harvestfestival.town.TownAnchor;
import harvestfestival.town.TownSavedData;
import java.util.EnumSet;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

/** Navigates an NPC between named anchors in the closest town according to its daily NpcSchedule. */
public final class NpcScheduleGoal extends Goal {
    private static final double MOVE_SPEED = 0.6D;

    private final HfNpcEntity npc;
    private double distanceRequired = NpcSchedule.Target.DEFAULT_DISTANCE;
    private int updatesBeforeTeleport = NpcSchedule.Target.DEFAULT_UPDATES_BEFORE_TELEPORT;
    private BlockPos blockTarget;
    private Direction targetFacing;
    private BlockPos prevTarget;
    private int teleportTimer;
    private int scheduleTimer;
    private int nextCheckTick;

    public NpcScheduleGoal(HfNpcEntity npc) {
        this.npc = npc;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        if (npc.getNpcRenderOffset() > 0.0F || !(npc.level() instanceof ServerLevel serverLevel)) {
            return false;
        }
        if (blockTarget == null || npc.tickCount >= nextCheckTick) {
            updateTarget(serverLevel);
        }
        return blockTarget != null && npc.distanceToSqr(Vec3.atBottomCenterOf(blockTarget)) > distanceRequired;
    }

    @Override
    public boolean canContinueToUse() {
        return npc.getNpcRenderOffset() <= 0.0F && blockTarget != null;
    }

    @Override
    public void start() {
        scheduleTimer = 0;
    }

    @Override
    public void stop() {
        npc.getNavigation().stop();
    }

    private void updateTarget(ServerLevel level) {
        nextCheckTick = npc.tickCount + 20;
        Optional<NpcDefinition> defOpt = NpcRegistry.INSTANCE.get(npc.getNpcId());
        if (defOpt.isEmpty() || defOpt.get().schedule().isEmpty()) {
            clearTarget();
            return;
        }
        MinecraftServer server = level.getServer();
        CalendarDate date = WorldCalendar.get(server);
        long time = WorldCalendar.timeOfDay(server);
        Optional<NpcSchedule.Target> targetOpt = defOpt.get().schedule().get()
                .resolve(date.season(), date.weekday(), time);
        if (targetOpt.isEmpty()) {
            clearTarget();
            return;
        }
        NpcSchedule.Target target = targetOpt.get();
        Optional<Town> townOpt = TownSavedData.get(level).findClosest(npc.blockPosition());
        Optional<TownAnchor> anchorOpt = townOpt.flatMap(town -> town.anchor(target.location()));
        if (anchorOpt.isEmpty()) {
            clearTarget();
            return;
        }
        TownAnchor anchor = anchorOpt.get();
        distanceRequired = target.distance();
        updatesBeforeTeleport = target.updatesBeforeTeleport();
        blockTarget = anchor.pos();
        targetFacing = anchor.facing();
    }

    private void clearTarget() {
        blockTarget = null;
        targetFacing = null;
    }

    private boolean shouldTeleport() {
        if (!blockTarget.equals(prevTarget)) {
            teleportTimer = 0;
        } else {
            teleportTimer++;
        }
        prevTarget = blockTarget;
        return teleportTimer >= updatesBeforeTeleport;
    }

    private Path createPathTowardsTarget() {
        Path path = npc.getNavigation().createPath(blockTarget, 0);
        if (path != null) {
            return path;
        }
        Vec3 towards = DefaultRandomPos.getPosTowards(
                npc, 16, 7, Vec3.atBottomCenterOf(blockTarget), Math.PI / 2.0D);
        if (towards == null) {
            return null;
        }
        return npc.getNavigation().createPath(BlockPos.containing(towards), 0);
    }

    private Path createPathAroundTarget() {
        int range = Math.max(1, (int) distanceRequired / 2);
        Vec3 away = DefaultRandomPos.getPosAway(npc, range, 3, Vec3.atBottomCenterOf(blockTarget));
        if (away == null) {
            return null;
        }
        BlockPos roamPos = BlockPos.containing(away);
        blockTarget = roamPos;
        return npc.getNavigation().createPath(roamPos, 0);
    }

    @Override
    public void tick() {
        if (!(npc.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        if (scheduleTimer % 200 == 0) {
            updateTarget(serverLevel);
        }
        if (blockTarget != null) {
            double distSqr = npc.distanceToSqr(Vec3.atBottomCenterOf(blockTarget));
            if (distSqr > distanceRequired) {
                if (scheduleTimer % 100 == 0) {
                    if (shouldTeleport()) {
                        teleportTimer = 0;
                        npc.randomTeleport(
                                blockTarget.getX() + 0.5D,
                                blockTarget.getY(),
                                blockTarget.getZ() + 0.5D,
                                false);
                    } else {
                        Path path = createPathTowardsTarget();
                        if (path != null) {
                            npc.getNavigation().moveTo(path, MOVE_SPEED);
                        }
                    }
                }
            } else if (distanceRequired <= 1.0D && targetFacing != null) {
                float yaw = targetFacing.toYRot();
                npc.setYRot(yaw);
                npc.setYHeadRot(yaw);
                npc.setYBodyRot(yaw);
            } else if (distanceRequired > 1.0D && scheduleTimer % 300 == 0) {
                Path path = createPathAroundTarget();
                if (path != null) {
                    npc.getNavigation().moveTo(path, MOVE_SPEED);
                }
            }
        }
        scheduleTimer++;
    }
}
