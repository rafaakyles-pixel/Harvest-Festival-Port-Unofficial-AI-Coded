package harvestfestival.shops;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.Strictness;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.JsonOps;
import harvestfestival.core.HfCore;
import harvestfestival.calendar.CalendarDate;
import harvestfestival.calendar.FestivalDefinition;
import java.io.IOException;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.neoforge.event.AddServerReloadListenersEvent;

/** Reloadable datapack registry for NPC shop definitions under data/harvestfestival/shops/. */
public final class ShopRegistry extends SimplePreparableReloadListener<ShopRegistry.Table> {
    public static final ShopRegistry INSTANCE = new ShopRegistry();
    private static final String DIRECTORY = "shops";
    private static final Gson JSON = new GsonBuilder().setStrictness(Strictness.STRICT).create();
    private volatile Table active = Table.EMPTY;

    private ShopRegistry() {}

    public static void register(AddServerReloadListenersEvent event) {
        event.addListener(Identifier.fromNamespaceAndPath(HfCore.MOD_ID, DIRECTORY), INSTANCE);
    }

    @Override
    protected Table prepare(ResourceManager manager, ProfilerFiller profiler) {
        return read(manager.listResources(DIRECTORY, id -> id.getNamespace().equals(HfCore.MOD_ID)
                && id.getPath().endsWith(".json")), message -> LogUtils.getLogger().warn(message));
    }

    static Table read(Map<Identifier, Resource> resources, Consumer<String> warn) {
        Map<Identifier, ShopDefinition> byId = new LinkedHashMap<>();
        Map<Identifier, ShopDefinition> byNpc = new LinkedHashMap<>();
        var sortedEntries = resources.entrySet().stream()
                .sorted(Map.Entry.comparingByKey(Comparator.comparing(Identifier::toString)))
                .toList();
        for (var entry : sortedEntries) {
            try (var reader = entry.getValue().openAsReader()) {
                var json = JSON.fromJson(reader, JsonObject.class);
                if (json == null) {
                    throw new IllegalArgumentException("empty JSON");
                }
                var def = ShopDefinition.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
                if (byId.containsKey(def.id())) {
                    warn.accept("Ignoring duplicate shop id " + def.id() + " from " + entry.getKey());
                    continue;
                }
                if (byNpc.containsKey(def.npcId())) {
                    warn.accept("Ignoring shop " + def.id() + " from " + entry.getKey()
                            + ": NPC " + def.npcId() + " already owns shop " + byNpc.get(def.npcId()).id());
                    continue;
                }
                byId.put(def.id(), def);
                byNpc.put(def.npcId(), def);
            } catch (IOException | RuntimeException ex) {
                warn.accept("Ignoring shop definition " + entry.getKey() + ": " + ex.getMessage());
            }
        }
        return new Table(Map.copyOf(byId), Map.copyOf(byNpc));
    }

    @Override
    protected void apply(Table table, ResourceManager manager, ProfilerFiller profiler) {
        active = table;
    }

    public Optional<ShopDefinition> get(Identifier shopId) {
        return Optional.ofNullable(active.byId().get(shopId));
    }

    public Optional<ShopDefinition> findByNpc(Identifier npcId) {
        return Optional.ofNullable(active.byNpc().get(npcId));
    }

    public Collection<ShopDefinition> all() {
        return active.byId().values();
    }

    public Set<Identifier> ids() {
        return active.byId().keySet();
    }

    public static boolean isOpen(
            ShopDefinition shop,
            CalendarDate date,
            long timeOfDay,
            Predicate<Identifier> completedQuests,
            Optional<FestivalDefinition> activeFestival) {
        if (!shop.isUnlocked(completedQuests)) {
            return false;
        }
        if (activeFestival != null && activeFestival.isPresent() && !activeFestival.get().shopsOpen()) {
            return false;
        }
        return shop.hours().isOpen(date.weekday(), timeOfDay, completedQuests);
    }

    public boolean isOpenForNpc(Identifier npcId, CalendarDate date, long timeOfDay) {
        return isOpenForNpc(npcId, date, timeOfDay, id -> false);
    }

    public boolean isOpenForNpc(
            Identifier npcId,
            CalendarDate date,
            long timeOfDay,
            Predicate<Identifier> completedQuests) {
        return isOpenForNpc(npcId, date, timeOfDay, completedQuests, Optional.empty());
    }

    public boolean isOpenForNpc(
            Identifier npcId,
            CalendarDate date,
            long timeOfDay,
            Predicate<Identifier> completedQuests,
            Optional<FestivalDefinition> activeFestival) {
        return findByNpc(npcId)
                .map(shop -> isOpen(shop, date, timeOfDay, completedQuests, activeFestival))
                .orElse(false);
    }

    public record Table(Map<Identifier, ShopDefinition> byId, Map<Identifier, ShopDefinition> byNpc) {
        static final Table EMPTY = new Table(Map.of(), Map.of());
    }
}
