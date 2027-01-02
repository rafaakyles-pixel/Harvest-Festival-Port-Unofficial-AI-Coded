package harvestfestival.knowledge.client;

import harvestfestival.core.HfClientConfig;
import harvestfestival.core.HfCore;
import harvestfestival.knowledge.ItemTooltipModel;
import harvestfestival.knowledge.KnowledgeContent;
import harvestfestival.knowledge.OpenCalendarPayload;
import harvestfestival.knowledge.OpenLetterPayload;
import harvestfestival.knowledge.OpenStatsBookPayload;
import harvestfestival.knowledge.SyncTownMailboxPayload;
import harvestfestival.player.PlayerTracking;
import harvestfestival.shipping.ShippingPriceSync;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterPictureInPictureRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterRenderPipelinesEvent;
import net.neoforged.neoforge.common.tooltip.TooltipLocation;
import net.neoforged.neoforge.event.RegisterTooltipAppendersEvent;

/** Client-only registration for knowledge screens, mailbox renderer, and shipping value tooltips. */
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
        OpenLetterPayload.setClientHandler(payload ->
                Minecraft.getInstance().setScreenAndShow(new LetterScreen(payload.snapshot())));
        SyncTownMailboxPayload.setClientHandler(payload ->
                MailboxClientState.setTownUnreadLetters(payload.hasTownUnreadLetters()));
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(KnowledgeContent.MAILBOX_BE.get(), ctx -> new MailboxBlockEntityRenderer());
    }

    @SubscribeEvent
    public static void registerPipelines(RegisterRenderPipelinesEvent event) {
        SilhouetteItemsPipRenderer.registerPipeline(event);
    }

    @SubscribeEvent
    public static void registerPipRenderers(RegisterPictureInPictureRenderersEvent event) {
        event.register(SilhouetteItemsRenderState.class, SilhouetteItemsPipRenderer::new);
    }

    @SubscribeEvent
    public static void onClientLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        MailboxClientState.reset();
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
