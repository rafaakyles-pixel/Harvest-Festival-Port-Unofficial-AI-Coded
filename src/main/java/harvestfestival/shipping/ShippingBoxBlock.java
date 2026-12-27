package harvestfestival.shipping;

import java.util.UUID;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import org.jspecify.annotations.Nullable;

public final class ShippingBoxBlock extends Block implements EntityBlock {
    public static final VoxelShape SHAPE = Shapes.box(0.0, 0.0, 0.0, 1.0, 0.6, 1.0);

    public ShippingBoxBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ShippingBoxBlockEntity(pos, state);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide() && placer instanceof ServerPlayer player
                && level.getBlockEntity(pos) instanceof ShippingBoxBlockEntity shippingBox) {
            shippingBox.setOwner(player.getUUID());
        }
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level,
            BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (player.isShiftKeyDown()) return InteractionResult.PASS;
        if (stack.getItem() instanceof BasketBlockItem) {
            BasketBlockItem.unloadToShippingBox(player, stack, level, pos);
            return InteractionResult.SUCCESS;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            PlayerShipping.deposit(serverPlayer, stack);
        }
        // Consume the interaction even for rejected items, as the original box does.
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity,
            InsideBlockEffectApplier effectApplier, boolean isPrecise) {
        if (level.isClientSide() || !(level instanceof ServerLevel serverLevel)
                || !(entity instanceof ItemEntity itemEntity) || !itemEntity.isAlive()) {
            return;
        }
        ItemStack current = itemEntity.getItem();
        if (current.isEmpty()) {
            return;
        }
        UUID throwerId = itemEntity.getOwner() instanceof ServerPlayer thrower ? thrower.getUUID() : null;
        UUID boxOwnerId = level.getBlockEntity(pos) instanceof ShippingBoxBlockEntity shippingBox
                ? shippingBox.owner() : null;
        ItemStack copy = current.copy();
        if (!collectDroppedUnit(throwerId, boxOwnerId,
                uuid -> serverLevel.getServer().getPlayerList().getPlayer(uuid),
                copy, ShippingValueService.get())) {
            return;
        }
        if (copy.isEmpty()) {
            itemEntity.setItem(ItemStack.EMPTY);
            itemEntity.discard();
        } else {
            itemEntity.setItem(copy);
        }
    }

    public static <T> @Nullable T resolveDropRecipient(@Nullable UUID throwerId, @Nullable UUID boxOwnerId,
            Function<UUID, @Nullable T> onlineLookup) {
        if (throwerId != null) {
            T thrower = onlineLookup.apply(throwerId);
            if (thrower != null) {
                return thrower;
            }
        }
        return boxOwnerId != null ? onlineLookup.apply(boxOwnerId) : null;
    }

    public static <T extends IAttachmentHolder> boolean collectDroppedUnit(@Nullable UUID throwerId,
            @Nullable UUID boxOwnerId, Function<UUID, @Nullable T> onlineLookup, ItemStack stack,
            ShippingValueService prices) {
        T recipient = resolveDropRecipient(throwerId, boxOwnerId, onlineLookup);
        if (recipient == null) {
            return false;
        }
        return PlayerShipping.depositInto(recipient, stack, prices);
    }
}
