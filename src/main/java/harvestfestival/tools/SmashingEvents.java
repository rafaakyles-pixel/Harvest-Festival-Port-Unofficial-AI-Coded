package harvestfestival.tools;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Gameplay event hooks for jump-smash (Axe/Hammer) and creative 3D Hammer mining. */
public final class SmashingEvents {
    private SmashingEvents() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener(SmashingEvents::onLeftClickBlock);
        NeoForge.EVENT_BUS.addListener(HammerArea::creativeBreak);
        NeoForge.EVENT_BUS.addListener(TreeTasks::onBreakBlock);
        NeoForge.EVENT_BUS.addListener(TreeTasks::onLevelTick);
        NeoForge.EVENT_BUS.addListener(TreeTasks::onServerStopped);
    }

    public static void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        if (event.isCanceled() || event.getAction() != PlayerInteractEvent.LeftClickBlock.Action.START) {
            return;
        }
        if (event.getHand() != InteractionHand.MAIN_HAND) {
            return;
        }
        if (!(event.getLevel() instanceof ServerLevel level)
                || !(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        ItemStack stack = event.getItemStack();
        if (!(stack.getItem() instanceof SmashingToolItem tool) || !SmashingToolItem.canUse(stack, tool.tier())) {
            return;
        }
        if (!SmashingArea.isFallingForSmash(
                player.getKnownMovement().y(),
                player.getDeltaMovement().y(),
                player.fallDistance,
                player.onGround())) {
            return;
        }
        if (!SmashingArea.isAnchorEligible(tool, level.getBlockState(event.getPos()), stack)) {
            return;
        }
        int smashed = SmashingArea.performJumpSmash(level, player, stack, tool, event.getPos());
        if (smashed > 0) {
            event.setCanceled(true);
        }
    }
}
