package harvestfestival.calendar;

import com.mojang.serialization.Codec;
import java.util.Locale;
import net.minecraft.util.StringRepresentable;

public enum Season implements StringRepresentable {
    SPRING, SUMMER, AUTUMN, WINTER;

    public static final Codec<Season> CODEC = StringRepresentable.fromEnum(Season::values);

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }

    public String serializedName() {
        return getSerializedName();
    }
}