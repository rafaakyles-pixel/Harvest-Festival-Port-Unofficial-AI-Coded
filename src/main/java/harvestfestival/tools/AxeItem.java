package harvestfestival.tools;

import harvestfestival.core.HfClientConfig;
import harvestfestival.core.HfCore;
import harvestfestival.core.HfTags;
import harvestfestival.core.SmashableContract;
import harvestfestival.player.PlayerTracking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.common.tooltip.TooltipLocation;
import net.neoforged.neoforge.event.RegisterTooltipAppendersEvent;

/** Harvest Festival Axe: wood smashing and tier-based tree felling via {@link TreeTasks}. */
public final class AxeItem extends SmashingToolItem {
    public static final Identifier AXE_NOTE_ID = Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "axe");

    public AxeItem(Properties properties, ToolTier tier) {
        super(properties, tier, tier.axeDamage(), tier.axeSpeed());
    }

    @Override
    public SmashableContract.ToolType smashToolType() {
        return SmashableContract.ToolType.AXE;
    }

    @Override
    public boolean isEffectiveOn(BlockState state) {
        return state.is(BlockTags.MINEABLE_WITH_AXE) || state.is(HfTags.SMASHABLE_AXE);
    }

    @Override
    public Component getName(ItemStack stack) {
        return canUse(stack, tier()) ? super.getName(stack)
                : Component.translatable("item.harvestfestival.axe.broken", super.getName(stack));
    }

    @Override
    public boolean mineBlock(ItemStack stack, Level level, BlockState state, BlockPos pos, LivingEntity owner) {
        if (level instanceof ServerLevel server && owner instanceof ServerPlayer player) {
            boolean effective = !player.isCreative() && canUse(stack, tier()) && isEffectiveOn(state);
            boolean result = mineOrdinaryBlock(stack, server, player, state, pos);
            if (effective) {
                PlayerTracking.learnNote(player, AXE_NOTE_ID);
            }
            return result;
        }
        return true;
    }

    public static boolean recordAxeNote(IAttachmentHolder holder) {
        return PlayerTracking.learnNoteOn(holder, AXE_NOTE_ID);
    }

    public static void registerTooltips(RegisterTooltipAppendersEvent event) {
        event.registerAppender(TooltipLocation.POST_CUSTOM, (stack, context, display, player, flag, builder) -> {
            if (!(stack.getItem() instanceof AxeItem axe) || display.hideTooltip()
                    || !HfClientConfig.showToolTooltips()
                    || !display.shows(ToolContent.FARM_TOOL_STATE.get())) {
                return;
            }
            ToolTooltipFormatter.formatAxe(axe.tier(), FarmToolState.get(stack), canUse(stack, axe.tier()))
                    .forEach(builder);
        });
    }
}
