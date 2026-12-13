package harvestfestival.knowledge;

import harvestfestival.HarvestFestival;
import io.netty.buffer.ByteBuf;
import java.util.Objects;
import java.util.function.Consumer;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Server-to-client payload carrying the current calendar snapshot to open or refresh CalendarScreen. */
public record OpenCalendarPayload(CalendarSnapshot snapshot) implements CustomPacketPayload {
    public static final Type<OpenCalendarPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(HarvestFestival.MOD_ID, "open_calendar"));

    public static final StreamCodec<ByteBuf, OpenCalendarPayload> STREAM_CODEC =
            CalendarSnapshot.STREAM_CODEC.map(OpenCalendarPayload::new, OpenCalendarPayload::snapshot);

    private static volatile Consumer<OpenCalendarPayload> clientHandler = payload -> {};

    public OpenCalendarPayload {
        Objects.requireNonNull(snapshot, "snapshot");
    }

    public static void setClientHandler(Consumer<OpenCalendarPayload> handler) {
        clientHandler = handler != null ? handler : payload -> {};
    }

    public static void dispatchClient(OpenCalendarPayload payload) {
        clientHandler.accept(payload);
    }

    @Override
    public Type<OpenCalendarPayload> type() {
        return TYPE;
    }
}
