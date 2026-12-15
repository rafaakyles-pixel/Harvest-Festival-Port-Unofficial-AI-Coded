package harvestfestival.shipping;

import harvestfestival.core.HfCore;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ShippingContent {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(HfCore.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(HfCore.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, HfCore.MOD_ID);
    public static final DeferredBlock<ShippingBoxBlock> SHIPPING_BOX = BLOCKS.registerBlock(
            "shipping_box", ShippingBoxBlock::new,
            properties -> properties.strength(1.5F).sound(SoundType.WOOD).noOcclusion());
    public static final Supplier<BlockEntityType<ShippingBoxBlockEntity>> SHIPPING_BOX_ENTITY =
            BLOCK_ENTITIES.register("shipping_box", () -> new BlockEntityType<>(
                    ShippingBoxBlockEntity::new, SHIPPING_BOX.get()));

    static {
        ITEMS.registerSimpleBlockItem(SHIPPING_BOX);
    }

    private ShippingContent() {}

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        modBus.addListener(ShippingContent::registerCapabilities);
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.Item.BLOCK, SHIPPING_BOX_ENTITY.get(),
                (entity, side) -> entity.itemHandler());
    }
}
