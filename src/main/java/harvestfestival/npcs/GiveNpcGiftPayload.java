package harvestfestival.npcs;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Client-to-server payload requesting to gift the player's held main-hand item to an NPC. */
public record GiveNpcGiftPayload(int entityId) implements CustomPacketPayload {
    public static final Type<GiveNpcGiftPayload> TYPE =
            new Type<>(Identifier.parse("harvestfestival:give_npc_gift"));

    public static final StreamCodec<ByteBuf, GiveNpcGiftPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, GiveNpcGiftPayload::entityId,
            GiveNpcGiftPayload::new
    );

    @Override
    public Type<GiveNpcGiftPayload> type() {
        return TYPE;
    }
}
