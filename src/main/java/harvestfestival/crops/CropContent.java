package harvestfestival.crops;

import harvestfestival.core.HfCore;
import harvestfestival.core.HfTags;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class CropContent {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(HfCore.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(HfCore.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, HfCore.MOD_ID);
    public static final TagKey<Block> CROPS = HfTags.CROPS;
    public static final TagKey<Block> SOILS = HfTags.CROP_SOILS;
    public static final TagKey<Item> WATERING_CANS = TagKey.create(Registries.ITEM, Identifier.parse("harvestfestival:watering_cans"));
    public static final DeferredBlock<CropBlock> CROP = BLOCKS.registerBlock("crop", CropBlock::new,
            props -> props.noCollision().noOcclusion().randomTicks().strength(0.1F).sound(SoundType.CROP));
    public static final DeferredBlock<CropTopBlock> CROP_TOP = BLOCKS.registerBlock("crop_top", CropTopBlock::new,
            props -> props.noCollision().noOcclusion().strength(0.1F).sound(SoundType.CROP).noLootTable());
    public static final Supplier<BlockEntityType<CropBlockEntity>> CROP_ENTITY = ENTITIES.register("crop",
            () -> new BlockEntityType<>(CropBlockEntity::new, CROP.get()));
    public static final DeferredItem<CropSeedItem> TURNIP_SEEDS = ITEMS.registerItem("turnip_seeds", CropSeedItem::new);
    public static final DeferredItem<Item> TURNIP = ITEMS.registerItem("turnip", Item::new, props -> props.food(CropFoods.TURNIP));
    public static final DeferredItem<CropSeedItem> CUCUMBER_SEEDS = ITEMS.registerItem("cucumber_seeds", CropSeedItem::new);
    public static final DeferredItem<CropSeedItem> WHEAT_SEEDS = ITEMS.registerItem("wheat_seeds", CropSeedItem::new);
    public static final DeferredItem<Item> CUCUMBER = ITEMS.registerItem("cucumber", Item::new, props -> props.food(CropFoods.CUCUMBER));

    public static final DeferredItem<CropSeedItem> ONION_SEEDS = ITEMS.registerItem("onion_seeds", CropSeedItem::new);
    public static final DeferredItem<Item> ONION = ITEMS.registerItem("onion", Item::new, props -> props.food(CropFoods.ONION));
    public static final DeferredItem<CropSeedItem> SPINACH_SEEDS = ITEMS.registerItem("spinach_seeds", CropSeedItem::new);
    public static final DeferredItem<Item> SPINACH = ITEMS.registerItem("spinach", Item::new, props -> props.food(CropFoods.SPINACH));
    public static final DeferredItem<CropSeedItem> CARROT_SEEDS = ITEMS.registerItem("carrot_seeds", CropSeedItem::new);
    public static final DeferredItem<CropSeedItem> BEETROOT_SEEDS = ITEMS.registerItem("beetroot_seeds", CropSeedItem::new);
    public static final DeferredItem<CropSeedItem> POTATO_SEEDS = ITEMS.registerItem("potato_seeds", CropSeedItem::new);

    public static final DeferredItem<CropSeedItem> STRAWBERRY_SEEDS = ITEMS.registerItem("strawberry_seeds", CropSeedItem::new);
    public static final DeferredItem<Item> STRAWBERRY = ITEMS.registerItem("strawberry", Item::new, props -> props.food(CropFoods.STRAWBERRY));
    public static final DeferredItem<CropSeedItem> TOMATO_SEEDS = ITEMS.registerItem("tomato_seeds", CropSeedItem::new);
    public static final DeferredItem<Item> TOMATO = ITEMS.registerItem("tomato", Item::new, props -> props.food(CropFoods.TOMATO));
    public static final DeferredItem<CropSeedItem> EGGPLANT_SEEDS = ITEMS.registerItem("eggplant_seeds", CropSeedItem::new);
    public static final DeferredItem<Item> EGGPLANT = ITEMS.registerItem("eggplant", Item::new, props -> props.food(CropFoods.EGGPLANT));

    public static final DeferredItem<CropSeedItem> CABBAGE_SEEDS = ITEMS.registerItem("cabbage_seeds", CropSeedItem::new);
    public static final DeferredItem<Item> CABBAGE = ITEMS.registerItem("cabbage", Item::new, props -> props.food(CropFoods.CABBAGE));

    public static final DeferredItem<CropSeedItem> PINEAPPLE_SEEDS = ITEMS.registerItem("pineapple_seeds", CropSeedItem::new);
    public static final DeferredItem<Item> PINEAPPLE = ITEMS.registerItem("pineapple", Item::new, props -> props.food(CropFoods.PINEAPPLE));

    public static final DeferredItem<CropSeedItem> CORN_SEEDS = ITEMS.registerItem("corn_seeds", CropSeedItem::new);
    public static final DeferredItem<Item> CORN = ITEMS.registerItem("corn", Item::new, props -> props.food(CropFoods.CORN));

    public static final DeferredItem<CropSeedItem> SWEET_POTATO_SEEDS = ITEMS.registerItem("sweet_potato_seeds", CropSeedItem::new);
    public static final DeferredItem<Item> SWEET_POTATO = ITEMS.registerItem("sweet_potato", Item::new, props -> props.food(CropFoods.SWEET_POTATO));

    public static final DeferredItem<CropSeedItem> GREEN_PEPPER_SEEDS = ITEMS.registerItem("green_pepper_seeds", CropSeedItem::new);
    public static final DeferredItem<Item> GREEN_PEPPER = ITEMS.registerItem("green_pepper", Item::new, props -> props.food(CropFoods.GREEN_PEPPER));

    private CropContent() {}
    public static final DeferredItem<CropSeedItem> WATERMELON_SEEDS = ITEMS.registerItem("watermelon_seeds", CropSeedItem::new);
    public static final DeferredItem<CropSeedItem> PUMPKIN_SEEDS = ITEMS.registerItem("pumpkin_seeds", CropSeedItem::new);
    public static final DeferredItem<CropSeedItem> GRASS_SEEDS = ITEMS.registerItem("grass_seeds", CropSeedItem::new);
    public static final DeferredItem<Item> GRASS = ITEMS.registerSimpleItem("grass");
    public static final DeferredItem<CropSeedItem> TUTORIAL_TURNIP_SEEDS = ITEMS.registerItem("tutorial_turnip_seeds", CropSeedItem::new);
    public static final DeferredItem<Item> TUTORIAL_TURNIP = ITEMS.registerItem("tutorial_turnip", Item::new, props -> props.food(CropFoods.TUTORIAL_TURNIP));
    public static void register(IEventBus bus) {
        CropPair.registerContract();
        BLOCKS.register(bus);
        ITEMS.register(bus);
        ENTITIES.register(bus);
        PotatoHarvestLoot.register(bus);
        CropDailyUpdates.register(bus);
        CropTooltipSync.register(bus);
    }
}
