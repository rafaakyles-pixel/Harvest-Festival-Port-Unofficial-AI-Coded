package harvestfestival.npcs;

import harvestfestival.npcs.NpcSelectionOption.ActionKind;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Pure server-side decision model for NPC interaction flow (daily dialogue, welcome greeting, or head shake). */
public final class NpcInteractionFlow {
    public static final String SHOP_OPTIONS_PROMPT_KEY = "harvestfestival.shop.general.options";
    public static final String SHOP_OPTION_BUY_KEY = "harvestfestival.shop.general.options.shop";
    public static final String SHOP_OPTION_SELL_KEY = "harvestfestival.shop.general.options.sell";
    public static final String SHOP_OPTION_CHAT_KEY = "harvestfestival.shop.general.options.chat";
    public static final String WELCOME_PROMPT_KEY = "harvestfestival.npc.menu.welcome";

    public enum Outcome {
        DIALOGUE,
        WELCOME_DIALOGUE,
        HEAD_SHAKE
    }

    public record Context(
            boolean hasRemainingDialogue,
            boolean shopOpen,
            boolean shopCanSell,
            boolean hasShopFestivalClosed,
            boolean hasQuest,
            String questButtonLabelKey,
            String questTitleKey,
            boolean questHasRequirement,
            boolean questRequirementMet,
            String questRequiredItemId,
            int questOwnedCount,
            int questRequiredCount,
            String questRequirementLabelKey,
            boolean hasQuestReminder,
            boolean hasEligibleGift,
            boolean hasInfo,
            String infoButtonLabelKey,
            List<NpcSelectionOption> extraOptions
    ) {
        public Context(
                boolean hasRemainingDialogue,
                boolean shopOpen,
                boolean shopCanSell,
                boolean hasShopFestivalClosed,
                boolean hasQuest,
                String questButtonLabelKey,
                String questTitleKey,
                boolean questHasRequirement,
                boolean questRequirementMet,
                String questRequiredItemId,
                int questOwnedCount,
                int questRequiredCount,
                String questRequirementLabelKey,
                boolean hasQuestReminder,
                boolean hasEligibleGift,
                boolean hasInfo,
                String infoButtonLabelKey) {
            this(
                    hasRemainingDialogue,
                    shopOpen,
                    shopCanSell,
                    hasShopFestivalClosed,
                    hasQuest,
                    questButtonLabelKey,
                    questTitleKey,
                    questHasRequirement,
                    questRequirementMet,
                    questRequiredItemId,
                    questOwnedCount,
                    questRequiredCount,
                    questRequirementLabelKey,
                    hasQuestReminder,
                    hasEligibleGift,
                    hasInfo,
                    infoButtonLabelKey,
                    List.of());
        }

        public Context(
                boolean hasRemainingDialogue,
                boolean shopOpen,
                boolean hasShopFestivalClosed,
                boolean hasQuest,
                String questButtonLabelKey,
                String questTitleKey,
                boolean hasEligibleGift,
                boolean hasInfo,
                String infoButtonLabelKey) {
            this(
                    hasRemainingDialogue,
                    shopOpen,
                    false,
                    hasShopFestivalClosed,
                    hasQuest,
                    questButtonLabelKey,
                    questTitleKey,
                    false,
                    true,
                    "",
                    0,
                    0,
                    "",
                    false,
                    hasEligibleGift,
                    hasInfo,
                    infoButtonLabelKey);
        }

        public Context(
                boolean hasRemainingDialogue,
                boolean shopOpen,
                boolean hasShopFestivalClosed,
                boolean hasQuest,
                String questButtonLabelKey,
                String questTitleKey,
                boolean questHasRequirement,
                boolean questRequirementMet,
                String questRequiredItemId,
                int questOwnedCount,
                int questRequiredCount,
                String questRequirementLabelKey,
                boolean hasQuestReminder,
                boolean hasEligibleGift,
                boolean hasInfo,
                String infoButtonLabelKey) {
            this(
                    hasRemainingDialogue,
                    shopOpen,
                    false,
                    hasShopFestivalClosed,
                    hasQuest,
                    questButtonLabelKey,
                    questTitleKey,
                    questHasRequirement,
                    questRequirementMet,
                    questRequiredItemId,
                    questOwnedCount,
                    questRequiredCount,
                    questRequirementLabelKey,
                    hasQuestReminder,
                    hasEligibleGift,
                    hasInfo,
                    infoButtonLabelKey);
        }

        public Context {
            questButtonLabelKey = questButtonLabelKey == null ? "" : questButtonLabelKey;
            questTitleKey = questTitleKey == null ? "" : questTitleKey;
            questRequiredItemId = questRequiredItemId == null ? "" : questRequiredItemId;
            questOwnedCount = Math.max(0, questOwnedCount);
            questRequiredCount = Math.max(0, questRequiredCount);
            questRequirementLabelKey = questRequirementLabelKey == null ? "" : questRequirementLabelKey;
            infoButtonLabelKey = infoButtonLabelKey == null ? "" : infoButtonLabelKey;
            extraOptions = extraOptions == null ? List.of() : List.copyOf(extraOptions);
        }

        public boolean hasAnyAction() {
            return shopOpen
                    || hasShopFestivalClosed
                    || (hasQuest && !questButtonLabelKey.isEmpty())
                    || hasQuestReminder
                    || !extraOptions.isEmpty()
                    || hasEligibleGift
                    || (hasInfo && !infoButtonLabelKey.isEmpty());
        }
    }

