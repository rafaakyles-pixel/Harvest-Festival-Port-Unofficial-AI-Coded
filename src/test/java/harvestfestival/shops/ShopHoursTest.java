package harvestfestival.shops;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import java.time.DayOfWeek;
import java.util.List;
import java.util.Optional;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ShopHoursTest {
    @Test
    void inclusiveBoundsMultipleWindowsAndNormalizedTimeWorkAcrossWeekdays() {
        var hours = new ShopHours(List.of(
                new ShopHours.OpeningWindow(DayOfWeek.MONDAY, 9000, 17000),
                new ShopHours.OpeningWindow(DayOfWeek.WEDNESDAY, 19000, 24000),
                new ShopHours.OpeningWindow(DayOfWeek.WEDNESDAY, 0, 5000),
                new ShopHours.OpeningWindow(DayOfWeek.SATURDAY, 11000, 15000)
        ));

        assertFalse(hours.isOpen(DayOfWeek.MONDAY, 8999));
        assertTrue(hours.isOpen(DayOfWeek.MONDAY, 9000));
        assertTrue(hours.isOpen(DayOfWeek.MONDAY, 13000));
        assertTrue(hours.isOpen(DayOfWeek.MONDAY, 17000));
        assertFalse(hours.isOpen(DayOfWeek.MONDAY, 17001));

        assertFalse(hours.isOpen(DayOfWeek.SUNDAY, 12000));
        assertTrue(hours.isOpen(DayOfWeek.WEDNESDAY, 0));
        assertTrue(hours.isOpen(DayOfWeek.WEDNESDAY, 5000));
        assertFalse(hours.isOpen(DayOfWeek.WEDNESDAY, 5001));
        assertTrue(hours.isOpen(DayOfWeek.WEDNESDAY, 19000));
        assertTrue(hours.isOpen(DayOfWeek.WEDNESDAY, 23999));
        // 24000 wraps to 0 via floorMod(..., 24000), which is within the [0, 5000] window.
        assertTrue(hours.isOpen(DayOfWeek.WEDNESDAY, 24000));
        // Negative ticks normalize via floorMod.
        assertTrue(hours.isOpen(DayOfWeek.MONDAY, -12000)); // 12000

        assertTrue(hours.isOpen(DayOfWeek.SATURDAY, 11000));
        assertTrue(hours.isOpen(DayOfWeek.SATURDAY, 15000));
        assertFalse(hours.isOpen(DayOfWeek.SATURDAY, 16000));
    }

    @Test
    void codecValidatesBoundsWeekdaysAndNonEmptyWindows() {
        var gson = new Gson();
        var validJson = gson.fromJson(
                "[{\"weekday\":\"Sunday\",\"open\":9000,\"close\":17500}]",
                JsonElement.class);
        ShopHours parsed = ShopHours.CODEC.parse(JsonOps.INSTANCE, validJson).getOrThrow();
        assertTrue(parsed.isOpen(DayOfWeek.SUNDAY, 9000));

        assertTrue(ShopHours.CODEC.parse(JsonOps.INSTANCE,
                gson.fromJson("[]", JsonElement.class)).isError());
        assertTrue(ShopHours.CODEC.parse(JsonOps.INSTANCE,
                gson.fromJson("[{\"weekday\":\"funday\",\"open\":9000,\"close\":17000}]", JsonElement.class)).isError());
        assertTrue(ShopHours.CODEC.parse(JsonOps.INSTANCE,
                gson.fromJson("[{\"weekday\":\"monday\",\"open\":17000,\"close\":9000}]", JsonElement.class)).isError());
        assertTrue(ShopHours.CODEC.parse(JsonOps.INSTANCE,
                gson.fromJson("[{\"weekday\":\"monday\",\"open\":-1,\"close\":9000}]", JsonElement.class)).isError());
        assertTrue(ShopHours.CODEC.parse(JsonOps.INSTANCE,
                gson.fromJson("[{\"weekday\":\"monday\",\"open\":9000,\"close\":24001}]", JsonElement.class)).isError());
    }

    @Test
    void questConditionedOpeningWindowRequiresCompletedQuest() {
        var gson = new Gson();
        var json = gson.fromJson(
                "[{\"weekday\":\"wednesday\",\"open\":9000,\"close\":17000,\"requires_quest\":\"harvestfestival:open_wednesdays\"}]",
                JsonElement.class);
        ShopHours parsed = ShopHours.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
        Identifier wednesdayQuest = Identifier.parse("harvestfestival:open_wednesdays");
        assertEquals(Optional.of(wednesdayQuest), parsed.windows().getFirst().requiresQuest());

        assertFalse(parsed.isOpen(DayOfWeek.WEDNESDAY, 12000));
        assertFalse(parsed.isOpen(DayOfWeek.WEDNESDAY, 12000, q -> false));
        assertTrue(parsed.isOpen(DayOfWeek.WEDNESDAY, 12000, wednesdayQuest::equals));
        assertFalse(parsed.isOpen(DayOfWeek.WEDNESDAY, 8999, wednesdayQuest::equals));
    }
}
