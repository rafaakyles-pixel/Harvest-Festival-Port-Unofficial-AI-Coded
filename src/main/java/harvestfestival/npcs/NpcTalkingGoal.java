package harvestfestival.npcs;

import java.util.EnumSet;
import net.minecraft.world.entity.ai.goal.Goal;

/** Pauses NPC movement and makes the NPC face the player while dialogue or shop UI is open. */
public final class NpcTalkingGoal extends Goal {
    private final HfNpcEntity npc;

    public NpcTalkingGoal(HfNpcEntity npc) {
        this.npc = npc;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public boolean canUse() {
        return npc.getTalkingPlayer().isPresent();
    }

    @Override
    public boolean canContinueToUse() {
        return npc.getTalkingPlayer().isPresent();
    }

    @Override
    public void start() {
        npc.getNavigation().stop();
    }

    @Override
    public void tick() {
        npc.getTalkingPlayer().ifPresent(player -> {
            if (npc.getNavigation().isInProgress()) {
                npc.getNavigation().stop();
            }
            npc.getLookControl().setLookAt(player, 30.0F, 30.0F);
        });
    }
}
