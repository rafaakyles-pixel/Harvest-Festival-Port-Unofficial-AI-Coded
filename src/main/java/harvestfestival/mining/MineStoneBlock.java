package harvestfestival.mining;

import java.util.Objects;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** Mine wall block variants matching original BlockStone.Type (real, 6 decorative walls, and ladder hole). */
public class MineStoneBlock extends Block {
    public static final String LADDER_HOLE_WHISPER_KEY = "harvestfestival.stone.ladder.hole.whisper";

    public enum Variant {
        REAL("mine_stone", false),
        DECORATIVE_BLANK("mine_stone_decorative_blank", true),
        DECORATIVE_PURPLE("mine_stone_decorative_purple", true),
        DECORATIVE_SILVER("mine_stone_decorative_silver", true),
        DECORATIVE_GREEN("mine_stone_decorative_green", true),
        DECORATIVE_BLUE("mine_stone_decorative_blue", true),
        DECORATIVE_RED("mine_stone_decorative_red", true),
        LADDER_HOLE("mine_ladder_hole", false);

        private final String blockId;
        private final boolean decorative;

        Variant(String blockId, boolean decorative) {
            this.blockId = blockId;
            this.decorative = decorative;
        }

        public String blockId() {
            return blockId;
        }

        public boolean decorative() {
            return decorative;
        }
    }

    private final Variant variant;

    public MineStoneBlock(Variant variant, Properties properties) {
        super(properties);
        this.variant = Objects.requireNonNull(variant, "variant");
    }

    public Variant variant() {
        return variant;
    }

    @Override
    public boolean canEntityDestroy(BlockState state, BlockGetter level, BlockPos pos, Entity entity) {
        return variant.decorative();
    }

    public static boolean isMineLadderItem(ItemStack stack) {
        return stack != null
                && !stack.isEmpty()
                && (stack.is(MiningContent.MINE_LADDER_DECORATIVE.asItem())
                        || stack.is(MiningContent.MINE_LADDER.asItem()));
    }

    public static BlockState openLadderState(BlockState belowState, Player player) {
        Direction facing;
        if (belowState != null && belowState.getBlock() instanceof MineLadderBlock) {
            facing = belowState.getValue(MineLadderBlock.FACING);
        } else if (player != null) {
            facing = player.getDirection().getOpposite();
        } else {
            facing = Direction.NORTH;
        }
        return MiningContent.MINE_LADDER.get().defaultBlockState().setValue(MineLadderBlock.FACING, facing);
    }

    @Override
    protected InteractionResult useItemOn(
            ItemStack stack,
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            InteractionHand hand,
            BlockHitResult hitResult) {
        if (variant == Variant.LADDER_HOLE) {
            if (isMineLadderItem(stack)) {
                if (!level.isClientSide()) {
                    BlockState replacement = openLadderState(level.getBlockState(pos.below()), player);
                    level.setBlock(pos, replacement, Block.UPDATE_ALL);
                    if (player == null || !player.hasInfiniteMaterials()) {
                        stack.shrink(1);
                    }
                }
                return InteractionResult.SUCCESS;
            }
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        return InteractionResult.PASS;
    }

    @Override
    protected InteractionResult useWithoutItem(
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            BlockHitResult hitResult) {
        if (variant == Variant.LADDER_HOLE) {
            if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer) {
                serverPlayer.sendSystemMessage(
                        Component.translatable(LADDER_HOLE_WHISPER_KEY).withStyle(ChatFormatting.ITALIC));
            }
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }
}
