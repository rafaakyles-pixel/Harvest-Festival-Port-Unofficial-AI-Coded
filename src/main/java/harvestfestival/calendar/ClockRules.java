package harvestfestival.calendar;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.neoforge.event.AddServerReloadListenersEvent;

public final class ClockRules extends SimplePreparableReloadListener<Boolean> {
    public static final ClockRules INSTANCE = new ClockRules();
    public static final Identifier RESOURCE = Identifier.parse("harvestfestival:calendar/clock.json");
    private volatile boolean stopWhenEmpty;

    public static void register(AddServerReloadListenersEvent event) {
        event.addListener(Identifier.parse("harvestfestival:clock"), INSTANCE);
    }

    public static boolean blocked(boolean enabled, int players) {
        return enabled && players == 0;
    }

    public static boolean blocked(MinecraftServer server) {
        return server != null && blocked(INSTANCE.stopWhenEmpty, server.getPlayerList().getPlayerCount());
    }

    public static boolean parse(JsonObject json) {
        var value = json.get("stop_when_empty");
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isBoolean())
            throw new IllegalArgumentException("stop_when_empty must be boolean");
        return value.getAsBoolean();
    }

    @Override protected Boolean prepare(ResourceManager manager, ProfilerFiller profiler) {
        try (var reader = manager.getResourceOrThrow(RESOURCE).openAsReader()) {
            return parse(JsonParser.parseReader(reader).getAsJsonObject());
        } catch (Exception failure) { throw new IllegalArgumentException("Invalid " + RESOURCE, failure); }
    }

    @Override protected void apply(Boolean settings, ResourceManager manager, ProfilerFiller profiler) {
        stopWhenEmpty = settings;
    }

    public void reset() { stopWhenEmpty = false; }
}
