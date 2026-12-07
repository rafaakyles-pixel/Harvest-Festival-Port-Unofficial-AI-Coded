package harvestfestival.shops;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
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
        List<ShopListing> listings
) {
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
            }).fieldOf("listings").forGetter(RawShop::listings)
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
                        raw.listings()));
            },
            def -> DataResult.success(new RawShop(
                    def.id(),
                    def.npcId(),
                    Optional.of(def.nameKey()),
                    def.hours(),
                    def.listings()))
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
    }

    public static String defaultNameKey(Identifier id) {
        return id.getNamespace() + ".shop." + id.getPath();
    }

    public Optional<ShopListing> findListing(String listingId) {
        for (ShopListing listing : listings) {
            if (listing.id().equals(listingId)) {
                return Optional.of(listing);
            }
        }
        return Optional.empty();
    }

    public List<ShopListing> listingsForSeason(Season season) {
        return listings.stream()
                .filter(listing -> listing.isAvailableIn(season))
                .toList();
    }

    public List<ShopListing> listingsFor(Season season, Predicate<Identifier> completedQuests) {
        return listingsFor(season, completedQuests, false);
    }

    public List<ShopListing> listingsFor(
            Season season, Predicate<Identifier> completedQuests, boolean marriageEligible) {
        return listings.stream()
                .filter(listing -> listing.isAvailableFor(season, completedQuests, marriageEligible))
                .toList();
    }

    private record RawShop(
            Identifier id,
            Identifier npcId,
            Optional<String> nameKey,
            ShopHours hours,
            List<ShopListing> listings
    ) {}
}
