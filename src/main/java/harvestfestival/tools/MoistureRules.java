package harvestfestival.tools;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.resources.Identifier;

import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.neoforge.event.AddServerReloadListenersEvent;

public final class MoistureRules extends SimplePreparableReloadListener<Boolean> {
    public static final MoistureRules INSTANCE = new MoistureRules();
    public static final Identifier RESOURCE = Identifier.parse("harvestfestival:tools/moisture.json");
    private volatile boolean disableVanillaMoisture = true;

    public static void register(AddServerReloadListenersEvent event) {
        event.addListener(Identifier.parse("harvestfestival:moisture"), INSTANCE);
    }

    public boolean disablesVanillaMoisture() { return disableVanillaMoisture; }

    public static boolean parse(JsonObject json) {
        var value = json.get("disable_vanilla_moisture");
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isBoolean())
            throw new IllegalArgumentException("disable_vanilla_moisture must be boolean");
        return value.getAsBoolean();
    }

    @Override protected Boolean prepare(ResourceManager manager, ProfilerFiller profiler) {
        try (var reader = manager.getResourceOrThrow(RESOURCE).openAsReader()) {
            return parse(JsonParser.parseReader(reader).getAsJsonObject());
        } catch (Exception failure) { throw new IllegalArgumentException("Invalid " + RESOURCE, failure); }
    }

    @Override protected void apply(Boolean settings, ResourceManager manager, ProfilerFiller profiler) {
        disableVanillaMoisture = settings;
    }

    public void reset() { disableVanillaMoisture = true; }
}

