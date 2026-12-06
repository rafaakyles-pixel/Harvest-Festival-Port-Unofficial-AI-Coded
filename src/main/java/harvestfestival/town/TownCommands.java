package harvestfestival.town;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Administrative /hf town commands for creating towns and managing named location anchors. */
public final class TownCommands {
    private static final List<String> HORIZONTAL_FACINGS = List.of("north", "south", "east", "west");

    private TownCommands() {}

    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("hf")
                .then(Commands.literal("town")
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.literal("create")
                                .executes(ctx -> createTown(ctx.getSource(), BlockPos.containing(ctx.getSource().getPosition())))
                                .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                        .executes(ctx -> createTown(ctx.getSource(), BlockPosArgument.getBlockPos(ctx, "pos")))))
                        .then(Commands.literal("info")
                                .executes(ctx -> townInfo(ctx.getSource())))
                        .then(Commands.literal("list")
                                .executes(ctx -> listTowns(ctx.getSource())))
                        .then(Commands.literal("anchor")
                                .then(Commands.literal("set")
                                        .then(Commands.argument("location", StringArgumentType.word())
                                                .executes(ctx -> setAnchor(
                                                        ctx.getSource(),
                                                        StringArgumentType.getString(ctx, "location"),
                                                        BlockPos.containing(ctx.getSource().getPosition()),
                                                        Direction.fromYRot(ctx.getSource().getRotation().y)))
                                                .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                                        .executes(ctx -> setAnchor(
                                                                ctx.getSource(),
                                                                StringArgumentType.getString(ctx, "location"),
                                                                BlockPosArgument.getBlockPos(ctx, "pos"),
                                                                Direction.fromYRot(ctx.getSource().getRotation().y)))
                                                        .then(Commands.argument("facing", StringArgumentType.word())
                                                                .suggests(TownCommands::suggestFacings)
                                                                .executes(ctx -> setAnchorWithFacing(
                                                                        ctx.getSource(),
                                                                        StringArgumentType.getString(ctx, "location"),
                                                                        BlockPosArgument.getBlockPos(ctx, "pos"),
                                                                        StringArgumentType.getString(ctx, "facing")))))))
                                .then(Commands.literal("remove")
                                        .then(Commands.argument("location", StringArgumentType.word())
                                                .suggests(TownCommands::suggestClosestTownAnchors)
                                                .executes(ctx -> removeAnchor(
                                                        ctx.getSource(),
                                                        StringArgumentType.getString(ctx, "location")))))
                                .then(Commands.literal("list")
                                        .executes(ctx -> listAnchors(ctx.getSource()))))));
    }

    private static CompletableFuture<Suggestions> suggestFacings(
            CommandContext<CommandSourceStack> ctx, SuggestionsBuilder builder) {
        return SharedSuggestionProvider.suggest(HORIZONTAL_FACINGS, builder);
    }

    private static CompletableFuture<Suggestions> suggestClosestTownAnchors(
            CommandContext<CommandSourceStack> ctx, SuggestionsBuilder builder) {
        CommandSourceStack source = ctx.getSource();
        Optional<Town> closest = TownSavedData.get(source.getLevel())
                .findClosest(BlockPos.containing(source.getPosition()));
        if (closest.isEmpty()) {
            return Suggestions.empty();
        }
        return SharedSuggestionProvider.suggest(closest.get().anchors().keySet(), builder);
    }

    private static String shortId(Town town) {
        return town.id().toString().substring(0, 8);
    }

    private static int createTown(CommandSourceStack source, BlockPos pos) {
        TownSavedData data = TownSavedData.get(source.getLevel());
        Optional<Town> existing = data.findClosest(pos);
        if (existing.isPresent()) {
            Town town = existing.get();
            BlockPos c = town.center();
            source.sendFailure(Component.translatable(
                    "commands.harvestfestival.town.already_exists",
                    shortId(town), c.getX(), c.getY(), c.getZ()));
            return 0;
        }
        Town created = data.createTown(pos);
        BlockPos c = created.center();
        source.sendSuccess(() -> Component.translatable(
                "commands.harvestfestival.town.created",
                shortId(created), c.getX(), c.getY(), c.getZ()), true);
        return 1;
    }

    private static int townInfo(CommandSourceStack source) {
        BlockPos origin = BlockPos.containing(source.getPosition());
        Optional<Town> closest = TownSavedData.get(source.getLevel()).findClosest(origin);
        if (closest.isEmpty()) {
            source.sendFailure(Component.translatable("commands.harvestfestival.town.not_found"));
            return 0;
        }
        Town town = closest.get();
        BlockPos c = town.center();
        source.sendSuccess(() -> Component.translatable(
                "commands.harvestfestival.town.info",
                shortId(town), c.getX(), c.getY(), c.getZ(), (int) town.range(), town.anchors().size()), false);
        return 1;
    }

    private static int listTowns(CommandSourceStack source) {
        var all = TownSavedData.get(source.getLevel()).all();
        if (all.isEmpty()) {
            source.sendSuccess(() -> Component.translatable("commands.harvestfestival.town.list_empty"), false);
            return 1;
        }
        source.sendSuccess(() -> Component.translatable("commands.harvestfestival.town.list_header", all.size()), false);
        for (Town town : all) {
            BlockPos c = town.center();
            source.sendSuccess(() -> Component.translatable(
                    "commands.harvestfestival.town.list_entry",
                    shortId(town), c.getX(), c.getY(), c.getZ(), town.anchors().size()), false);
        }
        return all.size();
    }

    private static int setAnchorWithFacing(CommandSourceStack source, String rawLocation, BlockPos pos, String rawFacing) {
        Optional<Direction> facing = parseHorizontalFacing(rawFacing);
        if (facing.isEmpty()) {
            source.sendFailure(Component.translatable("commands.harvestfestival.town.invalid_facing", rawFacing));
            return 0;
        }
        return setAnchor(source, rawLocation, pos, facing.get());
    }

    private static int setAnchor(CommandSourceStack source, String rawLocation, BlockPos pos, Direction facing) {
        String normalized;
        try {
            normalized = Town.normalizeLocation(rawLocation);
        } catch (IllegalArgumentException ex) {
            source.sendFailure(Component.translatable("commands.harvestfestival.town.invalid_location", rawLocation));
            return 0;
        }
        TownSavedData data = TownSavedData.get(source.getLevel());
        Optional<Town> closest = data.findClosest(pos);
        if (closest.isEmpty()) {
            source.sendFailure(Component.translatable("commands.harvestfestival.town.not_found"));
            return 0;
        }
        Town town = closest.get();
        Direction horizontal = TownAnchor.normalizeFacing(facing);
        data.setAnchor(town.id(), normalized, pos, horizontal);
        source.sendSuccess(() -> Component.translatable(
                "commands.harvestfestival.town.anchor_set",
                normalized, shortId(town), pos.getX(), pos.getY(), pos.getZ(), horizontal.getName()), true);
        return 1;
    }

    private static int removeAnchor(CommandSourceStack source, String rawLocation) {
        String normalized;
        try {
            normalized = Town.normalizeLocation(rawLocation);
        } catch (IllegalArgumentException ex) {
            source.sendFailure(Component.translatable("commands.harvestfestival.town.invalid_location", rawLocation));
            return 0;
        }
        BlockPos origin = BlockPos.containing(source.getPosition());
        TownSavedData data = TownSavedData.get(source.getLevel());
        Optional<Town> closest = data.findClosest(origin);
        if (closest.isEmpty()) {
            source.sendFailure(Component.translatable("commands.harvestfestival.town.not_found"));
            return 0;
        }
        Town town = closest.get();
        if (!data.removeAnchor(town.id(), normalized)) {
            source.sendFailure(Component.translatable(
                    "commands.harvestfestival.town.anchor_not_found", normalized, shortId(town)));
            return 0;
        }
        source.sendSuccess(() -> Component.translatable(
                "commands.harvestfestival.town.anchor_removed", normalized, shortId(town)), true);
        return 1;
    }

    private static int listAnchors(CommandSourceStack source) {
        BlockPos origin = BlockPos.containing(source.getPosition());
        Optional<Town> closest = TownSavedData.get(source.getLevel()).findClosest(origin);
        if (closest.isEmpty()) {
            source.sendFailure(Component.translatable("commands.harvestfestival.town.not_found"));
            return 0;
        }
        Town town = closest.get();
        if (town.anchors().isEmpty()) {
            source.sendSuccess(() -> Component.translatable(
                    "commands.harvestfestival.town.anchor_list_empty", shortId(town)), false);
            return 1;
        }
        source.sendSuccess(() -> Component.translatable(
                "commands.harvestfestival.town.anchor_list_header", shortId(town), town.anchors().size()), false);
        for (var entry : town.anchors().entrySet()) {
            BlockPos p = entry.getValue().pos();
            source.sendSuccess(() -> Component.translatable(
                    "commands.harvestfestival.town.anchor_list_entry",
                    entry.getKey(), p.getX(), p.getY(), p.getZ(), entry.getValue().facing().getName()), false);
        }
        return town.anchors().size();
    }

    static Optional<Direction> parseHorizontalFacing(String raw) {
        if (raw == null) {
            return Optional.empty();
        }
        return switch (raw.trim().toLowerCase(Locale.ROOT)) {
            case "north" -> Optional.of(Direction.NORTH);
            case "south" -> Optional.of(Direction.SOUTH);
            case "east" -> Optional.of(Direction.EAST);
            case "west" -> Optional.of(Direction.WEST);
            default -> Optional.empty();
        };
    }
}
