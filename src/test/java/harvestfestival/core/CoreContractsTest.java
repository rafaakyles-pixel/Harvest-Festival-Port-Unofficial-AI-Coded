package harvestfestival.core;

import harvestfestival.crops.CropPair;
import harvestfestival.crops.CropTestSupport;
import harvestfestival.tools.FarmlandSoil;
import harvestfestival.tools.PreparedSoilBlock;
import harvestfestival.tools.SickleArea;
import harvestfestival.tools.ToolContent;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class CoreContractsTest {
    @TempDir Path directory;

    @Test
    void soilContractSupportsDefaultLifecycleCustomOverrideToolsMigrationAndReset() throws Exception {
        SoilContract.Policy previous = SoilContract.active();
        try (var resources = new CropTestSupport(directory)) {
            SoilContract.reset();
            assertEquals("harvestfestival:crops", HfTags.CROPS.location().toString());
            assertEquals("harvestfestival:crop_soils", HfTags.CROP_SOILS.location().toString());
            assertEquals("harvestfestival:greenhouse_glass", HfTags.GREENHOUSE_GLASS.location().toString());
            assertEquals("harvestfestival:sickles", HfTags.SICKLES.location().toString());

            BlockState wet = Blocks.FARMLAND.defaultBlockState().setValue(FarmlandBlock.MOISTURE, 7);
            assertTrue(SoilContract.managed(wet));
            assertTrue(SoilContract.watered(wet));
            BlockState mid = SoilContract.dry(wet, Blocks.AIR.defaultBlockState());
            assertEquals(3, mid.getValue(FarmlandBlock.MOISTURE));
            BlockState dry = SoilContract.dry(mid, Blocks.AIR.defaultBlockState());
            assertEquals(0, dry.getValue(FarmlandBlock.MOISTURE));
            assertEquals(Blocks.DIRT.defaultBlockState(), SoilContract.dry(dry, Blocks.AIR.defaultBlockState()));

            BlockState legacyWet = ToolContent.PREPARED_SOIL.get().defaultBlockState().setValue(PreparedSoilBlock.WATERED, true);
            BlockState legacyDry = ToolContent.PREPARED_SOIL.get().defaultBlockState().setValue(PreparedSoilBlock.WATERED, false);
            assertFalse(SoilContract.defaultPolicy().needsMigration(legacyWet));
            assertSame(legacyWet, SoilContract.defaultPolicy().migrate(legacyWet));

            SoilContract.register(new SoilContract.Policy() {
                @Override public boolean managed(BlockState state) { return state.is(Blocks.STONE); }
                @Override public boolean watered(BlockState state) { return state.is(Blocks.STONE); }
                @Override public BlockState dry(BlockState state, BlockState above) { return Blocks.COBBLESTONE.defaultBlockState(); }
                @Override public boolean needsMigration(BlockState state) { return state.is(Blocks.STONE); }
                @Override public BlockState migrate(BlockState state) { return Blocks.ANDESITE.defaultBlockState(); }
            });
            assertTrue(SoilContract.managed(Blocks.STONE.defaultBlockState()));
            assertEquals(Blocks.ANDESITE.defaultBlockState(), SoilContract.migrate(Blocks.STONE.defaultBlockState()));

            FarmlandSoil.registerContract();
            assertTrue(SoilContract.needsMigration(legacyWet));
            assertTrue(SoilContract.needsMigration(legacyDry));
            assertEquals(7, SoilContract.migrate(legacyWet).getValue(FarmlandBlock.MOISTURE));
            assertEquals(0, SoilContract.migrate(legacyDry).getValue(FarmlandBlock.MOISTURE));

            assertThrows(NullPointerException.class, () -> SoilContract.register(null));
        } finally {
            SoilContract.register(previous);
        }
    }

    @Test
    void sickleContractCoordinatesCreativeBreakPairedHandlersAndReset() {
        try {
            SickleContract.reset();
            AtomicBoolean removed = new AtomicBoolean(false);
            assertTrue(SickleContract.creativeBreak(null, BlockPos.ZERO, null, ItemStack.EMPTY, () -> {
                removed.set(true);
                return true;
            }));
            assertTrue(removed.get());
            assertEquals(BlockPos.ZERO, SickleContract.partner(null, BlockPos.ZERO));
            assertTrue(SickleContract.permitted(null, BlockPos.ZERO, null, ItemStack.EMPTY));

            AtomicBoolean customInvoked = new AtomicBoolean(false);
            SickleContract.setCreativeBreakHandler((level, pos, owner, tool, remove) -> {
                customInvoked.set(true);
                return false;
            });
            assertFalse(SickleContract.creativeBreak(null, BlockPos.ZERO, null, ItemStack.EMPTY, () -> true));
            assertTrue(customInvoked.get());

            AtomicInteger permitCalls = new AtomicInteger(0);
            BlockPos expectedPartner = new BlockPos(0, 1, 0);
            SickleContract.PairedBlockHandler handler = new SickleContract.PairedBlockHandler() {
                @Override
                public BlockPos partner(net.minecraft.server.level.ServerLevel level, BlockPos pos) {
                    return expectedPartner;
                }

                @Override
                public boolean permitted(net.minecraft.server.level.ServerLevel level, BlockPos pos,
                        net.minecraft.world.entity.player.Player player, ItemStack tool) {
                    permitCalls.incrementAndGet();
                    return pos.getY() >= 0;
                }
            };
            SickleContract.registerPairedBlockHandler(handler);
            SickleContract.registerPairedBlockHandler(handler);
            assertEquals(expectedPartner, SickleContract.partner(null, BlockPos.ZERO));
            assertTrue(SickleContract.permitted(null, BlockPos.ZERO, null, ItemStack.EMPTY));
            assertEquals(1, permitCalls.get());
            assertFalse(SickleContract.permitted(null, new BlockPos(0, -1, 0), null, ItemStack.EMPTY));

            assertThrows(NullPointerException.class, () -> SickleContract.setCreativeBreakHandler(null));
            assertThrows(NullPointerException.class, () -> SickleContract.registerPairedBlockHandler(null));
        } finally {
            SickleContract.reset();
            assertEquals(BlockPos.ZERO, SickleContract.partner(null, BlockPos.ZERO));
            assertTrue(SickleContract.permitted(null, new BlockPos(0, -1, 0), null, ItemStack.EMPTY));
            SickleContract.setCreativeBreakHandler(SickleArea::creativeBreak);
            CropPair.registerContract();
        }
    }
}
