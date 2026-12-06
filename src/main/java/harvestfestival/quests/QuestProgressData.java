package harvestfestival.quests;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;

/** Immutable per-player quest progress tracking active and completed quest IDs. */
public record QuestProgressData(Set<Identifier> active, Set<Identifier> completed) {
    public static final QuestProgressData EMPTY = new QuestProgressData(Set.of(), Set.of());

    private static final Codec<Set<Identifier>> ID_SET_CODEC = Identifier.CODEC.listOf().xmap(
            Set::copyOf,
            set -> set.stream().sorted(Comparator.comparing(Identifier::toString)).toList()
    );

    public static final MapCodec<QuestProgressData> MAP_CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            ID_SET_CODEC.optionalFieldOf("active", Set.of()).forGetter(QuestProgressData::active),
            ID_SET_CODEC.optionalFieldOf("completed", Set.of()).forGetter(QuestProgressData::completed)
    ).apply(instance, QuestProgressData::new));

    public static final Codec<QuestProgressData> CODEC = MAP_CODEC.codec();

    public static final StreamCodec<ByteBuf, QuestProgressData> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.collection(HashSet::new, Identifier.STREAM_CODEC),
            QuestProgressData::active,
            ByteBufCodecs.collection(HashSet::new, Identifier.STREAM_CODEC),
            QuestProgressData::completed,
            QuestProgressData::new
    );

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
        active = Set.copyOf(cleanActive);
        completed = Set.copyOf(cleanCompleted);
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
        return new QuestProgressData(nextActive, completed);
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
        return new QuestProgressData(nextActive, nextCompleted);
    }

    public QuestProgressData revoke(Identifier questId) {
        Objects.requireNonNull(questId, "questId");
        if (!active.contains(questId) && !completed.contains(questId)) {
            return this;
        }
        Set<Identifier> nextActive = new HashSet<>(active);
        nextActive.remove(questId);
        Set<Identifier> nextCompleted = new HashSet<>(completed);
        nextCompleted.remove(questId);
        return new QuestProgressData(nextActive, nextCompleted);
    }

    public QuestProgressData purge() {
        return active.isEmpty() && completed.isEmpty() ? this : EMPTY;
    }
}
