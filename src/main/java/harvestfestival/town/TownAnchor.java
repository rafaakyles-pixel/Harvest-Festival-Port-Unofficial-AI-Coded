package harvestfestival.town;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/** Named building location anchor inside a town with position and horizontal facing. */
public record TownAnchor(BlockPos pos, Direction facing) {
    public static final Codec<TownAnchor> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            BlockPos.CODEC.fieldOf("pos").forGetter(TownAnchor::pos),
            Direction.CODEC.optionalFieldOf("facing", Direction.NORTH).forGetter(TownAnchor::facing)
    ).apply(instance, TownAnchor::new));

    public TownAnchor {
        Objects.requireNonNull(pos, "Anchor position cannot be null");
        facing = normalizeFacing(facing);
    }

    public static Direction normalizeFacing(Direction facing) {
        return (facing != null && facing.getAxis().isHorizontal()) ? facing : Direction.NORTH;
    }
}
