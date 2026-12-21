package harvestfestival.buildings;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

/** Placement stage order for building template blocks. */
public enum BuildingStage implements StringRepresentable {
    BUILD("build"),
    DECORATE("decorate");

    public static final Codec<BuildingStage> CODEC = StringRepresentable.fromEnum(BuildingStage::values);

    private final String serializedName;

    BuildingStage(String serializedName) {
        this.serializedName = serializedName;
    }

    @Override
    public String getSerializedName() {
        return serializedName;
    }
}
