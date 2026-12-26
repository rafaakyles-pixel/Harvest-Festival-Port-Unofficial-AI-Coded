package harvestfestival.crops;

import harvestfestival.calendar.Season;
import harvestfestival.calendar.SeasonService;
import harvestfestival.core.HfTags;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Pure, data-driven greenhouse cover detection (Serene Seasons style vertical glass scan). */
public final class Greenhouse {
    public static final TagKey<Block> GLASS = HfTags.GREENHOUSE_GLASS;
    public static final int MAX_HEIGHT = 16;
    public static final int MIN_ARTIFICIAL_LIGHT = 9;

    public interface Column {
        boolean available(BlockPos pos);
        BlockState state(BlockPos pos);
        boolean skyAboveGlass(BlockPos glassPos);
        int artificialLight(BlockPos origin);
    }

    private Greenhouse() {}

    public static boolean isOpaqueBlocker(BlockState state) {
        return state.canOcclude();
    }

    public static boolean isTreePart(BlockState state) {
        return state.is(OrchardContent.LOGS) || state.is(OrchardContent.LEAVES)
                || state.is(BlockTags.LOGS)
                || state.getBlock() instanceof TreeBlock
                || state.getBlock() instanceof TreeTopBlock;
    }

    public static boolean hasCover(BlockPos origin, Column column) {
        return hasCover(origin, column, state -> false);
    }

    public static boolean hasCover(BlockPos origin, Column column, Predicate<BlockState> passThrough) {
        for (int dy = 1; dy <= MAX_HEIGHT; dy++) {
            BlockPos check = origin.above(dy);
            if (!column.available(check)) return false;
            BlockState state = column.state(check);
            if (state.is(GLASS)) {
                return column.skyAboveGlass(check) || column.artificialLight(origin) >= MIN_ARTIFICIAL_LIGHT;
            }
            if (isOpaqueBlocker(state) && !passThrough.test(state)) return false;
        }
        return false;
    }

    static int artificialLight(LevelReader level, BlockPos origin, boolean tree) {
        int max = 0;
        BlockPos above = origin.above();
        if (isAvailable(level, origin)) max = Math.max(max, level.getBrightness(LightLayer.BLOCK, origin));
        if (isAvailable(level, above)) max = Math.max(max, level.getBrightness(LightLayer.BLOCK, above));
        if (tree) {
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                BlockPos side = origin.relative(dir);
                if (isAvailable(level, side)) max = Math.max(max, level.getBrightness(LightLayer.BLOCK, side));
                BlockPos sideAbove = above.relative(dir);
                if (isAvailable(level, sideAbove)) max = Math.max(max, level.getBrightness(LightLayer.BLOCK, sideAbove));
            }
        }
        return max;
    }

    static boolean hasSkyAbove(LevelReader level, BlockPos glassPos) {
        BlockPos above = glassPos.above();
        if (above.getY() > level.getMaxY()) return true;
        return level.canSeeSky(above);
    }

    static boolean isAvailable(LevelReader level, BlockPos pos) {
        if (level.isOutsideBuildHeight(pos)) return false;
        if (level instanceof ServerLevel server) return TreeGrowth.available(server, pos);
        if (level instanceof Level world && !world.isInWorldBounds(pos)) return false;
        return level.hasChunkAt(pos);
    }

    static Column column(LevelReader level, boolean tree) {
        return new Column() {
            @Override
            public boolean available(BlockPos pos) {
                return isAvailable(level, pos);
            }

            @Override
            public BlockState state(BlockPos pos) {
                return level.getBlockState(pos);
            }

            @Override
            public boolean skyAboveGlass(BlockPos glassPos) {
                return hasSkyAbove(level, glassPos);
            }

            @Override
            public int artificialLight(BlockPos origin) {
                return Greenhouse.artificialLight(level, origin, tree);
            }
        };
    }

    public static boolean isProtected(LevelReader level, BlockPos pos, Season agriculturalSeason) {
        if (level == null || pos == null || agriculturalSeason == null) return false;
        if (SeasonService.get().isGreenhouse(level, pos)) return true;
        return hasCover(pos, column(level, false));
    }

    public static boolean isTreeProtected(LevelReader level, BlockPos pos, Season agriculturalSeason) {
        if (level == null || pos == null || agriculturalSeason == null) return false;
        if (SeasonService.get().isGreenhouse(level, pos)) return true;
        return hasCover(pos, column(level, true), Greenhouse::isTreePart);
    }
}
