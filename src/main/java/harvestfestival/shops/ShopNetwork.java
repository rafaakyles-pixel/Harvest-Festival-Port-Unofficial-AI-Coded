package harvestfestival.shops;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Registers network payloads for opening shops and executing purchases. */
public final class ShopNetwork {
    private ShopNetwork() {}

    public static void register(IEventBus modBus) {
        modBus.addListener(ShopNetwork::registerPayloads);
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToServer(RequestOpenShopPayload.TYPE, RequestOpenShopPayload.STREAM_CODEC, (payload, context) ->
                context.enqueueWork(() -> {
                    if (context.player() instanceof ServerPlayer serverPlayer) {
                        ShopTransactions.handleOpenShop(serverPlayer, payload.entityId());
                    }
                }));
        registrar.playToServer(PurchaseShopItemPayload.TYPE, PurchaseShopItemPayload.STREAM_CODEC, (payload, context) ->
                context.enqueueWork(() -> {
                    if (context.player() instanceof ServerPlayer serverPlayer) {
                        ShopTransactions.handlePurchase(serverPlayer, payload);
                    }
                }));
        registrar.playToClient(OpenShopPayload.TYPE, OpenShopPayload.STREAM_CODEC, (payload, context) ->
                context.enqueueWork(() -> OpenShopPayload.dispatchClient(payload)));
    }
}
