package harvestfestival.npcs;

import com.mojang.serialization.Codec;
import java.util.Locale;
import net.minecraft.util.StringRepresentable;

/** Gift reaction tiers and their affinity point deltas. */
public enum GiftQuality implements StringRepresentable {
    AWESOME(1000),
    GOOD(500),
    DECENT(200),
    DISLIKE(-200),
    BAD(-400),
    TERRIBLE(-800);

    public static final Codec<GiftQuality> CODEC = StringRepresentable.fromEnum(GiftQuality::values);

    private final int points;

    GiftQuality(int points) {
        this.points = points;
    }

    public int points() {
        return points;
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
