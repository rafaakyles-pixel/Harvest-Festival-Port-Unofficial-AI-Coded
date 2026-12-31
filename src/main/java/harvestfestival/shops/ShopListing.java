package harvestfestival.shops;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import harvestfestival.calendar.CalendarDate;
import harvestfestival.calendar.Season;
import harvestfestival.core.HfCore;
import harvestfestival.core.SizeableContract;
import harvestfestival.core.SizeableSize;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.DyedItemColor;

/** Single purchasable, blueprint, or demolition entry in a shop catalog. */
public record ShopListing(
        String id,
        Identifier item,
        int count,
        long cost,
        List<Season> seasons,
        Optional<Integer> stock,
        Optional<Identifier> requiresQuest,
        boolean requiresMarriageEligible,
        List<Identifier> notes,
        List<ShopMaterialRequirement> materials,
        Optional<Identifier> buildingId,
        List<Identifier> requiresBuildings,
        Optional<Identifier> demolishBuilding,
        long refund,
        DateGate dateGate,
        Presentation presentation,
        Optional<Identifier> requiresObtained
) {
    private record UnlockGate(
            Optional<Identifier> requiresQuest,
            boolean requiresMarriageEligible,
            Optional<Identifier> requiresObtained
    ) {
        static final MapCodec<UnlockGate> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Identifier.CODEC.optionalFieldOf("requires_quest").forGetter(UnlockGate::requiresQuest),
                Codec.BOOL.optionalFieldOf("requires_marriage_eligible", false).forGetter(UnlockGate::requiresMarriageEligible),
                Identifier.CODEC.optionalFieldOf("requires_obtained").forGetter(UnlockGate::requiresObtained)
        ).apply(i, UnlockGate::new));
    }

    public record Presentation(
            Optional<Identifier> spawnEntity,
            String displayNameKey,
            String tooltipKey,
            Optional<Integer> dyeColor,
            Optional<SizeableSize> sizeableSize) {
        public static final Presentation NONE =
                new Presentation(Optional.empty(), "", "", Optional.empty(), Optional.empty());

        public static final MapCodec<Presentation> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Identifier.CODEC.optionalFieldOf("spawn_entity").forGetter(Presentation::spawnEntity),
                Codec.STRING.optionalFieldOf("display_name_key", "").forGetter(Presentation::displayNameKey),
                Codec.STRING.optionalFieldOf("tooltip_key", "").forGetter(Presentation::tooltipKey),
                Codec.intRange(0, 0xFFFFFF).optionalFieldOf("dye_color").forGetter(Presentation::dyeColor),
                SizeableSize.CODEC.optionalFieldOf("size").forGetter(Presentation::sizeableSize)
        ).apply(i, Presentation::new));

        public Presentation(Optional<Identifier> spawnEntity, String displayNameKey, String tooltipKey) {
            this(spawnEntity, displayNameKey, tooltipKey, Optional.empty(), Optional.empty());
        }

        public Presentation {
            spawnEntity = spawnEntity == null ? Optional.empty() : spawnEntity;
            displayNameKey = displayNameKey == null ? "" : displayNameKey;
            tooltipKey = tooltipKey == null ? "" : tooltipKey;
            dyeColor = dyeColor == null ? Optional.empty() : dyeColor;
            if (dyeColor.isPresent() && (dyeColor.get() < 0 || dyeColor.get() > 0xFFFFFF)) {
                throw new IllegalArgumentException("Shop listing dyeColor out of range [0..0xFFFFFF]: " + dyeColor.get());
            }
            sizeableSize = sizeableSize == null ? Optional.empty() : sizeableSize;
        }
    }

    public record DateGate(int minYear, long minElapsedDays) {
        public static final DateGate NONE = new DateGate(1, 0L);

        public static final MapCodec<DateGate> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.INT.validate(v -> v >= 1
                        ? DataResult.success(v)
                        : DataResult.error(() -> "Shop listing min_year must be >= 1: " + v))
                        .optionalFieldOf("min_year", 1).forGetter(DateGate::minYear),
                Codec.LONG.validate(v -> v >= 0L
                        ? DataResult.success(v)
                        : DataResult.error(() -> "Shop listing min_elapsed_days must be >= 0: " + v))
                        .optionalFieldOf("min_elapsed_days", 0L).forGetter(DateGate::minElapsedDays)
        ).apply(i, DateGate::new));

        public DateGate {
            if (minYear < 1) {
                throw new IllegalArgumentException("minYear must be >= 1: " + minYear);
            }
            if (minElapsedDays < 0L) {
                throw new IllegalArgumentException("minElapsedDays must be >= 0: " + minElapsedDays);
            }
        }

        public boolean isSatisfiedOn(CalendarDate date) {
            return date.year() >= minYear && date.elapsedDays() >= minElapsedDays;
        }
    }

    public static final Identifier BLUEPRINT_ITEM_ID =
            Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "blueprint");
    public static final int MAX_COUNT = 64;
    public static final int MAX_STOCK = 10_000;

    public ShopListing(
            String id,
            Identifier item,
            int count,
            long cost,
            List<Season> seasons,
            Optional<Integer> stock) {
        this(id, item, count, cost, seasons, stock, Optional.empty(), false, List.of(),
                List.of(), Optional.empty(), List.of(), Optional.empty(), 0L, DateGate.NONE);
    }

    public ShopListing(
            String id,
            Identifier item,
            int count,
            long cost,
            List<Season> seasons,
            Optional<Integer> stock,
            Optional<Identifier> requiresQuest) {
        this(id, item, count, cost, seasons, stock, requiresQuest, false, List.of(),
                List.of(), Optional.empty(), List.of(), Optional.empty(), 0L, DateGate.NONE);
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
        this(id, item, count, cost, seasons, stock, requiresQuest, requiresMarriageEligible, List.of(),
                List.of(), Optional.empty(), List.of(), Optional.empty(), 0L, DateGate.NONE);
    }

    public ShopListing(
            String id,
            Identifier item,
            int count,
            long cost,
            List<Season> seasons,
            Optional<Integer> stock,
            Optional<Identifier> requiresQuest,
            boolean requiresMarriageEligible,
            List<Identifier> notes) {
        this(id, item, count, cost, seasons, stock, requiresQuest, requiresMarriageEligible, notes,
                List.of(), Optional.empty(), List.of(), Optional.empty(), 0L, DateGate.NONE);
    }

    public ShopListing(
            String id,
            Identifier item,
            int count,
            long cost,
            List<Season> seasons,
            Optional<Integer> stock,
            Optional<Identifier> requiresQuest,
            boolean requiresMarriageEligible,
            List<Identifier> notes,
            List<ShopMaterialRequirement> materials,
            Optional<Identifier> buildingId,
            List<Identifier> requiresBuildings,
            Optional<Identifier> demolishBuilding,
            long refund) {
        this(id, item, count, cost, seasons, stock, requiresQuest, requiresMarriageEligible, notes,
                materials, buildingId, requiresBuildings, demolishBuilding, refund, DateGate.NONE, Presentation.NONE);
    }

    public ShopListing(
            String id,
            Identifier item,
            int count,
            long cost,
            List<Season> seasons,
            Optional<Integer> stock,
            Optional<Identifier> requiresQuest,
            boolean requiresMarriageEligible,
            List<Identifier> notes,
            List<ShopMaterialRequirement> materials,
            Optional<Identifier> buildingId,
            List<Identifier> requiresBuildings,
            Optional<Identifier> demolishBuilding,
            long refund,
            DateGate dateGate) {
        this(id, item, count, cost, seasons, stock, requiresQuest, requiresMarriageEligible, notes,
                materials, buildingId, requiresBuildings, demolishBuilding, refund, dateGate, Presentation.NONE, Optional.empty());
    }

    public ShopListing(
            String id,
            Identifier item,
            int count,
            long cost,
            List<Season> seasons,
            Optional<Integer> stock,
            Optional<Identifier> requiresQuest,
            boolean requiresMarriageEligible,
            List<Identifier> notes,
            List<ShopMaterialRequirement> materials,
            Optional<Identifier> buildingId,
            List<Identifier> requiresBuildings,
            Optional<Identifier> demolishBuilding,
            long refund,
            DateGate dateGate,
            Presentation presentation) {
        this(id, item, count, cost, seasons, stock, requiresQuest, requiresMarriageEligible, notes,
                materials, buildingId, requiresBuildings, demolishBuilding, refund, dateGate, presentation, Optional.empty());
    }

    public static final Codec<ShopListing> CODEC = RecordCodecBuilder.<RawListing>create(i -> i.group(
            Codec.STRING.validate(raw -> raw.isBlank()
                    ? DataResult.error(() -> "Shop listing id cannot be blank")
                    : DataResult.success(raw))
                    .fieldOf("id").forGetter(RawListing::id),
            Identifier.CODEC.optionalFieldOf("item").forGetter(RawListing::item),
            Codec.intRange(1, MAX_COUNT).optionalFieldOf("count", 1).forGetter(RawListing::count),
            Codec.LONG.validate(v -> v >= 0L
                    ? DataResult.success(v)
                    : DataResult.error(() -> "Shop listing cost cannot be negative: " + v))
                    .optionalFieldOf("cost").forGetter(RawListing::cost),
            Season.CODEC.listOf().optionalFieldOf("seasons", List.of()).forGetter(RawListing::seasons),
            Codec.intRange(1, MAX_STOCK).optionalFieldOf("stock").forGetter(RawListing::stock),
            UnlockGate.MAP_CODEC.forGetter(RawListing::unlockGate),
            Identifier.CODEC.listOf().optionalFieldOf("notes", List.of()).forGetter(RawListing::notes),
            ShopMaterialRequirement.CODEC.listOf().optionalFieldOf("materials", List.of()).forGetter(RawListing::materials),
            Identifier.CODEC.optionalFieldOf("building_id").forGetter(RawListing::buildingId),
            Identifier.CODEC.listOf().optionalFieldOf("requires_buildings", List.of()).forGetter(RawListing::requiresBuildings),
            Identifier.CODEC.optionalFieldOf("demolish_building").forGetter(RawListing::demolishBuilding),
            Codec.LONG.validate(v -> v >= 0L
                    ? DataResult.success(v)
                    : DataResult.error(() -> "Shop listing refund cannot be negative: " + v))
                    .optionalFieldOf("refund", 0L).forGetter(RawListing::refund),
            DateGate.MAP_CODEC.forGetter(RawListing::dateGate),
            Presentation.MAP_CODEC.forGetter(RawListing::presentation)
    ).apply(i, RawListing::new)).flatXmap(
            raw -> {
                boolean hasBuilding = raw.buildingId().isPresent();
                boolean hasDemolish = raw.demolishBuilding().isPresent();
                boolean hasEntity = raw.presentation().spawnEntity().isPresent();
                if (hasBuilding && hasDemolish) {
                    return DataResult.error(() -> "Shop listing cannot specify both 'building_id' and 'demolish_building': " + raw.id());
                }
                if (hasEntity && (hasBuilding || hasDemolish)) {
                    return DataResult.error(() -> "Shop listing cannot combine 'spawn_entity' with 'building_id' or 'demolish_building': " + raw.id());
                }
                if (raw.refund() > 0L && !hasDemolish) {
                    return DataResult.error(() -> "Shop listing 'refund' requires 'demolish_building': " + raw.id());
                }
                Identifier resolvedItem = raw.item().orElse(hasBuilding || hasDemolish ? BLUEPRINT_ITEM_ID : null);
                if (resolvedItem == null) {
                    return DataResult.error(() -> "Shop listing must specify 'item', 'building_id', or 'demolish_building': " + raw.id());
                }
                long resolvedCost = raw.cost().orElse(hasDemolish ? 0L : -1L);
                if (resolvedCost < 0L) {
                    return DataResult.error(() -> "Shop listing must specify non-negative 'cost': " + raw.id());
                }
                return DataResult.success(new ShopListing(
                        raw.id(),
                        resolvedItem,
                        raw.count(),
                        resolvedCost,
                        raw.seasons(),
                        raw.stock(),
                        raw.unlockGate().requiresQuest(),
                        raw.unlockGate().requiresMarriageEligible(),
                        raw.notes(),
                        raw.materials(),
                        raw.buildingId(),
                        raw.requiresBuildings(),
                        raw.demolishBuilding(),
                        raw.refund(),
                        raw.dateGate(),
                        raw.presentation(),
                        raw.unlockGate().requiresObtained()));
            },
            listing -> DataResult.success(new RawListing(
                    listing.id(),
                    Optional.of(listing.item()),
                    listing.count(),
                    Optional.of(listing.cost()),
                    listing.seasons(),
                    listing.stock(),
                    new UnlockGate(listing.requiresQuest(), listing.requiresMarriageEligible(), listing.requiresObtained()),
                    listing.notes(),
                    listing.materials(),
                    listing.buildingId(),
                    listing.requiresBuildings(),
                    listing.demolishBuilding(),
                    listing.refund(),
                    listing.dateGate(),
                    listing.presentation()))
    );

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
        stock = stock == null ? Optional.empty() : stock;
        if (stock.isPresent() && (stock.get() < 1 || stock.get() > MAX_STOCK)) {
            throw new IllegalArgumentException("Shop listing stock out of range [1.." + MAX_STOCK + "]: " + stock.get());
        }
        requiresQuest = requiresQuest == null ? Optional.empty() : requiresQuest;
        notes = notes == null ? List.of() : List.copyOf(notes);
        materials = materials == null ? List.of() : List.copyOf(materials);
        buildingId = buildingId == null ? Optional.empty() : buildingId;
        requiresBuildings = requiresBuildings == null ? List.of() : List.copyOf(requiresBuildings);
        demolishBuilding = demolishBuilding == null ? Optional.empty() : demolishBuilding;
        if (buildingId.isPresent() && demolishBuilding.isPresent()) {
            throw new IllegalArgumentException("Shop listing cannot specify both buildingId and demolishBuilding: " + id);
        }
        presentation = presentation == null ? Presentation.NONE : presentation;
        if (presentation.spawnEntity().isPresent() && (buildingId.isPresent() || demolishBuilding.isPresent())) {
            throw new IllegalArgumentException("Shop listing cannot combine spawnEntity with buildingId or demolishBuilding: " + id);
        }
        if (refund < 0L) {
            throw new IllegalArgumentException("Shop listing refund cannot be negative: " + refund);
        }
        if (refund > 0L && demolishBuilding.isEmpty()) {
            throw new IllegalArgumentException("Shop listing refund requires demolishBuilding: " + id);
        }
        dateGate = dateGate == null ? DateGate.NONE : dateGate;
        requiresObtained = requiresObtained == null ? Optional.empty() : requiresObtained;
    }

    public int minYear() {
        return dateGate.minYear();
    }

    public long minElapsedDays() {
        return dateGate.minElapsedDays();
    }

    public boolean isAvailableOn(CalendarDate date) {
        return dateGate.isSatisfiedOn(date);
    }

    public boolean isBlueprint() {
        return buildingId.isPresent();
    }

    public boolean isDemolition() {
        return demolishBuilding.isPresent();
    }

    public boolean isEntity() {
        return presentation.spawnEntity().isPresent();
    }

    public Optional<Identifier> spawnEntity() {
        return presentation.spawnEntity();
    }

    public String displayNameKey() {
        return presentation.displayNameKey();
    }

    public String tooltipKey() {
        return presentation.tooltipKey();
    }

    public Optional<Integer> dyeColor() {
        return presentation.dyeColor();
    }

    public Optional<SizeableSize> sizeableSize() {
        return presentation.sizeableSize();
    }

    /** Creates a configured ItemStack applying dye color, sizeable tier, and custom display name when present. */
    public ItemStack createItemStack(Item resolvedItem, int stackCount) {
        ItemStack stack = new ItemStack(resolvedItem, Math.max(1, stackCount));
        dyeColor().ifPresent(rgb -> stack.set(DataComponents.DYED_COLOR, new DyedItemColor(rgb)));
        sizeableSize().ifPresent(size -> SizeableContract.withSize(stack, size));
        if (!isEntity() && !isBlueprint() && !isDemolition() && !displayNameKey().isEmpty()) {
            stack.set(
                    DataComponents.CUSTOM_NAME,
                    Component.translatable(displayNameKey()).withStyle(style -> style.withItalic(false)));
        }
        return stack;
    }

    public boolean hasMaterials() {
        return !materials.isEmpty();
    }

    public boolean isAvailableIn(Season season) {
        return seasons.isEmpty() || seasons.contains(season);
    }

    public boolean isUnlocked(Predicate<Identifier> completedQuests) {
        return isUnlocked(completedQuests, false);
    }

    public boolean isUnlocked(Predicate<Identifier> completedQuests, boolean marriageEligible) {
        return isUnlocked(completedQuests, marriageEligible, id -> false);
    }

    public boolean isUnlocked(
            Predicate<Identifier> completedQuests,
            boolean marriageEligible,
            Predicate<Identifier> obtainedItems) {
        return (requiresQuest.isEmpty() || completedQuests.test(requiresQuest.get()))
                && (!requiresMarriageEligible || marriageEligible)
                && (requiresObtained.isEmpty() || (obtainedItems != null && obtainedItems.test(requiresObtained.get())));
    }

    public boolean isAvailableFor(Season season, Predicate<Identifier> completedQuests) {
        return isAvailableFor(season, completedQuests, false, id -> false);
    }

    public boolean isAvailableFor(Season season, Predicate<Identifier> completedQuests, boolean marriageEligible) {
        return isAvailableFor(season, completedQuests, marriageEligible, id -> false);
    }

    public boolean isAvailableFor(
            Season season,
            Predicate<Identifier> completedQuests,
            boolean marriageEligible,
            Predicate<Identifier> obtainedItems) {
        return isAvailableIn(season) && isUnlocked(completedQuests, marriageEligible, obtainedItems);
    }

    public boolean isAvailableFor(CalendarDate date, Predicate<Identifier> completedQuests, boolean marriageEligible) {
        return isAvailableFor(date, completedQuests, marriageEligible, id -> false);
    }

    public boolean isAvailableFor(
            CalendarDate date,
            Predicate<Identifier> completedQuests,
            boolean marriageEligible,
            Predicate<Identifier> obtainedItems) {
        return isAvailableIn(date.season()) && isAvailableOn(date) && isUnlocked(completedQuests, marriageEligible, obtainedItems);
    }

    public boolean hasStockLimit() {
        return stock.isPresent();
    }

    /** Returns remaining daily stock, or -1 if unlimited. */
    public int remainingStock(int purchasedToday) {
        return stock.map(max -> Math.max(0, max - Math.max(0, purchasedToday))).orElse(-1);
    }

    private record RawListing(
            String id,
            Optional<Identifier> item,
            int count,
            Optional<Long> cost,
            List<Season> seasons,
            Optional<Integer> stock,
            UnlockGate unlockGate,
            List<Identifier> notes,
            List<ShopMaterialRequirement> materials,
            Optional<Identifier> buildingId,
            List<Identifier> requiresBuildings,
            Optional<Identifier> demolishBuilding,
            long refund,
            DateGate dateGate,
            Presentation presentation
    ) {}
}
