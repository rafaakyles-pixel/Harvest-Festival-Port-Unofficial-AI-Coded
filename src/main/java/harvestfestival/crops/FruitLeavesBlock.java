package harvestfestival.crops;

import com.mojang.serialization.MapCodec;
import harvestfestival.calendar.Season;
import harvestfestival.calendar.SeasonService;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/** Vanilla-compatible fruit tree leaves extending {@link LeavesBlock} for fast-leaf-decay and shear support. */
public final class FruitLeavesBlock extends LeavesBlock {
    public static final MapCodec<FruitLeavesBlock> CODEC = simpleCodec(FruitLeavesBlock::new);
    public static final BooleanProperty BLOOM = BooleanProperty.create("bloom");

    public FruitLeavesBlock(Properties properties) {
        super(0.0F, properties);
        this.registerDefaultState(this.defaultBlockState().setValue(BLOOM, false));
    }

    @Override
    public MapCodec<FruitLeavesBlock> codec() {
        return CODEC;
    }

    @Override
    protected void spawnFallingLeavesParticle(Level level, BlockPos pos, RandomSource random) {
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(BLOOM);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        var level = context.getLevel();
        BlockState state = super.getStateForPlacement(context);
        return state.setValue(BLOOM, level instanceof ServerLevel server
                && SeasonService.get().getSeason(server.getServer()) == Season.SPRING);
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (this.decaying(state)) {
            var fruit = level.getBlockState(pos.below());
            dropResources(state, level, pos);
            boolean removed = level.removeBlock(pos, false);
            FruitSupport.broken(level, pos, state, fruit, removed);
        }
    }

    public static boolean connected(BlockPos origin, Predicate<BlockPos> log, Predicate<BlockPos> leaf) {
        record Step(BlockPos pos, int distance) {}
        var queue = new ArrayDeque<Step>();
        var visited = new HashSet<BlockPos>();
        queue.add(new Step(origin, 0));
        visited.add(origin);
        while (!queue.isEmpty()) {
            var step = queue.remove();
            if (step.distance() >= 4) continue;
            for (var direction : Direction.values()) {
                var next = step.pos().relative(direction);
                if (!visited.add(next)) continue;
                if (log.test(next)) return true;
                if (leaf.test(next)) queue.add(new Step(next, step.distance() + 1));
            }
        }
        return false;
    }
}
