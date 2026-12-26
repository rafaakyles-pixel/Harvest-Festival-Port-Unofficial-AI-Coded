package harvestfestival.calendar;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Registers calendar-related network payloads. */
public final class CalendarNetwork {
    private CalendarNetwork() {}

    public static void register(IEventBus modBus) {
        modBus.addListener(CalendarNetwork::registerPayloads);
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToClient(EditHudPayload.TYPE, EditHudPayload.STREAM_CODEC, (payload, context) ->
                context.enqueueWork(() -> EditHudPayload.dispatchClient(payload)));
        registrar.playToClient(ClockRules.Snapshot.TYPE, ClockRules.Snapshot.STREAM_CODEC, (payload, context) ->
                context.enqueueWork(() -> ClockRules.applyClientSnapshot(payload)));
    }
}
