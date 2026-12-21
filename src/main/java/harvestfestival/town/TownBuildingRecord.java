package harvestfestival.town;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Rotation;

/** Persistent record of a placed or queued building belonging to a town. */
public record TownBuildingRecord(Identifier buildingId, BlockPos origin, Rotation rotation, boolean built) {
    public static final Codec<TownBuildingRecord> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Identifier.CODEC.fieldOf("building_id").forGetter(TownBuildingRecord::buildingId),
            BlockPos.CODEC.fieldOf("origin").forGetter(TownBuildingRecord::origin),
            Rotation.CODEC.optionalFieldOf("rotation", Rotation.NONE).forGetter(TownBuildingRecord::rotation),
            Codec.BOOL.optionalFieldOf("built", true).forGetter(TownBuildingRecord::built)
    ).apply(instance, TownBuildingRecord::new));

    public TownBuildingRecord {
        Objects.requireNonNull(buildingId, "Building id cannot be null");
        Objects.requireNonNull(origin, "Building origin cannot be null");
        rotation = rotation == null ? Rotation.NONE : rotation;
    }
}
