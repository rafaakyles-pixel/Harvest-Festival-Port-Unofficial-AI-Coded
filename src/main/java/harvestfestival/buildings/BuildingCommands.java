package harvestfestival.buildings;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import harvestfestival.town.Town;
import harvestfestival.town.TownSavedData;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.IdentifierArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Administrative /hf building commands for listing definitions and placing buildings authoritatively. */
public final class BuildingCommands {
    private static final List<String> ROTATION_SUGGESTIONS = List.of(
            "0", "90", "180", "270",
            "none", "clockwise_90", "clockwise_180", "counterclockwise_90");

    private BuildingCommands() {}

    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("hf")
                .then(Commands.literal("building")
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.literal("list")
                                .executes(ctx -> listBuildings(ctx.getSource())))
                        .then(Commands.literal("status")
                                .executes(ctx -> showStatus(ctx.getSource())))
                        .then(Commands.literal("build")
                                .then(Commands.argument("id", IdentifierArgument.id())
                                        .suggests(BuildingCommands::suggestBuildings)
                                        .executes(ctx -> queueBuilding(
                                                ctx.getSource(),
                                                IdentifierArgument.getId(ctx, "id"),
                                                null,
                                                Rotation.NONE))
                                        .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                                .executes(ctx -> queueBuilding(
                                                        ctx.getSource(),
                                                        IdentifierArgument.getId(ctx, "id"),
                                                        BlockPosArgument.getBlockPos(ctx, "pos"),
                                                        Rotation.NONE))
                                                .then(Commands.argument("rotation", StringArgumentType.word())
                                                        .suggests(BuildingCommands::suggestRotations)
                                                        .executes(ctx -> queueBuildingWithRotation(
                                                                ctx.getSource(),
                                                                IdentifierArgument.getId(ctx, "id"),
                                                                BlockPosArgument.getBlockPos(ctx, "pos"),
                                                                StringArgumentType.getString(ctx, "rotation")))))))
                        .then(Commands.literal("place")
                                .then(Commands.argument("id", IdentifierArgument.id())
                                        .suggests(BuildingCommands::suggestBuildings)
                                        .executes(ctx -> placeBuilding(
                                                ctx.getSource(),
                                                IdentifierArgument.getId(ctx, "id"),
                                                null,
                                                Rotation.NONE))
                                        .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                                .executes(ctx -> placeBuilding(
                                                        ctx.getSource(),
                                                        IdentifierArgument.getId(ctx, "id"),
                                                        BlockPosArgument.getBlockPos(ctx, "pos"),
                                                        Rotation.NONE))
                                                .then(Commands.argument("rotation", StringArgumentType.word())
                                                        .suggests(BuildingCommands::suggestRotations)
                                                        .executes(ctx -> placeBuildingWithRotation(
                                                                ctx.getSource(),
                                                                IdentifierArgument.getId(ctx, "id"),
                                                                BlockPosArgument.getBlockPos(ctx, "pos"),
                                                                StringArgumentType.getString(ctx, "rotation")))))))));
    }

    private static CompletableFuture<Suggestions> suggestBuildings(
            CommandContext<CommandSourceStack> ctx, SuggestionsBuilder builder) {
        return SharedSuggestionProvider.suggestResource(BuildingRegistry.INSTANCE.ids(), builder);
    }

    private static CompletableFuture<Suggestions> suggestRotations(
            CommandContext<CommandSourceStack> ctx, SuggestionsBuilder builder) {
        return SharedSuggestionProvider.suggest(ROTATION_SUGGESTIONS, builder);
    }

    private static int listBuildings(CommandSourceStack source) {
        List<BuildingDefinition> sorted = TownBuildingService.get().allDefinitions().stream()
                .sorted(Comparator.comparing(def -> def.id().toString()))
                .toList();
        if (sorted.isEmpty()) {
            source.sendSuccess(() -> Component.translatable("commands.harvestfestival.building.list_empty"), false);
            return 1;
        }
        source.sendSuccess(() -> Component.translatable(
                "commands.harvestfestival.building.list_header", sorted.size()), false);
        for (BuildingDefinition def : sorted) {
            BoundingBox bounds = def.template().localBounds();
            source.sendSuccess(() -> Component.translatable(
                    "commands.harvestfestival.building.list_entry",
                    def.id().toString(),
                    bounds.getXSpan(),
                    bounds.getYSpan(),
                    bounds.getZSpan(),
                    def.inhabitants().size()), false);
        }
        return sorted.size();
    }

    private static int placeBuildingWithRotation(
            CommandSourceStack source, Identifier rawId, BlockPos pos, String rawRotation) {
        Optional<Rotation> rotation = parseRotation(rawRotation);
        if (rotation.isEmpty()) {
            source.sendFailure(Component.translatable("commands.harvestfestival.building.invalid_rotation", rawRotation));
            return 0;
        }
        return placeBuilding(source, rawId, pos, rotation.get());
    }

    private static int placeBuilding(
            CommandSourceStack source, Identifier rawId, BlockPos explicitOrigin, Rotation rotation) {
        TownBuildingService service = TownBuildingService.get();
        Optional<BuildingDefinition> defOpt = service.getDefinition(rawId);
        if (defOpt.isEmpty()) {
            source.sendFailure(Component.translatable("commands.harvestfestival.building.unknown", rawId.toString()));
            return 0;
        }
        BuildingDefinition def = defOpt.get();
        BlockPos origin = explicitOrigin != null
                ? explicitOrigin
                : BlockPos.containing(source.getPosition()).offset(0, def.offsetY(), 0);

        TownBuildingService.PlacementResult result = service.placeInstant(
                source.getLevel(), def.id(), origin, rotation);
        if (!result.success()) {
            String errorList = result.errors().stream()
                    .map(error -> Component.translatable(error.translationKey()).getString())
                    .collect(Collectors.joining(", "));
            source.sendFailure(Component.translatable(
                    "commands.harvestfestival.building.place_failed", def.id().toString(), errorList));
            return 0;
        }

        String townShort = result.townId().map(uuid -> uuid.toString().substring(0, 8)).orElse("?");
        source.sendSuccess(() -> Component.translatable(
                "commands.harvestfestival.building.placed",
                def.id().toString(),
                origin.getX(), origin.getY(), origin.getZ(),
                rotation.getSerializedName(),
                townShort,
                result.placedBlocks(),
                result.foundationBlocks(),
                result.placedEntities()), true);
        return 1;
    }

    private static int queueBuildingWithRotation(
            CommandSourceStack source, Identifier rawId, BlockPos pos, String rawRotation) {
        Optional<Rotation> rotation = parseRotation(rawRotation);
        if (rotation.isEmpty()) {
            source.sendFailure(Component.translatable("commands.harvestfestival.building.invalid_rotation", rawRotation));
            return 0;
        }
        return queueBuilding(source, rawId, pos, rotation.get());
    }

    private static int queueBuilding(
            CommandSourceStack source, Identifier rawId, BlockPos explicitOrigin, Rotation rotation) {
        TownBuildingService service = TownBuildingService.get();
        Optional<BuildingDefinition> defOpt = service.getDefinition(rawId);
        if (defOpt.isEmpty()) {
            source.sendFailure(Component.translatable("commands.harvestfestival.building.unknown", rawId.toString()));
            return 0;
        }
        BuildingDefinition def = defOpt.get();
        BlockPos origin = explicitOrigin != null
                ? explicitOrigin
                : BlockPos.containing(source.getPosition()).offset(0, def.offsetY(), 0);

        TownBuildingService.PlacementResult result = service.queueConstruction(
                source.getLevel(), def.id(), origin, rotation);
        if (!result.success()) {
            String errorList = result.errors().stream()
                    .map(error -> Component.translatable(error.translationKey()).getString())
                    .collect(Collectors.joining(", "));
            source.sendFailure(Component.translatable(
                    "commands.harvestfestival.building.place_failed", def.id().toString(), errorList));
            return 0;
        }

        String townShort = result.townId().map(uuid -> uuid.toString().substring(0, 8)).orElse("?");
        source.sendSuccess(() -> Component.translatable(
                "commands.harvestfestival.building.queued",
                def.id().toString(),
                origin.getX(), origin.getY(), origin.getZ(),
                rotation.getSerializedName(),
                townShort), true);
        return 1;
    }

    private static int showStatus(CommandSourceStack source) {
        BlockPos pos = BlockPos.containing(source.getPosition());
        Optional<Town> townOpt = TownSavedData.get(source.getLevel()).findClosest(pos);
        if (townOpt.isEmpty()) {
            source.sendFailure(Component.translatable("commands.harvestfestival.building.no_town"));
            return 0;
        }
        Town town = townOpt.get();
        List<BuildingConstructionJob> queue = TownBuildingService.get().getConstructionQueue(source.getLevel(), town.id());
        if (queue.isEmpty()) {
            source.sendSuccess(() -> Component.translatable(
                    "commands.harvestfestival.building.status_empty", town.id().toString().substring(0, 8)), false);
            return 0;
        }
        source.sendSuccess(() -> Component.translatable(
                "commands.harvestfestival.building.status_header",
                town.id().toString().substring(0, 8),
                queue.size()), false);
        for (BuildingConstructionJob job : queue) {
            int pct = BuildingRegistry.INSTANCE.resolve(job.buildingId())
                    .map(job::progressPercent)
                    .orElse(0);
            source.sendSuccess(() -> Component.translatable(
                    "commands.harvestfestival.building.status_entry",
                    job.buildingId().toString(),
                    job.phase().getSerializedName(),
                    pct,
                    job.origin().getX(), job.origin().getY(), job.origin().getZ()), false);
        }
        return queue.size();
    }

    static Optional<Rotation> parseRotation(String raw) {
        if (raw == null) {
            return Optional.empty();
        }
        return switch (raw.trim().toLowerCase(Locale.ROOT)) {
            case "0", "none" -> Optional.of(Rotation.NONE);
            case "90", "clockwise_90", "cw90" -> Optional.of(Rotation.CLOCKWISE_90);
            case "180", "clockwise_180" -> Optional.of(Rotation.CLOCKWISE_180);
            case "270", "counterclockwise_90", "ccw90" -> Optional.of(Rotation.COUNTERCLOCKWISE_90);
            default -> Optional.empty();
        };
    }
}
