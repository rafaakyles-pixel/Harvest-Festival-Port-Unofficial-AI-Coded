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
import java.util.function.Consumer;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.neoforge.event.AddServerReloadListenersEvent;

/** Reloadable datapack registry for extensible statistics book collection categories. */
public final class StatsCollectionRegistry extends SimplePreparableReloadListener<List<StatsCollectionCategory>> {
    public static final StatsCollectionRegistry INSTANCE = new StatsCollectionRegistry();
    private static final String DIRECTORY = "stats_collections";
    private static final Gson JSON = new GsonBuilder().setStrictness(Strictness.STRICT).create();
    private volatile List<StatsCollectionCategory> active = List.of();

    private StatsCollectionRegistry() {}

    public static void register(AddServerReloadListenersEvent event) {
        event.addListener(Identifier.fromNamespaceAndPath(HfCore.MOD_ID, DIRECTORY), INSTANCE);
    }

    @Override
    protected List<StatsCollectionCategory> prepare(ResourceManager manager, ProfilerFiller profiler) {
        return read(
                manager.listResources(
                        DIRECTORY,
                        id -> id.getNamespace().equals(HfCore.MOD_ID) && id.getPath().endsWith(".json")),
                message -> LogUtils.getLogger().warn(message));
    }

    static List<StatsCollectionCategory> read(Map<Identifier, Resource> resources, Consumer<String> warn) {
        Map<Identifier, StatsCollectionCategory> byId = new LinkedHashMap<>();
        var sortedEntries = resources.entrySet().stream()
                .sorted(Map.Entry.comparingByKey(Comparator.comparing(Identifier::toString)))
                .toList();
        for (var entry : sortedEntries) {
            try (var reader = entry.getValue().openAsReader()) {
                JsonObject json = JSON.fromJson(reader, JsonObject.class);
                if (json == null) {
                    throw new IllegalArgumentException("empty JSON");
                }
                StatsCollectionCategory category =
                        StatsCollectionCategory.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
                if (byId.containsKey(category.id())) {
                    warn.accept("Replacing duplicate stats collection id " + category.id() + " from " + entry.getKey());
                }
                byId.put(category.id(), category);
            } catch (IOException | RuntimeException ex) {
                warn.accept("Ignoring stats collection " + entry.getKey() + ": " + ex.getMessage());
            }
        }
        return byId.values().stream()
                .sorted(Comparator.comparingInt(StatsCollectionCategory::order)
                        .thenComparing(c -> c.id().toString()))
                .toList();
    }

    @Override
    protected void apply(List<StatsCollectionCategory> categories, ResourceManager manager, ProfilerFiller profiler) {
        this.active = List.copyOf(categories);
    }

    public List<StatsCollectionCategory> categories() {
        List<StatsCollectionCategory> current = this.active;
        return current.isEmpty() ? List.of(StatsCollectionCategory.DEFAULT_SHIPPING) : current;
    }
}
