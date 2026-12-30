package harvestfestival.quests;

import harvestfestival.npcs.NpcChatHooks;
import java.util.Optional;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Registers network payloads for server-authoritative quest actions. */
public final class QuestNetwork {
    private QuestNetwork() {}

    public static void register(IEventBus modBus) {
        NpcChatHooks.registerQuestHook(new NpcChatHooks.QuestHook() {
            @Override
            public boolean isCompleted(ServerPlayer player, Identifier questId) {
                return PlayerQuests.isCompleted(player, questId);
            }

            @Override
            public Optional<String> tryAutoTriggerTalkQuest(ServerPlayer player, Identifier npcId) {
                return QuestActions.tryAutoTriggerTalkQuest(player, npcId);
            }

            @Override
            public Optional<NpcChatHooks.QuestPrompt> selectOffer(ServerPlayer player, Identifier npcId) {
                return QuestActions.selectOfferForPlayer(player, npcId)
                        .map(offer -> {
                            QuestDefinition quest = offer.quest();
                            if (offer.kind() == QuestEngine.ActionKind.DELIVER
                                    || offer.kind() == QuestEngine.ActionKind.REMINDER) {
                                int owned = QuestActions.countRequiredItems(player, quest);
                                int required = quest.objective().count();
                                boolean met = offer.kind() == QuestEngine.ActionKind.DELIVER || owned >= required;
                                String iconId = QuestActions.resolveRequirementIconItem(player, quest)
                                        .map(Identifier::toString)
                                        .orElse("");
                                String requirementLabelKey = QuestActions.resolveRequirementLabelKey(quest, owned);
                                String reminderKey = offer.kind() == QuestEngine.ActionKind.REMINDER
                                        ? quest.dialogues().reminderOrFallback()
                                        : "";
                                return new NpcChatHooks.QuestPrompt(
                                        offer.questId().toString(),
                                        QuestEngine.ActionKind.DELIVER.buttonLabelKey(),
                                        offer.titleKey(),
                                        "",
                                        true,
                                        met,
                                        iconId,
                                        owned,
                                        required,
                                        requirementLabelKey,
                                        reminderKey);
                            }
                            return new NpcChatHooks.QuestPrompt(
                                    offer.questId().toString(),
                                    offer.initialButtonLabelKey(),
                                    offer.titleKey(),
                                    offer.previewDialogueKey());
                        });
            }
        });
        NpcChatHooks.setQuestActionPayloadFactory(QuestActionPayload::new);
        modBus.addListener(QuestNetwork::registerPayloads);
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToServer(QuestActionPayload.TYPE, QuestActionPayload.STREAM_CODEC, (payload, context) ->
                context.enqueueWork(() -> {
                    if (context.player() instanceof ServerPlayer serverPlayer) {
                        QuestActions.handle(serverPlayer, payload.entityId(), payload.questId());
                    }
                }));
        registrar.playToServer(AcceptDailyQuestPayload.TYPE, AcceptDailyQuestPayload.STREAM_CODEC, (payload, context) ->
                context.enqueueWork(() -> {
                    if (context.player() instanceof ServerPlayer serverPlayer) {
                        DailyQuestService.handleAcceptQuest(serverPlayer, payload.boardPos());
                    }
                }));
        registrar.playToClient(OpenQuestBoardPayload.TYPE, OpenQuestBoardPayload.STREAM_CODEC, (payload, context) ->
                context.enqueueWork(() -> OpenQuestBoardPayload.handleClient(payload)));
    }
}
