package harvestfestival;

import harvestfestival.animals.AnimalContent;
import harvestfestival.animals.SizeableProductItem;
import harvestfestival.core.HfCore;
import harvestfestival.core.SizeableSize;
import harvestfestival.crops.CropContent;
import harvestfestival.mining.MiningContent;
import harvestfestival.shipping.ShippingContent;
import harvestfestival.tools.ToolContent;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Explicit order and ordinary stacks; organized into 5 tabs (seeds, tools_and_blocks, farming, animals, mining). */
public final class CreativeTabs {
    private static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, HfCore.MOD_ID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> SEEDS = TABS.register("seeds",
            () -> CreativeModeTab.builder().title(Component.translatable("itemGroup.harvestfestival.seeds"))
                    .icon(() -> new ItemStack(CropContent.TURNIP_SEEDS.get()))
                    .displayItems((parameters, output) -> seeds(output)).build());

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TOOLS_AND_BLOCKS = TABS.register("tools_and_blocks",
            () -> CreativeModeTab.builder().title(Component.translatable("itemGroup.harvestfestival.tools_and_blocks"))
                    .icon(() -> new ItemStack(ToolContent.HOE.get())).withTabsBefore(SEEDS.getKey())
                    .displayItems((parameters, output) -> toolsAndBlocks(output)).build());

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> FARMING = TABS.register("farming",
            () -> CreativeModeTab.builder().title(Component.translatable("itemGroup.harvestfestival.farming"))
                    .icon(() -> new ItemStack(CropContent.STRAWBERRY.get())).withTabsBefore(TOOLS_AND_BLOCKS.getKey())
                    .displayItems((parameters, output) -> farming(output)).build());

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> ANIMALS = TABS.register("animals",
            () -> CreativeModeTab.builder().title(Component.translatable("itemGroup.harvestfestival.animals"))
                    .icon(() -> SizeableProductItem.createStack(AnimalContent.EGG.get(), SizeableSize.SMALL, 1))
                    .withTabsBefore(FARMING.getKey())
                    .displayItems((parameters, output) -> animals(output)).build());

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MINING = TABS.register("mining",
            () -> CreativeModeTab.builder().title(Component.translatable("itemGroup.harvestfestival.mining"))
                    .icon(() -> new ItemStack(MiningContent.ADAMANTITE.get()))
                    .withTabsBefore(ANIMALS.getKey())
                    .displayItems((parameters, output) -> mining(output)).build());

    private CreativeTabs() {}

    public static void register(IEventBus bus) {
        TABS.register(bus);
    }

    static void seeds(CreativeModeTab.Output output) {
        output.accept(CropContent.TURNIP_SEEDS.get());
        output.accept(CropContent.CUCUMBER_SEEDS.get());
        output.accept(CropContent.WHEAT_SEEDS.get());
        output.accept(CropContent.ONION_SEEDS.get());
        output.accept(CropContent.SPINACH_SEEDS.get());
        output.accept(CropContent.CARROT_SEEDS.get());
        output.accept(CropContent.BEETROOT_SEEDS.get());
        output.accept(CropContent.POTATO_SEEDS.get());
        output.accept(CropContent.STRAWBERRY_SEEDS.get());
        output.accept(CropContent.TOMATO_SEEDS.get());
        output.accept(CropContent.EGGPLANT_SEEDS.get());
        output.accept(CropContent.CABBAGE_SEEDS.get());
        output.accept(CropContent.PINEAPPLE_SEEDS.get());
        output.accept(CropContent.CORN_SEEDS.get());
        output.accept(CropContent.SWEET_POTATO_SEEDS.get());
        output.accept(CropContent.GREEN_PEPPER_SEEDS.get());
        output.accept(CropContent.WATERMELON_SEEDS.get());
        output.accept(CropContent.PUMPKIN_SEEDS.get());
        output.accept(CropContent.GRASS_SEEDS.get());
        output.accept(CropContent.TUTORIAL_TURNIP_SEEDS.get());
        harvestfestival.crops.OrchardContent.TREES.values().forEach(tree -> output.accept(tree.seed().get()));
    }

