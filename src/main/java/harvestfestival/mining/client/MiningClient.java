package harvestfestival.mining.client;

import harvestfestival.core.HfCore;
import harvestfestival.mining.MiningContent;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;

/** Client-only registration for custom mine portal shaders, block entity renderer, and dark mob models/renderers. */
@EventBusSubscriber(modid = HfCore.MOD_ID, value = Dist.CLIENT)
public final class MiningClient {
    private MiningClient() {}

    @SubscribeEvent
    public static void registerPipelines(RegisterRenderPipelinesEvent event) {
        MinePortalPipelines.register(event);
    }

    @SubscribeEvent
    public static void registerLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(DarkCowModel.LAYER, DarkCowModel::createLayer);
        event.registerLayerDefinition(DarkSheepModel.LAYER, DarkSheepModel::createLayer);
        event.registerLayerDefinition(DarkChickenModel.ADULT_LAYER, DarkChickenModel::createAdultLayer);
        event.registerLayerDefinition(DarkChickenModel.CHILD_LAYER, DarkChickenModel::createChildLayer);
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(MiningContent.MINE_PORTAL_BE.get(), ctx -> new MinePortalRenderer());
        event.registerEntityRenderer(MiningContent.DARK_COW.get(), DarkCowRenderer::new);
        event.registerEntityRenderer(MiningContent.DARK_SHEEP.get(), DarkSheepRenderer::new);
        event.registerEntityRenderer(MiningContent.DARK_CHICKEN.get(), DarkChickenRenderer::new);
        event.registerEntityRenderer(MiningContent.DARK_CHICK.get(), DarkChickRenderer::new);
    }
}
