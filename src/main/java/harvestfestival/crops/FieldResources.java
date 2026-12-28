package harvestfestival.crops;

import harvestfestival.core.SmashableContract;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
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
        resource("stone_small", SmashableContract.ToolType.HAMMER, 0, () -> Items.STONE, 1, 2,
                Block.box(2.5D, 0.0D, 2.5D, 13.5D, 2.0D, 13.5D));
        resource("stone_medium", SmashableContract.ToolType.HAMMER, 0, () -> Items.STONE, 2, 2, stepped(
                Block.box(1.0D, 0.0D, 1.0D, 15.0D, 2.0D, 15.0D),
                Block.box(2.0D, 2.0D, 2.0D, 14.0D, 3.0D, 14.0D)));
        resource("stone_large", SmashableContract.ToolType.HAMMER, 0, () -> Items.STONE, 4, 2, stepped(
                Block.box(0.5D, 0.0D, 0.5D, 15.5D, 2.5D, 15.5D),
                Block.box(2.0D, 2.5D, 2.0D, 14.0D, 4.5D, 14.0D)));
        resource("boulder_small", SmashableContract.ToolType.HAMMER, 1, () -> Items.STONE, 3, 4, stepped(
                Block.box(3.5D, 0.0D, 3.5D, 12.5D, 2.5D, 12.5D),
                Block.box(5.5D, 2.5D, 5.5D, 10.5D, 4.0D, 10.5D)));
        resource("boulder_medium", SmashableContract.ToolType.HAMMER, 1, () -> Items.STONE, 6, 4, stepped(
                Block.box(0.5D, 0.0D, 0.5D, 15.5D, 3.0D, 15.5D),
                Block.box(3.0D, 3.0D, 3.0D, 13.0D, 4.5D, 13.0D),
                Block.box(4.5D, 4.5D, 4.5D, 11.5D, 6.0D, 11.5D)));
        resource("boulder_large", SmashableContract.ToolType.HAMMER, 2, () -> Items.STONE, 12, 6, stepped(
                Block.box(0.5D, 0.0D, 0.5D, 15.5D, 4.0D, 15.5D),
                Block.box(2.0D, 4.0D, 2.0D, 14.0D, 6.5D, 14.0D),
                Block.box(3.5D, 6.5D, 3.5D, 12.5D, 9.5D, 12.5D)));
    }
    public static final DeferredBlock<FieldWeedBlock> WEED = BLOCKS.registerBlock("weed", FieldWeedBlock::new,
            p -> p.noCollision().noOcclusion().instabreak().sound(SoundType.GRASS));
    static { ITEMS.registerSimpleBlockItem(WEED); ALL.put("weed", WEED); }
    private static VoxelShape stepped(VoxelShape... parts) {
        VoxelShape combined = Shapes.empty();
        for (VoxelShape part : parts) {
            combined = Shapes.or(combined, part);
        }
        return combined.optimize();
    }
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
        resource(name, toolType, requiredTier, smashDrop, smashDropCount, hardness,
                Block.box(min * 16, 0, min * 16, max * 16, height * 16, max * 16));
    }
    private static void resource(
            String name,
            SmashableContract.ToolType toolType,
            int requiredTier,
            java.util.function.Supplier<? extends Item> smashDrop,
            int smashDropCount,
            float hardness,
            VoxelShape shape) {
        boolean rock = toolType == SmashableContract.ToolType.HAMMER;
        var block = BLOCKS.registerBlock(name,
                p -> new FieldResourceBlock(
                        p,
                        shape,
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
