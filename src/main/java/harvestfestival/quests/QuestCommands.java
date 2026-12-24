package harvestfestival.quests;

import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import java.util.Comparator;
import java.util.List;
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

/** Administrative /hf quest commands to inspect, complete, revoke, or purge player quest progress. */
public final class QuestCommands {
    private QuestCommands() {}

    public static void register(RegisterCommandsEvent event) {
        var quest = Commands.literal("quest")
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS));
        addOperations(quest, false);
        var player = Commands.argument("player", EntityArgument.player());
        addOperations(player, true);
        quest.then(player);
        event.getDispatcher().register(Commands.literal("hf").then(quest));
    }

    private static void addOperations(ArgumentBuilder<CommandSourceStack, ?> parent, boolean targeted) {
        parent.then(Commands.literal("list")
                .executes(ctx -> listQuests(ctx, targeted)));
        parent.then(Commands.literal("complete")
                .then(Commands.argument("id", IdentifierArgument.id())
                        .suggests(QuestCommands::suggestQuests)
                        .executes(ctx -> completeQuest(ctx, targeted))));
        parent.then(Commands.literal("revoke")
                .then(Commands.argument("id", IdentifierArgument.id())
                        .suggests(QuestCommands::suggestQuests)
                        .executes(ctx -> revokeQuest(ctx, targeted))));
        parent.then(Commands.literal("purge")
                .executes(ctx -> purgeQuests(ctx, targeted)));
    }

    private static CompletableFuture<Suggestions> suggestQuests(
            CommandContext<CommandSourceStack> ctx, SuggestionsBuilder builder) {
        return SharedSuggestionProvider.suggestResource(QuestRegistry.INSTANCE.ids(), builder);
    }

    private static ServerPlayer resolveTarget(CommandContext<CommandSourceStack> ctx, boolean targeted)
            throws CommandSyntaxException {
        return targeted ? EntityArgument.getPlayer(ctx, "player")
                : ctx.getSource().getPlayerOrException();
    }

    private static int listQuests(CommandContext<CommandSourceStack> ctx, boolean targeted)
            throws CommandSyntaxException {
        ServerPlayer player = resolveTarget(ctx, targeted);
        QuestProgressData progress = PlayerQuests.get(player);
        List<Identifier> active = progress.active().stream()
                .sorted(Comparator.comparing(Identifier::toString))
                .toList();
        List<Identifier> completed = progress.completed().stream()
                .sorted(Comparator.comparing(Identifier::toString))
                .toList();

        ctx.getSource().sendSuccess(() -> Component.translatable(
                "commands.harvestfestival.quest.list.header",
                player.getDisplayName()), false);
        if (active.isEmpty()) {
            ctx.getSource().sendSuccess(() -> Component.translatable(
                    "commands.harvestfestival.quest.list.active_empty"), false);
        } else {
            String joined = active.stream().map(Identifier::toString).collect(Collectors.joining(", "));
            ctx.getSource().sendSuccess(() -> Component.translatable(
                    "commands.harvestfestival.quest.list.active", joined), false);
        }
        if (completed.isEmpty()) {
            ctx.getSource().sendSuccess(() -> Component.translatable(
                    "commands.harvestfestival.quest.list.completed_empty"), false);
        } else {
            String joined = completed.stream().map(Identifier::toString).collect(Collectors.joining(", "));
            ctx.getSource().sendSuccess(() -> Component.translatable(
                    "commands.harvestfestival.quest.list.completed", joined), false);
        }
        return 1;
    }

    private static int completeQuest(CommandContext<CommandSourceStack> ctx, boolean targeted)
            throws CommandSyntaxException {
        ServerPlayer player = resolveTarget(ctx, targeted);
        Identifier questId = IdentifierArgument.getId(ctx, "id");
        if (QuestRegistry.INSTANCE.get(questId).isEmpty()) {
            ctx.getSource().sendFailure(Component.translatable(
                    "commands.harvestfestival.quest.unknown", questId.toString()));
            return 0;
        }
        PlayerQuests.complete(player, questId);
        QuestActions.revokeBlockedActiveQuests(player, questId);
        ctx.getSource().sendSuccess(() -> Component.translatable(
                "commands.harvestfestival.quest.complete",
                questId.toString(),
                player.getDisplayName()), true);
        return 1;
    }

    private static int revokeQuest(CommandContext<CommandSourceStack> ctx, boolean targeted)
            throws CommandSyntaxException {
        ServerPlayer player = resolveTarget(ctx, targeted);
        Identifier questId = IdentifierArgument.getId(ctx, "id");
        QuestProgressData progress = PlayerQuests.get(player);
        boolean known = QuestRegistry.INSTANCE.get(questId).isPresent()
                || progress.isActive(questId)
                || progress.isCompleted(questId);
        if (!known) {
            ctx.getSource().sendFailure(Component.translatable(
                    "commands.harvestfestival.quest.unknown", questId.toString()));
            return 0;
        }
        PlayerQuests.revoke(player, questId);
        ctx.getSource().sendSuccess(() -> Component.translatable(
                "commands.harvestfestival.quest.revoke",
                questId.toString(),
                player.getDisplayName()), true);
        return 1;
    }

    private static int purgeQuests(CommandContext<CommandSourceStack> ctx, boolean targeted)
            throws CommandSyntaxException {
        ServerPlayer player = resolveTarget(ctx, targeted);
        PlayerQuests.purge(player);
        ctx.getSource().sendSuccess(() -> Component.translatable(
                "commands.harvestfestival.quest.purge",
                player.getDisplayName()), true);
        return 1;
    }
}
