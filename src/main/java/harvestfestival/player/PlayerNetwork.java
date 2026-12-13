package harvestfestival.player;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Registers player-scoped network payloads. */
public final class PlayerNetwork {
    private PlayerNetwork() {}

    public static void register(IEventBus modBus) {
        modBus.addListener(PlayerNetwork::registerPayloads);
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToClient(
                MorningShippingSummaryPayload.TYPE,
                MorningShippingSummaryPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> MorningShippingSummaryPayload.dispatchClient(payload))
        );
    }
}
