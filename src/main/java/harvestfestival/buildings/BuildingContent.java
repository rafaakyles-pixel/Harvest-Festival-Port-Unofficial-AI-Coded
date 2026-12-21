package harvestfestival.buildings;

import harvestfestival.core.HfCore;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Registry definitions, data components, and tags for Harvest Festival buildings. */
public final class BuildingContent {
    private static final DeferredRegister<DataComponentType<?>> COMPONENTS =
            DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, HfCore.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(HfCore.MOD_ID);

    public static final Supplier<DataComponentType<Identifier>> BUILDING_ID = COMPONENTS.register(
            "building_id",
            () -> DataComponentType.<Identifier>builder()
                    .persistent(Identifier.CODEC)
                    .networkSynchronized(Identifier.STREAM_CODEC)
                    .build());

    public static final DeferredItem<BlueprintItem> BLUEPRINT = ITEMS.registerItem(
            "blueprint",
            BlueprintItem::new,
            props -> props.stacksTo(1));

    public static final TagKey<Block> PROTECTED_BLOCKS = TagKey.create(
            Registries.BLOCK, Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "building_protected"));

    private BuildingContent() {}

    public static void register(IEventBus modBus) {
        COMPONENTS.register(modBus);
        ITEMS.register(modBus);
    }
}
