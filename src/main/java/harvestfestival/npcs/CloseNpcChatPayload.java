package harvestfestival.npcs;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Client-to-server payload notifying that the player closed an NPC dialogue or shop screen. */
public record CloseNpcChatPayload(int entityId) implements CustomPacketPayload {
    public static final Type<CloseNpcChatPayload> TYPE =
            new Type<>(Identifier.parse("harvestfestival:close_npc_chat"));

    public static final StreamCodec<ByteBuf, CloseNpcChatPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, CloseNpcChatPayload::entityId,
            CloseNpcChatPayload::new
    );

    @Override
    public Type<CloseNpcChatPayload> type() {
        return TYPE;
    }
}
