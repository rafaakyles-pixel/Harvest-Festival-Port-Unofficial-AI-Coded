package harvestfestival.shipping;

import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** 27-slot menu for {@link BasketBlockEntity} or a held {@link BasketBlockItem}, filtering to shippable items only. */
public final class BasketMenu extends AbstractContainerMenu {
    public static final int NO_LOCKED_SLOT = -1;
    public static final int BASKET_SLOTS = BasketInventory.SIZE;
    public static final int PLAYER_INV_TOP = 86;
    public static final int HOTBAR_TOP = 144;

    private final Container basketContainer;
    private final int lockedPlayerSlot;
    private final ShippingValueService prices;

    /** Client-side factory invoked via {@code IMenuTypeExtension}. */
    public static BasketMenu fromNetwork(int containerId, Inventory playerInventory, RegistryFriendlyByteBuf buf) {
        int lockedSlot = buf.readVarInt();
        return new BasketMenu(containerId, playerInventory, new SimpleContainer(BASKET_SLOTS), lockedSlot, ShippingValueService.get());
    }

    public static BasketMenu forBlock(int containerId, Inventory playerInventory, Container blockContainer) {
        return new BasketMenu(containerId, playerInventory, blockContainer, NO_LOCKED_SLOT, ShippingValueService.get());
    }

    public static BasketMenu forHeldItem(int containerId, Inventory playerInventory, int lockedPlayerSlot) {
        return forHeldItem(containerId, playerInventory, lockedPlayerSlot, ShippingValueService.get());
    }

    public static BasketMenu forHeldItem(
            int containerId,
            Inventory playerInventory,
            int lockedPlayerSlot,
            ShippingValueService prices) {
        return new BasketMenu(
                containerId,
                playerInventory,
                new HeldBasketContainer(playerInventory, lockedPlayerSlot, prices),
                lockedPlayerSlot,
                prices);
    }

