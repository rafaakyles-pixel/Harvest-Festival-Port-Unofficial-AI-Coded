package harvestfestival.animals;

import com.mojang.serialization.Codec;
import harvestfestival.core.HfTags;
import java.util.Optional;
import net.minecraft.tags.TagKey;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.chicken.Chicken;
import net.minecraft.world.entity.animal.cow.AbstractCow;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.item.Item;

/** Supported Harvest Festival animal species with lifespan, food tags, and relationship bonuses. */
public enum AnimalSpecies implements StringRepresentable {
    COW("cow", 12, 20, 1, 7, 24, HfTags.ANIMAL_FOOD_GRASS, HfTags.DOMESTICATABLE_COWS, true, true, false),
    SHEEP("sheep", 8, 12, 7, 2, 29, HfTags.ANIMAL_FOOD_GRASS, HfTags.DOMESTICATABLE_SHEEP, true, false, false),
    CHICKEN("chicken", 3, 10, 1, 5, 26, HfTags.ANIMAL_FOOD_SEED, HfTags.DOMESTICATABLE_CHICKENS, false, false, true);

    public static final Codec<AnimalSpecies> CODEC = StringRepresentable.fromEnum(AnimalSpecies::values);

    private final String serializedName;
    private final int minLifespanYears;
    private final int maxLifespanYears;
    private final int daysBetweenProduction;
    private final int genericTreatCount;
    private final int typeTreatCount;
    private final TagKey<Item> foodTag;
    private final TagKey<EntityType<?>> domesticatableTag;
    private final boolean livestock;
    private final boolean milkable;
    private final boolean poultry;

    AnimalSpecies(
            String serializedName,
            int minLifespanYears,
            int maxLifespanYears,
            int daysBetweenProduction,
            int genericTreatCount,
            int typeTreatCount,
            TagKey<Item> foodTag,
            TagKey<EntityType<?>> domesticatableTag,
            boolean livestock,
            boolean milkable,
            boolean poultry) {
        this.serializedName = serializedName;
        this.minLifespanYears = minLifespanYears;
        this.maxLifespanYears = maxLifespanYears;
        this.daysBetweenProduction = daysBetweenProduction;
        this.genericTreatCount = genericTreatCount;
        this.typeTreatCount = typeTreatCount;
        this.foodTag = foodTag;
        this.domesticatableTag = domesticatableTag;
        this.livestock = livestock;
        this.milkable = milkable;
        this.poultry = poultry;
    }

    @Override
    public String getSerializedName() {
        return this.serializedName;
    }

    public int minLifespanYears() {
        return this.minLifespanYears;
    }

    public int maxLifespanYears() {
        return this.maxLifespanYears;
    }

    public int minLifespanDays(int daysPerSeason) {
        return this.minLifespanYears * Math.max(1, daysPerSeason) * 4;
    }

    public int maxLifespanDays(int daysPerSeason) {
        return this.maxLifespanYears * Math.max(1, daysPerSeason) * 4;
    }

    public int daysBetweenProduction() {
        return this.daysBetweenProduction;
    }

    public int genericTreatCount() {
        return this.genericTreatCount;
    }

    public int typeTreatCount() {
        return this.typeTreatCount;
    }

    public TagKey<Item> foodTag() {
        return this.foodTag;
    }

    public TagKey<EntityType<?>> domesticatableTag() {
        return this.domesticatableTag;
    }

    public boolean isLivestock() {
        return this.livestock;
    }

    public boolean isMilkable() {
        return this.milkable;
    }

    public boolean isPoultry() {
        return this.poultry;
    }

    /** Exact relationship deltas matching AnimalAbstract, AnimalLivestock, and Animal{Cow,Sheep,Chicken}. */
    public int relationshipBonus(AnimalAction action) {
        if (action == null) {
            return 0;
        }
        return switch (this) {
            case COW -> switch (action) {
                case OUTSIDE -> 3;
                case CLAIM_PRODUCT -> 10;
                case CLEAN -> 30;
                case IMPREGNATE -> 0;
                default -> baseBonus(action);
            };
            case SHEEP -> switch (action) {
                case OUTSIDE -> 2;
                case CLAIM_PRODUCT -> 20;
                case CLEAN -> 30;
                case IMPREGNATE -> 0;
                default -> baseBonus(action);
            };
            case CHICKEN -> switch (action) {
                case OUTSIDE -> 5;
                case FEED -> 100;
                default -> baseBonus(action);
            };
        };
    }

    private static int baseBonus(AnimalAction action) {
        return switch (action) {
            case PETTED -> 100;
            case FEED -> 70;
            case TREAT_SPECIAL -> 30;
            case TREAT_GENERIC -> 20;
            case HEAL -> -100;
            case TREAT_INCORRECT -> -50;
            case HURT -> -10;
            default -> 0;
        };
    }

    public static Optional<AnimalSpecies> resolveForEntity(Entity entity) {
        if (entity == null) {
            return Optional.empty();
        }
        if (entity instanceof HfCowEntity) {
            return Optional.of(COW);
        }
        if (entity instanceof HfSheepEntity) {
            return Optional.of(SHEEP);
        }
        if (entity instanceof HfChickenEntity) {
            return Optional.of(CHICKEN);
        }
        EntityType<?> type = entity.getType();
        if (type.builtInRegistryHolder().is(HfTags.DOMESTICATABLE_COWS)) {
            return Optional.of(COW);
        }
        if (type.builtInRegistryHolder().is(HfTags.DOMESTICATABLE_SHEEP)) {
            return Optional.of(SHEEP);
        }
        if (type.builtInRegistryHolder().is(HfTags.DOMESTICATABLE_CHICKENS)) {
            return Optional.of(CHICKEN);
        }
        if (entity instanceof AbstractCow) {
            return Optional.of(COW);
        }
        if (entity instanceof Sheep) {
            return Optional.of(SHEEP);
        }
        if (entity instanceof Chicken) {
            return Optional.of(CHICKEN);
        }
        return Optional.empty();
    }

    public static boolean isHfEntity(Entity entity) {
        return entity instanceof HfCowEntity || entity instanceof HfSheepEntity || entity instanceof HfChickenEntity;
    }
}
