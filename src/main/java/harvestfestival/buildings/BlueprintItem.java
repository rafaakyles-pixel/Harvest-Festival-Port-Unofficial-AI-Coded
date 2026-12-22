package harvestfestival.buildings;

import harvestfestival.core.HfCore;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/** Blueprint item carrying a target building Identifier in the harvestfestival:building_id data component. */
public final class BlueprintItem extends Item {
    @FunctionalInterface
    public interface ClientInteractionHandler {
        boolean onRightClick(Player player, InteractionHand hand, ItemStack stack);
    }

    public static final Identifier DEFAULT_BUILDING_ID =
            Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "carpenter");

    private static volatile ClientInteractionHandler clientInteractionHandler;

    public BlueprintItem(Properties properties) {
        super(properties);
    }

    public static void setClientInteractionHandler(ClientInteractionHandler handler) {
        clientInteractionHandler = handler;
    }

    public static Optional<Identifier> getBuildingId(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return Optional.empty();
        }
        return Optional.ofNullable(stack.get(BuildingContent.BUILDING_ID.get()));
    }

    public static Identifier getBuildingIdOrDefault(ItemStack stack) {
        return getBuildingId(stack).orElse(DEFAULT_BUILDING_ID);
    }

    public static void setBuildingId(ItemStack stack, Identifier buildingId) {
        if (buildingId == null) {
            stack.remove(BuildingContent.BUILDING_ID.get());
        } else {
            stack.set(BuildingContent.BUILDING_ID.get(), buildingId);
        }
    }

    public static ItemStack createStack(Identifier buildingId) {
        ItemStack stack = new ItemStack(BuildingContent.BLUEPRINT.get());
        setBuildingId(stack, buildingId);
        return stack;
    }

    private static String resolveNameKey(Identifier id) {
        return BuildingSync.resolveForClient(id)
                .map(BuildingDefinition::nameKey)
                .orElseGet(() -> BuildingDefinition.defaultNameKey(id));
    }

    private static String resolveTooltipKey(Identifier id) {
        return BuildingSync.resolveForClient(id)
                .map(BuildingDefinition::tooltipKey)
                .orElseGet(() -> BuildingDefinition.defaultTooltipKey(id));
    }

    private InteractionResult handleRightClick(Level level, Player player, InteractionHand hand, ItemStack stack) {
        if (player == null || player.isSpectator()) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide()) {
            ClientInteractionHandler handler = clientInteractionHandler;
            if (handler != null && handler.onRightClick(player, hand, stack)) {
                return InteractionResult.SUCCESS;
            }
            return InteractionResult.PASS;
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        return handleRightClick(context.getLevel(), context.getPlayer(), context.getHand(), context.getItemInHand());
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        return handleRightClick(level, player, hand, player.getItemInHand(hand));
    }

    @Override
    public Component getName(ItemStack stack) {
        Optional<Identifier> buildingId = getBuildingId(stack);
        if (buildingId.isPresent()) {
            return Component.translatable(
                    "harvestfestival.structures.blueprint",
                    Component.translatable(resolveNameKey(buildingId.get())));
        }
        return super.getName(stack);
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            TooltipContext context,
            TooltipDisplay tooltipDisplay,
            Consumer<Component> tooltipAdder,
            TooltipFlag flag) {
        getBuildingId(stack).ifPresent(id ->
                tooltipAdder.accept(Component.translatable(resolveTooltipKey(id)).withStyle(ChatFormatting.GRAY)));
    }
}
