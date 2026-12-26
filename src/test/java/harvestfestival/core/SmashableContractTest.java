package harvestfestival.core;

import harvestfestival.crops.CropTestSupport;
import java.nio.file.Path;
import java.util.List;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class SmashableContractTest {
    @TempDir Path directory;

    @AfterEach
    void tearDown() {
        SmashableContract.reset();
    }

    @Test
    void resolverMatchesTypeTierAndUsabilityAndResetsCleanly() throws Exception {
        try (var fixture = new CropTestSupport(directory)) {
            assertNull(SmashableContract.resolveTool(new ItemStack(Items.IRON_AXE)));
            assertNull(SmashableContract.asSmashable(Blocks.STONE.defaultBlockState()));

            BlockState branch = harvestfestival.crops.FieldResources.ALL.get("branch_medium").get().defaultBlockState();
            assertFalse(SmashableContract.canSmash(branch, new ItemStack(Items.IRON_AXE)));

            SmashableContract.registerToolResolver(tool -> {
                if (tool.is(Items.WOODEN_AXE)) return new SmashableContract.ToolMatch(SmashableContract.ToolType.AXE, 0, true);
                if (tool.is(Items.STONE_AXE)) return new SmashableContract.ToolMatch(SmashableContract.ToolType.AXE, 1, true);
                if (tool.is(Items.GOLDEN_AXE)) return new SmashableContract.ToolMatch(SmashableContract.ToolType.AXE, 3, false);
                if (tool.is(Items.IRON_PICKAXE)) return new SmashableContract.ToolMatch(SmashableContract.ToolType.HAMMER, 2, true);
                return null;
            });

            assertFalse(SmashableContract.canSmash(branch, new ItemStack(Items.WOODEN_AXE)), "Tier 0 < required 1");
            assertTrue(SmashableContract.canSmash(branch, new ItemStack(Items.STONE_AXE)), "Tier 1 >= required 1");
            assertFalse(SmashableContract.canSmash(branch, new ItemStack(Items.GOLDEN_AXE)), "Broken tool cannot smash");
            assertFalse(SmashableContract.canSmash(branch, new ItemStack(Items.IRON_PICKAXE)), "Wrong tool type");
            assertFalse(SmashableContract.canSmash(branch, null));

            var smashable = SmashableContract.asSmashable(branch);
            assertNotNull(smashable);
            assertTrue(smashable.canSmashWith(branch, SmashableContract.ToolType.AXE, 1));
            assertEquals(List.of(new ItemStack(Items.OAK_LOG, 2)).getFirst().getCount(),
                    smashable.smashDrops(branch, 1, RandomSource.create(1)).getFirst().getCount());

            SmashableContract.reset();
            assertFalse(SmashableContract.canSmash(branch, new ItemStack(Items.STONE_AXE)));
        }
    }
}
