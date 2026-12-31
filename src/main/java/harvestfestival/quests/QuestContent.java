package harvestfestival.quests;

import harvestfestival.core.HfCore;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Registry definitions for Harvest Festival quest board and festival pot blocks, items, and block entities. */
public final class QuestContent {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(HfCore.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(HfCore.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, HfCore.MOD_ID);

    public static final DeferredBlock<QuestBoardBlock> QUEST_BOARD = BLOCKS.registerBlock(
            "quest_board",
            QuestBoardBlock::new,
            props -> props.strength(1.5F)
                    .sound(SoundType.WOOD)
                    .noOcclusion());

    public static final DeferredItem<BlockItem> QUEST_BOARD_ITEM = ITEMS.registerItem(
            "quest_board",
            props -> new BlockItem(QUEST_BOARD.get(), props),
            Item.Properties::useBlockDescriptionPrefix);

    public static final Supplier<BlockEntityType<QuestBoardBlockEntity>> QUEST_BOARD_BE =
            BLOCK_ENTITIES.register("quest_board", () -> new BlockEntityType<>(
                    QuestBoardBlockEntity::new, QUEST_BOARD.get()));

    public static final DeferredBlock<FestivalPotBlock> FESTIVAL_POT = BLOCKS.registerBlock(
            "festival_pot",
            FestivalPotBlock::new,
            props -> props.strength(2.0F)
                    .sound(SoundType.METAL)
                    .noOcclusion());

    // Kept out of Creative Tabs like original BlockStand.POT (shouldDisplayInCreative).
    public static final DeferredItem<BlockItem> FESTIVAL_POT_ITEM = ITEMS.registerItem(
            "festival_pot",
            props -> new BlockItem(FESTIVAL_POT.get(), props),
            Item.Properties::useBlockDescriptionPrefix);

    public static final Supplier<BlockEntityType<FestivalPotBlockEntity>> FESTIVAL_POT_BE =
            BLOCK_ENTITIES.register("festival_pot", () -> new BlockEntityType<>(
                    FestivalPotBlockEntity::new, FESTIVAL_POT.get()));

    private QuestContent() {}

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
    }
}
