package harvestfestival.tools;

import harvestfestival.core.SoilContract;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Shared soil policy; moisture is saved and synchronized by the vanilla block state. */
public final class FarmlandSoil {
    private static final SoilContract.Policy POLICY = new SoilContract.Policy() {
        @Override
        public boolean managed(BlockState state) {
            return FarmlandSoil.managed(state);
        }

        @Override
        public boolean watered(BlockState state) {
            return FarmlandSoil.watered(state);
        }

        @Override
        public BlockState dry(BlockState state, BlockState above) {
            return FarmlandSoil.dry(state, above);
        }

        @Override
        public boolean needsMigration(BlockState state) {
            return FarmlandSoil.needsMigration(state);
        }

        @Override
        public BlockState migrate(BlockState state) {
            return FarmlandSoil.migrate(state);
        }
    };

    private FarmlandSoil() {}

    public static void registerContract() {
        SoilContract.register(POLICY);
    }

    public static boolean managed(BlockState state) {
        return SoilContract.defaultPolicy().managed(state);
    }

    public static boolean watered(BlockState state) {
        return SoilContract.defaultPolicy().watered(state);
    }

    public static BlockState dry(BlockState state, BlockState above) {
        return SoilContract.defaultPolicy().dry(state, above);
    }

    public static boolean needsMigration(BlockState state) {
        return state.is(ToolContent.PREPARED_SOIL.get());
    }

    public static BlockState migrate(BlockState state) {
        if (!state.is(ToolContent.PREPARED_SOIL.get())) return state;
        return Blocks.FARMLAND.defaultBlockState().setValue(FarmlandBlock.MOISTURE,
                state.getValue(PreparedSoilBlock.WATERED) ? 7 : 0);
    }
}
