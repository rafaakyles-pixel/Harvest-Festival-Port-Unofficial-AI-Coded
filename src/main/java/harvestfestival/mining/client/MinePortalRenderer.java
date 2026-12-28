package harvestfestival.mining.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Transformation;
import harvestfestival.mining.MinePortalBlock;
import harvestfestival.mining.MinePortalBlockEntity;
import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.FaceInfo;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.util.Util;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

/** Renders 1x2 vertical mine portals using custom End-portal-style shader pipelines. */
final class MinePortalRenderer implements BlockEntityRenderer<MinePortalBlockEntity, MinePortalRenderState> {
    private static final Vector3fc FROM = new Vector3f(0.0F, 0.0F, 0.0F);
    private static final Vector3fc TO = new Vector3f(1.0F, 1.0F, 1.0F);

    private static final Map<Direction, List<Vector3fc>> FACES = Util.makeEnumMap(
            Direction.class,
            direction -> {
                FaceInfo faceInfo = FaceInfo.fromFacing(direction);
                return List.of(
                        faceInfo.getVertexInfo(0).select(FROM, TO),
                        faceInfo.getVertexInfo(1).select(FROM, TO),
                        faceInfo.getVertexInfo(2).select(FROM, TO),
                        faceInfo.getVertexInfo(3).select(FROM, TO));
            });

    // Recessed 2px from each side, matching MinePortalBlock.X_SHAPE and Z_SHAPE
    private static final Transformation X_AXIS_TRANSFORM =
            new Transformation(new Vector3f(0.0F, 0.0F, 0.125F), null, new Vector3f(1.0F, 1.0F, 0.75F), null);
    private static final Transformation Z_AXIS_TRANSFORM =
            new Transformation(new Vector3f(0.125F, 0.0F, 0.0F), null, new Vector3f(0.75F, 1.0F, 1.0F), null);

    @Override
    public MinePortalRenderState createRenderState() {
        return new MinePortalRenderState();
    }

    @Override
    public void extractRenderState(
            MinePortalBlockEntity blockEntity,
            MinePortalRenderState state,
            float partialTicks,
            Vec3 cameraPosition,
            ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(blockEntity, state, partialTicks, cameraPosition, breakProgress);
        BlockState blockState = blockEntity.getBlockState();
        state.kind = blockState.getValue(MinePortalBlock.KIND);
        state.axis = blockState.getValue(MinePortalBlock.AXIS);
        state.facesToShow.clear();
        if (state.axis == Direction.Axis.X) {
            state.facesToShow.add(Direction.NORTH);
            state.facesToShow.add(Direction.SOUTH);
        } else {
            state.facesToShow.add(Direction.EAST);
            state.facesToShow.add(Direction.WEST);
        }
        var level = blockEntity.getLevel();
        if (level != null) {
            var pos = blockEntity.getBlockPos();
            for (Direction dir : Direction.values()) {
                if (state.facesToShow.contains(dir)) {
                    continue;
                }
                var neighborPos = pos.relative(dir);
                var neighborState = level.getBlockState(neighborPos);
                if (!(neighborState.getBlock() instanceof MinePortalBlock)
                        && !neighborState.isSolidRender()) {
                    state.facesToShow.add(dir);
                }
            }
        }
    }

    @Override
    public void submit(
            MinePortalRenderState state,
            PoseStack poseStack,
            SubmitNodeCollector submitNodeCollector,
            CameraRenderState camera) {
        if (state.facesToShow.isEmpty()) {
            return;
        }
        RenderType renderType = MinePortalPipelines.renderTypeFor(state.kind);
        poseStack.pushPose();
        poseStack.mulPose(state.axis == Direction.Axis.X ? X_AXIS_TRANSFORM : Z_AXIS_TRANSFORM);
        submitNodeCollector.submitCustomGeometry(poseStack, renderType, (pose, buffer) -> {
            for (Direction direction : state.facesToShow) {
                for (Vector3fc faceVertex : FACES.get(direction)) {
                    buffer.addVertex(pose, faceVertex);
                }
            }
        });
        poseStack.popPose();
    }
}
