package harvestfestival.quests;

import com.mojang.logging.LogUtils;
import harvestfestival.calendar.Season;
import harvestfestival.calendar.SeasonService;
import harvestfestival.calendar.WorldCalendar;
import harvestfestival.core.EventTrigger;
import harvestfestival.economy.EconomyService;
import harvestfestival.npcs.HfNpcEntity;
import harvestfestival.npcs.NpcRegistry;
import harvestfestival.player.PlayerRelationships;
import harvestfestival.player.PlayerTracking;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

/** Server-side validation and execution of quest offers, item turn-ins, and reward delivery. */
public final class QuestActions {
    private static final Logger LOGGER = LogUtils.getLogger();
    public static final double MAX_INTERACT_DISTANCE_SQR = 64.0D;
    private static volatile Function<Identifier, ItemStack> blueprintStackFactory;

    private QuestActions() {}

    public static void setBlueprintStackFactory(@Nullable Function<Identifier, ItemStack> factory) {
        blueprintStackFactory = factory;
    }

    public static Optional<QuestEngine.QuestOffer> selectOfferForPlayer(ServerPlayer player, Identifier npcId) {
        List<QuestDefinition> quests = QuestRegistry.INSTANCE.forNpc(npcId);
        if (quests.isEmpty()) {
            return Optional.empty();
        }
        QuestProgressData progress = PlayerQuests.get(player);
        int relationshipPoints = PlayerRelationships.getPoints(player, npcId);
        var server = player.level().getServer();
        Season currentSeason = server != null ? SeasonService.get().getSeason(server) : null;
        long currentDay = server != null ? WorldCalendar.get(server).elapsedDays() : 0L;
        return QuestEngine.selectOffer(
                quests,
                progress,
                relationshipPoints,
                quest -> hasRequiredItems(player, quest),
                currentSeason,
                currentDay,
                quest -> checkWorldConditions(player, quest));
    }

    public static boolean checkWorldConditions(ServerPlayer player, QuestDefinition quest) {
        QuestWorldBridge world = DailyQuestService.bridge();
        if (!quest.requiresBuildings().isEmpty()) {
            var refOpt = world.resolveTown(player.level(), player.blockPosition());
            if (refOpt.isEmpty()) {
                return false;
            }
            var ref = refOpt.get();
            if (!world.townHasAllBuiltBuildings(ref.level(), ref.townId(), quest.requiresBuildings())) {
                return false;
            }
        }
        var shippedReqOpt = quest.minSeasonalCropsShipped();
        if (shippedReqOpt.isPresent()) {
            var req = shippedReqOpt.get();
            long total = 0L;
            for (Identifier cropItemId : world.shippableCropsForSeason(req.season())) {
                total += PlayerTracking.getShippedCount(player, cropItemId);
            }
            if (total < req.count()) {
                return false;
            }
        }
        return true;
    }

    public static Optional<String> tryAutoTriggerTalkQuest(ServerPlayer player, Identifier npcId) {
        if (player == null || player.isSpectator() || npcId == null) {
            return Optional.empty();
        }
        Optional<QuestEngine.QuestOffer> offerOpt = selectOfferForPlayer(player, npcId);
        if (offerOpt.isEmpty()) {
            return Optional.empty();
        }
        QuestDefinition quest = offerOpt.get().quest();
        if (!quest.autoTrigger() || quest.objective().type() != QuestDefinition.ObjectiveType.TALK) {
            return Optional.empty();
        }
        QuestProgressData progress = PlayerQuests.get(player);
        int relationshipPoints = PlayerRelationships.getPoints(player, npcId);
        var server = player.level().getServer();
        Season currentSeason = server != null ? SeasonService.get().getSeason(server) : null;
        long currentDay = server != null ? WorldCalendar.get(server).elapsedDays() : 0L;
        QuestEngine.TransitionResult result = QuestEngine.evaluateAction(
                quest, progress, relationshipPoints, true, currentSeason, currentDay,
                q -> checkWorldConditions(player, q));
        if (result.kind() != QuestEngine.TransitionResultKind.COMPLETED) {
            return Optional.empty();
        }
        if (result.markCompleted()) {
            PlayerQuests.complete(player, quest.id());
            revokeBlockedActiveQuests(player, quest.id());
        } else {
            PlayerQuests.revoke(player, quest.id());
        }
        if (result.shouldGrantRewards()) {
            grantReward(player, quest, quest.reward());
        }
        return Optional.of(result.dialogueKey());
    }

