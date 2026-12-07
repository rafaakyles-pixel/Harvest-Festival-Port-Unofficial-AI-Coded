package harvestfestival.player;

import com.mojang.serialization.JsonOps;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import harvestfestival.calendar.BirthdayDate;
import harvestfestival.calendar.CalendarDate;
import harvestfestival.calendar.Season;
import io.netty.buffer.Unpooled;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Optional;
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
    private static final Identifier JENNI = Identifier.parse("harvestfestival:jenni");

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

    @Test
    void christmasGiftAppliesFiveXMultiplierPreservesOrdinalsResetsSeasonallyAndYieldsToBirthdayTenX() throws Exception {
        assertEquals(0, RelationStatus.MET.ordinal());
        assertEquals(1, RelationStatus.TALKED.ordinal());
        assertEquals(2, RelationStatus.GIFTED.ordinal());
        assertEquals(3, RelationStatus.BIRTHDAY_GIFT.ordinal());
        assertEquals(4, RelationStatus.CHRISTMAS_GIFT.ordinal());

        assertTrue(RelationshipData.isChristmas(CalendarDate.of(25, Season.WINTER, 1)));
        assertTrue(RelationshipData.isChristmas(CalendarDate.of(25, Season.WINTER, 4)));
        assertFalse(RelationshipData.isChristmas(CalendarDate.of(24, Season.WINTER, 1)));
        assertFalse(RelationshipData.isChristmas(CalendarDate.of(25, Season.SPRING, 1)));

        var holder = new SavedHolder();
        // Christmas x5 applies once per season
        assertTrue(PlayerRelationships.giveGiftOn(holder, ABI, 500, false, true));
        assertEquals(2_500, holder.getData(PlayerRelationships.RELATIONSHIPS).points(ABI));
        assertTrue(holder.getData(PlayerRelationships.RELATIONSHIPS).hasStatus(ABI, RelationStatus.GIFTED));
        assertTrue(holder.getData(PlayerRelationships.RELATIONSHIPS).hasStatus(ABI, RelationStatus.CHRISTMAS_GIFT));

        // Round-trip NBT and STREAM_CODEC with CHRISTMAS_GIFT
        SavedHolder reopened = reopen(holder);
        RelationshipData data = reopened.getData(PlayerRelationships.RELATIONSHIPS);
        assertEquals(2_500, data.points(ABI));
        assertTrue(data.hasStatus(ABI, RelationStatus.CHRISTMAS_GIFT));

        var buffer = Unpooled.buffer();
        try {
            RelationshipData.STREAM_CODEC.encode(buffer, data);
            assertEquals(data, RelationshipData.STREAM_CODEC.decode(buffer));
            assertFalse(buffer.isReadable());
        } finally {
            buffer.release();
        }

        // Next day in same season: GIFTED cleared, CHRISTMAS_GIFT retained (no second x5)
        CalendarDate winter25 = CalendarDate.of(25, Season.WINTER, 1);
        CalendarDate winter26 = CalendarDate.of(26, Season.WINTER, 1);
        PlayerRelationships.resetDailyOn(holder, winter25, winter26);
        assertFalse(holder.getData(PlayerRelationships.RELATIONSHIPS).hasStatus(ABI, RelationStatus.GIFTED));
        assertTrue(holder.getData(PlayerRelationships.RELATIONSHIPS).hasStatus(ABI, RelationStatus.CHRISTMAS_GIFT));
        assertTrue(PlayerRelationships.giveGiftOn(holder, ABI, 500, false, true));
        assertEquals(3_000, holder.getData(PlayerRelationships.RELATIONSHIPS).points(ABI));

        // Season change clears CHRISTMAS_GIFT
        PlayerRelationships.resetDailyOn(holder, winter26, CalendarDate.of(1, Season.SPRING, 2));
        assertFalse(holder.getData(PlayerRelationships.RELATIONSHIPS).hasStatus(ABI, RelationStatus.CHRISTMAS_GIFT));

        // Birthday x10 takes priority over Christmas x5 when both happen on the same day (not x50)
        assertTrue(PlayerRelationships.giveGiftOn(holder, ASHLEE, 200, true, true));
        assertEquals(2_000, holder.getData(PlayerRelationships.RELATIONSHIPS).points(ASHLEE));
        assertTrue(holder.getData(PlayerRelationships.RELATIONSHIPS).hasStatus(ASHLEE, RelationStatus.BIRTHDAY_GIFT));
        assertFalse(holder.getData(PlayerRelationships.RELATIONSHIPS).hasStatus(ASHLEE, RelationStatus.CHRISTMAS_GIFT));
    }

    @Test
    void playerBirthdayNotificationRequiresYearAboveOneAndMatchingDay() throws Exception {
        Optional<BirthdayDate> spring15 = Optional.of(new BirthdayDate(Season.SPRING, 15));

        assertFalse(PlayerBirthday.isBirthdayNotificationDue(Optional.empty(), CalendarDate.of(15, Season.SPRING, 2)));
        assertTrue(PlayerBirthday.birthdayAnnouncement(Optional.empty(), CalendarDate.of(15, Season.SPRING, 2)).isEmpty());

        assertFalse(PlayerBirthday.isBirthdayNotificationDue(spring15, CalendarDate.of(15, Season.SPRING, 1)));
        assertTrue(PlayerBirthday.birthdayAnnouncement(spring15, CalendarDate.of(15, Season.SPRING, 1)).isEmpty());

        assertFalse(PlayerBirthday.isBirthdayNotificationDue(spring15, CalendarDate.of(14, Season.SPRING, 2)));
        assertTrue(PlayerBirthday.isBirthdayNotificationDue(spring15, CalendarDate.of(15, Season.SPRING, 2)));
        assertTrue(PlayerBirthday.birthdayAnnouncement(spring15, CalendarDate.of(15, Season.SPRING, 2)).isPresent());

        try (InputStream enStream = RelationshipGiftTest.class.getResourceAsStream("/assets/harvestfestival/lang/en_us.json");
                InputStream ptStream = RelationshipGiftTest.class.getResourceAsStream("/assets/harvestfestival/lang/pt_br.json")) {
            assertNotNull(enStream);
            assertNotNull(ptStream);
            JsonObject enUs = new Gson().fromJson(new String(enStream.readAllBytes(), StandardCharsets.UTF_8), JsonObject.class);
            JsonObject ptBr = new Gson().fromJson(new String(ptStream.readAllBytes(), StandardCharsets.UTF_8), JsonObject.class);
            assertTrue(enUs.has("harvestfestival.player.birthday.today"));
            assertTrue(ptBr.has("harvestfestival.player.birthday.today"));
        }
    }

    @Test
    void marriageStatusPreservesOrdinalsPersistsAndEnforcesSingleSpouseAndThreshold() throws Exception {
        assertEquals(0, RelationStatus.MET.ordinal());
        assertEquals(1, RelationStatus.TALKED.ordinal());
        assertEquals(2, RelationStatus.GIFTED.ordinal());
        assertEquals(3, RelationStatus.BIRTHDAY_GIFT.ordinal());
        assertEquals(4, RelationStatus.CHRISTMAS_GIFT.ordinal());
        assertEquals(5, RelationStatus.MARRIED.ordinal());
        assertTrue(RelationStatus.MARRIED.isPermanent());
        assertFalse(RelationStatus.MARRIED.isSeasonal());
        assertEquals("married", RelationStatus.MARRIED.getSerializedName());

        var holder = new SavedHolder();
        PlayerRelationships.setPointsOn(holder, ABI, RelationshipData.MARRIAGE_REQUIREMENT);
        assertFalse(holder.getData(PlayerRelationships.RELATIONSHIPS)
                .hasMarriageEligibleCandidate(id -> ASHLEE.equals(id) || JENNI.equals(id)));
        assertFalse(PlayerRelationships.proposeOn(holder, ABI, false));
        assertFalse(holder.getData(PlayerRelationships.RELATIONSHIPS).isMarried());

        PlayerRelationships.setPointsOn(holder, ASHLEE, RelationshipData.MARRIAGE_REQUIREMENT - 1);
        assertFalse(holder.getData(PlayerRelationships.RELATIONSHIPS)
                .hasMarriageEligibleCandidate(id -> ASHLEE.equals(id) || JENNI.equals(id)));
        assertFalse(PlayerRelationships.proposeOn(holder, ASHLEE, true));
        assertFalse(holder.getData(PlayerRelationships.RELATIONSHIPS).isMarried());

        PlayerRelationships.setPointsOn(holder, ASHLEE, RelationshipData.MARRIAGE_REQUIREMENT);
        assertTrue(holder.getData(PlayerRelationships.RELATIONSHIPS)
                .hasMarriageEligibleCandidate(id -> ASHLEE.equals(id) || JENNI.equals(id)));
        assertTrue(PlayerRelationships.proposeOn(holder, ASHLEE, true));

        RelationshipData married = holder.getData(PlayerRelationships.RELATIONSHIPS);
        assertTrue(married.isMarried());
        assertTrue(married.isMarriedTo(ASHLEE));
        assertEquals(Optional.of(ASHLEE), married.spouseId());
        assertTrue(married.hasStatus(ASHLEE, RelationStatus.MARRIED));
        assertTrue(married.hasStatus(ASHLEE, RelationStatus.MET));

        // Already married: cannot marry another candidate or re-marry spouse
        PlayerRelationships.setPointsOn(holder, JENNI, RelationshipData.MARRIAGE_REQUIREMENT);
        assertFalse(PlayerRelationships.proposeOn(holder, JENNI, true));
        assertFalse(PlayerRelationships.proposeOn(holder, ASHLEE, true));
        assertEquals(Optional.of(ASHLEE), holder.getData(PlayerRelationships.RELATIONSHIPS).spouseId());
        assertFalse(holder.getData(PlayerRelationships.RELATIONSHIPS).isMarriedTo(JENNI));

        // Reset across day and season keeps MARRIED permanent
        PlayerRelationships.resetDailyOn(
                holder,
                CalendarDate.of(30, Season.WINTER, 1),
                CalendarDate.of(1, Season.SPRING, 2));
        assertTrue(holder.getData(PlayerRelationships.RELATIONSHIPS).isMarriedTo(ASHLEE));

        // NBT + STREAM_CODEC round-trip
        SavedHolder reopened = reopen(holder);
        RelationshipData reloaded = reopened.getData(PlayerRelationships.RELATIONSHIPS);
        assertTrue(reloaded.isMarriedTo(ASHLEE));
        assertEquals(Optional.of(ASHLEE), reloaded.spouseId());

        var buffer = Unpooled.buffer();
        try {
            RelationshipData.STREAM_CODEC.encode(buffer, reloaded);
            assertEquals(reloaded, RelationshipData.STREAM_CODEC.decode(buffer));
            assertFalse(buffer.isReadable());
        } finally {
            buffer.release();
        }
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
