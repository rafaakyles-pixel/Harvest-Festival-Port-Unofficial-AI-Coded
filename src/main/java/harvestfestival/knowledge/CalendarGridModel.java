package harvestfestival.knowledge;

import harvestfestival.calendar.CalendarDate;
import harvestfestival.calendar.Season;
import java.time.DayOfWeek;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/** Pure calendar grid layout, season navigation, and per-day event aggregation rules. */
public final class CalendarGridModel {
    public static final int MAX_ROWS_PER_PAGE = 6;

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
        return rowCount(season, year, CalendarDate.DAYS_PER_SEASON);
    }

    public static int rowCount(Season season, long year, int daysPerSeason) {
        CalendarDate firstDay = CalendarDate.of(1, season, year, daysPerSeason);
        return (columnIndex(firstDay.weekday()) + daysPerSeason + 6) / 7;
    }

    public static int pageCount(Season season, long year, int daysPerSeason) {
        int totalRows = rowCount(season, year, daysPerSeason);
        return Math.max(1, (totalRows + MAX_ROWS_PER_PAGE - 1) / MAX_ROWS_PER_PAGE);
    }

    public static int pageForDay(Season season, long year, int daysPerSeason, int day) {
        Objects.requireNonNull(season, "season");
        if (daysPerSeason < CalendarDate.MIN_DAYS_PER_SEASON || daysPerSeason > CalendarDate.MAX_DAYS_PER_SEASON) {
            throw new IllegalArgumentException("Days per season must be in "
                    + CalendarDate.MIN_DAYS_PER_SEASON + ".." + CalendarDate.MAX_DAYS_PER_SEASON + ": " + daysPerSeason);
        }
        if (day < 1 || day > daysPerSeason) {
            throw new IllegalArgumentException("Day out of range: " + day);
        }
        int startColumn = columnIndex(CalendarDate.of(1, season, year, daysPerSeason).weekday());
        int globalRow = (startColumn + day - 1) / 7;
        return globalRow / MAX_ROWS_PER_PAGE;
    }

    public static int initialPage(SeasonView view, CalendarDate today) {
        Objects.requireNonNull(view, "view");
        Objects.requireNonNull(today, "today");
        if (SeasonView.ofDate(today).equals(view)) {
            return pageForDay(view.season(), view.year(), today.daysPerSeason(), today.day());
        }
        return 0;
    }

    public static GridPage buildPage(SeasonView view, CalendarSnapshot snapshot, int pageIndex) {
        Objects.requireNonNull(view, "view");
        Objects.requireNonNull(snapshot, "snapshot");
        List<DayCell> monthCells = buildMonth(view, snapshot);
        int totalRows = rowCount(view.season(), view.year(), snapshot.currentDate().daysPerSeason());
        return slicePage(monthCells, totalRows, pageIndex);
    }

    public static GridPage slicePage(List<DayCell> monthCells, int totalRows, int pageIndex) {
        Objects.requireNonNull(monthCells, "monthCells");
        if (monthCells.isEmpty()) {
            throw new IllegalArgumentException("monthCells must not be empty");
        }
        if (totalRows < 1) {
            throw new IllegalArgumentException("totalRows must be >= 1: " + totalRows);
        }
        int pages = Math.max(1, (totalRows + MAX_ROWS_PER_PAGE - 1) / MAX_ROWS_PER_PAGE);
        int clampedPage = Math.clamp(pageIndex, 0, pages - 1);
        int startRow = clampedPage * MAX_ROWS_PER_PAGE;
        int endRowExclusive = Math.min(totalRows, startRow + MAX_ROWS_PER_PAGE);

        List<DayCell> pageCells = new ArrayList<>();
        for (DayCell cell : monthCells) {
            if (cell.row() >= startRow && cell.row() < endRowExclusive) {
                pageCells.add(new DayCell(
                        cell.day(),
                        cell.date(),
                        cell.column(),
                        cell.row() - startRow,
                        cell.isToday(),
                        cell.markers()));
            }
        }
        return new GridPage(
                clampedPage,
                pages,
                endRowExclusive - startRow,
                pageCells.getFirst().day(),
                pageCells.getLast().day(),
                pageCells);
    }

    public static List<DayCell> buildMonth(SeasonView view, CalendarSnapshot snapshot) {
        Objects.requireNonNull(view, "view");
        Objects.requireNonNull(snapshot, "snapshot");

        int daysPerSeason = snapshot.currentDate().daysPerSeason();
        List<DayCell> cells = new ArrayList<>(daysPerSeason);
        int currentRow = 0;
        for (int day = 1; day <= daysPerSeason; day++) {
            CalendarDate date = CalendarDate.of(day, view.season(), view.year(), daysPerSeason);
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

    public static EventSlotStyle slotStyleFor(CalendarMarker marker) {
        Objects.requireNonNull(marker, "marker");
        return switch (marker.kind()) {
            case PLAYER_BIRTHDAY, NPC_BIRTHDAY -> EventSlotStyle.BIRTHDAY;
            case FESTIVAL -> {
                String path = marker.sourceId() == null ? "" : marker.sourceId().getPath();
                yield switch (path) {
                    case "new_years", "sheep" -> EventSlotStyle.FLOWER;
                    case "cooking", "chicken", "harvest" -> EventSlotStyle.HARVEST;
                    case "cow" -> EventSlotStyle.FISH;
                    case "starry_night", "new_years_eve" -> EventSlotStyle.WINTER;
                    default -> EventSlotStyle.FLOWER;
                };
            }
        };
    }

    public static String badgeNameFor(CalendarMarker marker) {
        Objects.requireNonNull(marker, "marker");
        return switch (marker.kind()) {
            case PLAYER_BIRTHDAY -> "badge_player_birthday";
            case NPC_BIRTHDAY -> "badge_birthday";
            case FESTIVAL -> {
                String path = marker.sourceId() == null ? "" : marker.sourceId().getPath();
                yield switch (path) {
                    case "new_years" -> "badge_new_years";
                    case "cooking" -> "badge_cooking";
                    case "chicken" -> "badge_chicken";
                    case "cow" -> "badge_cow";
                    case "harvest" -> "badge_harvest";
                    case "sheep" -> "badge_sheep";
                    case "starry_night" -> "badge_winter";
                    case "new_years_eve" -> "badge_new_years_eve";
                    default -> "badge_flower";
                };
            }
        };
    }

    public static String iconNameFor(CalendarMarker marker) {
        Objects.requireNonNull(marker, "marker");
        return switch (marker.kind()) {
            case PLAYER_BIRTHDAY -> "icon_player_birthday";
            case NPC_BIRTHDAY -> "icon_birthday";
            case FESTIVAL -> {
                String path = marker.sourceId() == null ? "" : marker.sourceId().getPath();
                yield switch (path) {
                    case "new_years" -> "icon_new_years";
                    case "cooking" -> "icon_cooking";
                    case "chicken" -> "icon_chicken";
                    case "cow" -> "icon_cow";
                    case "harvest" -> "icon_harvest";
                    case "sheep" -> "icon_sheep";
                    case "starry_night" -> "icon_winter";
                    case "new_years_eve" -> "icon_new_years_eve";
                    default -> "icon_flower";
                };
            }
        };
    }

    private static int markerPriority(CalendarMarker marker) {
        return switch (marker.kind()) {
            case FESTIVAL -> 0;
            case PLAYER_BIRTHDAY -> 1;
            case NPC_BIRTHDAY -> 2;
        };
    }

    public static Optional<CalendarMarker> primaryMarker(DayCell cell) {
        Objects.requireNonNull(cell, "cell");
        return cell.markers().stream()
                .min(Comparator.comparingInt(CalendarGridModel::markerPriority));
    }

    public static boolean hasTooltip(DayCell cell) {
        Objects.requireNonNull(cell, "cell");
        return !cell.markers().isEmpty();
    }

    /** Computes a ping-pong horizontal scroll offset in pixels for overflowing sidebar event labels. */
    public static int marqueeOffset(int textWidth, int maxWidth, double elapsedSeconds) {
        if (textWidth <= maxWidth || maxWidth <= 0) {
            return 0;
        }
        int overflow = textWidth - maxWidth;
        double pauseSeconds = 1.4;
        double speedPxPerSec = 22.0;
        double scrollDuration = Math.max(0.5, overflow / speedPxPerSec);
        double totalCycle = (2.0 * pauseSeconds) + (2.0 * scrollDuration);
        double t = Math.max(0.0, elapsedSeconds) % totalCycle;

        double raw;
        if (t < pauseSeconds) {
            raw = 0.0;
        } else if (t < pauseSeconds + scrollDuration) {
            raw = ((t - pauseSeconds) / scrollDuration) * overflow;
        } else if (t < (2.0 * pauseSeconds) + scrollDuration) {
            raw = overflow;
        } else {
            double backElapsed = t - ((2.0 * pauseSeconds) + scrollDuration);
            raw = overflow * (1.0 - (backElapsed / scrollDuration));
        }
        return Math.clamp((int) Math.round(raw), 0, overflow);
    }

    public static List<SeasonEvent> collectSeasonEvents(SeasonView view, CalendarSnapshot snapshot) {
        Objects.requireNonNull(view, "view");
        Objects.requireNonNull(snapshot, "snapshot");
        return collectSeasonEvents(buildMonth(view, snapshot));
    }

    public static List<SeasonEvent> collectSeasonEvents(List<DayCell> monthCells) {
        Objects.requireNonNull(monthCells, "monthCells");
        List<SeasonEvent> events = new ArrayList<>();
        for (DayCell cell : monthCells) {
            if (cell.markers().isEmpty()) {
                continue;
            }
            cell.markers().stream()
                    .sorted(Comparator.comparingInt(CalendarGridModel::markerPriority))
                    .forEach(marker -> events.add(new SeasonEvent(
                            cell.day(),
                            marker,
                            slotStyleFor(marker),
                            badgeNameFor(marker),
                            iconNameFor(marker))));
        }
        return List.copyOf(events);
    }

    private static List<CalendarMarker> collectMarkers(Season season, int day, CalendarSnapshot snapshot) {
        int daysPerSeason = snapshot.currentDate().daysPerSeason();
        List<CalendarMarker> markers = new ArrayList<>();
        snapshot.playerBirthday().ifPresent(birthday -> {
            if (birthday.season() == season && birthday.dayFor(daysPerSeason) == day) {
                markers.add(new CalendarMarker(
                        MarkerKind.PLAYER_BIRTHDAY,
                        null,
                        "harvestfestival.calendar.tooltip.player_birthday"));
            }
        });
        for (CalendarSnapshot.FestivalEntry festival : snapshot.festivals()) {
            if (festival.season() == season && CalendarDate.scaleDay(festival.day(), daysPerSeason) == day) {
                markers.add(new CalendarMarker(MarkerKind.FESTIVAL, festival.id(), festival.nameKey()));
            }
        }
        for (CalendarSnapshot.NpcBirthdayEntry npcBirthday : snapshot.npcBirthdays()) {
            if (npcBirthday.date().season() == season && npcBirthday.date().dayFor(daysPerSeason) == day) {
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

    public enum EventSlotStyle {
        FLOWER("day_slot_event_flower"),
        FISH("day_slot_event_fish"),
        HARVEST("day_slot_event_harvest"),
        WINTER("day_slot_event_winter"),
        BIRTHDAY("day_slot_event_birthday");

        private final String spriteName;

        EventSlotStyle(String spriteName) {
            this.spriteName = spriteName;
        }

        public String spritePath() {
            return "calendar/slots/" + spriteName;
        }
    }

    public record SeasonEvent(
            int day,
            CalendarMarker marker,
            EventSlotStyle slotStyle,
            String badgeName,
            String iconName
    ) {
        public SeasonEvent {
            if (day < 1 || day > CalendarDate.MAX_DAYS_PER_SEASON) {
                throw new IllegalArgumentException("Day out of range: " + day);
            }
            Objects.requireNonNull(marker, "marker");
            Objects.requireNonNull(slotStyle, "slotStyle");
            if (badgeName == null || badgeName.isBlank()) {
                throw new IllegalArgumentException("badgeName must not be blank");
            }
            if (iconName == null || iconName.isBlank()) {
                throw new IllegalArgumentException("iconName must not be blank");
            }
        }

        public String badgeSpritePath() {
            return "calendar/badges/" + badgeName;
        }

        public String iconSpritePath() {
            return "calendar/icons/" + iconName;
        }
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

    public record GridPage(
            int pageIndex,
            int pageCount,
            int rowCount,
            int firstDay,
            int lastDay,
            List<DayCell> cells
    ) {
        public GridPage {
            if (pageCount < 1) {
                throw new IllegalArgumentException("pageCount must be >= 1: " + pageCount);
            }
            if (pageIndex < 0 || pageIndex >= pageCount) {
                throw new IllegalArgumentException("pageIndex out of range: " + pageIndex + " / " + pageCount);
            }
            if (rowCount < 1 || rowCount > MAX_ROWS_PER_PAGE) {
                throw new IllegalArgumentException("rowCount out of range: " + rowCount);
            }
            Objects.requireNonNull(cells, "cells");
            if (cells.isEmpty()) {
                throw new IllegalArgumentException("cells must not be empty");
            }
            cells = List.copyOf(cells);
            if (firstDay != cells.getFirst().day()) {
                throw new IllegalArgumentException("firstDay mismatch: " + firstDay + " vs " + cells.getFirst().day());
            }
            if (lastDay != cells.getLast().day()) {
                throw new IllegalArgumentException("lastDay mismatch: " + lastDay + " vs " + cells.getLast().day());
            }
        }

        public boolean isPaginated() {
            return pageCount > 1;
        }

        public int visibleRows() {
            return isPaginated() ? MAX_ROWS_PER_PAGE : rowCount;
        }

        public boolean hasPrevious() {
            return pageIndex > 0;
        }

        public boolean hasNext() {
            return pageIndex + 1 < pageCount;
        }
    }
}
