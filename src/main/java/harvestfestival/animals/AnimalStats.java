package harvestfestival.animals;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import harvestfestival.core.SizeableSize;
import io.netty.buffer.ByteBuf;
import java.util.NavigableMap;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.RandomSource;

/** Immutable persistent statistics for managed Harvest Festival and domesticated vanilla animals. */
public record AnimalStats(
        boolean domesticated,
        AnimalSpecies species,
        Optional<UUID> owner,
        int currentLifespan,
        int daysNotFed,
        boolean beenLoved,
        int happiness,
        boolean isSick,
        boolean wasSick,
        boolean hasDied,
        int daysPassed,
        int productsPerDay,
        int producedProducts,
        boolean golden,
        boolean treated,
        int genericTreats,
        int typeTreats,
        boolean wasOutsideInSun,
        int cleanliness,
        boolean pregnant,
        int daysPregnant,
        boolean thrown,
        long lastProcessedCycle) {

    public static final int MAX_HAPPINESS = 27_000;
    public static final int MAX_PRODUCTS_PER_DAY = 5;
    public static final int DEFAULT_AGING_DAYS = 14;
    public static final int DEFAULT_PREGNANCY_DAYS = 7;
    public static final int BABY_SPAWN_AGE_TICKS = -(24_000 * DEFAULT_AGING_DAYS);
    public static final int DAILY_GROWTH_SECONDS = 1200;
    public static final int MAX_CLEANLINESS = Byte.MAX_VALUE;
    public static final int CLEAN_STEP = 20;

    public static final AnimalStats UNMANAGED = new AnimalStats(
            false, AnimalSpecies.CHICKEN, Optional.empty(),
            0, 0, false, 0,
            false, false, false,
            0, 1, 0,
            false, false, 0, 0,
            false, 0, false, 0, false, 0L);

    private static final MapCodec<CoreData> CORE_CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.BOOL.optionalFieldOf("domesticated", false).forGetter(CoreData::domesticated),
            AnimalSpecies.CODEC.optionalFieldOf("species", AnimalSpecies.CHICKEN).forGetter(CoreData::species),
            UUIDUtil.CODEC.optionalFieldOf("owner").forGetter(CoreData::owner),
            Codec.INT.optionalFieldOf("current_lifespan", 0).forGetter(CoreData::currentLifespan),
            Codec.INT.optionalFieldOf("days_not_fed", 0).forGetter(CoreData::daysNotFed),
            Codec.BOOL.optionalFieldOf("been_loved", false).forGetter(CoreData::beenLoved),
            Codec.INT.optionalFieldOf("happiness", 0).forGetter(CoreData::happiness),
            Codec.BOOL.optionalFieldOf("is_sick", false).forGetter(CoreData::isSick),
            Codec.BOOL.optionalFieldOf("was_sick", false).forGetter(CoreData::wasSick),
            Codec.BOOL.optionalFieldOf("has_died", false).forGetter(CoreData::hasDied),
            Codec.INT.optionalFieldOf("days_passed", 0).forGetter(CoreData::daysPassed),
            Codec.INT.optionalFieldOf("products_per_day", 1).forGetter(CoreData::productsPerDay),
            Codec.INT.optionalFieldOf("produced_products", 0).forGetter(CoreData::producedProducts)
    ).apply(instance, CoreData::new));

    private static final MapCodec<ExtraData> EXTRA_CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.BOOL.optionalFieldOf("golden", false).forGetter(ExtraData::golden),
            Codec.BOOL.optionalFieldOf("treated", false).forGetter(ExtraData::treated),
            Codec.INT.optionalFieldOf("generic_treats", 0).forGetter(ExtraData::genericTreats),
            Codec.INT.optionalFieldOf("type_treats", 0).forGetter(ExtraData::typeTreats),
            Codec.BOOL.optionalFieldOf("was_outside_in_sun", false).forGetter(ExtraData::wasOutsideInSun),
            Codec.INT.optionalFieldOf("cleanliness", 0).forGetter(ExtraData::cleanliness),
            Codec.BOOL.optionalFieldOf("pregnant", false).forGetter(ExtraData::pregnant),
            Codec.INT.optionalFieldOf("days_pregnant", 0).forGetter(ExtraData::daysPregnant),
            Codec.BOOL.optionalFieldOf("thrown", false).forGetter(ExtraData::thrown),
            Codec.LONG.optionalFieldOf("last_processed_cycle", 0L).forGetter(ExtraData::lastProcessedCycle)
    ).apply(instance, ExtraData::new));

    public static final Codec<AnimalStats> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            CORE_CODEC.forGetter(AnimalStats::coreData),
            EXTRA_CODEC.forGetter(AnimalStats::extraData)
    ).apply(instance, (core, extra) -> new AnimalStats(
            core.domesticated, core.species, core.owner,
            core.currentLifespan, core.daysNotFed, core.beenLoved, core.happiness,
            core.isSick, core.wasSick, core.hasDied,
            core.daysPassed, core.productsPerDay, core.producedProducts,
            extra.golden, extra.treated, extra.genericTreats, extra.typeTreats,
            extra.wasOutsideInSun, extra.cleanliness, extra.pregnant, extra.daysPregnant,
            extra.thrown, extra.lastProcessedCycle)));

    public static final StreamCodec<ByteBuf, AnimalStats> STREAM_CODEC = ByteBufCodecs.fromCodec(CODEC);

    public AnimalStats {
        species = species == null ? AnimalSpecies.CHICKEN : species;
        owner = owner == null ? Optional.empty() : owner;
        currentLifespan = Math.max(0, currentLifespan);
        daysNotFed = Math.max(Byte.MIN_VALUE, Math.min(Byte.MAX_VALUE, daysNotFed));
        happiness = clampHappiness(happiness);
        daysPassed = Math.max(0, daysPassed);
        productsPerDay = Math.max(1, Math.min(MAX_PRODUCTS_PER_DAY, productsPerDay));
        producedProducts = Math.max(0, producedProducts);
        genericTreats = Math.max(0, genericTreats);
        typeTreats = Math.max(0, typeTreats);
        cleanliness = Math.max(Byte.MIN_VALUE, Math.min(MAX_CLEANLINESS, cleanliness));
        daysPregnant = Math.max(0, daysPregnant);
        lastProcessedCycle = Math.max(0L, lastProcessedCycle);
    }

    public static AnimalStats unmanaged() {
        return UNMANAGED;
    }

    public static AnimalStats createDefault(AnimalSpecies species, @Nullable UUID owner) {
        return new AnimalStats(
                true, species, Optional.ofNullable(owner),
                0, 0, false, 0,
                false, false, false,
                0, 1, 0,
                false, false, 0, 0,
                false, 0, false, 0, false, 0L);
    }

    public boolean hasEaten() {
        return this.daysNotFed < 0;
    }

    public boolean canProduce() {
        return this.domesticated && !this.hasDied && !this.isSick && this.producedProducts < this.productsPerDay;
    }

    public boolean isClean() {
        return this.cleanliness >= MAX_CLEANLINESS;
    }

    /** Exact death-chance denominator from AnimalStatsHF.getDeathChance(). */
    public int deathChance() {
        if (this.daysNotFed > 0) {
            return Math.max(1, 45 - this.daysNotFed * 3);
        }
        double chance = (this.happiness / (double) MAX_HAPPINESS) * 200.0;
        if (chance <= 1.0) {
            chance = 1.0;
        }
        return (int) chance;
    }

    public ActionOutcome pet() {
        if (!this.domesticated || this.beenLoved) {
            return new ActionOutcome(this, 0, false);
        }
        int delta = this.species.relationshipBonus(AnimalAction.PETTED);
        AnimalStats updated = withState(
                this.currentLifespan, this.daysNotFed, true, this.happiness + delta,
                this.isSick, this.wasSick, this.hasDied,
                this.daysPassed, this.productsPerDay, this.producedProducts,
                this.golden, this.treated, this.genericTreats, this.typeTreats,
                this.wasOutsideInSun, this.cleanliness, this.pregnant, this.daysPregnant,
                this.thrown, this.lastProcessedCycle);
        return new ActionOutcome(updated, delta, true);
    }

    public ActionOutcome feed() {
        if (!this.domesticated || this.daysNotFed < 0) {
            return new ActionOutcome(this, 0, false);
        }
        int delta = this.species.relationshipBonus(AnimalAction.FEED);
        AnimalStats updated = withState(
                this.currentLifespan, -1, this.beenLoved, this.happiness + delta,
                this.isSick, this.wasSick, this.hasDied,
                this.daysPassed, this.productsPerDay, this.producedProducts,
                this.golden, this.treated, this.genericTreats, this.typeTreats,
                this.wasOutsideInSun, this.cleanliness, this.pregnant, this.daysPregnant,
                this.thrown, this.lastProcessedCycle);
        return new ActionOutcome(updated, delta, true);
    }

    public ActionOutcome clean() {
        if (!this.domesticated || !this.species.isLivestock() || this.cleanliness >= MAX_CLEANLINESS) {
            return new ActionOutcome(this, 0, false);
        }
        int nextClean = Math.min(MAX_CLEANLINESS, this.cleanliness + CLEAN_STEP);
        int delta = nextClean >= MAX_CLEANLINESS ? this.species.relationshipBonus(AnimalAction.CLEAN) : 0;
        AnimalStats updated = withState(
                this.currentLifespan, this.daysNotFed, this.beenLoved, this.happiness + delta,
                this.isSick, this.wasSick, this.hasDied,
                this.daysPassed, this.productsPerDay, this.producedProducts,
                this.golden, this.treated, this.genericTreats, this.typeTreats,
                this.wasOutsideInSun, nextClean, this.pregnant, this.daysPregnant,
                this.thrown, this.lastProcessedCycle);
        return new ActionOutcome(updated, delta, true);
    }

    public ActionOutcome heal() {
        if (!this.domesticated || !this.isSick) {
            return new ActionOutcome(this, 0, false);
        }
        int delta = this.species.relationshipBonus(AnimalAction.HEAL);
        AnimalStats updated = withState(
                this.currentLifespan, this.daysNotFed, this.beenLoved, this.happiness + delta,
                false, this.wasSick, this.hasDied,
                this.daysPassed, this.productsPerDay, this.producedProducts,
                this.golden, this.treated, this.genericTreats, this.typeTreats,
                this.wasOutsideInSun, this.cleanliness, this.pregnant, this.daysPregnant,
                this.thrown, this.lastProcessedCycle);
        return new ActionOutcome(updated, delta, true);
    }

    public ActionOutcome hurt() {
        if (!this.domesticated) {
            return new ActionOutcome(this, 0, false);
        }
        int delta = this.species.relationshipBonus(AnimalAction.HURT);
        return affectHappiness(delta);
    }

    /** Gives a daily treat: null = generic (+20), matching species (+30), wrong species (-50). */
    public ActionOutcome treat(@Nullable AnimalSpecies treatSpecies) {
        if (!this.domesticated || this.treated) {
            return new ActionOutcome(this, 0, false);
        }
        int nextGeneric = this.genericTreats;
        int nextType = this.typeTreats;
        AnimalAction action;
        if (treatSpecies == null) {
            nextGeneric++;
            action = AnimalAction.TREAT_GENERIC;
        } else if (treatSpecies == this.species) {
            nextType++;
            action = AnimalAction.TREAT_SPECIAL;
        } else {
            action = AnimalAction.TREAT_INCORRECT;
        }
        int delta = this.species.relationshipBonus(action);
        AnimalStats updated = withState(
                this.currentLifespan, this.daysNotFed, this.beenLoved, this.happiness + delta,
                this.isSick, this.wasSick, this.hasDied,
                this.daysPassed, this.productsPerDay, this.producedProducts,
                this.golden, true, nextGeneric, nextType,
                this.wasOutsideInSun, this.cleanliness, this.pregnant, this.daysPregnant,
                this.thrown, this.lastProcessedCycle);
        return new ActionOutcome(updated, delta, true);
    }

    /** Impregnates an adult non-pregnant livestock animal with a Miracle Potion. */
    public ActionOutcome impregnate(boolean isBaby) {
        if (!this.domesticated || isBaby || !this.species.isLivestock() || this.pregnant) {
            return new ActionOutcome(this, 0, false);
        }
        int delta = this.species.relationshipBonus(AnimalAction.IMPREGNATE);
        AnimalStats updated = withState(
                this.currentLifespan, this.daysNotFed, this.beenLoved, this.happiness + delta,
                this.isSick, this.wasSick, this.hasDied,
                this.daysPassed, this.productsPerDay, this.producedProducts,
                this.golden, this.treated, this.genericTreats, this.typeTreats,
                this.wasOutsideInSun, this.cleanliness, true, 0,
                this.thrown, this.lastProcessedCycle);
        return new ActionOutcome(updated, delta, true);
    }

    /** Records a carried chicken being put down; counts as daily petting if not yet loved today. */
    public ActionOutcome dismount() {
        if (!this.domesticated || !this.species.isPoultry() || this.thrown) {
            return new ActionOutcome(this, 0, false);
        }
        int delta = this.beenLoved ? 0 : this.species.relationshipBonus(AnimalAction.PETTED);
        AnimalStats updated = withState(
                this.currentLifespan, this.daysNotFed, true, this.happiness + delta,
                this.isSick, this.wasSick, this.hasDied,
                this.daysPassed, this.productsPerDay, this.producedProducts,
                this.golden, this.treated, this.genericTreats, this.typeTreats,
                this.wasOutsideInSun, this.cleanliness, this.pregnant, this.daysPregnant,
                true, this.lastProcessedCycle);
        return new ActionOutcome(updated, delta, true);
    }

    /** Rolls litter size matching AnimalStatsLivestock.giveBirth() (1..5, 4% chance per extra baby). */
    public static int rollLitterSize(RandomSource random) {
        int count = 1;
        for (int i = 0; i < 4; i++) {
            if (random.nextDouble() * 100.0D <= 4.0D) {
                count++;
            }
        }
        return count;
    }

    public ActionOutcome affectHappiness(int delta) {
        if (!this.domesticated || delta == 0) {
            return new ActionOutcome(this, 0, false);
        }
        AnimalStats updated = withState(
                this.currentLifespan, this.daysNotFed, this.beenLoved, this.happiness + delta,
                this.isSick, this.wasSick, this.hasDied,
                this.daysPassed, this.productsPerDay, this.producedProducts,
                this.golden, this.treated, this.genericTreats, this.typeTreats,
                this.wasOutsideInSun, this.cleanliness, this.pregnant, this.daysPregnant,
                this.thrown, this.lastProcessedCycle);
        return new ActionOutcome(updated, delta, true);
    }

    public AnimalStats recordProduced(int amount) {
        if (!this.domesticated || amount <= 0) {
            return this;
        }
        int delta = this.species.relationshipBonus(AnimalAction.CLAIM_PRODUCT);
        return withState(
                this.currentLifespan, this.daysNotFed, this.beenLoved, this.happiness + delta,
                this.isSick, this.wasSick, this.hasDied,
                this.daysPassed, this.productsPerDay, this.producedProducts + amount,
                this.golden, this.treated, this.genericTreats, this.typeTreats,
                this.wasOutsideInSun, this.cleanliness, this.pregnant, this.daysPregnant,
                this.thrown, this.lastProcessedCycle);
    }

    public AnimalStats copyHappinessFrom(int parentHappiness, double percentage) {
        int copied = (int) (parentHappiness * (percentage / 100.0));
        return withState(
                this.currentLifespan, this.daysNotFed, this.beenLoved, copied,
                this.isSick, this.wasSick, this.hasDied,
                this.daysPassed, this.productsPerDay, this.producedProducts,
                this.golden, this.treated, this.genericTreats, this.typeTreats,
                this.wasOutsideInSun, this.cleanliness, this.pregnant, this.daysPregnant,
                this.thrown, this.lastProcessedCycle);
    }

    public AnimalStats markDead() {
        return withState(
                this.currentLifespan, this.daysNotFed, this.beenLoved, this.happiness,
                this.isSick, this.wasSick, true,
                this.daysPassed, this.productsPerDay, this.producedProducts,
                this.golden, this.treated, this.genericTreats, this.typeTreats,
                this.wasOutsideInSun, this.cleanliness, this.pregnant, this.daysPregnant,
                this.thrown, this.lastProcessedCycle);
    }

    /** Marks this animal as a contest winner (golden), guaranteeing large products at high happiness. */
    public AnimalStats withGolden() {
        if (!this.domesticated || this.golden) {
            return this;
        }
        return withState(
                this.currentLifespan, this.daysNotFed, this.beenLoved, this.happiness,
                this.isSick, this.wasSick, this.hasDied,
                this.daysPassed, this.productsPerDay, this.producedProducts,
                true, this.treated, this.genericTreats, this.typeTreats,
                this.wasOutsideInSun, this.cleanliness, this.pregnant, this.daysPregnant,
                this.thrown, this.lastProcessedCycle);
    }

    public AnimalStats withOwner(@Nullable UUID newOwner) {
        return new AnimalStats(
                this.domesticated, this.species, Optional.ofNullable(newOwner),
                this.currentLifespan, this.daysNotFed, this.beenLoved, this.happiness,
                this.isSick, this.wasSick, this.hasDied,
                this.daysPassed, this.productsPerDay, this.producedProducts,
                this.golden, this.treated, this.genericTreats, this.typeTreats,
                this.wasOutsideInSun, this.cleanliness, this.pregnant, this.daysPregnant,
                this.thrown, this.lastProcessedCycle);
    }

    /** Bihourly sunlight exposure check mirroring AnimalStatsHF.onBihourlyTick(), gated on health. */
    public ActionOutcome onBihourlyCheck(boolean outsideInSun) {
        if (!this.domesticated) {
            return new ActionOutcome(this, 0, false);
        }
        if (this.hasDied || this.isSick) {
            if (!this.wasOutsideInSun) {
                return new ActionOutcome(this, 0, false);
            }
            AnimalStats cleared = withState(
                    this.currentLifespan, this.daysNotFed, this.beenLoved, this.happiness,
                    this.isSick, this.wasSick, this.hasDied,
                    this.daysPassed, this.productsPerDay, this.producedProducts,
                    this.golden, this.treated, this.genericTreats, this.typeTreats,
                    false, this.cleanliness, this.pregnant, this.daysPregnant,
                    this.thrown, this.lastProcessedCycle);
            return new ActionOutcome(cleared, 0, true);
        }
        int delta = (outsideInSun && this.wasOutsideInSun)
                ? this.species.relationshipBonus(AnimalAction.OUTSIDE)
                : 0;
        if (delta == 0 && this.wasOutsideInSun == outsideInSun) {
            return new ActionOutcome(this, 0, false);
        }
        AnimalStats updated = withState(
                this.currentLifespan, this.daysNotFed, this.beenLoved, this.happiness + delta,
                this.isSick, this.wasSick, this.hasDied,
                this.daysPassed, this.productsPerDay, this.producedProducts,
                this.golden, this.treated, this.genericTreats, this.typeTreats,
                outsideInSun, this.cleanliness, this.pregnant, this.daysPregnant,
                this.thrown, this.lastProcessedCycle);
        return new ActionOutcome(updated, delta, true);
    }

    /** Weighted size selection mirroring SizeableHelper.getSizeable() / getSizeFromAnimal(). */
    public SizeableSize rollProductSize(RandomSource random) {
        if (this.golden
                && this.happiness >= (SizeableSize.LARGE.relationshipRequirement() + 3000)
                && random.nextInt(100) == 0) {
            return SizeableSize.LARGE;
        }
        NavigableMap<Double, SizeableSize> weighted = new TreeMap<>();
        double total = 0.0;
        for (SizeableSize size : SizeableSize.values()) {
            int weight = this.happiness - size.relationshipRequirement();
            if (weight > 0) {
                total += weight;
                weighted.put(total, size);
            }
        }
        if (weighted.isEmpty()) {
            return SizeableSize.SMALL;
        }
        var entry = weighted.ceilingEntry(random.nextDouble() * total);
        return entry != null ? entry.getValue() : SizeableSize.SMALL;
    }

    /** Idempotent daily progression mirroring AnimalStatsHF.newDay() and AnimalStatsLivestock. */
    public NewDayOutcome newDay(long cycle, int daysPerSeason, RandomSource random) {
        if (!this.domesticated || cycle <= 0L || cycle <= this.lastProcessedCycle) {
            return new NewDayOutcome(this, false, false, false, false, false, false);
        }

        if (this.hasDied) {
            return new NewDayOutcome(withCycle(cycle), true, true, false, false, false, false);
        }
        if (this.currentLifespan > this.species.maxLifespanDays(daysPerSeason)) {
            return new NewDayOutcome(markDead().withCycle(cycle), true, true, false, false, false, false);
        }
        if (this.currentLifespan > this.species.minLifespanDays(daysPerSeason)
                && random.nextInt(deathChance()) == 0) {
            return new NewDayOutcome(markDead().withCycle(cycle), true, true, false, false, false, false);
        }

        boolean nextSick = this.isSick;
        if (!nextSick && this.daysNotFed >= 0) {
            nextSick = true;
        } else if (nextSick && this.daysNotFed < 0) {
            nextSick = false;
        }

        int nextLifespan = this.currentLifespan + 1;
        int nextCleanliness = this.species.isLivestock() ? Math.min(0, this.cleanliness - 1) : this.cleanliness;
        int nextDaysNotFed = Math.min(Byte.MAX_VALUE, this.daysNotFed + 1);
        int nextDaysPassed = this.daysPassed + 1;

        int nextProductsPerDay = this.productsPerDay;
        int nextGenericTreats = this.genericTreats;
        int nextTypeTreats = this.typeTreats;
        if (this.treated && nextProductsPerDay < MAX_PRODUCTS_PER_DAY) {
            int requiredGeneric = this.species.genericTreatCount();
            int requiredType = this.species.typeTreatCount();
            if (nextGenericTreats >= requiredGeneric && nextTypeTreats >= requiredType) {
                nextGenericTreats -= requiredGeneric;
                nextTypeTreats -= requiredType;
                nextProductsPerDay++;
            }
        }

        boolean nextPregnant = this.pregnant;
        int nextDaysPregnant = this.daysPregnant;
        boolean gaveBirth = false;
        if (this.species.isLivestock() && nextPregnant) {
            // Single increment per day so DEFAULT_PREGNANCY_DAYS (7) lasts exactly 7 days.
            nextDaysPregnant++;
            if (nextDaysPregnant >= DEFAULT_PREGNANCY_DAYS) {
                nextPregnant = false;
                nextDaysPregnant = 0;
                gaveBirth = true;
            }
        }

        boolean nextWasSick = nextSick || this.wasSick;
        boolean becameSick = nextSick && !this.isSick;
        boolean recovered = !nextSick && this.wasSick;
        if (!nextSick && this.wasSick) {
            nextWasSick = false;
        }

        int nextProduced = this.producedProducts;
        boolean refreshedProduct = false;
        int daysBetween = this.species.daysBetweenProduction();
        if (daysBetween > 0 && nextDaysPassed >= daysBetween) {
            nextDaysPassed = 0;
            nextProduced = 0;
            refreshedProduct = true;
        }

        AnimalStats updated = withState(
                nextLifespan, nextDaysNotFed, false, this.happiness,
                nextSick, nextWasSick, false,
                nextDaysPassed, nextProductsPerDay, nextProduced,
                this.golden, false, nextGenericTreats, nextTypeTreats,
                this.wasOutsideInSun, nextCleanliness, nextPregnant, nextDaysPregnant,
                false, cycle);
        return new NewDayOutcome(updated, true, false, refreshedProduct, becameSick, recovered, gaveBirth);
    }

    private AnimalStats withCycle(long cycle) {
        return withState(
                this.currentLifespan, this.daysNotFed, this.beenLoved, this.happiness,
                this.isSick, this.wasSick, this.hasDied,
                this.daysPassed, this.productsPerDay, this.producedProducts,
                this.golden, this.treated, this.genericTreats, this.typeTreats,
                this.wasOutsideInSun, this.cleanliness, this.pregnant, this.daysPregnant,
                this.thrown, cycle);
    }

    private AnimalStats withState(
            int currentLifespan,
            int daysNotFed,
            boolean beenLoved,
            int happiness,
            boolean isSick,
            boolean wasSick,
            boolean hasDied,
            int daysPassed,
            int productsPerDay,
            int producedProducts,
            boolean golden,
            boolean treated,
            int genericTreats,
            int typeTreats,
            boolean wasOutsideInSun,
            int cleanliness,
            boolean pregnant,
            int daysPregnant,
            boolean thrown,
            long lastProcessedCycle) {
        return new AnimalStats(
                this.domesticated, this.species, this.owner,
                currentLifespan, daysNotFed, beenLoved, happiness,
                isSick, wasSick, hasDied,
                daysPassed, productsPerDay, producedProducts,
                golden, treated, genericTreats, typeTreats,
                wasOutsideInSun, cleanliness, pregnant, daysPregnant,
                thrown, lastProcessedCycle);
    }

    private CoreData coreData() {
        return new CoreData(
                this.domesticated, this.species, this.owner,
                this.currentLifespan, this.daysNotFed, this.beenLoved, this.happiness,
                this.isSick, this.wasSick, this.hasDied,
                this.daysPassed, this.productsPerDay, this.producedProducts);
    }

    private ExtraData extraData() {
        return new ExtraData(
                this.golden, this.treated, this.genericTreats, this.typeTreats,
                this.wasOutsideInSun, this.cleanliness, this.pregnant, this.daysPregnant,
                this.thrown, this.lastProcessedCycle);
    }

    private static int clampHappiness(int value) {
        return Math.max(0, Math.min(MAX_HAPPINESS, value));
    }

    public record ActionOutcome(AnimalStats stats, int happinessDelta, boolean changed) {}

    public record NewDayOutcome(
            AnimalStats stats,
            boolean processed,
            boolean died,
            boolean refreshedProduct,
            boolean becameSick,
            boolean recoveredFromSickness,
            boolean gaveBirth) {}

    private record CoreData(
            boolean domesticated,
            AnimalSpecies species,
            Optional<UUID> owner,
            int currentLifespan,
            int daysNotFed,
            boolean beenLoved,
            int happiness,
            boolean isSick,
            boolean wasSick,
            boolean hasDied,
            int daysPassed,
            int productsPerDay,
            int producedProducts) {}

    private record ExtraData(
            boolean golden,
            boolean treated,
            int genericTreats,
            int typeTreats,
            boolean wasOutsideInSun,
            int cleanliness,
            boolean pregnant,
            int daysPregnant,
            boolean thrown,
            long lastProcessedCycle) {}
}
