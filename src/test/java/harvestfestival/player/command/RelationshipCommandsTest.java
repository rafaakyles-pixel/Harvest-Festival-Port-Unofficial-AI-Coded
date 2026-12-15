package harvestfestival.player.command;

import com.mojang.brigadier.CommandDispatcher;
import java.util.Set;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RelationshipCommandsTest {
    @Test
    void registersRelationshipCommandTreeViaInjectedNpcSupplier() {
        var dispatcher = new CommandDispatcher<CommandSourceStack>();
        Set<Identifier> npcs = Set.of(Identifier.parse("harvestfestival:jenni"));
        dispatcher.register(RelationshipCommands.buildCommand(() -> npcs));

        var hfNode = dispatcher.getRoot().getChild("hf");
        assertNotNull(hfNode);
        var relNode = hfNode.getChild("relationship");
        assertNotNull(relNode);

        assertNotNull(relNode.getChild("get").getChild("all").getCommand());
        assertNotNull(relNode.getChild("get").getChild("npc").getCommand());
        assertNotNull(relNode.getChild("set").getChild("all").getChild("value").getCommand());
        assertNotNull(relNode.getChild("set").getChild("npc").getChild("value").getCommand());
        assertNotNull(relNode.getChild("add").getChild("all").getChild("delta").getCommand());
        assertNotNull(relNode.getChild("add").getChild("npc").getChild("delta").getCommand());
        assertNotNull(relNode.getChild("clear").getCommand());
        assertNotNull(relNode.getChild("clear").getChild("npc").getCommand());
        assertNotNull(relNode.getChild("player").getChild("get").getChild("all").getCommand());

        assertThrows(NullPointerException.class, () -> RelationshipCommands.buildCommand(null));
    }
}
