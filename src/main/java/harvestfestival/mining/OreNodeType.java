package harvestfestival.mining;

import java.util.Locale;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Ore node variants matching original BlockOre.Ore order, hammer levels (1..4), and stepped VoxelShapes. */
public enum OreNodeType {
    ROCK("ore_rock", 1, stepped(
            Block.box(1.0D, 0.0D, 1.0D, 15.0D, 7.0D, 15.0D),
            Block.box(3.5D, 7.0D, 3.5D, 12.5D, 12.0D, 12.5D),
            Block.box(5.5D, 12.0D, 5.5D, 10.5D, 15.0D, 10.5D))),
    COPPER("ore_copper", 1, stepped(
            Block.box(1.0D, 0.0D, 1.0D, 15.0D, 7.0D, 15.0D),
            Block.box(3.0D, 7.0D, 3.0D, 13.0D, 11.0D, 13.0D),
            Block.box(5.0D, 11.0D, 5.0D, 11.0D, 12.5D, 11.0D))),
    SILVER("ore_silver", 2, stepped(
            Block.box(1.0D, 0.0D, 1.0D, 15.0D, 5.5D, 15.0D),
            Block.box(2.5D, 5.5D, 2.5D, 13.5D, 8.5D, 13.5D))),
    GOLD("ore_gold", 3, stepped(
            Block.box(1.0D, 0.0D, 1.0D, 15.0D, 6.0D, 15.0D),
            Block.box(3.0D, 6.0D, 3.0D, 13.0D, 9.0D, 13.0D),
            Block.box(5.0D, 9.0D, 5.0D, 11.0D, 10.5D, 11.0D))),
    MYSTRIL("ore_mystril", 4, stepped(
            Block.box(1.0D, 0.0D, 1.0D, 15.0D, 5.5D, 15.0D),
            Block.box(2.5D, 5.5D, 2.5D, 13.5D, 8.5D, 13.5D))),
    GEM("ore_gem", 1, stepped(
            Block.box(0.5D, 0.0D, 0.5D, 15.5D, 4.0D, 15.5D),
            Block.box(2.0D, 4.0D, 2.0D, 14.0D, 7.0D, 14.0D),
            Block.box(4.0D, 7.0D, 4.0D, 12.0D, 9.5D, 12.0D))),
    EMERALD("ore_emerald", 4, stepped(
            Block.box(0.5D, 0.0D, 0.5D, 15.5D, 5.0D, 15.5D),
            Block.box(2.5D, 5.0D, 2.5D, 13.5D, 7.5D, 13.5D),
            Block.box(5.0D, 7.5D, 5.0D, 11.0D, 10.5D, 11.0D))),
    DIAMOND("ore_diamond", 4, stepped(
            Block.box(0.5D, 0.0D, 0.5D, 15.5D, 6.0D, 15.5D),
            Block.box(2.0D, 6.0D, 2.0D, 14.0D, 11.5D, 14.0D),
            Block.box(4.5D, 11.5D, 4.5D, 11.5D, 14.5D, 11.5D))),
    RUBY("ore_ruby", 3, stepped(
            Block.box(0.5D, 0.0D, 0.5D, 15.5D, 3.5D, 15.5D),
            Block.box(2.5D, 3.5D, 2.5D, 13.5D, 7.0D, 13.5D),
            Block.box(5.0D, 7.0D, 5.0D, 11.0D, 9.5D, 11.0D))),
    AMETHYST("ore_amethyst", 1, stepped(
            Block.box(1.0D, 0.0D, 1.0D, 15.0D, 4.5D, 15.0D),
            Block.box(3.0D, 4.5D, 3.0D, 13.0D, 11.0D, 13.0D),
            Block.box(5.5D, 11.0D, 5.5D, 10.5D, 16.0D, 10.5D))),
    TOPAZ("ore_topaz", 2, stepped(
            Block.box(1.0D, 0.0D, 1.0D, 15.0D, 5.0D, 15.0D),
            Block.box(3.0D, 5.0D, 3.0D, 13.0D, 11.5D, 13.0D),
            Block.box(5.5D, 11.5D, 5.5D, 10.5D, 16.0D, 10.5D))),
    JADE("ore_jade", 3, stepped(
            Block.box(1.0D, 0.0D, 1.0D, 15.0D, 9.5D, 15.0D),
            Block.box(3.0D, 9.5D, 3.0D, 13.0D, 11.5D, 13.0D),
            Block.box(4.5D, 11.5D, 4.5D, 11.5D, 13.5D, 11.5D)));

    private final String blockId;
    private final int toolLevel;
    private final VoxelShape shape;

    OreNodeType(String blockId, int toolLevel, VoxelShape shape) {
        this.blockId = blockId;
        this.toolLevel = toolLevel;
        this.shape = shape;
    }

    static VoxelShape stepped(VoxelShape... parts) {
        VoxelShape combined = Shapes.empty();
        for (VoxelShape part : parts) {
            combined = Shapes.or(combined, part);
        }
        return combined.optimize();
    }

    public String blockId() {
        return blockId;
    }

    public String variantName() {
        return name().toLowerCase(Locale.ENGLISH);
    }

    /** Original 1.12.2 harvest level from BlockOre.getToolLevel (1..4). */
    public int toolLevel() {
        return toolLevel;
    }

    /** ToolTier toolLevel required by SmashableContract (BASIC=0, COPPER=1, SILVER=2, GOLD=3). */
    public int requiredSmashTier() {
        return toolLevel - 1;
    }

    /** Precomputed stepped VoxelShape aligned with the 3D model silhouette. */
    public VoxelShape shape() {
        return shape;
    }
}
