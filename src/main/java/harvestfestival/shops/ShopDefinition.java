package harvestfestival.shops;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import harvestfestival.calendar.CalendarDate;
import harvestfestival.calendar.Season;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.resources.Identifier;

/** Data-driven definition of an NPC shop loaded from datapacks. */
public record ShopDefinition(
        Identifier id,
        Identifier npcId,
        String nameKey,
        ShopHours hours,
        List<ShopListing> listings,
        boolean acceptsShippingItems,
        List<ShopSellRule> sellRules,
        Optional<Identifier> requiresQuest,
        Optional<Identifier> festival,
        List<String> greetings
) {
    public ShopDefinition(
            Identifier id,
            Identifier npcId,
            String nameKey,
            ShopHours hours,
            List<ShopListing> listings) {
        this(id, npcId, nameKey, hours, listings, false, List.of(), Optional.empty(), Optional.empty(), List.of());
    }

    public ShopDefinition(
            Identifier id,
            Identifier npcId,
            String nameKey,
            ShopHours hours,
            List<ShopListing> listings,
            boolean acceptsShippingItems,
            List<ShopSellRule> sellRules) {
        this(id, npcId, nameKey, hours, listings, acceptsShippingItems, sellRules, Optional.empty(), Optional.empty(), List.of());
    }

    public ShopDefinition(
            Identifier id,
            Identifier npcId,
            String nameKey,
            ShopHours hours,
            List<ShopListing> listings,
            boolean acceptsShippingItems,
            List<ShopSellRule> sellRules,
            Optional<Identifier> requiresQuest) {
        this(id, npcId, nameKey, hours, listings, acceptsShippingItems, sellRules, requiresQuest, Optional.empty(), List.of());
    }

    public ShopDefinition(
            Identifier id,
            Identifier npcId,
            String nameKey,
            ShopHours hours,
            List<ShopListing> listings,
            boolean acceptsShippingItems,
            List<ShopSellRule> sellRules,
            Optional<Identifier> requiresQuest,
            Optional<Identifier> festival) {
        this(id, npcId, nameKey, hours, listings, acceptsShippingItems, sellRules, requiresQuest, festival, List.of());
    }

    public static final Codec<ShopDefinition> CODEC = RecordCodecBuilder.<RawShop>create(i -> i.group(
            Identifier.CODEC.fieldOf("id").forGetter(RawShop::id),
            Identifier.CODEC.fieldOf("npc").forGetter(RawShop::npcId),
            Codec.STRING.optionalFieldOf("name_key").forGetter(RawShop::nameKey),
            ShopHours.CODEC.fieldOf("hours").forGetter(RawShop::hours),
            ShopListing.CODEC.listOf().validate(list -> {
                if (list.isEmpty()) {
                    return DataResult.error(() -> "Shop must contain at least one listing");
                }
                Set<String> ids = new HashSet<>();
                for (ShopListing listing : list) {
                    if (!ids.add(listing.id())) {
                        return DataResult.error(() -> "Duplicate listing id in shop: " + listing.id());
                    }
                }
                return DataResult.success(list);
            }).fieldOf("listings").forGetter(RawShop::listings),
            Codec.BOOL.optionalFieldOf("accepts_shipping_items", false).forGetter(RawShop::acceptsShippingItems),
            ShopSellRule.CODEC.listOf().validate(list -> {
                Set<String> ids = new HashSet<>();
                for (ShopSellRule rule : list) {
                    if (!ids.add(rule.id())) {
                        return DataResult.error(() -> "Duplicate sell rule id in shop: " + rule.id());
                    }
                }
                return DataResult.success(list);
            }).optionalFieldOf("sell_rules", List.of()).forGetter(RawShop::sellRules),
            Identifier.CODEC.optionalFieldOf("requires_quest").forGetter(RawShop::requiresQuest),
            Identifier.CODEC.optionalFieldOf("festival").forGetter(RawShop::festival),
            Codec.STRING.listOf().optionalFieldOf("greetings", List.of()).forGetter(RawShop::greetings)
    ).apply(i, RawShop::new)).flatXmap(
            raw -> {
                String resolvedNameKey = raw.nameKey()
                        .filter(s -> !s.isBlank())
                        .orElseGet(() -> defaultNameKey(raw.id()));
                return DataResult.success(new ShopDefinition(
                        raw.id(),
                        raw.npcId(),
                        resolvedNameKey,
                        raw.hours(),
                        raw.listings(),
                        raw.acceptsShippingItems(),
                        raw.sellRules(),
                        raw.requiresQuest(),
                        raw.festival(),
                        raw.greetings()));
            },
            def -> DataResult.success(new RawShop(
                    def.id(),
                    def.npcId(),
                    Optional.of(def.nameKey()),
                    def.hours(),
                    def.listings(),
                    def.acceptsShippingItems(),
                    def.sellRules(),
                    def.requiresQuest(),
                    def.festival(),
                    def.greetings()))
    );

    public ShopDefinition {
        if (id == null || npcId == null || hours == null) {
            throw new IllegalArgumentException("Shop id, npcId, and hours are required");
        }
        if (nameKey == null || nameKey.isBlank()) {
            nameKey = defaultNameKey(id);
        }
        if (listings == null || listings.isEmpty()) {
            throw new IllegalArgumentException("Shop must contain at least one listing");
        }
        Set<String> seen = new HashSet<>();
        for (ShopListing listing : listings) {
            if (!seen.add(listing.id())) {
                throw new IllegalArgumentException("Duplicate listing id in shop " + id + ": " + listing.id());
            }
        }
        listings = List.copyOf(listings);
        if (sellRules == null) {
            sellRules = List.of();
        } else {
            Set<String> seenRules = new HashSet<>();
            for (ShopSellRule rule : sellRules) {
                if (!seenRules.add(rule.id())) {
                    throw new IllegalArgumentException("Duplicate sell rule id in shop " + id + ": " + rule.id());
                }
            }
            sellRules = List.copyOf(sellRules);
        }
        requiresQuest = requiresQuest == null ? Optional.empty() : requiresQuest;
        festival = festival == null ? Optional.empty() : festival;
        greetings = greetings == null
                ? List.of()
                : greetings.stream().filter(s -> s != null && !s.isBlank()).toList();
    }

    public boolean isHolidayShop() {
        return festival.isPresent();
    }

    public boolean isUnlocked(Predicate<Identifier> completedQuests) {
        return requiresQuest.isEmpty() || completedQuests.test(requiresQuest.get());
    }

    public static String defaultNameKey(Identifier id) {
        return id.getNamespace() + ".shop." + id.getPath();
    }

    public boolean canSell() {
        return acceptsShippingItems
                || !sellRules.isEmpty()
                || listings.stream().anyMatch(ShopListing::isDemolition);
    }

    public Optional<ShopListing> findListing(String listingId) {
        for (ShopListing listing : listings) {
            if (listing.id().equals(listingId)) {
                return Optional.of(listing);
            }
        }
        return Optional.empty();
    }

    public Optional<ShopSellRule> findSellRule(String ruleId) {
        for (ShopSellRule rule : sellRules) {
            if (rule.id().equals(ruleId)) {
                return Optional.of(rule);
            }
        }
        return Optional.empty();
    }

    public List<ShopListing> listingsForSeason(Season season) {
        return listings.stream()
                .filter(listing -> !listing.isDemolition() && listing.isAvailableIn(season))
                .toList();
    }

    public List<ShopListing> listingsFor(Season season, Predicate<Identifier> completedQuests) {
        return buyListingsFor(season, completedQuests, false);
    }

    public List<ShopListing> listingsFor(
            Season season, Predicate<Identifier> completedQuests, boolean marriageEligible) {
        return buyListingsFor(season, completedQuests, marriageEligible);
    }

    public List<ShopListing> buyListingsFor(
            Season season, Predicate<Identifier> completedQuests, boolean marriageEligible) {
        return buyListingsFor(season, completedQuests, marriageEligible, id -> false);
    }

    public List<ShopListing> buyListingsFor(
            Season season,
            Predicate<Identifier> completedQuests,
            boolean marriageEligible,
            Predicate<Identifier> obtainedItems) {
        return listings.stream()
                .filter(listing -> !listing.isDemolition()
                        && listing.isAvailableFor(season, completedQuests, marriageEligible, obtainedItems))
                .toList();
    }

    public List<ShopListing> buyListingsFor(
            CalendarDate date, Predicate<Identifier> completedQuests, boolean marriageEligible) {
        return buyListingsFor(date, completedQuests, marriageEligible, id -> false);
    }

    public List<ShopListing> buyListingsFor(
            CalendarDate date,
            Predicate<Identifier> completedQuests,
            boolean marriageEligible,
            Predicate<Identifier> obtainedItems) {
        return listings.stream()
                .filter(listing -> !listing.isDemolition()
                        && listing.isAvailableFor(date, completedQuests, marriageEligible, obtainedItems))
                .toList();
    }

    public List<ShopListing> demolishListingsFor(
            Season season, Predicate<Identifier> completedQuests, boolean marriageEligible) {
        return demolishListingsFor(season, completedQuests, marriageEligible, id -> false);
    }

    public List<ShopListing> demolishListingsFor(
            Season season,
            Predicate<Identifier> completedQuests,
            boolean marriageEligible,
            Predicate<Identifier> obtainedItems) {
        return listings.stream()
                .filter(listing -> listing.isDemolition()
                        && listing.isAvailableFor(season, completedQuests, marriageEligible, obtainedItems))
                .toList();
    }

    private record RawShop(
            Identifier id,
            Identifier npcId,
            Optional<String> nameKey,
            ShopHours hours,
            List<ShopListing> listings,
            boolean acceptsShippingItems,
            List<ShopSellRule> sellRules,
            Optional<Identifier> requiresQuest,
            Optional<Identifier> festival,
            List<String> greetings
    ) {}
}
