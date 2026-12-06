package harvestfestival.quests;

import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/** Pure, deterministic rules for quest eligibility, NPC offer selection, transitions, and atomic item consumption. */
public final class QuestEngine {
    private QuestEngine() {}

    public enum ActionKind {
        TALK("harvestfestival.npc.tooltip.quest.talk"),
        ACCEPT("harvestfestival.npc.tooltip.quest.accept"),
        DELIVER("harvestfestival.npc.tooltip.quest.deliver"),
        REMINDER("harvestfestival.npc.tooltip.quest.reminder");

        private final String buttonLabelKey;

        ActionKind(String buttonLabelKey) {
            this.buttonLabelKey = buttonLabelKey;
        }

        public String buttonLabelKey() {
            return buttonLabelKey;
        }
    }

    public record QuestOffer(QuestDefinition quest, ActionKind kind) {
        public Identifier questId() {
            return quest.id();
        }

        public String buttonLabelKey() {
            return kind.buttonLabelKey();
        }

        public String titleKey() {
            return quest.titleKey();
        }

        public String previewDialogueKey() {
            return kind == ActionKind.ACCEPT ? quest.dialogues().startOrFallback() : "";
        }

        public String initialButtonLabelKey() {
            return kind == ActionKind.ACCEPT ? ActionKind.TALK.buttonLabelKey() : kind.buttonLabelKey();
        }
    }

    public enum TransitionResultKind {
        IGNORED,
        STARTED,
        REMINDER,
        COMPLETED
    }

    public record TransitionResult(
            TransitionResultKind kind,
            String dialogueKey,
            boolean shouldConsumeItems,
            boolean shouldGrantRewards
    ) {
        public static final TransitionResult IGNORED = new TransitionResult(TransitionResultKind.IGNORED, "", false, false);
    }

    public static boolean isEligible(QuestDefinition quest, QuestProgressData progress, int relationshipPoints) {
        if (progress.isCompleted(quest.id()) || progress.isActive(quest.id())) {
            return false;
        }
        if (relationshipPoints < quest.minRelationship()) {
            return false;
        }
        return progress.completed().containsAll(quest.requiresQuests());
    }

    /** Selects the highest-priority quest offer for an NPC: ready active > eligible talk > eligible deliver > active reminder. */
    public static Optional<QuestOffer> selectOffer(
            List<QuestDefinition> npcQuests,
            QuestProgressData progress,
            int relationshipPoints,
            Predicate<QuestDefinition> hasRequiredItems) {
        for (QuestDefinition quest : npcQuests) {
            if (!progress.isActive(quest.id())) {
                continue;
            }
            if (quest.objective().type() == QuestDefinition.ObjectiveType.TALK) {
                return Optional.of(new QuestOffer(quest, ActionKind.TALK));
            }
            if (hasRequiredItems.test(quest)) {
                return Optional.of(new QuestOffer(quest, ActionKind.DELIVER));
            }
        }
        for (QuestDefinition quest : npcQuests) {
            if (quest.objective().type() == QuestDefinition.ObjectiveType.TALK
                    && isEligible(quest, progress, relationshipPoints)) {
                return Optional.of(new QuestOffer(quest, ActionKind.TALK));
            }
        }
        for (QuestDefinition quest : npcQuests) {
            if (quest.objective().type() == QuestDefinition.ObjectiveType.DELIVER
                    && isEligible(quest, progress, relationshipPoints)) {
                return Optional.of(new QuestOffer(quest, ActionKind.ACCEPT));
            }
        }
        for (QuestDefinition quest : npcQuests) {
            if (progress.isActive(quest.id())
                    && quest.objective().type() == QuestDefinition.ObjectiveType.DELIVER) {
                return Optional.of(new QuestOffer(quest, ActionKind.REMINDER));
            }
        }
        return Optional.empty();
    }

    public static TransitionResult evaluateAction(
            QuestDefinition quest,
            QuestProgressData progress,
            int relationshipPoints,
            boolean hasRequiredItems) {
        if (progress.isCompleted(quest.id())) {
            return TransitionResult.IGNORED;
        }
        QuestDefinition.ObjectiveType type = quest.objective().type();
        if (progress.isActive(quest.id())) {
            if (type == QuestDefinition.ObjectiveType.TALK) {
                return new TransitionResult(
                        TransitionResultKind.COMPLETED,
                        quest.dialogues().completeKey(),
                        false,
                        true);
            }
            if (hasRequiredItems) {
                return new TransitionResult(
                        TransitionResultKind.COMPLETED,
                        quest.dialogues().completeKey(),
                        true,
                        true);
            }
            return new TransitionResult(
                    TransitionResultKind.REMINDER,
                    quest.dialogues().reminderOrFallback(),
                    false,
                    false);
        }
        if (!isEligible(quest, progress, relationshipPoints)) {
            return TransitionResult.IGNORED;
        }
        if (type == QuestDefinition.ObjectiveType.TALK) {
            return new TransitionResult(
                    TransitionResultKind.COMPLETED,
                    quest.dialogues().completeKey(),
                    false,
                    true);
        }
        return new TransitionResult(
                TransitionResultKind.STARTED,
                quest.dialogues().reminderOrFallback(),
                false,
                false);
    }

    public static int countMatching(List<ItemStack> stacks, Predicate<ItemStack> matcher) {
        int total = 0;
        for (ItemStack stack : stacks) {
            if (stack != null && !stack.isEmpty() && matcher.test(stack)) {
                total += stack.getCount();
            }
        }
        return total;
    }

    /** Atomically consumes requiredCount matching items across stacks, mutating nothing if total is insufficient. */
    public static boolean consumeMatching(List<ItemStack> stacks, Predicate<ItemStack> matcher, int requiredCount) {
        if (requiredCount <= 0) {
            return true;
        }
        if (countMatching(stacks, matcher) < requiredCount) {
            return false;
        }
        int remaining = requiredCount;
        for (ItemStack stack : stacks) {
            if (remaining <= 0) {
                break;
            }
            if (stack == null || stack.isEmpty() || !matcher.test(stack)) {
                continue;
            }
            int take = Math.min(remaining, stack.getCount());
            stack.shrink(take);
            remaining -= take;
        }
        return remaining == 0;
    }
}
