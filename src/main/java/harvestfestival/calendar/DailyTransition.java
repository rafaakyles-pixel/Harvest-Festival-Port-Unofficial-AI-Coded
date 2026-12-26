package harvestfestival.calendar;

import java.util.Optional;

public final class DailyTransition {
    private CalendarDate baseline;

    public void begin(long ticks) {
        begin(ticks, CalendarDate.DAYS_PER_SEASON);
    }

    public void begin(long ticks, int daysPerSeason) {
        baseline = CalendarDate.fromTicks(ticks, daysPerSeason);
    }

    public Optional<Change> finish(long ticks) {
        return finish(ticks, CalendarDate.DAYS_PER_SEASON);
    }

    public Optional<Change> finish(long ticks, int daysPerSeason) {
        CalendarDate previous = baseline;
        baseline = null;
        CalendarDate current = CalendarDate.fromTicks(ticks, daysPerSeason);
        if (previous == null || current.elapsedDays() <= previous.elapsedDays()) {
            return Optional.empty();
        }
        return Optional.of(new Change(previous, current));
    }

    public record Change(CalendarDate previous, CalendarDate current) {}
}