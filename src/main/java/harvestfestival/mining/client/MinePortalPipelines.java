package harvestfestival.mining.client;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import harvestfestival.core.HfCore;
import harvestfestival.mining.MinePortalBlock;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.blockentity.AbstractEndPortalRenderer;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;

/** Custom End-portal-style render pipelines and render types for the 3 mine portal visual modes. */
final class MinePortalPipelines {
    private static final Identifier FRAGMENT_SHADER =
            Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "core/rendertype_mine_portal");

    static final RenderPipeline OVERWORLD_PIPELINE = createPipeline("pipeline/mine_portal_overworld", 0);
    static final RenderPipeline INTERNAL_PIPELINE = createPipeline("pipeline/mine_portal_internal", 1);
    static final RenderPipeline EXIT_PIPELINE = createPipeline("pipeline/mine_portal_exit", 2);

    static final RenderType OVERWORLD_TYPE = createRenderType("harvestfestival_mine_portal_overworld", OVERWORLD_PIPELINE);
    static final RenderType INTERNAL_TYPE = createRenderType("harvestfestival_mine_portal_internal", INTERNAL_PIPELINE);
    static final RenderType EXIT_TYPE = createRenderType("harvestfestival_mine_portal_exit", EXIT_PIPELINE);

    private MinePortalPipelines() {}

    private static RenderPipeline createPipeline(String path, int mode) {
        return RenderPipeline.builder(RenderPipelines.END_PORTAL_SNIPPET)
                .withLocation(Identifier.fromNamespaceAndPath(HfCore.MOD_ID, path))
                .withFragmentShader(FRAGMENT_SHADER)
                .withShaderDefine("PORTAL_LAYERS", 15)
                .withShaderDefine("MINE_PORTAL_MODE", mode)
                .build();
    }

    private static RenderType createRenderType(String name, RenderPipeline pipeline) {
        return RenderType.create(
                name,
                RenderSetup.builder(pipeline)
                        .withTexture("Sampler0", AbstractEndPortalRenderer.END_SKY_LOCATION)
                        .withTexture("Sampler1", AbstractEndPortalRenderer.END_PORTAL_LOCATION)
                        .createRenderSetup());
    }

    static void register(RegisterRenderPipelinesEvent event) {
        event.registerPipeline(OVERWORLD_PIPELINE);
        event.registerPipeline(INTERNAL_PIPELINE);
        event.registerPipeline(EXIT_PIPELINE);
    }

    static RenderType renderTypeFor(MinePortalBlock.PortalKind kind) {
        return switch (kind) {
            case OVERWORLD -> OVERWORLD_TYPE;
            case INTERNAL -> INTERNAL_TYPE;
            case EXIT -> EXIT_TYPE;
        };
    }
}
