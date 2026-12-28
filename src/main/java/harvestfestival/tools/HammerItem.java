package harvestfestival.tools;

import harvestfestival.core.HfClientConfig;
import harvestfestival.core.HfCore;
import harvestfestival.core.HfTags;
import harvestfestival.core.SmashableContract;
import harvestfestival.player.PlayerTracking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.common.tooltip.TooltipLocation;
import net.neoforged.neoforge.event.RegisterTooltipAppendersEvent;

/** Harvest Festival Hammer: smashes rocks/boulders, flattens farmland, and mines stone in 3D area. */
public final class HammerItem extends SmashingToolItem {
    public static final Identifier HAMMER_NOTE_ID = Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "hammer");

    public HammerItem(Properties properties, ToolTier tier) {
        super(properties, tier, tier.hammerDamage(), tier.hammerSpeed());
    }

    @Override
    public SmashableContract.ToolType smashToolType() {
        return SmashableContract.ToolType.HAMMER;
    }

    @Override
    public boolean isEffectiveOn(BlockState state) {
        return state.is(BlockTags.MINEABLE_WITH_PICKAXE) || state.is(HfTags.SMASHABLE_HAMMER);
    }

    @Override
    public Component getName(ItemStack stack) {
        return canUse(stack, tier()) ? super.getName(stack)
                : Component.translatable("item.harvestfestival.hammer.broken", super.getName(stack));
    }

    @Override
    public boolean mineBlock(ItemStack stack, Level level, BlockState state, BlockPos pos, LivingEntity owner) {
        if (!(level instanceof ServerLevel server) || !(owner instanceof ServerPlayer player)) {
            return true;
        }
        if (state.is(HfTags.HAMMER_MINEABLE_STONE)
                && canUse(stack, tier())
                && tier() != ToolTier.BASIC
                && !player.isShiftKeyDown()
                && !HammerArea.isBreakingArea()) {
            Direction hitFace = resolveHitFace(server, player, pos);
            if (HammerArea.performSurvival(server, player, stack, tier(), pos, hitFace, Direction.fromYRot(player.getYRot())) > 0) {
                PlayerTracking.learnNote(player, HAMMER_NOTE_ID);
            }
            return true;
        }
        boolean effective = !player.isCreative() && canUse(stack, tier()) && isEffectiveOn(state);
        boolean result = mineOrdinaryBlock(stack, server, player, state, pos);
        if (effective) {
            PlayerTracking.learnNote(player, HAMMER_NOTE_ID);
        }
        return result;
    }

    public static boolean recordHammerNote(IAttachmentHolder holder) {
        return PlayerTracking.learnNoteOn(holder, HAMMER_NOTE_ID);
    }

    static Direction resolveHitFace(Level level, LivingEntity player, BlockPos pos) {
        if (player instanceof net.minecraft.world.entity.player.Player p) {
            BlockHitResult hit = getPlayerPOVHitResult(level, p, ClipContext.Fluid.NONE);
            if (hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(pos)) {
                return hit.getDirection();
            }
        }
        return player.getNearestViewDirection().getOpposite();
    }

    public static void registerTooltips(RegisterTooltipAppendersEvent event) {
        event.registerAppender(TooltipLocation.POST_CUSTOM, (stack, context, display, player, flag, builder) -> {
            if (!(stack.getItem() instanceof HammerItem hammer) || display.hideTooltip()
                    || !HfClientConfig.showToolTooltips()
                    || !display.shows(ToolContent.FARM_TOOL_STATE.get())) {
                return;
            }
            ToolTooltipFormatter.formatHammer(hammer.tier(), FarmToolState.get(stack), canUse(stack, hammer.tier()))
                    .forEach(builder);
        });
    }
}
