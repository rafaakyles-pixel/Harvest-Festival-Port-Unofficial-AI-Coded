package harvestfestival.mining.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import harvestfestival.mining.MineTeleporter;
import harvestfestival.town.TownSavedData;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Administrative /hf mine [player] &lt;mineId&gt; command (OP level 2). */
public final class MineCommands {
    private MineCommands() {}

    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("hf")
                .then(Commands.literal("mine")
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.argument("mineId", IntegerArgumentType.integer(0, TownSavedData.MAX_MINE_ID - 1))
                                .executes(ctx -> teleportSelf(
                                        ctx.getSource(),
                                        IntegerArgumentType.getInteger(ctx, "mineId"))))
                        .then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.argument("mineId", IntegerArgumentType.integer(0, TownSavedData.MAX_MINE_ID - 1))
                                        .executes(ctx -> teleportTarget(
                                                ctx.getSource(),
                                                EntityArgument.getPlayer(ctx, "player"),
                                                IntegerArgumentType.getInteger(ctx, "mineId")))))));
    }

    private static int teleportSelf(CommandSourceStack source, int mineId) {
        ServerPlayer player = source.getPlayer();
        if (player == null) {
            return 0;
        }
        return teleportTarget(source, player, mineId);
    }

    private static int teleportTarget(CommandSourceStack source, ServerPlayer target, int mineId) {
        if (!MineTeleporter.teleportToMine(target, mineId)) {
            source.sendFailure(Component.translatable("commands.harvestfestival.mine.dimension_missing"));
            return 0;
        }
        source.sendSuccess(
                () -> Component.translatable("commands.harvestfestival.mine.teleported", target.getDisplayName(), mineId),
                true);
        return 1;
    }
}
