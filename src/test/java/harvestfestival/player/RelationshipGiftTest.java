package harvestfestival.player;

import com.mojang.serialization.JsonOps;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import harvestfestival.calendar.CalendarDate;
import harvestfestival.calendar.Season;
import io.netty.buffer.Unpooled;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class RelationshipGiftTest {
    private static final Identifier ABI = Identifier.parse("harvestfestival:abi");
    private static final Identifier ASHLEE = Identifier.parse("harvestfestival:ashlee");

    @TempDir Path directory;

    @Test
    void codecAndStreamCodecRoundTripGiftedAndBirthdayGiftAndLoadLegacySaves() throws Exception {
        var holder = new SavedHolder();
        PlayerRelationships.giveGiftOn(holder, ABI, 1_000, true);
        PlayerRelationships.talkToOn(holder, ABI);

        SavedHolder reopened = reopen(holder);
        RelationshipData data = reopened.getData(PlayerRelationships.RELATIONSHIPS);
        assertEquals(10_100, data.points(ABI));
        assertTrue(data.hasStatus(ABI, RelationStatus.GIFTED));
        assertTrue(data.hasStatus(ABI, RelationStatus.BIRTHDAY_GIFT));
        assertTrue(data.hasStatus(ABI, RelationStatus.MET));
        assertTrue(data.hasStatus(ABI, RelationStatus.TALKED));

        var buffer = Unpooled.buffer();
        try {
            RelationshipData.STREAM_CODEC.encode(buffer, data);
            assertEquals(data, RelationshipData.STREAM_CODEC.decode(buffer));
            assertFalse(buffer.isReadable());
        } finally {
            buffer.release();
        }

        // Legacy NBT containing only met/talked statuses remains valid
        var legacyJson = new Gson().fromJson(
                "{\"points\":{\"harvestfestival:abi\":2500},\"statuses\":{\"harvestfestival:abi\":[\"met\",\"talked\"]}}",
                JsonObject.class);
        RelationshipData legacy = RelationshipData.CODEC.parse(JsonOps.INSTANCE, legacyJson).getOrThrow();
        assertEquals(2_500, legacy.points(ABI));
        assertEquals(Set.of(RelationStatus.MET, RelationStatus.TALKED), legacy.statuses(ABI));
        assertFalse(legacy.hasStatus(ABI, RelationStatus.GIFTED));
        assertFalse(legacy.hasStatus(ABI, RelationStatus.BIRTHDAY_GIFT));
    }

    @Test
    void dailyGiftAppliesOncePerDayAndZeroPointsDoNotMarkGifted() {
        var holder = new SavedHolder();

        // Zero quality points do not consume the daily gift slot
        assertFalse(PlayerRelationships.giveGiftOn(holder, ABI, 0, false));
        assertFalse(holder.getData(PlayerRelationships.RELATIONSHIPS).hasStatus(ABI, RelationStatus.GIFTED));

        assertTrue(PlayerRelationships.giveGiftOn(holder, ABI, 500, false));
        assertEquals(500, holder.getData(PlayerRelationships.RELATIONSHIPS).points(ABI));
        assertTrue(holder.getData(PlayerRelationships.RELATIONSHIPS).hasStatus(ABI, RelationStatus.GIFTED));
        assertFalse(holder.getData(PlayerRelationships.RELATIONSHIPS).hasStatus(ABI, RelationStatus.MET));

        // Second gift same day is ignored
        assertFalse(PlayerRelationships.giveGiftOn(holder, ABI, 1_000, false));
        assertEquals(500, holder.getData(PlayerRelationships.RELATIONSHIPS).points(ABI));
    }

    @Test
    void birthdayMultiplierAppliesOncePerSeasonClampsNegativeAndResetsSeasonally() {
        var holder = new SavedHolder();

        // Birthday gift multiplies positive points by 10 and marks BIRTHDAY_GIFT
        assertTrue(PlayerRelationships.giveGiftOn(holder, ABI, 1_000, true));
        assertEquals(10_000, holder.getData(PlayerRelationships.RELATIONSHIPS).points(ABI));
        assertTrue(holder.getData(PlayerRelationships.RELATIONSHIPS).hasStatus(ABI, RelationStatus.GIFTED));
        assertTrue(holder.getData(PlayerRelationships.RELATIONSHIPS).hasStatus(ABI, RelationStatus.BIRTHDAY_GIFT));

        // Next day in the SAME season: GIFTED cleared, BIRTHDAY_GIFT kept (no 10x again)
        CalendarDate day1 = CalendarDate.of(27, Season.WINTER, 1);
        CalendarDate day2 = CalendarDate.of(28, Season.WINTER, 1);
        PlayerRelationships.resetDailyOn(holder, day1, day2);

        assertFalse(holder.getData(PlayerRelationships.RELATIONSHIPS).hasStatus(ABI, RelationStatus.GIFTED));
        assertTrue(holder.getData(PlayerRelationships.RELATIONSHIPS).hasStatus(ABI, RelationStatus.BIRTHDAY_GIFT));

        assertTrue(PlayerRelationships.giveGiftOn(holder, ABI, 1_000, true));
        assertEquals(11_000, holder.getData(PlayerRelationships.RELATIONSHIPS).points(ABI));

        // Season change clears both GIFTED and BIRTHDAY_GIFT
        CalendarDate nextSeason = CalendarDate.of(1, Season.SPRING, 2);
        PlayerRelationships.resetDailyOn(holder, day2, nextSeason);
        assertFalse(holder.getData(PlayerRelationships.RELATIONSHIPS).hasStatus(ABI, RelationStatus.GIFTED));
        assertFalse(holder.getData(PlayerRelationships.RELATIONSHIPS).hasStatus(ABI, RelationStatus.BIRTHDAY_GIFT));

        // Negative birthday gift (-800 * 10 = -8000) clamps at 0
        PlayerRelationships.setPointsOn(holder, ASHLEE, 5_000);
        assertTrue(PlayerRelationships.giveGiftOn(holder, ASHLEE, -800, true));
        assertEquals(0, holder.getData(PlayerRelationships.RELATIONSHIPS).points(ASHLEE));
        assertTrue(holder.getData(PlayerRelationships.RELATIONSHIPS).hasStatus(ASHLEE, RelationStatus.BIRTHDAY_GIFT));
    }

    private SavedHolder reopen(SavedHolder holder) throws Exception {
        var file = directory.resolve("relationships_gift.dat");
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
