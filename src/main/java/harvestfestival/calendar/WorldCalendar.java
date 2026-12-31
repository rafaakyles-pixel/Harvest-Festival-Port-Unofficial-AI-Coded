package harvestfestival.calendar;

import java.util.Locale;
import net.minecraft.core.Holder;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.clock.WorldClock;
import net.minecraft.world.clock.WorldClocks;
import net.minecraft.world.level.Level;

public final class WorldCalendar {
    private WorldCalendar() {}

    private static Holder<WorldClock> clock(MinecraftServer server) {
        return server.registryAccess().getOrThrow(WorldClocks.OVERWORLD);
    }

    public static long ticks(MinecraftServer server) {
        return server.clockManager().getTotalTicks(clock(server));
    }

    /** Returns the synchronized Overworld clock ticks from either server or client level. */
    public static long ticks(Level level) {
        return level.getOverworldClockTime();
    }

    /** Returns the Harvest Festival time of day (0..23999), where 0 = 00:00 and 6000 = 06:00. */
    public static long timeOfDay(long worldTicks) {
        return Math.floorMod(worldTicks + 6000L, CalendarDate.TICKS_PER_DAY);
    }

    public static long timeOfDay(MinecraftServer server) {
        return timeOfDay(ticks(server));
    }

    public static long timeOfDay(Level level) {
        return timeOfDay(ticks(level));
    }

    public static CalendarDate get(MinecraftServer server) {
        return CalendarDate.fromTicks(ticks(server), ClockRules.INSTANCE.daysPerSeason());
    }

    public static CalendarDate get(Level level) {
        int daysPerSeason = level.isClientSide()
                ? ClockRules.clientDaysPerSeason()
                : ClockRules.INSTANCE.daysPerSeason();
        return CalendarDate.fromTicks(ticks(level), daysPerSeason);
    }

    public static void set(MinecraftServer server, CalendarDate date) {
        server.clockManager().setTotalTicks(clock(server), date.atTimeOfDay(ticks(server)));
        DailyUpdates.rebase(server);
    }

    public static long ticksForTimeOfDay(CalendarDate date, long hfTimeOfDay) {
        long normalizedHf = Math.floorMod(hfTimeOfDay, CalendarDate.TICKS_PER_DAY);
        long dayOffset = Math.floorMod(normalizedHf - 6000L, CalendarDate.TICKS_PER_DAY);
        return Math.addExact(date.startTicks(), dayOffset);
    }

    public static void setTimeOfDay(MinecraftServer server, long hfTimeOfDay) {
        server.clockManager().setTotalTicks(clock(server), ticksForTimeOfDay(get(server), hfTimeOfDay));
        DailyUpdates.rebase(server);
    }

    public static void addTicks(MinecraftServer server, long delta) {
        long target = Math.addExact(ticks(server), delta);
        if (target < 0L) {
            throw new ArithmeticException("World clock ticks cannot be negative");
        }
        server.clockManager().setTotalTicks(clock(server), target);
    }

    public static String formatTimeOfDay(long hfTimeOfDay) {
        return formatTimeOfDay(hfTimeOfDay, true);
    }

    /** Formats a Harvest Festival time of day (0..23999) in 24h (HH:MM) or 12h (HH:MMAM/PM) notation. */
    public static String formatTimeOfDay(long hfTimeOfDay, boolean clock24h) {
        long normalized = Math.floorMod(hfTimeOfDay, CalendarDate.TICKS_PER_DAY);
        int hour = (int) (normalized / 1000L);
        int minute = (int) ((normalized % 1000L) * 60L / 1000L);
        if (clock24h) {
            return String.format(Locale.ROOT, "%02d:%02d", hour, minute);
        }
        boolean pm = hour >= 12;
        int displayHour = hour % 12;
        if (displayHour == 0) {
            displayHour = 12;
        }
        return String.format(Locale.ROOT, "%02d:%02d%s", displayHour, minute, pm ? "PM" : "AM");
    }

    public static void prepareNextDay(MinecraftServer server) {
        long start = get(server).startTicks();
        // Match /hf newDay: stop one tick before the next day and let the clock advance.
        long lastTick = Math.addExact(start, CalendarDate.TICKS_PER_DAY - 1);
        server.clockManager().setTotalTicks(clock(server), lastTick);
    }

    /** Returns the tick immediately before Spring 1 of {@code current.year() + 1}. */
    public static long nextNewYearEveLastTick(CalendarDate current) {
        CalendarDate nextNewYear = CalendarDate.of(1, Season.SPRING, current.year() + 1L, current.daysPerSeason());
        return Math.subtractExact(nextNewYear.startTicks(), 1L);
    }

    /** Sets the Overworld clock without rebasing DailyUpdates so the next tick triggers NewDayEvent naturally. */
    public static void setTicksWithoutRebase(MinecraftServer server, long ticks) {
        server.clockManager().setTotalTicks(clock(server), Math.max(0L, ticks));
    }
}