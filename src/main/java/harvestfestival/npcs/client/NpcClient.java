package harvestfestival.npcs.client;

import harvestfestival.core.HfClientConfig;
import harvestfestival.core.HfCore;
import harvestfestival.npcs.HfNpcEntity;
import harvestfestival.npcs.NpcContent;
import harvestfestival.npcs.NpcHeadShakePayload;
import harvestfestival.npcs.OpenNpcChatPayload;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

/** Client-only NPC renderer, dialogue screen registration, and dialogue HUD/camera hooks. */
@EventBusSubscriber(modid = HfCore.MOD_ID, value = Dist.CLIENT)
public final class NpcClient {
    private static final Set<Identifier> DIALOGUE_HIDDEN_HUD_LAYERS = Set.of(
            VanillaGuiLayers.CROSSHAIR,
            VanillaGuiLayers.HOTBAR,
            VanillaGuiLayers.PLAYER_HEALTH,
            VanillaGuiLayers.ARMOR_LEVEL,
            VanillaGuiLayers.FOOD_LEVEL,
            VanillaGuiLayers.VEHICLE_HEALTH,
            VanillaGuiLayers.AIR_LEVEL,
            VanillaGuiLayers.CONTEXTUAL_INFO_BAR_BACKGROUND,
            VanillaGuiLayers.EXPERIENCE_LEVEL,
            VanillaGuiLayers.CONTEXTUAL_INFO_BAR,
            VanillaGuiLayers.SELECTED_ITEM_NAME
    );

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
        NpcHeadShakePayload.setClientHandler(payload -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level != null && mc.level.getEntity(payload.entityId()) instanceof HfNpcEntity npc) {
                npc.startHeadShake(payload.durationTicks());
            }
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

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        NpcDialogueCamera.onClientTick(event);
    }

    @SubscribeEvent
    public static void onComputeCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        NpcDialogueCamera.onComputeCameraAngles(event);
    }

    @SubscribeEvent
    public static void onComputeFov(ViewportEvent.ComputeFov event) {
        NpcDialogueCamera.onComputeFov(event);
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        NpcDialogueCamera.onLogout(event);
    }

    @SubscribeEvent
    public static void onRenderGuiLayer(RenderGuiLayerEvent.Pre event) {
        if (HfClientConfig.hideHudDuringDialogue()
                && Minecraft.getInstance().gui.screen() instanceof NpcChatScreen
                && DIALOGUE_HIDDEN_HUD_LAYERS.contains(event.getName())) {
            event.setCanceled(true);
        }
    }
}
