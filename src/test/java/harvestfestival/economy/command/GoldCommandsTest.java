package harvestfestival.economy.command;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class GoldCommandsTest {
    @Test
    void registersGoldCommandTreeWithSelfAndTargetOperationsRequiringGamemasters() {
        var dispatcher = new CommandDispatcher<CommandSourceStack>();
        dispatcher.register(GoldCommands.buildCommand());

        var hfNode = dispatcher.getRoot().getChild("hf");
        assertNotNull(hfNode);
        var goldNode = hfNode.getChild("gold");
        assertNotNull(goldNode);
        assertNotNull(goldNode.getChild("get").getCommand());
        assertNotNull(goldNode.getChild("set").getChild("value").getCommand());
        assertNotNull(goldNode.getChild("add").getChild("value").getCommand());

        var playerNode = goldNode.getChild("player");
        assertNotNull(playerNode);
        assertNotNull(playerNode.getChild("get").getCommand());
        assertNotNull(playerNode.getChild("set").getChild("value").getCommand());
        assertNotNull(playerNode.getChild("add").getChild("value").getCommand());

        assertThrows(NullPointerException.class, () -> goldNode.getRequirement().test(null));
    }
}
