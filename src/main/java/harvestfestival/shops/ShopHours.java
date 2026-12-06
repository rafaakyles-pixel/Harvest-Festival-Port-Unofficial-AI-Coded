package harvestfestival.shops;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import harvestfestival.calendar.CalendarDate;
import java.time.DayOfWeek;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.resources.Identifier;

/** Data-driven weekly opening schedule for a shop using HF time of day (0..24000). */
public record ShopHours(List<OpeningWindow> windows) {
    public static final Codec<DayOfWeek> WEEKDAY_CODEC = Codec.STRING.comapFlatMap(
            raw -> switch (raw.trim().toLowerCase(Locale.ROOT)) {
                case "sunday" -> DataResult.success(DayOfWeek.SUNDAY);
                case "monday" -> DataResult.success(DayOfWeek.MONDAY);
                case "tuesday" -> DataResult.success(DayOfWeek.TUESDAY);
                case "wednesday" -> DataResult.success(DayOfWeek.WEDNESDAY);
                case "thursday" -> DataResult.success(DayOfWeek.THURSDAY);
                case "friday" -> DataResult.success(DayOfWeek.FRIDAY);
                case "saturday" -> DataResult.success(DayOfWeek.SATURDAY);
                default -> DataResult.error(() -> "Invalid weekday: " + raw);
            },
            day -> day.name().toLowerCase(Locale.ROOT)
    );

    public static final Codec<ShopHours> CODEC = OpeningWindow.CODEC.listOf()
            .validate(list -> list.isEmpty()
                    ? DataResult.error(() -> "Shop hours must contain at least one opening window")
                    : DataResult.success(list))
            .xmap(ShopHours::new, ShopHours::windows);

    public ShopHours {
        if (windows == null || windows.isEmpty()) {
            throw new IllegalArgumentException("Shop hours must contain at least one opening window");
        }
        windows = List.copyOf(windows);
    }

    /** Matches original CalendarHelper.isBetween: inclusive [open, close] on normalized 0..23999 time. */
    public boolean isOpen(DayOfWeek weekday, long timeOfDay) {
        return isOpen(weekday, timeOfDay, id -> false);
    }

    public boolean isOpen(DayOfWeek weekday, long timeOfDay, Predicate<Identifier> completedQuests) {
        long normalized = Math.floorMod(timeOfDay, CalendarDate.TICKS_PER_DAY);
        for (OpeningWindow window : windows) {
            if (window.weekday() == weekday
                    && normalized >= window.open()
                    && normalized <= window.close()
                    && window.isUnlocked(completedQuests)) {
                return true;
            }
        }
        return false;
    }

    public record OpeningWindow(DayOfWeek weekday, int open, int close, Optional<Identifier> requiresQuest) {
        public OpeningWindow(DayOfWeek weekday, int open, int close) {
            this(weekday, open, close, Optional.empty());
        }

        public static final Codec<OpeningWindow> CODEC = RecordCodecBuilder.<RawWindow>create(i -> i.group(
                WEEKDAY_CODEC.fieldOf("weekday").forGetter(RawWindow::weekday),
                Codec.intRange(0, (int) CalendarDate.TICKS_PER_DAY).fieldOf("open").forGetter(RawWindow::open),
                Codec.intRange(0, (int) CalendarDate.TICKS_PER_DAY).fieldOf("close").forGetter(RawWindow::close),
                Identifier.CODEC.optionalFieldOf("requires_quest").forGetter(RawWindow::requiresQuest)
        ).apply(i, RawWindow::new)).flatXmap(
                raw -> raw.open() > raw.close()
                        ? DataResult.error(() -> "Opening time " + raw.open() + " cannot exceed closing time " + raw.close())
                        : DataResult.success(new OpeningWindow(raw.weekday(), raw.open(), raw.close(), raw.requiresQuest())),
                window -> DataResult.success(new RawWindow(
                        window.weekday(), window.open(), window.close(), window.requiresQuest()))
        );

        public OpeningWindow {
            if (open < 0 || open > CalendarDate.TICKS_PER_DAY) {
                throw new IllegalArgumentException("Open time out of range [0..24000]: " + open);
            }
            if (close < 0 || close > CalendarDate.TICKS_PER_DAY) {
                throw new IllegalArgumentException("Close time out of range [0..24000]: " + close);
            }
            if (open > close) {
                throw new IllegalArgumentException("Opening time " + open + " cannot exceed closing time " + close);
            }
            if (requiresQuest == null) {
                requiresQuest = Optional.empty();
            }
        }

        public boolean isUnlocked(Predicate<Identifier> completedQuests) {
            return requiresQuest.isEmpty() || completedQuests.test(requiresQuest.get());
        }

        private record RawWindow(DayOfWeek weekday, int open, int close, Optional<Identifier> requiresQuest) {}
    }
}
