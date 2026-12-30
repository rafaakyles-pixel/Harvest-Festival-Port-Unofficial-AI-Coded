package harvestfestival.mining.client;

import harvestfestival.core.HfCore;
import harvestfestival.mining.DarkSheepEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;

/** Custom MIT model renderer for {@link DarkSheepEntity}. */
public final class DarkSheepRenderer extends MobRenderer<DarkSheepEntity, LivingEntityRenderState, DarkSheepModel> {
    private static final Identifier TEXTURE =
            Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "textures/entity/dark_sheep.png");

    public DarkSheepRenderer(EntityRendererProvider.Context context) {
        super(context, new DarkSheepModel(context.bakeLayer(DarkSheepModel.LAYER)), 0.7F);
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
