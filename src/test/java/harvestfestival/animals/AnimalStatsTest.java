package harvestfestival.animals;

import com.mojang.serialization.JsonOps;
import harvestfestival.core.SizeableSize;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.UUID;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AnimalStatsTest {
    @Test
    void codecAndStreamCodecRoundTripPreservesAllFields() {
        UUID owner = UUID.fromString("11111111-2222-3333-4444-555555555555");
        AnimalStats original = new AnimalStats(
                true, AnimalSpecies.SHEEP, java.util.Optional.of(owner),
                42, -1, true, 18_500,
                true, true, false,
                3, 2, 1,
                true, true, 5, 12,
                true, 60, true, 4, true, 99L);

        var json = AnimalStats.CODEC.encodeStart(JsonOps.INSTANCE, original).getOrThrow();
        AnimalStats fromJson = AnimalStats.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
        assertEquals(original, fromJson);

        ByteBuf buf = Unpooled.buffer();
        try {
            AnimalStats.STREAM_CODEC.encode(buf, original);
            assertEquals(original, AnimalStats.STREAM_CODEC.decode(buf));
            assertEquals(0, buf.readableBytes());
        } finally {
            buf.release();
        }

        SyncAnimalStatsPayload syncPayload = new SyncAnimalStatsPayload(42, original);
        ByteBuf syncBuf = Unpooled.buffer();
        try {
            SyncAnimalStatsPayload.STREAM_CODEC.encode(syncBuf, syncPayload);
            assertEquals(syncPayload, SyncAnimalStatsPayload.STREAM_CODEC.decode(syncBuf));
            assertEquals(0, syncBuf.readableBytes());
        } finally {
            syncBuf.release();
        }

        AnimalHappinessPayload happinessPayload = new AnimalHappinessPayload(42, 100);
        ByteBuf hapBuf = Unpooled.buffer();
        try {
            AnimalHappinessPayload.STREAM_CODEC.encode(hapBuf, happinessPayload);
            assertEquals(happinessPayload, AnimalHappinessPayload.STREAM_CODEC.decode(hapBuf));
            assertEquals(0, hapBuf.readableBytes());
        } finally {
            hapBuf.release();
        }
    }

    @Test
    void pettingFeedingCleaningHealingAndHurtMatchOriginalBonuses() {
        // Cow bonuses: pet=100, feed=70, clean=30 (at 127), heal=-100, hurt=-10
        AnimalStats cow = AnimalStats.createDefault(AnimalSpecies.COW, null);
        var pet1 = cow.pet();
        assertTrue(pet1.changed());
        assertEquals(100, pet1.happinessDelta());
        assertTrue(pet1.stats().beenLoved());
        assertFalse(pet1.stats().pet().changed()); // Once per day

        var feed1 = pet1.stats().feed();
        assertTrue(feed1.changed());
        assertEquals(70, feed1.happinessDelta());
        assertTrue(feed1.stats().hasEaten());
        assertFalse(feed1.stats().feed().changed()); // Once per day

        // Cleanliness steps by 20 up to 127; bonus awarded on reaching 127
        AnimalStats cleaning = feed1.stats();
        for (int i = 0; i < 6; i++) {
            var c = cleaning.clean();
            assertTrue(c.changed());
            assertEquals(0, c.happinessDelta());
            cleaning = c.stats();
        }
        var finalClean = cleaning.clean();
        assertTrue(finalClean.changed());
        assertEquals(30, finalClean.happinessDelta());
        assertTrue(finalClean.stats().isClean());
        assertFalse(finalClean.stats().clean().changed());

        var hurt = finalClean.stats().hurt();
        assertEquals(-10, hurt.happinessDelta());
        assertEquals(190, hurt.stats().happiness());

        // Chicken feed bonus is 100, cannot be cleaned
        AnimalStats chicken = AnimalStats.createDefault(AnimalSpecies.CHICKEN, null);
        assertEquals(100, chicken.feed().happinessDelta());
        assertFalse(chicken.clean().changed());
    }

    @Test
    void dailyCycleHandlesIdempotencySicknessRecoveryCleanlinessProductionAndDeath() {
        RandomSource random = RandomSource.create(12345L);
        AnimalStats cow = AnimalStats.createDefault(AnimalSpecies.COW, null);

        // Cycle 0 is ignored
        assertFalse(cow.newDay(0L, 30, random).processed());

        // Day 1 unfed -> becomes sick, lifespan=1, daysNotFed=1, product refreshed (cow=1 day)
        var day1 = cow.newDay(1L, 30, random);
        assertTrue(day1.processed());
        assertFalse(day1.died());
        assertTrue(day1.becameSick());
        assertTrue(day1.stats().isSick());
        assertTrue(day1.refreshedProduct());
        assertEquals(1, day1.stats().currentLifespan());
        assertEquals(1, day1.stats().daysNotFed());
        assertFalse(day1.stats().canProduce());

        // Idempotent replay of same cycle
        var replay = day1.stats().newDay(1L, 30, random);
        assertFalse(replay.processed());
        assertEquals(day1.stats(), replay.stats());

        // Feed and proceed to Day 2 -> recovers from sickness
        AnimalStats fed = day1.stats().feed().stats();
        var day2 = fed.newDay(2L, 30, random);
        assertTrue(day2.processed());
        assertFalse(day2.stats().isSick());
        assertTrue(day2.recoveredFromSickness());
        assertTrue(day2.stats().canProduce());
        assertEquals(0, day2.stats().daysNotFed());

        // Sheep production interval is 7 days
        AnimalStats sheep = AnimalStats.createDefault(AnimalSpecies.SHEEP, null);
        for (long c = 1; c <= 6; c++) {
            var res = sheep.feed().stats().newDay(c, 30, random);
            assertFalse(res.refreshedProduct(), "Sheep should not refresh before day 7");
            sheep = res.stats();
        }
        var sheepDay7 = sheep.feed().stats().newDay(7L, 30, random);
        assertTrue(sheepDay7.refreshedProduct());
        assertEquals(0, sheepDay7.stats().daysPassed());
        assertEquals(0, sheepDay7.stats().producedProducts());

        // Cleanliness preStress/postStress resets positive cleanliness to 0
        AnimalStats cleanSheep = AnimalStats.createDefault(AnimalSpecies.SHEEP, null).clean().stats();
        assertEquals(20, cleanSheep.cleanliness());
        assertEquals(0, cleanSheep.newDay(1L, 30, random).stats().cleanliness());

        // Bihourly sunlight exposure grants bonus only on two consecutive sunny checks
        AnimalStats sun = AnimalStats.createDefault(AnimalSpecies.CHICKEN, null);
        var check1 = sun.onBihourlyCheck(true);
        assertTrue(check1.changed());
        assertEquals(0, check1.happinessDelta());
        var check2 = check1.stats().onBihourlyCheck(true);
        assertTrue(check2.changed());
        assertEquals(5, check2.happinessDelta());
        var check3 = check2.stats().onBihourlyCheck(false);
        assertEquals(0, check3.happinessDelta());

        // Sick animal does not gain passive sunlight happiness and clears wasOutsideInSun
        AnimalStats sickSun = AnimalStats.createDefault(AnimalSpecies.CHICKEN, null)
                .onBihourlyCheck(true).stats()
                .newDay(1L, 30, random).stats();
        assertTrue(sickSun.isSick());
        assertTrue(sickSun.wasOutsideInSun());
        var sickCheck1 = sickSun.onBihourlyCheck(true);
        assertTrue(sickCheck1.changed());
        assertEquals(0, sickCheck1.happinessDelta());
        assertFalse(sickCheck1.stats().wasOutsideInSun());
        var sickCheck2 = sickCheck1.stats().onBihourlyCheck(true);
        assertFalse(sickCheck2.changed());
        assertEquals(0, sickCheck2.happinessDelta());

        // Managed vanilla sheep shearing eligibility
        AnimalStats healthySheep = AnimalStats.createDefault(AnimalSpecies.SHEEP, null);
        assertTrue(AnimalEvents.canShearManagedSheep(false, false, healthySheep));
        assertFalse(AnimalEvents.canShearManagedSheep(true, false, healthySheep));
        assertFalse(AnimalEvents.canShearManagedSheep(false, true, healthySheep));
        assertFalse(AnimalEvents.canShearManagedSheep(false, false, healthySheep.recordProduced(1)));
        AnimalStats sickSheep = healthySheep.newDay(1L, 30, random).stats();
        assertTrue(sickSheep.isSick());
        assertFalse(AnimalEvents.canShearManagedSheep(false, false, sickSheep));

        // Death when exceeding maxLifespan
        int maxDays = AnimalSpecies.CHICKEN.maxLifespanDays(30);
        AnimalStats oldChicken = AnimalStats.createDefault(AnimalSpecies.CHICKEN, null);
        AnimalStats aged = new AnimalStats(
                true, AnimalSpecies.CHICKEN, oldChicken.owner(),
                maxDays + 1, -1, false, 1000,
                false, false, false,
                0, 1, 0,
                false, false, 0, 0,
                false, 0, false, 0, false, 0L);
        var oldOutcome = aged.newDay(10L, 30, random);
        assertTrue(oldOutcome.died());
        assertTrue(oldOutcome.stats().hasDied());
    }

    @Test
    void rollProductSizeUsesWeightedHappinessAndDeathChanceMatchesOriginal() {
        RandomSource random = RandomSource.create(99L);
        AnimalStats low = AnimalStats.createDefault(AnimalSpecies.COW, null);
        for (int i = 0; i < 20; i++) {
            assertEquals(SizeableSize.SMALL, low.rollProductSize(random));
        }

        // Death chance: daysNotFed=10 -> max(1, 45 - 30) = 15
        AnimalStats hungry = new AnimalStats(
                true, AnimalSpecies.COW, low.owner(),
                0, 10, false, 0,
                false, false, false,
                0, 1, 0,
                false, false, 0, 0,
                false, 0, false, 0, false, 0L);
        assertEquals(15, hungry.deathChance());

        // Death chance when fed and max happiness -> 200
        AnimalStats happy = new AnimalStats(
                true, AnimalSpecies.COW, low.owner(),
                0, -1, false, AnimalStats.MAX_HAPPINESS,
                false, false, false,
                0, 1, 0,
                false, false, 0, 0,
                false, 0, false, 0, false, 0L);
        assertEquals(200, happy.deathChance());
    }
}
