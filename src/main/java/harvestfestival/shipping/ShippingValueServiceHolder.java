package harvestfestival.shipping;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;

final class ShippingValueServiceHolder {
    static final ShippingValueService DEFAULT = ShippingPrices.INSTANCE::price;

    private static final AtomicReference<ShippingValueService> ACTIVE = new AtomicReference<>(DEFAULT);

    private ShippingValueServiceHolder() {}

    static ShippingValueService get() {
        return ACTIVE.get();
    }

    static void set(ShippingValueService service) {
        ACTIVE.set(Objects.requireNonNull(service, "service"));
    }

    static void reset() {
        ACTIVE.set(DEFAULT);
    }
}
