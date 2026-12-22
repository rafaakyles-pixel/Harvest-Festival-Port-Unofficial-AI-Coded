package harvestfestival.buildings;

import harvestfestival.npcs.HfNpcEntity;
import harvestfestival.npcs.NpcChatHooks;
import harvestfestival.town.Town;
import java.util.Optional;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/** Wires {@link BuildingBuilderGoal} and busy/progress dialogue hooks onto Yulif without coupling npcs to buildings. */
public final class BuildingBuilderEvents {
    private static final int BUILDER_GOAL_PRIORITY = 3;

    private BuildingBuilderEvents() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener(BuildingBuilderEvents::onEntityJoinLevel);
        NpcChatHooks.registerBusyHook(BuildingBuilderEvents::isBuilderBusy);
        NpcChatHooks.registerBusyDialogueHook(BuildingBuilderEvents::getBuilderBusyDialogueKey);
    }

    private static void onEntityJoinLevel(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof HfNpcEntity npc)) {
            return;
        }
        if (!BuildingPlacer.YULIF_ID.equals(npc.getNpcId())) {
            return;
        }
        for (WrappedGoal wrapped : npc.getGoalSelector().getAvailableGoals()) {
            if (wrapped.getGoal() instanceof BuildingBuilderGoal) {
                return;
            }
        }
        npc.getGoalSelector().addGoal(BUILDER_GOAL_PRIORITY, new BuildingBuilderGoal(npc));
    }

    private static boolean isBuilderBusy(HfNpcEntity npc) {
        if (!BuildingPlacer.YULIF_ID.equals(npc.getNpcId()) || !(npc.level() instanceof ServerLevel serverLevel)) {
            return false;
        }
        Optional<Town> townOpt = npc.resolveTown(serverLevel);
        return townOpt.isPresent() && BuildingQueueSavedData.get(serverLevel).hasActiveJob(townOpt.get().id());
    }

    private static Optional<String> getBuilderBusyDialogueKey(HfNpcEntity npc) {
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
        String nameKey = BuildingRegistry.INSTANCE.resolve(job.buildingId())
                .map(BuildingDefinition::nameKey)
                .orElseGet(() -> BuildingDefinition.defaultNameKey(job.buildingId()));
        return Optional.of(job.phase().builderDialogueKey() + "|" + nameKey);
    }
}
