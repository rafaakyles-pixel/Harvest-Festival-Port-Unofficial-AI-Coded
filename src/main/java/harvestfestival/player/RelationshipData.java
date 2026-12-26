package harvestfestival.player;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import harvestfestival.calendar.CalendarDate;
import harvestfestival.calendar.Season;
import io.netty.buffer.ByteBuf;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;

/** Immutable per-player NPC affinity points and relationship statuses. */
public record RelationshipData(Map<Identifier, Integer> points, Map<Identifier, Set<RelationStatus>> statuses) {
    public static final int MIN_POINTS = 0;
    public static final int MAX_POINTS = 50_000;
    public static final int MARRIAGE_REQUIREMENT = MAX_POINTS;
    public static final int MAX_HEARTS = 10;
    public static final int POINTS_PER_HEART = 5_000;
    public static final int DAILY_TALK_BONUS = 100;
    public static final int BIRTHDAY_GIFT_MULTIPLIER = 10;
    public static final int CHRISTMAS_GIFT_MULTIPLIER = 5;
    public static final int CHRISTMAS_DAY = 25;
    public static final RelationshipData EMPTY = new RelationshipData(Map.of(), Map.of());

    private static final Codec<Map<Identifier, Integer>> POINTS_CODEC =
            Codec.unboundedMap(Identifier.CODEC, Codec.INT);
    private static final Codec<Map<Identifier, Set<RelationStatus>>> STATUSES_CODEC =
            Codec.unboundedMap(
                    Identifier.CODEC,
                    RelationStatus.CODEC.listOf().xmap(
                            Set::copyOf,
                            set -> set.stream().sorted(Comparator.comparingInt(Enum::ordinal)).toList()
                    )
            );
    public static final MapCodec<RelationshipData> MAP_CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            POINTS_CODEC.optionalFieldOf("points", Map.of()).forGetter(RelationshipData::points),
            STATUSES_CODEC.optionalFieldOf("statuses", Map.of()).forGetter(RelationshipData::statuses)
    ).apply(instance, RelationshipData::new));
    public static final Codec<RelationshipData> CODEC = MAP_CODEC.codec();
    public static final StreamCodec<ByteBuf, RelationshipData> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.map(HashMap::new, Identifier.STREAM_CODEC, ByteBufCodecs.VAR_INT),
            RelationshipData::points,
            ByteBufCodecs.map(
                    HashMap::new,
                    Identifier.STREAM_CODEC,
                    ByteBufCodecs.collection(HashSet::new, RelationStatus.STREAM_CODEC)
            ),
            RelationshipData::statuses,
            RelationshipData::new
    );

    public RelationshipData {
        Map<Identifier, Integer> cleanPoints = new HashMap<>();
        if (points != null) {
            for (var entry : points.entrySet()) {
                if (entry.getKey() != null && entry.getValue() != null) {
                    int clamped = clampPoints(entry.getValue());
                    if (clamped > MIN_POINTS) {
                        cleanPoints.put(entry.getKey(), clamped);
                    }
                }
            }
        }
        Map<Identifier, Set<RelationStatus>> cleanStatuses = new HashMap<>();
        if (statuses != null) {
            for (var entry : statuses.entrySet()) {
                if (entry.getKey() != null && entry.getValue() != null && !entry.getValue().isEmpty()) {
                    cleanStatuses.put(entry.getKey(), Set.copyOf(entry.getValue()));
                }
            }
        }
        points = Map.copyOf(cleanPoints);
        statuses = Map.copyOf(cleanStatuses);
    }

    public static int clampPoints(int value) {
        return Math.max(MIN_POINTS, Math.min(MAX_POINTS, value));
    }

    public static int clampPoints(long value) {
        return (int) Math.max(MIN_POINTS, Math.min(MAX_POINTS, value));
    }

    public static int heartsFor(int points) {
        return clampPoints(points) / POINTS_PER_HEART;
    }

    public int points(Identifier npcId) {
        Objects.requireNonNull(npcId, "npcId");
        return points.getOrDefault(npcId, MIN_POINTS);
    }

    public int hearts(Identifier npcId) {
        return heartsFor(points(npcId));
    }

    public boolean hasStatus(Identifier npcId, RelationStatus status) {
        Objects.requireNonNull(npcId, "npcId");
        Objects.requireNonNull(status, "status");
        return statuses.getOrDefault(npcId, Set.of()).contains(status);
    }

    public Set<RelationStatus> statuses(Identifier npcId) {
        Objects.requireNonNull(npcId, "npcId");
        return statuses.getOrDefault(npcId, Set.of());
    }

    public Optional<Identifier> spouseId() {
        return statuses.entrySet().stream()
                .filter(entry -> entry.getValue().contains(RelationStatus.MARRIED))
                .map(Map.Entry::getKey)
                .min(Comparator.comparing(Identifier::toString));
    }

    public boolean isMarried() {
        return spouseId().isPresent();
    }

    public boolean isMarriedTo(Identifier npcId) {
        Objects.requireNonNull(npcId, "npcId");
        return hasStatus(npcId, RelationStatus.MARRIED);
    }

    public boolean hasMarriageEligibleCandidate(Predicate<Identifier> isMarriageCandidate) {
        Objects.requireNonNull(isMarriageCandidate, "isMarriageCandidate");
        for (var entry : points.entrySet()) {
            if (entry.getValue() >= MARRIAGE_REQUIREMENT && isMarriageCandidate.test(entry.getKey())) {
                return true;
            }
        }
        return false;
    }

    public boolean canPropose(Identifier npcId, boolean marriageCandidate) {
        Objects.requireNonNull(npcId, "npcId");
        return marriageCandidate && !isMarried() && points(npcId) >= MARRIAGE_REQUIREMENT;
    }

    /** Records marriage with an eligible NPC when single and at least 50,000 RP. */
    public RelationshipData propose(Identifier npcId, boolean marriageCandidate) {
        if (!canPropose(npcId, marriageCandidate)) {
            return this;
        }
        return withStatus(npcId, RelationStatus.MARRIED).withStatus(npcId, RelationStatus.MET);
    }

    public RelationshipData withPoints(Identifier npcId, int value) {
        Objects.requireNonNull(npcId, "npcId");
        int clamped = clampPoints(value);
        int current = points(npcId);
        if (clamped == current) {
            return this;
        }
        Map<Identifier, Integer> updated = new HashMap<>(points);
        if (clamped <= MIN_POINTS) {
            updated.remove(npcId);
        } else {
            updated.put(npcId, clamped);
        }
        return new RelationshipData(updated, statuses);
    }

    public RelationshipData addPoints(Identifier npcId, int delta) {
        Objects.requireNonNull(npcId, "npcId");
        return withPoints(npcId, clampPoints((long) points(npcId) + delta));
    }

    public RelationshipData withStatus(Identifier npcId, RelationStatus status) {
        Objects.requireNonNull(npcId, "npcId");
        Objects.requireNonNull(status, "status");
        if (hasStatus(npcId, status)) {
            return this;
        }
        Map<Identifier, Set<RelationStatus>> updatedStatuses = new HashMap<>(statuses);
        Set<RelationStatus> nextSet = new HashSet<>(updatedStatuses.getOrDefault(npcId, Set.of()));
        nextSet.add(status);
        updatedStatuses.put(npcId, Set.copyOf(nextSet));
        return new RelationshipData(points, updatedStatuses);
    }

    /** Records a daily conversation with the NPC, granting +100 RP once per day and marking MET. */
    public RelationshipData talkTo(Identifier npcId) {
        Objects.requireNonNull(npcId, "npcId");
        boolean talked = hasStatus(npcId, RelationStatus.TALKED);
        boolean met = hasStatus(npcId, RelationStatus.MET);
        if (talked && met) {
            return this;
        }
        RelationshipData next = this;
        if (!talked) {
            next = next.addPoints(npcId, DAILY_TALK_BONUS).withStatus(npcId, RelationStatus.TALKED);
        }
        if (!met) {
            next = next.withStatus(npcId, RelationStatus.MET);
        }
        return next;
    }

    public static boolean isChristmas(CalendarDate date) {
        return date != null && date.season() == Season.WINTER
                && date.day() == CalendarDate.scaleDay(CHRISTMAS_DAY, date.daysPerSeason());
    }

    /** Applies an accepted (non-blacklisted) gift; no-op when already GIFTED today. */
    public RelationshipData giveGift(Identifier npcId, int qualityPoints, boolean npcBirthday) {
        return giveGift(npcId, qualityPoints, npcBirthday, false);
    }

    /** Applies an accepted gift with birthday (x10) or Christmas (x5) seasonal multiplier. */
    public RelationshipData giveGift(Identifier npcId, int qualityPoints, boolean npcBirthday, boolean christmas) {
        Objects.requireNonNull(npcId, "npcId");
        if (hasStatus(npcId, RelationStatus.GIFTED)) {
            return this;
        }
        RelationshipData next = this;
        long delta = qualityPoints;
        if (npcBirthday && !hasStatus(npcId, RelationStatus.BIRTHDAY_GIFT)) {
            next = next.withStatus(npcId, RelationStatus.BIRTHDAY_GIFT);
            delta *= BIRTHDAY_GIFT_MULTIPLIER;
        } else if (christmas && !hasStatus(npcId, RelationStatus.CHRISTMAS_GIFT)) {
            next = next.withStatus(npcId, RelationStatus.CHRISTMAS_GIFT);
            delta *= CHRISTMAS_GIFT_MULTIPLIER;
        }
        if (delta != 0L) {
            next = next.withPoints(npcId, clampPoints((long) next.points(npcId) + delta))
                    .withStatus(npcId, RelationStatus.GIFTED);
        }
        return next;
    }

    /** Clears non-permanent statuses on day change (and seasonal ones on season change). */
    public RelationshipData resetDaily(CalendarDate previous, CalendarDate current) {
        Objects.requireNonNull(previous, "previous");
        Objects.requireNonNull(current, "current");
        if (statuses.isEmpty()) {
            return this;
        }
        boolean seasonChanged = previous.season() != current.season();
        boolean changed = false;
        Map<Identifier, Set<RelationStatus>> nextStatuses = new HashMap<>();
        for (var entry : statuses.entrySet()) {
            Set<RelationStatus> kept = new HashSet<>();
            for (RelationStatus stat : entry.getValue()) {
                if (stat.isPermanent() || (stat.isSeasonal() && !seasonChanged)) {
                    kept.add(stat);
                } else {
                    changed = true;
                }
            }
            if (!kept.isEmpty()) {
                nextStatuses.put(entry.getKey(), Set.copyOf(kept));
            }
        }
        return changed ? new RelationshipData(points, nextStatuses) : this;
    }

    public RelationshipData clearPoints(Identifier npcId) {
        return withPoints(npcId, MIN_POINTS);
    }

    public RelationshipData clearAllPoints() {
        return points.isEmpty() ? this : new RelationshipData(Map.of(), statuses);
    }
}
