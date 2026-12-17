package harvestfestival.npcs;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Client-to-server payload emitted when the player chooses a server-handled option in GuiNPCSelect. */
public record SelectNpcOptionPayload(int entityId, String optionId) implements CustomPacketPayload {
    public static final Type<SelectNpcOptionPayload> TYPE =
            new Type<>(Identifier.parse("harvestfestival:select_npc_option"));

    public static final StreamCodec<ByteBuf, SelectNpcOptionPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SelectNpcOptionPayload::entityId,
            ByteBufCodecs.STRING_UTF8, SelectNpcOptionPayload::optionId,
            SelectNpcOptionPayload::new
    );

    public SelectNpcOptionPayload {
        optionId = optionId == null ? "" : optionId;
    }

    @Override
    public Type<SelectNpcOptionPayload> type() {
        return TYPE;
    }
}
