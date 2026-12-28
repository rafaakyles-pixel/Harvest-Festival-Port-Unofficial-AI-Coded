package harvestfestival.mining;

import java.util.Locale;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/** Connected mine floor block using multipart corner properties instead of legacy 1.12.2 BakedDirt. */
public class MineDirtBlock extends Block {
    public enum TextureStyle implements StringRepresentable {
        BLANK,
        INNER,
        VERTICAL,
        HORIZONTAL,
        OUTER;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ENGLISH);
        }
    }

    public static final EnumProperty<TextureStyle> NORTH_EAST = EnumProperty.create("ne", TextureStyle.class);
    public static final EnumProperty<TextureStyle> NORTH_WEST = EnumProperty.create("nw", TextureStyle.class);
    public static final EnumProperty<TextureStyle> SOUTH_EAST = EnumProperty.create("se", TextureStyle.class);
    public static final EnumProperty<TextureStyle> SOUTH_WEST = EnumProperty.create("sw", TextureStyle.class);

    private static final int[][] DIAGONALS = {
            {1, -1}, {-1, -1}, {1, 1}, {-1, 1}
    };

    private final boolean decorative;

    public MineDirtBlock(boolean decorative, Properties properties) {
        super(properties);
        this.decorative = decorative;
        registerDefaultState(this.stateDefinition.any()
                .setValue(NORTH_EAST, TextureStyle.OUTER)
                .setValue(NORTH_WEST, TextureStyle.OUTER)
                .setValue(SOUTH_EAST, TextureStyle.OUTER)
                .setValue(SOUTH_WEST, TextureStyle.OUTER));
    }

    public boolean decorative() {
        return decorative;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(NORTH_EAST, NORTH_WEST, SOUTH_EAST, SOUTH_WEST);
    }

    /** Matches BlockDirt.getStateFromBoolean truth table for each corner quadrant. */
    public static TextureStyle cornerStyle(boolean ns, boolean ew, boolean diagonal) {
        if (ns && ew) {
            return diagonal ? TextureStyle.BLANK : TextureStyle.INNER;
        }
        if (ns) {
            return TextureStyle.VERTICAL;
        }
        if (ew) {
            return TextureStyle.HORIZONTAL;
        }
        return TextureStyle.OUTER;
    }

    public BlockState computeConnectedState(Predicate<BlockPos> isSame, BlockPos pos) {
        boolean north = isSame.test(pos.north());
        boolean west = isSame.test(pos.west());
        boolean south = isSame.test(pos.south());
        boolean east = isSame.test(pos.east());
        boolean northEast = north && east && isSame.test(pos.north().east());
        boolean northWest = north && west && isSame.test(pos.north().west());
        boolean southEast = south && east && isSame.test(pos.south().east());
        boolean southWest = south && west && isSame.test(pos.south().west());
        return defaultBlockState()
                .setValue(NORTH_EAST, cornerStyle(north, east, northEast))
                .setValue(NORTH_WEST, cornerStyle(north, west, northWest))
                .setValue(SOUTH_EAST, cornerStyle(south, east, southEast))
                .setValue(SOUTH_WEST, cornerStyle(south, west, southWest));
    }

    private boolean isSameBlock(LevelReader level, BlockPos pos) {
        return level.getBlockState(pos).is(this);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Level level = context.getLevel();
        return computeConnectedState(pos -> isSameBlock(level, pos), context.getClickedPos());
    }

    @Override
    protected BlockState updateShape(
            BlockState state,
            LevelReader level,
            ScheduledTickAccess ticks,
            BlockPos pos,
            Direction directionToNeighbour,
            BlockPos neighbourPos,
            BlockState neighbourState,
            RandomSource random) {
        if (directionToNeighbour.getAxis().isHorizontal()) {
            return computeConnectedState(target -> isSameBlock(level, target), pos);
        }
        return super.updateShape(state, level, ticks, pos, directionToNeighbour, neighbourPos, neighbourState, random);
    }

    private void refreshDiagonals(Level level, BlockPos pos) {
        for (int[] offset : DIAGONALS) {
            BlockPos diag = pos.offset(offset[0], 0, offset[1]);
            BlockState current = level.getBlockState(diag);
            if (current.is(this)) {
                BlockState next = computeConnectedState(target -> isSameBlock(level, target), diag);
                if (!next.equals(current)) {
                    level.setBlock(diag, next, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                }
            }
        }
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!oldState.is(this) && !level.isClientSide()) {
            refreshDiagonals(level, pos);
        }
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        if (!level.getBlockState(pos).is(this)) {
            refreshDiagonals(level, pos);
        }
    }

    @Override
    public boolean canEntityDestroy(BlockState state, BlockGetter level, BlockPos pos, Entity entity) {
        return decorative;
    }
}
