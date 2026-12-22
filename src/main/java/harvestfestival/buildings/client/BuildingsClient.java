package harvestfestival.buildings.client;

import harvestfestival.buildings.BlueprintItem;
import harvestfestival.buildings.BuildingSync;
import harvestfestival.core.HfCore;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ExtractLevelRenderStateEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

/** Client-only wiring for building blueprint preview state, 3D ghost rendering, and HUD warnings. */
@EventBusSubscriber(modid = HfCore.MOD_ID, value = Dist.CLIENT)
public final class BuildingsClient {
    private BuildingsClient() {}

    @SubscribeEvent
    public static void clientSetup(FMLClientSetupEvent event) {
        BlueprintItem.setClientInteractionHandler(BuildingPreviewController::handleRightClick);
        BuildingSync.setPlacementResponseHandler(BuildingPreviewController::onPlacementResponse);
        BuildingSync.setDefinitionsUpdatedHandler(() -> {
            BuildingPreviewRenderer.clearCache();
            BuildingPreviewController.reset();
        });
    }

    @SubscribeEvent
    public static void registerGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAbove(
                VanillaGuiLayers.HOTBAR,
                BuildingPreviewHudOverlay.LAYER_ID,
                BuildingPreviewHudOverlay::render);
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        BuildingPreviewController.onClientTick();
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        BuildingPreviewController.reset();
        BuildingPreviewRenderer.clearCache();
        BuildingSync.clearClient();
    }

    @SubscribeEvent
    public static void onExtractLevelRenderState(ExtractLevelRenderStateEvent event) {
        BuildingPreviewRenderer.onExtractLevelRenderState(event);
    }

    @SubscribeEvent
    public static void onSubmitCustomGeometry(SubmitCustomGeometryEvent event) {
        BuildingPreviewRenderer.onSubmitCustomGeometry(event);
    }
}
