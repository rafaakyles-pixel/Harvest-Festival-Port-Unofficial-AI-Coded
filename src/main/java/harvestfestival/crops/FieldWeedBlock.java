package harvestfestival.crops;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class FieldWeedBlock extends VegetationBlock {
    public static final MapCodec<FieldWeedBlock> CODEC = simpleCodec(FieldWeedBlock::new);
    public FieldWeedBlock(Properties properties) { super(properties); }
    @Override protected MapCodec<? extends VegetationBlock> codec() { return CODEC; }
    @Override protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
        return state.is(FieldResources.WEED_SOILS);
    }
    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Block.box(4.8, 0, 4.8, 11.2, 9.6, 11.2);
    }
}
