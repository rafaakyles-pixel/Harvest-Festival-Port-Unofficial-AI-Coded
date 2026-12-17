package harvestfestival.knowledge.client;

import harvestfestival.core.HfClientConfig;
import harvestfestival.core.HfCore;
import harvestfestival.knowledge.ItemTooltipModel;
import harvestfestival.knowledge.OpenCalendarPayload;
import harvestfestival.knowledge.OpenStatsBookPayload;
import harvestfestival.player.PlayerTracking;
import harvestfestival.shipping.ShippingPriceSync;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.common.tooltip.TooltipLocation;
import net.neoforged.neoforge.event.RegisterTooltipAppendersEvent;

/** Client-only registration for knowledge screens and shipping value tooltips. */
@EventBusSubscriber(modid = HfCore.MOD_ID, value = Dist.CLIENT)
public final class KnowledgeClient {
    private KnowledgeClient() {}

    @SubscribeEvent
    public static void clientSetup(FMLClientSetupEvent event) {
        OpenCalendarPayload.setClientHandler(payload -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.gui.screen() instanceof CalendarScreen calendarScreen) {
                calendarScreen.updateSnapshot(payload.snapshot());
            } else {
                mc.setScreenAndShow(new CalendarScreen(payload.snapshot()));
            }
        });
        OpenStatsBookPayload.setClientHandler(payload -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.gui.screen() instanceof StatsBookScreen statsScreen) {
                statsScreen.updateSnapshot(payload.snapshot());
            } else {
                mc.setScreenAndShow(new StatsBookScreen(payload.snapshot()));
            }
        });
    }

    @SubscribeEvent
    public static void registerTooltips(RegisterTooltipAppendersEvent event) {
        event.registerAppender(TooltipLocation.POST_CUSTOM, (stack, context, display, player, flag, builder) -> {
            if (display.hideTooltip() || player == null || !HfClientConfig.showShippingValueTooltips()) {
                return;
            }
            long price = ShippingPriceSync.clientPrice(stack);
            if (price <= 0L) {
                return;
            }
            long shippedCount = PlayerTracking.getShippedCount(player, stack.getItem());
            ItemTooltipModel.formatShippingValue(price, shippedCount).ifPresent(builder);
        });
    }
}
