package harvestfestival.gathering;

import harvestfestival.core.GoddessContract;
import harvestfestival.core.HfCore;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.SoundActions;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Block, item, fluid, tag, and sound registrations for Harvest Festival gathering & Goddess ritual. */
public final class GatheringContent {
    private static final DeferredRegister<FluidType> FLUID_TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.FLUID_TYPES, HfCore.MOD_ID);
    private static final DeferredRegister<Fluid> FLUIDS =
            DeferredRegister.create(Registries.FLUID, HfCore.MOD_ID);
    private static final DeferredRegister.Blocks BLOCKS =
            DeferredRegister.createBlocks(HfCore.MOD_ID);
    private static final DeferredRegister.Items ITEMS =
            DeferredRegister.createItems(HfCore.MOD_ID);
    private static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(Registries.SOUND_EVENT, HfCore.MOD_ID);

    public static final TagKey<Block> FLOWERS_BLOCK = TagKey.create(
            Registries.BLOCK, Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "flowers"));
    public static final TagKey<Item> FLOWERS_ITEM = TagKey.create(
            Registries.ITEM, Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "flowers"));

    public static final DeferredHolder<SoundEvent, SoundEvent> GODDESS_SPAWN_SOUND = SOUNDS.register(
            "goddess_spawn",
            () -> SoundEvent.createVariableRangeEvent(
                    Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "goddess_spawn")));

    public static final DeferredHolder<FluidType, FluidType> GODDESS_WATER_TYPE = FLUID_TYPES.register(
            "goddess_water",
            () -> new FluidType(FluidType.Properties.create()
                    .descriptionId("block.harvestfestival.goddess_water")
                    .canSwim(true)
                    .canDrown(true)
                    .supportsBoating(true)
                    .canConvertToSource(false)
                    .rarity(Rarity.RARE)
                    .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL)
                    .sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY)));

    public static final DeferredHolder<Fluid, FlowingFluid> GODDESS_WATER_STILL = FLUIDS.register(
            "goddess_water",
            () -> new BaseFlowingFluid.Source(goddessWaterProperties()));
    public static final DeferredHolder<Fluid, FlowingFluid> GODDESS_WATER_FLOWING = FLUIDS.register(
            "flowing_goddess_water",
            () -> new BaseFlowingFluid.Flowing(goddessWaterProperties()));

    public static final DeferredBlock<GoddessWaterBlock> GODDESS_WATER = BLOCKS.registerBlock(
            "goddess_water",
            props -> new GoddessWaterBlock(GODDESS_WATER_STILL.get(), props),
            props -> props
                    .mapColor(MapColor.WATER)
                    .replaceable()
                    .noCollision()
                    .strength(100.0F)
                    .pushReaction(PushReaction.DESTROY)
                    .noLootTable()
                    .liquid()
                    .sound(SoundType.EMPTY));

    public static final DeferredBlock<HfFlowerBlock> GODDESS_FLOWER = registerFlowerBlock("goddess_flower");
    public static final DeferredBlock<HfFlowerBlock> MOONDROP_FLOWER = registerFlower("moondrop_flower");
    public static final DeferredBlock<HfFlowerBlock> TOY_FLOWER = registerFlower("toy_flower");
    public static final DeferredBlock<HfFlowerBlock> PINKCAT_FLOWER = registerFlower("pinkcat_flower");
    public static final DeferredBlock<HfFlowerBlock> BLUE_MAGIC_FLOWER = registerFlower("blue_magic_flower");
    public static final DeferredBlock<HfFlowerBlock> RED_MAGIC_FLOWER = registerFlower("red_magic_flower");

    static {
        ITEMS.registerItem(
                "goddess_flower",
                props -> new GoddessFlowerItem(GODDESS_FLOWER.get(), props),
                props -> props.useBlockDescriptionPrefix());
    }

    public static final List<DeferredBlock<HfFlowerBlock>> ALL_FLOWERS = List.of(
            GODDESS_FLOWER,
            MOONDROP_FLOWER,
            TOY_FLOWER,
            PINKCAT_FLOWER,
            BLUE_MAGIC_FLOWER,
            RED_MAGIC_FLOWER);

    public static final DeferredBlock<HfNatureBlock> MATSUTAKE = registerNature("matsutake");
    public static final DeferredBlock<HfNatureBlock> BAMBOO = registerNature("bamboo");
    public static final DeferredBlock<HfNatureBlock> MINT = registerNature("mint");
    public static final DeferredBlock<HfNatureBlock> CHAMOMILE = registerNature("chamomile");
    public static final DeferredBlock<HfNatureBlock> LAVENDER = registerNature("lavender");

    public static final List<DeferredBlock<HfNatureBlock>> ALL_NATURE = List.of(
            MATSUTAKE,
            BAMBOO,
            MINT,
            CHAMOMILE,
            LAVENDER);

    private static BaseFlowingFluid.Properties goddessWaterProperties() {
        return new BaseFlowingFluid.Properties(GODDESS_WATER_TYPE, GODDESS_WATER_STILL, GODDESS_WATER_FLOWING)
                .block(GODDESS_WATER)
                .slopeFindDistance(4)
                .levelDecreasePerBlock(1)
                .tickRate(5)
                .explosionResistance(100.0F);
    }

    private static DeferredBlock<HfFlowerBlock> registerFlowerBlock(String name) {
        return BLOCKS.registerBlock(
                name,
                HfFlowerBlock::new,
                props -> props
                        .noCollision()
                        .noOcclusion()
                        .instabreak()
                        .sound(SoundType.GRASS)
                        .pushReaction(PushReaction.DESTROY));
    }

    private static DeferredBlock<HfFlowerBlock> registerFlower(String name) {
        DeferredBlock<HfFlowerBlock> block = registerFlowerBlock(name);
        ITEMS.registerSimpleBlockItem(block);
        return block;
    }

    private static DeferredBlock<HfNatureBlock> registerNature(String name) {
        DeferredBlock<HfNatureBlock> block = BLOCKS.registerBlock(
                name,
                HfNatureBlock::new,
                props -> props
                        .noCollision()
                        .noOcclusion()
                        .instabreak()
                        .sound(SoundType.GRASS)
                        .pushReaction(PushReaction.DESTROY));
        ITEMS.registerSimpleBlockItem(block);
        return block;
    }

    public static GoddessContract.GatheringBridge goddessBridge() {
        return new GoddessContract.GatheringBridge() {
            @Override
            public ItemStack createGoddessFlowerStack() {
                return new ItemStack(GODDESS_FLOWER.get());
            }

            @Override
            public void playGoddessSpawnSound(ServerLevel level, double x, double y, double z) {
                level.playSound(null, x, y, z, GODDESS_SPAWN_SOUND.get(), SoundSource.NEUTRAL, 0.5F, 1.1F);
            }
        };
    }

    public static void register(IEventBus modBus) {
        FLUID_TYPES.register(modBus);
        FLUIDS.register(modBus);
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        SOUNDS.register(modBus);
    }

    private GatheringContent() {}
}
