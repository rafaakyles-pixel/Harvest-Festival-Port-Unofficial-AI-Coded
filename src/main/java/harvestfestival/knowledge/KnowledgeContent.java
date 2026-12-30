package harvestfestival.knowledge;

import harvestfestival.core.HfCore;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Registry definitions and tags for Harvest Festival knowledge blocks and items. */
public final class KnowledgeContent {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(HfCore.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(HfCore.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, HfCore.MOD_ID);

    public static final TagKey<Block> CALENDAR_BLOCKS =
            TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "calendars"));
    public static final TagKey<Block> INVALID_NEIGHBORS =
            TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "calendar_invalid_neighbors"));
    public static final TagKey<Item> CALENDAR_ITEMS =
            TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "calendars"));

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

    public static final DeferredItem<StatsBookItem> STATS_BOOK = ITEMS.registerItem(
            "stats_book",
            StatsBookItem::new,
            props -> props.stacksTo(1));

    public static final DeferredBlock<MailboxBlock> MAILBOX = BLOCKS.registerBlock(
            "mailbox",
            MailboxBlock::new,
            props -> props.strength(1.5F)
                    .sound(SoundType.WOOD)
                    .noOcclusion());

    public static final DeferredItem<MailboxBlockItem> MAILBOX_ITEM = ITEMS.registerItem(
            "mailbox",
            props -> new MailboxBlockItem(MAILBOX.get(), props),
            props -> props.stacksTo(1).useBlockDescriptionPrefix());

    public static final Supplier<BlockEntityType<MailboxBlockEntity>> MAILBOX_BE =
            BLOCK_ENTITIES.register("mailbox", () -> new BlockEntityType<>(
                    MailboxBlockEntity::new, MAILBOX.get()));

    private KnowledgeContent() {}

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        PlayerLetters.register(modBus);
        KnowledgeNetwork.register(modBus);
    }
}
