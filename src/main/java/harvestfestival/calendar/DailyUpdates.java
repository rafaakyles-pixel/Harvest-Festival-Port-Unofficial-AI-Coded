package harvestfestival.calendar;

import com.mojang.logging.LogUtils;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.server.MinecraftServer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

public final class DailyUpdates {
    private static final Map<MinecraftServer, DailyTransition> TRACKERS = new IdentityHashMap<>();

    private DailyUpdates() {}

    public static void beforeTick(ServerTickEvent.Pre event) {
        TRACKERS.computeIfAbsent(event.getServer(), ignored -> new DailyTransition())
                .begin(WorldCalendar.ticks(event.getServer()), ClockRules.INSTANCE.daysPerSeason());
    }

    public static void afterTick(ServerTickEvent.Post event) {
        var tracker = TRACKERS.get(event.getServer());
        if (tracker == null || ClockRules.blocked(event.getServer())) return;
        tracker.finish(WorldCalendar.ticks(event.getServer()), ClockRules.INSTANCE.daysPerSeason()).ifPresent(change -> {
            long cycle = event.getServer().overworld().getDataStorage().computeIfAbsent(DailyCycleData.TYPE).next();
            NeoForge.EVENT_BUS.post(new NewDayEvent(event.getServer(), change.previous(), change.current(), cycle));
            LogUtils.getLogger().info("Harvest Festival daily update: {} -> {}", change.previous(), change.current());
        });
    }

    public static void rebase(MinecraftServer server) {
        var tracker = TRACKERS.get(server);
        if (tracker != null) tracker.begin(WorldCalendar.ticks(server), ClockRules.INSTANCE.daysPerSeason());
    }

    public static void rebaseAll() {
        int daysPerSeason = ClockRules.INSTANCE.daysPerSeason();
        TRACKERS.forEach((server, tracker) -> tracker.begin(WorldCalendar.ticks(server), daysPerSeason));
    }

    public static void stopped(ServerStoppedEvent event) {
        TRACKERS.remove(event.getServer());
        ClockRules.INSTANCE.reset();
    }
}
