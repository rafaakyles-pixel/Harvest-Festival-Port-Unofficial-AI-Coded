package harvestfestival.calendar;

import harvestfestival.crops.CropDailyUpdates;
import java.util.Optional;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SeasonServiceTest {
    @Test
    void defaultServicePreservesOverworldAndReturnsEmptyInNetherAndEnd() {
        SeasonService defaults = SeasonService.defaultService();
        assertEquals(Optional.of(Season.SPRING), defaults.getAgriculturalSeason(Level.OVERWORLD, Season.SPRING));
        assertEquals(Optional.of(Season.WINTER), defaults.getAgriculturalSeason(Level.OVERWORLD, Season.WINTER));
        assertEquals(Optional.empty(), defaults.getAgriculturalSeason(Level.NETHER, Season.SUMMER));
        assertEquals(Optional.empty(), defaults.getAgriculturalSeason(Level.END, Season.AUTUMN));
        assertFalse(defaults.isGreenhouse(null, net.minecraft.core.BlockPos.ZERO));
    }

    @Test
    void customSeasonServiceOverridesAndResetsCleanly() {
        try {
            SeasonService custom = new SeasonService() {
                @Override
                public Season getSeason(MinecraftServer server) {
                    return Season.WINTER;
                }

                @Override
                public Season getSeason(Level level) {
                    return Season.WINTER;
                }

                @Override
                public Optional<Season> getAgriculturalSeason(ResourceKey<Level> dimension, Season baseSeason) {
                    return Optional.of(Season.SUMMER);
                }
            };
            SeasonService.register(custom);
            assertSame(custom, SeasonService.get());
            assertEquals(Season.SUMMER, CropDailyUpdates.seasonForDimension(Level.NETHER, Season.WINTER));
            assertThrows(NullPointerException.class, () -> SeasonService.register(null));
        } finally {
            SeasonService.reset();
        }
        assertSame(SeasonService.defaultService(), SeasonService.get());
        assertNull(CropDailyUpdates.seasonForDimension(Level.NETHER, Season.WINTER));
        assertEquals(Season.WINTER, CropDailyUpdates.seasonForDimension(Level.OVERWORLD, Season.WINTER));
    }
}
