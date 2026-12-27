package harvestfestival.animals.client;

import com.mojang.blaze3d.vertex.PoseStack;
import harvestfestival.animals.HfCowEntity;
import harvestfestival.core.HfCore;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;

/** Custom MIT model renderer for {@link HfCowEntity}. */
public class HfCowRenderer extends MobRenderer<HfCowEntity, LivingEntityRenderState, HfCowModel> {
    private static final Identifier ADULT_TEXTURE =
            Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "textures/entity/cow_adult.png");
    private static final Identifier CHILD_TEXTURE =
            Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "textures/entity/cow_child.png");

    private final HfCowModel adultModel;
    private final HfCowModel childModel;

    public HfCowRenderer(EntityRendererProvider.Context context) {
        super(context, new HfCowModel(context.bakeLayer(HfCowModel.ADULT_LAYER), false), 0.7F);
        this.adultModel = this.model;
        this.childModel = new HfCowModel(context.bakeLayer(HfCowModel.CHILD_LAYER), true);
    }

    @Override
    public LivingEntityRenderState createRenderState() {
        return new LivingEntityRenderState();
    }

    @Override
    public void submit(
            LivingEntityRenderState state,
            PoseStack poseStack,
            SubmitNodeCollector submitNodeCollector,
            CameraRenderState camera) {
        this.model = state.isBaby ? this.childModel : this.adultModel;
        super.submit(state, poseStack, submitNodeCollector, camera);
    }

    @Override
    public Identifier getTextureLocation(LivingEntityRenderState state) {
        return state.isBaby ? CHILD_TEXTURE : ADULT_TEXTURE;
    }

    @Override
    protected void scale(LivingEntityRenderState state, PoseStack poseStack) {
        if (state.isBaby) {
            poseStack.scale(0.5F, 0.5F, 0.5F);
        }
    }
}
