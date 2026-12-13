package harvestfestival.calendar;

import java.util.Locale;
import java.util.Objects;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/** Pure formatting, texture lookup, and visibility rules shared by the HUD overlay and unit tests. */
public final class CalendarHudFormat {
    public static final Identifier ELEMENTS_TEXTURE = Identifier.parse("harvestfestival:textures/gui/gui_elements.png");
    public static final int DATE_TEXTURE_WIDTH = 256;
    public static final int DATE_TEXTURE_HEIGHT = 110;
    public static final int TEXTURE_ATLAS_SIZE = 256;
    public static final int COIN_U = 244;
    public static final int COIN_V = 0;
    public static final int COIN_SIZE = 12;

    private CalendarHudFormat() {}

    public static String formatTime(long hfTimeOfDay, boolean clock24h) {
        return WorldCalendar.formatTimeOfDay(hfTimeOfDay, clock24h);
    }

    public static String formatGold(long gold) {
        return String.format(Locale.ENGLISH, "%,d", gold);
    }

    public static boolean isDateHudVisible(ResourceKey<Level> dimension) {
        return dimension != null && !Level.NETHER.equals(dimension) && !Level.END.equals(dimension);
    }

    public static Identifier seasonTexture(Season season) {
        Objects.requireNonNull(season);
        return Identifier.parse("harvestfestival:textures/gui/" + season.serializedName() + ".png");
    }

    public static Component dateHeader(CalendarDate date) {
        Objects.requireNonNull(date);
        return Component.translatable(
                "harvestfestival.hud.date",
                Component.translatable("harvestfestival.season." + date.season().serializedName()),
                date.day()
        );
    }

    public static Component timeLine(CalendarDate date, long hfTimeOfDay, boolean clock24h) {
        Objects.requireNonNull(date);
        return Component.translatable(
                "harvestfestival.hud.time_line",
                Component.translatable("harvestfestival.weekday." + date.weekday().name().toLowerCase(Locale.ROOT)),
                formatTime(hfTimeOfDay, clock24h)
        );
    }

    public static Component yearLine(CalendarDate date) {
        Objects.requireNonNull(date);
        return Component.translatable("harvestfestival.hud.year", date.year());
    }

    public static float offsetPixels(int percent, int screenDimension) {
        return (percent / 100.0F) * screenDimension;
    }
}
