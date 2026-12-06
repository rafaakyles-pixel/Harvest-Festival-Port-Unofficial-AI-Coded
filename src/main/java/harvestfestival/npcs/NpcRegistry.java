package harvestfestival.npcs;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.Strictness;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.JsonOps;
import harvestfestival.HarvestFestival;
import harvestfestival.calendar.Weather;
import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.RandomSource;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.neoforge.event.AddServerReloadListenersEvent;

/** Reloadable datapack registry for NPC definitions and their dialogue entries. */
public final class NpcRegistry extends SimplePreparableReloadListener<Map<Identifier, NpcDefinition>> {
    public static final NpcRegistry INSTANCE = new NpcRegistry();
    private static final String DIRECTORY = "npcs";
    private static final Gson JSON = new GsonBuilder().setStrictness(Strictness.STRICT).create();
    private volatile Map<Identifier, NpcDefinition> active = Map.of();

    private NpcRegistry() {}

    public static void register(AddServerReloadListenersEvent event) {
        event.addListener(Identifier.fromNamespaceAndPath(HarvestFestival.MOD_ID, DIRECTORY), INSTANCE);
    }

    @Override
    protected Map<Identifier, NpcDefinition> prepare(ResourceManager manager, ProfilerFiller profiler) {
        return read(manager.listResources(DIRECTORY, id -> id.getNamespace().equals(HarvestFestival.MOD_ID)
                && id.getPath().endsWith(".json")), message -> LogUtils.getLogger().warn(message));
    }

    static Map<Identifier, NpcDefinition> read(Map<Identifier, Resource> resources, Consumer<String> warn) {
        Map<Identifier, NpcDefinition> loaded = new HashMap<>();
        for (var entry : resources.entrySet()) {
            try (var reader = entry.getValue().openAsReader()) {
                var json = JSON.fromJson(reader, JsonObject.class);
                if (json == null) throw new IllegalArgumentException("empty JSON");
                var def = NpcDefinition.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
                loaded.put(def.id(), def);
            } catch (IOException | RuntimeException ex) {
                warn.accept("Ignoring NPC definition " + entry.getKey() + ": " + ex.getMessage());
            }
        }
        return Map.copyOf(loaded);
    }

    @Override
    protected void apply(Map<Identifier, NpcDefinition> definitions, ResourceManager manager, ProfilerFiller profiler) {
        active = Map.copyOf(definitions);
    }

    public Optional<NpcDefinition> get(Identifier id) {
        return Optional.ofNullable(active.get(id));
    }

    public Set<Identifier> ids() {
        return active.keySet();
    }

    public static Optional<String> selectGreeting(NpcDefinition npc, RandomSource random) {
        List<NpcDefinition.DialogueEntry> candidates = npc.dialogues().stream()
                .filter(NpcDefinition.DialogueEntry::isAvailable)
                .filter(entry -> "greeting".equals(entry.type()))
                .toList();
        if (candidates.isEmpty()) return Optional.empty();
        return Optional.of(candidates.get(random.nextInt(candidates.size())).key());
    }

    public static Optional<String> selectWeatherDialogue(NpcDefinition npc, Weather tomorrow, RandomSource random) {
        String targetWeather = tomorrow.getSerializedName();
        List<NpcDefinition.DialogueEntry> candidates = npc.dialogues().stream()
                .filter(NpcDefinition.DialogueEntry::isAvailable)
                .filter(entry -> "weather_tomorrow".equals(entry.type()))
                .filter(entry -> entry.weather().map(targetWeather::equals).orElse(false))
                .toList();
        if (candidates.isEmpty()) return Optional.empty();
        return Optional.of(candidates.get(random.nextInt(candidates.size())).key());
    }
}
