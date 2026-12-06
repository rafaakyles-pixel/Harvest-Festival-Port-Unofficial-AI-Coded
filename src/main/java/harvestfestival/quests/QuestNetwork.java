package harvestfestival.quests;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Registers network payloads for server-authoritative quest actions. */
public final class QuestNetwork {
    private QuestNetwork() {}

    public static void register(IEventBus modBus) {
        modBus.addListener(QuestNetwork::registerPayloads);
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToServer(QuestActionPayload.TYPE, QuestActionPayload.STREAM_CODEC, (payload, context) ->
                context.enqueueWork(() -> {
                    if (context.player() instanceof ServerPlayer serverPlayer) {
                        QuestActions.handle(serverPlayer, payload.entityId(), payload.questId());
                    }
                }));
    }
}
