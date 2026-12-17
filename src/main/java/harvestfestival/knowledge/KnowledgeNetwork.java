package harvestfestival.knowledge;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Registers network payloads for the knowledge/calendar system. */
public final class KnowledgeNetwork {
    private KnowledgeNetwork() {}

    public static void register(IEventBus modBus) {
        modBus.addListener(KnowledgeNetwork::registerPayloads);
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToClient(
                OpenCalendarPayload.TYPE,
                OpenCalendarPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> OpenCalendarPayload.dispatchClient(payload)));
        registrar.playToClient(
                OpenStatsBookPayload.TYPE,
                OpenStatsBookPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> OpenStatsBookPayload.dispatchClient(payload)));
        registrar.playToServer(
                ChooseBirthdayPayload.TYPE,
                ChooseBirthdayPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (context.player() instanceof ServerPlayer serverPlayer) {
                        CalendarBirthdaySelection.handleServer(serverPlayer, payload);
                    }
                }));
        registrar.playToServer(
                MarkNoteReadPayload.TYPE,
                MarkNoteReadPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (context.player() instanceof ServerPlayer serverPlayer) {
                        NoteReadSelection.handleServer(serverPlayer, payload);
                    }
                }));
    }

    public static void sendOpenCalendar(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, new OpenCalendarPayload(CalendarSnapshot.capture(player)));
    }

    public static void sendOpenStatsBook(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, new OpenStatsBookPayload(StatsBookSnapshot.capture(player)));
    }
}
