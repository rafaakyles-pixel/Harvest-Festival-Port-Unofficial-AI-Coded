package harvestfestival.npcs;

import harvestfestival.calendar.CalendarDate;
import harvestfestival.calendar.FestivalDefinition;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.IntFunction;
import java.util.function.Predicate;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

/** Extension hooks allowing quests and shops to attach to NPC chat without cyclic imports. */
public final class NpcChatHooks {
    public record QuestPrompt(
            String questId,
            String buttonLabelKey,
            String titleKey,
            String previewDialogueKey,
            boolean deliverableRequirement,
            boolean requirementMet,
            String requiredItemId,
            int ownedCount,
            int requiredCount,
            String requirementLabelKey,
            String reminderDialogueKey) {
        public static final QuestPrompt EMPTY = new QuestPrompt(
                "", "", "", "", false, true, "", 0, 0, "", "");

        public QuestPrompt(
                String questId,
                String buttonLabelKey,
                String titleKey,
                String previewDialogueKey) {
            this(questId, buttonLabelKey, titleKey, previewDialogueKey, false, true, "", 0, 0, "", "");
        }

        public QuestPrompt {
            questId = questId == null ? "" : questId;
            buttonLabelKey = buttonLabelKey == null ? "" : buttonLabelKey;
            titleKey = titleKey == null ? "" : titleKey;
            previewDialogueKey = previewDialogueKey == null ? "" : previewDialogueKey;
            requiredItemId = requiredItemId == null ? "" : requiredItemId;
            ownedCount = Math.max(0, ownedCount);
            requiredCount = Math.max(0, requiredCount);
            requirementLabelKey = requirementLabelKey == null ? "" : requirementLabelKey;
            reminderDialogueKey = reminderDialogueKey == null ? "" : reminderDialogueKey;
        }
    }

    public interface QuestHook {
        boolean isCompleted(ServerPlayer player, Identifier questId);

        Optional<QuestPrompt> selectOffer(ServerPlayer player, Identifier npcId);

        default Optional<String> tryAutoTriggerTalkQuest(ServerPlayer player, Identifier npcId) {
            return Optional.empty();
        }
    }

    public interface ShopHook {
        boolean hasShop(Identifier npcId);

        boolean isOpen(
                Identifier npcId,
                CalendarDate date,
                long timeOfDay,
                Predicate<Identifier> completedQuests,
                Optional<FestivalDefinition> activeFestival);

        default boolean canSell(Identifier npcId) {
            return false;
        }

        default boolean canSell(Identifier npcId, Optional<FestivalDefinition> activeFestival) {
            return canSell(npcId);
        }
    }

    public interface OptionHandler {
        boolean handle(ServerPlayer player, HfNpcEntity npc, String optionId);
    }

    @FunctionalInterface
    public interface ExtraOptionsProvider {
        List<NpcSelectionOption> collect(ServerPlayer player, Identifier npcId);
    }

    private static final CopyOnWriteArrayList<OptionHandler> OPTION_HANDLERS = new CopyOnWriteArrayList<>();
    private static final CopyOnWriteArrayList<ExtraOptionsProvider> EXTRA_OPTIONS_PROVIDERS = new CopyOnWriteArrayList<>();
    private static final Predicate<HfNpcEntity> DEFAULT_BUSY_HOOK = npc -> false;
    private static final Function<HfNpcEntity, Optional<String>> DEFAULT_BUSY_DIALOGUE_HOOK = npc -> Optional.empty();

    private static final QuestHook DEFAULT_QUEST_HOOK = new QuestHook() {
        @Override
        public boolean isCompleted(ServerPlayer player, Identifier questId) {
            return false;
        }

        @Override
        public Optional<QuestPrompt> selectOffer(ServerPlayer player, Identifier npcId) {
            return Optional.empty();
        }
    };

    private static final ShopHook DEFAULT_SHOP_HOOK = new ShopHook() {
        @Override
        public boolean hasShop(Identifier npcId) {
            return false;
        }

        @Override
        public boolean isOpen(
                Identifier npcId,
                CalendarDate date,
                long timeOfDay,
                Predicate<Identifier> completedQuests,
                Optional<FestivalDefinition> activeFestival) {
            return false;
        }
    };

