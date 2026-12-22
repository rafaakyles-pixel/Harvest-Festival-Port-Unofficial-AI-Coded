package harvestfestival.buildings;

import com.mojang.serialization.Codec;
import java.util.Locale;
import net.minecraft.util.StringRepresentable;

/** Ordered construction phases executed progressively by the builder NPC. */
public enum BuildingConstructionPhase implements StringRepresentable {
    FOUNDATION,
    BUILD,
    DECORATE,
    ENTITIES,
    MOVE_IN,
    FINISHED;

    public static final Codec<BuildingConstructionPhase> CODEC =
            StringRepresentable.fromEnum(BuildingConstructionPhase::values);

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }

    public String builderDialogueKey() {
        return switch (this) {
            case FOUNDATION, BUILD -> "harvestfestival.npc.builder.build";
            case DECORATE -> "harvestfestival.npc.builder.decorate";
            case ENTITIES -> "harvestfestival.npc.builder.paint";
            case MOVE_IN, FINISHED -> "harvestfestival.npc.builder.movein";
        };
    }
}
