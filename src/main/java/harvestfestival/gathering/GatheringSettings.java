package harvestfestival.gathering;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/** Data-driven configuration for persistent daily seasonal gathering around towns (Modo A). */
public record GatheringSettings(
        int minDistance,
        int maxDistance,
        int maxActive,
        int dailySpawns,
        int maxPerChunk,
        int seasonalMaxAgeDays,
        int maxAttempts) {
    public static final int DEFAULT_MIN_DISTANCE = 48;
    public static final int DEFAULT_MAX_DISTANCE = 512;
    public static final int DEFAULT_MAX_ACTIVE = 256;
    public static final int DEFAULT_DAILY_SPAWNS = 24;
    public static final int DEFAULT_MAX_PER_CHUNK = 4;
    public static final int DEFAULT_SEASONAL_MAX_AGE_DAYS = 10;
    public static final int DEFAULT_MAX_ATTEMPTS = 2048;

    public static final GatheringSettings DEFAULT = new GatheringSettings(
            DEFAULT_MIN_DISTANCE,
            DEFAULT_MAX_DISTANCE,
            DEFAULT_MAX_ACTIVE,
            DEFAULT_DAILY_SPAWNS,
            DEFAULT_MAX_PER_CHUNK,
            DEFAULT_SEASONAL_MAX_AGE_DAYS,
            DEFAULT_MAX_ATTEMPTS);

    public static final Codec<GatheringSettings> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.intRange(0, 4096).optionalFieldOf("min_distance", DEFAULT_MIN_DISTANCE)
                    .forGetter(GatheringSettings::minDistance),
            Codec.intRange(2, 8192).optionalFieldOf("max_distance", DEFAULT_MAX_DISTANCE)
                    .forGetter(GatheringSettings::maxDistance),
            Codec.intRange(0, 4096).optionalFieldOf("max_active", DEFAULT_MAX_ACTIVE)
                    .forGetter(GatheringSettings::maxActive),
            Codec.intRange(0, 4096).optionalFieldOf("daily_spawns", DEFAULT_DAILY_SPAWNS)
                    .forGetter(GatheringSettings::dailySpawns),
            Codec.intRange(0, 256).optionalFieldOf("max_per_chunk", DEFAULT_MAX_PER_CHUNK)
                    .forGetter(GatheringSettings::maxPerChunk),
            Codec.intRange(0, 3650).optionalFieldOf("seasonal_max_age_days", DEFAULT_SEASONAL_MAX_AGE_DAYS)
                    .forGetter(GatheringSettings::seasonalMaxAgeDays),
            Codec.intRange(0, 16384).optionalFieldOf("max_attempts", DEFAULT_MAX_ATTEMPTS)
                    .forGetter(GatheringSettings::maxAttempts)
    ).apply(instance, GatheringSettings::new));

    public int maxHalf() {
        return maxDistance / 2;
    }
}
