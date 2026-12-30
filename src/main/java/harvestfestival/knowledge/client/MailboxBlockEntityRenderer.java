package harvestfestival.knowledge.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import harvestfestival.core.HfCore;
import harvestfestival.knowledge.MailboxBlock;
import harvestfestival.knowledge.MailboxBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Renders the floating mail icon above mailboxes when the local player has unread letters. */
final class MailboxBlockEntityRenderer implements BlockEntityRenderer<MailboxBlockEntity, MailboxRenderState> {
    private static final Identifier MAIL_TEXTURE =
            Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "textures/item/mail.png");
    private static final float HALF_SIZE = 0.25F;
    private static final int FULL_BRIGHT = 15728880;

    @Override
    public MailboxRenderState createRenderState() {
        return new MailboxRenderState();
    }

    @Override
    public void extractRenderState(
            MailboxBlockEntity blockEntity,
            MailboxRenderState state,
            float partialTicks,
            Vec3 cameraPosition,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(blockEntity, state, partialTicks, cameraPosition, breakProgress);
        state.facing = blockEntity.getBlockState().getValue(MailboxBlock.FACING);
        state.showMail = MailboxClientState.hasUnreadLetters(Minecraft.getInstance().player);
        long gameTime = blockEntity.getLevel() != null ? blockEntity.getLevel().getGameTime() : 0L;
        state.bobOffset = (float) Math.sin((gameTime + partialTicks) * 0.1D) * 0.04F;
    }

    @Override
    public void submit(
            MailboxRenderState state,
            PoseStack poseStack,
            SubmitNodeCollector submitNodeCollector,
            CameraRenderState camera) {
        if (!state.showMail) {
            return;
        }
        float offsetX = 0.5F;
        float offsetZ = 0.5F;
        Direction facing = state.facing;
        if (facing == Direction.NORTH) {
            offsetZ = 1.0F;
        } else if (facing == Direction.SOUTH) {
            offsetZ = 0.0F;
        } else if (facing == Direction.WEST) {
            offsetX = 1.0F;
        } else if (facing == Direction.EAST) {
            offsetX = 0.0F;
        }

        int light = state.lightCoords != 0 ? state.lightCoords : FULL_BRIGHT;
        poseStack.pushPose();
        poseStack.translate(offsetX, 1.35F + state.bobOffset, offsetZ);
        poseStack.mulPose(Axis.YP.rotationDegrees(-camera.yRot));
        submitNodeCollector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(MAIL_TEXTURE), (pose, buffer) -> {
            addVertex(pose, buffer, -HALF_SIZE, -HALF_SIZE, 0.0F, 1.0F, light);
            addVertex(pose, buffer, HALF_SIZE, -HALF_SIZE, 1.0F, 1.0F, light);
            addVertex(pose, buffer, HALF_SIZE, HALF_SIZE, 1.0F, 0.0F, light);
            addVertex(pose, buffer, -HALF_SIZE, HALF_SIZE, 0.0F, 0.0F, light);
        });
        poseStack.popPose();
    }

    private static void addVertex(
            PoseStack.Pose pose,
            VertexConsumer buffer,
            float x,
            float y,
            float u,
            float v,
            int light) {
        buffer.addVertex(pose, x, y, 0.0F)
                .setColor(0xFFFFFFFF)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light)
                .setNormal(pose, 0.0F, 0.0F, 1.0F);
    }

    @Override
    public AABB getRenderBoundingBox(MailboxBlockEntity blockEntity) {
        return new AABB(blockEntity.getBlockPos()).inflate(1.0D);
    }
}
