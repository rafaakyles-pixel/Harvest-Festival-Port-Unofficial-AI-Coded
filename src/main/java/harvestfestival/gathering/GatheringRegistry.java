package harvestfestival.gathering;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import harvestfestival.calendar.Season;
import harvestfestival.core.HfCore;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.RandomSource;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.neoforge.event.AddServerReloadListenersEvent;
import org.slf4j.Logger;

/** Data-driven seasonal gathering spawn table and settings loaded from {@code data/<ns>/gathering/}. */
public final class GatheringRegistry extends SimplePreparableReloadListener<GatheringRegistry.Table> {
    private static final Logger LOGGER = LogUtils.getLogger();
    public static final Identifier LISTENER_ID = Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "gathering");
    public static final Identifier SETTINGS_PATH =
            Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "gathering/settings.json");
    private static final String SPAWNS_PREFIX = "gathering/spawns";

    public static final GatheringRegistry INSTANCE = new GatheringRegistry();

    private volatile Table table = Table.EMPTY;

    private GatheringRegistry() {}

    public static void register(AddServerReloadListenersEvent event) {
        event.addListener(LISTENER_ID, INSTANCE);
    }

    public Table current() {
        return table;
    }

    public GatheringSettings settings() {
        return table.settings();
    }

    public Optional<Identifier> pickRandom(Season season, RandomSource random) {
        return table.pickRandom(season, random);
    }

    public void setForTest(Table override) {
        this.table = override == null ? Table.EMPTY : override;
    }

    public void reset() {
        this.table = Table.EMPTY;
    }

    @Override
    protected Table prepare(ResourceManager resourceManager, ProfilerFiller profiler) {
        Optional<Resource> settingsRes = resourceManager.getResource(SETTINGS_PATH);
        Map<Identifier, Resource> spawnResources = resourceManager.listResources(
                SPAWNS_PREFIX, id -> id.getPath().endsWith(".json"));
        return read(
                settingsRes,
                spawnResources,
                id -> BuiltInRegistries.BLOCK.containsKey(id),
                LOGGER::warn);
    }

    @Override
    protected void apply(Table prepared, ResourceManager resourceManager, ProfilerFiller profiler) {
        this.table = prepared;
    }

    public static Table read(
            Optional<Resource> settingsResource,
            Map<Identifier, Resource> spawnResources,
            Predicate<Identifier> blockExists,
            Consumer<String> warningSink) {
        GatheringSettings settings = GatheringSettings.DEFAULT;
        if (settingsResource.isPresent()) {
            try (var reader = new InputStreamReader(settingsResource.get().open(), StandardCharsets.UTF_8)) {
                JsonElement json = JsonParser.parseReader(reader);
                var parsed = GatheringSettings.CODEC.parse(JsonOps.INSTANCE, json);
                if (parsed.result().isPresent()) {
                    settings = parsed.result().get();
                } else {
                    warningSink.accept("Invalid gathering/settings.json: "
                            + parsed.error().map(e -> e.message()).orElse("unknown error"));
                }
            } catch (Exception ex) {
                warningSink.accept("Failed reading gathering/settings.json: " + ex.getMessage());
            }
        }

        EnumMap<Season, WeightedPool.Builder> builders = new EnumMap<>(Season.class);
        for (Season s : Season.values()) {
            builders.put(s, new WeightedPool.Builder());
        }

        var sortedIds = new ArrayList<>(spawnResources.keySet());
        sortedIds.sort(Identifier::compareTo);
        for (Identifier resId : sortedIds) {
            Resource resource = spawnResources.get(resId);
            try (var reader = new InputStreamReader(resource.open(), StandardCharsets.UTF_8)) {
                JsonElement json = JsonParser.parseReader(reader);
                var parsed = SpawnTableFile.CODEC.parse(JsonOps.INSTANCE, json);
                if (parsed.error().isPresent()) {
                    warningSink.accept("Invalid gathering spawn table " + resId + ": " + parsed.error().get().message());
                    continue;
                }
                SpawnTableFile file = parsed.result().orElseThrow();
                List<Season> targetSeasons = file.seasons().isEmpty()
                        ? List.of(Season.values())
                        : file.seasons();
                for (SpawnEntry entry : file.entries()) {
                    if (entry.weight() <= 0.0D || !Double.isFinite(entry.weight())) {
                        warningSink.accept("Ignoring non-positive gathering weight in " + resId + " for " + entry.blockId());
                        continue;
                    }
                    if (!blockExists.test(entry.blockId())) {
                        warningSink.accept("Ignoring unknown gathering block " + entry.blockId() + " in " + resId);
                        continue;
                    }
                    for (Season season : targetSeasons) {
                        builders.get(season).add(entry.blockId(), entry.weight());
                    }
                }
            } catch (Exception ex) {
                warningSink.accept("Failed reading gathering spawn table " + resId + ": " + ex.getMessage());
            }
        }

        EnumMap<Season, WeightedPool> pools = new EnumMap<>(Season.class);
        for (Season s : Season.values()) {
            pools.put(s, builders.get(s).build());
        }
        return new Table(settings, pools);
    }

    public record SpawnEntry(Identifier blockId, double weight) {
        public static final Codec<SpawnEntry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Identifier.CODEC.fieldOf("block").forGetter(SpawnEntry::blockId),
                Codec.DOUBLE.fieldOf("weight").forGetter(SpawnEntry::weight)
        ).apply(instance, SpawnEntry::new));
    }

    public record SpawnTableFile(List<Season> seasons, List<SpawnEntry> entries) {
        public static final Codec<SpawnTableFile> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Season.CODEC.listOf().optionalFieldOf("seasons", List.of()).forGetter(SpawnTableFile::seasons),
                SpawnEntry.CODEC.listOf().fieldOf("entries").forGetter(SpawnTableFile::entries)
        ).apply(instance, SpawnTableFile::new));
    }

    public static final class WeightedPool {
        public static final WeightedPool EMPTY = new WeightedPool(List.of(), new TreeMap<>(), 0.0D);

        private final List<SpawnEntry> entries;
        private final NavigableMap<Double, Identifier> cumulative;
        private final double totalWeight;

        private WeightedPool(List<SpawnEntry> entries, NavigableMap<Double, Identifier> cumulative, double totalWeight) {
            this.entries = Collections.unmodifiableList(entries);
            this.cumulative = Collections.unmodifiableNavigableMap(cumulative);
            this.totalWeight = totalWeight;
        }

        public List<SpawnEntry> entries() {
            return entries;
        }

        public double totalWeight() {
            return totalWeight;
        }

        public boolean isEmpty() {
            return totalWeight <= 0.0D || cumulative.isEmpty();
        }

        public Optional<Identifier> pick(RandomSource random) {
            if (isEmpty()) {
                return Optional.empty();
            }
            double roll = random.nextDouble() * totalWeight;
            var hit = cumulative.higherEntry(roll);
            if (hit == null) {
                hit = cumulative.lastEntry();
            }
            return hit == null ? Optional.empty() : Optional.of(hit.getValue());
        }

        static final class Builder {
            private final List<SpawnEntry> entries = new ArrayList<>();
            private final TreeMap<Double, Identifier> cumulative = new TreeMap<>();
            private double total = 0.0D;

            void add(Identifier blockId, double weight) {
                if (weight <= 0.0D || !Double.isFinite(weight)) {
                    return;
                }
                entries.add(new SpawnEntry(blockId, weight));
                total += weight;
                cumulative.put(total, blockId);
            }

            WeightedPool build() {
                if (entries.isEmpty()) {
                    return EMPTY;
                }
                return new WeightedPool(List.copyOf(entries), new TreeMap<>(cumulative), total);
            }
        }
    }

    public static final class Table {
        public static final Table EMPTY = new Table(GatheringSettings.DEFAULT, emptyPools());

        private final GatheringSettings settings;
        private final EnumMap<Season, WeightedPool> pools;
        private final EnumMap<Season, Set<Identifier>> allowedBySeason;
        private final Set<Identifier> allSeasonBlocks;

        public Table(GatheringSettings settings, EnumMap<Season, WeightedPool> pools) {
            this.settings = settings == null ? GatheringSettings.DEFAULT : settings;
            this.pools = new EnumMap<>(Season.class);
            this.allowedBySeason = new EnumMap<>(Season.class);
            Set<Identifier> intersection = null;
            for (Season s : Season.values()) {
                WeightedPool pool = pools.getOrDefault(s, WeightedPool.EMPTY);
                this.pools.put(s, pool);
                Set<Identifier> ids = new HashSet<>();
                for (SpawnEntry entry : pool.entries()) {
                    ids.add(entry.blockId());
                }
                this.allowedBySeason.put(s, Collections.unmodifiableSet(ids));
                if (intersection == null) {
                    intersection = new HashSet<>(ids);
                } else {
                    intersection.retainAll(ids);
                }
            }
            this.allSeasonBlocks = intersection == null ? Set.of() : Collections.unmodifiableSet(intersection);
        }

        private static EnumMap<Season, WeightedPool> emptyPools() {
            EnumMap<Season, WeightedPool> map = new EnumMap<>(Season.class);
            for (Season s : Season.values()) {
                map.put(s, WeightedPool.EMPTY);
            }
            return map;
        }

        public GatheringSettings settings() {
            return settings;
        }

        public WeightedPool pool(Season season) {
            return pools.getOrDefault(season, WeightedPool.EMPTY);
        }

        public boolean hasAnyEntries(Season season) {
            return season != null && !pool(season).isEmpty();
        }

        public boolean isAllowedInSeason(Identifier blockId, Season season) {
            return season != null
                    && blockId != null
                    && allowedBySeason.getOrDefault(season, Set.of()).contains(blockId);
        }

        /** True for blocks absent from at least one season (flowers, weed, BlockNature); false for all-season wood/rock. */
        public boolean isSeasonalBlock(Identifier blockId) {
            return blockId != null && !allSeasonBlocks.contains(blockId);
        }

        public Optional<Identifier> pickRandom(Season season, RandomSource random) {
            if (season == null) {
                return Optional.empty();
            }
            return pool(season).pick(random);
        }
    }
}
