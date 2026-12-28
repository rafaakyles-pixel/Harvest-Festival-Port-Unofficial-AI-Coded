package harvestfestival.mining;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import harvestfestival.calendar.Season;
import harvestfestival.calendar.SeasonService;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The 8 custom mine loot conditions matching original {@code joshie.harvest.mining.loot.*}.
 * Registered directly as {@link MapCodec}s in {@code Registries.LOOT_CONDITION_TYPE} (MC 26.2).
 */
public final class MineLootConditions {
    private MineLootConditions() {}

    static OptionalInt resolveFloor(LootContext context) {
        Vec3 origin = context.getOptionalParameter(LootContextParams.ORIGIN);
        if (origin != null) {
            return OptionalInt.of(MineMath.getFloor(BlockPos.containing(origin)));
        }
        Entity entity = context.getOptionalParameter(LootContextParams.THIS_ENTITY);
        if (entity == null) {
            entity = context.getOptionalParameter(LootContextParams.LAST_DAMAGE_PLAYER);
        }
        if (entity == null) {
            entity = context.getOptionalParameter(LootContextParams.ATTACKING_ENTITY);
        }
        if (entity != null) {
            return OptionalInt.of(MineMath.getFloor(entity.blockPosition()));
        }
        return OptionalInt.empty();
    }

    static @Nullable Player resolvePlayer(LootContext context) {
        Entity thisEntity = context.getOptionalParameter(LootContextParams.THIS_ENTITY);
        if (thisEntity instanceof Player player) {
            return player;
        }
        Player lastDamage = context.getOptionalParameter(LootContextParams.LAST_DAMAGE_PLAYER);
        if (lastDamage != null) {
            return lastDamage;
        }
        Entity attacker = context.getOptionalParameter(LootContextParams.ATTACKING_ENTITY);
        return attacker instanceof Player player ? player : null;
    }

    public abstract static class FloorCondition implements LootItemCondition {
        @Override
        public Set<ContextKey<?>> getReferencedContextParams() {
            return Set.of(LootContextParams.ORIGIN);
        }

        @Override
        public boolean test(LootContext context) {
            OptionalInt floor = resolveFloor(context);
            return floor.isPresent() && testFloor(floor.getAsInt());
        }

        public abstract boolean testFloor(int floor);
    }

    /** {@code harvestfestival:from} — passes when {@code floor >= from}. */
    public static final class FromFloorCondition extends FloorCondition {
        public static final MapCodec<FromFloorCondition> MAP_CODEC = RecordCodecBuilder.mapCodec(instance ->
                instance.group(
                        Codec.INT.optionalFieldOf("from", 0).forGetter(FromFloorCondition::from)
                ).apply(instance, FromFloorCondition::new));

        private final int from;

        public FromFloorCondition(int from) {
            this.from = from;
        }

        public int from() {
            return from;
        }

        @Override
        public MapCodec<FromFloorCondition> codec() {
            return MAP_CODEC;
        }

        @Override
        public boolean testFloor(int floor) {
            return floor >= from;
        }
    }

    /** {@code harvestfestival:between} — passes when {@code from <= floor <= to}. */
    public static final class BetweenFloorCondition extends FloorCondition {
        public static final MapCodec<BetweenFloorCondition> MAP_CODEC = RecordCodecBuilder.mapCodec(instance ->
                instance.group(
                        Codec.INT.optionalFieldOf("from", 0).forGetter(BetweenFloorCondition::from),
                        Codec.INT.optionalFieldOf("to", 0).forGetter(BetweenFloorCondition::to)
                ).apply(instance, BetweenFloorCondition::new));

        private final int from;
        private final int to;

        public BetweenFloorCondition(int from, int to) {
            this.from = from;
            this.to = to;
        }

        public int from() {
            return from;
        }

        public int to() {
            return to;
        }

        @Override
        public MapCodec<BetweenFloorCondition> codec() {
            return MAP_CODEC;
        }

        @Override
        public boolean testFloor(int floor) {
            return floor >= from && floor <= to;
        }
    }

    /** {@code harvestfestival:between100} — passes on repeating 100-floor bands (exact multiple of 100 matches when {@code to == 100}). */
    public static final class Between100FloorCondition extends FloorCondition {
        public static final MapCodec<Between100FloorCondition> MAP_CODEC = RecordCodecBuilder.mapCodec(instance ->
                instance.group(
                        Codec.INT.optionalFieldOf("from", 0).forGetter(Between100FloorCondition::from),
                        Codec.INT.optionalFieldOf("to", 0).forGetter(Between100FloorCondition::to)
                ).apply(instance, Between100FloorCondition::new));

        private final int from;
        private final int to;

        public Between100FloorCondition(int from, int to) {
            this.from = from;
            this.to = to;
        }

        public int from() {
            return from;
        }

        public int to() {
            return to;
        }

        @Override
        public MapCodec<Between100FloorCondition> codec() {
            return MAP_CODEC;
        }

        @Override
        public boolean testFloor(int floor) {
            if (floor <= 0) {
                return false;
            }
            int remainder = floor % 100;
            return (remainder == 0 && to == 100) || (remainder >= from && remainder <= to);
        }
    }

    /** {@code harvestfestival:ends} — passes when {@code floor > 0 && floor % 10 == in}. */
    public static final class EndsInFloorCondition extends FloorCondition {
        public static final MapCodec<EndsInFloorCondition> MAP_CODEC = RecordCodecBuilder.mapCodec(instance ->
                instance.group(
                        Codec.INT.optionalFieldOf("in", 0).forGetter(EndsInFloorCondition::in)
                ).apply(instance, EndsInFloorCondition::new));

        private final int in;