    static void toolsAndBlocks(CreativeModeTab.Output output) {
        output.accept(ToolContent.HOE.get());
        output.accept(ToolContent.HOE_COPPER.get());
        output.accept(ToolContent.HOE_SILVER.get());
        output.accept(ToolContent.HOE_GOLD.get());
        output.accept(ToolContent.HOE_MYSTRIL.get());
        output.accept(ToolContent.HOE_CURSED.get());
        output.accept(ToolContent.HOE_BLESSED.get());
        output.accept(ToolContent.HOE_MYTHIC.get());
        output.accept(ToolContent.WATERING_CAN.get());
        output.accept(ToolContent.WATERING_CAN_COPPER.get());
        output.accept(ToolContent.WATERING_CAN_SILVER.get());
        output.accept(ToolContent.WATERING_CAN_GOLD.get());
        output.accept(ToolContent.WATERING_CAN_MYSTRIL.get());
        output.accept(ToolContent.WATERING_CAN_CURSED.get());
        output.accept(ToolContent.WATERING_CAN_BLESSED.get());
        output.accept(ToolContent.WATERING_CAN_MYTHIC.get());
        output.accept(ToolContent.SICKLE.get());
        output.accept(ToolContent.SICKLE_COPPER.get());
        output.accept(ToolContent.SICKLE_SILVER.get());
        output.accept(ToolContent.SICKLE_GOLD.get());
        output.accept(ToolContent.SICKLE_MYSTRIL.get());
        output.accept(ToolContent.SICKLE_CURSED.get());
        output.accept(ToolContent.SICKLE_BLESSED.get());
        output.accept(ToolContent.SICKLE_MYTHIC.get());
        output.accept(ToolContent.AXE.get());
        output.accept(ToolContent.AXE_COPPER.get());
        output.accept(ToolContent.AXE_SILVER.get());
        output.accept(ToolContent.AXE_GOLD.get());
        output.accept(ToolContent.AXE_MYSTRIL.get());
        output.accept(ToolContent.AXE_CURSED.get());
        output.accept(ToolContent.AXE_BLESSED.get());
        output.accept(ToolContent.AXE_MYTHIC.get());
        output.accept(ToolContent.HAMMER.get());
        output.accept(ToolContent.HAMMER_COPPER.get());
        output.accept(ToolContent.HAMMER_SILVER.get());
        output.accept(ToolContent.HAMMER_GOLD.get());
        output.accept(ToolContent.HAMMER_MYSTRIL.get());
        output.accept(ToolContent.HAMMER_CURSED.get());
        output.accept(ToolContent.HAMMER_BLESSED.get());
        output.accept(ToolContent.HAMMER_MYTHIC.get());
        output.accept(ShippingContent.SHIPPING_BOX.get());
        output.accept(ShippingContent.BASKET.get());
        output.accept(harvestfestival.crops.OrchardContent.OLD.get());
        output.accept(harvestfestival.crops.OrchardContent.IRON.get());
        output.accept(harvestfestival.npcs.NpcContent.BLUE_FEATHER.get());
        output.accept(harvestfestival.knowledge.KnowledgeContent.CALENDAR_ITEM.get());
        output.accept(harvestfestival.knowledge.KnowledgeContent.STATS_BOOK.get());
        output.accept(harvestfestival.knowledge.KnowledgeContent.MAILBOX_ITEM.get());
        output.accept(harvestfestival.quests.QuestContent.QUEST_BOARD_ITEM.get());
        output.accept(harvestfestival.buildings.BuildingContent.BLUEPRINT.get());
    }

