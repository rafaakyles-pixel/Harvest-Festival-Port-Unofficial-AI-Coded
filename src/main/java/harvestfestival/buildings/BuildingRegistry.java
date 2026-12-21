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

/** Reloadable datapack registry for building definitions loaded from data/<namespace>/buildings/*.json. */
public final class BuildingRegistry extends SimplePreparableReloadListener<Map<Identifier, BuildingDefinition>> {
    public static final BuildingRegistry INSTANCE = new BuildingRegistry();
    private static final String DIRECTORY = "buildings";
    private static final Gson JSON = new GsonBuilder().setStrictness(Strictness.STRICT).create();
    private volatile Map<Identifier, BuildingDefinition> active = Map.of();

    private BuildingRegistry() {}

    public static void register(AddServerReloadListenersEvent event) {
        event.addListener(Identifier.fromNamespaceAndPath(HfCore.MOD_ID, DIRECTORY), INSTANCE);
    }

    @Override
    protected Map<Identifier, BuildingDefinition> prepare(ResourceManager manager, ProfilerFiller profiler) {
        return read(
                manager.listResources(DIRECTORY, id -> id.getPath().endsWith(".json")),
                message -> LogUtils.getLogger().warn(message));
    }

    static Map<Identifier, BuildingDefinition> read(Map<Identifier, Resource> resources, Consumer<String> warn) {
        Map<Identifier, BuildingDefinition> loaded = new LinkedHashMap<>();
        var sortedEntries = resources.entrySet().stream()
                .sorted(Map.Entry.comparingByKey(Comparator.comparing(Identifier::toString)))
                .toList();
        for (var entry : sortedEntries) {
            try (var reader = entry.getValue().openAsReader()) {
                JsonObject json = JSON.fromJson(reader, JsonObject.class);
                if (json == null) {
                    throw new IllegalArgumentException("empty JSON");
                }
                BuildingDefinition def = BuildingDefinition.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
                if (loaded.containsKey(def.id())) {
                    warn.accept("Ignoring duplicate building " + def.id() + " from " + entry.getKey());
                    continue;
                }
                loaded.put(def.id(), def);
            } catch (IOException | RuntimeException ex) {
                warn.accept("Ignoring building definition " + entry.getKey() + ": " + ex.getMessage());
            }
        }
        return Collections.unmodifiableMap(loaded);
    }

    @Override
    protected void apply(Map<Identifier, BuildingDefinition> definitions, ResourceManager manager, ProfilerFiller profiler) {
        this.active = Map.copyOf(definitions);
    }

    void applyForTest(Map<Identifier, BuildingDefinition> definitions) {
        this.active = definitions == null ? Map.of() : Map.copyOf(definitions);
    }

    public Optional<BuildingDefinition> get(Identifier id) {
        return id == null ? Optional.empty() : Optional.ofNullable(active.get(id));
    }

    public Optional<BuildingDefinition> resolve(Identifier rawId) {
        if (rawId == null) {
            return Optional.empty();
        }
        Optional<BuildingDefinition> direct = get(rawId);
        if (direct.isPresent()) {
            return direct;
        }
        if ("minecraft".equals(rawId.getNamespace())) {
            return get(Identifier.fromNamespaceAndPath(HfCore.MOD_ID, rawId.getPath()));
        }
        return Optional.empty();
    }

    public Collection<BuildingDefinition> all() {
        return active.values();
    }

    public Set<Identifier> ids() {
        return active.keySet();
    }
}
