package harvestfestival.animals;

import harvestfestival.core.HfTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;

/** BlockEntity storing poultry seed feed (max 100, +10 per item). */
public class FeederBlockEntity extends BlockEntity {
    public static final int MAX_FILL = 100;
    public static final int FILL_PER_ITEM = 10;

    private int fillAmount;
    private long lastProcessedCycle;

    public FeederBlockEntity(BlockPos pos, BlockState state) {
        super(AnimalContent.FEEDER_ENTITY.get(), pos, state);
    }

    public int fillAmount() {
        return this.fillAmount;
    }

    public void setFillAmount(int value) {
        int clamped = Math.max(0, Math.min(MAX_FILL, value));
        if (this.fillAmount != clamped) {
            this.fillAmount = clamped;
            setChanged();
            syncBlockState();
        }
    }

    public boolean canFill(ItemStack held) {
        return held != null
                && !held.isEmpty()
                && held.is(HfTags.ANIMAL_FOOD_SEED)
                && this.fillAmount + FILL_PER_ITEM <= MAX_FILL;
    }

    public boolean tryFill(ItemStack held) {
        if (!canFill(held)) {
            return false;
        }
        setFillAmount(this.fillAmount + FILL_PER_ITEM);
        return true;
    }

    public boolean feedAnimal(Animal animal) {
        return feedAnimal(animal, true);
    }

    public boolean feedAnimal(Animal animal, boolean withSound) {
        if (this.fillAmount <= 0 || animal == null || !AnimalContent.isManaged(animal)) {
            return false;
        }
        AnimalStats stats = AnimalContent.getStats(animal);
        if (!stats.species().isPoultry() || stats.hasEaten()) {
            return false;
        }
        AnimalStats.ActionOutcome outcome = stats.feed();
        if (!outcome.changed()) {
            return false;
        }
        setFillAmount(this.fillAmount - 1);
        AnimalContent.setStats(animal, outcome.stats());
        AnimalNetwork.syncToTracking(animal, outcome.stats());
        if (outcome.happinessDelta() != 0) {
            AnimalNetwork.broadcastHappiness(animal, outcome.happinessDelta());
        }
        if (withSound && animal.level() instanceof ServerLevel sl) {
            sl.playSound(
                    null,
                    animal.blockPosition(),
                    SoundEvents.GENERIC_EAT.value(),
                    SoundSource.NEUTRAL,
                    0.6F,
                    0.9F + animal.getRandom().nextFloat() * 0.2F);
        }
        return true;
    }

    public void newDay(ServerLevel level, long cycle) {
        if (cycle <= 0L || cycle <= this.lastProcessedCycle) {
            return;
        }
        this.lastProcessedCycle = cycle;
        setChanged();
        feedNearby(level);
    }

    public void feedNearby(ServerLevel level) {
        if (this.fillAmount <= 0) {
            return;
        }
        AABB box = new AABB(this.worldPosition).inflate(32.0D, 5.0D, 32.0D);
        for (Animal animal : level.getEntitiesOfClass(Animal.class, box, Animal::isAlive)) {
            if (this.fillAmount <= 0) {
                break;
            }
            feedAnimal(animal, false);
        }
    }

    private void syncBlockState() {
        Level lvl = this.level;
        if (lvl != null && !lvl.isClientSide()) {
            BlockState state = getBlockState();
            boolean shouldBeFilled = this.fillAmount > 0;
            BlockState next = state;
            if (state.getBlock() instanceof FeederBlock && state.getValue(FeederBlock.FILLED) != shouldBeFilled) {
                next = state.setValue(FeederBlock.FILLED, shouldBeFilled);
                lvl.setBlock(this.worldPosition, next, Block.UPDATE_ALL);
            }
            lvl.sendBlockUpdated(this.worldPosition, next, next, Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveCustomOnly(registries);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("fill_amount", this.fillAmount);
        output.putLong("last_processed_cycle", this.lastProcessedCycle);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.fillAmount = Math.max(0, Math.min(MAX_FILL, input.getIntOr("fill_amount", 0)));
        this.lastProcessedCycle = Math.max(0L, input.getLongOr("last_processed_cycle", 0L));
    }
}
