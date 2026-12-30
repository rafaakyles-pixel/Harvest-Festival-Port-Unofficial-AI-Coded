package harvestfestival.tools;

import harvestfestival.core.HfClientConfig;
import harvestfestival.core.HfCore;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ExtractBlockOutlineRenderStateEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;

/** Client-only wireframe outline renderer for charged hoes, watering cans, and sickles. */
@EventBusSubscriber(modid = HfCore.MOD_ID, value = Dist.CLIENT)
public final class ToolAreaWireframeClient {
    private static final float OUTLINE_WIDTH = 2.5F;

    private record OutlineBox(BlockPos pos, VoxelShape shape, boolean translucent) {}

    private ToolAreaWireframeClient() {}

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        ToolActionSync.clearClient();
    }

    /** Syncs client inventoryMenu.lastSlots before CreativeInventoryListener attaches, preventing ghost items after deleting slots. */
    @SubscribeEvent
    public static void onScreenOpening(ScreenEvent.Opening event) {
        if (event.getNewScreen() instanceof CreativeModeInventoryScreen
                && !(event.getCurrentScreen() instanceof CreativeModeInventoryScreen)) {
            Player player = Minecraft.getInstance().player;
            if (player != null && player.hasInfiniteMaterials()) {
                player.inventoryMenu.broadcastChanges();
            }
        }
    }

    @SubscribeEvent
    public static void extractBlockOutline(ExtractBlockOutlineRenderStateEvent event) {
        if (!HfClientConfig.showToolWireframe()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null || player.isSpectator()) {
            return;
        }
        ClientLevel level = event.getLevel();
        ItemStack activeStack = player.isUsingItem() ? player.getUseItem() : player.getMainHandItem();
        if (activeStack.isEmpty()) {
            return;
        }
        int elapsed = player.isUsingItem()
                ? Math.max(0, activeStack.getUseDuration(player) - player.getUseItemRemainingTicks())
                : 0;
        ToolAreaPreview.BlockView view = new ToolAreaPreview.BlockView() {
            @Override
            public boolean hasChunkAt(BlockPos pos) {
                return level.hasChunkAt(pos);
            }

            @Override
            public BlockState stateAt(BlockPos pos) {
                return level.getBlockState(pos);
            }

            @Override
            public boolean isEmptyAt(BlockPos pos) {
                return level.isEmptyBlock(pos);
            }
        };
        ToolAreaPreview.Result preview = ToolAreaPreview.compute(
                activeStack,
                event.getBlockPos(),
                event.getHitResult().getDirection(),
                Direction.fromYRot(player.getYRot()),
                player.isShiftKeyDown(),
                player.isUsingItem(),
                elapsed,
                player.isCreative(),
                view,
                ToolActionSync.clientRules()
        );
        if (preview.isEmpty()) {
            return;
        }

        CollisionContext context = event.getCollisionContext();
        List<OutlineBox> boxes = new ArrayList<>(preview.targets().size());
        boolean containsAnchor = false;
        BlockPos anchor = event.getBlockPos();
        for (BlockPos targetPos : preview.targets()) {
            if (!level.getWorldBorder().isWithinBounds(targetPos)) {
                continue;
            }
            BlockState targetState = level.getBlockState(targetPos);
            VoxelShape shape = targetState.getShape(level, targetPos, context);
            if (shape.isEmpty()) {
                shape = Shapes.block();
            }
            BlockStateModel model = mc.getModelManager().getBlockStateModelSet().get(targetState);
            boolean translucent = model.hasMaterialFlag(level, targetPos, targetState, 1);
            boxes.add(new OutlineBox(targetPos, shape, translucent));
            if (targetPos.equals(anchor)) {
                containsAnchor = true;
            }
        }
        if (boxes.isEmpty()) {
            return;
        }

        List<OutlineBox> immutableBoxes = List.copyOf(boxes);
        int color = preview.argbColor();
        boolean cancelDefault = containsAnchor;
        event.addCustomRenderer((outlineState, submitNodeCollector, poseStack, levelRenderState) -> {
            Vec3 cameraPos = levelRenderState.cameraRenderState.pos;
            for (OutlineBox box : immutableBoxes) {
                poseStack.pushPose();
                poseStack.translate(
                        box.pos().getX() - cameraPos.x,
                        box.pos().getY() - cameraPos.y,
                        box.pos().getZ() - cameraPos.z
                );
                if (outlineState.highContrast()) {
                    submitNodeCollector.submitShapeOutline(
                            poseStack,
                            box.shape(),
                            RenderTypes.secondaryBlockOutline(),
                            0xFF000000,
                            7.0F,
                            box.translucent()
                    );
                }
                submitNodeCollector.submitShapeOutline(
                        poseStack,
                        box.shape(),
                        RenderTypes.lines(),
                        color,
                        OUTLINE_WIDTH,
                        box.translucent()
                );
                poseStack.popPose();
            }
            return cancelDefault;
        });
    }
}
