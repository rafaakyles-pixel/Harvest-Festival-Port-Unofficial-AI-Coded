package harvestfestival.player;

import harvestfestival.calendar.CalendarDate;
import harvestfestival.calendar.Season;
import io.netty.buffer.Unpooled;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Stream;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.neoforged.neoforge.attachment.AttachmentHolder;
import net.neoforged.neoforge.attachment.AttachmentInternals;
import net.neoforged.neoforge.attachment.AttachmentType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class PlayerRelationshipsTest {
    private static final Identifier GODDESS = Identifier.parse("harvestfestival:goddess");
    private static final Identifier TIBERIUS = Identifier.parse("harvestfestival:tiberius");

    @TempDir Path directory;

    @Test
    void emptyByDefaultAndAfterLoadingMissingData() {
        var holder = new SavedHolder();
        assertEquals(RelationshipData.EMPTY, holder.getData(PlayerRelationships.RELATIONSHIPS));
        holder = new SavedHolder();
        holder.load(new CompoundTag());
        assertEquals(RelationshipData.EMPTY, holder.getData(PlayerRelationships.RELATIONSHIPS));
        assertEquals(0, holder.getData(PlayerRelationships.RELATIONSHIPS).points(GODDESS));
        assertFalse(holder.getData(PlayerRelationships.RELATIONSHIPS).hasStatus(GODDESS, RelationStatus.MET));
    }

    @Test
    void codecAndCompressedNbtRoundTripPreservesPointsAndStatusesAndNormalizesZero() throws Exception {
        var holder = new SavedHolder();
        PlayerRelationships.setPointsOn(holder, GODDESS, 15_000);
        PlayerRelationships.talkToOn(holder, TIBERIUS);
        PlayerRelationships.setPointsOn(holder, Identifier.parse("harvestfestival:jade"), 0);

        SavedHolder reopened = reopen(holder);
        RelationshipData data = reopened.getData(PlayerRelationships.RELATIONSHIPS);
        assertEquals(15_000, data.points(GODDESS));
        assertEquals(100, data.points(TIBERIUS));
        assertTrue(data.hasStatus(TIBERIUS, RelationStatus.MET));
        assertTrue(data.hasStatus(TIBERIUS, RelationStatus.TALKED));
        assertFalse(data.points().containsKey(Identifier.parse("harvestfestival:jade")));
    }

    @Test
    void holdersRemainIndependent() {
        var first = new SavedHolder();
        var second = new SavedHolder();
        PlayerRelationships.setPointsOn(first, GODDESS, 7_500);
        PlayerRelationships.talkToOn(first, GODDESS);

        assertEquals(0, second.getData(PlayerRelationships.RELATIONSHIPS).points(GODDESS));
        assertFalse(second.getData(PlayerRelationships.RELATIONSHIPS).hasStatus(GODDESS, RelationStatus.MET));
        assertEquals(7_600, first.getData(PlayerRelationships.RELATIONSHIPS).points(GODDESS));
    }

    @Test
    void deathCopyUsesRegisteredFlagAndNeoForgeSerialization() throws Exception {
        var flag = AttachmentType.class.getDeclaredField("copyOnDeath");
        flag.setAccessible(true);
        assertTrue(flag.getBoolean(PlayerRelationships.RELATIONSHIPS.get()));
        var method = AttachmentInternals.class.getDeclaredMethod(
                "copyAttachments",
                HolderLookup.Provider.class,
                AttachmentHolder.class,
                AttachmentHolder.class,
                Predicate.class
        );
        method.setAccessible(true);
        Predicate<AttachmentType<?>> deathFilter = type -> {
            try {
                return flag.getBoolean(type);
            } catch (IllegalAccessException ex) {
                throw new AssertionError(ex);
            }
        };

        var original = new SavedHolder();
        PlayerRelationships.setPointsOn(original, GODDESS, 25_000);
        PlayerRelationships.talkToOn(original, GODDESS);
        var replacement = new SavedHolder();
        method.invoke(null, HolderLookup.Provider.create(Stream.empty()), original, replacement, deathFilter);
        assertEquals(original.getData(PlayerRelationships.RELATIONSHIPS), replacement.getData(PlayerRelationships.RELATIONSHIPS));
    }

    @Test
    void streamCodecRoundTripsEmptyAndPopulatedDataWithoutTrailingBytes() {
        var populated = new RelationshipData(
                Map.of(GODDESS, 12_345, TIBERIUS, 50_000),
                Map.of(
                        GODDESS, Set.of(RelationStatus.MET),
                        TIBERIUS, Set.of(RelationStatus.MET, RelationStatus.TALKED)
                )
        );
        var buffer = Unpooled.buffer();
        try {
            for (RelationshipData value : java.util.List.of(RelationshipData.EMPTY, populated)) {
                RelationshipData.STREAM_CODEC.encode(buffer, value);
                assertEquals(value, RelationshipData.STREAM_CODEC.decode(buffer));
                assertFalse(buffer.isReadable());
            }
        } finally {
            buffer.release();
        }
    }

    @Test
    void clampsPointsToBoundsAndCalculatesHeartsAtExactThresholds() {
        assertEquals(0, RelationshipData.clampPoints(-500));
        assertEquals(50_000, RelationshipData.clampPoints(75_000));
        assertEquals(50_000, RelationshipData.EMPTY.addPoints(GODDESS, Integer.MAX_VALUE).points(GODDESS));
        assertEquals(0, RelationshipData.EMPTY.withPoints(GODDESS, 5_000).addPoints(GODDESS, Integer.MIN_VALUE).points(GODDESS));

        assertEquals(0, RelationshipData.heartsFor(-100));
        assertEquals(0, RelationshipData.heartsFor(0));
        assertEquals(0, RelationshipData.heartsFor(4_999));
        assertEquals(1, RelationshipData.heartsFor(5_000));
        assertEquals(1, RelationshipData.heartsFor(9_999));
        assertEquals(2, RelationshipData.heartsFor(10_000));
        assertEquals(9, RelationshipData.heartsFor(49_999));
        assertEquals(10, RelationshipData.heartsFor(50_000));
        assertEquals(10, RelationshipData.heartsFor(99_999));
    }

    @Test
    void dailyTalkGrantsMetAndDailyBonusOncePerDayAndResetsOnNewDay() {
        var holder = new SavedHolder();
        assertTrue(PlayerRelationships.talkToOn(holder, GODDESS));
        assertEquals(100, holder.getData(PlayerRelationships.RELATIONSHIPS).points(GODDESS));
        assertTrue(holder.getData(PlayerRelationships.RELATIONSHIPS).hasStatus(GODDESS, RelationStatus.MET));
        assertTrue(holder.getData(PlayerRelationships.RELATIONSHIPS).hasStatus(GODDESS, RelationStatus.TALKED));

        assertFalse(PlayerRelationships.talkToOn(holder, GODDESS));
        assertEquals(100, holder.getData(PlayerRelationships.RELATIONSHIPS).points(GODDESS));

        CalendarDate day1 = CalendarDate.of(1, Season.SPRING, 1);
        CalendarDate day2 = CalendarDate.of(2, Season.SPRING, 1);
        PlayerRelationships.resetDailyOn(holder, day1, day2);

        assertTrue(holder.getData(PlayerRelationships.RELATIONSHIPS).hasStatus(GODDESS, RelationStatus.MET));
        assertFalse(holder.getData(PlayerRelationships.RELATIONSHIPS).hasStatus(GODDESS, RelationStatus.TALKED));
        assertEquals(100, holder.getData(PlayerRelationships.RELATIONSHIPS).points(GODDESS));

        assertTrue(PlayerRelationships.talkToOn(holder, GODDESS));
        assertEquals(200, holder.getData(PlayerRelationships.RELATIONSHIPS).points(GODDESS));

        PlayerRelationships.setPointsOn(holder, TIBERIUS, 4_000);
        PlayerRelationships.talkToOn(holder, TIBERIUS);
        PlayerRelationships.clearPointsOn(holder, GODDESS);
        assertEquals(0, holder.getData(PlayerRelationships.RELATIONSHIPS).points(GODDESS));
        assertTrue(holder.getData(PlayerRelationships.RELATIONSHIPS).hasStatus(GODDESS, RelationStatus.MET));
        assertEquals(4_100, holder.getData(PlayerRelationships.RELATIONSHIPS).points(TIBERIUS));

        PlayerRelationships.clearAllPointsOn(holder);
        assertEquals(0, holder.getData(PlayerRelationships.RELATIONSHIPS).points(TIBERIUS));
        assertTrue(holder.getData(PlayerRelationships.RELATIONSHIPS).hasStatus(TIBERIUS, RelationStatus.MET));
    }

    private SavedHolder reopen(SavedHolder holder) throws Exception {
        var file = directory.resolve("relationships.dat");
        NbtIo.writeCompressed(holder.save(), file);
        var loaded = new SavedHolder();
        loaded.load(NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap()));
        return loaded;
    }

    private static final class SavedHolder extends AttachmentHolder {
        CompoundTag save() {
            var output = TagValueOutput.createWithoutContext(ProblemReporter.DISCARDING);
            serializeAttachments(output);
            return output.buildResult();
        }

        void load(CompoundTag tag) {
            deserializeAttachments(TagValueInput.create(
                    ProblemReporter.DISCARDING,
                    HolderLookup.Provider.create(Stream.empty()),
                    tag
            ));
        }
    }
}
