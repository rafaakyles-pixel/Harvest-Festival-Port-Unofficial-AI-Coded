package harvestfestival.animals;

import harvestfestival.calendar.Season;
import harvestfestival.calendar.SeasonService;
import java.util.EnumSet;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Guides managed animals under shelter during night/rain/winter or into sunlight on clear days. */
public class AnimalFindShelterOrSunGoal extends Goal {
    private final Animal animal;
    private final double speedModifier;
    private double targetX;
    private double targetY;
    private double targetZ;
    private int cooldown;

    public AnimalFindShelterOrSunGoal(Animal animal) {
        this.animal = animal;
        this.speedModifier = 1.0D;
        setFlags(EnumSet.of(Goal.Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        if (!AnimalContent.isManaged(this.animal)) {
            return false;
        }
        if (this.cooldown > 0) {
            this.cooldown--;
            return false;
        }
        this.cooldown = 100 + this.animal.getRandom().nextInt(100);
        Level level = this.animal.level();
        Season season = SeasonService.get().getAgriculturalSeason(level).orElse(null);
        boolean outside = level.canSeeSky(this.animal.blockPosition());
        boolean harshWeather = !level.isBrightOutside() || level.isRaining() || season == Season.WINTER || season == null;

        if (outside && harshWeather) {
            Vec3 pos = findLocation(level, false);
            if (pos == null) {
                return false;
            }
            this.targetX = pos.x;
            this.targetY = pos.y;
            this.targetZ = pos.z;
            return true;
        }
        if (!outside && !harshWeather) {
            Vec3 pos = findLocation(level, true);
            if (pos == null) {
                return false;
            }
            this.targetX = pos.x;
            this.targetY = pos.y;
            this.targetZ = pos.z;
            return true;
        }
        return false;
    }

    @Override
    public boolean canContinueToUse() {
        return !this.animal.getNavigation().isDone();
    }

    @Override
    public void start() {
        this.animal.getNavigation().moveTo(this.targetX, this.targetY, this.targetZ, this.speedModifier);
    }

    @Nullable
    private Vec3 findLocation(Level level, boolean wantOutside) {
        RandomSource random = this.animal.getRandom();
        BlockPos origin = this.animal.blockPosition();
        for (int i = 0; i < 10; i++) {
            BlockPos candidate = origin.offset(
                    random.nextInt(20) - 10,
                    random.nextInt(6) - 3,
                    random.nextInt(20) - 10);
            if (level.canSeeSky(candidate) == wantOutside
                    && level.isEmptyBlock(candidate)
                    && !level.isEmptyBlock(candidate.below())) {
                return Vec3.atBottomCenterOf(candidate);
            }
        }
        return null;
    }
}
