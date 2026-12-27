package harvestfestival.animals;

import harvestfestival.tools.ToolEffort;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Veterinary medicine immediately curing sick animals (-100 happiness, 5.0F exhaustion). */
public class AnimalMedicineItem extends Item {
    private static final float EXHAUSTION_COST = 5.0F;

    public AnimalMedicineItem(Properties properties) {
        super(properties);
    }

    public static boolean tryHeal(Player player, Animal animal, ItemStack stack) {
        if (player == null || animal == null || !AnimalContent.isManaged(animal)) {
            return false;
        }
        AnimalStats stats = AnimalContent.getStats(animal);
        if (!stats.isSick()) {
            return false;
        }
        if (!animal.level().isClientSide()) {
            AnimalStats.ActionOutcome outcome = stats.heal();
            if (!outcome.changed()) {
                return false;
            }
            animal.removeEffect(MobEffects.NAUSEA);
            animal.removeEffect(MobEffects.BLINDNESS);
            animal.removeEffect(MobEffects.SLOWNESS);
            AnimalContent.setStats(animal, outcome.stats());
            AnimalNetwork.syncToTracking(animal, outcome.stats());
            AnimalNetwork.broadcastHappiness(animal, outcome.happinessDelta());
            stack.consume(1, player);
            if (player instanceof ServerPlayer serverPlayer) {
                ToolEffort.consume(serverPlayer, EXHAUSTION_COST);
            }
        }
        return true;
    }
}
