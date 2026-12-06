package harvestfestival.calendar.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import harvestfestival.calendar.CalendarDate;
import harvestfestival.calendar.Season;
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
    }
}