    public BasketMenu(
            int containerId,
            Inventory playerInventory,
            Container basketContainer,
            int lockedPlayerSlot,
            ShippingValueService prices) {
        super(ShippingContent.BASKET_MENU.get(), containerId);
        checkContainerSize(basketContainer, BASKET_SLOTS);
        this.basketContainer = basketContainer;
        this.lockedPlayerSlot = lockedPlayerSlot;
        this.prices = prices;
        basketContainer.startOpen(playerInventory.player);

        // 3x9 basket slots matching original basket.png (x = 8 + col*18, y = 18 + row*18)
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                int index = col + row * 9;
                addSlot(new BasketSlot(basketContainer, index, 8 + col * 18, 18 + row * 18, prices));
            }
        }

        // 3x9 player inventory (y = 86, matching ContainerBase.bindPlayerInventory(inv, 2))
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                int invIndex = col + (row + 1) * 9;
                addSlot(new PlayerInventorySlot(playerInventory, invIndex, 8 + col * 18, PLAYER_INV_TOP + row * 18, lockedPlayerSlot));
            }
        }

        // 1x9 player hotbar (y = 144)
        for (int col = 0; col < 9; col++) {
            addSlot(new PlayerInventorySlot(playerInventory, col, 8 + col * 18, HOTBAR_TOP, lockedPlayerSlot));
        }
    }

    public int lockedPlayerSlot() {
        return lockedPlayerSlot;
    }

    @Override
    public boolean stillValid(Player player) {
        return basketContainer.stillValid(player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        if (slotIndex < 0 || slotIndex >= slots.size()) {
            return ItemStack.EMPTY;
        }
        Slot slot = slots.get(slotIndex);
        if (slot == null || !slot.hasItem() || !slot.mayPickup(player)) {
            return ItemStack.EMPTY;
        }
        ItemStack current = slot.getItem();
        ItemStack original = current.copy();
        int playerStart = BASKET_SLOTS;
        int hotbarStart = BASKET_SLOTS + 27;
        int totalSlots = slots.size();

        if (slotIndex < BASKET_SLOTS) {
            if (!moveItemStackTo(current, playerStart, totalSlots, true)) {
                return ItemStack.EMPTY;
            }
        } else if (BasketInventory.isEligible(current, prices)) {
            if (!moveItemStackTo(current, 0, BASKET_SLOTS, false)) {
                return ItemStack.EMPTY;
            }
        } else if (slotIndex < hotbarStart) {
            if (!moveItemStackTo(current, hotbarStart, totalSlots, false)) {
                return ItemStack.EMPTY;
            }
        } else {
            if (!moveItemStackTo(current, playerStart, hotbarStart, false)) {
                return ItemStack.EMPTY;
            }
        }

        if (current.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        if (current.getCount() == original.getCount()) {
            return ItemStack.EMPTY;
        }
        slot.onTake(player, current);
        return original;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        basketContainer.stopOpen(player);
    }

    private static final class BasketSlot extends Slot {
        private final ShippingValueService prices;

        BasketSlot(Container container, int index, int x, int y, ShippingValueService prices) {
            super(container, index, x, y);
            this.prices = prices;
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return BasketInventory.isEligible(stack, prices);
        }
    }

    private static final class PlayerInventorySlot extends Slot {
        private final int lockedPlayerSlot;

        PlayerInventorySlot(Inventory inventory, int index, int x, int y, int lockedPlayerSlot) {
            super(inventory, index, x, y);
            this.lockedPlayerSlot = lockedPlayerSlot;
        }

        @Override
        public boolean mayPickup(Player player) {
            if (lockedPlayerSlot != NO_LOCKED_SLOT && getSlotIndex() == lockedPlayerSlot) {
                return false;
            }
            // Match original ContainerBasket: prevent picking up the held basket while editing it.
            if (lockedPlayerSlot != NO_LOCKED_SLOT && BasketInventory.isBasketItem(getItem())) {
                return false;
            }
            return super.mayPickup(player);
        }
    }

    /** Live container syncing directly with {@code DataComponents.CONTAINER} on the held {@link BasketBlockItem}. */
    static final class HeldBasketContainer implements Container {
        private final Inventory playerInventory;
        private final int slotIndex;
        private final ShippingValueService prices;
        private final NonNullList<ItemStack> items;

        HeldBasketContainer(Inventory playerInventory, int slotIndex, ShippingValueService prices) {
            this.playerInventory = playerInventory;
            this.slotIndex = slotIndex;
            this.prices = prices;
            this.items = BasketInventory.loadFromItem(basketStack());
        }

        private ItemStack basketStack() {
            if (slotIndex < 0) {
                return ItemStack.EMPTY;
            }
            return playerInventory.getItem(slotIndex);
        }

        @Override
        public int getContainerSize() {
            return BASKET_SLOTS;
        }

        @Override
        public boolean isEmpty() {
            for (ItemStack stack : items) {
                if (!stack.isEmpty()) {
                    return false;
                }
            }
            return true;
        }

        @Override
        public ItemStack getItem(int slot) {
            return items.get(slot);
        }

        @Override
        public ItemStack removeItem(int slot, int amount) {
            ItemStack removed = ContainerHelper.removeItem(items, slot, amount);
            if (!removed.isEmpty()) {
                setChanged();
            }
            return removed;
        }

        @Override
        public ItemStack removeItemNoUpdate(int slot) {
            return ContainerHelper.takeItem(items, slot);
        }

        @Override
        public void setItem(int slot, ItemStack stack) {
            items.set(slot, stack);
            stack.limitSize(getMaxStackSize(stack));
            setChanged();
        }

        @Override
        public boolean canPlaceItem(int slot, ItemStack stack) {
            return BasketInventory.isEligible(stack, prices);
        }

        @Override
        public void setChanged() {
            ItemStack held = basketStack();
            if (BasketInventory.isBasketItem(held)) {
                BasketInventory.saveToItem(held, items);
                playerInventory.setChanged();
            }
        }

        @Override
        public boolean stillValid(Player player) {
            return BasketInventory.isBasketItem(basketStack());
        }

        @Override
        public void stopOpen(net.minecraft.world.entity.ContainerUser user) {
            setChanged();
        }

        @Override
        public void clearContent() {
            items.clear();
            setChanged();
        }
    }
}
