package harvestfestival.knowledge;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.Strictness;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.JsonOps;
import harvestfestival.core.HfCore;
import java.io.IOException;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.neoforge.event.AddServerReloadListenersEvent;

/** Reloadable datapack registry for Notebook entries loaded from data/<namespace>/notes/*.json. */
public final class NoteRegistry extends SimplePreparableReloadListener<NoteRegistry.Table> {
    public static final NoteRegistry INSTANCE = new NoteRegistry();
    private static final String DIRECTORY = "notes";
    private static final Gson JSON = new GsonBuilder().setStrictness(Strictness.STRICT).create();
    private volatile Table active = Table.EMPTY;

    private NoteRegistry() {}

    public static void register(AddServerReloadListenersEvent event) {
        event.addListener(Identifier.fromNamespaceAndPath(HfCore.MOD_ID, DIRECTORY), INSTANCE);
    }

    @Override
    protected Table prepare(ResourceManager manager, ProfilerFiller profiler) {
        return read(
                manager.listResources(DIRECTORY, id -> id.getPath().endsWith(".json")),
                message -> LogUtils.getLogger().warn(message));
    }

    static Table read(Map<Identifier, Resource> resources, Consumer<String> warn) {
        Map<Identifier, NoteDefinition> byId = new LinkedHashMap<>();
        var sortedEntries = resources.entrySet().stream()
                .sorted(Map.Entry.comparingByKey(Comparator.comparing(Identifier::toString)))
                .toList();
        for (var entry : sortedEntries) {
            try (var reader = entry.getValue().openAsReader()) {
                JsonObject json = JSON.fromJson(reader, JsonObject.class);
                if (json == null) {
                    throw new IllegalArgumentException("empty JSON");
                }
                NoteDefinition def = NoteDefinition.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
                if (byId.containsKey(def.id())) {
                    warn.accept("Ignoring duplicate note " + def.id() + " from " + entry.getKey());
                    continue;
                }
                byId.put(def.id(), def);
            } catch (IOException | RuntimeException ex) {
                warn.accept("Ignoring note definition " + entry.getKey() + ": " + ex.getMessage());
            }
        }
        List<NoteDefinition> ordered = byId.values().stream()
                .sorted(Comparator.comparingInt(NoteDefinition::order)
                        .thenComparing(def -> def.id().toString()))
                .toList();
        Map<Identifier, NoteDefinition> orderedMap = new LinkedHashMap<>(ordered.size());
        for (NoteDefinition def : ordered) {
            orderedMap.put(def.id(), def);
        }
        return new Table(ordered, Map.copyOf(orderedMap));
    }

    @Override
    protected void apply(Table table, ResourceManager manager, ProfilerFiller profiler) {
        this.active = table;
    }

    public List<NoteDefinition> all() {
        return active.ordered();
    }

    public Optional<NoteDefinition> get(Identifier id) {
        return id == null ? Optional.empty() : Optional.ofNullable(active.byId().get(id));
    }

    public record Table(List<NoteDefinition> ordered, Map<Identifier, NoteDefinition> byId) {
        public static final Table EMPTY = new Table(List.of(), Map.of());

        public Table {
            ordered = List.copyOf(ordered);
            byId = Map.copyOf(byId);
        }
    }
}
