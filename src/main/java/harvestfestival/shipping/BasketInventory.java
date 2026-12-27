package harvestfestival.shipping;

import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.neoforge.attachment.IAttachmentHolder;

/** Pure 27-slot shipping basket inventory helpers for ItemStack components, auto-collection, and bulk shipping. */
public final class BasketInventory {
    public static final int SIZE = 27;

    public record ShipResult(int itemCount, long totalGold) {
        public static final ShipResult EMPTY = new ShipResult(0, 0L);

        public boolean hasShipped() {
            return itemCount > 0;
        }
    }

    public record Summary(int totalItems, int occupiedSlots) {}

    private BasketInventory() {}

    public static boolean isBasketItem(ItemStack stack) {
        return stack != null && !stack.isEmpty() && stack.is(ShippingContent.BASKET_ITEM.get());
    }

    public static boolean isEligible(ItemStack stack, ShippingValueService prices) {
        if (stack == null || stack.isEmpty() || isBasketItem(stack)) {
            return false;
        }
        return prices.getSellValue(stack) > 0L;
    }

    public static NonNullList<ItemStack> loadFromItem(ItemStack basketStack) {
        NonNullList<ItemStack> items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
        if (basketStack == null || basketStack.isEmpty()) {
            return items;
        }
        ItemContainerContents contents = basketStack.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY);
        contents.copyInto(items);
        return items;
    }

    public static void saveToItem(ItemStack basketStack, NonNullList<ItemStack> items) {
        if (basketStack == null || basketStack.isEmpty()) {
            return;
        }
        boolean anyNonEmpty = false;
        for (ItemStack stack : items) {
            if (!stack.isEmpty()) {
                anyNonEmpty = true;
                break;
            }
        }
        if (!anyNonEmpty) {
            basketStack.remove(DataComponents.CONTAINER);
        } else {
            basketStack.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(items));
        }
    }

    public static Summary summarizeItem(ItemStack basketStack) {
        NonNullList<ItemStack> items = loadFromItem(basketStack);
        int totalItems = 0;
        int occupiedSlots = 0;
        for (ItemStack stack : items) {
            if (!stack.isEmpty()) {
                occupiedSlots++;
                totalItems += stack.getCount();
            }
        }
        return new Summary(totalItems, occupiedSlots);
    }

    /** Inserts eligible items into the 27-slot list (merging stacks first, then empty slots); returns leftover stack. */
    public static ItemStack insertIntoList(
            NonNullList<ItemStack> slots,
            ItemStack incoming,
            ShippingValueService prices) {
        if (!isEligible(incoming, prices)) {
            return incoming;
        }
        ItemStack remaining = incoming.copy();
        int maxStack = Math.max(1, remaining.getMaxStackSize());

        // Pass 1: merge into matching non-full stacks
        for (int i = 0; i < slots.size() && !remaining.isEmpty(); i++) {
            ItemStack existing = slots.get(i);
            if (!existing.isEmpty()
                    && existing.getCount() < maxStack
                    && ItemStack.isSameItemSameComponents(existing, remaining)) {
                int space = maxStack - existing.getCount();
                int move = Math.min(space, remaining.getCount());
                existing.grow(move);
                remaining.shrink(move);
            }
        }

        // Pass 2: fill empty slots
        for (int i = 0; i < slots.size() && !remaining.isEmpty(); i++) {
            if (slots.get(i).isEmpty()) {
                int move = Math.min(maxStack, remaining.getCount());
                slots.set(i, remaining.copyWithCount(move));
                remaining.shrink(move);
            }
        }

        return remaining.isEmpty() ? ItemStack.EMPTY : remaining;
    }

    /** Inserts eligible items directly into a basket ItemStack's container component; returns leftover stack. */
    public static ItemStack insertIntoItem(
            ItemStack basketStack,
            ItemStack incoming,
            ShippingValueService prices) {
        if (!isBasketItem(basketStack) || !isEligible(incoming, prices)) {
            return incoming;
        }
        NonNullList<ItemStack> slots = loadFromItem(basketStack);
        ItemStack remaining = insertIntoList(slots, incoming, prices);
        if (remaining.getCount() != incoming.getCount() || remaining.isEmpty()) {
            saveToItem(basketStack, slots);
        }
        return remaining;
    }

    /** Ships every eligible stack from a 27-slot list into the recipient's shipping queue and clears shipped slots. */
    public static ShipResult shipAllFromList(
            NonNullList<ItemStack> slots,
            IAttachmentHolder recipient,
            ShippingValueService prices) {
        int shippedItems = 0;
        long totalGold = 0L;
        for (int i = 0; i < slots.size(); i++) {
            ItemStack stack = slots.get(i);
            if (stack.isEmpty()) {
                continue;
            }
            long unitPrice = prices.getSellValue(stack);
            if (unitPrice <= 0L) {
                continue;
            }
            int count = stack.getCount();
            PlayerShipping.depositCommitted(recipient, stack.copyWithCount(1), unitPrice, count);
            shippedItems += count;
            totalGold += unitPrice * count;
            slots.set(i, ItemStack.EMPTY);
        }
        return shippedItems > 0 ? new ShipResult(shippedItems, totalGold) : ShipResult.EMPTY;
    }

    /** Unloads and ships every eligible item stored inside a basket ItemStack into the recipient's shipping queue. */
    public static ShipResult shipAllFromItem(
            ItemStack basketStack,
            IAttachmentHolder recipient,
            ShippingValueService prices) {
        if (!isBasketItem(basketStack)) {
            return ShipResult.EMPTY;
        }
        NonNullList<ItemStack> slots = loadFromItem(basketStack);
        ShipResult result = shipAllFromList(slots, recipient, prices);
        if (result.hasShipped()) {
            saveToItem(basketStack, slots);
        }
        return result;
    }
}
