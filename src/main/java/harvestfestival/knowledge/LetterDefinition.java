package harvestfestival.knowledge;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import harvestfestival.calendar.CalendarDate;
import harvestfestival.calendar.Season;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.resources.Identifier;

/** Data-driven mailbox letter definition loaded from data/&lt;namespace&gt;/letters/*.json. */
public record LetterDefinition(
        Identifier id,
        String textKey,
        LetterPriority priority,
        boolean townLetter,
        boolean rejectable,
        Optional<Integer> expiryDays,
        Optional<FestivalLink> festival
) {
    public record FestivalLink(Identifier id, Season season) {
        public static final Codec<FestivalLink> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Identifier.CODEC.fieldOf("id").forGetter(FestivalLink::id),
                Season.CODEC.fieldOf("season").forGetter(FestivalLink::season)
        ).apply(instance, FestivalLink::new));

        public FestivalLink {
            Objects.requireNonNull(id, "festival id");
            Objects.requireNonNull(season, "festival season");
        }
    }

    public static final Codec<LetterDefinition> CODEC = RecordCodecBuilder.<RawLetter>create(instance -> instance.group(
            Identifier.CODEC.fieldOf("id").forGetter(RawLetter::id),
            Codec.STRING.optionalFieldOf("text_key").forGetter(RawLetter::textKey),
            LetterPriority.CODEC.optionalFieldOf("priority", LetterPriority.NORMAL).forGetter(RawLetter::priority),
            Codec.BOOL.optionalFieldOf("town_letter", false).forGetter(RawLetter::townLetter),
            Codec.BOOL.optionalFieldOf("rejectable", false).forGetter(RawLetter::rejectable),
            Codec.INT.optionalFieldOf("expiry_days").forGetter(RawLetter::expiryDays),
            FestivalLink.CODEC.optionalFieldOf("festival").forGetter(RawLetter::festival)
    ).apply(instance, RawLetter::new)).flatXmap(
            raw -> {
                if (raw.expiryDays().isPresent() && raw.expiryDays().get() < 0) {
                    return DataResult.error(() -> "expiry_days must be >= 0 for letter " + raw.id());
                }
                return DataResult.success(new LetterDefinition(
                        raw.id(),
                        raw.textKey().filter(s -> !s.isBlank()).orElseGet(() -> defaultTextKey(raw.id())),
                        raw.priority(),
                        raw.townLetter(),
                        raw.rejectable(),
                        raw.expiryDays(),
                        raw.festival()));
            },
            def -> DataResult.success(new RawLetter(
                    def.id(),
                    Optional.of(def.textKey()),
                    def.priority(),
                    def.townLetter(),
                    def.rejectable(),
                    def.expiryDays(),
                    def.festival())));

    public LetterDefinition {
        Objects.requireNonNull(id, "id");
        textKey = (textKey == null || textKey.isBlank()) ? defaultTextKey(id) : textKey;
        priority = priority == null ? LetterPriority.NORMAL : priority;
        expiryDays = expiryDays == null ? Optional.empty() : expiryDays;
        festival = festival == null ? Optional.empty() : festival;
    }

    public static String defaultTextKey(Identifier id) {
        return id.getNamespace() + ".letter." + id.getPath();
    }

    /** Scales a base 30-day-season expiry duration proportionally to {@code daysPerSeason}. */
    public static int scaledExpiryDays(int baseDays, int daysPerSeason) {
        if (baseDays <= 0) {
            return 0;
        }
        return Math.max(1, (int) Math.round((double) baseDays * Math.max(1, daysPerSeason) / CalendarDate.DAYS_PER_SEASON));
    }

    public boolean isExpired(CalendarDate today, int daysInMail) {
        if (festival.isPresent() && today.season() != festival.get().season()) {
            return true;
        }
        if (expiryDays.isPresent() && expiryDays.get() > 0) {
            int limit = scaledExpiryDays(expiryDays.get(), today.daysPerSeason());
            return daysInMail >= limit;
        }
        return false;
    }

    private record RawLetter(
            Identifier id,
            Optional<String> textKey,
            LetterPriority priority,
            boolean townLetter,
            boolean rejectable,
            Optional<Integer> expiryDays,
            Optional<FestivalLink> festival
    ) {}
}
