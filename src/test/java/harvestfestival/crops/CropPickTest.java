package harvestfestival.crops;

import java.nio.file.Path;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.TagValueOutput;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class CropPickTest {
    @TempDir Path directory;
    @BeforeEach void items() {
        CropTestSupport.bindItems();
        Items.DEAD_BUSH.builtInRegistryHolder().bindComponents(DataComponentMap.builder().set(DataComponents.MAX_STACK_SIZE, 64).build());
    }
    @Test void allTwentyCropsPickTheirSeedsAtEveryLivingStageWithoutChangingCounters() throws Exception {
        try (var fixture = new CropTestSupport(directory)) {
            {
                var paths = java.util.Arrays.stream(CropTestSupport.RESOURCES).filter(p -> p.startsWith("harvestfestival/crops/")).toList();
                assertEquals(20, paths.size());
                for (var path : paths) {
                    var name = path.substring("harvestfestival/crops/".length()).replace(".json", "");
                    var id = Identifier.parse("harvestfestival:" + name);
                    var definition = CropDefinitions.INSTANCE.get(id); assertNotNull(definition);
                    var entity = new CropBlockEntity(BlockPos.ZERO, CropContent.CROP.get().defaultBlockState());
                    var expected = BuiltInRegistries.ITEM.getValue(Identifier.parse("harvestfestival:" + name + "_seeds"));
                    for (int stage = 1; stage <= definition.stages().getLast(); stage++) {
                        var before = new CropState(id, stage, 2, false, 1); entity.setCrop(before);
                        var picked = CropBlock.pickSeed(entity.getBlockState(), BlockPos.ZERO, false, p -> {
                            assertEquals(BlockPos.ZERO, p); return entity;
                        });
                        assertTrue(picked.is(expected), name + ":" + stage); assertEquals(1, picked.getCount());
                        assertTrue(picked.is(definition.seedTag())); assertEquals(before, entity.crop());
                        assertFalse(picked.has(DataComponents.BLOCK_ENTITY_DATA));
                    }
                }
            }
        }
    }
    @Test void witheredBaseMissingDataAndBothGrassHalvesFollowOriginalPickBranches() throws Exception {
        try (var fixture = new CropTestSupport(directory)) {
            var base = CropContent.CROP.get().defaultBlockState();
            assertTrue(CropBlock.pickSeed(base.setValue(CropBlock.WITHERED, true), BlockPos.ZERO, false,
                    p -> { fail("Withered base must not query crop data"); return null; }).is(Items.DEAD_BUSH));
            assertTrue(CropBlock.pickSeed(base, BlockPos.ZERO, false, p -> null).is(Items.DEAD_BUSH));
            var entity = new CropBlockEntity(BlockPos.ZERO, base);
            assertTrue(CropBlock.pickSeed(base, BlockPos.ZERO, false, p -> entity).is(Items.DEAD_BUSH));
            for (var top : CropContent.CROP_TOP.get().getStateDefinition().getPossibleStates()) {
                entity.setCrop(new CropState(Identifier.parse("harvestfestival:grass"), top.getValue(CropTopBlock.STAGE), 1,
                        top.getValue(CropBlock.WITHERED)));
                assertTrue(CropBlock.pickSeed(top, BlockPos.ZERO.above(), true, p -> {
                    assertEquals(BlockPos.ZERO, p); return entity;
                }).is(CropContent.GRASS_SEEDS.get()));
                assertTrue(CropBlock.pickSeed(top, BlockPos.ZERO.above(), true, p -> null).is(Items.DEAD_BUSH));
            }
        }
    }
    @Test void dataCopyDoesNotCarryCropCountersAndConvertedFruitsKeepVanillaItems() throws Exception {
        try (var fixture = new CropTestSupport(directory)) {
            var registry = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
            var entity = new CropBlockEntity(BlockPos.ZERO, CropContent.CROP.get().defaultBlockState());
            entity.setCrop(new CropState(Identifier.parse("harvestfestival:tomato"), 8, 2, false, 3));
            var before = entity.getUpdateTag(registry);
            var picked = CropBlock.pickSeed(entity.getBlockState(), BlockPos.ZERO, false, p -> entity);
            var output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registry);
            entity.saveCustomOnly(output); entity.removeComponentsFromTag(output);
            BlockItem.setBlockEntityData(picked, entity.getType(), output); picked.applyComponents(entity.collectComponents());
            assertTrue(ItemStack.isSameItemSameComponents(new ItemStack(CropContent.TOMATO_SEEDS.get()), picked));
            assertEquals(before, entity.getUpdateTag(registry));
            for (var block : new net.minecraft.world.level.block.Block[]{Blocks.MELON, Blocks.PUMPKIN})
                for (boolean data : new boolean[]{false, true})
                    assertTrue(block.defaultBlockState().getCloneItemStack(BlockPos.ZERO, null, data, null).is(block.asItem()));
        }
    }
}
