package harvestfestival.npcs;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import harvestfestival.calendar.CalendarDate;
import harvestfestival.calendar.NewDayEvent;
import harvestfestival.calendar.Season;
import harvestfestival.calendar.Weather;
import harvestfestival.npcs.NpcChatModel.AdvanceResult;
import harvestfestival.npcs.NpcChatModel.HeartFill;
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
import net.minecraft.server.packs.resources.Resource;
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
    void dailyDialogueTrackerDoesNotRepeatIsolatesPairsFiltersSeasonWeatherAndResetsOnNewDay() {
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
                        new NpcDefinition.DialogueEntry("greeting.snow", "greeting", Optional.of("snow"),
                                Optional.of("winter"), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty()),
                        new NpcDefinition.DialogueEntry("festival.1", "festival", Optional.empty(), Optional.empty(),
                                Optional.empty(), Optional.empty(), Optional.of(cookingFestival)),
                        new NpcDefinition.DialogueEntry("festival.2", "festival", Optional.empty(), Optional.empty(),
                                Optional.empty(), Optional.empty(), Optional.of(cookingFestival)),
                        new NpcDefinition.DialogueEntry("pending.1", "greeting", Optional.empty(), Optional.of("buildings"))
                )
        );

        // Season & weather filtering blocks snow/winter line during sunny summer
        assertEquals(
                List.of("greeting.1", "greeting.2", "greeting.3"),
                NpcRegistry.eligibleDailyDialogues(
                        npc, Optional.empty(), Optional.of(Season.SUMMER), Optional.of(Weather.SUNNY), q -> false));
        assertEquals(
                List.of("greeting.1", "greeting.2", "greeting.3", "greeting.snow"),
                NpcRegistry.eligibleDailyDialogues(
                        npc, Optional.empty(), Optional.of(Season.WINTER), Optional.of(Weather.SNOW), q -> false));

        // JSON codec preserves optional "season" field
        JsonObject snowEntryJson = new Gson().fromJson(
                "{\"key\":\"k.snow\",\"type\":\"greeting\",\"weather\":\"snow\",\"season\":\"winter\"}",
                JsonObject.class);
        NpcDefinition.DialogueEntry parsedEntry =
                NpcDefinition.DialogueEntry.CODEC.parse(JsonOps.INSTANCE, snowEntryJson).getOrThrow();
        assertEquals(Optional.of("winter"), parsedEntry.season());
        assertEquals(Optional.of("snow"), parsedEntry.weather());
        assertTrue(parsedEntry.matchesEnvironment(Optional.of(Season.WINTER), Optional.of(Weather.SNOW)));
        assertFalse(parsedEntry.matchesEnvironment(Optional.of(Season.SUMMER), Optional.of(Weather.SUNNY)));

        assertEquals(
                List.of("festival.1", "festival.2"),
                NpcRegistry.eligibleDailyDialogues(npc, Optional.of(cookingFestival), q -> false));
        assertEquals(
                List.of("greeting.1", "greeting.2", "greeting.3"),
                NpcRegistry.eligibleDailyDialogues(
                        npc, Optional.of(unknownFestival), Optional.of(Season.SPRING), Optional.of(Weather.SUNNY), q -> false));
        List<String> normalEligible = NpcRegistry.eligibleDailyDialogues(
                npc, Optional.empty(), Optional.of(Season.SPRING), Optional.of(Weather.SUNNY), q -> false);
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
    void interactionFlowDeliversGreetingsFirstThenWelcomeWithActionsOrHeadShakeAndBuildsRequirementOptions() {
        // Shopkeeper with remaining daily dialogue -> speaks daily greeting first while exposing Open Shop + actions
        Decision shopWithDialogue = NpcInteractionFlow.decide(new Context(
                true, true, false, false, "", "", false, true, "harvestfestival.npc.tooltip.clock"));
        assertEquals(Outcome.DIALOGUE, shopWithDialogue.outcome());
        assertEquals(
                List.of(ActionKind.OPEN_SHOP, ActionKind.INFO),
                shopWithDialogue.options().stream().map(NpcSelectionOption::kind).toList());

        // Shopkeeper with exhausted dialogue -> short welcome prompt + Open Shop (without repeating greetings)
        Decision shopExhausted = NpcInteractionFlow.decide(new Context(
                false, true, false, false, "", "", false, false, ""));
        assertEquals(Outcome.WELCOME_DIALOGUE, shopExhausted.outcome());
        assertEquals(NpcInteractionFlow.SHOP_OPTIONS_PROMPT_KEY, shopExhausted.promptKey());
        assertEquals(List.of(ActionKind.OPEN_SHOP), shopExhausted.options().stream().map(NpcSelectionOption::kind).toList());

        // Shopkeeper that accepts selling -> exposes both Buy and Sell options
        Decision shopWithSell = NpcInteractionFlow.decide(new Context(
                false, true, true, false, false, "", "",
                false, true, "", 0, 0, "",
                false, false, false, ""));
        assertEquals(
                List.of(ActionKind.OPEN_SHOP, ActionKind.OPEN_SHOP_SELL),
                shopWithSell.options().stream().map(NpcSelectionOption::kind).toList());

        // Non-shopkeeper with exhausted dialogue and remaining actions -> welcome greeting + action options
        Decision welcomeWithQuestRequirement = NpcInteractionFlow.decide(new Context(
                false,
                false,
                true,
                true,
                "harvestfestival.npc.tooltip.quest.deliver",
                "harvestfestival.quest.deliver_turnips.title",
                true,
                false,
                "harvestfestival:turnip",
                2,
                5,
                "",
                true,
                true,
                true,
                "harvestfestival.npc.tooltip.clock"));
        assertEquals(Outcome.WELCOME_DIALOGUE, welcomeWithQuestRequirement.outcome());
        assertEquals(NpcInteractionFlow.WELCOME_PROMPT_KEY, welcomeWithQuestRequirement.promptKey());
        assertEquals(
                List.of(
                        ActionKind.SHOP_CLOSED,
                        ActionKind.QUEST,
                        ActionKind.QUEST_REMINDER,
                        ActionKind.GIFT,
                        ActionKind.INFO),
                welcomeWithQuestRequirement.options().stream().map(NpcSelectionOption::kind).toList());

        NpcSelectionOption deliverOpt = welcomeWithQuestRequirement.options().get(1);
        assertFalse(deliverOpt.enabled());
        assertTrue(deliverOpt.hasItemRequirement());
        assertFalse(deliverOpt.isRequirementMet());
        assertEquals("harvestfestival:turnip", deliverOpt.requiredItemId());
        assertEquals(2, deliverOpt.ownedCount());
        assertEquals(5, deliverOpt.requiredCount());
        assertEquals("harvestfestival.quest.deliver_turnips.title", deliverOpt.tooltipKey());

        NpcSelectionOption reminderOpt = welcomeWithQuestRequirement.options().get(2);
        assertTrue(reminderOpt.enabled());
        assertEquals(ActionKind.QUEST_REMINDER, reminderOpt.kind());

        // Exhausted dialogue and no actions -> head shake
        Decision exhausted = NpcInteractionFlow.decide(new Context(
                false, false, false, false, "", "", false, false, ""));
        assertEquals(Outcome.HEAD_SHAKE, exhausted.outcome());
        assertTrue(exhausted.options().isEmpty());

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
    void dialogueCameraModelComputesAnglesShortestArcLerpAndSmoothFovZoom() {
        var cam = new NpcDialogueCameraModel();
        assertFalse(cam.isActive());
        assertEquals(0.0F, cam.interpolatedProgress(0.5F));

        for (int i = 0; i < 6; i++) {
            cam.tick(true, 42);
        }
        assertTrue(cam.isActive());
        assertEquals(42, cam.targetEntityId());
        assertEquals(1.0F, cam.interpolatedProgress(1.0F), 1.0E-4F);
        assertEquals(70.0F * NpcDialogueCameraModel.TARGET_FOV_MULTIPLIER,
                NpcDialogueCameraModel.applyFovZoom(70.0F, 1.0F), 1.0E-4F);
        assertEquals(70.0F, NpcDialogueCameraModel.applyFovZoom(70.0F, 0.0F), 1.0E-4F);

        // South (+Z) is yaw 0 in Minecraft; East (+X) is yaw -90
        assertEquals(0.0F, NpcDialogueCameraModel.targetYawDegrees(0.0D, 3.0D), 1.0E-3F);
        assertEquals(-90.0F, NpcDialogueCameraModel.targetYawDegrees(3.0D, 0.0D), 1.0E-3F);
        assertEquals(-45.0F, NpcDialogueCameraModel.targetPitchDegrees(0.0D, 3.0D, 3.0D), 1.0E-3F);

        // Shortest-arc interpolation across +-180 boundary
        float mid = NpcDialogueCameraModel.lerpAngle(0.5F, 170.0F, -170.0F);
        assertEquals(180.0F, mid, 1.0E-3F);

        for (int i = 0; i < 6; i++) {
            cam.tick(false, NpcDialogueCameraModel.NO_ENTITY);
        }
        assertFalse(cam.isActive());
        assertEquals(NpcDialogueCameraModel.NO_ENTITY, cam.targetEntityId());
        assertEquals(0.0F, cam.interpolatedProgress(1.0F), 1.0E-4F);
    }

    @Test
    void chatModelHandlesProgressiveRevealDisabledRequirementOptionsScrollAndSafeLayout() {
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

        assertEquals(AdvanceResult.REVEALED_PAGE, model.advance());
        assertTrue(model.isCurrentPageRevealed());
        assertEquals("Hello", model.visibleLineText(0, model.visibleCharCount(0.0F)));
        assertEquals("World!", model.visibleLineText(1, model.visibleCharCount(0.0F)));

        assertEquals(AdvanceResult.ADVANCED_PAGE, model.advance());
        assertEquals(1, model.pageIndex());
        assertFalse(model.isCurrentPageRevealed());

        assertEquals(AdvanceResult.REVEALED_PAGE, model.advance());
        assertTrue(model.previousPage());
        assertEquals(0, model.pageIndex());
        assertTrue(model.isCurrentPageRevealed());

        assertEquals(AdvanceResult.ADVANCED_PAGE, model.advance());
        assertEquals(AdvanceResult.REVEALED_PAGE, model.advance());
        assertEquals(AdvanceResult.CLOSED, model.advance());

        // Unicode surrogate pair safety
        var surrogateModel = new NpcChatModel(List.of(List.of("A\uD83D\uDC96B")), 2.0D);
        surrogateModel.tick();
        assertEquals("A\uD83D\uDC96", surrogateModel.visibleLineText(0, 2));

        // Options alongside dialogue: disabled requirement blocks confirmation but allows hover/selection focus
        var options = List.of(
                new NpcSelectionOption("open_shop", ActionKind.OPEN_SHOP, "shop.buy", ""),
                new NpcSelectionOption("quest", ActionKind.QUEST, "quest.deliver", "quest.title",
                        false, "harvestfestival:turnip", 2, 5, ""),
                new NpcSelectionOption("quest_reminder", ActionKind.QUEST_REMINDER, "quest.reminder", "quest.title"),
                new NpcSelectionOption("gift", ActionKind.GIFT, "npc.gift", ""),
                new NpcSelectionOption("info", ActionKind.INFO, "npc.info", ""),
                new NpcSelectionOption("extra", ActionKind.SERVER_ACTION, "npc.extra", "")
        );
        model.setOptions(options);
        assertEquals(5, model.visibleOptions().size());
        assertFalse(model.canScrollUp());
        assertTrue(model.canScrollDown());

        // Disabled option at index 1 cannot be executed via selectIndex, selectNumberShortcut, or confirmSelected
        assertTrue(model.selectIndex(1).isEmpty());
        assertEquals(1, model.selectedIndex());
        assertTrue(model.confirmSelected().isEmpty());
        assertTrue(model.selectNumberShortcut(2).isEmpty());

        // Enabled option executes normally
        assertEquals("quest_reminder", model.selectNumberShortcut(3).orElseThrow().id());

        // Wraparound and scroll window across 6 options (max 5 visible)
        model.selectIndex(0);
        model.moveSelection(-1);
        assertEquals(5, model.selectedIndex());
        assertEquals(1, model.scrollOffset());
        assertTrue(model.canScrollUp());
        assertFalse(model.canScrollDown());
        assertEquals("extra", model.confirmSelected().orElseThrow().id());

        assertEquals("Buy", NpcChatModel.stripSelectionPrefix("@Buy"));
        assertEquals("Chat", NpcChatModel.stripSelectionPrefix("Chat"));
        assertEquals(100 - 22, NpcChatModel.computeActionButtonsBaseY(100, 342, 200, 100));
        assertEquals(100 - 48, NpcChatModel.computeActionButtonsBaseY(100, 342, 250, 100));

        // 5-heart display scale with half-hearts across 0..50_000 RP
        assertEquals(List.of(HeartFill.EMPTY, HeartFill.EMPTY, HeartFill.EMPTY, HeartFill.EMPTY, HeartFill.EMPTY),
                NpcChatModel.displayHeartsForPoints(0));
        assertEquals(List.of(HeartFill.EMPTY, HeartFill.EMPTY, HeartFill.EMPTY, HeartFill.EMPTY, HeartFill.EMPTY),
                NpcChatModel.displayHeartsForPoints(4_999));
        assertEquals(List.of(HeartFill.HALF, HeartFill.EMPTY, HeartFill.EMPTY, HeartFill.EMPTY, HeartFill.EMPTY),
                NpcChatModel.displayHeartsForPoints(5_000));
        assertEquals(List.of(HeartFill.FULL, HeartFill.EMPTY, HeartFill.EMPTY, HeartFill.EMPTY, HeartFill.EMPTY),
                NpcChatModel.displayHeartsForPoints(10_000));
        assertEquals(List.of(HeartFill.FULL, HeartFill.FULL, HeartFill.HALF, HeartFill.EMPTY, HeartFill.EMPTY),
                NpcChatModel.displayHeartsForPoints(25_000));
        assertEquals(List.of(HeartFill.FULL, HeartFill.FULL, HeartFill.FULL, HeartFill.FULL, HeartFill.FULL),
                NpcChatModel.displayHeartsForPoints(50_000));
        assertEquals(List.of(HeartFill.FULL, HeartFill.FULL, HeartFill.FULL, HeartFill.FULL, HeartFill.FULL),
                NpcChatModel.displayHeartsForPoints(99_999));

        // Adaptive wooden footer bar keeps full hint unclipped and scales gently on narrow layouts
        NpcChatModel.FooterFit shortFit = NpcChatModel.computeFooterFit(272, 480, 120, 0);
        assertEquals(252, shortFit.footerWidth());
        assertEquals(1.0F, shortFit.textScale(), 1.0E-4F);

        NpcChatModel.FooterFit expandedFit = NpcChatModel.computeFooterFit(272, 480, 245, 0);
        assertEquals(261, expandedFit.footerWidth());
        assertEquals(1.0F, expandedFit.textScale(), 1.0E-4F);

        NpcChatModel.FooterFit scaledFit = NpcChatModel.computeFooterFit(272, 480, 290, 24);
        assertEquals(272, scaledFit.footerWidth());
        assertTrue(scaledFit.textScale() < 1.0F && scaledFit.textScale() >= 0.65F);
        assertTrue(290 * scaledFit.textScale() <= (272 - 14 - 24) + 0.5F);
    }

    @Test
    void chatThemeCodecStreamCodecAndAshleeOverrideWorkWithDefaultFallback() throws Exception {
        JsonObject themeJson = new Gson().fromJson(
                "{\"dialogue_box_sprite\":\"harvestfestival:custom/box\",\"border_tint\":\"#D4A359\",\"corner_item\":\"minecraft:wheat\"}",
                JsonObject.class);
        NpcDefinition.ChatTheme parsed =
                NpcDefinition.ChatTheme.CODEC.parse(JsonOps.INSTANCE, themeJson).getOrThrow();
        assertFalse(parsed.isDefault());
        assertEquals(Optional.of(Identifier.parse("harvestfestival:custom/box")), parsed.dialogueBoxSprite());
        assertEquals(Optional.of(0xFFD4A359), parsed.borderTint());
        assertEquals(Optional.of(Identifier.parse("minecraft:wheat")), parsed.cornerItem());
        assertTrue(parsed.nameTagSprite().isEmpty());
        assertTrue(parsed.cornerIcon().isEmpty());

        byte[] ashleeBytes = readClasspathResource("/data/harvestfestival/npcs/harvestfestival/ashlee.json");
        byte[] jadeBytes = readClasspathResource("/data/harvestfestival/npcs/harvestfestival/jade.json");
        var loaded = NpcRegistry.read(
                java.util.Map.of(
                        Identifier.parse("harvestfestival:npcs/harvestfestival/ashlee.json"),
                        new Resource(null, () -> new java.io.ByteArrayInputStream(ashleeBytes)),
                        Identifier.parse("harvestfestival:npcs/harvestfestival/jade.json"),
                        new Resource(null, () -> new java.io.ByteArrayInputStream(jadeBytes))),
                msg -> fail("Unexpected warning: " + msg));

        NpcDefinition ashlee = loaded.get(Identifier.parse("harvestfestival:ashlee"));
        assertNotNull(ashlee);
        assertTrue(ashlee.chatTheme().isPresent());
        assertEquals(Optional.of(Identifier.parse("minecraft:egg")), ashlee.chatTheme().get().cornerItem());

        NpcDefinition jade = loaded.get(Identifier.parse("harvestfestival:jade"));
        assertNotNull(jade);
        assertTrue(jade.chatTheme().isEmpty());
        assertTrue(jade.chatTheme().orElse(NpcDefinition.ChatTheme.DEFAULT).isDefault());

        var buffer = Unpooled.buffer();
        try {
            NpcDefinition.ChatTheme.STREAM_CODEC.encode(buffer, parsed);
            assertEquals(parsed, NpcDefinition.ChatTheme.STREAM_CODEC.decode(buffer));
            assertFalse(buffer.isReadable());

            NpcDefinition.ChatTheme.STREAM_CODEC.encode(buffer, NpcDefinition.ChatTheme.DEFAULT);
            assertEquals(NpcDefinition.ChatTheme.DEFAULT, NpcDefinition.ChatTheme.STREAM_CODEC.decode(buffer));
            assertFalse(buffer.isReadable());
        } finally {
            buffer.release();
        }
    }

    @Test
    void payloadsCodecsSpritesTranslationsAndCustomOptionHookRoundTripCleanly() throws Exception {
        var options = List.of(
                new NpcSelectionOption(NpcSelectionOption.ID_OPEN_SHOP, ActionKind.OPEN_SHOP,
                        NpcInteractionFlow.SHOP_OPTION_BUY_KEY, ""),
                new NpcSelectionOption(NpcSelectionOption.ID_QUEST, ActionKind.QUEST,
                        "harvestfestival.npc.tooltip.quest.deliver", "harvestfestival.quest.deliver_turnips.title",
                        false, "harvestfestival:turnip", 3, 5, ""),
                new NpcSelectionOption(NpcSelectionOption.ID_QUEST_REMINDER, ActionKind.QUEST_REMINDER,
                        "harvestfestival.npc.tooltip.quest.reminder", "harvestfestival.quest.deliver_turnips.title"),
                new NpcSelectionOption("custom.festival", ActionKind.SERVER_ACTION,
                        "harvestfestival.npc.menu.welcome", "")
        );
        var fullPayload = new OpenNpcChatPayload(
                55,
                "harvestfestival:ashlee",
                "harvestfestival.npc.ashlee.name",
                "harvestfestival:textures/entity/ashlee.png",
                "harvestfestival.npc.ashlee.greeting1",
                1250L,
                "Alex",
                15_000,
                "harvestfestival.npc.tooltip.clock",
                "harvestfestival.npc.ashlee.shop",
                -1,
                true,
                true,
                "harvestfestival:deliver_turnips",
                "harvestfestival.npc.tooltip.quest.deliver",
                "harvestfestival.quest.deliver_turnips.title",
                "",
                "",
                false,
                "",
                "",
                options,
                "harvestfestival.quest.deliver_turnips.reminder",
                new NpcDefinition.ChatTheme(
                        Optional.empty(), Optional.empty(), Optional.empty(),
                        Optional.of(0xFF9C7240), Optional.empty(),
                        Optional.of(Identifier.parse("minecraft:egg")))
        );
        assertTrue(fullPayload.isSelectionMenu());
        assertTrue(fullPayload.hasQuestReminder());

        var shakePayload = new NpcHeadShakePayload(55, 16);
        var selectOptionPayload = new SelectNpcOptionPayload(55, NpcSelectionOption.ID_CHAT);

        var buffer = Unpooled.buffer();
        try {
            OpenNpcChatPayload.STREAM_CODEC.encode(buffer, fullPayload);
            assertEquals(fullPayload, OpenNpcChatPayload.STREAM_CODEC.decode(buffer));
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

        // Verify all 9-slice sprite textures and .png.mcmeta files + option_arrow.png exist on classpath
        for (String sprite : List.of(
                "dialogue_box", "portrait_frame", "name_tag", "footer_bar",
                "option_normal", "option_hover", "option_disabled")) {
            byte[] png = readClasspathResource(
                    "/assets/harvestfestival/textures/gui/sprites/npc_chat/" + sprite + ".png");
            byte[] mcmeta = readClasspathResource(
                    "/assets/harvestfestival/textures/gui/sprites/npc_chat/" + sprite + ".png.mcmeta");
            assertTrue(png.length > 0);
            JsonObject meta = new Gson().fromJson(new String(mcmeta, StandardCharsets.UTF_8), JsonObject.class);
            assertEquals("nine_slice", meta.getAsJsonObject("gui").getAsJsonObject("scaling").get("type").getAsString());
        }
        assertTrue(readClasspathResource("/assets/harvestfestival/textures/gui/sprites/npc_chat/option_arrow.png").length > 0);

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
                "harvestfestival.npc.menu.hint",
                "harvestfestival.npc.option.requirement.met",
                "harvestfestival.npc.option.requirement.missing")) {
            assertTrue(enUs.has(key) && !enUs.get(key).getAsString().isBlank(), "Missing en_us key: " + key);
            assertTrue(ptBr.has(key) && !ptBr.get(key).getAsString().isBlank(), "Missing pt_br key: " + key);
        }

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
