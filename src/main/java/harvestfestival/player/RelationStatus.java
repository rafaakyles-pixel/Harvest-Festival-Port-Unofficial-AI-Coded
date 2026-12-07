package harvestfestival.player;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import java.util.Locale;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;

/** Per-NPC relationship status flags tracked per player. */
public enum RelationStatus implements StringRepresentable {
    MET(true, false),
    TALKED(false, false),
    GIFTED(false, false),
    BIRTHDAY_GIFT(false, true),
    CHRISTMAS_GIFT(false, true),
    MARRIED(true, false);

    private static final RelationStatus[] VALUES = values();
    public static final Codec<RelationStatus> CODEC = StringRepresentable.fromEnum(RelationStatus::values);
    public static final StreamCodec<ByteBuf, RelationStatus> STREAM_CODEC = ByteBufCodecs.idMapper(index -> {
        if (index < 0 || index >= VALUES.length) {
            throw new IllegalArgumentException("Unknown relation status ordinal: " + index);
        }
        return VALUES[index];
    }, RelationStatus::ordinal);

    private final boolean permanent;
    private final boolean seasonal;

    RelationStatus(boolean permanent, boolean seasonal) {
        this.permanent = permanent;
        this.seasonal = seasonal;
    }

    public boolean isPermanent() {
        return permanent;
    }

    public boolean isSeasonal() {
        return seasonal;
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
