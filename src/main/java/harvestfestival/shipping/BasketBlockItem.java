package harvestfestival.shipping;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

/** Portable 27-slot shipping basket item: Shift+Right-Click opens GUI; Right-Click on Shipping Box unloads all contents. */
public final class BasketBlockItem extends BlockItem {
    public static final String TOOLTIP_KEY = "harvestfestival.storage.basket.tooltip";
    public static final String CONTENTS_TOOLTIP_KEY = "harvestfestival.basket.contents";
    public static final String SHIPPED_MESSAGE_KEY = "harvestfestival.basket.shipped";
    public static final String EMPTY_MESSAGE_KEY = "harvestfestival.basket.empty";

    public BasketBlockItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public boolean canFitInsideContainerItems() {
        return false;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!player.isShiftKeyDown()) {
            return super.use(level, player, hand);
        }
        ItemStack held = player.getItemInHand(hand);
        if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer) {
            int lockedSlot = resolveHandSlot(player, hand);
            serverPlayer.openMenu(
                    new SimpleMenuProvider(
                            (containerId, playerInv, openingPlayer) -> BasketMenu.forHeldItem(containerId, playerInv, lockedSlot),
                            held.getHoverName()),
                    buf -> buf.writeVarInt(lockedSlot));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (player != null && player.isShiftKeyDown()) {
            // Fall through to use() so Shift+Right-Click anywhere opens the portable basket GUI.
            return InteractionResult.PASS;
        }
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        if (player != null && level.getBlockState(pos).is(ShippingContent.SHIPPING_BOX.get())) {
            unloadToShippingBox(player, context.getItemInHand(), level, pos);
            return InteractionResult.SUCCESS;
        }
        return super.useOn(context);
    }

    public static BasketInventory.ShipResult unloadToShippingBox(
            Player player,
            ItemStack basketStack,
            Level level,
            BlockPos boxPos) {
        if (level.isClientSide() || !(player instanceof ServerPlayer serverPlayer)) {
            return BasketInventory.ShipResult.EMPTY;
        }
        BasketInventory.ShipResult result = BasketInventory.shipAllFromItem(
                basketStack, serverPlayer, ShippingValueService.get());
        if (result.hasShipped()) {
            level.playSound(null, boxPos, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 0.7F, 1.1F);
            serverPlayer.sendOverlayMessage(Component.translatable(
                    SHIPPED_MESSAGE_KEY,
                    result.itemCount(),
                    MorningShippingSummaryState.formatGold(result.totalGold())));
        } else {
            serverPlayer.sendOverlayMessage(Component.translatable(EMPTY_MESSAGE_KEY));
        }
        return result;
    }

    static int resolveHandSlot(Player player, InteractionHand hand) {
        return hand == InteractionHand.OFF_HAND
                ? Inventory.SLOT_OFFHAND
                : player.getInventory().getSelectedSlot();
    }

    @Override
    @SuppressWarnings("deprecation")
    public void appendHoverText(
            ItemStack stack,
            Item.TooltipContext context,
            TooltipDisplay tooltipDisplay,
            Consumer<Component> tooltipAdder,
            TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltipDisplay, tooltipAdder, flag);
        tooltipAdder.accept(Component.translatable(TOOLTIP_KEY).withStyle(ChatFormatting.GRAY));
        BasketInventory.Summary summary = BasketInventory.summarizeItem(stack);
        if (summary.occupiedSlots() > 0) {
            tooltipAdder.accept(Component.translatable(
                    CONTENTS_TOOLTIP_KEY,
                    summary.totalItems(),
                    summary.occupiedSlots(),
                    BasketInventory.SIZE).withStyle(ChatFormatting.GOLD));
        }
    }
}
