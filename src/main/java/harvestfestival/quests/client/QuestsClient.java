package harvestfestival.quests.client;

import harvestfestival.core.HfCore;
import harvestfestival.quests.OpenQuestBoardPayload;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

/** Client-only registration for QuestBoardScreen. */
@EventBusSubscriber(modid = HfCore.MOD_ID, value = Dist.CLIENT)
public final class QuestsClient {
    private QuestsClient() {}

    @SubscribeEvent
    public static void clientSetup(FMLClientSetupEvent event) {
        OpenQuestBoardPayload.setClientHandler(payload -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.gui.screen() instanceof QuestBoardScreen screen) {
                screen.updateSnapshot(payload);
            } else {
                mc.setScreenAndShow(new QuestBoardScreen(payload));
            }
        });
    }
}
