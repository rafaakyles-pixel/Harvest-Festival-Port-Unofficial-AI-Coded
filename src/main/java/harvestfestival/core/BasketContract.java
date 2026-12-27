package harvestfestival.core;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Decoupled bridge allowing crops and gathering to interact with a player's shipping basket without cyclic DAG edges. */
public final class BasketContract {
    public interface Bridge {
        boolean hasBasket(Player player);

        /** Attempts to auto-store eligible items into the player's basket(s), returning any leftover stack. */
        ItemStack tryAutoStore(Player player, ItemStack stack);
    }

    private static final Bridge NO_OP = new Bridge() {
        @Override
        public boolean hasBasket(Player player) {
            return false;
        }

        @Override
        public ItemStack tryAutoStore(Player player, ItemStack stack) {
            return stack;
        }
    };

    private static final AtomicReference<Bridge> BRIDGE = new AtomicReference<>(NO_OP);

    private BasketContract() {}

    public static void register(Bridge bridge) {
        BRIDGE.set(Objects.requireNonNull(bridge, "bridge"));
    }

    public static void reset() {
        BRIDGE.set(NO_OP);
    }

    public static boolean hasBasket(Player player) {
        return player != null && BRIDGE.get().hasBasket(player);
    }

    public static ItemStack tryAutoStore(Player player, ItemStack stack) {
        if (player == null || stack == null || stack.isEmpty()) {
            return stack == null ? ItemStack.EMPTY : stack;
        }
        return BRIDGE.get().tryAutoStore(player, stack);
    }
}
