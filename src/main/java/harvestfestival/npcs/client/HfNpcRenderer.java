package harvestfestival.npcs.client;

import com.mojang.blaze3d.vertex.PoseStack;
import harvestfestival.core.HfCore;
import harvestfestival.npcs.HfNpcEntity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.CustomHeadLayer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.layers.WingsLayer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;

/** Humanoid renderer reusing the original NPC skins, baby/slim variants, and per-NPC scale/offset. */
public class HfNpcRenderer extends MobRenderer<HfNpcEntity, HfNpcRenderState, HumanoidModel<HfNpcRenderState>> {
    public static final ModelLayerLocation BABY_LAYER =
            new ModelLayerLocation(Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "npc"), "baby");
    public static final ModelLayerLocation BABY_SLIM_LAYER =
            new ModelLayerLocation(Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "npc"), "baby_slim");

    private final HumanoidModel<HfNpcRenderState> standardModel;
    private final HumanoidModel<HfNpcRenderState> slimModel;
    private final HumanoidModel<HfNpcRenderState> babyModel;
    private final HumanoidModel<HfNpcRenderState> babySlimModel;

    public HfNpcRenderer(EntityRendererProvider.Context context) {
        super(context, new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER)), 0.5F);
        this.standardModel = this.model;
        this.slimModel = new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_SLIM));
        this.babyModel = new HumanoidModel<>(context.bakeLayer(BABY_LAYER));
        this.babySlimModel = new HumanoidModel<>(context.bakeLayer(BABY_SLIM_LAYER));
        this.addLayer(new CustomHeadLayer<>(this, context.getModelSet(), context.getPlayerSkinRenderCache(),
                CustomHeadLayer.Transforms.DEFAULT));
        this.addLayer(new WingsLayer<>(this, context.getModelSet(), context.getEquipmentRenderer()));
        this.addLayer(new ItemInHandLayer<>(this));
    }

    @Override
    public HfNpcRenderState createRenderState() {
        return new HfNpcRenderState();
    }

    @Override
    public void extractRenderState(HfNpcEntity entity, HfNpcRenderState state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        HumanoidMobRenderer.extractHumanoidRenderState(entity, state, partialTicks, this.itemModelResolver);
        state.texture = entity.getTextureLocation();
        state.slim = entity.isSlimSkin();
        state.heightScale = entity.getNpcHeightScale();
        state.renderOffset = entity.getNpcRenderOffset();
        state.headShakeYawOffset = entity.getHeadShakeYawOffset(partialTicks);
        state.yRot += state.headShakeYawOffset;
    }

    @Override
    public void submit(HfNpcRenderState state, PoseStack poseStack, SubmitNodeCollector submitNodeCollector,
                       CameraRenderState camera) {
        if (state.isBaby) {
            this.model = state.slim ? this.babySlimModel : this.babyModel;
        } else {
            this.model = state.slim ? this.slimModel : this.standardModel;
        }
        super.submit(state, poseStack, submitNodeCollector, camera);
    }

    @Override
    public Identifier getTextureLocation(HfNpcRenderState state) {
        return state.texture;
    }

    @Override
    protected void scale(HfNpcRenderState state, PoseStack poseStack) {
        float base = 0.9375F * state.heightScale;
        poseStack.scale(base, base, base);
    }
}
