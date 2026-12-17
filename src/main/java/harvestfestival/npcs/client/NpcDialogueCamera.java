package harvestfestival.npcs.client;

import harvestfestival.core.HfClientConfig;
import harvestfestival.npcs.HfNpcEntity;
import harvestfestival.npcs.NpcDialogueCameraModel;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

/** Client-only non-mixin camera controller that frames the NPC and zooms FOV during NpcChatScreen. */
public final class NpcDialogueCamera {
    private static final NpcDialogueCameraModel MODEL = new NpcDialogueCameraModel();

    private NpcDialogueCamera() {}

    public static void onClientTick(ClientTickEvent.Post event) {
        if (!HfClientConfig.enableDialogueCamera()) {
            MODEL.reset();
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.gui.screen() instanceof NpcChatScreen chat) {
            MODEL.tick(true, chat.entityId());
        } else {
            MODEL.tick(false, NpcDialogueCameraModel.NO_ENTITY);
        }
    }

    public static void onComputeCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        if (!HfClientConfig.enableDialogueCamera()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || event.getCamera().isDetached()) {
            return;
        }
        float partialTick = (float) event.getPartialTick();
        float raw = MODEL.interpolatedProgress(partialTick);
        if (raw <= 0.0F || MODEL.targetEntityId() < 0) {
            return;
        }
        Entity target = mc.level.getEntity(MODEL.targetEntityId());
        if (!(target instanceof HfNpcEntity npc) || !npc.isAlive()) {
            return;
        }
        Vec3 camPos = event.getCamera().position();
        Vec3 targetPos = npc.getPosition(partialTick).add(0.0D, npc.getEyeHeight() * 0.92D, 0.0D);
        double dx = targetPos.x - camPos.x;
        double dy = targetPos.y - camPos.y;
        double dz = targetPos.z - camPos.z;
        if (dx * dx + dy * dy + dz * dz < 1.0E-4D) {
            return;
        }
        float eased = NpcDialogueCameraModel.smoothStep(raw);
        float targetYaw = NpcDialogueCameraModel.targetYawDegrees(dx, dz);
        float targetPitch = Math.clamp(NpcDialogueCameraModel.targetPitchDegrees(dx, dy, dz), -80.0F, 80.0F);
        event.setYaw(NpcDialogueCameraModel.lerpAngle(eased, event.getYaw(), targetYaw));
        event.setPitch(NpcDialogueCameraModel.lerpAngle(eased, event.getPitch(), targetPitch));
    }

    public static void onComputeFov(ViewportEvent.ComputeFov event) {
        if (!HfClientConfig.enableDialogueCamera()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || event.getCamera().isDetached()) {
            return;
        }
        float raw = MODEL.interpolatedProgress((float) event.getPartialTick());
        if (raw <= 0.0F) {
            return;
        }
        event.setFOV(NpcDialogueCameraModel.applyFovZoom(event.getFOV(), raw));
    }

    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        MODEL.reset();
    }
}
