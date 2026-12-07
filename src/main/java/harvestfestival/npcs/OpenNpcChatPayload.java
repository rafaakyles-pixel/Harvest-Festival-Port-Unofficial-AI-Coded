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
        boolean giftable,
        boolean shopOpen,
        String questId,
        String questButtonLabelKey,
        String questTitleKey,
        String questPreviewDialogueKey,
        String playerSpouseNameKey,
        boolean marriedToNpc,
        String shopClosedDialogueKey
) implements CustomPacketPayload {
    public OpenNpcChatPayload(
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
            boolean giftable,
            boolean shopOpen,
            String questId,
            String questButtonLabelKey,
            String questTitleKey,
            String questPreviewDialogueKey,
            String playerSpouseNameKey,
            boolean marriedToNpc) {
        this(
                entityId,
                npcId,
                npcNameKey,
                texture,
                dialogueKey,
                playerGold,
                playerName,
                relationshipPoints,
                infoButtonLabelKey,
                infoDialogueKey,
                infoDialogueNumberArg,
                giftable,
                shopOpen,
                questId,
                questButtonLabelKey,
                questTitleKey,
                questPreviewDialogueKey,
                playerSpouseNameKey,
                marriedToNpc,
                "");
    }

    public static final Type<OpenNpcChatPayload> TYPE =
            new Type<>(Identifier.parse("harvestfestival:open_npc_chat"));

    public static final StreamCodec<ByteBuf, OpenNpcChatPayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> {
                ByteBufCodecs.VAR_INT.encode(buf, payload.entityId);
                ByteBufCodecs.STRING_UTF8.encode(buf, payload.npcId);
                ByteBufCodecs.STRING_UTF8.encode(buf, payload.npcNameKey);
                ByteBufCodecs.STRING_UTF8.encode(buf, payload.texture);
                ByteBufCodecs.STRING_UTF8.encode(buf, payload.dialogueKey);
                ByteBufCodecs.VAR_LONG.encode(buf, payload.playerGold);
                ByteBufCodecs.STRING_UTF8.encode(buf, payload.playerName);
                ByteBufCodecs.VAR_INT.encode(buf, payload.relationshipPoints);
                ByteBufCodecs.STRING_UTF8.encode(buf, payload.infoButtonLabelKey);
                ByteBufCodecs.STRING_UTF8.encode(buf, payload.infoDialogueKey);
                ByteBufCodecs.VAR_INT.encode(buf, payload.infoDialogueNumberArg);
                ByteBufCodecs.BOOL.encode(buf, payload.giftable);
                ByteBufCodecs.BOOL.encode(buf, payload.shopOpen);
                ByteBufCodecs.STRING_UTF8.encode(buf, payload.questId);
                ByteBufCodecs.STRING_UTF8.encode(buf, payload.questButtonLabelKey);
                ByteBufCodecs.STRING_UTF8.encode(buf, payload.questTitleKey);
                ByteBufCodecs.STRING_UTF8.encode(buf, payload.questPreviewDialogueKey);
                ByteBufCodecs.STRING_UTF8.encode(buf, payload.playerSpouseNameKey);
                ByteBufCodecs.BOOL.encode(buf, payload.marriedToNpc);
                ByteBufCodecs.STRING_UTF8.encode(buf, payload.shopClosedDialogueKey);
            },
            buf -> new OpenNpcChatPayload(
                    ByteBufCodecs.VAR_INT.decode(buf),
                    ByteBufCodecs.STRING_UTF8.decode(buf),
                    ByteBufCodecs.STRING_UTF8.decode(buf),
                    ByteBufCodecs.STRING_UTF8.decode(buf),
                    ByteBufCodecs.STRING_UTF8.decode(buf),
                    ByteBufCodecs.VAR_LONG.decode(buf),
                    ByteBufCodecs.STRING_UTF8.decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf),
                    ByteBufCodecs.STRING_UTF8.decode(buf),
                    ByteBufCodecs.STRING_UTF8.decode(buf),
                    ByteBufCodecs.VAR_INT.decode(buf),
                    ByteBufCodecs.BOOL.decode(buf),
                    ByteBufCodecs.BOOL.decode(buf),
                    ByteBufCodecs.STRING_UTF8.decode(buf),
                    ByteBufCodecs.STRING_UTF8.decode(buf),
                    ByteBufCodecs.STRING_UTF8.decode(buf),
                    ByteBufCodecs.STRING_UTF8.decode(buf),
                    ByteBufCodecs.STRING_UTF8.decode(buf),
                    ByteBufCodecs.BOOL.decode(buf),
                    ByteBufCodecs.STRING_UTF8.decode(buf)
            )
    );

    private static volatile Consumer<OpenNpcChatPayload> clientHandler = payload -> {};

    public static void setClientHandler(Consumer<OpenNpcChatPayload> handler) {
        clientHandler = handler != null ? handler : payload -> {};
    }

    public boolean hasInfoButton() {
        return !infoButtonLabelKey.isEmpty() && !infoDialogueKey.isEmpty();
    }

    public boolean hasQuestButton() {
        return !questId.isEmpty() && !questButtonLabelKey.isEmpty();
    }

    public boolean hasQuestTitle() {
        return !questTitleKey.isEmpty();
    }

    public boolean hasQuestPreview() {
        return hasQuestButton() && !questPreviewDialogueKey.isEmpty();
    }

    public boolean hasPlayerSpouse() {
        return !playerSpouseNameKey.isEmpty();
    }

    public boolean hasShopClosedDialogue() {
        return !shopClosedDialogueKey.isEmpty();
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
        registrar.playToServer(CloseNpcChatPayload.TYPE, CloseNpcChatPayload.STREAM_CODEC, (payload, context) ->
                context.enqueueWork(() -> {
                    if (context.player() instanceof ServerPlayer serverPlayer) {
                        HfNpcEntity.handleCloseChat(serverPlayer, payload.entityId());
                    }
                }));
    }
}
