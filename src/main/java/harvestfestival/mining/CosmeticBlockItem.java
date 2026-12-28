package harvestfestival.mining;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.block.Block;

/** BlockItem for decorative mine walls and floors displaying the cosmetic tooltip. */
public class CosmeticBlockItem extends BlockItem {
    public static final String COSMETIC_TOOLTIP_KEY = "tooltip.harvestfestival.cosmetic";

    public CosmeticBlockItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            Item.TooltipContext context,
            TooltipDisplay display,
            Consumer<Component> lines,
            TooltipFlag flag) {
        super.appendHoverText(stack, context, display, lines, flag);
        if (!display.hideTooltip()) {
            lines.accept(Component.translatable(COSMETIC_TOOLTIP_KEY).withStyle(ChatFormatting.YELLOW));
        }
    }
}
