package harvestfestival.calendar.client;

import harvestfestival.calendar.ClockRules;
import harvestfestival.core.HfCore;
import harvestfestival.calendar.EditHudPayload;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

/** Client-only registration for the HUD overlay layer and {@code /hf edit} screen handler. */
@EventBusSubscriber(modid = HfCore.MOD_ID, value = Dist.CLIENT)
public final class CalendarClient {
    private CalendarClient() {}

    @SubscribeEvent
    public static void clientSetup(FMLClientSetupEvent event) {
        EditHudPayload.setClientHandler(payload ->
                Minecraft.getInstance().setScreenAndShow(new CalendarHudEditScreen(payload.target())));
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        ClockRules.clearClient();
    }

    @SubscribeEvent
    public static void registerGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.HOTBAR, CalendarHudOverlay.LAYER_ID, CalendarHudOverlay::render);
    }
}
