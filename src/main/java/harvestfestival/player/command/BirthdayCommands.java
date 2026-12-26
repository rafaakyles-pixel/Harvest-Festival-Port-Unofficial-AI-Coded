package harvestfestival.player.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import harvestfestival.calendar.BirthdayDate;
import harvestfestival.calendar.CalendarDate;
import harvestfestival.calendar.ClockRules;
import harvestfestival.calendar.Season;
import harvestfestival.calendar.command.CalendarCommands;
import harvestfestival.player.PlayerBirthday;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

public final class BirthdayCommands {
    private static final SimpleCommandExceptionType OUT_OF_RANGE = new SimpleCommandExceptionType(
            Component.translatable("commands.harvestfestival.calendar.out_of_range"));

    private BirthdayCommands() {}

    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(buildCommand());
    }

    static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> buildCommand() {
        var birthday = Commands.literal("birthday")
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS));
        addOperations(birthday, false);
        var player = Commands.argument("player", EntityArgument.player());
        addOperations(player, true);
        return Commands.literal("hf").then(birthday.then(player));
    }

    private static void addOperations(ArgumentBuilder<CommandSourceStack, ?> parent, boolean targeted) {
        for (String operation : new String[]{"get", "clear"}) {
            parent.then(Commands.literal(operation).executes(context -> execute(context, targeted, operation)));
        }
        parent.then(Commands.literal("set")
                .then(CalendarCommands.seasonArgument()
                        .then(Commands.argument("day", IntegerArgumentType.integer(1, CalendarDate.MAX_DAYS_PER_SEASON))
                                .executes(context -> execute(context, targeted, "set")))));
    }

    static BirthdayDate resolveSetBirthday(Season season, int rawDay, int daysPerSeason) throws CommandSyntaxException {
        if (rawDay < 1 || rawDay > daysPerSeason) {
            throw OUT_OF_RANGE.create();
        }
        return new BirthdayDate(season, CalendarDate.unscaleDay(rawDay, daysPerSeason));
    }

    static int displayDay(BirthdayDate date, int daysPerSeason) {
        return date.dayFor(daysPerSeason);
    }

    private static int execute(CommandContext<CommandSourceStack> context, boolean targeted, String operation)
            throws CommandSyntaxException {
        var player = targeted ? EntityArgument.getPlayer(context, "player") : context.getSource().getPlayerOrException();
        int daysPerSeason = ClockRules.INSTANCE.daysPerSeason();
        if (operation.equals("set")) {
            Season season = CalendarCommands.getSeason(context);
            PlayerBirthday.set(player, resolveSetBirthday(
                    season, IntegerArgumentType.getInteger(context, "day"), daysPerSeason));
        } else if (operation.equals("clear")) {
            PlayerBirthday.clear(player);
        }
        var date = PlayerBirthday.get(player);
        context.getSource().sendSuccess(() -> date.map(value -> Component.translatable(
                        "commands.harvestfestival.birthday.date", player.getDisplayName(), displayDay(value, daysPerSeason),
                        Component.translatable("harvestfestival.season." + value.season().serializedName())))
                .orElseGet(() -> Component.translatable("commands.harvestfestival.birthday.absent", player.getDisplayName())),
                !operation.equals("get"));
        return 1;
    }
}