    static void farming(CreativeModeTab.Output output) {
        output.accept(CropContent.TURNIP.get());
        output.accept(CropContent.CUCUMBER.get());
        output.accept(CropContent.ONION.get());
        output.accept(CropContent.SPINACH.get());
        output.accept(CropContent.STRAWBERRY.get());
        output.accept(CropContent.TOMATO.get());
        output.accept(CropContent.EGGPLANT.get());
        output.accept(CropContent.CABBAGE.get());
        output.accept(CropContent.PINEAPPLE.get());
        output.accept(CropContent.CORN.get());
        output.accept(CropContent.SWEET_POTATO.get());
        output.accept(CropContent.GREEN_PEPPER.get());
        output.accept(CropContent.GRASS.get());
        output.accept(CropContent.TUTORIAL_TURNIP.get());
        harvestfestival.crops.OrchardContent.TREES.forEach((species, tree) -> {
            if (!species.equals("apple")) {
                output.accept(tree.product().get());
            }
            output.accept(tree.leaves().get());
        });
        harvestfestival.gathering.GatheringContent.ALL_FLOWERS.forEach(flower -> output.accept(flower.get()));
        harvestfestival.gathering.GatheringContent.ALL_NATURE.forEach(nature -> output.accept(nature.get()));
        harvestfestival.crops.FieldResources.ALL.values().forEach(block -> output.accept(block.get()));
    }

    static void animals(CreativeModeTab.Output output) {
        output.accept(AnimalContent.COW_SPAWNER.get());
        output.accept(AnimalContent.SHEEP_SPAWNER.get());
        output.accept(AnimalContent.CHICKEN_SPAWNER.get());
        output.accept(AnimalContent.RANCH_TAG.get());
        for (SizeableSize size : SizeableSize.values()) {
            output.accept(SizeableProductItem.createStack(AnimalContent.EGG.get(), size, 1));
        }
        for (SizeableSize size : SizeableSize.values()) {
            output.accept(SizeableProductItem.createStack(AnimalContent.MILK.get(), size, 1));
        }
        for (SizeableSize size : SizeableSize.values()) {
            output.accept(SizeableProductItem.createStack(AnimalContent.WOOL.get(), size, 1));
        }
        output.accept(AnimalContent.MILKER.get());
        output.accept(AnimalContent.BRUSH.get());
        output.accept(AnimalContent.MEDICINE.get());
        output.accept(AnimalContent.MIRACLE_POTION.get());
        output.accept(AnimalContent.CHICKEN_FEED.get());
        output.accept(AnimalContent.TREAT_GENERIC.get());
        output.accept(AnimalContent.TREAT_COW.get());
        output.accept(AnimalContent.TREAT_SHEEP.get());
        output.accept(AnimalContent.TREAT_CHICKEN.get());
        output.accept(AnimalContent.TROUGH.get());
        output.accept(AnimalContent.FEEDING_TRAY.get());
        output.accept(AnimalContent.NEST.get());
        output.accept(AnimalContent.INCUBATOR.get());
    }

    static void mining(CreativeModeTab.Output output) {
        MiningContent.ALL_MATERIALS.values().forEach(item -> output.accept(item.get()));
        MiningContent.ALL_ORES.values().forEach(block -> output.accept(block.get()));
        MiningContent.ALL_STONES.values().forEach(block -> output.accept(block.get()));
        MiningContent.ALL_DIRTS.values().forEach(block -> output.accept(block.get()));
        output.accept(MiningContent.MINE_LADDER_DECORATIVE.get());
        output.accept(MiningContent.ESCAPE_ROPE.get());
        output.accept(MiningContent.MINE_ELEVATOR.get());
        output.accept(MiningContent.ELEVATOR_CABLE.get());
        output.accept(MiningContent.BLACK_FEATHER.get());
        output.accept(MiningContent.BLACK_LEATHER.get());
        output.accept(MiningContent.DARK_COW_SPAWNER.get());
        output.accept(MiningContent.DARK_SHEEP_SPAWNER.get());
        output.accept(MiningContent.DARK_CHICKEN_SPAWNER.get());
        output.accept(MiningContent.DARK_CHICK_SPAWNER.get());
    }
}
