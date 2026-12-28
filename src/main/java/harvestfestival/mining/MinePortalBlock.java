package harvestfestival.mining;

import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Portal;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/** Indestructible 1x2 End-portal-style vertical mine portal (passable collision, editable stone frame). */
public class MinePortalBlock extends Block implements EntityBlock, Portal {
    public static final VoxelShape X_SHAPE = Block.box(0.0D, 0.0D, 2.0D, 16.0D, 16.0D, 14.0D);
    public static final VoxelShape Z_SHAPE = Block.box(2.0D, 0.0D, 0.0D, 14.0D, 16.0D, 16.0D);

    public enum PortalKind implements StringRepresentable {
        OVERWORLD,
        EXIT,
        INTERNAL;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ENGLISH);
        }
    }

    public static final EnumProperty<PortalKind> KIND = EnumProperty.create("kind", PortalKind.class);
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;

    public MinePortalBlock(Properties properties) {
        super(properties);
        registerDefaultState(this.stateDefinition.any()
                .setValue(KIND, PortalKind.OVERWORLD)
                .setValue(AXIS, Direction.Axis.Z));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(KIND, AXIS);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new MinePortalBlockEntity(pos, state);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    public boolean canEntityDestroy(BlockState state, BlockGetter level, BlockPos pos, Entity entity) {
        return false;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(AXIS) == Direction.Axis.X ? X_SHAPE : Z_SHAPE;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    @Override
    protected VoxelShape getEntityInsideCollisionShape(BlockState state, BlockGetter level, BlockPos pos, Entity entity) {
        return Shapes.block();
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return switch (rotation) {
            case CLOCKWISE_90, COUNTERCLOCKWISE_90 ->
                    state.setValue(AXIS, state.getValue(AXIS) == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X);
            case NONE, CLOCKWISE_180 -> state;
        };
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Level level = context.getLevel();
        boolean inMine = MiningDimension.isMine(level);
        PortalKind kind = !inMine
                ? PortalKind.OVERWORLD
                : (MineMath.getFloor(context.getClickedPos()) == 1 ? PortalKind.EXIT : PortalKind.INTERNAL);
        Direction facing = context.getHorizontalDirection();
        Direction.Axis axis = facing.getAxis() == Direction.Axis.Z ? Direction.Axis.X : Direction.Axis.Z;
        return defaultBlockState().setValue(KIND, kind).setValue(AXIS, axis);
    }

    /** Entity filter without portal cooldown — used in {@link #getPortalDestination} since Entity.handlePortal sets cooldown beforehand. */
    public static boolean isEligiblePortalEntity(Entity entity) {
        return entity != null
                && !entity.isRemoved()
                && !entity.isPassenger()
                && !(entity instanceof ItemEntity)
                && !MiningContent.isNpcEntity(entity);
    }

    public static boolean canEntityUsePortal(Entity entity) {
        return isEligiblePortalEntity(entity) && !entity.isOnPortalCooldown();
    }

    @Override
    protected void entityInside(
            BlockState state,
            Level level,
            BlockPos pos,
            Entity entity,
            InsideBlockEffectApplier effectApplier,
            boolean isPrecise) {
        if (!level.isClientSide() && canEntityUsePortal(entity)) {
            entity.setAsInsidePortal(this, pos);
        }
    }

    @Override
    public int getPortalTransitionTime(ServerLevel level, Entity entity) {
        return 0;
    }

    @Override
    public Portal.Transition getLocalTransition() {
        return Portal.Transition.NONE;
    }

    @Override
    public @Nullable TeleportTransition getPortalDestination(
            ServerLevel currentLevel, Entity entity, BlockPos portalEntryPos) {
        if (!isEligiblePortalEntity(entity)) {
            return null;
        }
        BlockState state = currentLevel.getBlockState(portalEntryPos);
        if (!state.is(this)) {
            return null;
        }
        return switch (state.getValue(KIND)) {
            case INTERNAL -> MineTeleporter.createInternalTransition(currentLevel, entity, portalEntryPos);
            case EXIT -> MineTeleporter.createOverworldTransition(currentLevel, entity);
            case OVERWORLD -> MineTeleporter.createMineTransition(currentLevel, entity, portalEntryPos);
        };
    }
}
