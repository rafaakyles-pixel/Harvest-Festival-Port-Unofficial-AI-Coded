package harvestfestival.quests;

import io.netty.buffer.ByteBuf;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Client-to-server authoritative request to accept the current daily quest posted on a town quest board. */
public record AcceptDailyQuestPayload(BlockPos boardPos) implements CustomPacketPayload {
    public static final Type<AcceptDailyQuestPayload> TYPE =
            new Type<>(Identifier.parse("harvestfestival:accept_daily_quest"));

    public static final StreamCodec<ByteBuf, AcceptDailyQuestPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC,
            AcceptDailyQuestPayload::boardPos,
            AcceptDailyQuestPayload::new
    );

    public AcceptDailyQuestPayload {
        Objects.requireNonNull(boardPos, "boardPos");
    }

    @Override
    public Type<AcceptDailyQuestPayload> type() {
        return TYPE;
    }
}
