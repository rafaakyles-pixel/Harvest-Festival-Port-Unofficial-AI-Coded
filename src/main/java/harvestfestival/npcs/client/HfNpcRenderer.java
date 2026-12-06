package harvestfestival.npcs.client;

import com.mojang.blaze3d.vertex.PoseStack;
import harvestfestival.npcs.HfNpcEntity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.Identifier;

/** Humanoid renderer reusing the original NPC skins and per-NPC scale/offset. */
public class HfNpcRenderer extends HumanoidMobRenderer<HfNpcEntity, HfNpcRenderState, HumanoidModel<HfNpcRenderState>> {
    private final HumanoidModel<HfNpcRenderState> standardModel;
    private final HumanoidModel<HfNpcRenderState> slimModel;

    public HfNpcRenderer(EntityRendererProvider.Context context) {
        super(context, new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER)), 0.5F);
        this.standardModel = this.model;
        this.slimModel = new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_SLIM));
    }

    @Override
    public HfNpcRenderState createRenderState() {
        return new HfNpcRenderState();
    }

    @Override
    public void extractRenderState(HfNpcEntity entity, HfNpcRenderState state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.texture = entity.getTextureLocation();
        state.slim = entity.isSlimSkin();
        state.heightScale = entity.getNpcHeightScale();
        state.renderOffset = entity.getNpcRenderOffset();
        this.model = state.slim ? this.slimModel : this.standardModel;
    }

    @Override
    public Identifier getTextureLocation(HfNpcRenderState state) {
        return state.texture;
    }

    @Override
    protected void scale(HfNpcRenderState state, PoseStack poseStack) {
        float base = 0.9375F * state.heightScale;
        poseStack.scale(base, base, base);
        if (state.renderOffset != 0.0F) {
            poseStack.translate(0.0F, -state.renderOffset, 0.0F);
        }
    }
}
