package harvestfestival.town;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import net.minecraft.resources.Identifier;

/** Per-town persisted state for scheduled, active, and completed festivals. */
public record TownFestivalData(
        Optional<Identifier> activeFestival,
        int daysRemaining,
        Optional<Identifier> scheduledFestival,
        int scheduledDays,
        boolean completedToday) {
    public static final TownFestivalData EMPTY =
            new TownFestivalData(Optional.empty(), 0, Optional.empty(), 0, false);

    public static final Codec<TownFestivalData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Identifier.CODEC.optionalFieldOf("active").forGetter(TownFestivalData::activeFestival),
            Codec.INT.optionalFieldOf("days_remaining", 0).forGetter(TownFestivalData::daysRemaining),
            Identifier.CODEC.optionalFieldOf("scheduled").forGetter(TownFestivalData::scheduledFestival),
            Codec.INT.optionalFieldOf("scheduled_days", 0).forGetter(TownFestivalData::scheduledDays),
            Codec.BOOL.optionalFieldOf("completed_today", false).forGetter(TownFestivalData::completedToday)
    ).apply(instance, TownFestivalData::new));

    public TownFestivalData {
        activeFestival = activeFestival == null ? Optional.empty() : activeFestival;
        daysRemaining = Math.max(0, daysRemaining);
        scheduledFestival = scheduledFestival == null ? Optional.empty() : scheduledFestival;
        scheduledDays = Math.max(0, scheduledDays);
    }

    public boolean isEmpty() {
        return activeFestival.isEmpty()
                && daysRemaining == 0
                && scheduledFestival.isEmpty()
                && scheduledDays == 0
                && !completedToday;
    }

    /** Schedules {@code festivalId} to start on the next new day for {@code length} days. */
    public TownFestivalData withScheduled(Identifier festivalId, int length) {
        if (festivalId == null) {
            return this;
        }
        return new TownFestivalData(
                activeFestival,
                daysRemaining,
                Optional.of(festivalId),
                Math.max(1, length),
                completedToday);
    }

    /** Marks the active festival in this town as completed for the current day. */
    public TownFestivalData withCompletedToday() {
        if (activeFestival.isEmpty() || completedToday) {
            return this;
        }
        return new TownFestivalData(activeFestival, daysRemaining, scheduledFestival, scheduledDays, true);
    }

    /**
     * Advances town festival state by one day, matching original TownDataServer.java:272-289.
     * Note: {@code newYearsEveId} stays alive on day 1 (Spring 1 after midnight) unless completed or replaced
     * by a scheduled festival (such as New Year's Day).
     */
    public TownFestivalData advanceDay(int todayDay, Identifier newYearsEveId) {
        if (scheduledFestival.isPresent()) {
            return new TownFestivalData(
                    scheduledFestival,
                    Math.max(1, scheduledDays),
                    Optional.empty(),
                    0,
                    false);
        }
        if (activeFestival.isPresent()) {
            int nextDays = daysRemaining - 1;
            boolean keepNewYearsEve = newYearsEveId != null
                    && activeFestival.get().equals(newYearsEveId)
                    && todayDay == 1;
            boolean expired = completedToday || (nextDays <= 0 && !keepNewYearsEve);
            if (expired) {
                return EMPTY;
            }
            return new TownFestivalData(
                    activeFestival,
                    Math.max(0, nextDays),
                    Optional.empty(),
                    0,
                    false);
        }
        return EMPTY;
    }
}
