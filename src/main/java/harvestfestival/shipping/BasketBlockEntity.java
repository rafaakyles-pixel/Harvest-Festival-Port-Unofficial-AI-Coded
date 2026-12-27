package harvestfestival.shipping;

import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.attachment.IAttachmentHolder;

/** 27-slot block entity backing {@link BasketBlock}, preserving contents via {@code DataComponents.CONTAINER} when broken. */
public final class BasketBlockEntity extends BaseContainerBlockEntity {
    private static final Component DEFAULT_NAME = Component.translatable("block.harvestfestival.basket");

    private NonNullList<ItemStack> items = NonNullList.withSize(BasketInventory.SIZE, ItemStack.EMPTY);

    public BasketBlockEntity(BlockPos pos, BlockState state) {
        super(ShippingContent.BASKET_ENTITY.get(), pos, state);
    }

    @Override
    public int getContainerSize() {
        return BasketInventory.SIZE;
    }

    @Override
    protected Component getDefaultName() {
        return DEFAULT_NAME;
    }

    @Override
    protected NonNullList<ItemStack> getItems() {
        return items;
    }

    @Override
    protected void setItems(NonNullList<ItemStack> items) {
        this.items = items;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return BasketInventory.isEligible(stack, ShippingValueService.get());
    }

    /** Do not scatter contents on removal; contents stay preserved on the dropped basket item via DataComponents.CONTAINER. */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {}

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        ContainerHelper.saveAllItems(output, items, false);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        items = NonNullList.withSize(BasketInventory.SIZE, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(input, items);
    }

    @Override
    protected AbstractContainerMenu createMenu(int containerId, Inventory playerInventory) {
        return BasketMenu.forBlock(containerId, playerInventory, this);
    }

    public BasketInventory.ShipResult shipAllTo(IAttachmentHolder recipient, ShippingValueService prices) {
        BasketInventory.ShipResult result = BasketInventory.shipAllFromList(items, recipient, prices);
        if (result.hasShipped()) {
            setChanged();
        }
        return result;
    }
}
