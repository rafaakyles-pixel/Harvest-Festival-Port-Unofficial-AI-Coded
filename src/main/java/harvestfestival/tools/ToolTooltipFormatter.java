package harvestfestival.tools;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

/** Pure client-agnostic formatter for Harvest Festival tool tooltips. */
public final class ToolTooltipFormatter {
    private ToolTooltipFormatter() {}

    public static Component tierName(ToolTier tier) {
        Objects.requireNonNull(tier, "tier");
        ChatFormatting color = switch (tier) {
            case BASIC -> ChatFormatting.GRAY;
            case COPPER -> ChatFormatting.GOLD;
            case SILVER -> ChatFormatting.WHITE;
            case GOLD -> ChatFormatting.YELLOW;
            case MYSTRIL -> ChatFormatting.AQUA;
        };
        return Component.translatable("harvestfestival.tool.tier." + tier.name().toLowerCase(Locale.ROOT))
                .withStyle(color);
    }

    public static int levelPercent(double level) {
        if (!Double.isFinite(level)) {
            return 0;
        }
        return (int) Math.floor(Math.clamp(level, 0.0D, 100.0D));
    }

    public static List<Component> formatHoe(ToolTier tier, FarmToolState state, boolean usable) {
        Objects.requireNonNull(tier, "tier");
        Objects.requireNonNull(state, "state");
        List<Component> lines = new ArrayList<>();
        lines.add(tierLine(tier));
        lines.add(levelLine(state.level()));
        if (!usable) {
            lines.add(brokenLine());
        }
        if (state.validFor(tier)) {
            if (tier == ToolTier.BASIC) {
                lines.add(Component.translatable("tooltip.harvestfestival.hoe.area_basic",
                        1 + tier.hoeFront()).withStyle(ChatFormatting.GOLD));
            } else {
                lines.add(Component.translatable("tooltip.harvestfestival.hoe.area",
                        1 + ToolTier.charged(state.charge()).hoeFront()).withStyle(ChatFormatting.GOLD));
                if (state.charge() < tier.chargeLimit()) {
                    lines.add(Component.translatable("tooltip.harvestfestival.hoe.charge")
                            .withStyle(ChatFormatting.AQUA));
                }
                if (state.charge() > 0) {
                    lines.add(Component.translatable("tooltip.harvestfestival.hoe.discharge")
                            .withStyle(ChatFormatting.RED));
                }
            }
        }
        return List.copyOf(lines);
    }

    public static List<Component> formatWateringCan(ToolTier tier, FarmToolState state, WateringCanState water) {
        Objects.requireNonNull(tier, "tier");
        Objects.requireNonNull(state, "state");
        Objects.requireNonNull(water, "water");
        List<Component> lines = new ArrayList<>();
        lines.add(tierLine(tier));
        lines.add(levelLine(state.level()));
        lines.add(Component.translatable("tooltip.harvestfestival.watering_can.water",
                        water.water(), WateringCanState.CAPACITY)
                .withStyle(water.water() == 0 ? ChatFormatting.RED : ChatFormatting.AQUA));
        lines.add(Component.translatable("tooltip.harvestfestival.watering_can.area",
                        1 + 2 * tier.waterSides(), 1 + tier.waterFront())
                .withStyle(ChatFormatting.AQUA));
        return List.copyOf(lines);
    }

    public static List<Component> formatSickle(ToolTier tier, SickleState state, boolean usable) {
        Objects.requireNonNull(tier, "tier");
        Objects.requireNonNull(state, "state");
        List<Component> lines = new ArrayList<>();
        lines.add(tierLine(tier));
        lines.add(levelLine(state.level()));
        if (!usable) {
            lines.add(brokenLine());
        }
        if (state.validFor(tier)) {
            if (tier == ToolTier.BASIC) {
                lines.add(Component.translatable("tooltip.harvestfestival.sickle.area_basic",
                        1 + 2 * tier.sickleSides(), 1 + tier.sickleFront()).withStyle(ChatFormatting.GOLD));
            } else {
                ToolTier charged = ToolTier.charged(state.charge());
                lines.add(Component.translatable("tooltip.harvestfestival.sickle.area",
                        1 + 2 * charged.sickleSides(), 1 + charged.sickleFront()).withStyle(ChatFormatting.GOLD));
                if (state.charge() < tier.chargeLimit()) {
                    lines.add(Component.translatable("tooltip.harvestfestival.sickle.charge")
                            .withStyle(ChatFormatting.AQUA));
                }
                if (state.charge() > 0) {
                    lines.add(Component.translatable("tooltip.harvestfestival.sickle.discharge")
                            .withStyle(ChatFormatting.RED));
                }
            }
        }
        return List.copyOf(lines);
    }

    private static Component tierLine(ToolTier tier) {
        return Component.translatable("tooltip.harvestfestival.tool.tier", tierName(tier))
                .withStyle(ChatFormatting.GRAY);
    }

    private static Component levelLine(double level) {
        int pct = levelPercent(level);
        return Component.translatable("tooltip.harvestfestival.tool.level", pct)
                .withStyle(pct >= 100 ? ChatFormatting.GREEN : ChatFormatting.GRAY);
    }

    private static Component brokenLine() {
        return Component.translatable("tooltip.harvestfestival.tool.broken")
                .withStyle(ChatFormatting.RED);
    }
}
