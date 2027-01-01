package harvestfestival.knowledge.client;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.gui.BlitRenderState;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.jspecify.annotations.Nullable;

/**
 * Offscreen renderer that batches locked item stacks and blits them using a solid tint color
 * (pure black silhouette on opaque item pixels while leaving transparent pixels untouched).
 */
final class SilhouetteItemsPipRenderer extends PictureInPictureRenderer<SilhouetteItemsRenderState> {
    private static final int FULL_BRIGHT = 15728880; // 0xF000F0, matching OversizedItemRenderer.
    private @Nullable List<Object> lastCacheKey;

    @Override
    public Class<SilhouetteItemsRenderState> getRenderStateClass() {
        return SilhouetteItemsRenderState.class;
    }

    @Override
    protected String getTextureLabel() {
        return "hf_journal_item_silhouettes";
    }

    @Override
    protected float getTranslateY(int height, int guiScale) {
        return height / 2.0F;
    }

    @Override
    protected boolean textureIsReadyToBlit(SilhouetteItemsRenderState state) {
        return !state.animated() && state.cacheKey().equals(this.lastCacheKey);
    }

    @Override
    protected void renderToTexture(
            SilhouetteItemsRenderState state,
            PoseStack poseStack,
            SubmitNodeCollector submitNodeCollector) {
        poseStack.scale(1.0F, -1.0F, -1.0F);
        float boxCenterX = (state.x0() + state.x1()) / 2.0F;
        float boxCenterY = (state.y0() + state.y1()) / 2.0F;
        Minecraft.getInstance().gameRenderer.lighting().setupFor(Lighting.Entry.ITEMS_FLAT);

        for (SilhouetteItemsRenderState.Entry entry : state.items()) {
            poseStack.pushPose();
            poseStack.translate(
                    (entry.x() + 8.0F - boxCenterX) / 16.0F,
                    (boxCenterY - (entry.y() + 8.0F)) / 16.0F,
                    0.0F);
            entry.itemState().submit(
                    poseStack,
                    submitNodeCollector,
                    FULL_BRIGHT,
                    OverlayTexture.NO_OVERLAY,
                    0);
            poseStack.popPose();
        }
        this.lastCacheKey = state.cacheKey();
    }

    @Override
    protected void blitTexture(SilhouetteItemsRenderState state, GuiRenderState guiRenderState) {
        super.blitTexture(state, new GuiRenderState() {
            @Override
            public void addBlitToCurrentLayer(BlitRenderState blit) {
                guiRenderState.addBlitToCurrentLayer(new BlitRenderState(
                        blit.pipeline(),
                        blit.textureSetup(),
                        blit.pose(),
                        blit.x0(),
                        blit.y0(),
                        blit.x1(),
                        blit.y1(),
                        blit.u0(),
                        blit.u1(),
                        blit.v0(),
                        blit.v1(),
                        state.tintColor(),
                        blit.scissorArea(),
                        blit.bounds()));
            }
        });
    }
}
