package harvestfestival.knowledge;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Mailbox item enforcing sneak-placement on a horizontal face of a fence block. */
public final class MailboxBlockItem extends BlockItem {
    public static final String TOOLTIP_KEY = "harvestfestival.tooltip.mailbox";

    public MailboxBlockItem(Block block, Item.Properties properties) {
        super(block, properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        boolean sneaking = player != null && player.isShiftKeyDown();
        BlockState clickedState = context.getLevel().getBlockState(context.getClickedPos());
        if (!MailboxBlock.canPlaceOnFence(clickedState, context.getClickedFace(), sneaking)) {
            return InteractionResult.FAIL;
        }
        return super.useOn(context);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void appendHoverText(
            ItemStack stack,
            Item.TooltipContext context,
            TooltipDisplay tooltipDisplay,
            Consumer<Component> tooltipAdder,
            TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltipDisplay, tooltipAdder, flag);
        tooltipAdder.accept(Component.translatable(TOOLTIP_KEY).withStyle(ChatFormatting.GRAY));
    }
}
