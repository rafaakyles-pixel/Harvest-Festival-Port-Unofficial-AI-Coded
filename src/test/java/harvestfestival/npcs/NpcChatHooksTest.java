package harvestfestival.npcs;

import harvestfestival.calendar.CalendarDate;
import harvestfestival.calendar.FestivalDefinition;
import harvestfestival.quests.QuestActionPayload;
import harvestfestival.shops.RequestOpenShopPayload;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NpcChatHooksTest {
    private static final Identifier QUEST_ID = Identifier.parse("harvestfestival:meet_jenni");
    private static final Identifier NPC_ID = Identifier.parse("harvestfestival:jenni");

    @Test
    void defaultsAreSafeAndCustomHooksRoundTripAndReset() {
        try {
            NpcChatHooks.reset();
            assertFalse(NpcChatHooks.isQuestCompleted(null, QUEST_ID));
            assertTrue(NpcChatHooks.selectQuestOffer(null, NPC_ID).isEmpty());
            assertFalse(NpcChatHooks.hasShop(NPC_ID));
            assertFalse(NpcChatHooks.isShopOpen(NPC_ID, null, 0L, id -> false, Optional.empty()));
            assertTrue(NpcChatHooks.createQuestActionPayload(12, QUEST_ID).isEmpty());
            assertTrue(NpcChatHooks.createOpenShopPayload(12).isEmpty());
            assertEquals(NpcChatHooks.QuestPrompt.EMPTY, new NpcChatHooks.QuestPrompt(null, null, null, null));

            var prompt = new NpcChatHooks.QuestPrompt(
                    QUEST_ID.toString(), "btn.talk", "quest.title", "quest.preview");
            NpcChatHooks.registerQuestHook(new NpcChatHooks.QuestHook() {
                @Override
                public boolean isCompleted(ServerPlayer player, Identifier questId) {
                    return QUEST_ID.equals(questId);
                }

                @Override
                public Optional<NpcChatHooks.QuestPrompt> selectOffer(ServerPlayer player, Identifier npcId) {
                    return NPC_ID.equals(npcId) ? Optional.of(prompt) : Optional.empty();
                }
            });
            NpcChatHooks.registerShopHook(new NpcChatHooks.ShopHook() {
                @Override
                public boolean hasShop(Identifier npcId) {
                    return NPC_ID.equals(npcId);
                }

                @Override
                public boolean isOpen(
                        Identifier npcId,
                        CalendarDate date,
                        long timeOfDay,
                        Predicate<Identifier> completedQuests,
                        Optional<FestivalDefinition> activeFestival) {
                    return NPC_ID.equals(npcId) && completedQuests.test(QUEST_ID);
                }
            });
            NpcChatHooks.setQuestActionPayloadFactory(QuestActionPayload::new);
            NpcChatHooks.setOpenShopPayloadFactory(RequestOpenShopPayload::new);
            NpcChatHooks.setOpenShopModePayloadFactory(RequestOpenShopPayload::new);

            assertTrue(NpcChatHooks.isQuestCompleted(null, QUEST_ID));
            assertEquals(Optional.of(prompt), NpcChatHooks.selectQuestOffer(null, NPC_ID));
            assertTrue(NpcChatHooks.hasShop(NPC_ID));
            assertTrue(NpcChatHooks.isShopOpen(NPC_ID, null, 9000L, QUEST_ID::equals, Optional.empty()));
            assertFalse(NpcChatHooks.canSellToShop(NPC_ID));

            var questPayload = NpcChatHooks.createQuestActionPayload(42, QUEST_ID).orElseThrow();
            assertEquals(new QuestActionPayload(42, QUEST_ID), questPayload);
            var shopPayload = NpcChatHooks.createOpenShopPayload(42).orElseThrow();
            assertEquals(new RequestOpenShopPayload(42, false), shopPayload);
            var sellShopPayload = NpcChatHooks.createOpenShopPayload(42, true).orElseThrow();
            assertEquals(new RequestOpenShopPayload(42, true), sellShopPayload);

            assertThrows(NullPointerException.class, () -> NpcChatHooks.registerQuestHook(null));
            assertThrows(NullPointerException.class, () -> NpcChatHooks.registerShopHook(null));
            assertThrows(NullPointerException.class, () -> NpcChatHooks.setQuestActionPayloadFactory(null));
            assertThrows(NullPointerException.class, () -> NpcChatHooks.setOpenShopPayloadFactory(null));
            assertThrows(NullPointerException.class, () -> NpcChatHooks.setOpenShopModePayloadFactory(null));
            assertThrows(NullPointerException.class, () -> NpcChatHooks.registerBusyHook(null));
            assertThrows(NullPointerException.class, () -> NpcChatHooks.registerBusyDialogueHook(null));
            assertThrows(NullPointerException.class, () -> NpcChatHooks.registerExtraOptionsProvider(null));

            assertTrue(NpcChatHooks.collectExtraOptions(null, NPC_ID).isEmpty());
            var extraOpt = new NpcSelectionOption(
                    "service.test", NpcSelectionOption.ActionKind.SERVER_ACTION, "test.label", "");
            NpcChatHooks.registerExtraOptionsProvider((player, npcId) ->
                    NPC_ID.equals(npcId) ? java.util.List.of(extraOpt) : java.util.List.of());
            assertTrue(NpcChatHooks.collectExtraOptions(null, NPC_ID).isEmpty());

            assertFalse(NpcChatHooks.isBusy(null));
            assertTrue(NpcChatHooks.getBusyDialogueKey(null).isEmpty());
            NpcChatHooks.registerBusyHook(npc -> true);
            NpcChatHooks.registerBusyDialogueHook(npc -> Optional.of("harvestfestival.npc.builder.build|harvestfestival.structures.supermarket"));
            assertFalse(NpcChatHooks.isBusy(null));
            assertTrue(NpcChatHooks.getBusyDialogueKey(null).isEmpty());
        } finally {
            NpcChatHooks.reset();
        }
        assertFalse(NpcChatHooks.hasShop(NPC_ID));
        assertTrue(NpcChatHooks.createOpenShopPayload(42).isEmpty());
    }
}
