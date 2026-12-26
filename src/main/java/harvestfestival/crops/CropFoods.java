package harvestfestival.crops;

import java.util.Map;
import net.minecraft.world.food.FoodProperties;

/**
 * Default {@link FoodProperties} for edible Harvest Festival crops and tree fruits,
 * mirroring {@code ItemCrop.Crops} in the 1.12.2 reference.
 */
final class CropFoods {
    static final FoodProperties TURNIP = food(2, 0.4F);
    static final FoodProperties CUCUMBER = food(2, 0.25F);
    static final FoodProperties STRAWBERRY = food(2, 0.6F);
    static final FoodProperties CABBAGE = food(1, 0.5F);
    static final FoodProperties ONION = food(1, 0.4F);
    static final FoodProperties TOMATO = food(2, 0.5F);
    static final FoodProperties CORN = food(1, 0.3F);
    static final FoodProperties PINEAPPLE = food(2, 0.6F);
    static final FoodProperties EGGPLANT = food(1, 0.5F);
    static final FoodProperties SPINACH = food(1, 0.6F);
    static final FoodProperties SWEET_POTATO = food(1, 0.35F);
    static final FoodProperties GREEN_PEPPER = food(1, 0.5F);
    static final FoodProperties TUTORIAL_TURNIP = food(1, 0.1F);

    static final FoodProperties BANANA = food(4, 0.4F);
    static final FoodProperties GRAPE = food(3, 0.5F);
    static final FoodProperties ORANGE = food(3, 0.3F);
    static final FoodProperties PEACH = food(3, 0.4F);

    private static final Map<String, FoodProperties> FRUITS = Map.of(
            "banana", BANANA,
            "grape", GRAPE,
            "orange", ORANGE,
            "peach", PEACH);

    private static FoodProperties food(int nutrition, float saturationModifier) {
        return new FoodProperties.Builder()
                .nutrition(nutrition)
                .saturationModifier(saturationModifier)
                .build();
    }

    static FoodProperties forFruit(String species) {
        FoodProperties properties = FRUITS.get(species);
        if (properties == null) {
            throw new IllegalArgumentException("No Harvest Festival food properties for fruit: " + species);
        }
        return properties;
    }

    private CropFoods() {}
}
