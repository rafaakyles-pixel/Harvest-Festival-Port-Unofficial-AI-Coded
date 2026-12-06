package harvestfestival.npcs;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.Strictness;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.JsonOps;
import harvestfestival.HarvestFestival;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.event.AddServerReloadListenersEvent;
import org.jspecify.annotations.Nullable;

/** Reloadable datapack registry for default and per-NPC gift preferences and item tag resolution. */
public final class GiftRegistry extends SimplePreparableReloadListener<GiftRegistry.Loaded> {
    public static final GiftRegistry INSTANCE = new GiftRegistry();
    public static final TagKey<Item> BLACKLIST_TAG = TagKey.create(
            Registries.ITEM, Identifier.fromNamespaceAndPath(HarvestFestival.MOD_ID, "gifts/blacklist"));
    private static final String DIRECTORY = "gift_preferences";
    private static final String PREFIX = DIRECTORY + "/";
    private static final String SUFFIX = ".json";
    private static final Gson JSON = new GsonBuilder().setStrictness(Strictness.STRICT).create();

    public record Loaded(GiftPreferences defaults, Map<Identifier, GiftPreferences> byNpc) {}

    private volatile Loaded active = new Loaded(GiftPreferences.EMPTY, Map.of());

    private GiftRegistry() {}

    public static void register(AddServerReloadListenersEvent event) {
        event.addListener(Identifier.fromNamespaceAndPath(HarvestFestival.MOD_ID, DIRECTORY), INSTANCE);
    }

    @Override
    protected Loaded prepare(ResourceManager manager, ProfilerFiller profiler) {
        return read(
                manager.listResources(DIRECTORY, id -> id.getNamespace().equals(HarvestFestival.MOD_ID)
                        && id.getPath().endsWith(SUFFIX)),
                message -> LogUtils.getLogger().warn(message));
    }

    static Loaded read(Map<Identifier, Resource> resources, Consumer<String> warn) {
        GiftPreferences defaults = null;
        Map<Identifier, GiftPreferences> byNpc = new HashMap<>();
        for (var entry : resources.entrySet()) {
            Identifier resourceId = entry.getKey();
            String path = resourceId.getPath();
            if (!path.startsWith(PREFIX) || !path.endsWith(SUFFIX)) {
                warn.accept("Ignoring gift preferences " + resourceId + ": unexpected path");
                continue;
            }
            String relative = path.substring(PREFIX.length(), path.length() - SUFFIX.length());
            try (var reader = entry.getValue().openAsReader()) {
                var json = JSON.fromJson(reader, JsonObject.class);
                if (json == null) {
                    throw new IllegalArgumentException("empty JSON");
                }
                GiftPreferences prefs = GiftPreferences.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
                if ("default".equals(relative)) {
                    defaults = prefs;
                } else {
                    int slash = relative.indexOf('/');
                    if (slash <= 0 || slash == relative.length() - 1) {
                        warn.accept("Ignoring gift preferences " + resourceId
                                + ": expected gift_preferences/<namespace>/<path>.json or gift_preferences/default.json");
                        continue;
                    }
                    String npcNamespace = relative.substring(0, slash);
                    String npcPath = relative.substring(slash + 1);
                    Identifier npcId = Identifier.tryBuild(npcNamespace, npcPath);
                    if (npcId == null) {
                        warn.accept("Ignoring gift preferences " + resourceId + ": invalid NPC identifier");
                        continue;
                    }
                    byNpc.put(npcId, prefs);
                }
            } catch (IOException | RuntimeException ex) {
                warn.accept("Ignoring gift preferences " + resourceId + ": " + ex.getMessage());
            }
        }
        if (defaults == null) {
            warn.accept("Missing default gift preferences (gift_preferences/default.json); using empty defaults.");
            defaults = GiftPreferences.EMPTY;
        }
        return new Loaded(defaults, Map.copyOf(byNpc));
    }

    @Override
    protected void apply(Loaded loaded, ResourceManager manager, ProfilerFiller profiler) {
        active = loaded;
    }

    public static Optional<GiftCategory> categoryOf(GiftSubject subject) {
        for (GiftCategory category : GiftCategory.values()) {
            if (subject.is(category.tag())) {
                return Optional.of(category);
            }
        }
        return Optional.empty();
    }

    public static boolean isBlacklisted(GiftSubject subject) {
        return subject.placesBlockEntity()
                || (categoryOf(subject).isEmpty() && (subject.isDamageable() || subject.is(BLACKLIST_TAG)));
    }

    public static GiftQuality resolve(GiftPreferences defaults, @Nullable GiftPreferences npc, GiftSubject subject) {
        if (npc != null) {
            for (GiftPreferences.ItemRule rule : npc.items()) {
                if (rule.matches(subject)) {
                    return rule.quality();
                }
            }
        }
        for (GiftPreferences.ItemRule rule : defaults.items()) {
            if (rule.matches(subject)) {
                return rule.quality();
            }
        }
        Optional<GiftCategory> category = categoryOf(subject);
        if (category.isPresent()) {
            if (npc != null) {
                GiftQuality npcQuality = npc.categories().get(category.get());
                if (npcQuality != null) {
                    return npcQuality;
                }
            }
            GiftQuality defaultQuality = defaults.categories().get(category.get());
            if (defaultQuality != null) {
                return defaultQuality;
            }
        }
        return GiftQuality.DECENT;
    }

    public GiftQuality qualityFor(Identifier npcId, GiftSubject subject) {
        Loaded current = active;
        return resolve(current.defaults(), current.byNpc().get(npcId), subject);
    }

    public Set<Identifier> npcIds() {
        return active.byNpc().keySet();
    }
}
