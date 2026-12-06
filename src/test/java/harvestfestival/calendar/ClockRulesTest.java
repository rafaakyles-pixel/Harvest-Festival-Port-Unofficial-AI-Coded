package harvestfestival.calendar;

import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import net.minecraft.world.clock.ServerClockManager;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ClockRulesTest {
    @Test void bundledOptionIsDisabledAndRequiresBoolean() throws Exception {
        try (var reader = new InputStreamReader(getClass().getResourceAsStream(
                "/data/harvestfestival/calendar/clock.json"), StandardCharsets.UTF_8)) {
            assertFalse(ClockRules.parse(JsonParser.parseReader(reader).getAsJsonObject()));
        }
        assertTrue(ClockRules.parse(JsonParser.parseString("{\"stop_when_empty\":true}").getAsJsonObject()));
        for (String value : new String[]{"null", "1", "\"true\"", "[]"})
            assertThrows(IllegalArgumentException.class, () -> ClockRules.parse(JsonParser.parseString(
                    "{\"stop_when_empty\":" + value + "}").getAsJsonObject()));
        assertThrows(IllegalArgumentException.class, () -> ClockRules.parse(new com.google.gson.JsonObject()));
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
