package harvestfestival.shipping;

import harvestfestival.core.SizeableSize;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Server-to-client payload carrying the player's liquidated morning shipping summary. */
public record MorningShippingSummaryPayload(List<Entry> items, long totalGold) implements CustomPacketPayload {
    public static final Type<MorningShippingSummaryPayload> TYPE =
            new Type<>(Identifier.parse("harvestfestival:morning_shipping_summary"));

    public static final StreamCodec<ByteBuf, MorningShippingSummaryPayload> STREAM_CODEC = StreamCodec.composite(
            Entry.STREAM_CODEC.apply(ByteBufCodecs.list()),
            MorningShippingSummaryPayload::items,
            ByteBufCodecs.LONG,
            MorningShippingSummaryPayload::totalGold,
            MorningShippingSummaryPayload::new
    );

    private static volatile Consumer<MorningShippingSummaryPayload> clientHandler = payload -> {};

    public MorningShippingSummaryPayload {
        items = List.copyOf(Objects.requireNonNull(items, "items"));
    }

    public static void setClientHandler(Consumer<MorningShippingSummaryPayload> handler) {
        clientHandler = handler != null ? handler : payload -> {};
    }

    public static void dispatchClient(MorningShippingSummaryPayload payload) {
        clientHandler.accept(payload);
    }

    @Override
    public Type<MorningShippingSummaryPayload> type() {
        return TYPE;
    }

    public record Entry(Identifier itemId, Optional<SizeableSize> size, int count, long gold) {
        public static final StreamCodec<ByteBuf, Entry> STREAM_CODEC = StreamCodec.composite(
                Identifier.STREAM_CODEC,
                Entry::itemId,
                ByteBufCodecs.optional(SizeableSize.STREAM_CODEC),
                Entry::size,
                ByteBufCodecs.VAR_INT,
                Entry::count,
                ByteBufCodecs.LONG,
                Entry::gold,
                Entry::new
        );

        public Entry(Identifier itemId, int count, long gold) {
            this(itemId, Optional.empty(), count, gold);
        }

        public Entry {
            Objects.requireNonNull(itemId, "itemId");
            size = size == null ? Optional.empty() : size;
            if (count <= 0) {
                throw new IllegalArgumentException("count must be positive");
            }
        }
    }
}
