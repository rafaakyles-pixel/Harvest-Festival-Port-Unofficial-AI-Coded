package harvestfestival.quests;

import harvestfestival.calendar.Season;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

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
            boolean shouldGrantRewards,
            boolean shouldGrantStartRewards,
            boolean markCompleted
    ) {
        public static final TransitionResult IGNORED = new TransitionResult(
                TransitionResultKind.IGNORED, "", false, false, false, false);

        public TransitionResult(
                TransitionResultKind kind,
                String dialogueKey,
                boolean shouldConsumeItems,
                boolean shouldGrantRewards) {
            this(kind, dialogueKey, shouldConsumeItems, shouldGrantRewards, false, kind == TransitionResultKind.COMPLETED);
        }
    }

    private static boolean isBlockedOrUnavailable(
            QuestDefinition quest,
            QuestProgressData progress,
            @Nullable Season currentSeason,
            long currentDay) {
        for (Identifier blocked : quest.requiresNotQuests()) {
            if (progress.isCompleted(blocked)) {
                return true;
            }
        }
        if (currentSeason != null && !quest.seasons().isEmpty() && !quest.seasons().contains(currentSeason)) {
            return true;
        }
        return quest.tradeLimit().isPresent()
                && progress.remainingTradeUses(quest.id(), quest.tradeLimit().get(), currentDay) <= 0;
    }

    public static boolean isEligible(QuestDefinition quest, QuestProgressData progress, int relationshipPoints) {
        return isEligible(quest, progress, relationshipPoints, null, 0L);
    }

    public static boolean isEligible(
            QuestDefinition quest,
            QuestProgressData progress,
            int relationshipPoints,
            @Nullable Season currentSeason,
            long currentDay) {
        return isEligible(quest, progress, relationshipPoints, currentSeason, currentDay, q -> true);
    }

    public static boolean isEligible(
            QuestDefinition quest,
            QuestProgressData progress,
            int relationshipPoints,
            @Nullable Season currentSeason,
            long currentDay,
            Predicate<QuestDefinition> worldConditionsMet) {
        if (progress.isActive(quest.id())) {
            return false;
        }
        if (!quest.repeatable() && progress.isCompleted(quest.id())) {
            return false;
        }
        if (relationshipPoints < quest.minRelationship()) {
            return false;
        }
        if (!progress.completed().containsAll(quest.requiresQuests())) {
            return false;
        }
        if (isBlockedOrUnavailable(quest, progress, currentSeason, currentDay)) {
            return false;
        }
        return worldConditionsMet == null || worldConditionsMet.test(quest);
    }

    /** Selects the highest-priority quest offer for an NPC, keeping non-repeatable quests above repeatable trades. */
    public static Optional<QuestOffer> selectOffer(
            List<QuestDefinition> npcQuests,
            QuestProgressData progress,
            int relationshipPoints,
            Predicate<QuestDefinition> hasRequiredItems) {
        return selectOffer(npcQuests, progress, relationshipPoints, hasRequiredItems, null, 0L);
    }

    /** Selects the highest-priority quest offer for an NPC, respecting seasons, blocking quests, and trade quotas. */
    public static Optional<QuestOffer> selectOffer(
            List<QuestDefinition> npcQuests,
            QuestProgressData progress,
            int relationshipPoints,
            Predicate<QuestDefinition> hasRequiredItems,
            @Nullable Season currentSeason,
            long currentDay) {
        return selectOffer(npcQuests, progress, relationshipPoints, hasRequiredItems, currentSeason, currentDay, q -> true);
    }

    /** Selects the highest-priority quest offer for an NPC, including world conditions (buildings, shipped counts). */
    public static Optional<QuestOffer> selectOffer(
            List<QuestDefinition> npcQuests,
            QuestProgressData progress,
            int relationshipPoints,
            Predicate<QuestDefinition> hasRequiredItems,
            @Nullable Season currentSeason,
            long currentDay,
            Predicate<QuestDefinition> worldConditionsMet) {
        // 1. Active non-repeatable ready
        for (QuestDefinition quest : npcQuests) {
            if (quest.repeatable()
                    || !progress.isActive(quest.id())
                    || isBlockedOrUnavailable(quest, progress, currentSeason, currentDay)) {
                continue;
            }
            if (quest.objective().type() == QuestDefinition.ObjectiveType.TALK) {
                return Optional.of(new QuestOffer(quest, ActionKind.TALK));
            }
            if (hasRequiredItems.test(quest)) {
                return Optional.of(new QuestOffer(quest, ActionKind.DELIVER));
            }
        }
        // 2. Active repeatable ready
        for (QuestDefinition quest : npcQuests) {
            if (!quest.repeatable()
                    || !progress.isActive(quest.id())
                    || isBlockedOrUnavailable(quest, progress, currentSeason, currentDay)) {
                continue;
            }
            if (quest.objective().type() == QuestDefinition.ObjectiveType.TALK) {
                return Optional.of(new QuestOffer(quest, ActionKind.TALK));
            }
            if (hasRequiredItems.test(quest)) {
                return Optional.of(new QuestOffer(quest, ActionKind.DELIVER));
            }
        }
        // 3. Eligible non-repeatable TALK
        for (QuestDefinition quest : npcQuests) {
            if (!quest.repeatable()
                    && quest.objective().type() == QuestDefinition.ObjectiveType.TALK
                    && isEligible(quest, progress, relationshipPoints, currentSeason, currentDay, worldConditionsMet)) {
                return Optional.of(new QuestOffer(quest, ActionKind.TALK));
            }
        }
        // 4. Eligible non-repeatable DELIVER (ACCEPT)
        for (QuestDefinition quest : npcQuests) {
            if (!quest.repeatable()
                    && quest.objective().type() == QuestDefinition.ObjectiveType.DELIVER
                    && isEligible(quest, progress, relationshipPoints, currentSeason, currentDay, worldConditionsMet)) {
                return Optional.of(new QuestOffer(quest, ActionKind.ACCEPT));
            }
        }
        // 5. Active non-repeatable DELIVER (REMINDER)
        for (QuestDefinition quest : npcQuests) {
            if (!quest.repeatable()
                    && progress.isActive(quest.id())
                    && !isBlockedOrUnavailable(quest, progress, currentSeason, currentDay)
                    && quest.objective().type() == QuestDefinition.ObjectiveType.DELIVER) {
                return Optional.of(new QuestOffer(quest, ActionKind.REMINDER));
            }
        }
        // 6. Eligible repeatable DELIVER (DELIVER directly if player already has items, else ACCEPT)
        for (QuestDefinition quest : npcQuests) {
            if (quest.repeatable()
                    && quest.objective().type() == QuestDefinition.ObjectiveType.DELIVER
                    && isEligible(quest, progress, relationshipPoints, currentSeason, currentDay, worldConditionsMet)) {
                return Optional.of(new QuestOffer(
                        quest, hasRequiredItems.test(quest) ? ActionKind.DELIVER : ActionKind.ACCEPT));
            }
        }
        // 7. Active repeatable DELIVER (REMINDER)
        for (QuestDefinition quest : npcQuests) {
            if (quest.repeatable()
                    && progress.isActive(quest.id())
                    && !isBlockedOrUnavailable(quest, progress, currentSeason, currentDay)
                    && quest.objective().type() == QuestDefinition.ObjectiveType.DELIVER) {
                return Optional.of(new QuestOffer(quest, ActionKind.REMINDER));
            }
        }
        // 8. Eligible repeatable TALK
        for (QuestDefinition quest : npcQuests) {
            if (quest.repeatable()
                    && quest.objective().type() == QuestDefinition.ObjectiveType.TALK
                    && isEligible(quest, progress, relationshipPoints, currentSeason, currentDay, worldConditionsMet)) {
                return Optional.of(new QuestOffer(quest, ActionKind.TALK));
            }
        }
        return Optional.empty();
    }

    public static TransitionResult evaluateAction(
            QuestDefinition quest,
            QuestProgressData progress,
            int relationshipPoints,
            boolean hasRequiredItems) {
        return evaluateAction(quest, progress, relationshipPoints, hasRequiredItems, null, 0L);
    }

    public static TransitionResult evaluateAction(
            QuestDefinition quest,
            QuestProgressData progress,
            int relationshipPoints,
            boolean hasRequiredItems,
            @Nullable Season currentSeason,
            long currentDay) {
        return evaluateAction(quest, progress, relationshipPoints, hasRequiredItems, currentSeason, currentDay, q -> true);
    }

    public static TransitionResult evaluateAction(
            QuestDefinition quest,
            QuestProgressData progress,
            int relationshipPoints,
            boolean hasRequiredItems,
            @Nullable Season currentSeason,
            long currentDay,
            Predicate<QuestDefinition> worldConditionsMet) {
        if (!quest.repeatable() && progress.isCompleted(quest.id())) {
            return TransitionResult.IGNORED;
        }
        QuestDefinition.ObjectiveType type = quest.objective().type();
        if (progress.isActive(quest.id())) {
            if (isBlockedOrUnavailable(quest, progress, currentSeason, currentDay)) {
                return TransitionResult.IGNORED;
            }
            if (type == QuestDefinition.ObjectiveType.TALK) {
                return new TransitionResult(
                        TransitionResultKind.COMPLETED,
                        quest.dialogues().completeKey(),
                        false,
                        true,
                        false,
                        !quest.repeatable());
            }
            if (hasRequiredItems) {
                return new TransitionResult(
                        TransitionResultKind.COMPLETED,
                        quest.dialogues().completeKey(),
                        quest.objective().consume(),
                        true,
                        false,
                        !quest.repeatable());
            }
            return new TransitionResult(
                    TransitionResultKind.REMINDER,
                    quest.dialogues().reminderOrFallback(),
                    false,
                    false,
                    false,
                    false);
        }
        if (!isEligible(quest, progress, relationshipPoints, currentSeason, currentDay, worldConditionsMet)) {
            return TransitionResult.IGNORED;
        }
        if (type == QuestDefinition.ObjectiveType.TALK) {
            return new TransitionResult(
                    TransitionResultKind.COMPLETED,
                    quest.dialogues().completeKey(),
                    false,
                    true,
                    false,
                    !quest.repeatable());
        }
        if (quest.repeatable() && hasRequiredItems) {
            return new TransitionResult(
                    TransitionResultKind.COMPLETED,
                    quest.dialogues().completeKey(),
                    quest.objective().consume(),
                    true,
                    false,
                    false);
        }
        return new TransitionResult(
                TransitionResultKind.STARTED,
                quest.dialogues().reminderOrFallback(),
                false,
                false,
                !quest.startReward().isEmpty(),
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
