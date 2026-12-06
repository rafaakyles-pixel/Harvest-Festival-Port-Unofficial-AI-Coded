package harvestfestival.calendar;

import java.util.Locale;
import net.minecraft.core.Holder;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.clock.WorldClock;
import net.minecraft.world.clock.WorldClocks;

public final class WorldCalendar {
    private WorldCalendar() {}

    private static Holder<WorldClock> clock(MinecraftServer server) {
        return server.registryAccess().getOrThrow(WorldClocks.OVERWORLD);
    }

    public static long ticks(MinecraftServer server) {
        return server.clockManager().getTotalTicks(clock(server));
    }

    /** Returns the Harvest Festival time of day (0..23999), where 0 = 00:00 and 6000 = 06:00. */
    public static long timeOfDay(long worldTicks) {
        return Math.floorMod(worldTicks + 6000L, CalendarDate.TICKS_PER_DAY);
    }

    public static long timeOfDay(MinecraftServer server) {
        return timeOfDay(ticks(server));
    }

    public static CalendarDate get(MinecraftServer server) {
        return CalendarDate.fromTicks(ticks(server));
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
        long normalized = Math.floorMod(hfTimeOfDay, CalendarDate.TICKS_PER_DAY);
        int hours = (int) (normalized / 1000L);
        int minutes = (int) ((normalized % 1000L) * 60L / 1000L);
        return String.format(Locale.ROOT, "%02d:%02d", hours, minutes);
    }

    public static void prepareNextDay(MinecraftServer server) {
        long start = get(server).startTicks();
        // Match /hf newDay: stop one tick before the next day and let the clock advance.
        long lastTick = Math.addExact(start, CalendarDate.TICKS_PER_DAY - 1);
        server.clockManager().setTotalTicks(clock(server), lastTick);
    }
}