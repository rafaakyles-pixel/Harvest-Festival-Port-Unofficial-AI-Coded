package harvestfestival.npcs;

import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.monster.Enemy;

/** Makes grounded NPCs flee nearby hostile mobs (Enemy) to protect themselves without vanilla despawn/combat. */
public final class NpcAvoidHostilesGoal extends AvoidEntityGoal<LivingEntity> {
    public static final double WALK_SPEED_MODIFIER = 0.80D;
    public static final double SPRINT_SPEED_MODIFIER = 1.00D;

    private final HfNpcEntity npc;
    private boolean fleeing;

    public NpcAvoidHostilesGoal(HfNpcEntity npc) {
        super(npc, LivingEntity.class, target -> target instanceof Enemy, 8.0F,
                WALK_SPEED_MODIFIER, SPRINT_SPEED_MODIFIER, EntitySelector.NO_CREATIVE_OR_SPECTATOR);
        this.npc = npc;
    }

    boolean isFleeing() {
        return fleeing;
    }

    @Override
    public boolean canUse() {
        return !npc.isFloatingNpc() && super.canUse();
    }

    @Override
    public boolean canContinueToUse() {
        return !npc.isFloatingNpc() && super.canContinueToUse();
    }

    @Override
    public void start() {
        fleeing = true;
        super.start();
    }

    @Override
    public void stop() {
        fleeing = false;
        super.stop();
    }
}
