package harvestfestival.npcs;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import harvestfestival.calendar.CalendarDate;
import harvestfestival.calendar.NewDayEvent;
import harvestfestival.calendar.Season;
import harvestfestival.npcs.NpcChatModel.AdvanceResult;
import harvestfestival.npcs.NpcChatModel.Mode;
import harvestfestival.npcs.NpcInteractionFlow.Context;
import harvestfestival.npcs.NpcInteractionFlow.Decision;
import harvestfestival.npcs.NpcInteractionFlow.Outcome;
import harvestfestival.npcs.NpcSelectionOption.ActionKind;
import io.netty.buffer.Unpooled;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NpcChatPolishTest {
    private static byte[] readClasspathResource(String path) throws Exception {
        try (InputStream stream = NpcChatPolishTest.class.getResourceAsStream(path)) {
            assertNotNull(stream, "Missing classpath resource: " + path);
            return stream.readAllBytes();
        }
    }

    @Test
    void dailyDialogueTrackerDoesNotRepeatIsolatesPairsPreservesFestivalPriorityAndResetsOnNewDay() {
        Identifier cookingFestival = Identifier.parse("harvestfestival:cooking");
        Identifier unknownFestival = Identifier.parse("harvestfestival:unknown");
        var npc = new NpcDefinition(
                Identifier.parse("harvestfestival:test_npc"),
                NpcDefinition.Age.ADULT,
                1.0F,
                0.0F,
                Optional.empty(),
                false,
                Identifier.parse("harvestfestival:textures/entity/jade.png"),
                List.of(
                        new NpcDefinition.DialogueEntry("greeting.1", "greeting", Optional.empty(), Optional.empty()),
                        new NpcDefinition.DialogueEntry("greeting.2", "greeting", Optional.empty(), Optional.empty()),
                        new NpcDefinition.DialogueEntry("greeting.3", "greeting", Optional.empty(), Optional.empty()),
                        new NpcDefinition.DialogueEntry("festival.1", "festival", Optional.empty(), Optional.empty(),
                                Optional.empty(), Optional.empty(), Optional.of(cookingFestival)),
                        new NpcDefinition.DialogueEntry("festival.2", "festival", Optional.empty(), Optional.empty(),
                                Optional.empty(), Optional.empty(), Optional.of(cookingFestival)),
                        new NpcDefinition.DialogueEntry("pending.1", "greeting", Optional.empty(), Optional.of("buildings"))
                )
        );

        assertEquals(
                List.of("festival.1", "festival.2"),
                NpcRegistry.eligibleDailyDialogues(npc, Optional.of(cookingFestival), q -> false));
        assertEquals(
                List.of("greeting.1", "greeting.2", "greeting.3"),
                NpcRegistry.eligibleDailyDialogues(npc, Optional.of(unknownFestival), q -> false));
        List<String> normalEligible = NpcRegistry.eligibleDailyDialogues(npc, Optional.empty(), q -> false);
        assertEquals(List.of("greeting.1", "greeting.2", "greeting.3"), normalEligible);

        var tracker = new NpcDailyDialogueTracker();
        UUID playerOne = UUID.randomUUID();
        UUID playerTwo = UUID.randomUUID();
        Identifier npcOne = Identifier.parse("harvestfestival:jade");
        Identifier npcTwo = Identifier.parse("harvestfestival:yulif");
        RandomSource random = RandomSource.create(12345L);

        Set<String> heard = new HashSet<>();
        for (int i = 0; i < 3; i++) {
            assertTrue(tracker.hasUnused(playerOne, npcOne, normalEligible));
            String chosen = tracker.selectAndMark(playerOne, npcOne, normalEligible, random).orElseThrow();
            assertTrue(heard.add(chosen), "Repeated greeting on same day: " + chosen);
            assertTrue(tracker.isSpoken(playerOne, npcOne, chosen));
        }
        assertEquals(Set.of("greeting.1", "greeting.2", "greeting.3"), heard);
        assertEquals(3, tracker.spokenCount(playerOne, npcOne));
        assertFalse(tracker.hasUnused(playerOne, npcOne, normalEligible));
        assertEquals(Optional.empty(), tracker.selectAndMark(playerOne, npcOne, normalEligible, random));

        // Isolation by player and by NPC
        assertTrue(tracker.hasUnused(playerTwo, npcOne, normalEligible));
        assertTrue(tracker.hasUnused(playerOne, npcTwo, normalEligible));
        assertEquals(0, tracker.spokenCount(playerTwo, npcOne));
        assertEquals(0, tracker.spokenCount(playerOne, npcTwo));

        // Festival priority + exhaustion
        List<String> festivalEligible = NpcRegistry.eligibleDailyDialogues(npc, Optional.of(cookingFestival), q -> false);
        Set<String> festivalHeard = new HashSet<>();
        festivalHeard.add(tracker.selectAndMark(playerTwo, npcOne, festivalEligible, random).orElseThrow());
        festivalHeard.add(tracker.selectAndMark(playerTwo, npcOne, festivalEligible, random).orElseThrow());
        assertEquals(Set.of("festival.1", "festival.2"), festivalHeard);
        assertEquals(Optional.empty(), tracker.selectAndMark(playerTwo, npcOne, festivalEligible, random));

        // NewDayEvent reset on SERVER singleton
        NpcDailyDialogueTracker.SERVER.resetAll();
        assertTrue(NpcDailyDialogueTracker.SERVER.selectAndMark(playerOne, npcOne, List.of("greeting.1"), random).isPresent());
        assertFalse(NpcDailyDialogueTracker.SERVER.hasUnused(playerOne, npcOne, List.of("greeting.1")));
        NpcDailyDialogueTracker.onNewDay(new NewDayEvent(
                null,
                CalendarDate.of(1, Season.SPRING, 1),
                CalendarDate.of(2, Season.SPRING, 1),
                2L));
        assertTrue(NpcDailyDialogueTracker.SERVER.hasUnused(playerOne, npcOne, List.of("greeting.1")));
        NpcDailyDialogueTracker.SERVER.resetAll();
    }

    @Test
    void interactionFlowTransitionsFromDialogueToWelcomeSelectionOrHeadShakeAndHandlesShopMenu() {
        // Remaining dialogue with no open shop -> normal dialogue
        Decision normal = NpcInteractionFlow.decide(new Context(
                true, false, false, true, "harvestfestival.npc.tooltip.quest.talk", "quest.title",
                true, true, "harvestfestival.npc.tooltip.clock"));
        assertEquals(Outcome.DIALOGUE, normal.outcome());
        assertTrue(normal.options().isEmpty());

        // Exhausted dialogue with remaining actions -> welcome selection without repeating chat
        Decision welcome = NpcInteractionFlow.decide(new Context(
                false, false, true, true, "harvestfestival.npc.tooltip.quest.talk", "quest.title",
                true, true, "harvestfestival.npc.tooltip.clock"));
        assertEquals(Outcome.SELECTION_MENU, welcome.outcome());
        assertEquals(NpcInteractionFlow.WELCOME_PROMPT_KEY, welcome.promptKey());
        assertEquals(
                List.of(ActionKind.SHOP_CLOSED, ActionKind.QUEST, ActionKind.GIFT, ActionKind.INFO),
                welcome.options().stream().map(NpcSelectionOption::kind).toList());
        assertEquals("quest.title", welcome.options().get(1).tooltipKey());

        // Exhausted dialogue and no actions -> head shake
        Decision exhausted = NpcInteractionFlow.decide(new Context(
                false, false, false, false, "", "", false, false, ""));
        assertEquals(Outcome.HEAD_SHAKE, exhausted.outcome());
        assertTrue(exhausted.options().isEmpty());

        // Open shop -> GuiNPCSelect shop prompt with Open Shop + Chat while dialogue remains
        Decision shopWithChat = NpcInteractionFlow.decide(new Context(
                true, true, false, false, "", "", false, true, "harvestfestival.npc.tooltip.clock"));
        assertEquals(Outcome.SELECTION_MENU, shopWithChat.outcome());
        assertEquals(NpcInteractionFlow.SHOP_OPTIONS_PROMPT_KEY, shopWithChat.promptKey());
        assertEquals(
                List.of(ActionKind.OPEN_SHOP, ActionKind.CHAT, ActionKind.INFO),
                shopWithChat.options().stream().map(NpcSelectionOption::kind).toList());

        // Open shop after dialogue exhaustion omits Chat
        Decision shopWithoutChat = NpcInteractionFlow.decide(new Context(
                false, true, false, false, "", "", false, false, ""));
        assertEquals(Outcome.SELECTION_MENU, shopWithoutChat.outcome());
        assertEquals(List.of(ActionKind.OPEN_SHOP), shopWithoutChat.options().stream().map(NpcSelectionOption::kind).toList());

        // Gift eligibility rules
        assertFalse(NpcInteractionFlow.isEligibleGift(false, false, false, false, false));
        assertTrue(NpcInteractionFlow.isEligibleGift(true, false, false, false, false));
        assertFalse(NpcInteractionFlow.isEligibleGift(true, false, false, true, false));
        assertFalse(NpcInteractionFlow.isEligibleGift(true, false, false, false, true));
        assertFalse(NpcInteractionFlow.isEligibleGift(true, false, true, false, false));
        assertTrue(NpcInteractionFlow.isEligibleGift(true, true, true, false, true));
        assertTrue(NpcInteractionFlow.isEligibleGift(true, true, false, true, true));
    }

    @Test
    void headShakeCurveStartsAndEndsAtZeroWithSmoothSymmetricalYawOscillation() {
        assertEquals(NpcHeadShake.DEFAULT_DURATION_TICKS, NpcHeadShake.sanitizeDuration(0));
        assertEquals(NpcHeadShake.DEFAULT_DURATION_TICKS, NpcHeadShake.sanitizeDuration(-5));
        assertEquals(NpcHeadShake.MAX_DURATION_TICKS, NpcHeadShake.sanitizeDuration(999));

        int duration = NpcHeadShake.DEFAULT_DURATION_TICKS;
        assertEquals(0.0F, NpcHeadShake.yawOffsetDegrees(0, duration, 0.0F));
        assertEquals(0.0F, NpcHeadShake.yawOffsetDegrees(duration, duration, 0.0F));
        assertEquals(0.0F, NpcHeadShake.yawOffsetDegrees(1, duration, 1.0F));

        boolean sawPositive = false;
        boolean sawNegative = false;
        float maxAbs = 0.0F;
        for (int rem = duration; rem >= 1; rem--) {
            for (float partial : new float[] {0.0F, 0.25F, 0.5F, 0.75F}) {
                float yaw = NpcHeadShake.yawOffsetDegrees(rem, duration, partial);
                assertTrue(Math.abs(yaw) <= NpcHeadShake.MAX_YAW_AMPLITUDE_DEGREES + 0.001F);
                maxAbs = Math.max(maxAbs, Math.abs(yaw));
                if (yaw > 5.0F) sawPositive = true;
                if (yaw < -5.0F) sawNegative = true;
            }
        }
        assertTrue(sawPositive, "Expected positive yaw swing during head shake");
        assertTrue(sawNegative, "Expected negative yaw swing during head shake");
        assertTrue(maxAbs > 15.0F, "Expected noticeable head shake swing");
    }

    @Test
    void chatModelHandlesProgressiveRevealPaginationGuiSelectNavigationAndSafeLayout() {
        // Dialogue progressive reveal + 2-step advance
        var model = new NpcChatModel(
                List.of(
                        List.of("Hello", "World!"),
                        List.of("Page2")),
                2.0D);
        assertEquals(Mode.DIALOGUE, model.mode());
        assertEquals(0, model.visibleCharCount(0.0F));
        assertEquals(1, model.visibleCharCount(0.5F));
        assertFalse(model.isCurrentPageRevealed());

        model.tick(); // 2 chars
        assertEquals("He", model.visibleLineText(0, model.visibleCharCount(0.0F)));
        assertEquals("", model.visibleLineText(1, model.visibleCharCount(0.0F)));

        // 1st advance completes current page immediately
        assertEquals(AdvanceResult.REVEALED_PAGE, model.advance());
        assertTrue(model.isCurrentPageRevealed());
        assertEquals(0, model.pageIndex());
        assertEquals("Hello", model.visibleLineText(0, model.visibleCharCount(0.0F)));
        assertEquals("World!", model.visibleLineText(1, model.visibleCharCount(0.0F)));

        // 2nd advance moves to page 2 and resets reveal
        assertEquals(AdvanceResult.ADVANCED_PAGE, model.advance());
        assertEquals(1, model.pageIndex());
        assertFalse(model.isCurrentPageRevealed());
        assertEquals(0, model.visibleCharCount(0.0F));

        // Previous page returns to revealed page 1
        assertEquals(AdvanceResult.REVEALED_PAGE, model.advance());
        assertTrue(model.previousPage());
        assertEquals(0, model.pageIndex());
        assertTrue(model.isCurrentPageRevealed());

        // Advance through to end closes
        assertEquals(AdvanceResult.ADVANCED_PAGE, model.advance());
        assertEquals(AdvanceResult.REVEALED_PAGE, model.advance());
        assertEquals(AdvanceResult.CLOSED, model.advance());

        // Unicode surrogate pair safety (e.g. heart or emoji)
        var surrogateModel = new NpcChatModel(List.of(List.of("A\uD83D\uDC96B")), 2.0D);
        surrogateModel.tick(); // 2 chars ends inside high surrogate at index 1
        assertEquals("A\uD83D\uDC96", surrogateModel.visibleLineText(0, 2));

        // Selection navigation, wraparound, scrolling, number shortcuts, and @ prefix strip
        var options = List.of(
                new NpcSelectionOption("open_shop", ActionKind.OPEN_SHOP, "shop.buy", ""),
                new NpcSelectionOption("chat", ActionKind.CHAT, "shop.chat", ""),
                new NpcSelectionOption("quest", ActionKind.QUEST, "quest.talk", "quest.title"),
                new NpcSelectionOption("gift", ActionKind.GIFT, "npc.gift", ""),
                new NpcSelectionOption("info", ActionKind.INFO, "npc.info", "")
        );
        var select = NpcChatModel.selection(NpcInteractionFlow.SHOP_OPTIONS_PROMPT_KEY, options);
        assertEquals(Mode.SELECTION, select.mode());
        assertEquals(0, select.selectedIndex());
        assertEquals(3, select.visibleOptions().size());
        assertFalse(select.canScrollUp());
        assertTrue(select.canScrollDown());

        select.moveSelection(-1); // wrap to last
        assertEquals(4, select.selectedIndex());
        assertEquals(2, select.scrollOffset());
        assertTrue(select.canScrollUp());
        assertFalse(select.canScrollDown());
        assertEquals(List.of("quest", "gift", "info"), select.visibleOptions().stream().map(NpcSelectionOption::id).toList());

        select.moveSelection(1); // wrap back to 0
        assertEquals(0, select.selectedIndex());
        assertEquals(0, select.scrollOffset());

        assertTrue(select.hoverVisibleRow(2));
        assertEquals(2, select.selectedIndex());
        assertFalse(select.hoverVisibleRow(3));

        assertEquals("gift", select.selectNumberShortcut(4).orElseThrow().id());
        assertTrue(select.selectNumberShortcut(9).isEmpty());
        assertEquals("Buy", NpcChatModel.stripSelectionPrefix("@Buy"));
        assertEquals("Chat", NpcChatModel.stripSelectionPrefix("Chat"));

        // Safe action button placement avoiding header collision
        assertEquals(100 - 22, NpcChatModel.computeActionButtonsBaseY(100, 342, 200, 100));
        assertEquals(100 - 48, NpcChatModel.computeActionButtonsBaseY(100, 342, 250, 100));
    }

    @Test
    void newPayloadsCodecsTranslationsAndCustomOptionHookRoundTripCleanly() throws Exception {
        var options = List.of(
                new NpcSelectionOption(NpcSelectionOption.ID_OPEN_SHOP, ActionKind.OPEN_SHOP,
                        NpcInteractionFlow.SHOP_OPTION_BUY_KEY, ""),
                new NpcSelectionOption(NpcSelectionOption.ID_QUEST, ActionKind.QUEST,
                        "harvestfestival.npc.tooltip.quest.talk", "harvestfestival.quest.deliver_turnips.title"),
                new NpcSelectionOption("custom.festival", ActionKind.SERVER_ACTION,
                        "harvestfestival.npc.menu.welcome", "")
        );
        var selectionPayload = new OpenNpcChatPayload(
                55,
                "harvestfestival:jenni",
                "harvestfestival.npc.jenni.name",
                "harvestfestival:textures/entity/jenni.png",
                "",
                1250L,
                "Alex",
                15_000,
                "harvestfestival.npc.tooltip.clock",
                "harvestfestival.npc.jenni.shop",
                -1,
                true,
                true,
                "harvestfestival:deliver_turnips",
                "harvestfestival.npc.tooltip.quest.talk",
                "harvestfestival.quest.deliver_turnips.title",
                "harvestfestival.quest.deliver_turnips.start",
                "",
                false,
                "",
                NpcInteractionFlow.SHOP_OPTIONS_PROMPT_KEY,
                options
        );
        assertTrue(selectionPayload.isSelectionMenu());

        var shakePayload = new NpcHeadShakePayload(55, 16);
        var selectOptionPayload = new SelectNpcOptionPayload(55, NpcSelectionOption.ID_CHAT);

        var buffer = Unpooled.buffer();
        try {
            OpenNpcChatPayload.STREAM_CODEC.encode(buffer, selectionPayload);
            assertEquals(selectionPayload, OpenNpcChatPayload.STREAM_CODEC.decode(buffer));
            assertFalse(buffer.isReadable());

            NpcHeadShakePayload.STREAM_CODEC.encode(buffer, shakePayload);
            assertEquals(shakePayload, NpcHeadShakePayload.STREAM_CODEC.decode(buffer));
            assertFalse(buffer.isReadable());

            SelectNpcOptionPayload.STREAM_CODEC.encode(buffer, selectOptionPayload);
            assertEquals(selectOptionPayload, SelectNpcOptionPayload.STREAM_CODEC.decode(buffer));
            assertFalse(buffer.isReadable());
        } finally {
            buffer.release();
        }

        // Translation coverage for new keys in both en_us and pt_br
        JsonObject enUs = new Gson().fromJson(
                new String(readClasspathResource("/assets/harvestfestival/lang/en_us.json"), StandardCharsets.UTF_8),
                JsonObject.class);
        JsonObject ptBr = new Gson().fromJson(
                new String(readClasspathResource("/assets/harvestfestival/lang/pt_br.json"), StandardCharsets.UTF_8),
                JsonObject.class);
        for (String key : List.of(
                "harvestfestival.shop.general.options",
                "harvestfestival.shop.general.options.shop",
                "harvestfestival.shop.general.options.chat",
                "harvestfestival.npc.menu.welcome",
                "harvestfestival.npc.chat.hint.reveal",
                "harvestfestival.npc.chat.hint.next",
                "harvestfestival.npc.chat.hint.close",
                "harvestfestival.npc.menu.hint")) {
            assertTrue(enUs.has(key) && !enUs.get(key).getAsString().isBlank(), "Missing en_us key: " + key);
            assertTrue(ptBr.has(key) && !ptBr.get(key).getAsString().isBlank(), "Missing pt_br key: " + key);
        }

        // Extensible custom option hook lifecycle
        try {
            NpcChatHooks.registerOptionHandler((player, npc, opt) -> "custom.option".equals(opt));
            assertTrue(NpcChatHooks.handleCustomOption(null, null, "custom.option"));
            assertFalse(NpcChatHooks.handleCustomOption(null, null, "other"));
        } finally {
            NpcChatHooks.reset();
        }
        assertFalse(NpcChatHooks.handleCustomOption(null, null, "custom.option"));
    }
}
