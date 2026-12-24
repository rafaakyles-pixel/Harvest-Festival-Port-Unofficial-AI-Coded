package harvestfestival.gathering;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

/** Goddess Flower item with aqua name, summoning tooltip, and 50-tick initial lifespan for water summoning. */
public final class GoddessFlowerItem extends BlockItem {
    public static final String TOOLTIP_KEY = "harvestfestival.tooltip.flower";

    public GoddessFlowerItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public Component getName(ItemStack stack) {
        return super.getName(stack).copy().withStyle(ChatFormatting.AQUA);
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            TooltipContext context,
            TooltipDisplay tooltipDisplay,
            Consumer<Component> tooltipAdder,
            TooltipFlag flag) {
        tooltipAdder.accept(Component.translatable(TOOLTIP_KEY).withStyle(ChatFormatting.GRAY));
    }

    @Override
    public int getEntityLifespan(ItemStack itemStack, Level level) {
        return GoddessRitualRules.FLOWER_WATER_TICKS;
    }
}
