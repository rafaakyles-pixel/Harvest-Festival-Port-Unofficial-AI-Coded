package harvestfestival.mining.client;

import harvestfestival.core.HfCore;
import harvestfestival.mining.DarkCowEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;

/** Custom MIT model renderer for {@link DarkCowEntity}. */
public final class DarkCowRenderer extends MobRenderer<DarkCowEntity, LivingEntityRenderState, DarkCowModel> {
    private static final Identifier TEXTURE =
            Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "textures/entity/dark_cow.png");

    public DarkCowRenderer(EntityRendererProvider.Context context) {
        super(context, new DarkCowModel(context.bakeLayer(DarkCowModel.LAYER)), 0.7F);
    }

    @Override
    public LivingEntityRenderState createRenderState() {
        return new LivingEntityRenderState();
    }

    @Override
    public Identifier getTextureLocation(LivingEntityRenderState state) {
        return TEXTURE;
    }
}
