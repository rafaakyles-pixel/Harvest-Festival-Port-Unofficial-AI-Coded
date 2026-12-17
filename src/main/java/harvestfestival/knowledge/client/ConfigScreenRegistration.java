package harvestfestival.knowledge.client;

import harvestfestival.core.HfCore;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

/** Registers NeoForge's native configuration screen for Harvest Festival on the client. */
@Mod(value = HfCore.MOD_ID, dist = Dist.CLIENT)
public final class ConfigScreenRegistration {
    public ConfigScreenRegistration(ModContainer container) {
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
    }
}
