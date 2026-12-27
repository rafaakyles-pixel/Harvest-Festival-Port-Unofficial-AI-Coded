package harvestfestival.animals;

import javax.annotation.Nullable;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Animal treat boosting daily product output when given generic and species-specific treats. */
public class AnimalTreatItem extends Item {
    @Nullable
    private final AnimalSpecies targetSpecies;

    public AnimalTreatItem(@Nullable AnimalSpecies targetSpecies, Properties properties) {
        super(properties);
        this.targetSpecies = targetSpecies;
    }

    @Nullable
    public AnimalSpecies targetSpecies() {
        return this.targetSpecies;
    }

    public static boolean tryTreat(Player player, Animal animal, ItemStack stack) {
        if (player == null || animal == null || !AnimalContent.isManaged(animal)
                || !(stack.getItem() instanceof AnimalTreatItem treatItem)) {
            return false;
        }
        AnimalStats stats = AnimalContent.getStats(animal);
        if (stats.treated()) {
            return false;
        }
        if (!animal.level().isClientSide()) {
            AnimalStats.ActionOutcome outcome = stats.treat(treatItem.targetSpecies());
            if (!outcome.changed()) {
                return false;
            }
            AnimalContent.setStats(animal, outcome.stats());
            AnimalNetwork.syncToTracking(animal, outcome.stats());
            AnimalNetwork.broadcastHappiness(animal, outcome.happinessDelta());
            stack.consume(1, player);
        }
        return true;
    }
}
