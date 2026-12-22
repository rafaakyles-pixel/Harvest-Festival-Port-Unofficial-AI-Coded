package harvestfestival.buildings.client;

import harvestfestival.buildings.BlueprintItem;
import harvestfestival.buildings.BuildingDefinition;
import harvestfestival.buildings.BuildingPlacementResponsePayload;
import harvestfestival.buildings.BuildingSync;
import harvestfestival.buildings.BuildingTerrainView;
import harvestfestival.buildings.PlaceBuildingRequestPayload;
import harvestfestival.core.HfClientConfig;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/** Coordinates client preview state, raycasting, and blueprint right-click interactions. */
final class BuildingPreviewController {
    private static final double RAYCAST_DISTANCE = 128.0D;
    private static final BuildingPreviewModel MODEL = new BuildingPreviewModel();

    private BuildingPreviewController() {}

    static Optional<BuildingPreviewModel.PreviewSnapshot> snapshot() {
        return MODEL.snapshot();
    }

    static void onClientTick() {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        ClientLevel level = mc.level;
        if (player == null || level == null || player.isSpectator() || !HfClientConfig.showBuildingPreview()) {
            MODEL.reset();
            return;
        }
        updateForPlayer(player, level);
    }

    private static void updateForPlayer(Player player, ClientLevel level) {
        InteractionHand activeHand = resolveBlueprintHand(player);
        if (activeHand == null) {
            MODEL.reset();
            return;
        }
        ItemStack stack = player.getItemInHand(activeHand);
        Identifier buildingId = BlueprintItem.getBuildingIdOrDefault(stack);
        MODEL.syncHeldItem(Optional.of(buildingId), player.getInventory().getSelectedSlot(), activeHand);

        Optional<BuildingDefinition> defOpt = BuildingSync.resolveForClient(buildingId);
        if (defOpt.isEmpty()) {
            MODEL.reset();
            return;
        }
        BlockHitResult hit = raycast(level, player);
        Direction playerLook = Direction.fromYRot(player.getYRot());
        MODEL.update(
                defOpt.get(),
                level.dimension(),
                hit != null && hit.getType() == HitResult.Type.BLOCK ? hit.getBlockPos() : null,
                hit != null && hit.getType() == HitResult.Type.BLOCK ? hit.getDirection() : null,
                playerLook,
                BuildingTerrainView.forLevel(level),
                BuildingSync.clientTowns(),
                BuildingSync::clientDefinition);
    }

    static boolean handleRightClick(Player player, InteractionHand hand, ItemStack stack) {
        if (player == null || !(player.level() instanceof ClientLevel level)) {
            return false;
        }
        if (!(stack.getItem() instanceof BlueprintItem)) {
            return false;
        }
        Identifier buildingId = BlueprintItem.getBuildingIdOrDefault(stack);
        MODEL.syncHeldItem(Optional.of(buildingId), player.getInventory().getSelectedSlot(), hand);

        if (MODEL.mode() == BuildingPreviewModel.Mode.LOCKED) {
            if (player.isShiftKeyDown()) {
                Optional<BuildingPreviewModel.PreviewTarget> targetOpt = MODEL.requestConfirm();
                if (targetOpt.isPresent()) {
                    BuildingPreviewModel.PreviewTarget target = targetOpt.get();
                    ClientPacketDistributor.sendToServer(new PlaceBuildingRequestPayload(
                            hand, target.buildingId(), target.origin(), target.rotation()));
                }
                return true;
            }
            Optional<BuildingPreviewModel.PreviewSnapshot> current = MODEL.snapshot();
            if (MODEL.cancel()) {
                Component name = current
                        .map(s -> Component.translatable(s.definition().nameKey()))
                        .orElseGet(() -> Component.translatable(BuildingDefinition.defaultNameKey(buildingId)));
                player.sendSystemMessage(Component.translatable("harvestfestival.building.preview.cancelled", name)
                        .withStyle(ChatFormatting.RED));
            }
            return true;
        }

        updateForPlayer(player, level);
        if (MODEL.lock()) {
            MODEL.snapshot().ifPresent(snap -> {
                Component name = Component.translatable(snap.definition().nameKey());
                player.sendSystemMessage(Component.translatable("harvestfestival.building.preview.locked_chat", name)
                        .withStyle(ChatFormatting.YELLOW));
            });
            return true;
        }

        player.sendSystemMessage(Component.translatable("harvestfestival.building.preview.no_target")
                .withStyle(ChatFormatting.GRAY));
        return true;
    }

    static void onPlacementResponse(BuildingPlacementResponsePayload payload) {
        MODEL.onServerPlacementResult(payload.success(), payload.errors());
    }

    static void reset() {
        MODEL.reset();
    }

    private static InteractionHand resolveBlueprintHand(Player player) {
        if (player.getMainHandItem().getItem() instanceof BlueprintItem) {
            return InteractionHand.MAIN_HAND;
        }
        if (player.getOffhandItem().getItem() instanceof BlueprintItem) {
            return InteractionHand.OFF_HAND;
        }
        return null;
    }

    private static BlockHitResult raycast(ClientLevel level, Player player) {
        Vec3 start = player.getEyePosition();
        Vec3 look = player.getViewVector(1.0F);
        Vec3 end = start.add(look.x * RAYCAST_DISTANCE, look.y * RAYCAST_DISTANCE, look.z * RAYCAST_DISTANCE);
        return level.clip(new ClipContext(start, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
    }
}
