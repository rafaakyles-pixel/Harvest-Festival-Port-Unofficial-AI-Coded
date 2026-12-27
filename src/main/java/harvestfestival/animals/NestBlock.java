package harvestfestival.animals;

import com.mojang.serialization.MapCodec;
import harvestfestival.core.BasketContract;
import harvestfestival.core.SizeableSize;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Poultry nesting box holding a single sizeable HF egg ready for hand collection. */
public final class NestBlock extends BaseEntityBlock {
    public enum EggState implements StringRepresentable {
        EMPTY("empty"),
        SMALL("small"),
        MEDIUM("medium"),
        LARGE("large");

        private final String serializedName;

        EggState(String serializedName) {
            this.serializedName = serializedName;
        }

        @Override
        public String getSerializedName() {
            return this.serializedName;
        }

        public static EggState fromSize(SizeableSize size) {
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

    public static final MapCodec<NestBlock> CODEC = simpleCodec(NestBlock::new);
    public static final EnumProperty<EggState> EGG = EnumProperty.create("egg", EggState.class);
    public static final VoxelShape SHAPE = Shapes.box(0.15D, 0.0D, 0.15D, 0.85D, 0.35D, 0.85D);
    public static final VoxelShape COLLISION_SHAPE = Shapes.box(0.15D, 0.0D, 0.15D, 0.85D, 0.2D, 0.85D);

    public NestBlock(Properties properties) {
        super(properties);
        registerDefaultState(this.stateDefinition.any().setValue(EGG, EggState.EMPTY));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(EGG);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return COLLISION_SHAPE;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new NestBlockEntity(pos, state);
    }

    static int eggParticleCount(BlockState state) {
        return state.getValue(EGG) == EggState.EMPTY ? 0 : 8;
    }

    @Override
    protected void spawnDestroyParticles(Level level, Player player, BlockPos pos, BlockState state) {
        super.spawnDestroyParticles(level, player, pos, state);
        if (level instanceof ServerLevel serverLevel) {
            int count = eggParticleCount(state);
            if (count > 0) {
                serverLevel.sendParticles(
                        AnimalContent.EGG_CONTENT_PARTICLE.get(),
                        pos.getX() + 0.5D, pos.getY() + 0.35D, pos.getZ() + 0.5D,
                        count, 0.2D, 0.12D, 0.2D, 0.06D);
            }
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return collect(state, level, pos, player);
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
        if (!stack.isEmpty() || player.isShiftKeyDown()) {
            return InteractionResult.PASS;
        }
        return collect(state, level, pos, player);
    }

    private static InteractionResult collect(BlockState state, Level level, BlockPos pos, Player player) {
        if (player.isShiftKeyDown() || state.getValue(EGG) == EggState.EMPTY) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide()) {
            if (!(level.getBlockEntity(pos) instanceof NestBlockEntity nest) || nest.isEmpty()) {
                return InteractionResult.PASS;
            }
            ItemStack drop = nest.takeEgg();
            ItemStack leftover = BasketContract.tryAutoStore(player, drop);
            if (!leftover.isEmpty()) {
                player.getInventory().placeItemBackInInventory(leftover);
            }
        }
        return InteractionResult.SUCCESS;
    }
}
