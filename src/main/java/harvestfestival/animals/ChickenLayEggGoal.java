package harvestfestival.animals;

import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.MoveToBlockGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;

/** AI goal guiding fed adult managed chickens to empty nesting boxes to lay HF eggs. */
public class ChickenLayEggGoal extends MoveToBlockGoal {
    private static final int SEARCH_RANGE = 16;
    private static final int VERTICAL_RANGE = 2;
    private static final int LAY_WAIT_TICKS = 100;

    private final Animal chicken;
    private int eggTimer;

    public ChickenLayEggGoal(Animal chicken) {
        super(chicken, 0.8D, SEARCH_RANGE, VERTICAL_RANGE);
        this.chicken = chicken;
        setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (this.chicken.isBaby() || !AnimalContent.isManaged(this.chicken)) {
            return false;
        }
        AnimalStats stats = AnimalContent.getStats(this.chicken);
        if (!stats.species().isPoultry() || !stats.canProduce() || !stats.hasEaten()) {
            return false;
        }
        return super.canUse();
    }

    @Override
    public boolean canContinueToUse() {
        if (this.chicken.isBaby() || !AnimalContent.isManaged(this.chicken)) {
            return false;
        }
        AnimalStats stats = AnimalContent.getStats(this.chicken);
        if (!stats.canProduce() || !stats.hasEaten()) {
            return false;
        }
        return super.canContinueToUse();
    }

    @Override
    protected int nextStartTick(PathfinderMob mob) {
        return reducedTickDelay(40 + mob.getRandom().nextInt(40));
    }

    @Override
    protected BlockPos getMoveToTarget() {
        return this.blockPos;
    }

    @Override
    protected void moveMobToBlock() {
        this.mob.getNavigation().moveTo(
                this.blockPos.getX() + 0.5D,
                this.blockPos.getY(),
                this.blockPos.getZ() + 0.5D,
                this.speedModifier);
    }

    @Override
    public double acceptedDistance() {
        return 1.5D;
    }

    @Override
    protected boolean isValidTarget(LevelReader level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.getBlock() instanceof NestBlock
                && state.getValue(NestBlock.EGG) == NestBlock.EggState.EMPTY
                && level.getBlockEntity(pos) instanceof NestBlockEntity nest
                && nest.isEmpty();
    }

    @Override
    public void tick() {
        super.tick();
        if (!isReachedTarget() || !(this.chicken.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        if (this.eggTimer <= 0) {
            this.eggTimer = LAY_WAIT_TICKS;
        } else {
            this.eggTimer--;
        }
        if (this.eggTimer <= 0) {
            if (serverLevel.getBlockEntity(this.blockPos) instanceof NestBlockEntity nest && nest.isEmpty()) {
                AnimalStats stats = AnimalContent.getStats(this.chicken);
                nest.layEgg(serverLevel, this.chicken, stats);
            }
            this.eggTimer = 0;
            this.nextStartTick = 200;
        }
    }

    @Override
    public void stop() {
        super.stop();
        this.eggTimer = 0;
    }
}
