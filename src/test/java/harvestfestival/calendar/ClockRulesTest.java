package harvestfestival.calendar;

import com.google.gson.JsonParser;
import io.netty.buffer.Unpooled;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import net.minecraft.world.clock.ServerClockManager;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ClockRulesTest {
    @Test void bundledOptionIsDisabledAndRequiresBooleanAndValidDaysPerSeason() throws Exception {
        try (var reader = new InputStreamReader(getClass().getResourceAsStream(
                "/data/harvestfestival/calendar/clock.json"), StandardCharsets.UTF_8)) {
            assertEquals(new ClockRules.Settings(false, 30),
                    ClockRules.parse(JsonParser.parseReader(reader).getAsJsonObject()));
        }
        assertEquals(new ClockRules.Settings(true, 30),
                ClockRules.parse(JsonParser.parseString("{\"stop_when_empty\":true}").getAsJsonObject()));
        for (int days : new int[]{30, 60, 300, 3000}) {
            assertEquals(new ClockRules.Settings(false, days),
                    ClockRules.parse(JsonParser.parseString(
                            "{\"stop_when_empty\":false,\"days_per_season\":" + days + "}").getAsJsonObject()));
        }
        for (String value : new String[]{"null", "1", "\"true\"", "[]"})
            assertThrows(IllegalArgumentException.class, () -> ClockRules.parse(JsonParser.parseString(
                    "{\"stop_when_empty\":" + value + "}").getAsJsonObject()));
        for (String days : new String[]{"29", "0", "-1", "3001", "30.5", "null", "\"30\"", "true", "[]", "{}"})
            assertThrows(IllegalArgumentException.class, () -> ClockRules.parse(JsonParser.parseString(
                    "{\"stop_when_empty\":false,\"days_per_season\":" + days + "}").getAsJsonObject()));
        assertThrows(IllegalArgumentException.class, () -> ClockRules.parse(new com.google.gson.JsonObject()));
        assertThrows(IllegalArgumentException.class, () -> new ClockRules.Settings(false, 29));
        assertThrows(IllegalArgumentException.class, () -> new ClockRules.Settings(false, 3001));
    }

    @Test void clockSnapshotRoundTripsAndManagesClientMirror() {
        try {
            for (int days : new int[]{30, 60, 300, 3000}) {
                var snapshot = new ClockRules.Snapshot(days);
                var buffer = Unpooled.buffer();
                try {
                    ClockRules.Snapshot.STREAM_CODEC.encode(buffer, snapshot);
                    assertEquals(snapshot, ClockRules.Snapshot.STREAM_CODEC.decode(buffer));
                    assertEquals(0, buffer.readableBytes());
                } finally {
                    buffer.release();
                }
                ClockRules.applyClientSnapshot(snapshot);
                assertEquals(days, ClockRules.clientDaysPerSeason());
            }
            assertThrows(IllegalArgumentException.class, () -> new ClockRules.Snapshot(29));
            assertThrows(IllegalArgumentException.class, () -> new ClockRules.Snapshot(3001));
        } finally {
            ClockRules.clearClient();
        }
        assertEquals(30, ClockRules.clientDaysPerSeason());
    }

    @Test void reloadRebaseAcrossDifferentDaysPerSeasonEmitsNoFalseNewDay() {
        long ticks = 30L * CalendarDate.TICKS_PER_DAY;
        var transition = new DailyTransition();
        transition.begin(ticks, 30);
        // Simulate clock.json reload changing days_per_season from 30 (Summer 1) to 60 (Spring 31).
        transition.begin(ticks, 60);
        assertTrue(transition.finish(ticks, 60).isEmpty());
        assertEquals(CalendarDate.of(31, Season.SPRING, 1, 60), CalendarDate.fromTicks(ticks, 60));
        transition.begin(ticks, 60);
        var next = transition.finish(ticks + CalendarDate.TICKS_PER_DAY, 60).orElseThrow();
        assertEquals(CalendarDate.of(31, Season.SPRING, 1, 60), next.previous());
        assertEquals(CalendarDate.of(32, Season.SPRING, 1, 60), next.current());
    }

    @Test void lastDepartureAndFirstArrivalChangeOnlyEnabledPolicy() {
        for (int players : new int[]{2, 1, 0, 0, 1, 2}) {
            assertEquals(players == 0, ClockRules.blocked(true, players));
            assertFalse(ClockRules.blocked(false, players));
        }
    }

    @Test void stoppedBoundaryResumesOnceWithoutCatchUp() {
        var transition = new DailyTransition();
        for (int tick = 0; tick < 100; tick++) {
            transition.begin(23999);
            assertTrue(transition.finish(23999).isEmpty());
        }
        transition.begin(23999);
        assertTrue(transition.finish(24000).isPresent());
        assertTrue(transition.finish(24000).isEmpty());
        transition.begin(24000);
        assertTrue(transition.finish(24001).isEmpty());
    }

    @Test void clockManagerReceivesTheExactTargetInjection() {
        assertTrue(Arrays.stream(ServerClockManager.class.getDeclaredMethods())
                .anyMatch(method -> method.getName().contains("emptyServerClock")));
    }
}
