package harvestfestival.player.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import harvestfestival.calendar.BirthdayDate;
import harvestfestival.calendar.CalendarDate;
import harvestfestival.calendar.Season;
import net.minecraft.commands.CommandSourceStack;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BirthdayCommandsTest {
    @Test
    void registersBirthdayCommandTreeWithSelfAndTargetOperationsRequiringGamemasters() {
        var dispatcher = new CommandDispatcher<CommandSourceStack>();
        dispatcher.register(BirthdayCommands.buildCommand());

        var hfNode = dispatcher.getRoot().getChild("hf");
        assertNotNull(hfNode);
        var birthdayNode = hfNode.getChild("birthday");
        assertNotNull(birthdayNode);
        assertNotNull(birthdayNode.getChild("get").getCommand());
        assertNotNull(birthdayNode.getChild("clear").getCommand());
        assertNotNull(birthdayNode.getChild("set").getChild("season").getChild("day").getCommand());

        var playerNode = birthdayNode.getChild("player");
        assertNotNull(playerNode);
        assertNotNull(playerNode.getChild("get").getCommand());
        assertNotNull(playerNode.getChild("clear").getCommand());
        assertNotNull(playerNode.getChild("set").getChild("season").getChild("day").getCommand());

        assertThrows(NullPointerException.class, () -> birthdayNode.getRequirement().test(null));
    }

    @Test
    void resolvesAndDisplaysBirthdayDaysProportionallyAcrossSeasonLengths() throws Exception {
        assertEquals(new BirthdayDate(Season.SPRING, 14),
                BirthdayCommands.resolveSetBirthday(Season.SPRING, 14, 30));
        assertEquals(14, BirthdayCommands.displayDay(new BirthdayDate(Season.SPRING, 14), 30));
        assertThrows(CommandSyntaxException.class,
                () -> BirthdayCommands.resolveSetBirthday(Season.SPRING, 0, 30));
        assertThrows(CommandSyntaxException.class,
                () -> BirthdayCommands.resolveSetBirthday(Season.SPRING, 31, 30));

        BirthdayDate endSixty = BirthdayCommands.resolveSetBirthday(Season.WINTER, 60, 60);
        assertEquals(new BirthdayDate(Season.WINTER, 30), endSixty);
        assertEquals(60, BirthdayCommands.displayDay(endSixty, 60));

        BirthdayDate midSixty = BirthdayCommands.resolveSetBirthday(Season.SUMMER, 40, 60);
        assertEquals(new BirthdayDate(Season.SUMMER, 20), midSixty);
        assertEquals(40, BirthdayCommands.displayDay(midSixty, 60));
        assertThrows(CommandSyntaxException.class,
                () -> BirthdayCommands.resolveSetBirthday(Season.SUMMER, 61, 60));

        BirthdayDate endThreeHundred = BirthdayCommands.resolveSetBirthday(Season.WINTER, 300, 300);
        assertEquals(new BirthdayDate(Season.WINTER, 30), endThreeHundred);
        assertEquals(300, BirthdayCommands.displayDay(endThreeHundred, 300));
        assertEquals(CalendarDate.scaleDay(20, 300),
                BirthdayCommands.displayDay(new BirthdayDate(Season.SUMMER, 20), 300));
        assertThrows(CommandSyntaxException.class,
                () -> BirthdayCommands.resolveSetBirthday(Season.WINTER, 301, 300));
    }
}
