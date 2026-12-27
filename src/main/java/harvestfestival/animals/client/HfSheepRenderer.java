package harvestfestival.animals.client;

import com.mojang.blaze3d.vertex.PoseStack;
import harvestfestival.animals.HfSheepEntity;
import harvestfestival.core.HfCore;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;

/** Custom MIT model renderer for {@link HfSheepEntity} (wooly, sheared, and child variants). */
public class HfSheepRenderer extends MobRenderer<HfSheepEntity, HfSheepRenderState, HfSheepModel> {
    private static final Identifier ADULT_TEXTURE =
            Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "textures/entity/sheep_adult.png");
    private static final Identifier SHEARED_TEXTURE =
            Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "textures/entity/sheep_adult_sheared.png");
    private static final Identifier CHILD_TEXTURE =
            Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "textures/entity/sheep_child.png");

    private final HfSheepModel woolyModel;
    private final HfSheepModel shearedModel;
    private final HfSheepModel childModel;

    public HfSheepRenderer(EntityRendererProvider.Context context) {
        super(context, new HfSheepModel(context.bakeLayer(HfSheepModel.WOOLY_LAYER), false), 0.7F);
        this.woolyModel = this.model;
        this.shearedModel = new HfSheepModel(context.bakeLayer(HfSheepModel.SHEARED_LAYER), false);
        this.childModel = new HfSheepModel(context.bakeLayer(HfSheepModel.CHILD_LAYER), true);
    }

    @Override
    public HfSheepRenderState createRenderState() {
        return new HfSheepRenderState();
    }

    @Override
    public void extractRenderState(HfSheepEntity entity, HfSheepRenderState state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.sheared = entity.isSheared();
    }

    @Override
    public void submit(
            HfSheepRenderState state,
            PoseStack poseStack,
            SubmitNodeCollector submitNodeCollector,
            CameraRenderState camera) {
        if (state.isBaby) {
            this.model = this.childModel;
        } else {
            this.model = state.sheared ? this.shearedModel : this.woolyModel;
        }
        super.submit(state, poseStack, submitNodeCollector, camera);
    }

    @Override
    public Identifier getTextureLocation(HfSheepRenderState state) {
        if (state.isBaby) {
            return CHILD_TEXTURE;
        }
        return state.sheared ? SHEARED_TEXTURE : ADULT_TEXTURE;
    }

    @Override
    protected void scale(HfSheepRenderState state, PoseStack poseStack) {
        if (state.isBaby) {
            poseStack.scale(0.7F, 0.7F, 0.7F);
        }
    }
}