        public EndsInFloorCondition(int in) {
            this.in = in;
        }

        public int in() {
            return in;
        }

        @Override
        public MapCodec<EndsInFloorCondition> codec() {
            return MAP_CODEC;
        }

        @Override
        public boolean testFloor(int floor) {
            return floor > 0 && floor % 10 == in;
        }
    }

    /**
     * {@code harvestfestival:exact} — accepts either a single int ({@code "value": 30}),
     * an int array under {@code "value"}, or an int array under {@code "values"}.
     */
    public static final class ExactFloorCondition extends FloorCondition {
        private static final Codec<Either<Integer, List<Integer>>> VALUE_OR_LIST =
                Codec.either(Codec.INT, Codec.INT.listOf());

        public static final MapCodec<ExactFloorCondition> MAP_CODEC = RecordCodecBuilder.mapCodec(instance ->
                instance.group(
                        VALUE_OR_LIST.optionalFieldOf("value").forGetter(ExactFloorCondition::encodeValueField),
                        Codec.INT.listOf().optionalFieldOf("values").forGetter(ExactFloorCondition::encodeValuesField)
                ).apply(instance, ExactFloorCondition::fromCodec));

        private final List<Integer> values;

        public ExactFloorCondition(List<Integer> values) {
            this.values = List.copyOf(values);
        }

        private static ExactFloorCondition fromCodec(
                Optional<Either<Integer, List<Integer>>> valueField,
                Optional<List<Integer>> valuesField) {
            if (valuesField.isPresent()) {
                return new ExactFloorCondition(valuesField.get());
            }
            if (valueField.isPresent()) {
                Either<Integer, List<Integer>> either = valueField.get();
                return either.map(
                        single -> new ExactFloorCondition(List.of(single)),
                        ExactFloorCondition::new);
            }
            return new ExactFloorCondition(List.of());
        }

        private Optional<Either<Integer, List<Integer>>> encodeValueField() {
            return values.size() == 1 ? Optional.of(Either.left(values.getFirst())) : Optional.empty();
        }

        private Optional<List<Integer>> encodeValuesField() {
            return values.size() != 1 ? Optional.of(values) : Optional.empty();
        }

        public List<Integer> values() {
            return values;
        }

        @Override
        public MapCodec<ExactFloorCondition> codec() {
            return MAP_CODEC;
        }

        @Override
        public boolean testFloor(int floor) {
            return values.contains(floor);
        }
    }

    /** {@code harvestfestival:multiple} — passes when {@code floor % of == 0} (or inverted if {@code reverse} is true). */
    public static final class MultipleOfFloorCondition extends FloorCondition {
        public static final MapCodec<MultipleOfFloorCondition> MAP_CODEC = RecordCodecBuilder.mapCodec(instance ->
                instance.group(
                        Codec.INT.optionalFieldOf("of", 0).forGetter(MultipleOfFloorCondition::of),
                        Codec.BOOL.optionalFieldOf("reverse", false).forGetter(MultipleOfFloorCondition::reverse)
                ).apply(instance, MultipleOfFloorCondition::new));

        private final int of;
        private final boolean reverse;

        public MultipleOfFloorCondition(int of, boolean reverse) {
            this.of = of;
            this.reverse = reverse;
        }

        public int of() {
            return of;
        }

        public boolean reverse() {
            return reverse;
        }

        @Override
        public MapCodec<MultipleOfFloorCondition> codec() {
            return MAP_CODEC;
        }

        @Override
        public boolean testFloor(int floor) {
            if (of == 0) {
                return false;
            }
            return reverse ? (floor % of != 0) : (floor % of == 0);
        }
    }

    /**
     * {@code harvestfestival:obtained} — safely checks whether the player has obtained {@code item}.
     * Returns {@code false} if the item ID is not currently registered (e.g., future 50-A blessed tools).
     */
    public static final class ObtainedCondition implements LootItemCondition {
        public static final MapCodec<ObtainedCondition> MAP_CODEC = RecordCodecBuilder.mapCodec(instance ->
                instance.group(
                        Identifier.CODEC.fieldOf("item").forGetter(ObtainedCondition::itemId)
                ).apply(instance, ObtainedCondition::new));

        private final Identifier itemId;

        public ObtainedCondition(Identifier itemId) {
            this.itemId = itemId;
        }

        public Identifier itemId() {
            return itemId;
        }

        @Override
        public MapCodec<ObtainedCondition> codec() {
            return MAP_CODEC;
        }

        @Override
        public boolean test(LootContext context) {
            if (!BuiltInRegistries.ITEM.containsKey(itemId)) {
                return false;
            }
            Player player = resolvePlayer(context);
            return player != null && MiningContent.hasObtained(player, itemId);
        }
    }

    /** {@code harvestfestival:season} — passes when the active season matches {@code season}. */
    public static final class SeasonalCondition implements LootItemCondition {
        public static final MapCodec<SeasonalCondition> MAP_CODEC = RecordCodecBuilder.mapCodec(instance ->
                instance.group(
                        Season.CODEC.fieldOf("season").forGetter(SeasonalCondition::season)
                ).apply(instance, SeasonalCondition::new));

        private final Season season;

        public SeasonalCondition(Season season) {
            this.season = season;
        }

        public Season season() {
            return season;
        }

        @Override
        public MapCodec<SeasonalCondition> codec() {
            return MAP_CODEC;
        }

        @Override
        public boolean test(LootContext context) {
            ServerLevel level = context.getLevel();
            SeasonService service = SeasonService.get();
            if (level == null) {
                return service != SeasonService.defaultService() && service.getSeason((ServerLevel) null) == season;
            }
            return service.getSeason(level) == season;
        }
    }
}
