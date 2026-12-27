package harvestfestival.animals;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/** Poultry feed item filling feeding trays for 10 days (1G shipping value). */
public class ChickenFeedItem extends Item {
    public ChickenFeedItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            Item.TooltipContext context,
            TooltipDisplay display,
            Consumer<Component> lines,
            TooltipFlag flag) {
        if (!display.hideTooltip()) {
            lines.accept(Component.translatable("harvestfestival.tool.chicken.feed.tooltip")
                    .withStyle(ChatFormatting.GRAY));
        }
    }
}
