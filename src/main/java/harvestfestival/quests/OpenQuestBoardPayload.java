package harvestfestival.quests;

import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Server-to-client snapshot opening or refreshing the town QuestBoardScreen. */
public record OpenQuestBoardPayload(
        BlockPos boardPos,
        boolean hasQuest,
        String bodyKey,
        List<String> bodyArgs
) implements CustomPacketPayload {
    public static final Type<OpenQuestBoardPayload> TYPE =
            new Type<>(Identifier.parse("harvestfestival:open_quest_board"));

    public static final StreamCodec<ByteBuf, OpenQuestBoardPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC,
            OpenQuestBoardPayload::boardPos,
            ByteBufCodecs.BOOL,
            OpenQuestBoardPayload::hasQuest,
            ByteBufCodecs.STRING_UTF8,
            OpenQuestBoardPayload::bodyKey,
            ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()),
            OpenQuestBoardPayload::bodyArgs,
            OpenQuestBoardPayload::new
    );

    private static final AtomicReference<Consumer<OpenQuestBoardPayload>> CLIENT_HANDLER =
            new AtomicReference<>(payload -> {});

    public OpenQuestBoardPayload {
        Objects.requireNonNull(boardPos, "boardPos");
        bodyKey = bodyKey == null ? "" : bodyKey;
        bodyArgs = bodyArgs == null ? List.of() : List.copyOf(bodyArgs);
    }

    public static void setClientHandler(Consumer<OpenQuestBoardPayload> handler) {
        CLIENT_HANDLER.set(Objects.requireNonNull(handler, "handler"));
    }

    public static void handleClient(OpenQuestBoardPayload payload) {
        CLIENT_HANDLER.get().accept(payload);
    }

    @Override
    public Type<OpenQuestBoardPayload> type() {
        return TYPE;
    }
}
