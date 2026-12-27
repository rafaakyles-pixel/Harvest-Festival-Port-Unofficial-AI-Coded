package harvestfestival.shipping.client;

import harvestfestival.core.HfCore;
import harvestfestival.shipping.MorningShippingSummaryPayload;
import harvestfestival.shipping.ShippingContent;
import harvestfestival.shipping.ShippingPriceSync;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

/** Client-only registration for the transient morning shipping HUD summary and Shipping Basket screen. */
@EventBusSubscriber(modid = HfCore.MOD_ID, value = Dist.CLIENT)
public final class ShippingClient {
    private ShippingClient() {}

    @SubscribeEvent
    public static void clientSetup(FMLClientSetupEvent event) {
        MorningShippingSummaryPayload.setClientHandler(MorningShippingSummaryOverlay::show);
    }

    @SubscribeEvent
    public static void registerMenuScreens(RegisterMenuScreensEvent event) {
        event.register(ShippingContent.BASKET_MENU.get(), BasketScreen::new);
    }

    @SubscribeEvent
    public static void registerGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAbove(
                VanillaGuiLayers.HOTBAR,
                MorningShippingSummaryOverlay.LAYER_ID,
                MorningShippingSummaryOverlay::render
        );
    }

    @SubscribeEvent
    public static void clientTick(ClientTickEvent.Post event) {
        MorningShippingSummaryOverlay.tick();
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        MorningShippingSummaryOverlay.clear();
        ShippingPriceSync.clearClient();
    }
}
