package harvestfestival.animals;

import com.mojang.serialization.MapCodec;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Connectable wooden trough (up to 3 blocks, straight or L-shaped) for feeding cows and sheep. */
public final class TroughBlock extends BaseEntityBlock {
    public static final MapCodec<TroughBlock> CODEC = simpleCodec(TroughBlock::new);
    public static final BooleanProperty NORTH = BlockStateProperties.NORTH;
    public static final BooleanProperty EAST = BlockStateProperties.EAST;
    public static final BooleanProperty SOUTH = BlockStateProperties.SOUTH;
    public static final BooleanProperty WEST = BlockStateProperties.WEST;
    public static final IntegerProperty FILL_LEVEL = IntegerProperty.create("fill_level", 0, 3);

    private static final VoxelShape[] SHAPES = buildShapes();
    public static final VoxelShape SINGLE_SHAPE = SHAPES[0];
    public static final VoxelShape SHAPE = SINGLE_SHAPE;
    public static final VoxelShape ANIMAL_COLLISION_SHAPE = Shapes.box(0.0D, 0.0D, 0.0D, 1.0D, 1.5D, 1.0D);

    private static VoxelShape[] buildShapes() {
        VoxelShape[] result = new VoxelShape[16];
        for (int mask = 0; mask < 16; mask++) {
            boolean north = (mask & 1) != 0;
            boolean east = (mask & 2) != 0;
            boolean south = (mask & 4) != 0;
            boolean west = (mask & 8) != 0;

            VoxelShape shape = Block.box(
                    west ? 0.0D : 1.0D,
                    3.0D,
                    north ? 0.0D : 1.0D,
                    east ? 16.0D : 15.0D,
                    12.0D,
                    south ? 16.0D : 15.0D);
            if (!north && !west) {
                shape = Shapes.or(shape, Block.box(3.0D, 0.0D, 3.0D, 5.0D, 3.0D, 5.0D));
            }
            if (!north && !east) {
                shape = Shapes.or(shape, Block.box(11.0D, 0.0D, 3.0D, 13.0D, 3.0D, 5.0D));
            }
            if (!south && !east) {
                shape = Shapes.or(shape, Block.box(11.0D, 0.0D, 11.0D, 13.0D, 3.0D, 13.0D));
            }
            if (!south && !west) {
                shape = Shapes.or(shape, Block.box(3.0D, 0.0D, 11.0D, 5.0D, 3.0D, 13.0D));
            }
            result[mask] = shape;
        }
        return result;
    }

    public static VoxelShape shapeFor(BlockState state) {
        int mask = (state.getValue(NORTH) ? 1 : 0)
                | (state.getValue(EAST) ? 2 : 0)
                | (state.getValue(SOUTH) ? 4 : 0)
                | (state.getValue(WEST) ? 8 : 0);
        return SHAPES[mask];
    }

    public TroughBlock(Properties properties) {
        super(properties);
        registerDefaultState(this.stateDefinition.any()
                .setValue(NORTH, false)
                .setValue(EAST, false)
                .setValue(SOUTH, false)
                .setValue(WEST, false)
                .setValue(FILL_LEVEL, 0));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(NORTH, EAST, SOUTH, WEST, FILL_LEVEL);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState();
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapeFor(state);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (context instanceof EntityCollisionContext ecc && ecc.getEntity() instanceof Animal) {
            return ANIMAL_COLLISION_SHAPE;
        }
        return shapeFor(state);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new TroughBlockEntity(pos, state);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level.getBlockEntity(pos) instanceof TroughBlockEntity trough) {
            trough.onPlaced();
        }
    }

    static int foodParticleCount(BlockState state) {
        return state.getValue(FILL_LEVEL) * 6;
    }

    @Override
    protected void spawnDestroyParticles(Level level, Player player, BlockPos pos, BlockState state) {
        super.spawnDestroyParticles(level, player, pos, state);
        if (level instanceof ServerLevel serverLevel) {
            int fillLevel = state.getValue(FILL_LEVEL);
            int count = foodParticleCount(state);
            if (count > 0) {
                double y = pos.getY() + 0.35D + fillLevel * 0.12D;
                serverLevel.sendParticles(
                        AnimalContent.TROUGH_FODDER_PARTICLE.get(),
                        pos.getX() + 0.5D, y, pos.getZ() + 0.5D,
                        count, 0.3D, 0.1D, 0.3D, 0.08D);
            }
        }
    }

    @Override
    protected InteractionResult useItemOn(
            ItemStack stack,
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            InteractionHand hand,
            BlockHitResult hit) {
        if (player.isShiftKeyDown()) {
            return InteractionResult.PASS;
        }
        if (level.getBlockEntity(pos) instanceof TroughBlockEntity trough && trough.canFill(stack)) {
            if (!level.isClientSide() && trough.tryFill(stack)) {
                stack.consume(1, player);
            }
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }
}
