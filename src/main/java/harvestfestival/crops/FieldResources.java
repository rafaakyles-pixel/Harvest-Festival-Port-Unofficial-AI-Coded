package harvestfestival.crops;

import harvestfestival.core.SmashableContract;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class FieldResources {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks("harvestfestival");
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems("harvestfestival");
    public static final TagKey<Block> WOOD = OrchardContent.blockTag("dead_crop_wood");
    public static final TagKey<Block> ROCK = OrchardContent.blockTag("dead_crop_rock");
    public static final TagKey<Block> WEEDS = OrchardContent.blockTag("dead_crop_weeds");
    public static final TagKey<Block> WEED_SOILS = OrchardContent.blockTag("weed_soils");
    public static final Map<String, DeferredBlock<? extends Block>> ALL = new LinkedHashMap<>();
    static {
        resource("branch_small", SmashableContract.ToolType.AXE, 0, () -> Items.OAK_LOG, 1, 1, .15, .15, .85);
        resource("branch_medium", SmashableContract.ToolType.AXE, 1, () -> Items.OAK_LOG, 2, 1, .15, .25, .85);
        resource("branch_large", SmashableContract.ToolType.AXE, 3, () -> Items.OAK_LOG, 6, 1, 0, .9, 1);
        resource("stump_small", SmashableContract.ToolType.AXE, 2, () -> Items.OAK_LOG, 3, 2, .2, .25, .8);
        resource("stump_medium", SmashableContract.ToolType.AXE, 3, () -> Items.OAK_LOG, 4, 2, .1, .35, .9);
        resource("stump_large", SmashableContract.ToolType.AXE, 4, () -> Items.OAK_LOG, 12, 3, 0, .5, 1);
        resource("stone_small", SmashableContract.ToolType.HAMMER, 0, () -> Items.STONE, 1, 2, .15, .15, .85);
        resource("stone_medium", SmashableContract.ToolType.HAMMER, 0, () -> Items.STONE, 2, 2, 0, .2, 1);
        resource("stone_large", SmashableContract.ToolType.HAMMER, 0, () -> Items.STONE, 4, 2, 0, .3, 1);
        resource("boulder_small", SmashableContract.ToolType.HAMMER, 1, () -> Items.STONE, 3, 4, .225, .25, .775);
        resource("boulder_medium", SmashableContract.ToolType.HAMMER, 1, () -> Items.STONE, 6, 4, 0, .35, 1);
        resource("boulder_large", SmashableContract.ToolType.HAMMER, 2, () -> Items.STONE, 12, 6, 0, .6, 1);
    }
    public static final DeferredBlock<FieldWeedBlock> WEED = BLOCKS.registerBlock("weed", FieldWeedBlock::new,
            p -> p.noCollision().noOcclusion().instabreak().sound(SoundType.GRASS));
    static { ITEMS.registerSimpleBlockItem(WEED); ALL.put("weed", WEED); }
    private static void resource(
            String name,
            SmashableContract.ToolType toolType,
            int requiredTier,
            java.util.function.Supplier<? extends Item> smashDrop,
            int smashDropCount,
            float hardness,
            double min,
            double height,
            double max) {
        boolean rock = toolType == SmashableContract.ToolType.HAMMER;
        var block = BLOCKS.registerBlock(name,
                p -> new FieldResourceBlock(
                        p,
                        Block.box(min * 16, 0, min * 16, max * 16, height * 16, max * 16),
                        toolType,
                        requiredTier,
                        smashDrop,
                        smashDropCount),
                p -> {
                    p.noOcclusion().forceSolidOff().strength(hardness).sound(rock ? SoundType.STONE : SoundType.WOOD);
                    if (rock) p.requiresCorrectToolForDrops();
                    return p;
                });
        ALL.put(name, block);
        ITEMS.registerSimpleBlockItem(block);
    }
    public static void register(IEventBus bus) { BLOCKS.register(bus); ITEMS.register(bus); }
    private FieldResources() {}
}
