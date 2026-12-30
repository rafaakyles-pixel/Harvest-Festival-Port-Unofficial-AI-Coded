package harvestfestival.tools;

import harvestfestival.core.HfCore;
import harvestfestival.core.SickleContract;
import harvestfestival.core.SmashableContract;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.SoundType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jspecify.annotations.Nullable;

public final class ToolContent {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(HfCore.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(HfCore.MOD_ID);
    private static final DeferredRegister<DataComponentType<?>> COMPONENTS =
            DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, HfCore.MOD_ID);
    private static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(Registries.SOUND_EVENT, HfCore.MOD_ID);
    public static final DeferredHolder<SoundEvent, SoundEvent> SMASH_WOOD_SOUND = SOUNDS.register(
            "smash_wood", () -> SoundEvent.createVariableRangeEvent(
                    Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "smash_wood")));
    public static final DeferredHolder<SoundEvent, SoundEvent> SMASH_ROCK_SOUND = SOUNDS.register(
            "smash_rock", () -> SoundEvent.createVariableRangeEvent(
                    Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "smash_rock")));
    public static final DeferredHolder<SoundEvent, SoundEvent> TREE_CHOP_SOUND = SOUNDS.register(
            "tree_chop", () -> SoundEvent.createVariableRangeEvent(
                    Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "tree_chop")));
    public static final DeferredHolder<SoundEvent, SoundEvent> TREE_FALL_SOUND = SOUNDS.register(
            "tree_fall", () -> SoundEvent.createVariableRangeEvent(
                    Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "tree_fall")));
    public static final DeferredHolder<SoundEvent, SoundEvent> BLESSING_SOUND = SOUNDS.register(
            "blessing", () -> SoundEvent.createVariableRangeEvent(
                    Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "blessing")));
    public static final Supplier<DataComponentType<WateringCanState>> WATER_STATE = COMPONENTS.register(
            "watering_can_state", () -> DataComponentType.<WateringCanState>builder()
                    .persistent(WateringCanState.CODEC)
                    .networkSynchronized(ByteBufCodecs.fromCodec(WateringCanState.CODEC)).build());
    public static final Supplier<DataComponentType<SickleState>> SICKLE_STATE = COMPONENTS.register(
            "sickle_state", () -> DataComponentType.<SickleState>builder().persistent(SickleState.CODEC)
                    .networkSynchronized(ByteBufCodecs.fromCodec(SickleState.CODEC)).build());
    public static final Supplier<DataComponentType<FarmToolState>> FARM_TOOL_STATE = COMPONENTS.register(
            "farm_tool_state", () -> DataComponentType.<FarmToolState>builder().persistent(FarmToolState.CODEC)
                    .networkSynchronized(ByteBufCodecs.fromCodec(FarmToolState.CODEC)).build());
    public static final Supplier<DataComponentType<AxeChopState>> AXE_CHOP_STATE = COMPONENTS.register(
            "axe_chop_state", () -> DataComponentType.<AxeChopState>builder().persistent(AxeChopState.CODEC)
                    .networkSynchronized(ByteBufCodecs.fromCodec(AxeChopState.CODEC)).build());
    public static final DeferredItem<SickleItem> SICKLE = ITEMS.registerItem("sickle", SickleItem::new,
            props -> props.durability(SickleItem.MAX_DAMAGE));
    public static final DeferredItem<SickleItem> SICKLE_COPPER = ITEMS.registerItem("sickle_copper",
            props -> new SickleItem(props, ToolTier.COPPER), props -> props.durability(ToolTier.COPPER.durability()));
    public static final DeferredItem<SickleItem> SICKLE_SILVER = ITEMS.registerItem("sickle_silver",
            props -> new SickleItem(props, ToolTier.SILVER), props -> props.durability(ToolTier.SILVER.durability()));
    public static final DeferredBlock<PreparedSoilBlock> PREPARED_SOIL = BLOCKS.registerBlock(
            "prepared_soil", PreparedSoilBlock::new, props -> props.strength(0.6F).sound(SoundType.GRAVEL));
    public static final DeferredItem<HoeItem> HOE = hoe("hoe", ToolTier.BASIC);
    public static final DeferredItem<HoeItem> HOE_COPPER = hoe("hoe_copper", ToolTier.COPPER);
    public static final DeferredItem<HoeItem> HOE_SILVER = hoe("hoe_silver", ToolTier.SILVER);
    public static final DeferredItem<WateringCanItem> WATERING_CAN = can("watering_can", ToolTier.BASIC);
    public static final DeferredItem<WateringCanItem> WATERING_CAN_COPPER = can("watering_can_copper", ToolTier.COPPER);
    public static final DeferredItem<WateringCanItem> WATERING_CAN_SILVER = can("watering_can_silver", ToolTier.SILVER);

    private static DeferredItem<HoeItem> hoe(String id, ToolTier tier) {
        return ITEMS.registerItem(id, properties -> new HoeItem(properties, tier), props -> props.durability(tier.durability()));
    }
    private static DeferredItem<WateringCanItem> can(String id, ToolTier tier) {
        return ITEMS.registerItem(id, properties -> new WateringCanItem(properties, tier), props -> props.stacksTo(1));
    }

    public static final DeferredItem<HoeItem> HOE_GOLD = hoe("hoe_gold", ToolTier.GOLD);

    public static final DeferredItem<WateringCanItem> WATERING_CAN_GOLD = can("watering_can_gold", ToolTier.GOLD);

    public static final DeferredItem<HoeItem> HOE_MYSTRIL = hoe("hoe_mystril", ToolTier.MYSTRIL);
    public static final DeferredItem<HoeItem> HOE_CURSED = hoe("hoe_cursed", ToolTier.CURSED);
    public static final DeferredItem<HoeItem> HOE_BLESSED = hoe("hoe_blessed", ToolTier.BLESSED);
    public static final DeferredItem<HoeItem> HOE_MYTHIC = hoe("hoe_mythic", ToolTier.MYTHIC);

    public static final DeferredItem<WateringCanItem> WATERING_CAN_MYSTRIL = can("watering_can_mystril", ToolTier.MYSTRIL);
    public static final DeferredItem<WateringCanItem> WATERING_CAN_CURSED = can("watering_can_cursed", ToolTier.CURSED);
    public static final DeferredItem<WateringCanItem> WATERING_CAN_BLESSED = can("watering_can_blessed", ToolTier.BLESSED);
    public static final DeferredItem<WateringCanItem> WATERING_CAN_MYTHIC = can("watering_can_mythic", ToolTier.MYTHIC);

    public static final DeferredItem<SickleItem> SICKLE_GOLD = ITEMS.registerItem("sickle_gold", props -> new SickleItem(props, ToolTier.GOLD), props -> props.durability(ToolTier.GOLD.durability()));

    public static final DeferredItem<SickleItem> SICKLE_MYSTRIL = ITEMS.registerItem("sickle_mystril", props -> new SickleItem(props, ToolTier.MYSTRIL), props -> props.durability(ToolTier.MYSTRIL.durability()));
    public static final DeferredItem<SickleItem> SICKLE_CURSED = ITEMS.registerItem("sickle_cursed", props -> new SickleItem(props, ToolTier.CURSED), props -> props.durability(ToolTier.CURSED.durability()));
    public static final DeferredItem<SickleItem> SICKLE_BLESSED = ITEMS.registerItem("sickle_blessed", props -> new SickleItem(props, ToolTier.BLESSED), props -> props.durability(ToolTier.BLESSED.durability()));
    public static final DeferredItem<SickleItem> SICKLE_MYTHIC = ITEMS.registerItem("sickle_mythic", props -> new SickleItem(props, ToolTier.MYTHIC), props -> props.durability(ToolTier.MYTHIC.durability()));

    public static final DeferredItem<AxeItem> AXE = axe("axe", ToolTier.BASIC);
    public static final DeferredItem<AxeItem> AXE_COPPER = axe("axe_copper", ToolTier.COPPER);
    public static final DeferredItem<AxeItem> AXE_SILVER = axe("axe_silver", ToolTier.SILVER);
    public static final DeferredItem<AxeItem> AXE_GOLD = axe("axe_gold", ToolTier.GOLD);
    public static final DeferredItem<AxeItem> AXE_MYSTRIL = axe("axe_mystril", ToolTier.MYSTRIL);
    public static final DeferredItem<AxeItem> AXE_CURSED = axe("axe_cursed", ToolTier.CURSED);
    public static final DeferredItem<AxeItem> AXE_BLESSED = axe("axe_blessed", ToolTier.BLESSED);
    public static final DeferredItem<AxeItem> AXE_MYTHIC = axe("axe_mythic", ToolTier.MYTHIC);

    public static final DeferredItem<HammerItem> HAMMER = hammer("hammer", ToolTier.BASIC);
    public static final DeferredItem<HammerItem> HAMMER_COPPER = hammer("hammer_copper", ToolTier.COPPER);
    public static final DeferredItem<HammerItem> HAMMER_SILVER = hammer("hammer_silver", ToolTier.SILVER);
    public static final DeferredItem<HammerItem> HAMMER_GOLD = hammer("hammer_gold", ToolTier.GOLD);
    public static final DeferredItem<HammerItem> HAMMER_MYSTRIL = hammer("hammer_mystril", ToolTier.MYSTRIL);
    public static final DeferredItem<HammerItem> HAMMER_CURSED = hammer("hammer_cursed", ToolTier.CURSED);
    public static final DeferredItem<HammerItem> HAMMER_BLESSED = hammer("hammer_blessed", ToolTier.BLESSED);
    public static final DeferredItem<HammerItem> HAMMER_MYTHIC = hammer("hammer_mythic", ToolTier.MYTHIC);

    private static DeferredItem<AxeItem> axe(String id, ToolTier tier) {
        return ITEMS.registerItem(id, properties -> new AxeItem(properties, tier), props -> props.durability(tier.durability()));
    }
    private static DeferredItem<HammerItem> hammer(String id, ToolTier tier) {
        return ITEMS.registerItem(id, properties -> new HammerItem(properties, tier), props -> props.durability(tier.durability()));
    }

    public static @Nullable ToolTier tierOf(ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        return switch (stack.getItem()) {
            case HoeItem hoe -> hoe.tier();
            case WateringCanItem can -> can.tier();
            case SickleItem sickle -> sickle.tier();
            case SmashingToolItem smashing -> smashing.tier();
            default -> null;
        };
    }

    private ToolContent() {}

    public static void register(IEventBus bus) {
        FarmlandSoil.registerContract();
        SickleContract.setCreativeBreakHandler(SickleArea::creativeBreak);
        SmashableContract.registerToolResolver(SmashingToolItem::resolve);
        bus.addListener(WateringCanItem::registerTooltips);
        bus.addListener(HoeItem::registerTooltips);
        bus.addListener(SickleItem::registerTooltips);
        bus.addListener(AxeItem::registerTooltips);
        bus.addListener(HammerItem::registerTooltips);
        ToolActionSync.register(bus);
        COMPONENTS.register(bus);
        SOUNDS.register(bus);
        BLOCKS.register(bus);
        ITEMS.register(bus);
    }
}
