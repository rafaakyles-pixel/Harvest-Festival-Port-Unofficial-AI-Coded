package harvestfestival.crops;

import java.lang.reflect.Field;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponentInitializers;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.food.FoodConstants;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.food.Foods;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.component.Consumables;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CropFoodsTest {
    private record ExpectedFood(Item item, int nutrition, float saturationModifier) {}

    private static Map<Item, DataComponentMap> bakedItemComponents;

    @BeforeAll
    @SuppressWarnings({"unchecked", "rawtypes"})
    static void buildRealDefaultComponents() throws Exception {
        Set<Item> targetItems = new HashSet<>();
        for (ExpectedFood expected : expectedEdibleItems()) {
            targetItems.add(expected.item());
        }
        targetItems.addAll(nonEdibleItems());
        targetItems.addAll(List.of(
                Items.APPLE, Items.CARROT, Items.BEETROOT, Items.POTATO,
                Items.MELON_SLICE, Items.POISONOUS_POTATO,
                Items.WHEAT, Items.PUMPKIN, Items.NETHER_WART));

        Map<ResourceKey<?>, Item> keyToItem = new IdentityHashMap<>();
        for (Item item : targetItems) {
            keyToItem.put(BuiltInRegistries.ITEM.getResourceKey(item).orElseThrow(), item);
        }

        // Run only the target items' registered DataComponentInitializers entries:
        // unrelated vanilla items depend on tag-bound registries absent in plain JUnit.
        HolderLookup.Provider lookup = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        Field listField = DataComponentInitializers.class.getDeclaredField("initializers");
        listField.setAccessible(true);
        List<?> entries = (List<?>) listField.get(BuiltInRegistries.DATA_COMPONENT_INITIALIZERS);

        Map<Item, DataComponentMap.Builder> builders = new IdentityHashMap<>();
        for (Object entry : entries) {
            Field keyField = entry.getClass().getDeclaredField("key");
            Field initField = entry.getClass().getDeclaredField("initializer");
            keyField.setAccessible(true);
            initField.setAccessible(true);
            ResourceKey key = (ResourceKey) keyField.get(entry);
            Item item = keyToItem.get(key);
            if (item == null) {
                continue;
            }
            DataComponentInitializers.Initializer initializer =
                    (DataComponentInitializers.Initializer) initField.get(entry);
            DataComponentMap.Builder builder = builders.computeIfAbsent(item, unused -> DataComponentMap.builder());
            initializer.run(builder, lookup, key);
        }

        Map<Item, DataComponentMap> components = new IdentityHashMap<>();
        for (Item item : targetItems) {
            DataComponentMap.Builder builder = builders.get(item);
            assertNotNull(builder, () -> "Missing registered DataComponentInitializer for " + item);
            components.put(item, builder.build());
        }
        bakedItemComponents = components;
    }

    private static DataComponentMap componentsOf(Item item) {
        DataComponentMap map = bakedItemComponents.get(item);
        assertNotNull(map, () -> "Missing baked default components for " + item);
        return map;
    }

    private static List<Item> nonEdibleItems() {
        List<Item> nonEdible = new java.util.ArrayList<>(List.of(
                CropContent.GRASS.get(),
                CropContent.TURNIP_SEEDS.get(),
                CropContent.CUCUMBER_SEEDS.get(),
                CropContent.WHEAT_SEEDS.get(),
                CropContent.ONION_SEEDS.get(),
                CropContent.SPINACH_SEEDS.get(),
                CropContent.CARROT_SEEDS.get(),
                CropContent.BEETROOT_SEEDS.get(),
                CropContent.POTATO_SEEDS.get(),
                CropContent.STRAWBERRY_SEEDS.get(),
                CropContent.TOMATO_SEEDS.get(),
                CropContent.EGGPLANT_SEEDS.get(),
                CropContent.CABBAGE_SEEDS.get(),
                CropContent.PINEAPPLE_SEEDS.get(),
                CropContent.CORN_SEEDS.get(),
                CropContent.SWEET_POTATO_SEEDS.get(),
                CropContent.GREEN_PEPPER_SEEDS.get(),
                CropContent.WATERMELON_SEEDS.get(),
                CropContent.PUMPKIN_SEEDS.get(),
                CropContent.GRASS_SEEDS.get(),
                CropContent.TUTORIAL_TURNIP_SEEDS.get(),
                OrchardContent.OLD.get().asItem(),
                OrchardContent.IRON.get().asItem()));
        for (var tree : OrchardContent.TREES.values()) {
            nonEdible.add(tree.seed().get());
            nonEdible.add(tree.leaves().get().asItem());
        }
        return nonEdible;
    }

    private static List<ExpectedFood> expectedEdibleItems() {
        return List.of(
                new ExpectedFood(CropContent.TURNIP.get(), 2, 0.4F),
                new ExpectedFood(CropContent.CUCUMBER.get(), 2, 0.25F),
                new ExpectedFood(CropContent.STRAWBERRY.get(), 2, 0.6F),
                new ExpectedFood(CropContent.CABBAGE.get(), 1, 0.5F),
                new ExpectedFood(CropContent.ONION.get(), 1, 0.4F),
                new ExpectedFood(CropContent.TOMATO.get(), 2, 0.5F),
                new ExpectedFood(CropContent.CORN.get(), 1, 0.3F),
                new ExpectedFood(CropContent.PINEAPPLE.get(), 2, 0.6F),
                new ExpectedFood(CropContent.EGGPLANT.get(), 1, 0.5F),
                new ExpectedFood(CropContent.SPINACH.get(), 1, 0.6F),
                new ExpectedFood(CropContent.SWEET_POTATO.get(), 1, 0.35F),
                new ExpectedFood(CropContent.GREEN_PEPPER.get(), 1, 0.5F),
                new ExpectedFood(CropContent.TUTORIAL_TURNIP.get(), 1, 0.1F),
                new ExpectedFood(OrchardContent.TREES.get("banana").product().get(), 4, 0.4F),
                new ExpectedFood(OrchardContent.TREES.get("grape").product().get(), 3, 0.5F),
                new ExpectedFood(OrchardContent.TREES.get("orange").product().get(), 3, 0.3F),
                new ExpectedFood(OrchardContent.TREES.get("peach").product().get(), 3, 0.4F));
    }

    @Test
    void allEdibleHfCropsAndFruitsHaveExactFoodAndDefaultConsumableComponents() {
        List<ExpectedFood> edible = expectedEdibleItems();
        assertEquals(17, edible.size());

        for (ExpectedFood expected : edible) {
            DataComponentMap components = componentsOf(expected.item());
            FoodProperties food = components.get(DataComponents.FOOD);
            Consumable consumable = components.get(DataComponents.CONSUMABLE);
            assertNotNull(food, () -> expected.item() + " must have DataComponents.FOOD");
            assertNotNull(consumable, () -> expected.item() + " must have DataComponents.CONSUMABLE");

            assertEquals(expected.nutrition(), food.nutrition(), () -> "nutrition for " + expected.item());
            assertEquals(
                    FoodConstants.saturationByModifier(expected.nutrition(), expected.saturationModifier()),
                    food.saturation(),
                    0.0F,
                    () -> "saturation for " + expected.item());
            assertFalse(food.canAlwaysEat(), () -> "canAlwaysEat must be false for " + expected.item());

            assertEquals(Consumables.DEFAULT_FOOD, consumable, () -> "consumable for " + expected.item());
            assertEquals(1.6F, consumable.consumeSeconds(), 0.0F);
            assertEquals(32, consumable.consumeTicks());
            assertEquals(ItemUseAnimation.EAT, consumable.animation());
            assertEquals(SoundEvents.GENERIC_EAT, consumable.sound());
            assertTrue(consumable.hasConsumeParticles());
            assertTrue(consumable.onConsumeEffects().isEmpty());
        }
    }

    @Test
    void grassSeedsLeavesAndSprinklersRemainNonEdible() {
        for (Item item : nonEdibleItems()) {
            DataComponentMap components = componentsOf(item);
            assertNull(components.get(DataComponents.FOOD), () -> item + " must not have DataComponents.FOOD");
            assertNull(components.get(DataComponents.CONSUMABLE), () -> item + " must not have DataComponents.CONSUMABLE");
        }
    }

    @Test
    void vanillaCropAndFruitItemsKeepTheirOriginalComponents() {
        assertEquals(5, OrchardContent.TREES.size());
        assertSame(Items.APPLE, OrchardContent.TREES.get("apple").product().get());

        Map<Item, FoodProperties> vanillaFoods = Map.of(
                Items.APPLE, Foods.APPLE,
                Items.CARROT, Foods.CARROT,
                Items.BEETROOT, Foods.BEETROOT,
                Items.POTATO, Foods.POTATO,
                Items.MELON_SLICE, Foods.MELON_SLICE);
        vanillaFoods.forEach((item, expectedFood) -> {
            DataComponentMap components = componentsOf(item);
            assertEquals(expectedFood, components.get(DataComponents.FOOD), () -> "vanilla food changed for " + item);
            assertEquals(Consumables.DEFAULT_FOOD, components.get(DataComponents.CONSUMABLE), () -> "vanilla consumable changed for " + item);
        });

        DataComponentMap poisonousPotato = componentsOf(Items.POISONOUS_POTATO);
        assertEquals(Foods.POISONOUS_POTATO, poisonousPotato.get(DataComponents.FOOD));
        assertEquals(Consumables.POISONOUS_POTATO, poisonousPotato.get(DataComponents.CONSUMABLE));

        for (Item item : List.of(Items.WHEAT, Items.PUMPKIN, Items.NETHER_WART)) {
            DataComponentMap components = componentsOf(item);
            assertNull(components.get(DataComponents.FOOD), () -> item + " must stay non-edible");
            assertNull(components.get(DataComponents.CONSUMABLE), () -> item + " must stay non-consumable");
        }
    }

    @Test
    void eatingEdibleHfItemsUpdatesFoodAndSaturationAndRespectsVanillaCaps() {
        for (ExpectedFood expected : expectedEdibleItems()) {
            FoodProperties food = componentsOf(expected.item()).get(DataComponents.FOOD);
            assertNotNull(food);

            FoodData data = new FoodData();
            data.setFoodLevel(10);
            data.setSaturation(0.0F);
            data.eat(food);

            assertEquals(10 + expected.nutrition(), data.getFoodLevel(), () -> "foodLevel for " + expected.item());
            assertEquals(
                    FoodConstants.saturationByModifier(expected.nutrition(), expected.saturationModifier()),
                    data.getSaturationLevel(),
                    0.0F,
                    () -> "saturationLevel for " + expected.item());

            FoodData nearFull = new FoodData();
            nearFull.setFoodLevel(19);
            nearFull.setSaturation(19.0F);
            nearFull.eat(food);
            assertEquals(20, nearFull.getFoodLevel());
            assertEquals(Math.min(20.0F, 19.0F + food.saturation()), nearFull.getSaturationLevel(), 0.0F);

            FoodData saturationCap = new FoodData();
            saturationCap.setFoodLevel(19);
            saturationCap.setSaturation(19.9F);
            saturationCap.eat(food);
            assertEquals(20, saturationCap.getFoodLevel());
            assertEquals(20.0F, saturationCap.getSaturationLevel(), 0.0F);
        }
    }

    @Test
    void cropFoodsRejectsUnknownOrVanillaFruitSpecies() {
        assertThrows(IllegalArgumentException.class, () -> CropFoods.forFruit("apple"));
        assertThrows(IllegalArgumentException.class, () -> CropFoods.forFruit("unknown"));
    }
}
