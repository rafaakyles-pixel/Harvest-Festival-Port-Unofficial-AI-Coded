package harvestfestival.quests;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;

/** Immutable per-player quest progress tracking active, completed, and trade-quota quest state. */
public record QuestProgressData(
        Set<Identifier> active,
        Set<Identifier> completed,
        Map<Identifier, TradeQuota> tradeQuotas
) {
    public record TradeQuota(int used, long cooldownStartDay) {
        public static final long NO_COOLDOWN = -1L;

        public static final Codec<TradeQuota> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.optionalFieldOf("used", 0).forGetter(TradeQuota::used),
                Codec.LONG.optionalFieldOf("cooldown_start_day", NO_COOLDOWN).forGetter(TradeQuota::cooldownStartDay)
        ).apply(instance, TradeQuota::new));

        public static final StreamCodec<ByteBuf, TradeQuota> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT,
                TradeQuota::used,
                ByteBufCodecs.VAR_LONG,
                TradeQuota::cooldownStartDay,
                TradeQuota::new
        );

        public TradeQuota {
            used = Math.max(0, used);
        }
    }

    public static final QuestProgressData EMPTY = new QuestProgressData(Set.of(), Set.of(), Map.of());

    private static final Codec<Set<Identifier>> ID_SET_CODEC = Identifier.CODEC.listOf().xmap(
            Set::copyOf,
            set -> set.stream().sorted(Comparator.comparing(Identifier::toString)).toList()
    );

    public static final MapCodec<QuestProgressData> MAP_CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            ID_SET_CODEC.optionalFieldOf("active", Set.of()).forGetter(QuestProgressData::active),
            ID_SET_CODEC.optionalFieldOf("completed", Set.of()).forGetter(QuestProgressData::completed),
            Codec.unboundedMap(Identifier.CODEC, TradeQuota.CODEC)
                    .optionalFieldOf("trade_quotas", Map.of()).forGetter(QuestProgressData::tradeQuotas)
    ).apply(instance, QuestProgressData::new));

    public static final Codec<QuestProgressData> CODEC = MAP_CODEC.codec();

    public static final StreamCodec<ByteBuf, QuestProgressData> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.collection(HashSet::new, Identifier.STREAM_CODEC),
            QuestProgressData::active,
            ByteBufCodecs.collection(HashSet::new, Identifier.STREAM_CODEC),
            QuestProgressData::completed,
            ByteBufCodecs.map(HashMap::new, Identifier.STREAM_CODEC, TradeQuota.STREAM_CODEC),
            QuestProgressData::tradeQuotas,
            QuestProgressData::new
    );

    public QuestProgressData(Set<Identifier> active, Set<Identifier> completed) {
        this(active, completed, Map.of());
    }

    public QuestProgressData {
        Set<Identifier> cleanCompleted = new HashSet<>();
        if (completed != null) {
            for (Identifier id : completed) {
                if (id != null) {
                    cleanCompleted.add(id);
                }
            }
        }
        Set<Identifier> cleanActive = new HashSet<>();
        if (active != null) {
            for (Identifier id : active) {
                if (id != null && !cleanCompleted.contains(id)) {
                    cleanActive.add(id);
                }
            }
        }
        Map<Identifier, TradeQuota> cleanQuotas = new HashMap<>();
        if (tradeQuotas != null) {
            for (var entry : tradeQuotas.entrySet()) {
                if (entry.getKey() != null && entry.getValue() != null) {
                    cleanQuotas.put(entry.getKey(), entry.getValue());
                }
            }
        }
        active = Set.copyOf(cleanActive);
        completed = Set.copyOf(cleanCompleted);
        tradeQuotas = Map.copyOf(cleanQuotas);
    }

    public int remainingTradeUses(Identifier questId, QuestDefinition.TradeLimit limit, long currentDay) {
        Objects.requireNonNull(questId, "questId");
        Objects.requireNonNull(limit, "limit");
        TradeQuota quota = tradeQuotas.get(questId);
        if (quota == null) {
            return Math.max(0, limit.maxUses() - limit.initialUsed());
        }
        if (quota.cooldownStartDay() != TradeQuota.NO_COOLDOWN
                && currentDay - quota.cooldownStartDay() >= limit.cooldownDays()) {
            return limit.maxUses();
        }
        return Math.max(0, limit.maxUses() - quota.used());
    }

    public QuestProgressData recordTradeUse(Identifier questId, QuestDefinition.TradeLimit limit, long currentDay) {
        Objects.requireNonNull(questId, "questId");
        Objects.requireNonNull(limit, "limit");
        TradeQuota existing = tradeQuotas.get(questId);
        int baseUsed;
        if (existing == null) {
            baseUsed = limit.initialUsed();
        } else if (existing.cooldownStartDay() != TradeQuota.NO_COOLDOWN
                && currentDay - existing.cooldownStartDay() >= limit.cooldownDays()) {
            baseUsed = 0;
        } else {
            baseUsed = existing.used();
        }
        int nextUsed = Math.min(limit.maxUses(), baseUsed + 1);
        long nextStart = nextUsed >= limit.maxUses() ? currentDay : TradeQuota.NO_COOLDOWN;
        Set<Identifier> nextActive = new HashSet<>(active);
        nextActive.remove(questId);
        Map<Identifier, TradeQuota> nextQuotas = new HashMap<>(tradeQuotas);
        nextQuotas.put(questId, new TradeQuota(nextUsed, nextStart));
        return new QuestProgressData(nextActive, completed, nextQuotas);
    }

    public boolean isActive(Identifier questId) {
        Objects.requireNonNull(questId, "questId");
        return active.contains(questId);
    }

    public boolean isCompleted(Identifier questId) {
        Objects.requireNonNull(questId, "questId");
        return completed.contains(questId);
    }

    public QuestProgressData start(Identifier questId) {
        Objects.requireNonNull(questId, "questId");
        if (completed.contains(questId) || active.contains(questId)) {
            return this;
        }
        Set<Identifier> nextActive = new HashSet<>(active);
        nextActive.add(questId);
        return new QuestProgressData(nextActive, completed, tradeQuotas);
    }

    public QuestProgressData complete(Identifier questId) {
        Objects.requireNonNull(questId, "questId");
        if (completed.contains(questId) && !active.contains(questId)) {
            return this;
        }
        Set<Identifier> nextActive = new HashSet<>(active);
        nextActive.remove(questId);
        Set<Identifier> nextCompleted = new HashSet<>(completed);
        nextCompleted.add(questId);
        return new QuestProgressData(nextActive, nextCompleted, tradeQuotas);
    }

    public QuestProgressData revoke(Identifier questId) {
        Objects.requireNonNull(questId, "questId");
        if (!active.contains(questId) && !completed.contains(questId) && !tradeQuotas.containsKey(questId)) {
            return this;
        }
        Set<Identifier> nextActive = new HashSet<>(active);
        nextActive.remove(questId);
        Set<Identifier> nextCompleted = new HashSet<>(completed);
        nextCompleted.remove(questId);
        Map<Identifier, TradeQuota> nextQuotas = new HashMap<>(tradeQuotas);
        nextQuotas.remove(questId);
        return new QuestProgressData(nextActive, nextCompleted, nextQuotas);
    }

    public QuestProgressData purge() {
        return active.isEmpty() && completed.isEmpty() && tradeQuotas.isEmpty() ? this : EMPTY;
    }
}
