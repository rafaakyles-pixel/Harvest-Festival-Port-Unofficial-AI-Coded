package harvestfestival.animals;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.world.entity.ai.goal.BreedGoal;
import net.minecraft.world.entity.animal.Animal;

/** Idempotently attaches Harvest Festival AI goals to domesticated vanilla animals. */
public final class AnimalAiHelper {
    private static final Set<Animal> ATTACHED =
            Collections.newSetFromMap(new WeakHashMap<>());

    private AnimalAiHelper() {}

    public static void attachGoalsIfNeeded(Animal animal) {
        if (animal == null || animal.level().isClientSide() || AnimalSpecies.isHfEntity(animal)) {
            return;
        }
        if (!AnimalContent.isManaged(animal)) {
            return;
        }
        if (!ATTACHED.add(animal)) {
            return;
        }
        animal.goalSelector.removeAllGoals(goal -> goal instanceof BreedGoal);
        animal.resetLove();
        AnimalStats stats = AnimalContent.getStats(animal);
        animal.goalSelector.addGoal(4, new AnimalEatGoal(animal));
        if (stats.species().isPoultry()) {
            animal.goalSelector.addGoal(5, new ChickenLayEggGoal(animal));
            animal.goalSelector.addGoal(6, new AnimalFindShelterOrSunGoal(animal));
        } else {
            animal.goalSelector.addGoal(5, new AnimalFindShelterOrSunGoal(animal));
        }
    }
}
