package harvestfestival.shipping;

import net.minecraft.world.item.ItemStack;

/** Replaceable Level 2 service bridge for resolving item shipping sell values. */
@FunctionalInterface
public interface ShippingValueService {
    long getSellValue(ItemStack stack);

    static ShippingValueService get() {
        return ShippingValueServiceHolder.get();
    }

    static ShippingValueService defaultService() {
        return ShippingValueServiceHolder.DEFAULT;
    }

    static void register(ShippingValueService service) {
        ShippingValueServiceHolder.set(service);
    }

    static void reset() {
        ShippingValueServiceHolder.reset();
    }
}
