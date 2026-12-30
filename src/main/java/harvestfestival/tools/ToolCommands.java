package harvestfestival.tools;

import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.math.BigDecimal;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Administrative /hf tool [player] &lt;value&gt; command (OP level 2), faithful to 1.12.2 HFCommandTool. */
public final class ToolCommands {
    private ToolCommands() {}

    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(buildCommand());
    }

    public static LiteralArgumentBuilder<CommandSourceStack> buildCommand() {
        return Commands.literal("hf")
                .then(Commands.literal("tool")
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(Commands.argument("value", DoubleArgumentType.doubleArg(0.0D, 100.0D))
                                .executes(ctx -> setSelf(
                                        ctx.getSource(),
                                        DoubleArgumentType.getDouble(ctx, "value"))))
                        .then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.argument("value", DoubleArgumentType.doubleArg(0.0D, 100.0D))
                                        .executes(ctx -> setTarget(
                                                ctx.getSource(),
                                                EntityArgument.getPlayer(ctx, "player"),
                                                DoubleArgumentType.getDouble(ctx, "value"))))));
    }

    public static boolean setToolLevel(ItemStack stack, double level) {
        if (stack.isEmpty() || !Double.isFinite(level) || level < 0.0D || level > 100.0D) {
            return false;
        }
        if (stack.getItem() instanceof SickleItem sickle) {
            SickleState current = SickleState.get(stack);
            if (!current.validFor(sickle.tier())) {
                return false;
            }
            stack.set(ToolContent.SICKLE_STATE.get(), new SickleState(level, current.charge(), false));
            return true;
        }
        ToolTier tier = switch (stack.getItem()) {
            case HoeItem hoe -> hoe.tier();
            case WateringCanItem can -> can.tier();
            case SmashingToolItem smashing -> smashing.tier();
            default -> null;
        };
        if (tier == null) {
            return false;
        }
        FarmToolState current = FarmToolState.get(stack);
        if (!current.validFor(tier)) {
            return false;
        }
        stack.set(ToolContent.FARM_TOOL_STATE.get(), new FarmToolState(level, current.charge(), false));
        return true;
    }

    /** Offhand takes priority over mainhand, matching 1.12.2 HFCommandTool. */
    public static ItemStack applyToHeldTools(ItemStack offhand, ItemStack mainHand, double level) {
        if (setToolLevel(offhand, level)) {
            return offhand;
        }
        if (setToolLevel(mainHand, level)) {
            return mainHand;
        }
        return ItemStack.EMPTY;
    }

    static String formatLevel(double level) {
        return BigDecimal.valueOf(level).stripTrailingZeros().toPlainString();
    }

    private static int setSelf(CommandSourceStack source, double value) throws CommandSyntaxException {
        return setTarget(source, source.getPlayerOrException(), value);
    }

    private static int setTarget(CommandSourceStack source, ServerPlayer target, double value) {
        ItemStack updated = applyToHeldTools(target.getOffhandItem(), target.getMainHandItem(), value);
        if (updated.isEmpty()) {
            source.sendFailure(Component.translatable("commands.harvestfestival.tool.no_tool", target.getDisplayName()));
            return 0;
        }
        String formatted = formatLevel(value);
        source.sendSuccess(
                () -> Component.translatable("commands.harvestfestival.tool.set", target.getDisplayName(), formatted),
                true);
        return 1;
    }
}
