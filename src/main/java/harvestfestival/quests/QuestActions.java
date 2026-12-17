package harvestfestival.quests;

import com.mojang.logging.LogUtils;
import harvestfestival.economy.EconomyService;
import harvestfestival.npcs.HfNpcEntity;
import harvestfestival.npcs.NpcDefinition;
import harvestfestival.npcs.NpcRegistry;
import harvestfestival.player.PlayerRelationships;
import harvestfestival.player.PlayerTracking;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import org.slf4j.Logger;

/** Server-side validation and execution of quest offers, item turn-ins, and reward delivery. */
public final class QuestActions {
    private static final Logger LOGGER = LogUtils.getLogger();
    public static final double MAX_INTERACT_DISTANCE_SQR = 64.0D;

    private QuestActions() {}

    public static Optional<QuestEngine.QuestOffer> selectOfferForPlayer(ServerPlayer player, Identifier npcId) {
        List<QuestDefinition> quests = QuestRegistry.INSTANCE.forNpc(npcId);
        if (quests.isEmpty()) {
            return Optional.empty();
        }
        QuestProgressData progress = PlayerQuests.get(player);
        int relationshipPoints = PlayerRelationships.getPoints(player, npcId);
        return QuestEngine.selectOffer(
                quests,
                progress,
                relationshipPoints,
                quest -> hasRequiredItems(player, quest));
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
        QuestEngine.TransitionResult result = QuestEngine.evaluateAction(
                quest, progress, relationshipPoints, hasItems);
        if (result.kind() == QuestEngine.TransitionResultKind.IGNORED) {
            return;
        }

        String dialogueKey = result.dialogueKey();
        if (result.kind() == QuestEngine.TransitionResultKind.STARTED) {
            PlayerQuests.start(player, questId);
        } else if (result.kind() == QuestEngine.TransitionResultKind.COMPLETED) {
            if (result.shouldConsumeItems()) {
                QuestDefinition.ItemMatcher matcher = quest.objective().item().orElse(null);
                if (matcher == null || !consumeItems(player, matcher, quest.objective().count())) {
                    dialogueKey = quest.dialogues().reminderOrFallback();
                    npc.sendChatWithContext(player, npcDefOpt.get(), npcId, dialogueKey);
                    return;
                }
            }
            PlayerQuests.complete(player, questId);
            if (result.shouldGrantRewards()) {
                grantRewards(player, quest);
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

    public static Optional<Identifier> resolveRequirementIconItem(QuestDefinition quest) {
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
            for (var holder : BuiltInRegistries.ITEM.getTagOrEmpty(matcher.tag().get())) {
                Identifier key = BuiltInRegistries.ITEM.getKey(holder.value());
                if (key != null && !Items.AIR.equals(holder.value())) {
                    return Optional.of(key);
                }
            }
        }
        return Optional.empty();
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
        for (int slot = 0; slot < Inventory.INVENTORY_SIZE && remaining > 0; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (!stack.isEmpty() && matcher.matches(stack)) {
                int take = Math.min(remaining, stack.getCount());
                inventory.removeItem(slot, take);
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

    private static void grantRewards(ServerPlayer player, QuestDefinition quest) {
        QuestDefinition.Reward reward = quest.reward();
        if (reward.gold() > 0L) {
            EconomyService.get().addGold(player, reward.gold());
        }
        if (reward.relationship() > 0) {
            PlayerRelationships.addPoints(player, quest.npcId(), reward.relationship());
        }
        for (QuestDefinition.ItemReward itemReward : reward.items()) {
            Item item = BuiltInRegistries.ITEM.getOptional(itemReward.item()).orElse(Items.AIR);
            if (item == Items.AIR) {
                LOGGER.warn("Skipping unknown item reward {} for quest {}", itemReward.item(), quest.id());
                continue;
            }
            deliverItem(player, item, itemReward.count());
        }
        if (!reward.notes().isEmpty()) {
            PlayerTracking.learnNotes(player, reward.notes());
        }
    }

    public static boolean grantNoteRewards(IAttachmentHolder holder, QuestDefinition quest) {
        List<Identifier> notes = quest.reward().notes();
        return !notes.isEmpty() && PlayerTracking.learnNotesOn(holder, notes);
    }

    private static void deliverItem(ServerPlayer player, Item item, int totalCount) {
        int maxStackSize = Math.max(1, new ItemStack(item).getMaxStackSize());
        int remaining = totalCount;
        while (remaining > 0) {
            int batchSize = Math.min(remaining, maxStackSize);
            ItemStack batch = new ItemStack(item, batchSize);
            if (!player.addItem(batch) && !batch.isEmpty()) {
                player.drop(batch, false);
            }
            remaining -= batchSize;
        }
    }
}
