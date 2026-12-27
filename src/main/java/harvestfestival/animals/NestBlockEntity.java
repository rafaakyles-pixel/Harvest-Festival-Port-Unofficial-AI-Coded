package harvestfestival.animals;

import harvestfestival.core.SizeableContract;
import harvestfestival.core.SizeableSize;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** BlockEntity holding a laid HF egg and the mother's relationship value. */
public class NestBlockEntity extends BlockEntity {
    private ItemStack drop = ItemStack.EMPTY;
    private Optional<SizeableSize> eggSize = Optional.empty();
    private int relationship;

    public NestBlockEntity(BlockPos pos, BlockState state) {
        super(AnimalContent.NEST_ENTITY.get(), pos, state);
    }

    public boolean isEmpty() {
        return this.drop.isEmpty();
    }

    public ItemStack drop() {
        return this.drop;
    }

    public Optional<SizeableSize> eggSize() {
        return this.eggSize;
    }

    public int relationship() {
        return this.relationship;
    }

    /** Exact mother relationship quantization from BlockTray.java:100. */
    public static int quantizeRelationship(int relationship) {
        return Math.max(0, relationship - (relationship % 2500));
    }

    public void setEgg(ItemStack egg, int motherRelationship) {
        this.drop = egg == null ? ItemStack.EMPTY : egg.copyWithCount(1);
        this.eggSize = this.drop.isEmpty() ? Optional.empty() : Optional.of(SizeableContract.getSize(this.drop));
        this.relationship = Math.max(0, motherRelationship);
        setChanged();
        syncBlockState();
    }

    public ItemStack takeEgg() {
        if (this.drop.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack result = this.drop.copy();
        result.set(AnimalContent.EGG_RELATIONSHIP.get(), quantizeRelationship(this.relationship));
        clear();
        return result;
    }

    public void clear() {
        this.drop = ItemStack.EMPTY;
        this.eggSize = Optional.empty();
        this.relationship = 0;
        setChanged();
        syncBlockState();
    }

    public boolean layEgg(ServerLevel level, Animal chicken, AnimalStats stats) {
        if (!isEmpty() || chicken == null || stats == null || !stats.canProduce() || !stats.hasEaten()) {
            return false;
        }
        ItemStack egg = SizeableProductItem.createStack(
                AnimalContent.EGG.get(), stats.rollProductSize(chicken.getRandom()), 1);
        setEgg(egg, stats.happiness());
        AnimalStats updated = stats.recordProduced(1);
        AnimalContent.setStats(chicken, updated);
        AnimalNetwork.syncToTracking(chicken, updated);
        level.playSound(
                null, this.worldPosition, SoundEvents.CHICKEN_EGG, SoundSource.NEUTRAL,
                1.0F, (chicken.getRandom().nextFloat() - chicken.getRandom().nextFloat()) * 0.2F + 1.0F);
        return true;
    }

    private void syncBlockState() {
        Level lvl = this.level;
        if (lvl != null && !lvl.isClientSide()) {
            BlockState state = getBlockState();
            BlockState next = state;
            if (state.getBlock() instanceof NestBlock) {
                NestBlock.EggState eggState =
                        this.eggSize.map(NestBlock.EggState::fromSize).orElse(NestBlock.EggState.EMPTY);
                if (state.getValue(NestBlock.EGG) != eggState) {
                    next = state.setValue(NestBlock.EGG, eggState);
                    lvl.setBlock(this.worldPosition, next, Block.UPDATE_ALL);
                }
            }
            lvl.sendBlockUpdated(this.worldPosition, next, next, Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (this.level != null && !this.level.isClientSide() && !isEmpty()) {
            ItemStack egg = takeEgg();
            if (!egg.isEmpty()) {
                Containers.dropItemStack(this.level, pos.getX() + 0.5D, pos.getY() + 0.25D, pos.getZ() + 0.5D, egg);
            }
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
        output.putInt("relationship", this.relationship);
        output.storeNullable("size", SizeableSize.CODEC, this.eggSize.orElse(null));
        if (!this.drop.isEmpty()) {
            output.store("drop", ItemStack.OPTIONAL_CODEC, this.drop);
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.relationship = Math.max(0, input.getIntOr("relationship", 0));
        this.eggSize = input.read("size", SizeableSize.CODEC);
        this.drop = input.read("drop", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
    }
}
