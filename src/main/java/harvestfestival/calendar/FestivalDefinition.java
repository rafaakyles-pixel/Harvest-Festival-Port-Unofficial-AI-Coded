package harvestfestival.calendar;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.resources.Identifier;

/** Data-driven festival definition bound to a calendar date, duration, requirements, and display translation key. */
public record FestivalDefinition(
        Identifier id,
        Season season,
        int day,
        String nameKey,
        boolean shopsOpen,
        boolean affectsFestivalGrounds,
        int length,
        Optional<Identifier> requiresBuilding,
        Optional<Identifier> note,
        boolean playable) {
    private static final Codec<String> NON_BLANK_STRING = Codec.STRING.validate(
            value -> value == null || value.isBlank()
                    ? DataResult.error(() -> "name_key must not be blank")
                    : DataResult.success(value));

    public static final Codec<FestivalDefinition> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Identifier.CODEC.fieldOf("id").forGetter(FestivalDefinition::id),
            Season.CODEC.fieldOf("season").forGetter(FestivalDefinition::season),
            Codec.intRange(1, CalendarDate.DAYS_PER_SEASON).fieldOf("day").forGetter(FestivalDefinition::day),
            NON_BLANK_STRING.fieldOf("name_key").forGetter(FestivalDefinition::nameKey),
            Codec.BOOL.optionalFieldOf("shops_open", false).forGetter(FestivalDefinition::shopsOpen),
            Codec.BOOL.optionalFieldOf("affects_festival_grounds", true).forGetter(FestivalDefinition::affectsFestivalGrounds),
            Codec.intRange(1, 7).optionalFieldOf("length", 1).forGetter(FestivalDefinition::length),
            Identifier.CODEC.optionalFieldOf("requires_building").forGetter(FestivalDefinition::requiresBuilding),
            Identifier.CODEC.optionalFieldOf("note").forGetter(FestivalDefinition::note),
            Codec.BOOL.optionalFieldOf("playable", true).forGetter(FestivalDefinition::playable)
    ).apply(instance, FestivalDefinition::new));

    public FestivalDefinition(Identifier id, Season season, int day, String nameKey) {
        this(id, season, day, nameKey, false, true, 1, Optional.empty(), Optional.empty(), true);
    }

    public FestivalDefinition(Identifier id, Season season, int day, String nameKey, boolean shopsOpen) {
        this(id, season, day, nameKey, shopsOpen, true, 1, Optional.empty(), Optional.empty(), true);
    }

    public FestivalDefinition(
            Identifier id,
            Season season,
            int day,
            String nameKey,
            boolean shopsOpen,
            boolean affectsFestivalGrounds) {
        this(id, season, day, nameKey, shopsOpen, affectsFestivalGrounds, 1, Optional.empty(), Optional.empty(), true);
    }

    public FestivalDefinition {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(season, "season");
        if (day < 1 || day > CalendarDate.DAYS_PER_SEASON) {
            throw new IllegalArgumentException("Festival day out of range: " + day);
        }
        if (nameKey == null || nameKey.isBlank()) {
            throw new IllegalArgumentException("Festival name_key must not be blank");
        }
        if (length < 1 || length > 7) {
            throw new IllegalArgumentException("Festival length out of range: " + length);
        }
        requiresBuilding = requiresBuilding == null ? Optional.empty() : requiresBuilding;
        note = note == null ? Optional.empty() : note;
    }

    public int dayFor(int daysPerSeason) {
        return CalendarDate.scaleDay(day, daysPerSeason);
    }

    public boolean matches(CalendarDate date) {
        return date != null && date.season() == season && dayFor(date.daysPerSeason()) == date.day();
    }

    /** Season in which the eve invitation letter arrives (wraps Spring day 1 back to Winter). */
    public Season letterSeason() {
        if (day > 1) {
            return season;
        }
        return switch (season) {
            case SPRING -> Season.WINTER;
            case SUMMER -> Season.SPRING;
            case AUTUMN -> Season.SUMMER;
            case WINTER -> Season.AUTUMN;
        };
    }

    /** Day within {@link #letterSeason()} on which the eve invitation letter arrives for {@code daysPerSeason}. */
    public int letterDayFor(int daysPerSeason) {
        if (day == 1) {
            return daysPerSeason;
        }
        return Math.max(1, dayFor(daysPerSeason) - 1);
    }

    /** Returns true when {@code date} is the eve invitation delivery day for this festival. */
    public boolean isLetterDay(CalendarDate date) {
        return date != null
                && date.season() == letterSeason()
                && letterDayFor(date.daysPerSeason()) == date.day();
    }
}
