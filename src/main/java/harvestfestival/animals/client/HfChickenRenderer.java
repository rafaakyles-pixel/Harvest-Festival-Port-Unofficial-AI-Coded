package harvestfestival.animals.client;

import com.mojang.blaze3d.vertex.PoseStack;
import harvestfestival.animals.HfChickenEntity;
import harvestfestival.core.HfCore;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/** Custom MIT model renderer for {@link HfChickenEntity}. */
public class HfChickenRenderer extends MobRenderer<HfChickenEntity, HfChickenRenderState, HfChickenModel> {
    private static final Identifier ADULT_TEXTURE =
            Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "textures/entity/chicken_adult.png");
    private static final Identifier CHILD_TEXTURE =
            Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "textures/entity/chicken_child.png");

    private final HfChickenModel adultModel;
    private final HfChickenModel childModel;

    public HfChickenRenderer(EntityRendererProvider.Context context) {
        super(context, new HfChickenModel(context.bakeLayer(HfChickenModel.ADULT_LAYER), false), 0.3F);
        this.adultModel = this.model;
        this.childModel = new HfChickenModel(context.bakeLayer(HfChickenModel.CHILD_LAYER), true);
    }

    @Override
    public HfChickenRenderState createRenderState() {
        return new HfChickenRenderState();
    }

    @Override
    public void extractRenderState(HfChickenEntity entity, HfChickenRenderState state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.flap = Mth.lerp(partialTicks, entity.oFlap, entity.flap);
        state.flapSpeed = Mth.lerp(partialTicks, entity.oFlapSpeed, entity.flapSpeed);
    }

    @Override
    public void submit(
            HfChickenRenderState state,
            PoseStack poseStack,
            SubmitNodeCollector submitNodeCollector,
            CameraRenderState camera) {
        this.model = state.isBaby ? this.childModel : this.adultModel;
        super.submit(state, poseStack, submitNodeCollector, camera);
    }

    @Override
    public Identifier getTextureLocation(HfChickenRenderState state) {
        return state.isBaby ? CHILD_TEXTURE : ADULT_TEXTURE;
    }

    @Override
    protected void scale(HfChickenRenderState state, PoseStack poseStack) {
        poseStack.scale(0.7F, 0.7F, 0.7F);
    }
}
