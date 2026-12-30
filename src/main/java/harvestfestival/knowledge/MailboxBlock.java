package harvestfestival.knowledge;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/** Fence-mounted mailbox block that opens the highest-priority pending letter when interacted with. */
public final class MailboxBlock extends HorizontalDirectionalBlock implements EntityBlock {
    public static final MapCodec<MailboxBlock> CODEC = simpleCodec(MailboxBlock::new);

    public static final VoxelShape NORTH_SHAPE = Shapes.box(0.2D, 0.2D, 0.6D, 0.8D, 0.9D, 1.4D);
    public static final VoxelShape SOUTH_SHAPE = Shapes.box(0.2D, 0.2D, -0.4D, 0.8D, 0.9D, 0.4D);
    public static final VoxelShape EAST_SHAPE = Shapes.box(-0.4D, 0.2D, 0.2D, 0.4D, 0.9D, 0.8D);
    public static final VoxelShape WEST_SHAPE = Shapes.box(0.6D, 0.2D, 0.2D, 1.4D, 0.9D, 0.8D);

    public MailboxBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<MailboxBlock> codec() {
        return CODEC;
    }

    public static VoxelShape shapeFor(Direction facing) {
        return switch (facing) {
            case SOUTH -> SOUTH_SHAPE;
            case EAST -> EAST_SHAPE;
            case WEST -> WEST_SHAPE;
            default -> NORTH_SHAPE;
        };
    }

    /** Matches 1.12.2 ItemBlockStorage: sneak-place only on a horizontal face of a fence block. */
    public static boolean canPlaceOnFence(
            @Nullable BlockState clickedBlockState,
            @Nullable Direction clickedFace,
            boolean sneaking) {
        return sneaking
                && clickedFace != null
                && clickedFace.getAxis().isHorizontal()
                && clickedBlockState != null
                && clickedBlockState.is(BlockTags.FENCES);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapeFor(state.getValue(FACING));
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction clickedFace = context.getClickedFace();
        Player player = context.getPlayer();
        boolean sneaking = player != null && player.isShiftKeyDown();
        BlockPos supportPos = context.getClickedPos().relative(clickedFace.getOpposite());
        BlockState supportState = context.getLevel().getBlockState(supportPos);
        if (!canPlaceOnFence(supportState, clickedFace, sneaking)) {
            return null;
        }
        return this.defaultBlockState().setValue(FACING, clickedFace);
    }

    @Override
    protected InteractionResult useWithoutItem(
            BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (player.isShiftKeyDown()) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            LetterService.openMailbox(serverPlayer);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MailboxBlockEntity(pos, state);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }
}
