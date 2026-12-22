package harvestfestival.buildings.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.blaze3d.vertex.VertexConsumer;
import harvestfestival.buildings.BuildingTemplate;
import harvestfestival.core.HfClientConfig;
import harvestfestival.core.HfCore;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockStateModelSet;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.RandomSource;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.client.event.ExtractLevelRenderStateEvent;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;

/** Renders the translucent 3D building ghost, foundation preview, and obstruction/bounds outlines. */
final class BuildingPreviewRenderer {
    private static final ContextKey<PreviewRenderData> PREVIEW_DATA_KEY =
            new ContextKey<>(Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "building_preview"));

    private static final int TINT_VALID_HOVER = 0xA0D8FFE0;
    private static final int TINT_VALID_LOCKED = 0xC0E4FFEC;
    private static final int TINT_INVALID = 0xA6FF9696;
    private static final int TINT_OBSTRUCTED = 0xCCFF4040;
    private static final int TINT_FOUNDATION = 0x999AD4FF;

    private static final int OUTLINE_VALID_HOVER = 0xFF3CE66E;
    private static final int OUTLINE_VALID_LOCKED = 0xFFFFC845;
    private static final int OUTLINE_INVALID = 0xFFFF3B3B;
    private static final int OUTLINE_OBSTRUCTED = 0xFFFF2222;
    private static final int OUTLINE_UNSUPPORTED = 0xFFFF6600;
    private static final int OUTLINE_FOUNDATION = 0xAA4FC3F7;

    private static final int MAX_OBSTRUCTION_OUTLINES = 256;
    private static final int MAX_FOUNDATION_OUTLINES = 512;

    private static final Direction[] DIRECTIONS = Direction.values();
    private static final Map<ModelCacheKey, List<CachedGhostBlock>> TEMPLATE_CACHE = new HashMap<>();

    private record ModelCacheKey(Identifier buildingId, Rotation rotation) {}

    private record CachedGhostBlock(BlockPos relativePos, List<BlockStateModelPart> parts) {}

    private record PreviewRenderData(
            BlockPos origin,
            boolean valid,
            boolean locked,
            BoundingBox bounds,
            List<CachedGhostBlock> templateBlocks,
            List<BlockPos> foundationPositions,
            List<BlockStateModelPart> foundationParts,
            Set<BlockPos> obstructedSet,
            List<BlockPos> obstructedList,
            List<BlockPos> unsupportedPillars) {}

    private BuildingPreviewRenderer() {}

    static void clearCache() {
        TEMPLATE_CACHE.clear();
    }

    static void onExtractLevelRenderState(ExtractLevelRenderStateEvent event) {
        if (!HfClientConfig.showBuildingPreview()) {
            return;
        }
        Optional<BuildingPreviewModel.PreviewSnapshot> snapshotOpt = BuildingPreviewController.snapshot();
        if (snapshotOpt.isEmpty()) {
            return;
        }
        BuildingPreviewModel.PreviewSnapshot snap = snapshotOpt.get();
        Minecraft mc = Minecraft.getInstance();
        BlockStateModelSet modelSet = mc.getModelManager().getBlockStateModelSet();

        ModelCacheKey cacheKey = new ModelCacheKey(snap.definition().id(), snap.target().rotation());
        List<CachedGhostBlock> templateBlocks = TEMPLATE_CACHE.computeIfAbsent(
                cacheKey,
                key -> bakeTemplateBlocks(snap.definition().template(), snap.target().rotation(), modelSet));

        List<BlockStateModelPart> foundationParts = List.of();
        if (!snap.foundation().positions().isEmpty()) {
            foundationParts = collectParts(snap.foundation().block(), modelSet, 0L);
        }

        Set<BlockPos> obstructedSet = snap.obstructedPositions().isEmpty()
                ? Set.of()
                : new HashSet<>(snap.obstructedPositions());

        PreviewRenderData data = new PreviewRenderData(
                snap.target().origin(),
                snap.isValid(),
                snap.isLocked(),
                snap.worldBounds(),
                templateBlocks,
                snap.foundation().positions(),
                foundationParts,
                obstructedSet,
                snap.obstructedPositions(),
                snap.unsupportedPillarBases());
        event.getRenderState().setRenderData(PREVIEW_DATA_KEY, data);
    }

    static void onSubmitCustomGeometry(SubmitCustomGeometryEvent event) {
        PreviewRenderData data = event.getLevelRenderState().getRenderData(PREVIEW_DATA_KEY);
        if (data == null) {
            return;
        }
        Vec3 cameraPos = event.getLevelRenderState().cameraRenderState.pos;
        PoseStack poseStack = event.getPoseStack();
        SubmitNodeCollector collector = event.getSubmitNodeCollector();
        BlockPos origin = data.origin();

        int templateTint = data.valid()
                ? (data.locked() ? TINT_VALID_LOCKED : TINT_VALID_HOVER)
                : TINT_INVALID;

        poseStack.pushPose();
        poseStack.translate(origin.getX() - cameraPos.x, origin.getY() - cameraPos.y, origin.getZ() - cameraPos.z);
        collector.submitCustomGeometry(
                poseStack,
                RenderTypes.entityTranslucent(TextureAtlas.LOCATION_BLOCKS),
                (basePose, consumer) -> renderGhostBlocks(basePose, consumer, data, templateTint));
        poseStack.popPose();

        // Outer building bounds outline
        BoundingBox bounds = data.bounds();
        VoxelShape boundsShape = Shapes.create(
                0.0D, 0.0D, 0.0D,
                bounds.getXSpan(), bounds.getYSpan(), bounds.getZSpan());
        int boundsColor = data.valid()
                ? (data.locked() ? OUTLINE_VALID_LOCKED : OUTLINE_VALID_HOVER)
                : OUTLINE_INVALID;
        poseStack.pushPose();
        poseStack.translate(
                bounds.minX() - cameraPos.x,
                bounds.minY() - cameraPos.y,
                bounds.minZ() - cameraPos.z);
        collector.submitShapeOutline(poseStack, boundsShape, RenderTypes.lines(), boundsColor, 3.0F, false);
        poseStack.popPose();

        // Foundation outline (subtle cyan, capped for performance)
        int foundationLimit = Math.min(data.foundationPositions().size(), MAX_FOUNDATION_OUTLINES);
        for (int i = 0; i < foundationLimit; i++) {
            BlockPos pos = data.foundationPositions().get(i);
            submitBlockOutline(poseStack, collector, cameraPos, pos, OUTLINE_FOUNDATION, 1.5F);
        }

        // Obstructed blocks outline (bright red, capped)
        int obstructionLimit = Math.min(data.obstructedList().size(), MAX_OBSTRUCTION_OUTLINES);
        for (int i = 0; i < obstructionLimit; i++) {
            BlockPos pos = data.obstructedList().get(i);
            submitBlockOutline(poseStack, collector, cameraPos, pos, OUTLINE_OBSTRUCTED, 3.5F);
        }

        // Unsupported pillar base outline (orange)
        for (BlockPos pillarPos : data.unsupportedPillars()) {
            submitBlockOutline(poseStack, collector, cameraPos, pillarPos, OUTLINE_UNSUPPORTED, 3.5F);
        }
    }

    private static void submitBlockOutline(
            PoseStack poseStack,
            SubmitNodeCollector collector,
            Vec3 cameraPos,
            BlockPos pos,
            int argbColor,
            float width) {
        poseStack.pushPose();
        poseStack.translate(pos.getX() - cameraPos.x, pos.getY() - cameraPos.y, pos.getZ() - cameraPos.z);
        collector.submitShapeOutline(poseStack, Shapes.block(), RenderTypes.lines(), argbColor, width, false);
        poseStack.popPose();
    }

    private static void renderGhostBlocks(
            PoseStack.Pose basePose,
            VertexConsumer consumer,
            PreviewRenderData data,
            int templateTint) {
        QuadInstance quadInstance = new QuadInstance();
        quadInstance.setLightCoords(LightCoordsUtil.FULL_BRIGHT);
        quadInstance.setOverlayCoords(OverlayTexture.NO_OVERLAY);

        BlockPos origin = data.origin();
        PoseStack localPose = new PoseStack();

        for (CachedGhostBlock block : data.templateBlocks()) {
            BlockPos rel = block.relativePos();
            BlockPos worldPos = origin.offset(rel);
            int color = data.obstructedSet().contains(worldPos) ? TINT_OBSTRUCTED : templateTint;
            quadInstance.setColor(color);
            emitParts(localPose, basePose, rel.getX(), rel.getY(), rel.getZ(), block.parts(), quadInstance, consumer);
        }

        if (!data.foundationParts().isEmpty()) {
            quadInstance.setColor(TINT_FOUNDATION);
            for (BlockPos foundationPos : data.foundationPositions()) {
                int dx = foundationPos.getX() - origin.getX();
                int dy = foundationPos.getY() - origin.getY();
                int dz = foundationPos.getZ() - origin.getZ();
                emitParts(localPose, basePose, dx, dy, dz, data.foundationParts(), quadInstance, consumer);
            }
        }
    }

    private static void emitParts(
            PoseStack scratch,
            PoseStack.Pose basePose,
            int dx,
            int dy,
            int dz,
            List<BlockStateModelPart> parts,
            QuadInstance quadInstance,
            VertexConsumer consumer) {
        PoseStack.Pose targetPose = basePose.copy();
        targetPose.pose().translate(dx, dy, dz);
        for (BlockStateModelPart part : parts) {
            for (Direction dir : DIRECTIONS) {
                for (BakedQuad quad : part.getQuads(dir)) {
                    consumer.putBakedQuad(targetPose, quad, quadInstance);
                }
            }
            for (BakedQuad quad : part.getQuads(null)) {
                consumer.putBakedQuad(targetPose, quad, quadInstance);
            }
        }
    }

    private static List<CachedGhostBlock> bakeTemplateBlocks(
            BuildingTemplate template,
            Rotation rotation,
            BlockStateModelSet modelSet) {
        List<CachedGhostBlock> result = new ArrayList<>();
        for (BuildingTemplate.BlockEntry entry : template.blocks()) {
            if (entry.state().isAir()) {
                continue;
            }
            BlockPos relPos = entry.pos().rotate(rotation);
            BlockState state = BuildingTemplate.transformState(entry.state(), rotation);
            long seed = entry.pos().asLong();
            List<BlockStateModelPart> parts = collectParts(state, modelSet, seed);
            if (!parts.isEmpty()) {
                result.add(new CachedGhostBlock(relPos, parts));
            }
        }
        return List.copyOf(result);
    }

    private static List<BlockStateModelPart> collectParts(
            BlockState state,
            BlockStateModelSet modelSet,
            long seed) {
        BlockStateModel model = modelSet.get(state);
        List<BlockStateModelPart> parts = new ArrayList<>();
        model.collectParts(RandomSource.create(seed), parts);
        return List.copyOf(parts);
    }
}
