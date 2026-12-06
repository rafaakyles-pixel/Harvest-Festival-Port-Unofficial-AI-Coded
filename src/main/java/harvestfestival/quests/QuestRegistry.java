package harvestfestival.quests;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.Strictness;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.JsonOps;
import harvestfestival.HarvestFestival;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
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

/** Reloadable datapack registry for quest definitions under data/harvestfestival/quests/. */
public final class QuestRegistry extends SimplePreparableReloadListener<QuestRegistry.Table> {
    public static final QuestRegistry INSTANCE = new QuestRegistry();
    private static final String DIRECTORY = "quests";
    private static final Gson JSON = new GsonBuilder().setStrictness(Strictness.STRICT).create();
    private volatile Table active = Table.EMPTY;

    private QuestRegistry() {}

    public static void register(AddServerReloadListenersEvent event) {
        event.addListener(Identifier.fromNamespaceAndPath(HarvestFestival.MOD_ID, DIRECTORY), INSTANCE);
    }

    @Override
    protected Table prepare(ResourceManager manager, ProfilerFiller profiler) {
        return read(manager.listResources(DIRECTORY, id -> id.getNamespace().equals(HarvestFestival.MOD_ID)
                && id.getPath().endsWith(".json")), message -> LogUtils.getLogger().warn(message));
    }

    static Table read(Map<Identifier, Resource> resources, Consumer<String> warn) {
        Map<Identifier, QuestDefinition> byId = new LinkedHashMap<>();
        Map<Identifier, List<QuestDefinition>> byNpc = new LinkedHashMap<>();
        var sortedEntries = resources.entrySet().stream()
                .sorted(Map.Entry.comparingByKey(Comparator.comparing(Identifier::toString)))
                .toList();
        for (var entry : sortedEntries) {
            try (var reader = entry.getValue().openAsReader()) {
                var json = JSON.fromJson(reader, JsonObject.class);
                if (json == null) {
                    throw new IllegalArgumentException("empty JSON");
                }
                var def = QuestDefinition.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
                if (byId.containsKey(def.id())) {
                    warn.accept("Ignoring duplicate quest id " + def.id() + " from " + entry.getKey());
                    continue;
                }
                byId.put(def.id(), def);
                byNpc.computeIfAbsent(def.npcId(), ignored -> new ArrayList<>()).add(def);
            } catch (IOException | RuntimeException ex) {
                warn.accept("Ignoring quest definition " + entry.getKey() + ": " + ex.getMessage());
            }
        }
        Map<Identifier, List<QuestDefinition>> immutableByNpc = new LinkedHashMap<>();
        for (var entry : byNpc.entrySet()) {
            immutableByNpc.put(entry.getKey(), List.copyOf(entry.getValue()));
        }
        return new Table(Map.copyOf(byId), Map.copyOf(immutableByNpc));
    }

    @Override
    protected void apply(Table table, ResourceManager manager, ProfilerFiller profiler) {
        active = table;
    }

    public Optional<QuestDefinition> get(Identifier questId) {
        return Optional.ofNullable(active.byId().get(questId));
    }

    public List<QuestDefinition> forNpc(Identifier npcId) {
        return active.byNpc().getOrDefault(npcId, List.of());
    }

    public Collection<QuestDefinition> all() {
        return active.byId().values();
    }

    public Set<Identifier> ids() {
        return active.byId().keySet();
    }

    public record Table(Map<Identifier, QuestDefinition> byId, Map<Identifier, List<QuestDefinition>> byNpc) {
        static final Table EMPTY = new Table(Map.of(), Map.of());
    }
}
