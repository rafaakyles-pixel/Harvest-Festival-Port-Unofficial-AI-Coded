package harvestfestival.npcs;

import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Server-to-client payload opening the NPC dialogue screen with pre-resolved server data, options, and optional theme. */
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
        String shopClosedDialogueKey,
        String selectionPromptKey,
        List<NpcSelectionOption> selectionOptions,
        String questReminderDialogueKey,
        NpcDefinition.ChatTheme chatTheme
) implements CustomPacketPayload {
    public OpenNpcChatPayload {
        selectionPromptKey = selectionPromptKey == null ? "" : selectionPromptKey;
        selectionOptions = selectionOptions == null ? List.of() : List.copyOf(selectionOptions);
        questReminderDialogueKey = questReminderDialogueKey == null ? "" : questReminderDialogueKey;
        chatTheme = chatTheme == null ? NpcDefinition.ChatTheme.DEFAULT : chatTheme;
    }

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
                entityId, npcId, npcNameKey, texture, dialogueKey, playerGold, playerName, relationshipPoints,
                infoButtonLabelKey, infoDialogueKey, infoDialogueNumberArg, giftable, shopOpen,
                questId, questButtonLabelKey, questTitleKey, questPreviewDialogueKey,
                playerSpouseNameKey, marriedToNpc, "", "", List.of(), "", NpcDefinition.ChatTheme.DEFAULT);
    }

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
            boolean marriedToNpc,
            String shopClosedDialogueKey) {
        this(
                entityId, npcId, npcNameKey, texture, dialogueKey, playerGold, playerName, relationshipPoints,
                infoButtonLabelKey, infoDialogueKey, infoDialogueNumberArg, giftable, shopOpen,
                questId, questButtonLabelKey, questTitleKey, questPreviewDialogueKey,
                playerSpouseNameKey, marriedToNpc, shopClosedDialogueKey, "", List.of(), "",
                NpcDefinition.ChatTheme.DEFAULT);
    }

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
            boolean marriedToNpc,
            String shopClosedDialogueKey,
            String selectionPromptKey,
            List<NpcSelectionOption> selectionOptions) {
        this(
                entityId, npcId, npcNameKey, texture, dialogueKey, playerGold, playerName, relationshipPoints,
                infoButtonLabelKey, infoDialogueKey, infoDialogueNumberArg, giftable, shopOpen,
                questId, questButtonLabelKey, questTitleKey, questPreviewDialogueKey,
                playerSpouseNameKey, marriedToNpc, shopClosedDialogueKey, selectionPromptKey, selectionOptions, "",
                NpcDefinition.ChatTheme.DEFAULT);
    }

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
            boolean marriedToNpc,
            String shopClosedDialogueKey,
            String selectionPromptKey,
            List<NpcSelectionOption> selectionOptions,
            String questReminderDialogueKey) {
        this(
                entityId, npcId, npcNameKey, texture, dialogueKey, playerGold, playerName, relationshipPoints,
                infoButtonLabelKey, infoDialogueKey, infoDialogueNumberArg, giftable, shopOpen,
                questId, questButtonLabelKey, questTitleKey, questPreviewDialogueKey,
                playerSpouseNameKey, marriedToNpc, shopClosedDialogueKey, selectionPromptKey, selectionOptions,
                questReminderDialogueKey, NpcDefinition.ChatTheme.DEFAULT);
    }

    public static final Type<OpenNpcChatPayload> TYPE =
            new Type<>(Identifier.parse("harvestfestival:open_npc_chat"));

    private static final StreamCodec<ByteBuf, List<NpcSelectionOption>> OPTIONS_CODEC =
            NpcSelectionOption.STREAM_CODEC.apply(ByteBufCodecs.list());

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
                ByteBufCodecs.STRING_UTF8.encode(buf, payload.selectionPromptKey);
                OPTIONS_CODEC.encode(buf, payload.selectionOptions);
                ByteBufCodecs.STRING_UTF8.encode(buf, payload.questReminderDialogueKey);
                NpcDefinition.ChatTheme.STREAM_CODEC.encode(buf, payload.chatTheme);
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
                    ByteBufCodecs.STRING_UTF8.decode(buf),
                    ByteBufCodecs.STRING_UTF8.decode(buf),
                    OPTIONS_CODEC.decode(buf),
                    ByteBufCodecs.STRING_UTF8.decode(buf),
                    NpcDefinition.ChatTheme.STREAM_CODEC.decode(buf)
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

    public boolean hasQuestReminder() {
        return !questReminderDialogueKey.isEmpty();
    }

    public boolean hasPlayerSpouse() {
        return !playerSpouseNameKey.isEmpty();
    }

    public boolean hasShopClosedDialogue() {
        return !shopClosedDialogueKey.isEmpty();
    }

    public boolean isSelectionMenu() {
        return !selectionOptions.isEmpty();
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
        registrar.playToClient(NpcHeadShakePayload.TYPE, NpcHeadShakePayload.STREAM_CODEC, (payload, context) ->
                context.enqueueWork(() -> NpcHeadShakePayload.dispatchClient(payload)));
        registrar.playToServer(GiveNpcGiftPayload.TYPE, GiveNpcGiftPayload.STREAM_CODEC, (payload, context) ->
                context.enqueueWork(() -> {
                    if (context.player() instanceof ServerPlayer serverPlayer) {
                        NpcGifts.handle(serverPlayer, payload.entityId());
                    }
                }));
        registrar.playToServer(SelectNpcOptionPayload.TYPE, SelectNpcOptionPayload.STREAM_CODEC, (payload, context) ->
                context.enqueueWork(() -> {
                    if (context.player() instanceof ServerPlayer serverPlayer) {
                        HfNpcEntity.handleSelectOption(serverPlayer, payload.entityId(), payload.optionId());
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
