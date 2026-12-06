package harvestfestival.shops.client;

import harvestfestival.HarvestFestival;
import harvestfestival.shops.OpenShopPayload;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

/** Client-only shop screen registration and live payload refresh handler. */
@EventBusSubscriber(modid = HarvestFestival.MOD_ID, value = Dist.CLIENT)
public final class ShopClient {
    private ShopClient() {}

    @SubscribeEvent
    public static void clientSetup(FMLClientSetupEvent event) {
        OpenShopPayload.setClientHandler(payload -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.gui.screen() instanceof NpcShopScreen shopScreen
                    && shopScreen.isSameShop(payload.entityId(), payload.shopId())) {
                shopScreen.updatePayload(payload);
            } else {
                mc.setScreenAndShow(new NpcShopScreen(payload));
            }
        });
    }
}
