package harvestfestival.buildings;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.Strictness;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.JsonOps;
import harvestfestival.core.HfCore;
import java.io.IOException;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.neoforge.event.AddServerReloadListenersEvent;

/** Reloadable datapack registry for festival ground overlays in data/<namespace>/festival_overlays/*.json. */
public final class FestivalOverlayRegistry
        extends SimplePreparableReloadListener<Map<Identifier, FestivalOverlayDefinition>> {
    public static final FestivalOverlayRegistry INSTANCE = new FestivalOverlayRegistry();
    public static final Identifier NONE_ID = Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "none");
    private static final String DIRECTORY = "festival_overlays";
    private static final Gson JSON = new GsonBuilder().setStrictness(Strictness.STRICT).create();
    private volatile Map<Identifier, FestivalOverlayDefinition> active = Map.of();

    private FestivalOverlayRegistry() {}

    public static void register(AddServerReloadListenersEvent event) {
        event.addListener(Identifier.fromNamespaceAndPath(HfCore.MOD_ID, DIRECTORY), INSTANCE);
    }

    @Override
    protected Map<Identifier, FestivalOverlayDefinition> prepare(ResourceManager manager, ProfilerFiller profiler) {
        return read(
                manager.listResources(DIRECTORY, id -> id.getPath().endsWith(".json")),
                message -> LogUtils.getLogger().warn(message));
    }

    static Map<Identifier, FestivalOverlayDefinition> read(
            Map<Identifier, Resource> resources, Consumer<String> warn) {
        Map<Identifier, FestivalOverlayDefinition> loaded = new LinkedHashMap<>();
        var sortedEntries = resources.entrySet().stream()
                .sorted(Map.Entry.comparingByKey(Comparator.comparing(Identifier::toString)))
                .toList();
        for (var entry : sortedEntries) {
            try (var reader = entry.getValue().openAsReader()) {
                JsonObject json = JSON.fromJson(reader, JsonObject.class);
                if (json == null) {
                    throw new IllegalArgumentException("empty JSON");
                }
                FestivalOverlayDefinition def =
                        FestivalOverlayDefinition.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
                if (loaded.containsKey(def.festivalId())) {
                    warn.accept("Ignoring duplicate festival overlay " + def.festivalId()
                            + " from " + entry.getKey());
                    continue;
                }
                loaded.put(def.festivalId(), def);
            } catch (IOException | RuntimeException ex) {
                warn.accept("Ignoring festival overlay " + entry.getKey() + ": " + ex.getMessage());
            }
        }
        return Collections.unmodifiableMap(loaded);
    }

    @Override
    protected void apply(
            Map<Identifier, FestivalOverlayDefinition> definitions,
            ResourceManager manager,
            ProfilerFiller profiler) {
        this.active = Map.copyOf(definitions);
    }

    void applyForTest(Map<Identifier, FestivalOverlayDefinition> definitions) {
        this.active = definitions == null ? Map.of() : Map.copyOf(definitions);
    }

    public Optional<FestivalOverlayDefinition> get(Identifier festivalId) {
        return festivalId == null ? Optional.empty() : Optional.ofNullable(active.get(festivalId));
    }

    public Collection<FestivalOverlayDefinition> all() {
        return active.values();
    }

    public Set<Identifier> ids() {
        return active.keySet();
    }
}