    public static void handle(ServerPlayer player, int entityId, Identifier questId) {
        if (player.isSpectator()) {
            return;
        }
        Entity target = player.level().getEntity(entityId);
        if (!(target instanceof HfNpcEntity npc) || !npc.isAlive()) {
            return;
        }
        if (player.distanceToSqr(npc) > MAX_INTERACT_DISTANCE_SQR) {
            return;
        }
        Identifier npcId = npc.getNpcId();
        var npcDefOpt = NpcRegistry.INSTANCE.get(npcId);
        if (npcDefOpt.isEmpty()) {
            return;
        }
        var questOpt = QuestRegistry.INSTANCE.get(questId);
        if (questOpt.isEmpty()) {
            return;
        }
        QuestDefinition quest = questOpt.get();
        if (!quest.npcId().equals(npcId)) {
            return;
        }

        QuestProgressData progress = PlayerQuests.get(player);
        int relationshipPoints = PlayerRelationships.getPoints(player, npcId);
        boolean hasItems = hasRequiredItems(player, quest);
        var server = player.level().getServer();
        Season currentSeason = server != null ? SeasonService.get().getSeason(server) : null;
        long currentDay = server != null ? WorldCalendar.get(server).elapsedDays() : 0L;
        QuestEngine.TransitionResult result = QuestEngine.evaluateAction(
                quest, progress, relationshipPoints, hasItems, currentSeason, currentDay,
                q -> checkWorldConditions(player, q));
        if (result.kind() == QuestEngine.TransitionResultKind.IGNORED) {
            return;
        }

        String dialogueKey = result.dialogueKey();
        if (result.kind() == QuestEngine.TransitionResultKind.STARTED) {
            PlayerQuests.start(player, questId);
            if (result.shouldGrantStartRewards()) {
                grantReward(player, quest, quest.startReward());
            }
        } else if (result.kind() == QuestEngine.TransitionResultKind.COMPLETED) {
            if (result.shouldConsumeItems()) {
                QuestDefinition.ItemMatcher matcher = quest.objective().item().orElse(null);
                if (matcher == null || !consumeItems(player, matcher, quest.objective().count())) {
                    dialogueKey = quest.dialogues().reminderOrFallback();
                    npc.sendChatWithContext(player, npcDefOpt.get(), npcId, dialogueKey);
                    return;
                }
            }
            if (result.markCompleted()) {
                PlayerQuests.complete(player, questId);
                revokeBlockedActiveQuests(player, questId);
            } else if (quest.tradeLimit().isPresent()) {
                PlayerQuests.recordTradeUse(player, questId, quest.tradeLimit().get(), currentDay);
            } else {
                PlayerQuests.revoke(player, questId);
            }
            if (result.shouldGrantRewards()) {
                grantReward(player, quest, quest.reward());
            }
        }

        npc.sendChatWithContext(player, npcDefOpt.get(), npcId, dialogueKey);
    }

    static boolean hasRequiredItems(ServerPlayer player, QuestDefinition quest) {
        if (quest.objective().type() != QuestDefinition.ObjectiveType.DELIVER) {
            return true;
        }
        return countRequiredItems(player, quest) >= quest.objective().count();
    }

    public static int countRequiredItems(ServerPlayer player, QuestDefinition quest) {
        if (quest.objective().type() != QuestDefinition.ObjectiveType.DELIVER) {
            return 0;
        }
        QuestDefinition.ItemMatcher matcher = quest.objective().item().orElse(null);
        if (matcher == null) {
            return 0;
        }
        return QuestEngine.countMatching(collectInventoryStacks(player.getInventory()), matcher::matches);
    }

    public static int revokeBlockedActiveQuests(ServerPlayer player, Identifier completedQuestId) {
        if (player == null || completedQuestId == null) {
            return 0;
        }
        QuestProgressData progress = PlayerQuests.get(player);
        int revoked = 0;
        for (Identifier activeId : List.copyOf(progress.active())) {
            Optional<QuestDefinition> defOpt = QuestRegistry.INSTANCE.get(activeId);
            if (defOpt.isPresent() && defOpt.get().requiresNotQuests().contains(completedQuestId)) {
                if (PlayerQuests.revoke(player, activeId)) {
                    revoked++;
                }
            }
        }
        return revoked;
    }

    public static Optional<Identifier> resolveRequirementIconItem(ServerPlayer player, QuestDefinition quest) {
        if (player == null) {
            return resolveRequirementIconItem(quest);
        }
        Inventory inventory = player.getInventory();
        int selectedSlot = inventory.getSelectedSlot();
        ItemStack mainHand = (selectedSlot >= 0 && selectedSlot < Inventory.INVENTORY_SIZE)
                ? inventory.getItem(selectedSlot)
                : ItemStack.EMPTY;
        ItemStack offhand = inventory.getItem(Inventory.SLOT_OFFHAND);
        return resolveRequirementIconItem(quest, mainHand, offhand, collectInventoryStacks(inventory));
    }

