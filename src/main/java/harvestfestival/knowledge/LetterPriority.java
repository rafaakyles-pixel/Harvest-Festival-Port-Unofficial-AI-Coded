package harvestfestival.knowledge;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

/** Display priority order for mailbox letters (lowest ordinal displays first). */
public enum LetterPriority implements StringRepresentable {
    HIGHEST("highest"),
    HIGH("high"),
    NORMAL("normal"),
    LOW("low"),
    LOWEST("lowest");

    public static final Codec<LetterPriority> CODEC = StringRepresentable.fromEnum(LetterPriority::values);

    private final String serializedName;

    LetterPriority(String serializedName) {
        this.serializedName = serializedName;
    }

    @Override
    public String getSerializedName() {
        return serializedName;
    }
}
