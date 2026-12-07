package harvestfestival.npcs.client;

import harvestfestival.HarvestFestival;
import harvestfestival.npcs.NpcContent;
import harvestfestival.npcs.OpenNpcChatPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.player.PlayerModel;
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
        OpenNpcChatPayload.setClientHandler(payload -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.gui.screen() instanceof NpcChatScreen current && current.entityId() == payload.entityId()) {
                current.suppressCloseNotify();
            }
            mc.setScreenAndShow(new NpcChatScreen(payload));
        });
    }

    @SubscribeEvent
    public static void registerLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(HfNpcRenderer.BABY_LAYER, () ->
                LayerDefinition.create(PlayerModel.createMesh(CubeDeformation.NONE, false), 64, 64)
                        .apply(HumanoidModel.BABY_TRANSFORMER));
        event.registerLayerDefinition(HfNpcRenderer.BABY_SLIM_LAYER, () ->
                LayerDefinition.create(PlayerModel.createMesh(CubeDeformation.NONE, true), 64, 64)
                        .apply(HumanoidModel.BABY_TRANSFORMER));
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(NpcContent.NPC.get(), HfNpcRenderer::new);
    }
}
