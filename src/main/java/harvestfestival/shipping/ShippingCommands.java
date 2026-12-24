package harvestfestival.shipping;

import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.IdentifierArgument;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Administrative /hf shipping commands to set, remove, or list per-world shipping sell values. */
public final class ShippingCommands {
    private ShippingCommands() {}

    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(buildCommand());
    }

    static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> buildCommand() {
        var shipping = Commands.literal("shipping")
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS));
        shipping.then(Commands.literal("set")
                .then(Commands.argument("item", IdentifierArgument.id())
                        .suggests(ShippingCommands::suggestAllItems)
                        .then(Commands.argument("value", LongArgumentType.longArg(1L))
                                .executes(ShippingCommands::setPrice))));
        shipping.then(Commands.literal("remove")
                .then(Commands.argument("item", IdentifierArgument.id())
                        .suggests(ShippingCommands::suggestWorldOverrides)
                        .executes(ShippingCommands::removePrice)));
        shipping.then(Commands.literal("list")
                .executes(ShippingCommands::listPrices));
        return Commands.literal("hf").then(shipping);
    }

    private static CompletableFuture<Suggestions> suggestAllItems(
            CommandContext<CommandSourceStack> ctx, SuggestionsBuilder builder) {
        return SharedSuggestionProvider.suggestResource(BuiltInRegistries.ITEM.keySet(), builder);
    }

    private static CompletableFuture<Suggestions> suggestWorldOverrides(
            CommandContext<CommandSourceStack> ctx, SuggestionsBuilder builder) {
        var server = ctx.getSource().getServer();
        if (server == null) {
            return builder.buildFuture();
        }
        return SharedSuggestionProvider.suggestResource(
                WorldShippingPrices.get(server.overworld()).all().keySet(), builder);
    }

    private static int setPrice(CommandContext<CommandSourceStack> ctx) {
        Identifier itemId = IdentifierArgument.getId(ctx, "item");
        long value = LongArgumentType.getLong(ctx, "value");
        Item item = BuiltInRegistries.ITEM.getOptional(itemId).orElse(Items.AIR);
        if (item == Items.AIR) {
            ctx.getSource().sendFailure(Component.translatable(
                    "commands.harvestfestival.shipping.unknown_item", itemId.toString()));
            return 0;
        }
        WorldShippingPrices.get(ctx.getSource().getServer().overworld()).setPrice(itemId, value);
        ShippingPriceSync.broadcast(ctx.getSource().getServer());
        ctx.getSource().sendSuccess(() -> Component.translatable(
                "commands.harvestfestival.shipping.set", itemId.toString(), value), true);
        return 1;
    }

    private static int removePrice(CommandContext<CommandSourceStack> ctx) {
        Identifier itemId = IdentifierArgument.getId(ctx, "item");
        boolean removed = WorldShippingPrices.get(ctx.getSource().getServer().overworld()).removePrice(itemId);
        if (!removed) {
            ctx.getSource().sendFailure(Component.translatable(
                    "commands.harvestfestival.shipping.not_set", itemId.toString()));
            return 0;
        }
        ShippingPriceSync.broadcast(ctx.getSource().getServer());
        ctx.getSource().sendSuccess(() -> Component.translatable(
                "commands.harvestfestival.shipping.remove", itemId.toString()), true);
        return 1;
    }

    private static int listPrices(CommandContext<CommandSourceStack> ctx) {
        Map<Identifier, Long> prices = WorldShippingPrices.get(ctx.getSource().getServer().overworld()).all();
        if (prices.isEmpty()) {
            ctx.getSource().sendSuccess(() -> Component.translatable(
                    "commands.harvestfestival.shipping.list_empty"), false);
            return 1;
        }
        ctx.getSource().sendSuccess(() -> Component.translatable(
                "commands.harvestfestival.shipping.list_header", prices.size()), false);
        for (var entry : prices.entrySet()) {
            ctx.getSource().sendSuccess(() -> Component.translatable(
                    "commands.harvestfestival.shipping.list_entry",
                    entry.getKey().toString(),
                    entry.getValue()), false);
        }
        return 1;
    }
}
