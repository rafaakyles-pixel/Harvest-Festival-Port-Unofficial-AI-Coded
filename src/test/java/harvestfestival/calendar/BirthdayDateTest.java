package harvestfestival.calendar;

import com.mojang.serialization.JsonOps;
import com.google.gson.JsonParser;
import io.netty.buffer.Unpooled;
import net.minecraft.network.VarInt;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BirthdayDateTest {
    @Test
    void validatesCalendarLimitsInValueAndCodec() {
        for (Season season : Season.values()) {
            for (int day : new int[]{1, CalendarDate.DAYS_PER_SEASON}) {
                var date = new BirthdayDate(season, day);
                assertEquals(date, BirthdayDate.CODEC.parse(JsonOps.INSTANCE,
                        BirthdayDate.CODEC.encodeStart(JsonOps.INSTANCE, date).getOrThrow()).getOrThrow());
            }
        }
        for (int day : new int[]{-1, 0, 31}) {
            assertThrows(IllegalArgumentException.class, () -> new BirthdayDate(Season.SPRING, day));
            assertTrue(BirthdayDate.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(
                    "{\"season\":\"spring\",\"day\":" + day + "}")).error().isPresent());
        }
        assertTrue(BirthdayDate.CODEC.parse(JsonOps.INSTANCE,
                JsonParser.parseString("{\"season\":\"unknown\",\"day\":1}")).error().isPresent());
    }

    @Test
    void annualMatchIgnoresYearButRequiresSeasonAndDay() {
        var birthday = new BirthdayDate(Season.AUTUMN, 12);
        assertTrue(birthday.matches(CalendarDate.of(12, Season.AUTUMN, 7)));
        assertFalse(birthday.matches(CalendarDate.of(13, Season.AUTUMN, 7)));
        assertFalse(birthday.matches(CalendarDate.of(12, Season.SPRING, 7)));

        var endOfWinter = new BirthdayDate(Season.WINTER, 30);
        assertEquals(30, endOfWinter.dayFor(30));
        assertEquals(60, endOfWinter.dayFor(60));
        assertEquals(300, endOfWinter.dayFor(300));
        assertTrue(endOfWinter.matches(CalendarDate.of(60, Season.WINTER, 2, 60)));
        assertFalse(endOfWinter.matches(CalendarDate.of(30, Season.WINTER, 2, 60)));
        assertTrue(endOfWinter.matches(CalendarDate.of(300, Season.WINTER, 1, 300)));
    }

    @Test
    void seasonCodecAndStreamCodecRejectInvalidValues() {
        for (Season season : Season.values()) {
            assertEquals(season, Season.CODEC.parse(JsonOps.INSTANCE,
                    Season.CODEC.encodeStart(JsonOps.INSTANCE, season).getOrThrow()).getOrThrow());
        }
        assertTrue(Season.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("\"monsoon\"")).error().isPresent());

        var buffer = Unpooled.buffer();
        try {
            VarInt.write(buffer, Season.values().length);
            VarInt.write(buffer, 1);
            assertThrows(IllegalArgumentException.class, () -> BirthdayDate.STREAM_CODEC.decode(buffer));
        } finally {
            buffer.release();
        }
    }
}