    private static final BiFunction<Integer, Identifier, CustomPacketPayload> DEFAULT_QUEST_PAYLOAD_FACTORY =
            (entityId, questId) -> null;
    private static final IntFunction<CustomPacketPayload> DEFAULT_SHOP_PAYLOAD_FACTORY =
            entityId -> null;
    private static final BiFunction<Integer, Boolean, CustomPacketPayload> DEFAULT_SHOP_MODE_PAYLOAD_FACTORY =
            (entityId, sellMode) -> null;

    private static final AtomicReference<QuestHook> QUEST_HOOK =
            new AtomicReference<>(DEFAULT_QUEST_HOOK);
    private static final AtomicReference<ShopHook> SHOP_HOOK =
            new AtomicReference<>(DEFAULT_SHOP_HOOK);
    private static final AtomicReference<BiFunction<Integer, Identifier, CustomPacketPayload>> QUEST_PAYLOAD_FACTORY =
            new AtomicReference<>(DEFAULT_QUEST_PAYLOAD_FACTORY);
    private static final AtomicReference<IntFunction<CustomPacketPayload>> SHOP_PAYLOAD_FACTORY =
            new AtomicReference<>(DEFAULT_SHOP_PAYLOAD_FACTORY);
    private static final AtomicReference<BiFunction<Integer, Boolean, CustomPacketPayload>> SHOP_MODE_PAYLOAD_FACTORY =
            new AtomicReference<>(DEFAULT_SHOP_MODE_PAYLOAD_FACTORY);
    private static final AtomicReference<Predicate<HfNpcEntity>> BUSY_HOOK =
            new AtomicReference<>(DEFAULT_BUSY_HOOK);
    private static final AtomicReference<Function<HfNpcEntity, Optional<String>>> BUSY_DIALOGUE_HOOK =
            new AtomicReference<>(DEFAULT_BUSY_DIALOGUE_HOOK);

    private NpcChatHooks() {}

    public static void registerQuestHook(QuestHook hook) {
        QUEST_HOOK.set(Objects.requireNonNull(hook, "hook"));
    }

    public static boolean isQuestCompleted(ServerPlayer player, Identifier questId) {
        return QUEST_HOOK.get().isCompleted(player, questId);
    }

    public static Optional<QuestPrompt> selectQuestOffer(ServerPlayer player, Identifier npcId) {
        return QUEST_HOOK.get().selectOffer(player, npcId);
    }

    public static Optional<String> tryAutoTriggerTalkQuest(ServerPlayer player, Identifier npcId) {
        return QUEST_HOOK.get().tryAutoTriggerTalkQuest(player, npcId);
    }

    public static void registerShopHook(ShopHook hook) {
        SHOP_HOOK.set(Objects.requireNonNull(hook, "hook"));
    }

    public static boolean hasShop(Identifier npcId) {
        return SHOP_HOOK.get().hasShop(npcId);
    }

    public static boolean isShopOpen(
            Identifier npcId,
            CalendarDate date,
            long timeOfDay,
            Predicate<Identifier> completedQuests,
            Optional<FestivalDefinition> activeFestival) {
        return SHOP_HOOK.get().isOpen(npcId, date, timeOfDay, completedQuests, activeFestival);
    }

    public static boolean canSellToShop(Identifier npcId) {
        return SHOP_HOOK.get().canSell(npcId);
    }

    public static boolean canSellToShop(Identifier npcId, Optional<FestivalDefinition> activeFestival) {
        return SHOP_HOOK.get().canSell(npcId, activeFestival);
    }

    public static void setQuestActionPayloadFactory(
            BiFunction<Integer, Identifier, CustomPacketPayload> factory) {
        QUEST_PAYLOAD_FACTORY.set(Objects.requireNonNull(factory, "factory"));
    }

    public static Optional<CustomPacketPayload> createQuestActionPayload(int entityId, Identifier questId) {
        return Optional.ofNullable(QUEST_PAYLOAD_FACTORY.get().apply(entityId, questId));
    }

