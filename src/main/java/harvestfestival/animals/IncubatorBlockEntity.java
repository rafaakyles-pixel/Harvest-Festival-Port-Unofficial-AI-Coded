package harvestfestival.animals;

import harvestfestival.core.SizeableContract;
import harvestfestival.core.SizeableSize;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** BlockEntity incubating a single HF egg over 7 days and hatching 1..3 chicks. */
public class IncubatorBlockEntity extends BlockEntity {
    public static final int INCUBATION_DAYS = 7;

    private int daysRemaining;
    private Optional<SizeableSize> eggSize = Optional.empty();
    private int relationship;
    private long lastProcessedCycle;

    public IncubatorBlockEntity(BlockPos pos, BlockState state) {
        super(AnimalContent.INCUBATOR_ENTITY.get(), pos, state);
    }

    public int daysRemaining() {
        return this.daysRemaining;
    }

    public Optional<SizeableSize> eggSize() {
        return this.eggSize;
    }

    public int relationship() {
        return this.relationship;
    }

    public boolean isFilled() {
        return this.daysRemaining > 0;
    }

    /** Exact chick count roll from TileIncubator.getBabyAmount() (1..3). */
    public static int rollChickCount(SizeableSize size, RandomSource random) {
        int amount = 1;
        if (size == SizeableSize.MEDIUM && random.nextInt(20) == 0) {
            amount++;
        }
        if (size == SizeableSize.LARGE && random.nextInt(10) == 0) {
            amount++;
        }
        if (size == SizeableSize.LARGE && random.nextInt(50) == 0) {
            amount++;
        }
        return amount;
    }

    public boolean canInsertEgg(ItemStack held) {
        return !isFilled() && held != null && !held.isEmpty() && held.is(AnimalContent.EGG.get());
    }

    public boolean tryInsertEgg(ItemStack held) {
        if (!canInsertEgg(held)) {
            return false;
        }
        this.eggSize = Optional.of(SizeableContract.getSize(held));
        this.relationship = Math.max(0, held.getOrDefault(AnimalContent.EGG_RELATIONSHIP.get(), 0));
        this.daysRemaining = INCUBATION_DAYS;
        setChanged();
        syncBlockState();
        return true;
    }

    public boolean newDay(ServerLevel level, long cycle) {
        if (cycle <= 0L || cycle <= this.lastProcessedCycle) {
            return false;
        }
        this.lastProcessedCycle = cycle;
        if (this.daysRemaining <= 0) {
            setChanged();
            return false;
        }
        this.daysRemaining--;
        boolean hatched = false;
        if (this.daysRemaining == 0) {
            SizeableSize size = this.eggSize.orElse(SizeableSize.SMALL);
            int count = rollChickCount(size, level.getRandom());
            for (int i = 0; i < count; i++) {
                HfChickenEntity chick = new HfChickenEntity(AnimalContent.CHICKEN.get(), level);
                chick.setPos(
                        this.worldPosition.getX() + 0.5D,
                        this.worldPosition.getY() + 1.0D + level.getRandom().nextDouble() * 0.25D,
                        this.worldPosition.getZ() + 0.5D);
                chick.setAge(AnimalStats.BABY_SPAWN_AGE_TICKS);
                AnimalStats stats = AnimalStats.createDefault(AnimalSpecies.CHICKEN, null)
                        .copyHappinessFrom(this.relationship, 50.0D);
                AnimalContent.setStats(chick, stats);
                chick.setPersistenceRequired();
                level.addFreshEntity(chick);
            }
            this.eggSize = Optional.empty();
            this.relationship = 0;
            hatched = true;
        }
        setChanged();
        syncBlockState();
        return hatched;
    }

    private void syncBlockState() {
        Level lvl = this.level;
        if (lvl != null && !lvl.isClientSide()) {
            BlockState state = getBlockState();
            BlockState next = state;
            if (state.getBlock() instanceof IncubatorBlock) {
                IncubatorBlock.FillState fillState = this.daysRemaining > 0
                        ? IncubatorBlock.FillState.fromSize(this.eggSize.orElse(SizeableSize.SMALL))
                        : IncubatorBlock.FillState.EMPTY;
                if (state.getValue(IncubatorBlock.FILL) != fillState) {
                    next = state.setValue(IncubatorBlock.FILL, fillState);
                    lvl.setBlock(this.worldPosition, next, Block.UPDATE_ALL);
                }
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
        output.putInt("days_remaining", this.daysRemaining);
        output.putInt("relationship", this.relationship);
        output.putLong("last_processed_cycle", this.lastProcessedCycle);
        output.storeNullable("size", SizeableSize.CODEC, this.eggSize.orElse(null));
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.daysRemaining = Math.max(0, Math.min(INCUBATION_DAYS, input.getIntOr("days_remaining", 0)));
        this.relationship = Math.max(0, input.getIntOr("relationship", 0));
        this.lastProcessedCycle = Math.max(0L, input.getLongOr("last_processed_cycle", 0L));
        this.eggSize = input.read("size", SizeableSize.CODEC);
    }
}
