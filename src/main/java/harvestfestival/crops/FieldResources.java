package harvestfestival.crops;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.tags.TagKey;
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
        resource("branch_small", false, 1, .15, .15, .85);
        resource("branch_medium", false, 1, .15, .25, .85);
        resource("branch_large", false, 1, 0, .9, 1);
        resource("stump_small", false, 2, .2, .25, .8);
        resource("stump_medium", false, 2, .1, .35, .9);
        resource("stump_large", false, 3, 0, .5, 1);
        resource("stone_small", true, 2, .15, .15, .85);
        resource("stone_medium", true, 2, 0, .2, 1);
        resource("stone_large", true, 2, 0, .3, 1);
        resource("boulder_small", true, 4, .225, .25, .775);
        resource("boulder_medium", true, 4, 0, .35, 1);
        resource("boulder_large", true, 6, 0, .6, 1);
    }
    public static final DeferredBlock<FieldWeedBlock> WEED = BLOCKS.registerBlock("weed", FieldWeedBlock::new,
            p -> p.noCollision().noOcclusion().instabreak().sound(SoundType.GRASS));
    static { ITEMS.registerSimpleBlockItem(WEED); ALL.put("weed", WEED); }
    private static void resource(String name, boolean rock, float hardness, double min, double height, double max) {
        var block = BLOCKS.registerBlock(name,
                p -> new FieldResourceBlock(p, Block.box(min * 16, 0, min * 16, max * 16, height * 16, max * 16)),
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
