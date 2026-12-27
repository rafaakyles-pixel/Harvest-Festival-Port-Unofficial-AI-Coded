package harvestfestival.core;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import java.util.function.IntFunction;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ByIdMap;
import net.minecraft.util.StringRepresentable;

/** Quality/size tiers for Harvest Festival sizeable animal products. */
public enum SizeableSize implements StringRepresentable {
    SMALL("small", 0),
    MEDIUM("medium", 9000),
    LARGE("large", 18000);

    public static final Codec<SizeableSize> CODEC = StringRepresentable.fromEnum(SizeableSize::values);
    private static final IntFunction<SizeableSize> BY_ID =
            ByIdMap.continuous(SizeableSize::ordinal, values(), ByIdMap.OutOfBoundsStrategy.CLAMP);
    public static final StreamCodec<ByteBuf, SizeableSize> STREAM_CODEC =
            ByteBufCodecs.idMapper(BY_ID, SizeableSize::ordinal);

    private final String serializedName;
    private final int relationshipRequirement;

    SizeableSize(String serializedName, int relationshipRequirement) {
        this.serializedName = serializedName;
        this.relationshipRequirement = relationshipRequirement;
    }

    @Override
    public String getSerializedName() {
        return this.serializedName;
    }

    public int relationshipRequirement() {
        return this.relationshipRequirement;
    }
}
