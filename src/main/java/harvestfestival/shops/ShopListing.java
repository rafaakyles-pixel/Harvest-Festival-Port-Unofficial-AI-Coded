package harvestfestival.shops;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import harvestfestival.calendar.Season;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.resources.Identifier;

/** Single purchasable entry in a shop catalog with optional season, daily stock, quest, and marriage filters. */
public record ShopListing(
        String id,
        Identifier item,
        int count,
        long cost,
        List<Season> seasons,
        Optional<Integer> stock,
        Optional<Identifier> requiresQuest,
        boolean requiresMarriageEligible,
        List<Identifier> notes
) {
    public ShopListing(
            String id,
            Identifier item,
            int count,
            long cost,
            List<Season> seasons,
            Optional<Integer> stock) {
        this(id, item, count, cost, seasons, stock, Optional.empty(), false, List.of());
    }

    public ShopListing(
            String id,
            Identifier item,
            int count,
            long cost,
            List<Season> seasons,
            Optional<Integer> stock,
            Optional<Identifier> requiresQuest) {
        this(id, item, count, cost, seasons, stock, requiresQuest, false, List.of());
    }

    public ShopListing(
            String id,
            Identifier item,
            int count,
            long cost,
            List<Season> seasons,
            Optional<Integer> stock,
            Optional<Identifier> requiresQuest,
            boolean requiresMarriageEligible) {
        this(id, item, count, cost, seasons, stock, requiresQuest, requiresMarriageEligible, List.of());
    }

    public static final int MAX_COUNT = 64;
    public static final int MAX_STOCK = 10_000;

    public static final Codec<ShopListing> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.validate(raw -> raw.isBlank()
                    ? DataResult.error(() -> "Shop listing id cannot be blank")
                    : DataResult.success(raw))
                    .fieldOf("id").forGetter(ShopListing::id),
            Identifier.CODEC.fieldOf("item").forGetter(ShopListing::item),
            Codec.intRange(1, MAX_COUNT).optionalFieldOf("count", 1).forGetter(ShopListing::count),
            Codec.LONG.validate(v -> v >= 0L
                    ? DataResult.success(v)
                    : DataResult.error(() -> "Shop listing cost cannot be negative: " + v))
                    .fieldOf("cost").forGetter(ShopListing::cost),
            Season.CODEC.listOf().optionalFieldOf("seasons", List.of()).forGetter(ShopListing::seasons),
            Codec.intRange(1, MAX_STOCK).optionalFieldOf("stock").forGetter(ShopListing::stock),
            Identifier.CODEC.optionalFieldOf("requires_quest").forGetter(ShopListing::requiresQuest),
            Codec.BOOL.optionalFieldOf("requires_marriage_eligible", false).forGetter(ShopListing::requiresMarriageEligible),
            Identifier.CODEC.listOf().optionalFieldOf("notes", List.of()).forGetter(ShopListing::notes)
    ).apply(i, ShopListing::new));

    public ShopListing {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Shop listing id cannot be blank");
        }
        if (item == null) {
            throw new IllegalArgumentException("Shop listing item cannot be null");
        }
        if (count < 1 || count > MAX_COUNT) {
            throw new IllegalArgumentException("Shop listing count out of range [1.." + MAX_COUNT + "]: " + count);
        }
        if (cost < 0L) {
            throw new IllegalArgumentException("Shop listing cost cannot be negative: " + cost);
        }
        seasons = seasons == null ? List.of() : List.copyOf(seasons);
        if (stock == null) {
            stock = Optional.empty();
        }
        if (stock.isPresent() && (stock.get() < 1 || stock.get() > MAX_STOCK)) {
            throw new IllegalArgumentException("Shop listing stock out of range [1.." + MAX_STOCK + "]: " + stock.get());
        }
        if (requiresQuest == null) {
            requiresQuest = Optional.empty();
        }
        notes = notes == null ? List.of() : List.copyOf(notes);
    }

    public boolean isAvailableIn(Season season) {
        return seasons.isEmpty() || seasons.contains(season);
    }

    public boolean isUnlocked(Predicate<Identifier> completedQuests) {
        return isUnlocked(completedQuests, false);
    }

    public boolean isUnlocked(Predicate<Identifier> completedQuests, boolean marriageEligible) {
        return (requiresQuest.isEmpty() || completedQuests.test(requiresQuest.get()))
                && (!requiresMarriageEligible || marriageEligible);
    }

    public boolean isAvailableFor(Season season, Predicate<Identifier> completedQuests) {
        return isAvailableFor(season, completedQuests, false);
    }

    public boolean isAvailableFor(Season season, Predicate<Identifier> completedQuests, boolean marriageEligible) {
        return isAvailableIn(season) && isUnlocked(completedQuests, marriageEligible);
    }

    public boolean hasStockLimit() {
        return stock.isPresent();
    }

    /** Returns remaining daily stock, or -1 if unlimited. */
    public int remainingStock(int purchasedToday) {
        return stock.map(max -> Math.max(0, max - Math.max(0, purchasedToday))).orElse(-1);
    }
}
