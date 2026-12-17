package harvestfestival.knowledge.client;

import harvestfestival.core.HfCore;
import harvestfestival.knowledge.OpenCalendarPayload;
import harvestfestival.knowledge.OpenStatsBookPayload;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

/** Client-only registration for knowledge screens. */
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
}
