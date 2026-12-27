package harvestfestival.shipping;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import harvestfestival.core.SizeableSize;

/** Shipping prices resolved per {@link SizeableSize} tier. */
public record SizedPrice(long small, long medium, long large) {
    private static final Codec<Long> POSITIVE_LONG = Codec.LONG.validate(
            value -> value != null && value > 0L
                    ? DataResult.success(value)
                    : DataResult.error(() -> "Sized price must be positive: " + value));

    public static final Codec<SizedPrice> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            POSITIVE_LONG.fieldOf("small").forGetter(SizedPrice::small),
            POSITIVE_LONG.fieldOf("medium").forGetter(SizedPrice::medium),
            POSITIVE_LONG.fieldOf("large").forGetter(SizedPrice::large)
    ).apply(instance, SizedPrice::new));

    public SizedPrice {
        if (small <= 0L || medium <= 0L || large <= 0L) {
            throw new IllegalArgumentException("Sized prices must all be positive");
        }
    }

    public long forSize(SizeableSize size) {
        if (size == null) {
            return small;
        }
        return switch (size) {
            case SMALL -> small;
            case MEDIUM -> medium;
            case LARGE -> large;
        };
    }
}
