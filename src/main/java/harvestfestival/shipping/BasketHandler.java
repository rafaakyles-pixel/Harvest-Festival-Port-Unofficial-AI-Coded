package harvestfestival.shipping;

import harvestfestival.core.BasketContract;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.TriState;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;

/** Auto-collects shippable items picked up from the ground or harvested into any Basket carried by the player. */
public final class BasketHandler {
    private BasketHandler() {}

    public static void register() {
        BasketContract.register(bridge());
        NeoForge.EVENT_BUS.addListener(BasketHandler::onItemPickup);
    }

    public static BasketContract.Bridge bridge() {
        return new BasketContract.Bridge() {
            @Override
            public boolean hasBasket(Player player) {
                return BasketHandler.hasBasket(player);
            }

            @Override
            public ItemStack tryAutoStore(Player player, ItemStack stack) {
                return BasketHandler.tryAutoStore(player, stack);
            }
        };
    }

    public static boolean hasBasket(Player player) {
        if (player == null) {
            return false;
        }
        return hasBasketInStacks(carriedStacks(player));
    }

    public static boolean hasBasketInStacks(List<ItemStack> inventoryStacks) {
        for (ItemStack stack : inventoryStacks) {
            if (BasketInventory.isBasketItem(stack)) {
                return true;
            }
        }
        return false;
    }

    public static ItemStack tryAutoStore(Player player, ItemStack incoming) {
        if (player == null || incoming == null || incoming.isEmpty()) {
            return incoming == null ? ItemStack.EMPTY : incoming;
        }
        ItemStack remaining = tryAutoStoreIntoStacks(carriedStacks(player), incoming, ShippingValueService.get());
        if (remaining.getCount() != incoming.getCount() || remaining.isEmpty()) {
            player.getInventory().setChanged();
        }
        return remaining;
    }

    /** Inserts eligible items across all carried baskets in order (hotbar, offhand, main inventory); returns leftover. */
    public static ItemStack tryAutoStoreIntoStacks(
            List<ItemStack> inventoryStacks,
            ItemStack incoming,
            ShippingValueService prices) {
        if (!BasketInventory.isEligible(incoming, prices)) {
            return incoming;
        }
        ItemStack remaining = incoming.copy();
        for (ItemStack candidate : inventoryStacks) {
            if (remaining.isEmpty()) {
                break;
            }
            if (BasketInventory.isBasketItem(candidate)) {
                remaining = BasketInventory.insertIntoItem(candidate, remaining, prices);
            }
        }
        return remaining;
    }

    /** Order: selected/hotbar (0..8), offhand (40), then main inventory (9..35). */
    private static List<ItemStack> carriedStacks(Player player) {
        Inventory inv = player.getInventory();
        List<ItemStack> stacks = new ArrayList<>(37);
        for (int i = 0; i < 9; i++) {
            stacks.add(inv.getItem(i));
        }
        stacks.add(inv.getItem(Inventory.SLOT_OFFHAND));
        for (int i = 9; i < 36; i++) {
            stacks.add(inv.getItem(i));
        }
        return stacks;
    }

    private static void onItemPickup(ItemEntityPickupEvent.Pre event) {
        Player player = event.getPlayer();
        ItemEntity itemEntity = event.getItemEntity();
        if (player == null || player.level().isClientSide() || player.isSpectator()
                || event.canPickup().isFalse() || !itemEntity.isAlive()) {
            return;
        }
        if (itemEntity.hasPickUpDelay()) {
            return;
        }
        if (itemEntity.getTarget() != null && !itemEntity.getTarget().equals(player.getUUID())) {
            return;
        }
        ItemStack stack = itemEntity.getItem();
        if (stack.isEmpty() || !hasBasket(player)) {
            return;
        }
        int originalCount = stack.getCount();
        ItemStack remaining = tryAutoStore(player, stack);
        int absorbed = originalCount - remaining.getCount();
        if (absorbed <= 0) {
            return;
        }
        player.take(itemEntity, absorbed);
        if (remaining.isEmpty()) {
            itemEntity.setItem(ItemStack.EMPTY);
            itemEntity.discard();
            event.setCanPickup(TriState.FALSE);
        } else {
            itemEntity.setItem(remaining);
        }
    }
}
