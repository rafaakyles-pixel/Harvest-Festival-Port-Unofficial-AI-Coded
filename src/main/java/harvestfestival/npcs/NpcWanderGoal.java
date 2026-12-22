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

    @Override
    public boolean canUse() {
        return !npc.isFloatingNpc() && !npc.isTalking() && !npc.isBusy() && !npc.isHoldingWorkSpot() && super.canUse();
    }

    @Override
    public boolean canContinueToUse() {
        return !npc.isFloatingNpc() && !npc.isTalking() && !npc.isBusy() && !npc.isHoldingWorkSpot() && super.canContinueToUse();
    }

    @Override
    protected @Nullable Vec3 getPosition() {
        Optional<BlockPos> anchorOpt = npc.currentScheduleAnchor();
        if (anchorOpt.isPresent()) {
            BlockPos anchor = anchorOpt.get();
            Vec3 anchorCenter = Vec3.atBottomCenterOf(anchor);
            double maxDistSqr = Math.max(npc.currentScheduleDistance(), 16.0D);
            int radius = Math.clamp((int) Math.ceil(Math.sqrt(maxDistSqr)), 4, 12);
            Vec3 candidate = LandRandomPos.getPos(npc, radius, 5);
            if (candidate != null && candidate.distanceToSqr(anchorCenter) <= maxDistSqr) {
                return candidate;
            }
            return LandRandomPos.getPosTowards(npc, radius, 5, anchorCenter);
        }
        if (npc.isInWater()) {
            Vec3 land = LandRandomPos.getPos(npc, 15, 7);
            return land != null ? land : super.getPosition();
        }
        return LandRandomPos.getPos(npc, 10, 7);
    }
}
