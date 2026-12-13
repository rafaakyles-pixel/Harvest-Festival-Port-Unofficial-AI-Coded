package harvestfestival.knowledge;

import harvestfestival.calendar.CalendarDate;
import harvestfestival.calendar.Season;
import java.time.DayOfWeek;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/** Pure calendar grid layout, season navigation, and per-day event aggregation rules. */
public final class CalendarGridModel {
    private static final String[] WEEKDAY_KEYS = {
        "harvestfestival.calendar.sun",
        "harvestfestival.calendar.mon",
        "harvestfestival.calendar.tue",
        "harvestfestival.calendar.wed",
        "harvestfestival.calendar.thu",
        "harvestfestival.calendar.fri",
        "harvestfestival.calendar.sat"
    };

    private CalendarGridModel() {}

    public static int columnIndex(DayOfWeek weekday) {
        Objects.requireNonNull(weekday, "weekday");
        return weekday.getValue() % 7;
    }

    public static String weekdayShortKey(int columnIndex) {
        if (columnIndex < 0 || columnIndex >= WEEKDAY_KEYS.length) {
            throw new IllegalArgumentException("Column index out of range: " + columnIndex);
        }
        return WEEKDAY_KEYS[columnIndex];
    }

    public static int rowCount(Season season, long year) {
        CalendarDate firstDay = CalendarDate.of(1, season, year);
        return firstDay.weekday() == DayOfWeek.SATURDAY ? 6 : 5;
    }

    public static List<DayCell> buildMonth(SeasonView view, CalendarSnapshot snapshot) {
        Objects.requireNonNull(view, "view");
        Objects.requireNonNull(snapshot, "snapshot");

        List<DayCell> cells = new ArrayList<>(CalendarDate.DAYS_PER_SEASON);
        int currentRow = 0;
        for (int day = 1; day <= CalendarDate.DAYS_PER_SEASON; day++) {
            CalendarDate date = CalendarDate.of(day, view.season(), view.year());
            int column = columnIndex(date.weekday());
            boolean isToday = date.equals(snapshot.currentDate());
            List<CalendarMarker> markers = collectMarkers(view.season(), day, snapshot);
            cells.add(new DayCell(day, date, column, currentRow, isToday, markers));
            if (date.weekday() == DayOfWeek.SATURDAY) {
                currentRow++;
            }
        }
        return List.copyOf(cells);
    }

    private static List<CalendarMarker> collectMarkers(Season season, int day, CalendarSnapshot snapshot) {
        List<CalendarMarker> markers = new ArrayList<>();
        snapshot.playerBirthday().ifPresent(birthday -> {
            if (birthday.season() == season && birthday.day() == day) {
                markers.add(new CalendarMarker(
                        MarkerKind.PLAYER_BIRTHDAY,
                        null,
                        "harvestfestival.calendar.tooltip.player_birthday"));
            }
        });
        for (CalendarSnapshot.FestivalEntry festival : snapshot.festivals()) {
            if (festival.season() == season && festival.day() == day) {
                markers.add(new CalendarMarker(MarkerKind.FESTIVAL, festival.id(), festival.nameKey()));
            }
        }
        for (CalendarSnapshot.NpcBirthdayEntry npcBirthday : snapshot.npcBirthdays()) {
            if (npcBirthday.date().season() == season && npcBirthday.date().day() == day) {
                markers.add(new CalendarMarker(
                        MarkerKind.NPC_BIRTHDAY,
                        npcBirthday.npcId(),
                        npcBirthday.nameKey()));
            }
        }
        return List.copyOf(markers);
    }

    public record SeasonView(Season season, long year) {
        public SeasonView {
            Objects.requireNonNull(season, "season");
            if (year < 1L) {
                throw new IllegalArgumentException("Year must be >= 1: " + year);
            }
        }

        public static SeasonView ofDate(CalendarDate date) {
            Objects.requireNonNull(date, "date");
            return new SeasonView(date.season(), date.year());
        }

        public boolean canGoPrevious() {
            return year > 1L || season != Season.SPRING;
        }

        public SeasonView previous() {
            if (!canGoPrevious()) {
                return this;
            }
            if (season == Season.SPRING) {
                return new SeasonView(Season.WINTER, year - 1L);
            }
            return new SeasonView(Season.values()[season.ordinal() - 1], year);
        }

        public SeasonView next() {
            if (season == Season.WINTER) {
                return new SeasonView(Season.SPRING, year + 1L);
            }
            return new SeasonView(Season.values()[season.ordinal() + 1], year);
        }
    }

    public enum MarkerKind {
        PLAYER_BIRTHDAY,
        FESTIVAL,
        NPC_BIRTHDAY
    }

    public record CalendarMarker(MarkerKind kind, @Nullable Identifier sourceId, String labelKey) {
        public CalendarMarker {
            Objects.requireNonNull(kind, "kind");
            if (labelKey == null || labelKey.isBlank()) {
                throw new IllegalArgumentException("labelKey must not be blank");
            }
        }
    }

    public record DayCell(
            int day,
            CalendarDate date,
            int column,
            int row,
            boolean isToday,
            List<CalendarMarker> markers
    ) {
        public DayCell {
            Objects.requireNonNull(date, "date");
            markers = List.copyOf(Objects.requireNonNull(markers, "markers"));
        }
    }
}
