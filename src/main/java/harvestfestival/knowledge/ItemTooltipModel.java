package harvestfestival.knowledge;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

/** Pure formatter for item shipping value tooltips aligned with {@link StatsBookModel#isPriceRevealed}. */
public final class ItemTooltipModel {
    private static final DecimalFormat GOLD_FORMAT =
            new DecimalFormat("#,###", DecimalFormatSymbols.getInstance(Locale.ENGLISH));

    private ItemTooltipModel() {}

    public static Optional<Component> formatShippingValue(long sellValue, long shippedCount) {
        if (sellValue <= 0L) {
            return Optional.empty();
        }
        if (shippedCount > 0L) {
            return Optional.of(Component.translatable(
                            "tooltip.harvestfestival.shipping.value",
                            GOLD_FORMAT.format(sellValue))
                    .withStyle(ChatFormatting.GOLD));
        }
        return Optional.of(Component.translatable("tooltip.harvestfestival.shipping.value_hidden")
                .withStyle(ChatFormatting.DARK_GRAY));
    }
}
