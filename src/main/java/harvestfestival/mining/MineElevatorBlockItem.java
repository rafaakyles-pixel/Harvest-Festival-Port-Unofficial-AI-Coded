package harvestfestival.mining;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Elevator block item matching original {@code ItemBlockElevator}.
 * Placeable only inside {@code harvestfestival:mine} on a horizontal face of {@code mine_stone}
 * with {@code mine_stone} above and {@code mine_dirt} beneath some horizontal neighbor.
 */
public class MineElevatorBlockItem extends BlockItem {
    public static final String PLACE_TOOLTIP_KEY = "harvestfestival.elevator.place";

    public MineElevatorBlockItem(Block block, Properties properties) {
        super(block, properties);
    }

    public static boolean canPlaceElevatorAt(BlockGetter level, BlockPos wallPos, Direction clickedFace) {
        if (clickedFace == null || !clickedFace.getAxis().isHorizontal()) {
            return false;
        }
        Block stone = MiningContent.MINE_STONE.get();
        if (!level.getBlockState(wallPos).is(stone) || !level.getBlockState(wallPos.above()).is(stone)) {
            return false;
        }
        Block dirt = MiningContent.MINE_DIRT.get();
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            if (level.getBlockState(wallPos.relative(dir).below()).is(dirt)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        if (!MiningDimension.isMine(level)) {
            return InteractionResult.PASS;
        }
        BlockPos pos = context.getClickedPos();
        Direction face = context.getClickedFace();
        if (!canPlaceElevatorAt(level, pos, face)) {
            return InteractionResult.PASS;
        }
        if (level instanceof ServerLevel serverLevel) {
            MineElevatorBlock elevator = MiningContent.MINE_ELEVATOR.get();
            serverLevel.setBlock(
                    pos,
                    elevator.defaultBlockState()
                            .setValue(MineElevatorBlock.FACING, face)
                            .setValue(MineElevatorBlock.PART, MineElevatorBlock.Part.BOTTOM),
                    Block.UPDATE_ALL);
            serverLevel.setBlock(
                    pos.above(),
                    elevator.defaultBlockState()
                            .setValue(MineElevatorBlock.FACING, face)
                            .setValue(MineElevatorBlock.PART, MineElevatorBlock.Part.TOP),
                    Block.UPDATE_ALL);
            serverLevel.setBlock(pos.above(2), Blocks.DARK_OAK_LOG.defaultBlockState(), Block.UPDATE_ALL);
            serverLevel.setBlock(
                    pos.above(2).relative(face),
                    Blocks.OAK_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, face),
                    Block.UPDATE_ALL);
            MineElevatorBlockEntity.updateSign(serverLevel, pos, face, null);

            Player player = context.getPlayer();
            if (player != null) {
                if (!player.hasInfiniteMaterials()) {
                    context.getItemInHand().shrink(1);
                }
                MiningContent.notifyElevatorNote(player);
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            Item.TooltipContext context,
            TooltipDisplay display,
            Consumer<Component> lines,
            TooltipFlag flag) {
        super.appendHoverText(stack, context, display, lines, flag);
        if (!display.hideTooltip()) {
            lines.accept(Component.translatable(PLACE_TOOLTIP_KEY).withStyle(ChatFormatting.AQUA));
        }
    }
}
