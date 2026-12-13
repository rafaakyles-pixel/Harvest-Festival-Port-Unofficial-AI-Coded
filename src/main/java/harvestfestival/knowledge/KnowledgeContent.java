package harvestfestival.knowledge;

import harvestfestival.HarvestFestival;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Registry definitions and tags for Harvest Festival knowledge blocks and items. */
public final class KnowledgeContent {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(HarvestFestival.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(HarvestFestival.MOD_ID);

    public static final TagKey<Block> CALENDAR_BLOCKS =
            TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(HarvestFestival.MOD_ID, "calendars"));
    public static final TagKey<Block> INVALID_NEIGHBORS =
            TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(HarvestFestival.MOD_ID, "calendar_invalid_neighbors"));
    public static final TagKey<Item> CALENDAR_ITEMS =
            TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(HarvestFestival.MOD_ID, "calendars"));

    public static final DeferredBlock<CalendarBlock> CALENDAR = BLOCKS.registerBlock(
            "calendar",
            CalendarBlock::new,
            props -> props.strength(0.2F)
                    .sound(SoundType.WOOL)
                    .noCollision()
                    .noOcclusion()
                    .pushReaction(PushReaction.DESTROY));

    public static final DeferredItem<CalendarBlockItem> CALENDAR_ITEM = ITEMS.registerItem(
            "calendar",
            props -> new CalendarBlockItem(CALENDAR.get(), props),
            Item.Properties::useBlockDescriptionPrefix);

    private KnowledgeContent() {}

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        KnowledgeNetwork.register(modBus);
    }
}
