package harvestfestival.calendar;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.Strictness;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.JsonOps;
import harvestfestival.core.HfCore;
import java.io.IOException;
import java.util.Collection;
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

/** Reloadable datapack registry for festival definitions. */
public final class FestivalRegistry extends SimplePreparableReloadListener<Map<Identifier, FestivalDefinition>> {
    public static final FestivalRegistry INSTANCE = new FestivalRegistry();
    private static final String DIRECTORY = "festivals";
    private static final Gson JSON = new GsonBuilder().setStrictness(Strictness.STRICT).create();

    private volatile Map<Identifier, FestivalDefinition> active = Map.of();

    private FestivalRegistry() {}

    public static void register(AddServerReloadListenersEvent event) {
        event.addListener(Identifier.fromNamespaceAndPath(HfCore.MOD_ID, DIRECTORY), INSTANCE);
    }

    @Override
    protected Map<Identifier, FestivalDefinition> prepare(ResourceManager manager, ProfilerFiller profiler) {
        return read(
                manager.listResources(DIRECTORY, id -> id.getPath().endsWith(".json")),
                message -> LogUtils.getLogger().warn(message));
    }

    static Map<Identifier, FestivalDefinition> read(
            Map<Identifier, Resource> resources, Consumer<String> warn) {
        Map<Identifier, FestivalDefinition> loaded = new LinkedHashMap<>();
        var sortedEntries = resources.entrySet().stream()
                .sorted(Map.Entry.comparingByKey(Comparator.comparing(Identifier::toString)))
                .toList();
        for (var entry : sortedEntries) {
            try (var reader = entry.getValue().openAsReader()) {
                var json = JSON.fromJson(reader, JsonObject.class);
                if (json == null) {
                    throw new IllegalArgumentException("empty JSON");
                }
                var def = FestivalDefinition.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
                if (loaded.containsKey(def.id())) {
                    warn.accept("Ignoring duplicate festival " + def.id() + " from " + entry.getKey());
                    continue;
                }
                loaded.put(def.id(), def);
            } catch (IOException | RuntimeException ex) {
                warn.accept("Ignoring festival definition " + entry.getKey() + ": " + ex.getMessage());
            }
        }
        return Map.copyOf(loaded);
    }

    @Override
    protected void apply(
            Map<Identifier, FestivalDefinition> definitions,
            ResourceManager manager,
            ProfilerFiller profiler) {
        active = Map.copyOf(definitions);
    }

    public Optional<FestivalDefinition> get(Identifier id) {
        return id == null ? Optional.empty() : Optional.ofNullable(active.get(id));
    }

    public Set<Identifier> ids() {
        return active.keySet();
    }

    public Collection<FestivalDefinition> all() {
        return active.values();
    }

    public Optional<FestivalDefinition> findByDate(CalendarDate date) {
        return findByDate(active, date);
    }

    public Optional<FestivalDefinition> findByLetterDate(CalendarDate date) {
        return findByLetterDate(active, date);
    }

    static Optional<FestivalDefinition> findByDate(
            Map<Identifier, FestivalDefinition> definitions, CalendarDate date) {
        if (date == null) {
            return Optional.empty();
        }
        return definitions.values().stream()
                .filter(def -> def.matches(date))
                .min(Comparator.comparing(def -> def.id().toString()));
    }

    static Optional<FestivalDefinition> findByLetterDate(
            Map<Identifier, FestivalDefinition> definitions, CalendarDate date) {
        if (date == null) {
            return Optional.empty();
        }
        return definitions.values().stream()
                .filter(def -> def.isLetterDay(date))
                .min(Comparator.comparing(def -> def.id().toString()));
    }
}
