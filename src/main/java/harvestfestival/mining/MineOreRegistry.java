package harvestfestival.mining;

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
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Optional;
import java.util.Random;
import java.util.TreeMap;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.AddServerReloadListenersEvent;
import org.slf4j.Logger;

/** Data-driven weighted mine ore/weed generation table loaded from {@code data/<ns>/mining/ores/*.json}. */
public final class MineOreRegistry extends SimplePreparableReloadListener<MineOreRegistry.Table> {
    private static final Logger LOGGER = LogUtils.getLogger();
    public static final Identifier LISTENER_ID = Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "mine_ores");
    private static final String ORES_PREFIX = "mining/ores";

    public static final MineOreRegistry INSTANCE = new MineOreRegistry();

    private volatile Table table = Table.EMPTY;

    private MineOreRegistry() {}

    public static void register(AddServerReloadListenersEvent event) {
        event.addListener(LISTENER_ID, INSTANCE);
    }

    public Table current() {
        return table;
    }

    public Optional<Identifier> pickBlockId(Season season, int floor, Random rand) {
        return table.pickBlockId(season == null ? Season.SPRING : season, floor, rand);
    }

    public Optional<BlockState> pickBlockState(Season season, int floor, BlockPos worldPos, Random rand) {
        Optional<Identifier> picked = pickBlockId(season, floor, rand);
        if (picked.isEmpty()) {
            return Optional.empty();
        }
        Optional<Block> blockOpt = BuiltInRegistries.BLOCK.getOptional(picked.get());
        if (blockOpt.isEmpty()) {
            return Optional.empty();
        }
        Block block = blockOpt.get();
        if (block instanceof OreRockBlock oreRock) {
            return Optional.of(oreRock.stateForVariant(OreRockBlock.variantForPos(worldPos)));
        }
        return Optional.of(block.defaultBlockState());
    }

    public void setForTest(Table override) {
        this.table = override == null ? Table.EMPTY : override;
    }

    public void reset() {
        this.table = Table.EMPTY;
    }

    @Override
    protected Table prepare(ResourceManager resourceManager, ProfilerFiller profiler) {
        Map<Identifier, Resource> resources = resourceManager.listResources(
                ORES_PREFIX, id -> id.getPath().endsWith(".json"));
        return read(resources, id -> BuiltInRegistries.BLOCK.containsKey(id), LOGGER::warn);
    }

    @Override
    protected void apply(Table prepared, ResourceManager resourceManager, ProfilerFiller profiler) {
        this.table = prepared;
    }

    public static Table read(
            Map<Identifier, Resource> resources,
            Predicate<Identifier> blockExists,
            Consumer<String> warningSink) {
        EnumMap<Season, WeightedPool.Builder> builders = new EnumMap<>(Season.class);
        for (Season s : Season.values()) {
            builders.put(s, new WeightedPool.Builder());
        }

        List<Identifier> sortedIds = new ArrayList<>(resources.keySet());
        sortedIds.sort(Identifier::compareTo);
        for (Identifier resId : sortedIds) {
            Resource resource = resources.get(resId);
            try (var reader = new InputStreamReader(resource.open(), StandardCharsets.UTF_8)) {
                JsonElement json = JsonParser.parseReader(reader);
                var parsed = OreTableFile.CODEC.parse(JsonOps.INSTANCE, json);
                if (parsed.error().isPresent()) {
                    warningSink.accept("Invalid mine ore table " + resId + ": " + parsed.error().get().message());
                    continue;
                }
                OreTableFile file = parsed.result().orElseThrow();
                List<Season> targetSeasons = file.seasons().isEmpty()
                        ? List.of(Season.values())
                        : file.seasons();
                for (OreEntry entry : file.entries()) {
                    if (entry.weight() <= 0.0D || !Double.isFinite(entry.weight())) {
                        warningSink.accept("Ignoring non-positive mine ore weight in " + resId + " for " + entry.blockId());
                        continue;
                    }
                    if (!blockExists.test(entry.blockId())) {
                        warningSink.accept("Ignoring unknown mine ore block " + entry.blockId() + " in " + resId);
                        continue;
                    }
                    for (Season season : targetSeasons) {
                        builders.get(season).add(entry);
                    }
                }
            } catch (Exception ex) {
                warningSink.accept("Failed reading mine ore table " + resId + ": " + ex.getMessage());
            }
        }

        EnumMap<Season, WeightedPool> pools = new EnumMap<>(Season.class);
        for (Season s : Season.values()) {
            pools.put(s, builders.get(s).build());
        }
        return new Table(pools);
    }

    public record OreEntry(Identifier blockId, int minFloor, int maxFloor, double weight) {
        public static final Codec<OreEntry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Identifier.CODEC.fieldOf("block").forGetter(OreEntry::blockId),
                Codec.INT.optionalFieldOf("min_floor", 0).forGetter(OreEntry::minFloor),
                Codec.INT.optionalFieldOf("max_floor", Integer.MAX_VALUE).forGetter(OreEntry::maxFloor),
                Codec.DOUBLE.fieldOf("weight").forGetter(OreEntry::weight)
        ).apply(instance, OreEntry::new));

        public boolean isValidFloor(int floor) {
            return floor >= minFloor && floor <= maxFloor;
        }
    }

    public record OreTableFile(List<Season> seasons, List<OreEntry> entries) {
        public static final Codec<OreTableFile> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Season.CODEC.listOf().optionalFieldOf("seasons", List.of()).forGetter(OreTableFile::seasons),
                OreEntry.CODEC.listOf().fieldOf("entries").forGetter(OreTableFile::entries)
        ).apply(instance, OreTableFile::new));
    }

    public static final class WeightedPool {
        public static final WeightedPool EMPTY = new WeightedPool(List.of(), new TreeMap<>(), 0.0D);

        private final List<OreEntry> entries;
        private final NavigableMap<Double, OreEntry> cumulative;
        private final double totalWeight;

        private WeightedPool(List<OreEntry> entries, NavigableMap<Double, OreEntry> cumulative, double totalWeight) {
            this.entries = Collections.unmodifiableList(entries);
            this.cumulative = Collections.unmodifiableNavigableMap(cumulative);
            this.totalWeight = totalWeight;
        }

        public List<OreEntry> entries() {
            return entries;
        }

        public double totalWeight() {
            return totalWeight;
        }

        public boolean isEmpty() {
            return totalWeight <= 0.0D || cumulative.isEmpty();
        }

        /** Matches MiningRegistry.java:58-67: rolls against full season pool and returns empty if floor invalid. */
        public Optional<Identifier> pick(int floor, Random rand) {
            if (isEmpty()) {
                return Optional.empty();
            }
            double roll = rand.nextDouble() * totalWeight;
            var hit = cumulative.ceilingEntry(roll);
            if (hit == null) {
                hit = cumulative.lastEntry();
            }
            if (hit == null) {
                return Optional.empty();
            }
            OreEntry entry = hit.getValue();
            return entry.isValidFloor(floor) ? Optional.of(entry.blockId()) : Optional.empty();
        }

        static final class Builder {
            private final List<OreEntry> entries = new ArrayList<>();
            private final TreeMap<Double, OreEntry> cumulative = new TreeMap<>();
            private double total = 0.0D;

            void add(OreEntry entry) {
                if (entry.weight() <= 0.0D || !Double.isFinite(entry.weight())) {
                    return;
                }
                entries.add(entry);
                total += entry.weight();
                cumulative.put(total, entry);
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
        public static final Table EMPTY = new Table(emptyPools());

        private final EnumMap<Season, WeightedPool> pools;

        public Table(EnumMap<Season, WeightedPool> pools) {
            this.pools = new EnumMap<>(Season.class);
            for (Season s : Season.values()) {
                this.pools.put(s, pools.getOrDefault(s, WeightedPool.EMPTY));
            }
        }

        private static EnumMap<Season, WeightedPool> emptyPools() {
            EnumMap<Season, WeightedPool> map = new EnumMap<>(Season.class);
            for (Season s : Season.values()) {
                map.put(s, WeightedPool.EMPTY);
            }
            return map;
        }

        public WeightedPool pool(Season season) {
            return pools.getOrDefault(season, WeightedPool.EMPTY);
        }

        public Optional<Identifier> pickBlockId(Season season, int floor, Random rand) {
            return pool(season).pick(floor, rand);
        }
    }
}
