package harvestfestival.gathering;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;

/** Persisted record of a block spawned by daily seasonal gathering, tracking spawn cycle and seasonality. */
public record GatheringLocation(BlockPos pos, Identifier blockId, long spawnedCycle, boolean seasonal) {
    public static final Codec<GatheringLocation> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            BlockPos.CODEC.fieldOf("pos").forGetter(GatheringLocation::pos),
            Identifier.CODEC.fieldOf("block").forGetter(GatheringLocation::blockId),
            Codec.LONG.optionalFieldOf("spawned_cycle", 0L).forGetter(GatheringLocation::spawnedCycle),
            Codec.BOOL.optionalFieldOf("seasonal", false).forGetter(GatheringLocation::seasonal)
    ).apply(instance, GatheringLocation::new));

    public GatheringLocation(BlockPos pos, Identifier blockId) {
        this(pos, blockId, 0L, false);
    }

    public GatheringLocation {
        pos = Objects.requireNonNull(pos, "pos").immutable();
        blockId = Objects.requireNonNull(blockId, "blockId");
    }
}
