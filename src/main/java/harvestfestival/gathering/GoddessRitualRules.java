package harvestfestival.gathering;

import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Pure rules for the Goddess Flower vase ritual and water-summoning lifespan handling. */
public final class GoddessRitualRules {
    public static final long RITUAL_COOLDOWN_MS = 1000L;
    public static final int RITUAL_CONVERSION_DENOMINATOR = 9;
    public static final int FLOWER_WATER_TICKS = 50;
    public static final int NORMAL_ITEM_LIFESPAN = 6000;

    public enum FlowerExpireOutcome {
        SUMMON_GODDESS,
        EXTEND_TO_NORMAL,
        EXPIRE
    }

    private GoddessRitualRules() {}

    public static boolean isFilledFlowerPot(BlockState state) {
        if (state == null || !state.is(BlockTags.FLOWER_POTS) || state.is(Blocks.FLOWER_POT)) {
            return false;
        }
        return !(state.getBlock() instanceof FlowerPotBlock pot && pot.getPotted() == Blocks.AIR);
    }

    public static boolean isPlantlike(BlockState state) {
        if (state == null) {
            return false;
        }
        return state.getBlock() instanceof VegetationBlock
                || state.is(BlockTags.FLOWERS)
                || state.is(BlockTags.CROPS)
                || state.is(Blocks.SUGAR_CANE)
                || state.is(Blocks.CACTUS);
    }

    public static boolean isValidRitualLayout(int cardinalWaterBelow, int cardinalPlantsAtY) {
        return cardinalWaterBelow == 2 && cardinalPlantsAtY == 2;
    }

    public static boolean shouldCancelPotInteraction(
            boolean holdingStick,
            boolean filledFlowerPot,
            int cardinalWaterBelow,
            int cardinalPlantsAtY) {
        return holdingStick
                && filledFlowerPot
                && isValidRitualLayout(cardinalWaterBelow, cardinalPlantsAtY);
    }

    public static boolean canTriggerRitual(
            boolean holdingStick,
            boolean filledFlowerPot,
            int cardinalWaterBelow,
            int cardinalPlantsAtY,
            long nowMs,
            long lastSuccessMs) {
        return shouldCancelPotInteraction(holdingStick, filledFlowerPot, cardinalWaterBelow, cardinalPlantsAtY)
                && (nowMs - lastSuccessMs >= RITUAL_COOLDOWN_MS);
    }

    public static boolean shouldConvertPot(RandomSource random) {
        return random.nextInt(RITUAL_CONVERSION_DENOMINATOR) == 0;
    }

    public static FlowerExpireOutcome evaluateFlowerExpire(boolean inWater, int currentLifespan) {
        if (inWater && currentLifespan <= FLOWER_WATER_TICKS) {
            return FlowerExpireOutcome.SUMMON_GODDESS;
        }
        if (!inWater && currentLifespan < NORMAL_ITEM_LIFESPAN) {
            return FlowerExpireOutcome.EXTEND_TO_NORMAL;
        }
        return FlowerExpireOutcome.EXPIRE;
    }

    public static int extraLifeToNormal(int currentLifespan) {
        return Math.max(0, NORMAL_ITEM_LIFESPAN - currentLifespan);
    }
}
