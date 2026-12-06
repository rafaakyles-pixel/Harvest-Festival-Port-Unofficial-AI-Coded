package harvestfestival.npcs.client;

import harvestfestival.HarvestFestival;
import harvestfestival.npcs.NpcContent;
import harvestfestival.npcs.OpenNpcChatPayload;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Client-only NPC renderer and dialogue screen registration. */
@EventBusSubscriber(modid = HarvestFestival.MOD_ID, value = Dist.CLIENT)
public final class NpcClient {
    private NpcClient() {}

    @SubscribeEvent
    public static void clientSetup(FMLClientSetupEvent event) {
        OpenNpcChatPayload.setClientHandler(payload ->
                Minecraft.getInstance().setScreenAndShow(new NpcChatScreen(payload)));
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(NpcContent.NPC.get(), HfNpcRenderer::new);
    }
}
