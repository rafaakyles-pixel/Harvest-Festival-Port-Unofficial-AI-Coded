package harvestfestival.calendar.command;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import harvestfestival.calendar.FestivalData;
import harvestfestival.calendar.FestivalDefinition;
import harvestfestival.calendar.FestivalRegistry;
import harvestfestival.calendar.WorldCalendar;
import java.util.Optional;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.IdentifierArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Administrative /hf festival commands to query, override, or clear active festivals. */
public final class FestivalCommands {
    private static final DynamicCommandExceptionType UNKNOWN_FESTIVAL = new DynamicCommandExceptionType(
            id -> Component.translatable("commands.harvestfestival.festival.unknown", id.toString()));

    private FestivalCommands() {}

    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(buildCommand());
    }

    static LiteralArgumentBuilder<CommandSourceStack> buildCommand() {
        return Commands.literal("hf")
                .then(Commands.literal("festival")
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .executes(context -> getFestival(context.getSource()))
                        .then(Commands.literal("get")
                                .executes(context -> getFestival(context.getSource())))
                        .then(Commands.literal("set")
                                .then(Commands.argument("id", IdentifierArgument.id())
                                        .suggests((context, builder) -> SharedSuggestionProvider.suggestResource(
                                                FestivalRegistry.INSTANCE.ids(), builder))
                                        .executes(context -> setFestival(
                                                context.getSource(),
                                                IdentifierArgument.getId(context, "id")))))
                        .then(Commands.literal("clear")
                                .executes(context -> clearFestival(context.getSource()))));
    }

    private static int getFestival(CommandSourceStack source) {
        var server = source.getServer();
        FestivalData data = FestivalData.get(server);
        Optional<FestivalDefinition> active = data.resolveActive(
                WorldCalendar.get(server), FestivalRegistry.INSTANCE);
        if (active.isEmpty()) {
            source.sendSuccess(
                    () -> Component.translatable("commands.harvestfestival.festival.none"), false);
            return 1;
        }
        FestivalDefinition def = active.get();
        boolean overridden = data.overrideFestival().map(def.id()::equals).orElse(false);
        String key = overridden
                ? "commands.harvestfestival.festival.get.override"
                : "commands.harvestfestival.festival.get.natural";
        source.sendSuccess(
                () -> Component.translatable(
                        key, Component.translatable(def.nameKey()), def.id().toString()),
                false);
        return 1;
    }

    private static int setFestival(CommandSourceStack source, Identifier id) throws CommandSyntaxException {
        FestivalDefinition def = FestivalRegistry.INSTANCE.get(id)
                .orElseThrow(() -> UNKNOWN_FESTIVAL.create(id));
        FestivalData.get(source.getServer()).setOverride(def.id());
        source.sendSuccess(
                () -> Component.translatable(
                        "commands.harvestfestival.festival.set",
                        Component.translatable(def.nameKey()),
                        def.id().toString()),
                true);
        return 1;
    }

    private static int clearFestival(CommandSourceStack source) {
        boolean cleared = FestivalData.get(source.getServer()).clearOverride();
        String key = cleared
                ? "commands.harvestfestival.festival.cleared"
                : "commands.harvestfestival.festival.clear_none";
        source.sendSuccess(() -> Component.translatable(key), cleared);
        return 1;
    }
}
