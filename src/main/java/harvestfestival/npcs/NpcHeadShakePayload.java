package harvestfestival.npcs;

import io.netty.buffer.ByteBuf;
import java.util.function.Consumer;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Server-to-client signal triggering a short head-shake animation on an NPC entity. */
public record NpcHeadShakePayload(int entityId, int durationTicks) implements CustomPacketPayload {
    public static final Type<NpcHeadShakePayload> TYPE =
            new Type<>(Identifier.parse("harvestfestival:npc_head_shake"));

    public static final StreamCodec<ByteBuf, NpcHeadShakePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, NpcHeadShakePayload::entityId,
            ByteBufCodecs.VAR_INT, NpcHeadShakePayload::durationTicks,
            NpcHeadShakePayload::new
    );

    private static volatile Consumer<NpcHeadShakePayload> clientHandler = payload -> {};

    public static void setClientHandler(Consumer<NpcHeadShakePayload> handler) {
        clientHandler = handler != null ? handler : payload -> {};
    }

    static void dispatchClient(NpcHeadShakePayload payload) {
        clientHandler.accept(payload);
    }

    @Override
    public Type<NpcHeadShakePayload> type() {
        return TYPE;
    }
}