    public static Optional<Identifier> resolveRequirementIconItem(QuestDefinition quest) {
        return resolveRequirementIconItem(quest, ItemStack.EMPTY, ItemStack.EMPTY, List.of());
    }

    public static Optional<Identifier> resolveRequirementIconItem(
            QuestDefinition quest,
            ItemStack mainHand,
            ItemStack offhand,
            List<ItemStack> inventoryStacks) {
        if (quest.objective().type() != QuestDefinition.ObjectiveType.DELIVER) {
            return Optional.empty();
        }
        QuestDefinition.ItemMatcher matcher = quest.objective().item().orElse(null);
        if (matcher == null) {
            return Optional.empty();
        }
        if (matcher.item().isPresent()) {
            return matcher.item();
        }
        if (matcher.tag().isPresent()) {
            if (mainHand != null && !mainHand.isEmpty() && matcher.matches(mainHand)) {
                Identifier key = BuiltInRegistries.ITEM.getKey(mainHand.getItem());
                if (key != null && !Items.AIR.equals(mainHand.getItem())) {
                    return Optional.of(key);
                }
            }
            if (offhand != null && !offhand.isEmpty() && matcher.matches(offhand)) {
                Identifier key = BuiltInRegistries.ITEM.getKey(offhand.getItem());
                if (key != null && !Items.AIR.equals(offhand.getItem())) {
                    return Optional.of(key);
                }
            }
            if (inventoryStacks != null) {
                for (ItemStack stack : inventoryStacks) {
                    if (stack != null && !stack.isEmpty() && matcher.matches(stack)) {
                        Identifier key = BuiltInRegistries.ITEM.getKey(stack.getItem());
                        if (key != null && !Items.AIR.equals(stack.getItem())) {
                            return Optional.of(key);
                        }
                    }
                }
            }
            for (var holder : BuiltInRegistries.ITEM.getTagOrEmpty(matcher.tag().get())) {
                Identifier key = BuiltInRegistries.ITEM.getKey(holder.value());
                if (key != null && !Items.AIR.equals(holder.value())) {
                    return Optional.of(key);
                }
            }
        }
        return Optional.empty();
    }

    public static String resolveRequirementLabelKey(QuestDefinition quest, int ownedCount) {
        if (ownedCount > 0 || quest.objective().type() != QuestDefinition.ObjectiveType.DELIVER) {
            return "";
        }
        return quest.objective().item()
                .flatMap(QuestDefinition.ItemMatcher::tag)
                .map(tag -> "tag.item." + tag.location().getNamespace() + "." + tag.location().getPath().replace('/', '.'))
                .orElse("");
    }

    static boolean consumeItems(ServerPlayer player, QuestDefinition.ItemMatcher matcher, int requiredCount) {
        if (requiredCount <= 0) {
            return true;
        }
        Inventory inventory = player.getInventory();
        if (QuestEngine.countMatching(collectInventoryStacks(inventory), matcher::matches) < requiredCount) {
            return false;
        }
        int remaining = requiredCount;
        int selectedSlot = inventory.getSelectedSlot();
        if (selectedSlot >= 0 && selectedSlot < Inventory.INVENTORY_SIZE && remaining > 0) {
            ItemStack selected = inventory.getItem(selectedSlot);
            if (!selected.isEmpty() && matcher.matches(selected)) {
                int take = Math.min(remaining, selected.getCount());
                inventory.removeItem(selectedSlot, take);
                remaining -= take;
            }
        }
        if (remaining > 0) {
            ItemStack offhand = inventory.getItem(Inventory.SLOT_OFFHAND);
            if (!offhand.isEmpty() && matcher.matches(offhand)) {
                int take = Math.min(remaining, offhand.getCount());
                inventory.removeItem(Inventory.SLOT_OFFHAND, take);
                remaining -= take;
            }
        }
        for (int slot = 0; slot < Inventory.INVENTORY_SIZE && remaining > 0; slot++) {
            if (slot == selectedSlot) {
                continue;
            }
            ItemStack stack = inventory.getItem(slot);
            if (!stack.isEmpty() && matcher.matches(stack)) {
                int take = Math.min(remaining, stack.getCount());
                inventory.removeItem(slot, take);
                remaining -= take;
            }
        }
        inventory.setChanged();
        player.inventoryMenu.broadcastChanges();
        return remaining == 0;
    }

