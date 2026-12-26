package harvestfestival.calendar;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.neoforge.event.AddServerReloadListenersEvent;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.network.PacketDistributor;

public final class ClockRules extends SimplePreparableReloadListener<ClockRules.Settings> {
    public static final ClockRules INSTANCE = new ClockRules();
    public static final Identifier RESOURCE = Identifier.parse("harvestfestival:calendar/clock.json");
    public static final Settings DEFAULT = new Settings(false, CalendarDate.DAYS_PER_SEASON);

    private volatile Settings active = DEFAULT;
    private static volatile int clientDaysPerSeason = CalendarDate.DAYS_PER_SEASON;

    public record Settings(boolean stopWhenEmpty, int daysPerSeason) {
        public Settings {
            if (daysPerSeason < CalendarDate.MIN_DAYS_PER_SEASON || daysPerSeason > CalendarDate.MAX_DAYS_PER_SEASON) {
                throw new IllegalArgumentException("days_per_season must be in "
                        + CalendarDate.MIN_DAYS_PER_SEASON + ".." + CalendarDate.MAX_DAYS_PER_SEASON + ": " + daysPerSeason);
            }
        }
    }

    public record Snapshot(int daysPerSeason) implements CustomPacketPayload {
        public static final Type<Snapshot> TYPE = new Type<>(Identifier.parse("harvestfestival:clock"));
        public static final StreamCodec<ByteBuf, Snapshot> STREAM_CODEC =
                ByteBufCodecs.VAR_INT.map(Snapshot::new, Snapshot::daysPerSeason);

        public Snapshot {
            if (daysPerSeason < CalendarDate.MIN_DAYS_PER_SEASON || daysPerSeason > CalendarDate.MAX_DAYS_PER_SEASON) {
                throw new IllegalArgumentException("days_per_season must be in "
                        + CalendarDate.MIN_DAYS_PER_SEASON + ".." + CalendarDate.MAX_DAYS_PER_SEASON + ": " + daysPerSeason);
            }
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public static void register(AddServerReloadListenersEvent event) {
        event.addListener(Identifier.parse("harvestfestival:clock"), INSTANCE);
    }

    public static void onDatapackSync(OnDatapackSyncEvent event) {
        var snapshot = new Snapshot(INSTANCE.daysPerSeason());
        event.getRelevantPlayers().forEach(player -> PacketDistributor.sendToPlayer(player, snapshot));
    }

    public Settings active() {
        return active;
    }

    public int daysPerSeason() {
        return active.daysPerSeason();
    }

    public static int clientDaysPerSeason() {
        return clientDaysPerSeason;
    }

    public static void applyClientSnapshot(Snapshot snapshot) {
        clientDaysPerSeason = snapshot.daysPerSeason();
    }

    public static void clearClient() {
        clientDaysPerSeason = CalendarDate.DAYS_PER_SEASON;
    }

    public static boolean blocked(boolean enabled, int players) {
        return enabled && players == 0;
    }

    public static boolean blocked(MinecraftServer server) {
        return server != null && blocked(INSTANCE.active.stopWhenEmpty(), server.getPlayerList().getPlayerCount());
    }

    public static Settings parse(JsonObject json) {
        var value = json.get("stop_when_empty");
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isBoolean())
            throw new IllegalArgumentException("stop_when_empty must be boolean");
        int daysPerSeason = CalendarDate.DAYS_PER_SEASON;
        if (json.has("days_per_season")) {
            var days = json.get("days_per_season");
            if (days == null || !days.isJsonPrimitive() || !days.getAsJsonPrimitive().isNumber())
                throw new IllegalArgumentException("days_per_season must be an integer");
            try {
                daysPerSeason = days.getAsBigDecimal().intValueExact();
            } catch (ArithmeticException failure) {
                throw new IllegalArgumentException("days_per_season must be an integer", failure);
            }
            if (daysPerSeason < CalendarDate.MIN_DAYS_PER_SEASON || daysPerSeason > CalendarDate.MAX_DAYS_PER_SEASON)
                throw new IllegalArgumentException("days_per_season must be in "
                        + CalendarDate.MIN_DAYS_PER_SEASON + ".." + CalendarDate.MAX_DAYS_PER_SEASON);
        }
        return new Settings(value.getAsBoolean(), daysPerSeason);
    }

    @Override
    protected Settings prepare(ResourceManager manager, ProfilerFiller profiler) {
        try (var reader = manager.getResourceOrThrow(RESOURCE).openAsReader()) {
            return parse(JsonParser.parseReader(reader).getAsJsonObject());
        } catch (Exception failure) {
            throw new IllegalArgumentException("Invalid " + RESOURCE, failure);
        }
    }

    @Override
    protected void apply(Settings settings, ResourceManager manager, ProfilerFiller profiler) {
        active = settings;
        DailyUpdates.rebaseAll();
    }

    public void reset() {
        active = DEFAULT;
    }
}
