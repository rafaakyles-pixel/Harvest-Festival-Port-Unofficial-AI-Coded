package harvestfestival.calendar;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** An annual date, independent of the year in the world calendar. */
public record BirthdayDate(Season season, int day) {
    private static final Season[] SEASONS = Season.values();
    public static final Codec<BirthdayDate> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Season.CODEC.fieldOf("season").forGetter(BirthdayDate::season),
            Codec.intRange(1, CalendarDate.DAYS_PER_SEASON).fieldOf("day").forGetter(BirthdayDate::day)
    ).apply(instance, BirthdayDate::new));
    public static final StreamCodec<ByteBuf, BirthdayDate> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.idMapper(index -> {
                if (index < 0 || index >= SEASONS.length) {
                    throw new IllegalArgumentException("Unknown season ordinal: " + index);
                }
                return SEASONS[index];
            }, Season::ordinal), BirthdayDate::season,
            ByteBufCodecs.VAR_INT, BirthdayDate::day,
            BirthdayDate::new);

    public BirthdayDate {
        CalendarDate.of(day, season, 1);
    }

    public int dayFor(int daysPerSeason) {
        return CalendarDate.scaleDay(day, daysPerSeason);
    }

    public boolean matches(CalendarDate date) {
        return date != null && season == date.season() && dayFor(date.daysPerSeason()) == date.day();
    }
}
