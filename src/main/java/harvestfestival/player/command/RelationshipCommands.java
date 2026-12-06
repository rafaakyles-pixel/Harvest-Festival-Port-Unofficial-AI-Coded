package harvestfestival.player.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import harvestfestival.npcs.NpcRegistry;
import harvestfestival.player.PlayerRelationships;
import harvestfestival.player.RelationshipData;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.IdentifierArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Administrative /hf relationship commands to query or modify player-NPC affinity. */
public final class RelationshipCommands {
    private RelationshipCommands() {}

    public static void register(RegisterCommandsEvent event) {
        var relationship = Commands.literal("relationship")
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS));
        addOperations(relationship, false);
        var player = Commands.argument("player", EntityArgument.player());
        addOperations(player, true);
        relationship.then(player);
        event.getDispatcher().register(Commands.literal("hf").then(relationship));
    }

    private static void addOperations(ArgumentBuilder<CommandSourceStack, ?> parent, boolean targeted) {
        parent.then(Commands.literal("get")
                .then(Commands.literal("all")
                        .executes(ctx -> getAll(ctx, targeted)))
                .then(Commands.argument("npc", IdentifierArgument.id())
                        .suggests(RelationshipCommands::suggestNpcs)
                        .executes(ctx -> getOne(ctx, targeted))));

        parent.then(Commands.literal("set")
                .then(Commands.literal("all")
                        .then(Commands.argument("value", IntegerArgumentType.integer(0, RelationshipData.MAX_POINTS))
                                .executes(ctx -> setAll(ctx, targeted))))
                .then(Commands.argument("npc", IdentifierArgument.id())
                        .suggests(RelationshipCommands::suggestNpcs)
                        .then(Commands.argument("value", IntegerArgumentType.integer(0, RelationshipData.MAX_POINTS))
                                .executes(ctx -> setOne(ctx, targeted)))));

        parent.then(Commands.literal("add")
                .then(Commands.literal("all")
                        .then(Commands.argument("delta", IntegerArgumentType.integer())
                                .executes(ctx -> addAll(ctx, targeted))))
                .then(Commands.argument("npc", IdentifierArgument.id())
                        .suggests(RelationshipCommands::suggestNpcs)
                        .then(Commands.argument("delta", IntegerArgumentType.integer())
                                .executes(ctx -> addOne(ctx, targeted)))));

        parent.then(Commands.literal("clear")
                .executes(ctx -> clearAll(ctx, targeted))
                .then(Commands.argument("npc", IdentifierArgument.id())
                        .suggests(RelationshipCommands::suggestNpcs)
                        .executes(ctx -> clearOne(ctx, targeted))));
    }

    private static CompletableFuture<Suggestions> suggestNpcs(
            CommandContext<CommandSourceStack> ctx, SuggestionsBuilder builder) {
        return SharedSuggestionProvider.suggestResource(NpcRegistry.INSTANCE.ids(), builder);
    }

    private static ServerPlayer resolveTarget(CommandContext<CommandSourceStack> ctx, boolean targeted)
            throws CommandSyntaxException {
        return targeted ? EntityArgument.getPlayer(ctx, "player")
                : ctx.getSource().getPlayerOrException();
    }

    private static boolean validateNpc(CommandSourceStack source, Identifier npcId) {
        if (NpcRegistry.INSTANCE.get(npcId).isEmpty()) {
            source.sendFailure(Component.translatable("commands.harvestfestival.npc.unknown", npcId.toString()));
            return false;
        }
        return true;
    }

    private static int getOne(CommandContext<CommandSourceStack> ctx, boolean targeted)
            throws CommandSyntaxException {
        ServerPlayer player = resolveTarget(ctx, targeted);
        Identifier npcId = IdentifierArgument.getId(ctx, "npc");
        if (!validateNpc(ctx.getSource(), npcId)) {
            return 0;
        }
        int points = PlayerRelationships.getPoints(player, npcId);
        int hearts = RelationshipData.heartsFor(points);
        ctx.getSource().sendSuccess(() -> Component.translatable(
                "commands.harvestfestival.relationship.get",
                player.getDisplayName(),
                npcId.toString(),
                points,
                hearts,
                RelationshipData.MAX_HEARTS), false);
        return 1;
    }

    private static int getAll(CommandContext<CommandSourceStack> ctx, boolean targeted)
            throws CommandSyntaxException {
        ServerPlayer player = resolveTarget(ctx, targeted);
        List<Identifier> npcIds = NpcRegistry.INSTANCE.ids().stream()
                .sorted(Comparator.comparing(Identifier::toString))
                .toList();
        RelationshipData data = PlayerRelationships.get(player);
        ctx.getSource().sendSuccess(() -> Component.translatable(
                "commands.harvestfestival.relationship.get_all_header",
                player.getDisplayName()), false);
        for (Identifier npcId : npcIds) {
            int points = data.points(npcId);
            int hearts = RelationshipData.heartsFor(points);
            ctx.getSource().sendSuccess(() -> Component.translatable(
                    "commands.harvestfestival.relationship.get_all_entry",
                    npcId.toString(),
                    points,
                    hearts,
                    RelationshipData.MAX_HEARTS), false);
        }
        return 1;
    }

    private static int setOne(CommandContext<CommandSourceStack> ctx, boolean targeted)
            throws CommandSyntaxException {
        ServerPlayer player = resolveTarget(ctx, targeted);
        Identifier npcId = IdentifierArgument.getId(ctx, "npc");
        if (!validateNpc(ctx.getSource(), npcId)) {
            return 0;
        }
        int value = IntegerArgumentType.getInteger(ctx, "value");
        PlayerRelationships.setPoints(player, npcId, value);
        int points = PlayerRelationships.getPoints(player, npcId);
        int hearts = RelationshipData.heartsFor(points);
        ctx.getSource().sendSuccess(() -> Component.translatable(
                "commands.harvestfestival.relationship.set",
                player.getDisplayName(),
                npcId.toString(),
                points,
                hearts,
                RelationshipData.MAX_HEARTS), true);
        return 1;
    }

    private static int setAll(CommandContext<CommandSourceStack> ctx, boolean targeted)
            throws CommandSyntaxException {
        ServerPlayer player = resolveTarget(ctx, targeted);
        int value = IntegerArgumentType.getInteger(ctx, "value");
        for (Identifier npcId : NpcRegistry.INSTANCE.ids()) {
            PlayerRelationships.setPoints(player, npcId, value);
        }
        int clamped = RelationshipData.clampPoints(value);
        int hearts = RelationshipData.heartsFor(clamped);
        ctx.getSource().sendSuccess(() -> Component.translatable(
                "commands.harvestfestival.relationship.set_all",
                player.getDisplayName(),
                clamped,
                hearts,
                RelationshipData.MAX_HEARTS), true);
        return 1;
    }

    private static int addOne(CommandContext<CommandSourceStack> ctx, boolean targeted)
            throws CommandSyntaxException {
        ServerPlayer player = resolveTarget(ctx, targeted);
        Identifier npcId = IdentifierArgument.getId(ctx, "npc");
        if (!validateNpc(ctx.getSource(), npcId)) {
            return 0;
        }
        int delta = IntegerArgumentType.getInteger(ctx, "delta");
        PlayerRelationships.addPoints(player, npcId, delta);
        int points = PlayerRelationships.getPoints(player, npcId);
        int hearts = RelationshipData.heartsFor(points);
        ctx.getSource().sendSuccess(() -> Component.translatable(
                "commands.harvestfestival.relationship.add",
                player.getDisplayName(),
                npcId.toString(),
                points,
                hearts,
                RelationshipData.MAX_HEARTS), true);
        return 1;
    }

    private static int addAll(CommandContext<CommandSourceStack> ctx, boolean targeted)
            throws CommandSyntaxException {
        ServerPlayer player = resolveTarget(ctx, targeted);
        int delta = IntegerArgumentType.getInteger(ctx, "delta");
        for (Identifier npcId : NpcRegistry.INSTANCE.ids()) {
            PlayerRelationships.addPoints(player, npcId, delta);
        }
        ctx.getSource().sendSuccess(() -> Component.translatable(
                "commands.harvestfestival.relationship.add_all",
                player.getDisplayName(),
                delta), true);
        return 1;
    }

    private static int clearOne(CommandContext<CommandSourceStack> ctx, boolean targeted)
            throws CommandSyntaxException {
        ServerPlayer player = resolveTarget(ctx, targeted);
        Identifier npcId = IdentifierArgument.getId(ctx, "npc");
        if (!validateNpc(ctx.getSource(), npcId)) {
            return 0;
        }
        PlayerRelationships.clearPoints(player, npcId);
        ctx.getSource().sendSuccess(() -> Component.translatable(
                "commands.harvestfestival.relationship.clear",
                player.getDisplayName(),
                npcId.toString()), true);
        return 1;
    }

    private static int clearAll(CommandContext<CommandSourceStack> ctx, boolean targeted)
            throws CommandSyntaxException {
        ServerPlayer player = resolveTarget(ctx, targeted);
        PlayerRelationships.clearAllPoints(player);
        ctx.getSource().sendSuccess(() -> Component.translatable(
                "commands.harvestfestival.relationship.clear_all",
                player.getDisplayName()), true);
        return 1;
    }
}
