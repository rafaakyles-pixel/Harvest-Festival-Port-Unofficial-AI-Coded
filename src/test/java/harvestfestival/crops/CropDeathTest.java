package harvestfestival.crops;

import harvestfestival.calendar.Season;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.nbt.NbtOps;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class CropDeathTest {
    @TempDir Path directory;

    @Test void exhaustiveWeightsGiveTwentyFiveThirtyNineThirtySixWithOneDraw() {
        var totals = new EnumMap<CropDeath.Result, Integer>(CropDeath.Result.class);
        for (int i = 0; i < 100; i++) {
            int draw = i; var calls = new AtomicInteger();
            totals.merge(CropDeath.roll(bound -> { assertEquals(100, bound); calls.incrementAndGet(); return draw; }), 1, Integer::sum);
            assertEquals(1, calls.get());
        }
        assertEquals(25, totals.get(CropDeath.Result.WITHERED));
        assertEquals(30, totals.get(CropDeath.Result.WOOD));
        assertEquals(9, totals.get(CropDeath.Result.ROCK));
        assertEquals(36, totals.get(CropDeath.Result.WEED));
    }

    @Test void actualTagsReachAllThirteenResourcesWithoutRerollingWeed() throws Exception {
        try (var resources = new CropTestSupport(directory)) {
            var found = new HashSet<net.minecraft.world.level.block.Block>();
            for (var result : new CropDeath.Result[]{CropDeath.Result.WOOD, CropDeath.Result.ROCK}) {
                for (int i=0; i<6; i++) {
                    int selected = i;
                    var state = CropDeath.select(result, bound -> { assertEquals(6, bound); return selected; });
                    assertNotNull(state); found.add(state.getBlock());
                }
            }
            var weed = CropDeath.select(CropDeath.Result.WEED, bound -> { fail("Original weed branch has no variant draw"); return 0; });
            found.add(weed.getBlock());
            assertEquals(13, found.size());
            assertNull(CropDeath.select(CropDeath.Result.WITHERED, bound -> { fail(); return 0; }));
            for (var block : FieldResources.ALL.values()) assertTrue(found.contains(block.get()));
        }
    }

    @Test void seasonalAndDroughtDeathsQualifyButRescueDedicatedAndDeadReloadDoNot() throws Exception {
        try (var resources = new CropTestSupport(directory)) {
            var definition = CropTestSupport.turnip();
            var before = new CropState(definition.id(), 2, 3, false, 0);
            var seasonal = CropLifecycle.newDay(before, definition, Season.SUMMER, true, true);
            assertTrue(CropDeath.eligible(before, seasonal, definition));
            var dry = CropLifecycle.newDay(before, definition, Season.SPRING, false, false);
            assertTrue(CropDeath.eligible(before, dry, definition));
            assertFalse(CropDeath.eligible(before, CropLifecycle.newDay(before, definition, Season.SPRING, true, false), definition));
            assertFalse(CropDeath.eligible(before, CropLifecycle.newDay(before, definition, Season.SPRING, false, true), definition));
            var loaded = CropState.CODEC.parse(NbtOps.INSTANCE, CropState.CODEC.encodeStart(NbtOps.INSTANCE, dry).getOrThrow()).getOrThrow();
            assertFalse(CropDeath.eligible(loaded, CropLifecycle.newDay(loaded, definition, Season.SUMMER, false, false), definition));
            assertFalse(CropDeath.eligible(before, seasonal, null));
            assertFalse(CropDeath.eligible(CropState.INVALID, seasonal, definition));
        }
    }

    @Test void replacementCommitsOnlyOnceAndFailureDoesNotInvalidateCrop() throws Exception {
        try (var resources = new CropTestSupport(directory)) {
            var definition = CropTestSupport.turnip();
            var before = CropState.planted(definition.id());
            var next = CropLifecycle.newDay(before, definition, Season.SUMMER, false, false);
            var entity = CropRegrowthTest.entity(before);
            assertFalse(CropDeath.commit(entity, definition, next, () -> false));
            assertEquals(before, entity.crop());
            var writes = new AtomicInteger();
            assertTrue(CropDeath.commit(entity, definition, next, () -> { writes.incrementAndGet(); return true; }));
            assertEquals(CropState.INVALID, entity.crop());
            assertFalse(CropDeath.commit(entity, definition, next, () -> { writes.incrementAndGet(); return true; }));
            assertEquals(1, writes.get());
            assertFalse(CropLifecycle.canHarvest(entity.crop(), definition));
        }
    }
}
