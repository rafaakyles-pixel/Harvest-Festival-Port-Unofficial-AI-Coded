package harvestfestival.core;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Decoupled soil lifecycle contract shared between tools and crops. */
public final class SoilContract {
    public interface Policy {
        boolean managed(BlockState state);

        boolean watered(BlockState state);

        BlockState dry(BlockState state, BlockState above);

        boolean needsMigration(BlockState state);

        BlockState migrate(BlockState state);
    }

    private static final Policy DEFAULT = new Policy() {
        @Override
        public boolean managed(BlockState state) {
            return state.is(HfTags.CROP_SOILS) && state.hasProperty(FarmlandBlock.MOISTURE);
        }

        @Override
        public boolean watered(BlockState state) {
            return managed(state) && state.getValue(FarmlandBlock.MOISTURE) == 7;
        }

        @Override
        public BlockState dry(BlockState state, BlockState above) {
            if (!managed(state)) {
                return state;
            }
            return switch (state.getValue(FarmlandBlock.MOISTURE)) {
                case 7 -> state.setValue(FarmlandBlock.MOISTURE, 3);
                case 3 -> state.setValue(FarmlandBlock.MOISTURE, 0);
                case 0 -> above.is(BlockTags.MAINTAINS_FARMLAND) ? state : Blocks.DIRT.defaultBlockState();
                default -> state;
            };
        }

        @Override
        public boolean needsMigration(BlockState state) {
            return false;
        }

        @Override
        public BlockState migrate(BlockState state) {
            return state;
        }
    };

    private static final AtomicReference<Policy> ACTIVE = new AtomicReference<>(DEFAULT);

    private SoilContract() {}

    public static Policy defaultPolicy() {
        return DEFAULT;
    }

    public static Policy active() {
        return ACTIVE.get();
    }

    public static void register(Policy policy) {
        ACTIVE.set(Objects.requireNonNull(policy, "policy"));
    }

    public static void reset() {
        ACTIVE.set(DEFAULT);
    }

    public static boolean managed(BlockState state) {
        return ACTIVE.get().managed(state);
    }

    public static boolean watered(BlockState state) {
        return ACTIVE.get().watered(state);
    }

    public static BlockState dry(BlockState state, BlockState above) {
        return ACTIVE.get().dry(state, above);
    }

    public static boolean needsMigration(BlockState state) {
        return ACTIVE.get().needsMigration(state);
    }

    public static BlockState migrate(BlockState state) {
        return ACTIVE.get().migrate(state);
    }
}
