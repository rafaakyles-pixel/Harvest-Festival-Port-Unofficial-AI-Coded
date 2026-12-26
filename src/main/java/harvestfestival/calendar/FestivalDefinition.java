package harvestfestival.calendar;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Objects;
import net.minecraft.resources.Identifier;

/** Data-driven festival definition bound to a calendar date and display translation key. */
public record FestivalDefinition(
        Identifier id,
        Season season,
        int day,
        String nameKey,
        boolean shopsOpen,
        boolean affectsFestivalGrounds) {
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
            Codec.BOOL.optionalFieldOf("affects_festival_grounds", true).forGetter(FestivalDefinition::affectsFestivalGrounds)
    ).apply(instance, FestivalDefinition::new));

    public FestivalDefinition(Identifier id, Season season, int day, String nameKey) {
        this(id, season, day, nameKey, false, true);
    }

    public FestivalDefinition(Identifier id, Season season, int day, String nameKey, boolean shopsOpen) {
        this(id, season, day, nameKey, shopsOpen, true);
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
    }

    public int dayFor(int daysPerSeason) {
        return CalendarDate.scaleDay(day, daysPerSeason);
    }

    public boolean matches(CalendarDate date) {
        return date != null && date.season() == season && dayFor(date.daysPerSeason()) == date.day();
    }
}
