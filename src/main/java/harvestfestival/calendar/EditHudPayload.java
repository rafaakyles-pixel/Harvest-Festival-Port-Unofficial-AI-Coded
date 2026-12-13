package harvestfestival.calendar;

import io.netty.buffer.ByteBuf;
import java.util.Objects;
import java.util.function.Consumer;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Server-to-client payload opening the client HUD position editor for {@code date} or {@code gold}. */
public record EditHudPayload(HudEditTarget target) implements CustomPacketPayload {
    public static final Type<EditHudPayload> TYPE =
            new Type<>(Identifier.parse("harvestfestival:edit_hud"));

    public static final StreamCodec<ByteBuf, EditHudPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL.map(
                    gold -> gold ? HudEditTarget.GOLD : HudEditTarget.DATE,
                    target -> target == HudEditTarget.GOLD
            ),
            EditHudPayload::target,
            EditHudPayload::new
    );

    private static volatile Consumer<EditHudPayload> clientHandler = payload -> {};

    public EditHudPayload {
        Objects.requireNonNull(target);
    }

    public static void setClientHandler(Consumer<EditHudPayload> handler) {
        clientHandler = handler != null ? handler : payload -> {};
    }

    public static void dispatchClient(EditHudPayload payload) {
        clientHandler.accept(payload);
    }

    @Override
    public Type<EditHudPayload> type() {
        return TYPE;
    }
}
