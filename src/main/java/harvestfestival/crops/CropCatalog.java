package harvestfestival.crops;

import harvestfestival.calendar.Season;
import java.util.List;
import net.minecraft.resources.Identifier;

/** Deterministic seasonal crop catalogs matching HFCrops/QuestCollectCrops/QuestShipping from 1.12.2. */
public final class CropCatalog {
    private static final List<Identifier> SPRING_COLLECTABLE = List.of(
            id("harvestfestival:turnip"),
            id("minecraft:potato"),
            id("harvestfestival:cucumber"),
            id("harvestfestival:strawberry"),
            id("harvestfestival:cabbage"));

    private static final List<Identifier> SUMMER_COLLECTABLE = List.of(
            id("harvestfestival:onion"),
            id("harvestfestival:tomato"),
            id("minecraft:pumpkin"),
            id("harvestfestival:pineapple"),
            id("minecraft:melon_slice"),
            id("harvestfestival:corn"),
            id("harvestfestival:banana"),
            id("harvestfestival:orange"),
            id("harvestfestival:peach"));

    private static final List<Identifier> AUTUMN_COLLECTABLE = List.of(
            id("harvestfestival:eggplant"),
            id("harvestfestival:spinach"),
            id("minecraft:carrot"),
            id("harvestfestival:sweet_potato"),
            id("harvestfestival:green_pepper"),
            id("minecraft:beetroot"),
            id("minecraft:apple"),
            id("harvestfestival:grape"));

    private static final List<Identifier> SPRING_SHIPPABLE = List.of(
            id("harvestfestival:turnip"),
            id("minecraft:potato"),
            id("harvestfestival:cucumber"),
            id("harvestfestival:strawberry"),
            id("harvestfestival:cabbage"),
            id("harvestfestival:grass"),
            id("minecraft:wheat"),
            id("harvestfestival:tutorial_turnip"));

    private static final List<Identifier> SUMMER_SHIPPABLE = List.of(
            id("harvestfestival:onion"),
            id("harvestfestival:tomato"),
            id("minecraft:pumpkin"),
            id("harvestfestival:pineapple"),
            id("minecraft:melon_slice"),
            id("minecraft:melon"),
            id("harvestfestival:corn"),
            id("harvestfestival:banana"),
            id("harvestfestival:orange"),
            id("harvestfestival:peach"),
            id("harvestfestival:grass"),
            id("minecraft:wheat"),
            id("harvestfestival:tutorial_turnip"));

    private static final List<Identifier> AUTUMN_SHIPPABLE = List.of(
            id("harvestfestival:eggplant"),
            id("harvestfestival:spinach"),
            id("minecraft:carrot"),
            id("harvestfestival:sweet_potato"),
            id("harvestfestival:green_pepper"),
            id("minecraft:beetroot"),
            id("minecraft:apple"),
            id("harvestfestival:grape"),
            id("harvestfestival:grass"),
            id("minecraft:wheat"),
            id("harvestfestival:tutorial_turnip"));

    private static final List<Identifier> WINTER_SHIPPABLE = List.of(
            id("harvestfestival:tutorial_turnip"));

    private CropCatalog() {}

    /** Seasonal crops eligible for Katlin's daily collect_crops request (excludes grass, wheat, tutorial_turnip). */
    public static List<Identifier> collectableCropsForSeason(Season season) {
        if (season == null) {
            return List.of();
        }
        return switch (season) {
            case SPRING -> SPRING_COLLECTABLE;
            case SUMMER -> SUMMER_COLLECTABLE;
            case AUTUMN -> AUTUMN_COLLECTABLE;
            case WINTER -> List.of();
        };
    }

    /** Seasonal crops counted toward Jenni's 1000-shipped seed unlock quests (QuestShipping.java:42-50). */
    public static List<Identifier> shippableCropsForSeason(Season season) {
        if (season == null) {
            return List.of();
        }
        return switch (season) {
            case SPRING -> SPRING_SHIPPABLE;
            case SUMMER -> SUMMER_SHIPPABLE;
            case AUTUMN -> AUTUMN_SHIPPABLE;
            case WINTER -> WINTER_SHIPPABLE;
        };
    }

    private static Identifier id(String raw) {
        return Identifier.parse(raw);
    }
}
