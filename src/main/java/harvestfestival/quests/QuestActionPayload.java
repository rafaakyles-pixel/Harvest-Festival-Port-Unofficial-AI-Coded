package harvestfestival.quests;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Client-to-server request to advance, accept, or turn in a quest with an NPC. */
public record QuestActionPayload(int entityId, Identifier questId) implements CustomPacketPayload {
    public static final Type<QuestActionPayload> TYPE =
            new Type<>(Identifier.parse("harvestfestival:quest_action"));

    public static final StreamCodec<ByteBuf, QuestActionPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT,
            QuestActionPayload::entityId,
            Identifier.STREAM_CODEC,
            QuestActionPayload::questId,
            QuestActionPayload::new
    );

    @Override
    public Type<QuestActionPayload> type() {
        return TYPE;
    }
}
