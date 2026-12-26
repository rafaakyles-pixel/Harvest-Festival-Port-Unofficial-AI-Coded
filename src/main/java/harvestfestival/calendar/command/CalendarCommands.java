package harvestfestival.calendar.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import harvestfestival.calendar.CalendarDate;
import harvestfestival.calendar.EditHudPayload;
import harvestfestival.calendar.HudEditTarget;
import harvestfestival.calendar.Season;
import harvestfestival.calendar.WorldCalendar;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.network.PacketDistributor;

public final class CalendarCommands {
    private static final SimpleCommandExceptionType INVALID_SEASON = new SimpleCommandExceptionType(
            Component.translatable("commands.harvestfestival.calendar.invalid_season"));
    private static final SimpleCommandExceptionType OUT_OF_RANGE = new SimpleCommandExceptionType(
            Component.translatable("commands.harvestfestival.calendar.out_of_range"));
    private static final SimpleCommandExceptionType INVALID_TIME = new SimpleCommandExceptionType(
            Component.translatable("commands.harvestfestival.time.invalid"));
    private static final List<String> TIME_SUGGESTIONS = List.of(
            "day", "noon", "night", "midnight", "06:00", "09:00", "12:00", "18:00", "00:00");

    private CalendarCommands() {}

    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(buildCommand());
    }

    static LiteralArgumentBuilder<CommandSourceStack> buildCommand() {
        return Commands.literal("hf")
                .then(Commands.literal("calendar")
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .executes(context -> report(context.getSource(), false))
                        .then(Commands.literal("day")
                                .then(Commands.argument("day", IntegerArgumentType.integer())
                                        .executes(context -> {
                                            var source = context.getSource();
                                            var current = WorldCalendar.get(source.getServer());
                                            return set(source, resolveUpdatedDate(
                                                    current,
                                                    current.season(),
                                                    IntegerArgumentType.getInteger(context, "day"),
                                                    current.year()));
                                        })))
                        .then(Commands.literal("season")
                                .then(seasonArgument()
                                        .executes(context -> {
                                            var source = context.getSource();
                                            var current = WorldCalendar.get(source.getServer());
                                            return set(source, resolveUpdatedDate(
                                                    current,
                                                    getSeason(context),
                                                    current.day(),
                                                    current.year()));
                                        })))
                        .then(Commands.literal("year")
                                .then(Commands.argument("year", IntegerArgumentType.integer())
                                        .executes(context -> {
                                            var source = context.getSource();
                                            var current = WorldCalendar.get(source.getServer());
                                            return set(source, resolveUpdatedDate(
                                                    current,
                                                    current.season(),
                                                    current.day(),
                                                    IntegerArgumentType.getInteger(context, "year")));
                                        })))
                        .then(Commands.literal("set")
                                .then(seasonArgument()
                                        .then(Commands.argument("day", IntegerArgumentType.integer())
                                                .executes(context -> {
                                                    var source = context.getSource();
                                                    var current = WorldCalendar.get(source.getServer());
                                                    return set(source, resolveUpdatedDate(
                                                            current,
                                                            getSeason(context),
                                                            IntegerArgumentType.getInteger(context, "day"),
                                                            current.year()));
                                                })
                                                .then(Commands.argument("year", IntegerArgumentType.integer())
                                                        .executes(context -> {
                                                            var source = context.getSource();
                                                            var current = WorldCalendar.get(source.getServer());
                                                            return set(source, resolveUpdatedDate(
                                                                    current,
                                                                    getSeason(context),
                                                                    IntegerArgumentType.getInteger(context, "day"),
                                                                    IntegerArgumentType.getInteger(context, "year")));
                                                        }))))))
                .then(Commands.literal("time")
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .executes(context -> reportTime(context.getSource(), false))
                        .then(Commands.literal("set")
                                .then(Commands.argument("value", StringArgumentType.greedyString())
                                        .suggests((context, builder) ->
                                                SharedSuggestionProvider.suggest(TIME_SUGGESTIONS, builder))
                                        .executes(context -> setTime(
                                                context.getSource(),
                                                parseTimeOfDay(StringArgumentType.getString(context, "value"))))))
                        .then(Commands.literal("add")
                                .then(Commands.argument("ticks", IntegerArgumentType.integer())
                                        .executes(context -> addTime(
                                                context.getSource(),
                                                IntegerArgumentType.getInteger(context, "ticks"))))))
                .then(Commands.literal("newDay")
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .executes(context -> {
                            try {
                                WorldCalendar.prepareNextDay(context.getSource().getServer());
                            } catch (ArithmeticException exception) {
                                throw OUT_OF_RANGE.create();
                            }
                            context.getSource().sendSuccess(
                                    () -> Component.translatable("commands.harvestfestival.calendar.next_day"), true);
                            return 1;
                        }))
                .then(Commands.literal("edit")
                        .then(Commands.literal("date")
                                .executes(context -> openHudEditor(context.getSource(), HudEditTarget.DATE)))
                        .then(Commands.literal("gold")
                                .executes(context -> openHudEditor(context.getSource(), HudEditTarget.GOLD))));
    }

    private static int openHudEditor(CommandSourceStack source, HudEditTarget target) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        PacketDistributor.sendToPlayer(player, new EditHudPayload(target));
        return 1;
    }

    static CalendarDate resolveUpdatedDate(CalendarDate current, Season season, int rawDay, long rawYear) {
        int daysPerSeason = current.daysPerSeason();
        int day = Math.clamp(rawDay, 1, daysPerSeason);
        long year = Math.max(1L, rawYear);
        return CalendarDate.of(day, season, year, daysPerSeason);
    }

    public static RequiredArgumentBuilder<CommandSourceStack, String> seasonArgument() {
        return Commands.argument("season", StringArgumentType.word())
                .suggests((context, builder) -> SharedSuggestionProvider.suggest(
                        Arrays.stream(Season.values()).map(Season::getSerializedName), builder));
    }

    public static Season getSeason(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        return parseSeason(StringArgumentType.getString(context, "season"));
    }

    static Season parseSeason(String raw) throws CommandSyntaxException {
        try {
            return Season.valueOf(raw.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw INVALID_SEASON.create();
        }
    }

    static long parseTimeOfDay(String raw) throws CommandSyntaxException {
        if (raw == null) {
            throw INVALID_TIME.create();
        }
        String trimmed = raw.trim().toLowerCase(Locale.ROOT);
        switch (trimmed) {
            case "day" -> {
                return 9000L;
            }
            case "noon" -> {
                return 12000L;
            }
            case "night", "midnight" -> {
                return 0L;
            }
            default -> {}
        }
        int colon = trimmed.indexOf(':');
        if (colon >= 0) {
            if (colon == 0 || colon == trimmed.length() - 1 || trimmed.indexOf(':', colon + 1) >= 0) {
                throw INVALID_TIME.create();
            }
            try {
                int hours = Integer.parseInt(trimmed.substring(0, colon));
                int minutes = Integer.parseInt(trimmed.substring(colon + 1));
                if (hours < 0 || hours > 23 || minutes < 0 || minutes > 59) {
                    throw INVALID_TIME.create();
                }
                long ticks = hours * 1000L + Math.round(minutes * 1000.0D / 60.0D);
                return Math.min(CalendarDate.TICKS_PER_DAY - 1L, ticks);
            } catch (NumberFormatException exception) {
                throw INVALID_TIME.create();
            }
        }
        try {
            long ticks = Long.parseLong(trimmed);
            if (ticks < 0L || ticks >= CalendarDate.TICKS_PER_DAY) {
                throw INVALID_TIME.create();
            }
            return ticks;
        } catch (NumberFormatException exception) {
            throw INVALID_TIME.create();
        }
    }

    private static int setTime(CommandSourceStack source, long hfTimeOfDay) throws CommandSyntaxException {
        try {
            WorldCalendar.setTimeOfDay(source.getServer(), hfTimeOfDay);
        } catch (ArithmeticException exception) {
            throw OUT_OF_RANGE.create();
        }
        return reportTime(source, true);
    }

    private static int addTime(CommandSourceStack source, int delta) throws CommandSyntaxException {
        try {
            WorldCalendar.addTicks(source.getServer(), delta);
        } catch (ArithmeticException exception) {
            throw OUT_OF_RANGE.create();
        }
        return reportTime(source, true);
    }

    private static int reportTime(CommandSourceStack source, boolean changed) {
        var server = source.getServer();
        long timeOfDay = WorldCalendar.timeOfDay(server);
        var date = WorldCalendar.get(server);
        String formatted = WorldCalendar.formatTimeOfDay(timeOfDay);
        String key = changed ? "commands.harvestfestival.time.set" : "commands.harvestfestival.time.current";
        source.sendSuccess(() -> Component.translatable(
                key,
                formatted,
                timeOfDay,
                date.day(),
                Component.translatable("harvestfestival.season." + date.season().serializedName()),
                date.year()), changed);
        return 1;
    }

    private static int set(CommandSourceStack source, CalendarDate date) throws CommandSyntaxException {
        try {
            WorldCalendar.set(source.getServer(), date);
        } catch (ArithmeticException exception) {
            throw OUT_OF_RANGE.create();
        }
        return report(source, true);
    }

    private static int report(CommandSourceStack source, boolean changed) {
        var date = WorldCalendar.get(source.getServer());
        source.sendSuccess(() -> Component.translatable("commands.harvestfestival.calendar.date",
                date.day(), Component.translatable("harvestfestival.season." + date.season().serializedName()),
                date.year(), Component.translatable("harvestfestival.weekday."
                        + date.weekday().name().toLowerCase(Locale.ROOT))), changed);
        return 1;
    }
}