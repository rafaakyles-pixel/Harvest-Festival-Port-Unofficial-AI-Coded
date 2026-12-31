package harvestfestival.shops;

import harvestfestival.calendar.CalendarDate;
import harvestfestival.calendar.FestivalDefinition;
import harvestfestival.npcs.NpcChatHooks;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Registers network payloads for opening shops, purchasing items/blueprints/demolitions, and selling items. */
public final class ShopNetwork {
    private ShopNetwork() {}

    public static void register(IEventBus modBus) {
        NpcChatHooks.registerShopHook(new NpcChatHooks.ShopHook() {
            @Override
            public boolean hasShop(Identifier npcId) {
                return ShopRegistry.INSTANCE.findByNpc(npcId).isPresent();
            }

            @Override
            public boolean isOpen(
                    Identifier npcId,
                    CalendarDate date,
                    long timeOfDay,
                    Predicate<Identifier> completedQuests,
                    Optional<FestivalDefinition> activeFestival) {
                return ShopRegistry.INSTANCE.isOpenForNpc(npcId, date, timeOfDay, completedQuests, activeFestival);
            }

            @Override
            public boolean canSell(Identifier npcId) {
                return ShopRegistry.INSTANCE.findByNpc(npcId).map(ShopDefinition::canSell).orElse(false);
            }

            @Override
            public boolean canSell(Identifier npcId, Optional<FestivalDefinition> activeFestival) {
                return ShopRegistry.INSTANCE.findForNpc(npcId, activeFestival).map(ShopDefinition::canSell).orElse(false);
            }
        });
        NpcChatHooks.setOpenShopPayloadFactory(RequestOpenShopPayload::new);
        NpcChatHooks.setOpenShopModePayloadFactory(RequestOpenShopPayload::new);
        modBus.addListener(ShopNetwork::registerPayloads);
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToServer(RequestOpenShopPayload.TYPE, RequestOpenShopPayload.STREAM_CODEC, (payload, context) ->
                context.enqueueWork(() -> {
                    if (context.player() instanceof ServerPlayer serverPlayer) {
                        ShopTransactions.handleOpenShop(serverPlayer, payload.entityId(), payload.sellMode());
                    }
                }));
        registrar.playToServer(PurchaseShopItemPayload.TYPE, PurchaseShopItemPayload.STREAM_CODEC, (payload, context) ->
                context.enqueueWork(() -> {
                    if (context.player() instanceof ServerPlayer serverPlayer) {
                        ShopTransactions.handlePurchase(serverPlayer, payload);
                    }
                }));
        registrar.playToServer(SellShopItemPayload.TYPE, SellShopItemPayload.STREAM_CODEC, (payload, context) ->
                context.enqueueWork(() -> {
                    if (context.player() instanceof ServerPlayer serverPlayer) {
                        ShopTransactions.handleSell(serverPlayer, payload);
                    }
                }));
        registrar.playToClient(OpenShopPayload.TYPE, OpenShopPayload.STREAM_CODEC, (payload, context) ->
                context.enqueueWork(() -> OpenShopPayload.dispatchClient(payload)));
    }
}
