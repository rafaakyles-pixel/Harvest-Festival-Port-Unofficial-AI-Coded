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
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.neoforge.event.AddServerReloadListenersEvent;

/** Reloadable datapack registry for mailbox letters loaded from data/&lt;namespace&gt;/letters/*.json. */
public final class LetterRegistry extends SimplePreparableReloadListener<LetterRegistry.Table> {
    public static final LetterRegistry INSTANCE = new LetterRegistry();
    private static final String DIRECTORY = "letters";
    private static final Gson JSON = new GsonBuilder().setStrictness(Strictness.STRICT).create();
    private volatile Table active = Table.EMPTY;

    private LetterRegistry() {}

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
        Map<Identifier, LetterDefinition> byId = new LinkedHashMap<>();
        var sortedEntries = resources.entrySet().stream()
                .sorted(Map.Entry.comparingByKey(Comparator.comparing(Identifier::toString)))
                .toList();
        for (var entry : sortedEntries) {
            try (var reader = entry.getValue().openAsReader()) {
                JsonObject json = JSON.fromJson(reader, JsonObject.class);
                if (json == null) {
                    throw new IllegalArgumentException("empty JSON");
                }
                LetterDefinition def = LetterDefinition.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
                if (byId.containsKey(def.id())) {
                    warn.accept("Ignoring duplicate letter " + def.id() + " from " + entry.getKey());
                    continue;
                }
                byId.put(def.id(), def);
            } catch (IOException | RuntimeException ex) {
                warn.accept("Ignoring letter definition " + entry.getKey() + ": " + ex.getMessage());
            }
        }
        List<LetterDefinition> ordered = byId.values().stream()
                .sorted(Comparator.comparing(LetterDefinition::priority)
                        .thenComparing(def -> def.id().toString()))
                .toList();
        Map<Identifier, LetterDefinition> orderedMap = new LinkedHashMap<>(ordered.size());
        for (LetterDefinition def : ordered) {
            orderedMap.put(def.id(), def);
        }
        return new Table(ordered, Map.copyOf(orderedMap));
    }

    @Override
    protected void apply(Table table, ResourceManager manager, ProfilerFiller profiler) {
        this.active = table;
    }

    public List<LetterDefinition> all() {
        return active.ordered();
    }

    public Set<Identifier> ids() {
        return active.byId().keySet();
    }

    public Optional<LetterDefinition> get(Identifier id) {
        return id == null ? Optional.empty() : Optional.ofNullable(active.byId().get(id));
    }

    public record Table(List<LetterDefinition> ordered, Map<Identifier, LetterDefinition> byId) {
        public static final Table EMPTY = new Table(List.of(), Map.of());

        public Table {
            ordered = List.copyOf(ordered);
            byId = Map.copyOf(byId);
        }
    }
}
