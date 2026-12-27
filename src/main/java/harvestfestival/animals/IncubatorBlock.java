package harvestfestival.animals;

import com.mojang.serialization.MapCodec;
import harvestfestival.core.SizeableSize;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Rotatable egg incubator matching BlockSizedStorage directional hitboxes and 7-day hatching. */
public final class IncubatorBlock extends BaseEntityBlock {
    public enum FillState implements StringRepresentable {
        EMPTY("empty"),
        SMALL("small"),
        MEDIUM("medium"),
        LARGE("large");

        private final String serializedName;

        FillState(String serializedName) {
            this.serializedName = serializedName;
        }

        @Override
        public String getSerializedName() {
            return this.serializedName;
        }

        public static FillState fromSize(SizeableSize size) {
            if (size == null) {
                return SMALL;
            }
            return switch (size) {
                case SMALL -> SMALL;
                case MEDIUM -> MEDIUM;
                case LARGE -> LARGE;
            };
        }
    }

    public static final MapCodec<IncubatorBlock> CODEC = simpleCodec(IncubatorBlock::new);
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    public static final EnumProperty<FillState> FILL = EnumProperty.create("fill", FillState.class);

    public static final VoxelShape NORTH_SHAPE = Shapes.box(0.05D, 0.0D, 0.3D, 0.95D, 0.7D, 0.95D);
    public static final VoxelShape SOUTH_SHAPE = Shapes.box(0.05D, 0.0D, 0.05D, 0.95D, 0.7D, 0.7D);
    public static final VoxelShape WEST_SHAPE = Shapes.box(0.3D, 0.0D, 0.05D, 0.95D, 0.7D, 0.95D);
    public static final VoxelShape EAST_SHAPE = Shapes.box(0.05D, 0.0D, 0.05D, 0.7D, 0.7D, 0.95D);

    public IncubatorBlock(Properties properties) {
        super(properties);
        registerDefaultState(this.stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(FILL, FillState.EMPTY));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, FILL);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(FACING)) {
            case SOUTH -> SOUTH_SHAPE;
            case WEST -> WEST_SHAPE;
            case EAST -> EAST_SHAPE;
            default -> NORTH_SHAPE;
        };
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new IncubatorBlockEntity(pos, state);
    }

    static int eggParticleCount(BlockState state) {
        return state.getValue(FILL) == FillState.EMPTY ? 0 : 8;
    }

    @Override
    protected void spawnDestroyParticles(Level level, Player player, BlockPos pos, BlockState state) {
        super.spawnDestroyParticles(level, player, pos, state);
        if (level instanceof ServerLevel serverLevel) {
            int count = eggParticleCount(state);
            if (count > 0) {
                serverLevel.sendParticles(
                        AnimalContent.EGG_CONTENT_PARTICLE.get(),
                        pos.getX() + 0.5D, pos.getY() + 0.72D, pos.getZ() + 0.5D,
                        count, 0.2D, 0.12D, 0.2D, 0.06D);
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
        if (state.getValue(FILL) == FillState.EMPTY
                && level.getBlockEntity(pos) instanceof IncubatorBlockEntity incubator
                && incubator.canInsertEgg(stack)) {
            if (!level.isClientSide() && incubator.tryInsertEgg(stack)) {
                stack.consume(1, player);
            }
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }
}
