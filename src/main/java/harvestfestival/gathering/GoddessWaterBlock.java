package harvestfestival.gathering;

import harvestfestival.core.GoddessContract;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import org.jspecify.annotations.Nullable;

/** Non-drainable Goddess Pond fluid block that summons or gifts the Harvest Goddess when items are tossed in. */
public final class GoddessWaterBlock extends LiquidBlock {
    public GoddessWaterBlock(FlowingFluid fluid, BlockBehaviour.Properties properties) {
        super(fluid, properties);
    }

    @Override
    public ItemStack pickupBlock(@Nullable LivingEntity user, LevelAccessor level, BlockPos pos, BlockState state) {
        return ItemStack.EMPTY;
    }

    @Override
    public Optional<SoundEvent> getPickupSound() {
        return Optional.empty();
    }

    @Override
    protected void entityInside(
            BlockState state,
            Level level,
            BlockPos pos,
            Entity entity,
            InsideBlockEffectApplier effectApplier,
            boolean isPrecise) {
        if (level.isClientSide()
                || !(level instanceof ServerLevel serverLevel)
                || !(entity instanceof ItemEntity itemEntity)
                || !itemEntity.isAlive()) {
            return;
        }
        ItemStack current = itemEntity.getItem();
        if (current.isEmpty()) {
            return;
        }
        ServerPlayer thrower = itemEntity.getOwner() instanceof ServerPlayer sp ? sp : null;
        GoddessContract.WaterOfferingResult result = GoddessContract.onItemInGoddessWater(
                serverLevel, itemEntity.getX(), itemEntity.getY(), itemEntity.getZ(), thrower, current);
        if (result.discardEntity()) {
            itemEntity.setItem(ItemStack.EMPTY);
            itemEntity.discard();
        }
    }
}