    public record Decision(Outcome outcome, String promptKey, List<NpcSelectionOption> options) {
        public Decision {
            promptKey = promptKey == null ? "" : promptKey;
            options = options == null ? List.of() : List.copyOf(options);
        }
    }

    private NpcInteractionFlow() {}

    public static boolean isEligibleGift(
            boolean holdingItem,
            boolean holdingBlueFeather,
            boolean isGoddess,
            boolean alreadyGiftedToday,
            boolean blacklisted) {
        if (!holdingItem) {
            return false;
        }
        if (holdingBlueFeather) {
            return true;
        }
        return !isGoddess && !alreadyGiftedToday && !blacklisted;
    }

    public static List<NpcSelectionOption> buildActionOptions(Context ctx) {
        Objects.requireNonNull(ctx, "ctx");
        List<NpcSelectionOption> options = new ArrayList<>();
        if (ctx.shopOpen()) {
            options.add(new NpcSelectionOption(
                    NpcSelectionOption.ID_OPEN_SHOP,
                    ActionKind.OPEN_SHOP,
                    SHOP_OPTION_BUY_KEY,
                    ""));
            if (ctx.shopCanSell()) {
                options.add(new NpcSelectionOption(
                        NpcSelectionOption.ID_OPEN_SHOP_SELL,
                        ActionKind.OPEN_SHOP_SELL,
                        SHOP_OPTION_SELL_KEY,
                        ""));
            }
        } else if (ctx.hasShopFestivalClosed()) {
            options.add(new NpcSelectionOption(
                    NpcSelectionOption.ID_SHOP_CLOSED,
                    ActionKind.SHOP_CLOSED,
                    "harvestfestival.npc.tooltip.shop",
                    ""));
        }
        if (ctx.hasQuest() && !ctx.questButtonLabelKey().isEmpty()) {
            if (ctx.questHasRequirement()) {
                options.add(new NpcSelectionOption(
                        NpcSelectionOption.ID_QUEST,
                        ActionKind.QUEST,
                        ctx.questButtonLabelKey(),
                        ctx.questTitleKey(),
                        ctx.questRequirementMet(),
                        ctx.questRequiredItemId(),
                        ctx.questOwnedCount(),
                        ctx.questRequiredCount(),
                        ctx.questRequirementLabelKey()));
            } else {
                options.add(new NpcSelectionOption(
                        NpcSelectionOption.ID_QUEST,
                        ActionKind.QUEST,
                        ctx.questButtonLabelKey(),
                        ctx.questTitleKey()));
            }
        }
        if (ctx.hasQuestReminder()) {
            options.add(new NpcSelectionOption(
                    NpcSelectionOption.ID_QUEST_REMINDER,
                    ActionKind.QUEST_REMINDER,
                    "harvestfestival.npc.tooltip.quest.reminder",
                    ctx.questTitleKey()));
        }
        if (!ctx.extraOptions().isEmpty()) {
            options.addAll(ctx.extraOptions());
        }
        if (ctx.hasEligibleGift()) {
            options.add(new NpcSelectionOption(
                    NpcSelectionOption.ID_GIFT,
                    ActionKind.GIFT,
                    "harvestfestival.npc.tooltip.gift",
                    ""));
        }
        if (ctx.hasInfo() && !ctx.infoButtonLabelKey().isEmpty()) {
            options.add(new NpcSelectionOption(
                    NpcSelectionOption.ID_INFO,
                    ActionKind.INFO,
                    ctx.infoButtonLabelKey(),
                    ""));
        }
        return List.copyOf(options);
    }

    public static Decision decide(Context ctx) {
        Objects.requireNonNull(ctx, "ctx");
        if (ctx.hasRemainingDialogue()) {
            return new Decision(Outcome.DIALOGUE, "", buildActionOptions(ctx));
        }
        if (ctx.hasAnyAction()) {
            String promptKey = ctx.shopOpen() ? SHOP_OPTIONS_PROMPT_KEY : WELCOME_PROMPT_KEY;
            return new Decision(Outcome.WELCOME_DIALOGUE, promptKey, buildActionOptions(ctx));
        }
        return new Decision(Outcome.HEAD_SHAKE, "", List.of());
    }
}
