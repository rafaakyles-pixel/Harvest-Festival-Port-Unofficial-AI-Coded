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
            case CURSED -> ChatFormatting.DARK_RED;
            case BLESSED -> ChatFormatting.LIGHT_PURPLE;
            case MYTHIC -> ChatFormatting.GREEN;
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
                        1 + 2 * tier.hoeSides(), 1 + tier.hoeFront()).withStyle(ChatFormatting.GOLD));
            } else {
                ToolTier charged = ToolTier.forChargeLevel(state.charge());
                lines.add(Component.translatable("tooltip.harvestfestival.hoe.area",
                        1 + 2 * charged.hoeSides(), 1 + charged.hoeFront()).withStyle(ChatFormatting.GOLD));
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

    public static List<Component> formatAxe(ToolTier tier, FarmToolState state, boolean usable) {
        Objects.requireNonNull(tier, "tier");
        Objects.requireNonNull(state, "state");
        List<Component> lines = new ArrayList<>();
        lines.add(tierLine(tier));
        lines.add(levelLine(state.level()));
        if (!usable) {
            lines.add(brokenLine());
        }
        int area = 1 + 2 * tier.smashFront();
        lines.add(Component.translatable("tooltip.harvestfestival.axe.smash", area, area)
                .withStyle(ChatFormatting.GOLD));
        if (tier.axeTreeHits() == 1) {
            lines.add(Component.translatable("tooltip.harvestfestival.axe.chops_one")
                    .withStyle(ChatFormatting.GREEN));
        } else {
            lines.add(Component.translatable("tooltip.harvestfestival.axe.chops", tier.axeTreeHits())
                    .withStyle(ChatFormatting.GREEN));
        }
        lines.add(Component.translatable("tooltip.harvestfestival.axe.sneak")
                .withStyle(ChatFormatting.AQUA, ChatFormatting.ITALIC));
        lines.add(Component.translatable("tooltip.harvestfestival.axe.jump_hint")
                .withStyle(ChatFormatting.AQUA, ChatFormatting.ITALIC));
        return List.copyOf(lines);
    }

    public static List<Component> formatHammer(ToolTier tier, FarmToolState state, boolean usable) {
        Objects.requireNonNull(tier, "tier");
        Objects.requireNonNull(state, "state");
        List<Component> lines = new ArrayList<>();
        lines.add(tierLine(tier));
        lines.add(levelLine(state.level()));
        if (!usable) {
            lines.add(brokenLine());
        }
        if (tier.smashFront() > 0) {
            int area = 1 + 2 * tier.smashFront();
            lines.add(Component.translatable("tooltip.harvestfestival.hammer.smash", area, area)
                    .withStyle(ChatFormatting.DARK_GREEN));
        }
        int width = tier.hammerWidthHeight() == 0 ? 1 : 3;
        int height = tier == ToolTier.BASIC ? 1 : tier.hammerWidthHeight() == 0 ? 2 : 3;
        int depth = tier.hammerDepth() + 1;
        lines.add(Component.translatable("tooltip.harvestfestival.hammer.dimensions", width, height, depth)
                .withStyle(ChatFormatting.GOLD));
        lines.add(Component.translatable("tooltip.harvestfestival.hammer.sneak_hint")
                .withStyle(ChatFormatting.AQUA, ChatFormatting.ITALIC));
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
