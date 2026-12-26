package harvestfestival.calendar.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import harvestfestival.calendar.BirthdayDate;
import harvestfestival.calendar.CalendarDate;
import harvestfestival.calendar.ClockRules;
import harvestfestival.calendar.NpcBirthdays;
import harvestfestival.calendar.Season;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.IdentifierArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

public final class NpcBirthdayCommands {
    private static final SimpleCommandExceptionType OUT_OF_RANGE = new SimpleCommandExceptionType(
            Component.translatable("commands.harvestfestival.calendar.out_of_range"));

    private NpcBirthdayCommands() {}

    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("hf").then(Commands.literal("npcBirthday")
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.argument("id", IdentifierArgument.id())
                        .then(Commands.literal("get").executes(context -> execute(context, false)))
                        .then(Commands.literal("test")
                                .then(CalendarCommands.seasonArgument()
                                        .then(Commands.argument("day", IntegerArgumentType.integer(1, CalendarDate.MAX_DAYS_PER_SEASON))
                                                .executes(context -> execute(context, true))))))));
    }

    static boolean testBirthday(NpcBirthdays registry, Identifier id, Season season, int rawDay, int daysPerSeason)
            throws CommandSyntaxException {
        if (rawDay < 1 || rawDay > daysPerSeason) {
            throw OUT_OF_RANGE.create();
        }
        return registry.isBirthday(id, CalendarDate.of(rawDay, season, 1, daysPerSeason));
    }

    static int displayDay(BirthdayDate date, int daysPerSeason) {
        return date.dayFor(daysPerSeason);
    }

    private static int execute(CommandContext<CommandSourceStack> context, boolean test) throws CommandSyntaxException {
        Identifier id = IdentifierArgument.getId(context, "id");
        int daysPerSeason = ClockRules.INSTANCE.daysPerSeason();
        if (test) {
            Season season = CalendarCommands.getSeason(context);
            boolean matches = testBirthday(NpcBirthdays.INSTANCE, id, season,
                    IntegerArgumentType.getInteger(context, "day"), daysPerSeason);
            context.getSource().sendSuccess(() -> testResult(id, matches), false);
            return matches ? 1 : 0;
        }
        var date = NpcBirthdays.INSTANCE.get(id);
        context.getSource().sendSuccess(() -> date.map(value -> Component.translatable(
                        "commands.harvestfestival.birthday.date", id.toString(), displayDay(value, daysPerSeason),
                        Component.translatable("harvestfestival.season." + value.season().serializedName())))
                .orElseGet(() -> Component.translatable("commands.harvestfestival.birthday.absent", id.toString())), false);
        return date.isPresent() ? 1 : 0;
    }

    static Component testResult(Identifier id, boolean matches) {
        // Boolean translation arguments become numeric NBT tags on the network.
        return Component.translatable("commands.harvestfestival.birthday.test", id.toString(), Boolean.toString(matches));
    }
}
