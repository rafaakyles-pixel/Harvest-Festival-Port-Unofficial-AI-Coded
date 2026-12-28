package harvestfestival.mining;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Mine rock node with 5 deterministic height variants matching rock0..rock7 silhouettes. */
public class OreRockBlock extends OreBlock {
    public static final int VARIANT_COUNT = 5;
    public static final IntegerProperty VARIANT = IntegerProperty.create("variant", 0, VARIANT_COUNT - 1);

    private static final VoxelShape[] VARIANT_SHAPES = {
            // 0: rock0 / rock5 (15.0 px)
            OreNodeType.stepped(
                    Block.box(1.0D, 0.0D, 1.0D, 15.0D, 7.0D, 15.0D),
                    Block.box(3.5D, 7.0D, 3.5D, 12.5D, 12.0D, 12.5D),
                    Block.box(5.5D, 12.0D, 5.5D, 10.5D, 15.0D, 10.5D)),
            // 1: rock1 (11.0 px)
            OreNodeType.stepped(
                    Block.box(0.5D, 0.0D, 0.5D, 15.5D, 5.0D, 15.5D),
                    Block.box(2.5D, 5.0D, 2.5D, 13.5D, 9.0D, 13.5D),
                    Block.box(4.0D, 9.0D, 4.0D, 12.0D, 11.0D, 12.0D)),
            // 2: rock2 / rock6 (9.0 px)
            OreNodeType.stepped(
                    Block.box(0.5D, 0.0D, 0.5D, 15.5D, 5.0D, 15.5D),
                    Block.box(2.5D, 5.0D, 2.5D, 13.5D, 7.5D, 13.5D),
                    Block.box(4.0D, 7.5D, 4.0D, 12.0D, 9.0D, 12.0D)),
            // 3: rock3 / rock7 (9.0 px)
            OreNodeType.stepped(
                    Block.box(1.0D, 0.0D, 1.0D, 15.0D, 6.0D, 15.0D),
                    Block.box(3.0D, 6.0D, 3.0D, 13.0D, 8.0D, 13.0D),
                    Block.box(4.0D, 8.0D, 4.0D, 12.0D, 9.0D, 12.0D)),
            // 4: rock4 (6.0 px)
            OreNodeType.stepped(
                    Block.box(0.5D, 0.0D, 0.5D, 15.5D, 4.5D, 15.5D),
                    Block.box(2.0D, 4.5D, 2.0D, 14.0D, 6.0D, 14.0D))
    };

    public OreRockBlock(Properties properties) {
        super(OreNodeType.ROCK, properties);
        registerDefaultState(this.stateDefinition.any().setValue(VARIANT, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(VARIANT);
    }

    public static int variantForPos(BlockPos pos) {
        return Math.floorMod((int) Mth.getSeed(pos), VARIANT_COUNT);
    }

    public BlockState stateForVariant(int variant) {
        return defaultBlockState().setValue(VARIANT, Mth.clamp(variant, 0, VARIANT_COUNT - 1));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return stateForVariant(variantForPos(context.getClickedPos()));
    }

    @Override
    public VoxelShape shapeFor(BlockState state) {
        return VARIANT_SHAPES[state.getValue(VARIANT)];
    }
}
