package harvestfestival.mining;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.status.ChunkStatus;

/** Links two {@link MineElevatorBlock}s on different floors of the same mine using floor-scaled cable cost. */
public class ElevatorCableItem extends Item {
    public static final String TOOLTIP_KEY = "harvestfestival.elevator.tooltip";

    public ElevatorCableItem(Properties properties) {
        super(properties);
    }

    /** Exact cost per floor step matching {@code ItemMiningTool.getCostBasedOnFloor}: {@code 1 + floor / 42}. */
    public static int costForFloor(int floor) {
        return 1 + Math.floorDiv(Math.max(0, floor), MineMath.MAX_FLOORS);
    }

    /** Exact total cable cost matching {@code ItemMiningTool.getCost}: sum of {@link #costForFloor} over {@code [min, max)}. */
    public static int calculateCableCost(int floor1, int floor2) {
        int lowest = Math.min(floor1, floor2);
        int highest = Math.max(floor1, floor2);
        int cost = 0;
        for (int floor = lowest; floor < highest; floor++) {
            cost += costForFloor(floor);
        }
        return cost;
    }

    private static int countCables(Inventory inventory) {
        Item cable = MiningContent.ELEVATOR_CABLE.get();
        int total = 0;
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack slot = inventory.getItem(i);
            if (slot.is(cable)) {
                total += slot.getCount();
            }
        }
        return total;
    }

    private static void consumeCables(Inventory inventory, int amount) {
        Item cable = MiningContent.ELEVATOR_CABLE.get();
        int remaining = amount;
        for (int i = 0; i < inventory.getContainerSize() && remaining > 0; i++) {
            ItemStack slot = inventory.getItem(i);
            if (slot.is(cable)) {
                int take = Math.min(remaining, slot.getCount());
                slot.shrink(take);
                remaining -= take;
            }
        }
        inventory.setChanged();
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (MiningDimension.isMine(level) && player.isShiftKeyDown()) {
            if (!level.isClientSide()) {
                MineElevatorManager.clearSelection(player.getUUID());
            }
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        if (!MiningDimension.isMine(level) || player == null) {
            return InteractionResult.PASS;
        }
        if (player.isShiftKeyDown()) {
            if (!level.isClientSide()) {
                MineElevatorManager.clearSelection(player.getUUID());
            }
            return InteractionResult.SUCCESS;
        }

        BlockPos clickedPos = context.getClickedPos();
        BlockState state = level.getBlockState(clickedPos);
        if (!state.is(MiningContent.MINE_ELEVATOR.get())) {
            return InteractionResult.PASS;
        }

        if (level instanceof ServerLevel serverLevel && player instanceof ServerPlayer serverPlayer) {
            BlockPos basePos = MineElevatorBlock.basePos(clickedPos, state);
            if (!(serverLevel.getBlockEntity(basePos) instanceof MineElevatorBlockEntity targetBe)) {
                return InteractionResult.PASS;
            }
            BlockPos link1 = MineElevatorManager.getSelection(serverPlayer.getUUID());
            int floor2 = MineMath.getFloor(basePos);
            if (link1 == null) {
                MineElevatorManager.setSelection(serverPlayer.getUUID(), basePos);
                serverPlayer.sendSystemMessage(Component.translatable("harvestfestival.elevator.start", floor2));
                return InteractionResult.SUCCESS;
            }

            if (link1.equals(basePos)) {
                serverPlayer.sendSystemMessage(Component.translatable("harvestfestival.elevator.cannot.self"));
                return InteractionResult.SUCCESS;
            }
            if (MineMath.getMineId(link1) != MineMath.getMineId(basePos)) {
                serverPlayer.sendSystemMessage(Component.translatable("harvestfestival.elevator.cannot.mine"));
                return InteractionResult.SUCCESS;
            }
            int floor1 = MineMath.getFloor(link1);
            if (floor1 == floor2) {
                serverPlayer.sendSystemMessage(Component.translatable("harvestfestival.elevator.cannot.floor"));
                return InteractionResult.SUCCESS;
            }

            serverLevel.getChunk(link1.getX() >> 4, link1.getZ() >> 4, ChunkStatus.FULL, true);
            if (!(serverLevel.getBlockEntity(link1) instanceof MineElevatorBlockEntity)) {
                MineElevatorManager.setSelection(serverPlayer.getUUID(), basePos);
                serverPlayer.sendSystemMessage(Component.translatable("harvestfestival.elevator.start", floor2));
                return InteractionResult.SUCCESS;
            }

            int cost = calculateCableCost(floor1, floor2);
            if (!serverPlayer.hasInfiniteMaterials()) {
                Inventory inventory = serverPlayer.getInventory();
                if (countCables(inventory) < cost) {
                    serverPlayer.sendSystemMessage(Component.translatable("harvestfestival.elevator.cost", cost));
                    return InteractionResult.SUCCESS;
                }
                consumeCables(inventory, cost);
            }

            targetBe.linkBidirectionally(serverLevel, link1);
            MineElevatorManager.clearSelection(serverPlayer.getUUID());
            serverPlayer.sendSystemMessage(
                    Component.translatable("harvestfestival.elevator.success", floor1, floor2));
            MiningContent.notifyElevatorNote(serverPlayer);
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
            lines.accept(Component.translatable(TOOLTIP_KEY).withStyle(ChatFormatting.AQUA));
        }
    }
}