    public static void setOpenShopPayloadFactory(IntFunction<CustomPacketPayload> factory) {
        SHOP_PAYLOAD_FACTORY.set(Objects.requireNonNull(factory, "factory"));
    }

    public static void setOpenShopModePayloadFactory(BiFunction<Integer, Boolean, CustomPacketPayload> factory) {
        SHOP_MODE_PAYLOAD_FACTORY.set(Objects.requireNonNull(factory, "factory"));
    }

    public static Optional<CustomPacketPayload> createOpenShopPayload(int entityId) {
        return createOpenShopPayload(entityId, false);
    }

    public static Optional<CustomPacketPayload> createOpenShopPayload(int entityId, boolean sellMode) {
        CustomPacketPayload payload = SHOP_MODE_PAYLOAD_FACTORY.get().apply(entityId, sellMode);
        if (payload != null) {
            return Optional.of(payload);
        }
        if (!sellMode) {
            return Optional.ofNullable(SHOP_PAYLOAD_FACTORY.get().apply(entityId));
        }
        return Optional.empty();
    }

    public static void registerOptionHandler(OptionHandler handler) {
        OPTION_HANDLERS.addIfAbsent(Objects.requireNonNull(handler, "handler"));
    }

    public static boolean handleCustomOption(ServerPlayer player, HfNpcEntity npc, String optionId) {
        for (OptionHandler handler : OPTION_HANDLERS) {
            if (handler.handle(player, npc, optionId)) {
                return true;
            }
        }
        return false;
    }

    public static void registerExtraOptionsProvider(ExtraOptionsProvider provider) {
        EXTRA_OPTIONS_PROVIDERS.addIfAbsent(Objects.requireNonNull(provider, "provider"));
    }

    public static List<NpcSelectionOption> collectExtraOptions(ServerPlayer player, Identifier npcId) {
        if (player == null || npcId == null || EXTRA_OPTIONS_PROVIDERS.isEmpty()) {
            return List.of();
        }
        List<NpcSelectionOption> result = new ArrayList<>();
        for (ExtraOptionsProvider provider : EXTRA_OPTIONS_PROVIDERS) {
            List<NpcSelectionOption> collected = provider.collect(player, npcId);
            if (collected != null && !collected.isEmpty()) {
                result.addAll(collected);
            }
        }
        return result.isEmpty() ? List.of() : List.copyOf(result);
    }

    public static void registerBusyHook(Predicate<HfNpcEntity> hook) {
        BUSY_HOOK.set(Objects.requireNonNull(hook, "hook"));
    }

    public static boolean isBusy(HfNpcEntity npc) {
        return npc != null && BUSY_HOOK.get().test(npc);
    }

    public static void registerBusyDialogueHook(Function<HfNpcEntity, Optional<String>> hook) {
        BUSY_DIALOGUE_HOOK.set(Objects.requireNonNull(hook, "hook"));
    }

    public static Optional<String> getBusyDialogueKey(HfNpcEntity npc) {
        return npc == null ? Optional.empty() : BUSY_DIALOGUE_HOOK.get().apply(npc);
    }

    public static void reset() {
        QUEST_HOOK.set(DEFAULT_QUEST_HOOK);
        SHOP_HOOK.set(DEFAULT_SHOP_HOOK);
        QUEST_PAYLOAD_FACTORY.set(DEFAULT_QUEST_PAYLOAD_FACTORY);
        SHOP_PAYLOAD_FACTORY.set(DEFAULT_SHOP_PAYLOAD_FACTORY);
        SHOP_MODE_PAYLOAD_FACTORY.set(DEFAULT_SHOP_MODE_PAYLOAD_FACTORY);
        OPTION_HANDLERS.clear();
        EXTRA_OPTIONS_PROVIDERS.clear();
        BUSY_HOOK.set(DEFAULT_BUSY_HOOK);
        BUSY_DIALOGUE_HOOK.set(DEFAULT_BUSY_DIALOGUE_HOOK);
    }
}
