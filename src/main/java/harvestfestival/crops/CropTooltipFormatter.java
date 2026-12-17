package harvestfestival.crops;

import harvestfestival.calendar.Season;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/** Pure formatter for crop seed and fruit tree seed tooltips. */
public final class CropTooltipFormatter {
    private CropTooltipFormatter() {}

    public static ChatFormatting seasonColor(Season season) {
        return switch (season) {
            case SPRING -> ChatFormatting.GREEN;
            case SUMMER -> ChatFormatting.YELLOW;
            case AUTUMN -> ChatFormatting.GOLD;
            case WINTER -> ChatFormatting.AQUA;
        };
    }

    public static Component seasonLabel(Season season) {
        Objects.requireNonNull(season, "season");
        return Component.translatable("harvestfestival.season." + season.serializedName())
                .withStyle(seasonColor(season));
    }

    public static List<Component> formatCropSeed(CropTooltipInfo info) {
        Objects.requireNonNull(info, "info");
        List<Component> lines = new ArrayList<>();
        if (info.requiresSickle()) {
            lines.add(Component.translatable("tooltip.harvestfestival.crop.requires_sickle")
                    .withStyle(ChatFormatting.AQUA, ChatFormatting.ITALIC));
        }
        if (!info.requiresWater()) {
            lines.add(Component.translatable("tooltip.harvestfestival.crop.no_water")
                    .withStyle(ChatFormatting.BLUE, ChatFormatting.ITALIC));
        }
        if (!info.seasons().isEmpty()) {
            MutableComponent joined = Component.empty();
            for (int i = 0; i < info.seasons().size(); i++) {
                if (i > 0) {
                    joined.append(Component.literal(", ").withStyle(ChatFormatting.GRAY));
                }
                joined.append(seasonLabel(info.seasons().get(i)));
            }
            String key = info.seasons().size() == 1
                    ? "tooltip.harvestfestival.crop.season"
                    : "tooltip.harvestfestival.crop.seasons";
            lines.add(Component.translatable(key, joined).withStyle(ChatFormatting.GRAY));
        }
        lines.add(Component.translatable("tooltip.harvestfestival.crop.days", info.growthDays())
                .withStyle(ChatFormatting.GRAY));
        if (info.regrowDays() > 0) {
            if (info.maxHarvests() > 1) {
                lines.add(Component.translatable("tooltip.harvestfestival.crop.regrow_limited",
                                info.regrowDays(), info.maxHarvests())
                        .withStyle(ChatFormatting.GREEN));
            } else {
                lines.add(Component.translatable("tooltip.harvestfestival.crop.regrow", info.regrowDays())
                        .withStyle(ChatFormatting.GREEN));
            }
        }
        return List.copyOf(lines);
    }

    public static List<Component> formatTreeSeed(OrchardSync.Info info) {
        Objects.requireNonNull(info, "info");
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable("tooltip.harvestfestival.tree_water")
                .withStyle(ChatFormatting.BLUE, ChatFormatting.ITALIC));
        lines.add(Component.translatable("tooltip.harvestfestival.tree_space",
                        info.radius() * 2 + 1, info.radius() * 2 + 1)
                .withStyle(ChatFormatting.DARK_GREEN, ChatFormatting.ITALIC));
        lines.add(Component.translatable("tooltip.harvestfestival.tree_maturity", Math.max(1, info.maturity() - 1))
                .withStyle(ChatFormatting.GRAY));
        Season season = Season.valueOf(info.season().toUpperCase(Locale.ROOT));
        lines.add(Component.translatable("tooltip.harvestfestival.tree_season", seasonLabel(season))
                .withStyle(ChatFormatting.GRAY));
        return List.copyOf(lines);
    }
}
