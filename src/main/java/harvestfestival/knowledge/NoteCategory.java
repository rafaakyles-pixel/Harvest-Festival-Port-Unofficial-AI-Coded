package harvestfestival.knowledge;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import java.util.Locale;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;

/** Categories for Notebook entries in StatsBookScreen, matching original sub-tabs and icons.png coordinates. */
public enum NoteCategory implements StringRepresentable {
    FARMING("farming", "harvestfestival.stats.notes.category.farming", 0, 64),
    ACTIVITIES("activities", "harvestfestival.stats.notes.category.activities", 0, 48),
    TOWNSHIP("township", "harvestfestival.stats.notes.category.township", 16, 0),
    OTHER("other", "harvestfestival.stats.notes.category.other", 16, 32);

    public static final Codec<NoteCategory> CODEC = StringRepresentable.fromEnum(NoteCategory::values);
    public static final StreamCodec<ByteBuf, NoteCategory> STREAM_CODEC =
            ByteBufCodecs.idMapper(i -> values()[i], NoteCategory::ordinal);

    private final String serializedName;
    private final String titleKey;
    private final int iconU;
    private final int iconV;

    NoteCategory(String serializedName, String titleKey, int iconU, int iconV) {
        this.serializedName = serializedName;
        this.titleKey = titleKey;
        this.iconU = iconU;
        this.iconV = iconV;
    }

    @Override
    public String getSerializedName() {
        return serializedName;
    }

    public String serializedName() {
        return serializedName.toLowerCase(Locale.ROOT);
    }

    public String titleKey() {
        return titleKey;
    }

    public int iconU() {
        return iconU;
    }

    public int iconV() {
        return iconV;
    }
}
