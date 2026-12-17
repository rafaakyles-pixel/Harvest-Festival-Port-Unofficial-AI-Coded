package harvestfestival.shipping;

import net.minecraft.network.codec.ByteBufCodecs;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Registers shipping-scoped network payloads. */
public final class ShippingNetwork {
    private ShippingNetwork() {}

    public static void register(IEventBus modBus) {
        modBus.addListener(ShippingNetwork::registerPayloads);
        ShippingPriceSync.registerEvents();
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToClient(
                MorningShippingSummaryPayload.TYPE,
                MorningShippingSummaryPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> MorningShippingSummaryPayload.dispatchClient(payload))
        );
        registrar.playToClient(
                ShippingPriceSync.Snapshot.TYPE,
                ByteBufCodecs.fromCodec(ShippingPriceSync.Snapshot.CODEC),
                (payload, context) -> context.enqueueWork(() -> ShippingPriceSync.applyClientSnapshot(payload))
        );
    }
}
