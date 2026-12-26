package harvestfestival.calendar.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import harvestfestival.calendar.CalendarDate;
import harvestfestival.calendar.Season;
import harvestfestival.calendar.WorldCalendar;
import net.minecraft.commands.CommandSourceStack;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CalendarCommandsTest {
    @Test
    void parsesAllSeasonsCaseInsensitivelyAndRejectsUnknown() throws Exception {
        assertEquals(Season.SPRING, CalendarCommands.parseSeason("spring"));
        assertEquals(Season.SUMMER, CalendarCommands.parseSeason("SUMMER"));
        assertEquals(Season.AUTUMN, CalendarCommands.parseSeason("Autumn"));
        assertEquals(Season.WINTER, CalendarCommands.parseSeason("wInTeR"));
        assertThrows(CommandSyntaxException.class, () -> CalendarCommands.parseSeason("monsoon"));
    }

    @Test
    void registersUnifiedCalendarCommandTreeWithoutLegacyRootLiterals() {
        var dispatcher = new CommandDispatcher<CommandSourceStack>();
        dispatcher.register(CalendarCommands.buildCommand());

        var hfNode = dispatcher.getRoot().getChild("hf");
        assertNotNull(hfNode);
        assertNull(hfNode.getChild("day"));
        assertNull(hfNode.getChild("season"));
        assertNull(hfNode.getChild("year"));
        assertNotNull(hfNode.getChild("newDay"));

        var calendarNode = hfNode.getChild("calendar");
        assertNotNull(calendarNode);
        assertNotNull(calendarNode.getCommand());
        assertNotNull(calendarNode.getChild("day").getChild("day").getCommand());
        assertNotNull(calendarNode.getChild("season").getChild("season").getCommand());
        assertNotNull(calendarNode.getChild("year").getChild("year").getCommand());

        var setDayNode = calendarNode.getChild("set").getChild("season").getChild("day");
        assertNotNull(setDayNode.getCommand());
        assertNotNull(setDayNode.getChild("year").getCommand());

        var timeNode = hfNode.getChild("time");
        assertNotNull(timeNode);
        assertNotNull(timeNode.getCommand());
        assertNotNull(timeNode.getChild("set").getChild("value").getCommand());
        assertNotNull(timeNode.getChild("add").getChild("ticks").getCommand());
    }

    @Test
    void parsesNamedClockAndNumericTimesAndRejectsInvalidInputs() throws Exception {
        assertEquals(9000L, CalendarCommands.parseTimeOfDay("day"));
        assertEquals(9000L, CalendarCommands.parseTimeOfDay("DAY"));
        assertEquals(12000L, CalendarCommands.parseTimeOfDay("noon"));
        assertEquals(0L, CalendarCommands.parseTimeOfDay("night"));
        assertEquals(0L, CalendarCommands.parseTimeOfDay("midnight"));
        assertEquals(6000L, CalendarCommands.parseTimeOfDay("06:00"));
        assertEquals(9500L, CalendarCommands.parseTimeOfDay("09:30"));
        assertEquals(17500L, CalendarCommands.parseTimeOfDay("17:30"));
        assertEquals(23983L, CalendarCommands.parseTimeOfDay("23:59"));
        assertEquals(0L, CalendarCommands.parseTimeOfDay("0"));
        assertEquals(23999L, CalendarCommands.parseTimeOfDay("23999"));

        assertThrows(CommandSyntaxException.class, () -> CalendarCommands.parseTimeOfDay("-1"));
        assertThrows(CommandSyntaxException.class, () -> CalendarCommands.parseTimeOfDay("24000"));
        assertThrows(CommandSyntaxException.class, () -> CalendarCommands.parseTimeOfDay("24:00"));
        assertThrows(CommandSyntaxException.class, () -> CalendarCommands.parseTimeOfDay("12:60"));
        assertThrows(CommandSyntaxException.class, () -> CalendarCommands.parseTimeOfDay(":30"));
        assertThrows(CommandSyntaxException.class, () -> CalendarCommands.parseTimeOfDay("abc"));
    }

    @Test
    void ticksForTimeOfDayPreservesCurrentDateAndFormatsHoursMinutes() {
        CalendarDate daySeven = CalendarDate.of(7, Season.SPRING, 1);
        for (long targetTime : new long[]{0L, 3000L, 6000L, 9000L, 12000L, 17500L, 23999L}) {
            long worldTicks = WorldCalendar.ticksForTimeOfDay(daySeven, targetTime);
            assertEquals(daySeven, CalendarDate.fromTicks(worldTicks),
                    "Date must remain on day 7 for HF time " + targetTime);
            assertEquals(targetTime, WorldCalendar.timeOfDay(worldTicks),
                    "HF timeOfDay mismatch for " + targetTime);
        }

        assertEquals("00:00", WorldCalendar.formatTimeOfDay(0L));
        assertEquals("06:00", WorldCalendar.formatTimeOfDay(6000L));
        assertEquals("09:30", WorldCalendar.formatTimeOfDay(9500L));
        assertEquals("17:30", WorldCalendar.formatTimeOfDay(17500L));
    }

    @Test
    void resolvesSingleAndCombinedCalendarUpdatesWithClamps() {
        CalendarDate current = CalendarDate.of(12, Season.SUMMER, 3);

        assertEquals(CalendarDate.of(1, Season.SUMMER, 3),
                CalendarCommands.resolveUpdatedDate(current, current.season(), -5, current.year()));
        assertEquals(CalendarDate.of(30, Season.SUMMER, 3),
                CalendarCommands.resolveUpdatedDate(current, current.season(), 45, current.year()));
        assertEquals(CalendarDate.of(12, Season.WINTER, 3),
                CalendarCommands.resolveUpdatedDate(current, Season.WINTER, current.day(), current.year()));
        assertEquals(CalendarDate.of(12, Season.SUMMER, 1),
                CalendarCommands.resolveUpdatedDate(current, current.season(), current.day(), 0));
        assertEquals(CalendarDate.of(27, Season.WINTER, 3),
                CalendarCommands.resolveUpdatedDate(current, Season.WINTER, 27, current.year()));
        assertEquals(CalendarDate.of(27, Season.WINTER, 5),
                CalendarCommands.resolveUpdatedDate(current, Season.WINTER, 27, 5));

        CalendarDate sixty = CalendarDate.of(10, Season.SPRING, 2, 60);
        assertEquals(CalendarDate.of(45, Season.SPRING, 2, 60),
                CalendarCommands.resolveUpdatedDate(sixty, Season.SPRING, 45, 2));
        assertEquals(CalendarDate.of(60, Season.SUMMER, 2, 60),
                CalendarCommands.resolveUpdatedDate(sixty, Season.SUMMER, 99, 2));
        assertEquals(CalendarDate.of(1, Season.SPRING, 2, 60),
                CalendarCommands.resolveUpdatedDate(sixty, Season.SPRING, 0, 2));

        CalendarDate threeHundred = CalendarDate.of(10, Season.AUTUMN, 1, 300);
        assertEquals(CalendarDate.of(250, Season.AUTUMN, 1, 300),
                CalendarCommands.resolveUpdatedDate(threeHundred, Season.AUTUMN, 250, 1));
        assertEquals(CalendarDate.of(300, Season.AUTUMN, 1, 300),
                CalendarCommands.resolveUpdatedDate(threeHundred, Season.AUTUMN, 400, 1));
    }

    @Test
    void registersFestivalCommandTreeWithGetSetAndClear() {
        var dispatcher = new CommandDispatcher<CommandSourceStack>();
        dispatcher.register(FestivalCommands.buildCommand());

        var hfNode = dispatcher.getRoot().getChild("hf");
        assertNotNull(hfNode);
        var festivalNode = hfNode.getChild("festival");
        assertNotNull(festivalNode);
        assertNotNull(festivalNode.getCommand());
        assertNotNull(festivalNode.getChild("get").getCommand());
        assertNotNull(festivalNode.getChild("set").getChild("id").getCommand());
        assertNotNull(festivalNode.getChild("clear").getCommand());
    }

    @Test
    void registersEditCommandTreeOpenToAllPlayers() {
        var dispatcher = new CommandDispatcher<CommandSourceStack>();
        dispatcher.register(CalendarCommands.buildCommand());

        var hfNode = dispatcher.getRoot().getChild("hf");
        assertNotNull(hfNode);

        var editNode = hfNode.getChild("edit");
        assertNotNull(editNode);
        assertNull(editNode.getCommand());
        assertNotNull(editNode.getChild("date").getCommand());
        assertNotNull(editNode.getChild("gold").getCommand());

        assertTrue(editNode.getRequirement().test(null),
                "/hf edit must not require gamemaster permissions");
        assertTrue(editNode.getChild("date").getRequirement().test(null));
        assertTrue(editNode.getChild("gold").getRequirement().test(null));
        assertThrows(NullPointerException.class, () -> hfNode.getChild("calendar").getRequirement().test(null));
        assertThrows(NullPointerException.class, () -> hfNode.getChild("time").getRequirement().test(null));
    }

    @Test
    void registersWeatherCommandTreeRequiringGamemasters() {
        var dispatcher = new CommandDispatcher<CommandSourceStack>();
        dispatcher.register(WeatherCommands.buildCommand());

        var hfNode = dispatcher.getRoot().getChild("hf");
        assertNotNull(hfNode);
        var weatherNode = hfNode.getChild("weather");
        assertNotNull(weatherNode);
        assertNotNull(weatherNode.getCommand());
        assertNotNull(weatherNode.getChild("weather").getCommand());
        assertThrows(NullPointerException.class, () -> weatherNode.getRequirement().test(null));
    }
}
