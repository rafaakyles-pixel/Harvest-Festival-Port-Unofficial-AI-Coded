package harvestfestival.quests;

import java.util.List;
import java.util.Optional;
import net.minecraft.SharedConstants;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class QuestEngineTest {
    private static final Identifier JENNI = Identifier.parse("harvestfestival:jenni");
    private static final Identifier MEET = Identifier.parse("harvestfestival:meet_jenni");
    private static final Identifier WEDNESDAY = Identifier.parse("harvestfestival:open_wednesdays");
    private static final Identifier DELIVER = Identifier.parse("harvestfestival:deliver_logs");

    @BeforeAll
    static void bootstrapRegistries() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        DataComponentMap stack64 = DataComponentMap.builder().set(DataComponents.MAX_STACK_SIZE, 64).build();
        Items.DIRT.builtInRegistryHolder().bindComponents(stack64);
        Items.COBBLESTONE.builtInRegistryHolder().bindComponents(stack64);
    }

    private static QuestDefinition talkQuest(
            Identifier id,
            List<Identifier> prereqs,
            int minRelationship) {
        return new QuestDefinition(
                id,
                JENNI,
                "title." + id.getPath(),
                prereqs,
                minRelationship,
                new QuestDefinition.Objective(QuestDefinition.ObjectiveType.TALK, Optional.empty(), 0),
                new QuestDefinition.Dialogues(Optional.empty(), Optional.empty(), "complete." + id.getPath()),
                QuestDefinition.Reward.NONE);
    }

    private static QuestDefinition deliverQuest(Identifier id, List<Identifier> prereqs, int count) {
        return new QuestDefinition(
                id,
                JENNI,
                "title." + id.getPath(),
                prereqs,
                0,
                new QuestDefinition.Objective(
                        QuestDefinition.ObjectiveType.DELIVER,
                        Optional.of(new QuestDefinition.ItemMatcher(Optional.empty(), Optional.of(Identifier.parse("minecraft:cobblestone")))),
                        count),
                new QuestDefinition.Dialogues(
                        Optional.of("start." + id.getPath()),
                        Optional.of("reminder." + id.getPath()),
                        "complete." + id.getPath()),
                QuestDefinition.Reward.NONE);
    }

    @Test
    void checksPrerequisitesAndExactRelationshipThresholds() {
        QuestDefinition meet = talkQuest(MEET, List.of(), 0);
        QuestDefinition wednesday = talkQuest(WEDNESDAY, List.of(MEET), 15_000);

        assertTrue(QuestEngine.isEligible(meet, QuestProgressData.EMPTY, 0));
        assertFalse(QuestEngine.isEligible(wednesday, QuestProgressData.EMPTY, 15_000));

        var afterMeet = QuestProgressData.EMPTY.complete(MEET);
        assertFalse(QuestEngine.isEligible(meet, afterMeet, 15_000));
        assertFalse(QuestEngine.isEligible(wednesday, afterMeet, 14_999));
        assertTrue(QuestEngine.isEligible(wednesday, afterMeet, 15_000));

        var activeWednesday = afterMeet.start(WEDNESDAY);
        assertFalse(QuestEngine.isEligible(wednesday, activeWednesday, 20_000));
    }

    @Test
    void selectsOfferByPriorityAndEvaluatesStateTransitions() {
        QuestDefinition meet = talkQuest(MEET, List.of(), 0);
        QuestDefinition wednesday = talkQuest(WEDNESDAY, List.of(MEET), 15_000);
        QuestDefinition deliver = deliverQuest(DELIVER, List.of(MEET), 5);
        List<QuestDefinition> quests = List.of(deliver, meet, wednesday);

        // Talk quest has priority over deliver accept when both are eligible, and meet unlocks first.
        var firstOffer = QuestEngine.selectOffer(quests, QuestProgressData.EMPTY, 0, q -> false).orElseThrow();
        assertEquals(MEET, firstOffer.questId());
        assertEquals(QuestEngine.ActionKind.TALK, firstOffer.kind());
        assertEquals("harvestfestival.npc.tooltip.quest.talk", firstOffer.initialButtonLabelKey());
        assertEquals("title.meet_jenni", firstOffer.titleKey());
        assertEquals("", firstOffer.previewDialogueKey());

        var afterMeet = QuestProgressData.EMPTY.complete(MEET);
        var deliverAcceptOffer = QuestEngine.selectOffer(quests, afterMeet, 14_999, q -> false).orElseThrow();
        assertEquals(DELIVER, deliverAcceptOffer.questId());
        assertEquals(QuestEngine.ActionKind.ACCEPT, deliverAcceptOffer.kind());
        assertEquals("harvestfestival.npc.tooltip.quest.talk", deliverAcceptOffer.initialButtonLabelKey());
        assertEquals("title.deliver_logs", deliverAcceptOffer.titleKey());
        assertEquals("start.deliver_logs", deliverAcceptOffer.previewDialogueKey());

        // Eligible talk quest (15_000 RP) beats active deliver quest that lacks items (REMINDER),
        // while active deliver quest ready to turn in beats eligible talk quest.
        var activeDeliver = afterMeet.start(DELIVER);
        var talkBeatsReminder = QuestEngine.selectOffer(quests, activeDeliver, 15_000, q -> false).orElseThrow();
        assertEquals(WEDNESDAY, talkBeatsReminder.questId());
        assertEquals(QuestEngine.ActionKind.TALK, talkBeatsReminder.kind());

        var readyDeliverBeatsTalk = QuestEngine.selectOffer(quests, activeDeliver, 15_000, q -> true).orElseThrow();
        assertEquals(DELIVER, readyDeliverBeatsTalk.questId());
        assertEquals(QuestEngine.ActionKind.DELIVER, readyDeliverBeatsTalk.kind());
        assertEquals("harvestfestival.npc.tooltip.quest.deliver", readyDeliverBeatsTalk.initialButtonLabelKey());
        assertEquals("", readyDeliverBeatsTalk.previewDialogueKey());

        // When only active deliver without items remains, offer REMINDER.
        var onlyReminder = QuestEngine.selectOffer(quests, activeDeliver, 0, q -> false).orElseThrow();
        assertEquals(DELIVER, onlyReminder.questId());
        assertEquals(QuestEngine.ActionKind.REMINDER, onlyReminder.kind());
        assertEquals("harvestfestival.npc.tooltip.quest.reminder", onlyReminder.initialButtonLabelKey());
        assertEquals("", onlyReminder.previewDialogueKey());

        // Transition evaluation (STARTED shows reminder after local start preview):
        var startResult = QuestEngine.evaluateAction(deliver, afterMeet, 0, true);
        assertEquals(QuestEngine.TransitionResultKind.STARTED, startResult.kind());
        assertEquals("reminder.deliver_logs", startResult.dialogueKey());
        assertFalse(startResult.shouldConsumeItems());
        assertFalse(startResult.shouldGrantRewards());

        var reminderResult = QuestEngine.evaluateAction(deliver, activeDeliver, 0, false);
        assertEquals(QuestEngine.TransitionResultKind.REMINDER, reminderResult.kind());
        assertEquals("reminder.deliver_logs", reminderResult.dialogueKey());
        assertFalse(reminderResult.shouldConsumeItems());
        assertFalse(reminderResult.shouldGrantRewards());

        var completeDeliver = QuestEngine.evaluateAction(deliver, activeDeliver, 0, true);
        assertEquals(QuestEngine.TransitionResultKind.COMPLETED, completeDeliver.kind());
        assertEquals("complete.deliver_logs", completeDeliver.dialogueKey());
        assertTrue(completeDeliver.shouldConsumeItems());
        assertTrue(completeDeliver.shouldGrantRewards());

        var ignoredCompleted = QuestEngine.evaluateAction(deliver, activeDeliver.complete(DELIVER), 0, true);
        assertEquals(QuestEngine.TransitionResultKind.IGNORED, ignoredCompleted.kind());
    }

    @Test
    void matchesItemsAndTagsAndConsumesAcrossStacksAtomically() {
        var exactMatcher = new QuestDefinition.ItemMatcher(
                Optional.empty(), Optional.of(Identifier.parse("minecraft:cobblestone")));
        var tagKey = TagKey.create(Registries.ITEM, Identifier.parse("c:crops/turnip"));
        var tagMatcher = new QuestDefinition.ItemMatcher(Optional.of(tagKey), Optional.empty());

        assertTrue(exactMatcher.matches(Identifier.parse("minecraft:cobblestone"), t -> false));
        assertFalse(exactMatcher.matches(Identifier.parse("minecraft:stone"), t -> false));
        assertTrue(tagMatcher.matches(Identifier.parse("harvestfestival:turnip"), tagKey::equals));
        assertFalse(tagMatcher.matches(Identifier.parse("harvestfestival:turnip"), t -> false));

        List<ItemStack> stacks = List.of(
                new ItemStack(Items.DIRT, 10),
                new ItemStack(Items.COBBLESTONE, 3),
                new ItemStack(Items.COBBLESTONE, 4)
        );
        assertEquals(7, QuestEngine.countMatching(stacks, exactMatcher::matches));

        // Insufficient amount mutates nothing.
        assertFalse(QuestEngine.consumeMatching(stacks, exactMatcher::matches, 8));
        assertEquals(3, stacks.get(1).getCount());
        assertEquals(4, stacks.get(2).getCount());
        assertEquals(10, stacks.get(0).getCount());

        // Exact consumption spans multiple stacks cleanly.
        assertTrue(QuestEngine.consumeMatching(stacks, exactMatcher::matches, 5));
        assertTrue(stacks.get(1).isEmpty());
        assertEquals(2, stacks.get(2).getCount());
        assertEquals(10, stacks.get(0).getCount());
    }
}
