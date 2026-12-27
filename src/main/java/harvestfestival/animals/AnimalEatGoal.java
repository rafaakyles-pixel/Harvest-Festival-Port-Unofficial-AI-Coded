package harvestfestival.animals;

import harvestfestival.core.HfTags;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.MoveToBlockGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** AI goal guiding hungry managed animals to troughs, feeding trays, or nearby grass (livestock). */
public class AnimalEatGoal extends MoveToBlockGoal {
    private static final int SEARCH_RANGE = 16;
    private static final int VERTICAL_RANGE = 2;
    private static final int EAT_WAIT_TICKS = 50;

    private final Animal animal;
    private int eatTimer;

    public AnimalEatGoal(Animal animal) {
        super(animal, 0.8D, SEARCH_RANGE, VERTICAL_RANGE);
        this.animal = animal;
        setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (!AnimalContent.isManaged(this.animal)) {
            return false;
        }
        AnimalStats stats = AnimalContent.getStats(this.animal);
        if (stats.hasEaten() || stats.hasDied()) {
            return false;
        }
        return super.canUse();
    }

    @Override
    public boolean canContinueToUse() {
        if (!AnimalContent.isManaged(this.animal) || AnimalContent.getStats(this.animal).hasEaten()) {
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
        if (AnimalContent.isManaged(this.animal) && AnimalContent.getStats(this.animal).species().isLivestock()) {
            return 2.0D;
        }
        return 1.5D;
    }

    @Override
    protected boolean isValidTarget(LevelReader level, BlockPos pos) {
        if (!AnimalContent.isManaged(this.animal)) {
            return false;
        }
        AnimalStats stats = AnimalContent.getStats(this.animal);
        BlockState state = level.getBlockState(pos);
        if (stats.species().isLivestock()) {
            if (state.getBlock() instanceof TroughBlock && level.getBlockEntity(pos) instanceof TroughBlockEntity trough) {
                return trough.master().fillAmount() > 0;
            }
            if (state.is(HfTags.ANIMAL_EDIBLE_GRASS)) {
                return true;
            }
        } else if (stats.species().isPoultry()) {
            if (state.getBlock() instanceof FeederBlock && level.getBlockEntity(pos) instanceof FeederBlockEntity feeder) {
                return feeder.fillAmount() > 0;
            }
        }
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        if (!isReachedTarget() || !(this.animal.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        this.animal.getLookControl().setLookAt(
                this.blockPos.getX() + 0.5D,
                this.blockPos.getY() + 0.5D,
                this.blockPos.getZ() + 0.5D);
        if (this.eatTimer <= 0) {
            this.eatTimer = EAT_WAIT_TICKS;
        } else {
            this.eatTimer--;
        }
        if (this.eatTimer <= 0) {
            eatAt(serverLevel, this.blockPos);
            this.eatTimer = 0;
            this.nextStartTick = 20;
        }
    }

    private void eatAt(ServerLevel level, BlockPos pos) {
        if (!AnimalContent.isManaged(this.animal)) {
            return;
        }
        AnimalStats stats = AnimalContent.getStats(this.animal);
        if (stats.hasEaten()) {
            return;
        }
        BlockState state = level.getBlockState(pos);
        if (stats.species().isLivestock()) {
            if (level.getBlockEntity(pos) instanceof TroughBlockEntity trough) {
                trough.feedAnimal(this.animal, true);
                return;
            }
            if (state.is(HfTags.ANIMAL_EDIBLE_GRASS)) {
                feedAndSync(stats);
                level.levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, pos, Block.getId(state));
                level.removeBlock(pos, false);
                if (state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) {
                    BlockPos other = state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.LOWER
                            ? pos.above()
                            : pos.below();
                    if (level.getBlockState(other).is(HfTags.ANIMAL_EDIBLE_GRASS)) {
                        level.removeBlock(other, false);
                    }
                }
            }
        } else if (stats.species().isPoultry()) {
            if (level.getBlockEntity(pos) instanceof FeederBlockEntity feeder) {
                feeder.feedAnimal(this.animal, true);
            }
        }
    }

    private void feedAndSync(AnimalStats stats) {
        AnimalStats.ActionOutcome outcome = stats.feed();
        if (outcome.changed()) {
            AnimalContent.setStats(this.animal, outcome.stats());
            AnimalNetwork.syncToTracking(this.animal, outcome.stats());
            if (outcome.happinessDelta() != 0) {
                AnimalNetwork.broadcastHappiness(this.animal, outcome.happinessDelta());
            }
        }
    }

    @Override
    public void stop() {
        super.stop();
        this.eatTimer = 0;
    }
}
