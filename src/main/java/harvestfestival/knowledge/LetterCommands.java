package harvestfestival.knowledge;

import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import harvestfestival.town.Town;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.IdentifierArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Administrative /hf letter [player] send &lt;id&gt; | list | clear commands (OP level 2). */
public final class LetterCommands {
    private LetterCommands() {}

    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(buildCommand());
    }

    public static LiteralArgumentBuilder<CommandSourceStack> buildCommand() {
        var letter = Commands.literal("letter")
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS));
        addOperations(letter, false);
        var player = Commands.argument("player", EntityArgument.player());
        addOperations(player, true);
        letter.then(player);
        return Commands.literal("hf").then(letter);
    }

    private static void addOperations(ArgumentBuilder<CommandSourceStack, ?> parent, boolean targeted) {
        parent.then(Commands.literal("send")
                .then(Commands.argument("id", IdentifierArgument.id())
                        .suggests(LetterCommands::suggestLetters)
                        .executes(ctx -> sendLetter(ctx, targeted))));
        parent.then(Commands.literal("list")
                .executes(ctx -> listLetters(ctx, targeted)));
        parent.then(Commands.literal("clear")
                .executes(ctx -> clearLetters(ctx, targeted)));
    }

    private static CompletableFuture<Suggestions> suggestLetters(
            CommandContext<CommandSourceStack> ctx, SuggestionsBuilder builder) {
        return SharedSuggestionProvider.suggestResource(LetterRegistry.INSTANCE.ids(), builder);
    }

    private static ServerPlayer resolveTarget(CommandContext<CommandSourceStack> ctx, boolean targeted)
            throws CommandSyntaxException {
        return targeted ? EntityArgument.getPlayer(ctx, "player")
                : ctx.getSource().getPlayerOrException();
    }

    private static int sendLetter(CommandContext<CommandSourceStack> ctx, boolean targeted)
            throws CommandSyntaxException {
        ServerPlayer target = resolveTarget(ctx, targeted);
        Identifier letterId = IdentifierArgument.getId(ctx, "id");
        LetterService.SendResult result = LetterService.sendLetter(target, letterId);
        return switch (result) {
            case SENT_PLAYER -> {
                ctx.getSource().sendSuccess(() -> Component.translatable(
                        "commands.harvestfestival.letter.sent_player",
                        letterId.toString(),
                        target.getDisplayName()), true);
                yield 1;
            }
            case SENT_TOWN -> {
                ctx.getSource().sendSuccess(() -> Component.translatable(
                        "commands.harvestfestival.letter.sent_town",
                        letterId.toString(),
                        target.getDisplayName()), true);
                yield 1;
            }
            case UNKNOWN_LETTER -> {
                ctx.getSource().sendFailure(Component.translatable(
                        "commands.harvestfestival.letter.unknown",
                        letterId.toString()));
                yield 0;
            }
            case NO_TOWN_IN_RANGE -> {
                ctx.getSource().sendFailure(Component.translatable(
                        "commands.harvestfestival.letter.no_town",
                        letterId.toString(),
                        target.getDisplayName()));
                yield 0;
            }
        };
    }

    private static int listLetters(CommandContext<CommandSourceStack> ctx, boolean targeted)
            throws CommandSyntaxException {
        ServerPlayer target = resolveTarget(ctx, targeted);
        List<Identifier> personal = PlayerLetters.get(target).letters().keySet().stream()
                .sorted(Comparator.comparing(Identifier::toString))
                .toList();
        Optional<Town> town = LetterService.closestTown(target);
        List<Identifier> townLetters = LetterService.listTownLetters(target).stream()
                .sorted(Comparator.comparing(Identifier::toString))
                .toList();

        ctx.getSource().sendSuccess(() -> Component.translatable(
                "commands.harvestfestival.letter.list.header",
                target.getDisplayName()), false);
        if (personal.isEmpty()) {
            ctx.getSource().sendSuccess(() -> Component.translatable(
                    "commands.harvestfestival.letter.list.personal_empty"), false);
        } else {
            String joined = personal.stream().map(Identifier::toString).collect(Collectors.joining(", "));
            ctx.getSource().sendSuccess(() -> Component.translatable(
                    "commands.harvestfestival.letter.list.personal", joined), false);
        }
        if (town.isEmpty()) {
            ctx.getSource().sendSuccess(() -> Component.translatable(
                    "commands.harvestfestival.letter.list.no_town"), false);
        } else if (townLetters.isEmpty()) {
            ctx.getSource().sendSuccess(() -> Component.translatable(
                    "commands.harvestfestival.letter.list.town_empty"), false);
        } else {
            String joined = townLetters.stream().map(Identifier::toString).collect(Collectors.joining(", "));
            ctx.getSource().sendSuccess(() -> Component.translatable(
                    "commands.harvestfestival.letter.list.town", joined), false);
        }
        return 1;
    }

    private static int clearLetters(CommandContext<CommandSourceStack> ctx, boolean targeted)
            throws CommandSyntaxException {
        ServerPlayer target = resolveTarget(ctx, targeted);
        LetterService.ClearResult result = LetterService.clearLetters(target);
        if (result.personalCleared() == 0 && result.townCleared() == 0) {
            ctx.getSource().sendSuccess(() -> Component.translatable(
                    "commands.harvestfestival.letter.cleared_empty",
                    target.getDisplayName()), false);
        } else {
            ctx.getSource().sendSuccess(() -> Component.translatable(
                    "commands.harvestfestival.letter.cleared",
                    result.personalCleared(),
                    result.townCleared(),
                    target.getDisplayName()), true);
        }
        return 1;
    }
}
