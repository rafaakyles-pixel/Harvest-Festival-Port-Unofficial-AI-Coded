package harvestfestival.npcs.client;

import harvestfestival.npcs.NpcContent;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid = "harvestfestival", value = Dist.CLIENT)
public final class NpcClient {
    static final ModelLayerLocation JAMIE_LAYER = new ModelLayerLocation(
            Identifier.fromNamespaceAndPath("harvestfestival", "jamie"), "main");

    private NpcClient() {}

    public static LayerDefinition layer() {
        var mesh = HumanoidModel.createMesh(CubeDeformation.NONE, 0);
        // ModelNPC(false): only the left arm differs from the inherited ModelBiped.
        mesh.getRoot().addOrReplaceChild("left_arm",
                CubeListBuilder.create().texOffs(32, 48).addBox(-1, -2, -2, 4, 12, 4),
                PartPose.offset(5, 2, 0));
        return LayerDefinition.create(mesh, 64, 64);
    }

    @SubscribeEvent
    public static void layers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(JAMIE_LAYER, NpcClient::layer);
    }

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(NpcContent.JAMIE.get(), JamieRenderer::new);
    }
}
