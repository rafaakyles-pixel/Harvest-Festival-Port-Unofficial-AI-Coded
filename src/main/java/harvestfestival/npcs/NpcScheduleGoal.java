package harvestfestival.npcs;

import harvestfestival.calendar.CalendarDate;
import harvestfestival.calendar.WorldCalendar;
import harvestfestival.town.Town;
import harvestfestival.town.TownAnchor;
import harvestfestival.town.TownSavedData;
import java.util.EnumSet;
import java.util.Objects;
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
    private static final int TARGET_REFRESH_TICKS = 20;

    private final HfNpcEntity npc;
    private double distanceRequired = NpcSchedule.Target.DEFAULT_DISTANCE;
    private int updatesBeforeTeleport = NpcSchedule.Target.DEFAULT_UPDATES_BEFORE_TELEPORT;
    private BlockPos anchorPos;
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
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public boolean canUse() {
        if (npc.getNpcRenderOffset() > 0.0F || !(npc.level() instanceof ServerLevel serverLevel)) {
            return false;
        }
        if (anchorPos == null || npc.tickCount >= nextCheckTick) {
            updateTarget(serverLevel);
        }
        return anchorPos != null && npc.distanceToSqr(Vec3.atBottomCenterOf(anchorPos)) > distanceRequired;
    }

    @Override
    public boolean canContinueToUse() {
        return npc.getNpcRenderOffset() <= 0.0F && anchorPos != null;
    }

    @Override
    public void start() {
        scheduleTimer = 0;
        if (anchorPos != null && npc.distanceToSqr(Vec3.atBottomCenterOf(anchorPos)) > distanceRequired) {
            moveTowardsAnchor();
        }
    }

    @Override
    public void stop() {
        npc.getNavigation().stop();
    }

    private boolean updateTarget(ServerLevel level) {
        nextCheckTick = npc.tickCount + TARGET_REFRESH_TICKS;
        BlockPos previousAnchor = this.anchorPos;
        Optional<NpcDefinition> defOpt = NpcRegistry.INSTANCE.get(npc.getNpcId());
        if (defOpt.isEmpty() || defOpt.get().schedule().isEmpty()) {
            clearTarget();
            return !Objects.equals(previousAnchor, this.anchorPos);
        }
        MinecraftServer server = level.getServer();
        CalendarDate date = WorldCalendar.get(server);
        long time = WorldCalendar.timeOfDay(server);
        Optional<NpcSchedule.Target> targetOpt = defOpt.get().schedule().get()
                .resolve(date.season(), date.weekday(), time);
        if (targetOpt.isEmpty()) {
            clearTarget();
            return !Objects.equals(previousAnchor, this.anchorPos);
        }
        NpcSchedule.Target target = targetOpt.get();
        Optional<Town> townOpt = TownSavedData.get(level).findClosest(npc.blockPosition());
        Optional<TownAnchor> anchorOpt = townOpt.flatMap(town -> town.anchor(target.location()));
        if (anchorOpt.isEmpty()) {
            clearTarget();
            return !Objects.equals(previousAnchor, this.anchorPos);
        }
        TownAnchor anchor = anchorOpt.get();
        distanceRequired = target.distance();
        updatesBeforeTeleport = target.updatesBeforeTeleport();
        anchorPos = anchor.pos();
        targetFacing = anchor.facing();

        boolean changed = !Objects.equals(previousAnchor, this.anchorPos);
        if (changed) {
            teleportTimer = 0;
            prevTarget = null;
        }
        return changed;
    }

    private void clearTarget() {
        anchorPos = null;
        targetFacing = null;
        teleportTimer = 0;
        prevTarget = null;
    }

    private boolean shouldTeleport() {
        if (!Objects.equals(anchorPos, prevTarget)) {
            teleportTimer = 0;
        } else {
            teleportTimer++;
        }
        prevTarget = anchorPos;
        return teleportTimer >= updatesBeforeTeleport;
    }

    private void moveTowardsAnchor() {
        if (anchorPos == null) {
            return;
        }
        Path path = createPathTowardsAnchor();
        if (path != null) {
            npc.getNavigation().moveTo(path, MOVE_SPEED);
        }
    }

    private Path createPathTowardsAnchor() {
        Path path = npc.getNavigation().createPath(anchorPos, 0);
        if (path != null) {
            return path;
        }
        Vec3 towards = DefaultRandomPos.getPosTowards(
                npc, 16, 7, Vec3.atBottomCenterOf(anchorPos), Math.PI / 2.0D);
        if (towards == null) {
            return null;
        }
        return npc.getNavigation().createPath(BlockPos.containing(towards), 0);
    }

    private Path createPathAroundAnchor() {
        int range = Math.max(1, (int) distanceRequired / 2);
        Vec3 away = DefaultRandomPos.getPosAway(npc, range, 3, Vec3.atBottomCenterOf(anchorPos));
        if (away == null) {
            return null;
        }
        return npc.getNavigation().createPath(BlockPos.containing(away), 0);
    }

    @Override
    public void tick() {
        if (!(npc.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        if (scheduleTimer % TARGET_REFRESH_TICKS == 0
                && updateTarget(serverLevel)
                && anchorPos != null
                && npc.distanceToSqr(Vec3.atBottomCenterOf(anchorPos)) > distanceRequired) {
            moveTowardsAnchor();
        }
        if (anchorPos != null) {
            double distSqr = npc.distanceToSqr(Vec3.atBottomCenterOf(anchorPos));
            if (distSqr > distanceRequired) {
                if (scheduleTimer % 100 == 0) {
                    if (shouldTeleport()) {
                        teleportTimer = 0;
                        npc.randomTeleport(
                                anchorPos.getX() + 0.5D,
                                anchorPos.getY(),
                                anchorPos.getZ() + 0.5D,
                                false);
                    } else {
                        moveTowardsAnchor();
                    }
                } else if (scheduleTimer % TARGET_REFRESH_TICKS == 0 && !npc.getNavigation().isInProgress()) {
                    moveTowardsAnchor();
                }
            } else if (distanceRequired <= 1.0D && targetFacing != null) {
                if (npc.getNavigation().isInProgress()) {
                    npc.getNavigation().stop();
                }
                float yaw = targetFacing.toYRot();
                npc.setYRot(yaw);
                npc.setYHeadRot(yaw);
                npc.setYBodyRot(yaw);
            } else if (distanceRequired > 1.0D && scheduleTimer % 300 == 0) {
                Path path = createPathAroundAnchor();
                if (path != null) {
                    npc.getNavigation().moveTo(path, MOVE_SPEED);
                }
            }
        }
        scheduleTimer++;
    }
}