    private static List<ItemStack> collectInventoryStacks(Inventory inventory) {
        List<ItemStack> stacks = new ArrayList<>(Inventory.INVENTORY_SIZE + 1);
        for (int slot = 0; slot < Inventory.INVENTORY_SIZE; slot++) {
            stacks.add(inventory.getItem(slot));
        }
        stacks.add(inventory.getItem(Inventory.SLOT_OFFHAND));
        return stacks;
    }

    public static List<QuestDefinition.ItemReward> resolveRewardItems(
            QuestDefinition.Reward reward, @Nullable Season season) {
        return resolveRewardItems(reward, season, null);
    }

    public static List<QuestDefinition.ItemReward> resolveRewardItems(
            QuestDefinition.Reward reward, @Nullable Season season, @Nullable RandomSource random) {
        if (reward == null) {
            return List.of();
        }
        if (random != null && reward.rareItem().isPresent()) {
            QuestDefinition.RareItemReward rare = reward.rareItem().get();
            if (random.nextInt(rare.chanceDenominator()) == 0) {
                List<QuestDefinition.ItemReward> combined = new ArrayList<>(reward.items().size() + 1);
                combined.addAll(reward.items());
                combined.add(new QuestDefinition.ItemReward(rare.item(), rare.count()));
                return List.copyOf(combined);
            }
        }
        List<QuestDefinition.ItemReward> seasonal = season != null
                ? reward.seasonalItems().getOrDefault(season, List.of())
                : List.of();
        if (seasonal.isEmpty()) {
            return reward.items();
        }
        List<QuestDefinition.ItemReward> combined = new ArrayList<>(reward.items().size() + seasonal.size());
        combined.addAll(reward.items());
        combined.addAll(seasonal);
        return List.copyOf(combined);
    }

    public static ItemStack buildRewardStack(QuestDefinition.ItemReward itemReward) {
        if (itemReward.buildingId().isPresent()) {
            Function<Identifier, ItemStack> factory = blueprintStackFactory;
            if (factory != null) {
                ItemStack stack = factory.apply(itemReward.buildingId().get());
                if (stack != null && !stack.isEmpty()) {
                    return stack;
                }
            } else {
                LOGGER.warn("No blueprint stack factory configured for building reward {}", itemReward.buildingId().get());
            }
        }
        Item item = BuiltInRegistries.ITEM.getOptional(itemReward.item()).orElse(Items.AIR);
        return item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item, 1);
    }

    public static void dispatchRewardAdvancement(
            QuestDefinition.@Nullable Reward reward, @Nullable Consumer<String> eventSink) {
        if (reward != null && eventSink != null) {
            reward.advancementEvent().ifPresent(eventSink);
        }
    }

    private static void grantReward(ServerPlayer player, QuestDefinition quest, QuestDefinition.Reward reward) {
        if (reward.gold() > 0L) {
            EconomyService.get().addGold(player, reward.gold());
        }
        if (reward.relationship() > 0) {
            PlayerRelationships.addPoints(player, quest.npcId(), reward.relationship());
        }
        var server = player.level().getServer();
        Season season = server != null ? SeasonService.get().getSeason(server) : null;
        for (QuestDefinition.ItemReward itemReward : resolveRewardItems(reward, season, player.getRandom())) {
            ItemStack prototype = buildRewardStack(itemReward);
            if (prototype.isEmpty()) {
                LOGGER.warn("Skipping unknown item reward {} for quest {}", itemReward.item(), quest.id());
                continue;
            }
            deliverStack(player, prototype, itemReward.count());
        }
        if (!reward.notes().isEmpty()) {
            PlayerTracking.learnNotes(player, reward.notes());
        }
        dispatchRewardAdvancement(reward, eventName -> EventTrigger.trigger(player, eventName));
    }

    public static boolean grantNoteRewards(IAttachmentHolder holder, QuestDefinition quest) {
        List<Identifier> notes = quest.reward().notes();
        return !notes.isEmpty() && PlayerTracking.learnNotesOn(holder, notes);
    }

    public static boolean grantStartNoteRewards(IAttachmentHolder holder, QuestDefinition quest) {
        List<Identifier> notes = quest.startReward().notes();
        return !notes.isEmpty() && PlayerTracking.learnNotesOn(holder, notes);
    }

    static void deliverStack(ServerPlayer player, ItemStack prototype, int totalCount) {
        int maxStackSize = Math.max(1, prototype.getMaxStackSize());
        int remaining = totalCount;
        while (remaining > 0) {
            int batchSize = Math.min(remaining, maxStackSize);
            ItemStack batch = prototype.copyWithCount(batchSize);
            if (!player.addItem(batch) && !batch.isEmpty()) {
                player.drop(batch, false);
            }
            remaining -= batchSize;
        }
    }
}
