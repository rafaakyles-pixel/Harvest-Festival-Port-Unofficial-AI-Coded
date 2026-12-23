package harvestfestival.buildings;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Objects;
import net.minecraft.resources.Identifier;

/** Data-driven overlay template swapped onto built festival grounds when active festivals change. */
public record FestivalOverlayDefinition(Identifier festivalId, BuildingTemplate template) {
    public static final Codec<FestivalOverlayDefinition> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Identifier.CODEC.fieldOf("festival").forGetter(FestivalOverlayDefinition::festivalId),
            BuildingTemplate.CODEC.fieldOf("template").forGetter(FestivalOverlayDefinition::template)
    ).apply(instance, FestivalOverlayDefinition::new));

    public FestivalOverlayDefinition {
        Objects.requireNonNull(festivalId, "festivalId cannot be null");
        Objects.requireNonNull(template, "template cannot be null");
    }
}
