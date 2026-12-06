package harvestfestival.tools;

import com.google.gson.JsonParser;
import harvestfestival.crops.AgriculturalRain;
import harvestfestival.crops.CropTestSupport;
import java.io.InputStreamReader;
import java.nio.file.Path;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.NbtOps;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class MoistureRulesTest {
    @TempDir Path directory;

    @Test void bundledDefaultIsTrueAndMalformedOptionsAreRejected() throws Exception {
        try (var reader = new InputStreamReader(getClass().getResourceAsStream(
                "/data/harvestfestival/tools/moisture.json"), java.nio.charset.StandardCharsets.UTF_8)) {
            assertTrue(MoistureRules.parse(JsonParser.parseReader(reader).getAsJsonObject()));
        }
        for (String value : new String[]{"null", "1", "\"false\"", "[]"})
            assertThrows(IllegalArgumentException.class, () -> MoistureRules.parse(JsonParser.parseString(
                    "{\"disable_vanilla_moisture\":" + value + "}").getAsJsonObject()));
    }

    @Test void reloadSwitchesAppliedMixinAndResetRestoresDefault() throws Exception {
        try (var resources = new CropTestSupport(directory)) {
            var soil = Blocks.FARMLAND.defaultBlockState();
            for (boolean disabled : new boolean[]{true, false, true}) {
                MoistureRules.INSTANCE.apply(disabled, resources.manager, null);
                if (disabled) assertDoesNotThrow(() -> soil.randomTick(null, BlockPos.ZERO, RandomSource.create()));
                else assertThrows(NullPointerException.class, () -> soil.randomTick(null, BlockPos.ZERO, RandomSource.create()));
                // A null world distinguishes entering vanilla from interception; it is not gameplay evidence.
            }
        } finally { MoistureRules.INSTANCE.reset(); }
        assertTrue(MoistureRules.INSTANCE.disablesVanillaMoisture());
    }

    @Test void bothOptionsPreserveDailyRainDryingAndPersistedMoisture() throws Exception {
        try (var resources = new CropTestSupport(directory)) {
            for (boolean disabled : new boolean[]{true, false}) {
                MoistureRules.INSTANCE.apply(disabled, resources.manager, null);
                var soil = Blocks.FARMLAND.defaultBlockState();
                soil = AgriculturalRain.soilDay(soil, harvestfestival.crops.CropContent.CROP.get().defaultBlockState(), true);
                assertTrue(FarmlandSoil.watered(soil));
                soil = BlockState.CODEC.parse(NbtOps.INSTANCE,
                        BlockState.CODEC.encodeStart(NbtOps.INSTANCE, soil).getOrThrow()).getOrThrow();
                assertEquals(7, soil.getValue(FarmlandBlock.MOISTURE));
                assertSame(soil, AgriculturalRain.hydrate(soil));
                soil = AgriculturalRain.soilDay(soil, harvestfestival.crops.CropContent.CROP.get().defaultBlockState(), false);
                assertEquals(3, soil.getValue(FarmlandBlock.MOISTURE));
                soil = AgriculturalRain.soilDay(soil, harvestfestival.crops.CropContent.CROP.get().defaultBlockState(), false);
                assertEquals(0, soil.getValue(FarmlandBlock.MOISTURE));
                assertSame(soil, AgriculturalRain.soilDay(soil, harvestfestival.crops.CropContent.CROP.get().defaultBlockState(), false));
            }
        } finally { MoistureRules.INSTANCE.reset(); }
    }
}

