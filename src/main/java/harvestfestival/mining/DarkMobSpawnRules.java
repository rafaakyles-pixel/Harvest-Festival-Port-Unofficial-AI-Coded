package harvestfestival.mining;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.AABB;

/** Pure floor, modulo, density, and difficulty spawn predicates replacing vanilla light checks. */
public final class DarkMobSpawnRules {
    /** Vertical half-extent matching {@code EntityHelper.getEntities(Class, Entity, double)} (line 78). */
    public static final double DENSITY_Y_RADIUS = 3.0D;

    private DarkMobSpawnRules() {}

    public static boolean isFloorEligible(DarkMobType mob, int floor) {
        return isFloorEligible(mob, floor, false);
    }

    public static boolean isFloorEligible(DarkMobType mob, int floor, boolean animalsOnEveryFloor) {
        if (mob == null || floor <= 0 || floor < mob.minFloor()) {
            return false;
        }
        return animalsOnEveryFloor || (floor + mob.floorOffset()) % mob.floorModulus() == 0;
    }

    public static boolean canNaturallySpawn(
            DarkMobType mob,
            Difficulty difficulty,
            boolean isMineDimension,
            boolean standsOnMineDirt,
            int floor,
            int nearbySameTypeCount) {
        return canNaturallySpawn(mob, difficulty, isMineDimension, standsOnMineDirt, floor, nearbySameTypeCount, false);
    }

    public static boolean canNaturallySpawn(
            DarkMobType mob,
            Difficulty difficulty,
            boolean isMineDimension,
            boolean standsOnMineDirt,
            int floor,
            int nearbySameTypeCount,
            boolean animalsOnEveryFloor) {
        if (mob == null || difficulty == null || difficulty == Difficulty.PEACEFUL) {
            return false;
        }
        if (!isMineDimension || !standsOnMineDirt) {
            return false;
        }
        return isFloorEligible(mob, floor, animalsOnEveryFloor)
                && nearbySameTypeCount < mob.maxNearbyExclusive();
    }

    public static AABB densityBox(BlockPos pos, DarkMobType mob) {
        return new AABB(pos).inflate(mob.densityRadius(), DENSITY_Y_RADIUS, mob.densityRadius());
    }

    public static <T extends DarkMobEntity> boolean checkDarkMobSpawnRules(
            DarkMobType mob,
            Class<T> entityClass,
            EntityType<T> type,
            ServerLevelAccessor level,
            EntitySpawnReason spawnReason,
            BlockPos pos,
            RandomSource random) {
        if (level.getDifficulty() == Difficulty.PEACEFUL) {
            return false;
        }
        if (EntitySpawnReason.isSpawner(spawnReason)) {
            return true;
        }
        if (!MiningDimension.isMine(level.getLevel())) {
            return false;
        }
        boolean standsOnMineDirt = level.getBlockState(pos.below()).is(MiningContent.MINE_DIRT.get());
        int floor = MineMath.getFloor(pos);
        if (!canNaturallySpawn(mob, level.getDifficulty(), true, standsOnMineDirt, floor, 0)) {
            return false;
        }
        int nearby = level.getLevel().getEntitiesOfClass(entityClass, densityBox(pos, mob)).size();
        return canNaturallySpawn(mob, level.getDifficulty(), true, standsOnMineDirt, floor, nearby);
    }
}
