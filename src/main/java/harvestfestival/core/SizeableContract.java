package harvestfestival.core;

import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Shared DataComponent contract for sizeable products without coupling shipping/core to animals. */
public final class SizeableContract {
    private static final DeferredRegister<DataComponentType<?>> COMPONENTS =
            DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, HfCore.MOD_ID);

    public static final Supplier<DataComponentType<SizeableSize>> SIZE = COMPONENTS.register(
            "size",
            () -> DataComponentType.<SizeableSize>builder()
                    .persistent(SizeableSize.CODEC)
                    .networkSynchronized(SizeableSize.STREAM_CODEC)
                    .build());

    private SizeableContract() {}

    public static void register(IEventBus modBus) {
        COMPONENTS.register(modBus);
    }

    public static Optional<SizeableSize> getOptionalSize(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return Optional.empty();
        }
        return Optional.ofNullable(stack.get(SIZE.get()));
    }

    public static SizeableSize getSize(ItemStack stack) {
        return getOptionalSize(stack).orElse(SizeableSize.SMALL);
    }

    public static boolean hasSize(ItemStack stack) {
        return stack != null && !stack.isEmpty() && stack.has(SIZE.get());
    }

    public static ItemStack withSize(ItemStack stack, SizeableSize size) {
        if (stack == null || stack.isEmpty()) {
            return ItemStack.EMPTY;
        }
        stack.set(SIZE.get(), size != null ? size : SizeableSize.SMALL);
        return stack;
    }
}
