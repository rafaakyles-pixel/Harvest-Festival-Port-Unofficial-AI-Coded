package harvestfestival.mining.client;

import harvestfestival.core.HfCore;
import harvestfestival.mining.MiningContent;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;

/** Client-only registration for custom mine portal shaders and block entity renderer. */
@EventBusSubscriber(modid = HfCore.MOD_ID, value = Dist.CLIENT)
public final class MiningClient {
    private MiningClient() {}

    @SubscribeEvent
    public static void registerPipelines(RegisterRenderPipelinesEvent event) {
        MinePortalPipelines.register(event);
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(MiningContent.MINE_PORTAL_BE.get(), ctx -> new MinePortalRenderer());
    }
}
