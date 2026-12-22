package harvestfestival.buildings;

import java.util.List;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

/** Authoritative server-side handler for blueprint placement requests. */
public final class BuildingPlacementHandler {
    private static final double MAX_REQUEST_DISTANCE_SQR = 160.0D * 160.0D;

    public record PlacementOutcome(
            boolean success,
            List<BuildingPlacementError> errors,
            Component feedback) {
        public PlacementOutcome {
            errors = errors == null ? List.of() : List.copyOf(errors);
        }
    }

    private BuildingPlacementHandler() {}

    static void handleServer(ServerPlayer player, PlaceBuildingRequestPayload payload) {
        if (player == null || payload == null || player.isSpectator()) {
            return;
        }
        if (!(player.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        ItemStack held = player.getItemInHand(payload.hand());
        boolean inRange = payload.origin().distSqr(player.blockPosition()) <= MAX_REQUEST_DISTANCE_SQR;
        boolean canInteract = serverLevel.mayInteract(player, payload.origin());

        PlacementOutcome outcome = executePlacement(
                held,
                payload.buildingId(),
                player.hasInfiniteMaterials(),
                inRange,
                canInteract,
                () -> TownBuildingService.get().queueConstruction(
                        serverLevel, payload.buildingId(), payload.origin(), payload.rotation()));

        if (outcome.feedback() != null) {
            player.sendSystemMessage(outcome.feedback());
        }
        PacketDistributor.sendToPlayer(
                player,
                new BuildingPlacementResponsePayload(outcome.success(), payload.buildingId(), outcome.errors()));
    }

    /** Pure, testable placement authorization and survival-only blueprint consumption rule. */
    public static PlacementOutcome executePlacement(
            ItemStack held,
            Identifier requestedBuildingId,
            boolean hasInfiniteMaterials,
            boolean inRange,
            boolean canInteract,
            Supplier<TownBuildingService.PlacementResult> placeAction) {
        if (held == null || held.isEmpty() || !(held.getItem() instanceof BlueprintItem)) {
            return new PlacementOutcome(
                    false,
                    List.of(BuildingPlacementError.UNKNOWN_BUILDING),
                    Component.translatable("harvestfestival.building.preview.invalid_item")
                            .withStyle(ChatFormatting.RED));
        }
        Identifier heldBuildingId = BlueprintItem.getBuildingIdOrDefault(held);
        if (!heldBuildingId.equals(requestedBuildingId)) {
            return new PlacementOutcome(
                    false,
                    List.of(BuildingPlacementError.UNKNOWN_BUILDING),
                    Component.translatable("harvestfestival.building.preview.invalid_item")
                            .withStyle(ChatFormatting.RED));
        }
        if (!inRange) {
            return new PlacementOutcome(
                    false,
                    List.of(),
                    Component.translatable("harvestfestival.building.preview.out_of_range")
                            .withStyle(ChatFormatting.RED));
        }
        if (!canInteract) {
            return new PlacementOutcome(
                    false,
                    List.of(BuildingPlacementError.PROTECTED_OBSTRUCTION),
                    Component.translatable("harvestfestival.building.preview.no_permission")
                            .withStyle(ChatFormatting.RED));
        }

        TownBuildingService.PlacementResult result = placeAction.get();
        Component buildingName = resolveBuildingName(requestedBuildingId);
        if (!result.success()) {
            String errorList = result.errors().stream()
                    .map(error -> Component.translatable(error.translationKey()).getString())
                    .collect(Collectors.joining(", "));
            return new PlacementOutcome(
                    false,
                    result.errors(),
                    Component.translatable("harvestfestival.building.preview.place_failed", buildingName, errorList)
                            .withStyle(ChatFormatting.RED));
        }

        if (!hasInfiniteMaterials) {
            held.shrink(1);
        }
        return new PlacementOutcome(
                true,
                List.of(),
                Component.translatable("harvestfestival.building.preview.queued", buildingName)
                        .withStyle(ChatFormatting.GREEN));
    }

    private static Component resolveBuildingName(Identifier buildingId) {
        String key = TownBuildingService.get().getDefinition(buildingId)
                .map(BuildingDefinition::nameKey)
                .orElseGet(() -> BuildingDefinition.defaultNameKey(buildingId));
        return Component.translatable(key);
    }
}
