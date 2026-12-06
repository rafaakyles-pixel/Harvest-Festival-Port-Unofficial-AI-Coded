package harvestfestival.npcs;

import io.netty.buffer.ByteBuf;
import java.util.function.Consumer;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Server-to-client payload opening the NPC dialogue screen with pre-resolved server data. */
public record OpenNpcChatPayload(
        int entityId,
        String npcId,
        String npcNameKey,
        String texture,
        String dialogueKey,
        long playerGold,
        String playerName,
        int relationshipPoints,
        String infoButtonLabelKey,
        String infoDialogueKey,
        int infoDialogueNumberArg,
        boolean giftable
) implements CustomPacketPayload {
    public static final Type<OpenNpcChatPayload> TYPE =
            new Type<>(Identifier.parse("harvestfestival:open_npc_chat"));

    public static final StreamCodec<ByteBuf, OpenNpcChatPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, OpenNpcChatPayload::entityId,
            ByteBufCodecs.STRING_UTF8, OpenNpcChatPayload::npcId,
            ByteBufCodecs.STRING_UTF8, OpenNpcChatPayload::npcNameKey,
            ByteBufCodecs.STRING_UTF8, OpenNpcChatPayload::texture,
            ByteBufCodecs.STRING_UTF8, OpenNpcChatPayload::dialogueKey,
            ByteBufCodecs.VAR_LONG, OpenNpcChatPayload::playerGold,
            ByteBufCodecs.STRING_UTF8, OpenNpcChatPayload::playerName,
            ByteBufCodecs.VAR_INT, OpenNpcChatPayload::relationshipPoints,
            ByteBufCodecs.STRING_UTF8, OpenNpcChatPayload::infoButtonLabelKey,
            ByteBufCodecs.STRING_UTF8, OpenNpcChatPayload::infoDialogueKey,
            ByteBufCodecs.VAR_INT, OpenNpcChatPayload::infoDialogueNumberArg,
            ByteBufCodecs.BOOL, OpenNpcChatPayload::giftable,
            OpenNpcChatPayload::new
    );

    private static volatile Consumer<OpenNpcChatPayload> clientHandler = payload -> {};

    public static void setClientHandler(Consumer<OpenNpcChatPayload> handler) {
        clientHandler = handler != null ? handler : payload -> {};
    }

    public boolean hasInfoButton() {
        return !infoButtonLabelKey.isEmpty() && !infoDialogueKey.isEmpty();
    }

    @Override
    public Type<OpenNpcChatPayload> type() {
        return TYPE;
    }

    public static void register(IEventBus bus) {
        bus.addListener(OpenNpcChatPayload::registerPayloads);
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToClient(TYPE, STREAM_CODEC, (payload, context) ->
                context.enqueueWork(() -> clientHandler.accept(payload)));
        registrar.playToServer(GiveNpcGiftPayload.TYPE, GiveNpcGiftPayload.STREAM_CODEC, (payload, context) ->
                context.enqueueWork(() -> {
                    if (context.player() instanceof ServerPlayer serverPlayer) {
                        NpcGifts.handle(serverPlayer, payload.entityId());
                    }
                }));
    }
}
