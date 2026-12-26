package harvestfestival.calendar.command;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import harvestfestival.calendar.BirthdayDate;
import harvestfestival.calendar.CalendarDate;
import harvestfestival.calendar.NpcBirthdays;
import harvestfestival.calendar.Season;
import io.netty.buffer.Unpooled;
import java.lang.reflect.Method;
import java.util.Map;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.ProfilerFiller;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NpcBirthdayCommandsTest {
    @Test
    void booleanFeedbackRemainsTextAfterNetworkSerialization() {
        var buffer = Unpooled.buffer();
        try {
            for (boolean matches : new boolean[]{true, false}) {
                var message = NpcBirthdayCommands.testResult(Identifier.parse("harvestfestival:npc/test_example"), matches);
                ComponentSerialization.TRUSTED_CONTEXT_FREE_STREAM_CODEC.encode(buffer, message);
                var received = ComponentSerialization.TRUSTED_CONTEXT_FREE_STREAM_CODEC.decode(buffer);
                var contents = assertInstanceOf(TranslatableContents.class, received.getContents());
                assertEquals(Boolean.toString(matches), contents.getArgs()[1]);
                assertFalse(buffer.isReadable());
            }
        } finally { buffer.release(); }
    }

    @Test
    void testAndDisplayFollowConfiguredDaysPerSeason() throws Exception {
        Identifier jade = Identifier.parse("harvestfestival:jade");
        BirthdayDate jadeDate = new BirthdayDate(Season.SPRING, 14);
        NpcBirthdays registry = new NpcBirthdays();
        Method apply = NpcBirthdays.class.getDeclaredMethod("apply", Map.class, ResourceManager.class, ProfilerFiller.class);
        apply.setAccessible(true);
        apply.invoke(registry, Map.of(jade, jadeDate), null, null);

        assertTrue(NpcBirthdayCommands.testBirthday(registry, jade, Season.SPRING, 14, 30));
        assertEquals(14, NpcBirthdayCommands.displayDay(jadeDate, 30));
        assertThrows(CommandSyntaxException.class,
                () -> NpcBirthdayCommands.testBirthday(registry, jade, Season.SPRING, 31, 30));

        int daySixty = CalendarDate.scaleDay(14, 60);
        assertEquals(daySixty, NpcBirthdayCommands.displayDay(jadeDate, 60));
        assertFalse(NpcBirthdayCommands.testBirthday(registry, jade, Season.SPRING, 14, 60));
        assertTrue(NpcBirthdayCommands.testBirthday(registry, jade, Season.SPRING, daySixty, 60));
        assertThrows(CommandSyntaxException.class,
                () -> NpcBirthdayCommands.testBirthday(registry, jade, Season.SPRING, 61, 60));

        int dayThreeHundred = CalendarDate.scaleDay(14, 300);
        assertEquals(dayThreeHundred, NpcBirthdayCommands.displayDay(jadeDate, 300));
        assertFalse(NpcBirthdayCommands.testBirthday(registry, jade, Season.SPRING, 14, 300));
        assertTrue(NpcBirthdayCommands.testBirthday(registry, jade, Season.SPRING, dayThreeHundred, 300));
        assertThrows(CommandSyntaxException.class,
                () -> NpcBirthdayCommands.testBirthday(registry, jade, Season.SPRING, 301, 300));
    }
}
