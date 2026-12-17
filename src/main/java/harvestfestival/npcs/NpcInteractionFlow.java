package harvestfestival.npcs;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Pure server-side decision model for NPC interaction flow (dialogue, selection menu, or head shake). */
public final class NpcInteractionFlow {
    public static final String SHOP_OPTIONS_PROMPT_KEY = "harvestfestival.shop.general.options";
    public static final String SHOP_OPTION_BUY_KEY = "harvestfestival.shop.general.options.shop";
    public static final String SHOP_OPTION_CHAT_KEY = "harvestfestival.shop.general.options.chat";
    public static final String WELCOME_PROMPT_KEY = "harvestfestival.npc.menu.welcome";

    public enum Outcome {
        DIALOGUE,
        SELECTION_MENU,
        HEAD_SHAKE
    }

    public record Context(
            boolean hasRemainingDialogue,
            boolean shopOpen,
            boolean hasShopFestivalClosed,
            boolean hasQuest,
            String questButtonLabelKey,
            String questTitleKey,
            boolean hasEligibleGift,
            boolean hasInfo,
            String infoButtonLabelKey
    ) {
        public Context {
            questButtonLabelKey = questButtonLabelKey == null ? "" : questButtonLabelKey;
            questTitleKey = questTitleKey == null ? "" : questTitleKey;
            infoButtonLabelKey = infoButtonLabelKey == null ? "" : infoButtonLabelKey;
        }

        public boolean hasAnyAction() {
            return shopOpen
                    || hasShopFestivalClosed
                    || (hasQuest && !questButtonLabelKey.isEmpty())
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

    public static Decision decide(Context ctx) {
        Objects.requireNonNull(ctx, "ctx");
        if (ctx.shopOpen()) {
            List<NpcSelectionOption> options = new ArrayList<>();
            options.add(new NpcSelectionOption(
                    NpcSelectionOption.ID_OPEN_SHOP,
                    NpcSelectionOption.ActionKind.OPEN_SHOP,
                    SHOP_OPTION_BUY_KEY,
                    ""));
            if (ctx.hasRemainingDialogue()) {
                options.add(new NpcSelectionOption(
                        NpcSelectionOption.ID_CHAT,
                        NpcSelectionOption.ActionKind.CHAT,
                        SHOP_OPTION_CHAT_KEY,
                        ""));
            }
            appendSecondaryActions(ctx, options);
            return new Decision(Outcome.SELECTION_MENU, SHOP_OPTIONS_PROMPT_KEY, List.copyOf(options));
        }

        if (ctx.hasRemainingDialogue()) {
            return new Decision(Outcome.DIALOGUE, "", List.of());
        }

        if (ctx.hasAnyAction()) {
            List<NpcSelectionOption> options = new ArrayList<>();
            if (ctx.hasShopFestivalClosed()) {
                options.add(new NpcSelectionOption(
                        NpcSelectionOption.ID_SHOP_CLOSED,
                        NpcSelectionOption.ActionKind.SHOP_CLOSED,
                        "harvestfestival.npc.tooltip.shop",
                        ""));
            }
            appendSecondaryActions(ctx, options);
            return new Decision(Outcome.SELECTION_MENU, WELCOME_PROMPT_KEY, List.copyOf(options));
        }

        return new Decision(Outcome.HEAD_SHAKE, "", List.of());
    }

    private static void appendSecondaryActions(Context ctx, List<NpcSelectionOption> options) {
        if (ctx.hasQuest() && !ctx.questButtonLabelKey().isEmpty()) {
            options.add(new NpcSelectionOption(
                    NpcSelectionOption.ID_QUEST,
                    NpcSelectionOption.ActionKind.QUEST,
                    ctx.questButtonLabelKey(),
                    ctx.questTitleKey()));
        }
        if (ctx.hasEligibleGift()) {
            options.add(new NpcSelectionOption(
                    NpcSelectionOption.ID_GIFT,
                    NpcSelectionOption.ActionKind.GIFT,
                    "harvestfestival.npc.tooltip.gift",
                    ""));
        }
        if (ctx.hasInfo() && !ctx.infoButtonLabelKey().isEmpty()) {
            options.add(new NpcSelectionOption(
                    NpcSelectionOption.ID_INFO,
                    NpcSelectionOption.ActionKind.INFO,
                    ctx.infoButtonLabelKey(),
                    ""));
        }
    }
}
