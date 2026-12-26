package harvestfestival.crops;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

public record OrchardSettings(boolean daily, boolean bonemeal, boolean seasonalBonemeal, int sprinklerConsumption) {
    public static final OrchardSettings DEFAULT = new OrchardSettings(true, false, true, 0);
    public static final Codec<OrchardSettings> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.BOOL.optionalFieldOf("trees_grow_daily", DEFAULT.daily()).forGetter(OrchardSettings::daily),
            Codec.BOOL.optionalFieldOf("enable_bonemeal", DEFAULT.bonemeal()).forGetter(OrchardSettings::bonemeal),
            Codec.BOOL.optionalFieldOf("seasonal_bonemeal", DEFAULT.seasonalBonemeal()).forGetter(OrchardSettings::seasonalBonemeal),
            Codec.INT.optionalFieldOf("sprinkler_daily_consumption", DEFAULT.sprinklerConsumption()).forGetter(OrchardSettings::sprinklerConsumption)).apply(i, OrchardSettings::new));
}
