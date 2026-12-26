package harvestfestival.calendar;

import java.time.DayOfWeek;
import java.util.Objects;

public record CalendarDate(long elapsedDays, int daysPerSeason) {
    public static final int DAYS_PER_SEASON = 30;
    public static final int MIN_DAYS_PER_SEASON = 30;
    public static final int MAX_DAYS_PER_SEASON = 3000;
    public static final int DAYS_PER_YEAR = DAYS_PER_SEASON * 4;
    public static final long TICKS_PER_DAY = 24000L;

    public CalendarDate(long elapsedDays) {
        this(elapsedDays, DAYS_PER_SEASON);
    }

    public CalendarDate {
        if (daysPerSeason < MIN_DAYS_PER_SEASON || daysPerSeason > MAX_DAYS_PER_SEASON) {
            throw new IllegalArgumentException("Days per season must be in "
                    + MIN_DAYS_PER_SEASON + ".." + MAX_DAYS_PER_SEASON + ": " + daysPerSeason);
        }
        if (elapsedDays < 0 || elapsedDays > Long.MAX_VALUE / TICKS_PER_DAY) {
            throw new IllegalArgumentException("Date is outside the world clock range");
        }
    }

    public int daysPerYear() {
        return daysPerSeason * 4;
    }

    /** Maps a base annual day (1..30) proportionally into a season of {@code daysPerSeason} days (30..3000). */
    public static int scaleDay(int baseDay, int daysPerSeason) {
        if (baseDay < 1 || baseDay > DAYS_PER_SEASON) {
            throw new IllegalArgumentException("Base day out of range: " + baseDay);
        }
        if (daysPerSeason < MIN_DAYS_PER_SEASON || daysPerSeason > MAX_DAYS_PER_SEASON) {
            throw new IllegalArgumentException("Days per season must be in "
                    + MIN_DAYS_PER_SEASON + ".." + MAX_DAYS_PER_SEASON + ": " + daysPerSeason);
        }
        if (daysPerSeason == DAYS_PER_SEASON || baseDay == 1) {
            return baseDay;
        }
        if (baseDay == DAYS_PER_SEASON) {
            return daysPerSeason;
        }
        return (int) Math.clamp(
                Math.round(((baseDay - 1) * (double) (daysPerSeason - 1)) / (DAYS_PER_SEASON - 1)) + 1L,
                1L,
                daysPerSeason);
    }

    /** Maps a scaled day (1..daysPerSeason) back to the closest base annual day (1..30). */
    public static int unscaleDay(int scaledDay, int daysPerSeason) {
        if (daysPerSeason < MIN_DAYS_PER_SEASON || daysPerSeason > MAX_DAYS_PER_SEASON) {
            throw new IllegalArgumentException("Days per season must be in "
                    + MIN_DAYS_PER_SEASON + ".." + MAX_DAYS_PER_SEASON + ": " + daysPerSeason);
        }
        if (scaledDay < 1 || scaledDay > daysPerSeason) {
            throw new IllegalArgumentException("Scaled day out of range: " + scaledDay);
        }
        if (daysPerSeason == DAYS_PER_SEASON || scaledDay == 1) {
            return scaledDay;
        }
        if (scaledDay == daysPerSeason) {
            return DAYS_PER_SEASON;
        }
        return (int) Math.clamp(
                Math.round(((scaledDay - 1) * (double) (DAYS_PER_SEASON - 1)) / (daysPerSeason - 1)) + 1L,
                1L,
                DAYS_PER_SEASON);
    }

    public static CalendarDate fromTicks(long ticks) {
        return fromTicks(ticks, DAYS_PER_SEASON);
    }

    public static CalendarDate fromTicks(long ticks, int daysPerSeason) {
        return new CalendarDate(Math.max(0L, ticks) / TICKS_PER_DAY, daysPerSeason);
    }

    public static CalendarDate of(int day, Season season, long year) {
        return of(day, season, year, DAYS_PER_SEASON);
    }

    public static CalendarDate of(int day, Season season, long year, int daysPerSeason) {
        Objects.requireNonNull(season);
        if (daysPerSeason < MIN_DAYS_PER_SEASON || daysPerSeason > MAX_DAYS_PER_SEASON) {
            throw new IllegalArgumentException("Days per season must be in "
                    + MIN_DAYS_PER_SEASON + ".." + MAX_DAYS_PER_SEASON + ": " + daysPerSeason);
        }
        if (day < 1 || day > daysPerSeason || year < 1) {
            throw new IllegalArgumentException("Invalid calendar date");
        }
        long daysPerYear = (long) daysPerSeason * 4L;
        long days = Math.addExact(Math.multiplyExact(year - 1, daysPerYear),
                (long) season.ordinal() * daysPerSeason + day - 1);
        return new CalendarDate(days, daysPerSeason);
    }

    public int day() {
        return (int) (elapsedDays % daysPerSeason) + 1;
    }

    public Season season() {
        return Season.values()[(int) (elapsedDays / daysPerSeason % 4)];
    }

    public long year() {
        return elapsedDays / daysPerYear() + 1;
    }

    public DayOfWeek weekday() {
        // The original calendar starts on Monday (totalDays = 1).
        return DayOfWeek.of((int) (elapsedDays % 7) + 1);
    }

    public long startTicks() {
        return elapsedDays * TICKS_PER_DAY;
    }

    public long atTimeOfDay(long previousTicks) {
        return Math.addExact(startTicks(), Math.floorMod(previousTicks, TICKS_PER_DAY));
    }
}