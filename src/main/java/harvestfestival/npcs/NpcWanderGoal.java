package harvestfestival.npcs;

import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Keeps grounded NPCs strolling naturally when unscheduled, without a town anchor, or within a loose schedule radius. */
public final class NpcWanderGoal extends RandomStrollGoal {
    public static final double WANDER_SPEED = 0.55D;
    public static final int WANDER_INTERVAL = 50;

    private final HfNpcEntity npc;

    public NpcWanderGoal(HfNpcEntity npc) {
        super(npc, WANDER_SPEED, WANDER_INTERVAL, false);
        this.npc = npc;
    }

    static boolean shouldWanderForScheduleDistance(double distanceSqr) {
        return distanceSqr > 4.0D;
    }

    static double maxWanderDistanceSqr(double distanceSqr) {
        return distanceSqr * 0.75D;
    }

    @Override
    public boolean canUse() {
        if (npc.isFloatingNpc() || npc.isTalking() || npc.isBusy() || npc.isHoldingWorkSpot()) {
            return false;
        }
        if (npc.currentScheduleAnchor().isPresent()
                && !shouldWanderForScheduleDistance(npc.currentScheduleDistance())) {
            return false;
        }
        return super.canUse();
    }

    @Override
    public boolean canContinueToUse() {
        if (npc.isFloatingNpc() || npc.isTalking() || npc.isBusy() || npc.isHoldingWorkSpot()) {
            return false;
        }
        if (npc.currentScheduleAnchor().isPresent()
                && !shouldWanderForScheduleDistance(npc.currentScheduleDistance())) {
            return false;
        }
        return super.canContinueToUse();
    }

    @Override
    protected @Nullable Vec3 getPosition() {
        Optional<BlockPos> anchorOpt = npc.currentScheduleAnchor();
        if (anchorOpt.isPresent()) {
            double scheduleDistSqr = npc.currentScheduleDistance();
            if (!shouldWanderForScheduleDistance(scheduleDistSqr)) {
                return null;
            }
            BlockPos anchor = anchorOpt.get();
            Vec3 anchorCenter = Vec3.atBottomCenterOf(anchor);
            double maxDistSqr = maxWanderDistanceSqr(scheduleDistSqr);
            int radius = Math.clamp((int) Math.floor(Math.sqrt(maxDistSqr)), 2, 12);
            Vec3 candidate = LandRandomPos.getPos(npc, radius, 5);
            if (candidate != null && candidate.distanceToSqr(anchorCenter) <= maxDistSqr) {
                return candidate;
            }
            Vec3 towards = LandRandomPos.getPosTowards(npc, radius, 5, anchorCenter);
            return (towards != null && towards.distanceToSqr(anchorCenter) <= maxDistSqr) ? towards : null;
        }
        if (npc.isInWater()) {
            Vec3 land = LandRandomPos.getPos(npc, 15, 7);
            return land != null ? land : super.getPosition();
        }
        return LandRandomPos.getPos(npc, 10, 7);
    }
}
