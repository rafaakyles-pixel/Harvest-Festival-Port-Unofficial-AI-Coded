package harvestfestival.npcs;

import io.netty.buffer.ByteBuf;
import java.util.function.Consumer;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Server-to-client payload opening the NPC dialogue screen with pre-resolved server data. */
public record OpenNpcChatPayload(
        String npcId,
        String npcNameKey,
        String texture,
        String dialogueKey,
        long playerGold,
        String playerName,
        boolean hasWeatherButton,
        String weatherDialogueKey
) implements CustomPacketPayload {
    public static final Type<OpenNpcChatPayload> TYPE =
            new Type<>(Identifier.parse("harvestfestival:open_npc_chat"));

    public static final StreamCodec<ByteBuf, OpenNpcChatPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, OpenNpcChatPayload::npcId,
            ByteBufCodecs.STRING_UTF8, OpenNpcChatPayload::npcNameKey,
            ByteBufCodecs.STRING_UTF8, OpenNpcChatPayload::texture,
            ByteBufCodecs.STRING_UTF8, OpenNpcChatPayload::dialogueKey,
            ByteBufCodecs.VAR_LONG, OpenNpcChatPayload::playerGold,
            ByteBufCodecs.STRING_UTF8, OpenNpcChatPayload::playerName,
            ByteBufCodecs.BOOL, OpenNpcChatPayload::hasWeatherButton,
            ByteBufCodecs.STRING_UTF8, OpenNpcChatPayload::weatherDialogueKey,
            OpenNpcChatPayload::new
    );

    private static volatile Consumer<OpenNpcChatPayload> clientHandler = payload -> {};

    public static void setClientHandler(Consumer<OpenNpcChatPayload> handler) {
        clientHandler = handler != null ? handler : payload -> {};
    }

    @Override
    public Type<OpenNpcChatPayload> type() {
        return TYPE;
    }

    public static void register(IEventBus bus) {
        bus.addListener(OpenNpcChatPayload::registerPayloads);
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(TYPE, STREAM_CODEC, (payload, context) ->
                context.enqueueWork(() -> clientHandler.accept(payload)));
    }
}
