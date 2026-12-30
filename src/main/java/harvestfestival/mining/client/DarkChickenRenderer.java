package harvestfestival.mining.client;

import com.mojang.blaze3d.vertex.PoseStack;
import harvestfestival.core.HfCore;
import harvestfestival.mining.DarkChickenEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

/** Custom MIT model renderer for {@link DarkChickenEntity}. */
public final class DarkChickenRenderer extends MobRenderer<DarkChickenEntity, DarkChickenRenderState, DarkChickenModel> {
    private static final Identifier TEXTURE =
            Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "textures/entity/dark_chicken.png");

    public DarkChickenRenderer(EntityRendererProvider.Context context) {
        super(context, new DarkChickenModel(context.bakeLayer(DarkChickenModel.ADULT_LAYER), false), 0.3F);
    }

    @Override
    public DarkChickenRenderState createRenderState() {
        return new DarkChickenRenderState();
    }

    @Override
    public void extractRenderState(DarkChickenEntity entity, DarkChickenRenderState state, float partialTicks) {
        super.extractRenderState(entity, state, partialTicks);
        state.flap = Mth.lerp(partialTicks, entity.oFlap, entity.flap);
        state.flapSpeed = Mth.lerp(partialTicks, entity.oFlapSpeed, entity.flapSpeed);
    }

    @Override
    public Identifier getTextureLocation(DarkChickenRenderState state) {
        return TEXTURE;
    }

    @Override
    protected void scale(DarkChickenRenderState state, PoseStack poseStack) {
        poseStack.scale(0.7F, 0.7F, 0.7F);
    }
}
