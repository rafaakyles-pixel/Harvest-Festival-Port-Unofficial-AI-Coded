package harvestfestival.buildings;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.state.BlockState;

/** Read-only world abstraction for pure unit testing of building validation and foundation planning. */
public interface BuildingTerrainView {
    int minY();

    int maxY();

    boolean isInWorldBounds(BlockPos pos);

    boolean isChunkLoaded(int chunkX, int chunkZ);

    BlockState getBlockState(BlockPos pos);

    boolean isProtected(BlockPos pos, BlockState state);

    boolean isSolidSupport(BlockPos pos, BlockState state);

    static BuildingTerrainView forLevel(ServerLevel level) {
        return new ServerLevelTerrainView(level);
    }
}

final class ServerLevelTerrainView implements BuildingTerrainView {
    private final ServerLevel level;

    ServerLevelTerrainView(ServerLevel level) {
        this.level = level;
    }

    @Override
    public int minY() {
        return level.getMinY();
    }

    @Override
    public int maxY() {
        return level.getMaxY();
    }

    @Override
    public boolean isInWorldBounds(BlockPos pos) {
        return level.isInWorldBounds(pos);
    }

    @Override
    public boolean isChunkLoaded(int chunkX, int chunkZ) {
        return level.isLoaded(new BlockPos(
                SectionPos.sectionToBlockCoord(chunkX),
                level.getMinY(),
                SectionPos.sectionToBlockCoord(chunkZ)));
    }

    @Override
    public BlockState getBlockState(BlockPos pos) {
        return level.getBlockState(pos);
    }

    @Override
    public boolean isProtected(BlockPos pos, BlockState state) {
        return state.is(BuildingContent.PROTECTED_BLOCKS) || state.getDestroySpeed(level, pos) < 0.0F;
    }

    @Override
    public boolean isSolidSupport(BlockPos pos, BlockState state) {
        return !state.isAir()
                && state.blocksMotion()
                && !state.canBeReplaced()
                && !state.is(BlockTags.LEAVES);
    }
}
