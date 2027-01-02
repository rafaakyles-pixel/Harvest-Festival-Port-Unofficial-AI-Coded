package harvestfestival.knowledge.client;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import harvestfestival.core.HfCore;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.gui.BlitRenderState;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;
import org.jspecify.annotations.Nullable;

/**
 * Offscreen renderer that batches locked item stacks and blits them as a flat monochrome silhouette
 * (using vanilla {@code core/rendertype_outline} fragment shader so non-black tint colors replace
 * opaque item pixels uniformly while leaving transparent pixels untouched).
 */
final class SilhouetteItemsPipRenderer extends PictureInPictureRenderer<SilhouetteItemsRenderState> {
    private static final int FULL_BRIGHT = 15728880; // 0xF000F0, matching OversizedItemRenderer.
    static final RenderPipeline SILHOUETTE_PIPELINE = RenderPipeline.builder(RenderPipelines.GUI_TEXTURED_SNIPPET)
            .withLocation(Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "pipeline/gui_item_silhouette"))
            .withFragmentShader(Identifier.withDefaultNamespace("core/rendertype_outline"))
            .build();
    private @Nullable List<Object> lastCacheKey;

    static void registerPipeline(RegisterRenderPipelinesEvent event) {
        event.registerPipeline(SILHOUETTE_PIPELINE);
    }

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
                        SILHOUETTE_PIPELINE,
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
