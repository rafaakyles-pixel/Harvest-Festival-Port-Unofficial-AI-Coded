package harvestfestival.crops;

import java.nio.file.Path;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class TreePickTest {
    @TempDir Path directory;
    @org.junit.jupiter.api.BeforeEach void bindItems() { CropTestSupport.bindItems(); }

    @Test void everySpeciesStageAndHalfPicksFreshSeedWithoutAccessingWorldOrPlayer() throws Exception {
        try (var fixture = new CropTestSupport(directory)) {
            for (var entry : OrchardContent.TREES.entrySet()) {
                var tree = entry.getValue();
                var definition = TreeDefinitions.INSTANCE.get(entry.getKey());
                for (int stage = 1; stage <= definition.maximum(); stage++) {
                    for (var block : new net.minecraft.world.level.block.Block[]{tree.base().get(), tree.top().get()}) {
                        var state = block.defaultBlockState().setValue(TreeBlock.APPEARANCE, definition.appearance(stage));
                        for (boolean data : new boolean[]{false, true}) {
                            var picked = state.getCloneItemStack(BlockPos.ZERO, null, data, null);
                            assertTrue(picked.is(tree.seed().get()), entry.getKey() + ":" + stage);
                            assertEquals(1, picked.getCount());
                            assertTrue(ItemStack.isSameItemSameComponents(new ItemStack(tree.seed().get()), picked));
                            picked.shrink(1);
                            assertEquals(1, state.getCloneItemStack(BlockPos.ZERO, null, data, null).getCount());
                        }
                    }
                }
            }
        }
    }

    @Test void fruitsPickProductsWithoutHarvestOrWorldAccess() {
        for (var entry : OrchardContent.TREES.entrySet()) {
            var tree = entry.getValue();
            var expected = entry.getKey().equals("apple") ? Items.APPLE
                    : BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.parse("harvestfestival:" + entry.getKey()));
            for (boolean data : new boolean[]{false, true}) {
                var picked = tree.fruit().get().defaultBlockState().getCloneItemStack(BlockPos.ZERO, null, data, null);
                assertTrue(picked.is(expected)); assertEquals(1, picked.getCount());
                assertTrue(ItemStack.isSameItemSameComponents(new ItemStack(expected), picked));
                assertFalse(picked.getItem() instanceof BlockItem);
            }
        }
    }

    @Test void dataExportStripsProducerButPreservesSaveAndSynchronization() {
        var registry = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        for (var tree : OrchardContent.TREES.values()) {
            var state = tree.base().get().defaultBlockState().setValue(TreeBlock.APPEARANCE, 3);
            var entity = new TreeBlockEntity(BlockPos.ZERO, state);
            entity.producerId(UUID.randomUUID().toString()); entity.stage(39); entity.mark(72);
            var before = entity.getUpdateTag(registry);
            var picked = state.getCloneItemStack(BlockPos.ZERO, null, true, null);
            // Same export sequence used by ServerGamePacketListenerImpl.addBlockDataToItem.
            var output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registry);
            entity.saveCustomOnly(output);
            assertFalse(output.isEmpty());
            entity.removeComponentsFromTag(output);
            assertTrue(output.isEmpty());
            BlockItem.setBlockEntityData(picked, entity.getType(), output);
            picked.applyComponents(entity.collectComponents());
            assertFalse(picked.has(DataComponents.BLOCK_ENTITY_DATA));
            assertTrue(ItemStack.isSameItemSameComponents(new ItemStack(tree.seed().get()), picked));
            assertEquals(before, entity.getUpdateTag(registry));
            var reloaded = new TreeBlockEntity(BlockPos.ZERO, state);
            reloaded.loadCustomOnly(TagValueInput.create(ProblemReporter.DISCARDING, registry, before));
            assertEquals(entity.producerId(), reloaded.producerId());
            assertEquals(39, reloaded.stage()); assertEquals(72, reloaded.lastCycle()); assertTrue(reloaded.valid());
        }
    }

    @Test void vanillaLogsAllAxesAndFruitLeavesKeepTheirOwnItems() {
        for (var block : new net.minecraft.world.level.block.Block[]{Blocks.OAK_LOG, Blocks.JUNGLE_LOG,
                Blocks.STRIPPED_OAK_LOG, Blocks.STRIPPED_JUNGLE_LOG}) {
            // The unit-test bootstrap does not load vanilla item component data.
            block.asItem().builtInRegistryHolder().bindComponents(net.minecraft.core.component.DataComponentMap.builder()
                    .set(DataComponents.MAX_STACK_SIZE, 64).build());
            for (var state : block.getStateDefinition().getPossibleStates()) {
                for (boolean data : new boolean[]{false, true}) {
                    var picked = state.getCloneItemStack(BlockPos.ZERO, null, data, null);
                    assertTrue(picked.is(block.asItem())); assertFalse(picked.has(DataComponents.BLOCK_ENTITY_DATA));
                }
            }
        }
        for (var tree : OrchardContent.TREES.values()) {
            for (var state : tree.leaves().get().getStateDefinition().getPossibleStates()) {
                for (boolean data : new boolean[]{false, true}) {
                    assertTrue(state.getCloneItemStack(BlockPos.ZERO, null, data, null).is(tree.leaves().get().asItem()));
                }
            }
        }
    }
}
