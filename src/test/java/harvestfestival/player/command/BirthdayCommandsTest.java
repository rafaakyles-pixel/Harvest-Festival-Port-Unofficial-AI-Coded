package harvestfestival.player.command;

import com.mojang.brigadier.CommandDispatcher;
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
}
