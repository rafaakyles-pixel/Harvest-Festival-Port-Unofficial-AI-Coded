package harvestfestival.quests;

import harvestfestival.calendar.CalendarDate;
import harvestfestival.calendar.WorldCalendar;
import harvestfestival.core.HfCore;
import harvestfestival.economy.EconomyService;
import harvestfestival.npcs.HfNpcEntity;
import harvestfestival.npcs.NpcRegistry;
import harvestfestival.npcs.NpcSelectionOption;
import harvestfestival.npcs.NpcSelectionOption.ActionKind;
import harvestfestival.player.PlayerTracking;
import harvestfestival.quests.ToolServiceOrdersData.PendingOrder;
import java.time.DayOfWeek;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.attachment.IAttachmentHolder;

/**
 * NPC tool services for Daniel (repair/upgrade), Thomas (curse blessing and blessed repair),
 * and Jade (initial vanilla tool trades).
 */
public final class NpcToolServices {
    public static final Identifier DANIEL_ID = Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "daniel");
    public static final Identifier THOMAS_ID = Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "thomas");
    public static final Identifier JADE_ID = Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "jade");

    public static final Identifier MEET_DANIEL_ID = Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "meet_daniel");
    public static final Identifier MEET_THOMAS_ID = Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "meet_thomas");
    public static final Identifier THOMAS_CHEAPER_BLESSING_ID =
            Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "thomas_cheaper_blessing");
    public static final Identifier TUTORIAL_CROPS_ID = Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "tutorial_crops");
    public static final Identifier MEET_JENNI_ID = Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "meet_jenni");

    public static final String OPT_BLACKSMITH_COLLECT = "service.blacksmith.collect";
    public static final String OPT_BLACKSMITH_REPAIR = "service.blacksmith.repair";
    public static final String OPT_BLACKSMITH_UPGRADE = "service.blacksmith.upgrade";
    public static final String OPT_PRIEST_COLLECT = "service.priest.collect";
    public static final String OPT_PRIEST_BLESS = "service.priest.bless";
    public static final String OPT_PRIEST_REPAIR = "service.priest.repair";
    public static final String OPT_JADE_TRADE_TOOL = "service.jade.trade_tool";

    public static final long BLACKSMITH_OPEN_TIME = 10_000L;
    public static final long BLACKSMITH_CLOSE_TIME = 16_000L;
    public static final long BLESSING_COST_NORMAL = 50_000L;
    public static final long BLESSING_COST_DISCOUNTED = 25_000L;
    public static final long PRIEST_REPAIR_COST_NORMAL = 5_000L;
    public static final long PRIEST_REPAIR_COST_DISCOUNTED = 2_500L;
    public static final int BLESSING_DAYS = 3;
    public static final int COMPLETION_XP = 5;

    private static final AtomicReference<ToolServiceBridge> BRIDGE =
            new AtomicReference<>(ToolServiceBridge.DEFAULT_NOOP);

    private NpcToolServices() {}

    public static void setBridge(ToolServiceBridge bridge) {
        BRIDGE.set(Objects.requireNonNull(bridge, "bridge"));
    }

    public static ToolServiceBridge bridge() {
        return BRIDGE.get();
    }

    public static void resetBridge() {
        BRIDGE.set(ToolServiceBridge.DEFAULT_NOOP);
    }

    // --- Pure rule helpers ---

    public static boolean isBlacksmithOpen(CalendarDate date, long timeOfDay) {
        return date.weekday() != DayOfWeek.THURSDAY
                && timeOfDay >= BLACKSMITH_OPEN_TIME
                && timeOfDay <= BLACKSMITH_CLOSE_TIME;
    }

    public static int blacksmithRepairDays(DayOfWeek weekday) {
        return weekday == DayOfWeek.WEDNESDAY ? 2 : 1;
    }

    public static int blacksmithUpgradeDays(DayOfWeek weekday) {
        return (weekday == DayOfWeek.TUESDAY || weekday == DayOfWeek.WEDNESDAY) ? 4 : 3;
    }

    public static long priestBlessingCost(boolean cheaperUnlocked) {
        return cheaperUnlocked ? BLESSING_COST_DISCOUNTED : BLESSING_COST_NORMAL;
    }

    /** Unified cost fixing 1.12.2 QuestPriestRepair.java:84 mismatch (was 2500/1000 vs 5000/2500). */
    public static long priestRepairCost(boolean cheaperUnlocked) {
        return cheaperUnlocked ? PRIEST_REPAIR_COST_DISCOUNTED : PRIEST_REPAIR_COST_NORMAL;
    }

    public static int priestBlessingDays() {
        return BLESSING_DAYS;
    }

    public static boolean isJadeToolTradeActive(QuestProgressData progress) {
        return progress.isCompleted(TUTORIAL_CROPS_ID) && !progress.isCompleted(MEET_JENNI_ID);
    }

    public static String itemDisplayArg(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return "";
        }
        Component customName = stack.get(DataComponents.CUSTOM_NAME);
        if (customName != null) {
            return customName.getString().replace('|', ' ');
        }
        return stack.getItem().getDescriptionId();
    }

    private static String itemDescriptionKey(Identifier itemId) {
        return BuiltInRegistries.ITEM.getOptional(itemId)
                .filter(item -> item != Items.AIR)
                .map(Item::getDescriptionId)
                .orElseGet(() -> itemId.toString());
    }

    // --- Testable outcome records & pure evaluation ---

    public enum ServiceEffect {
        NONE,
        BLACKSMITH_COMPLETE,
        PRIEST_COMPLETE
    }

    public record ServiceOutcome(
            boolean handled,
            String dialogueKey,
            long goldDelta,
            ItemStack deliveredTool,
            boolean markObtained,
            int xpReward,
            ServiceEffect effect
    ) {
        public static final ServiceOutcome NOT_HANDLED = new ServiceOutcome(
                false, "", 0L, ItemStack.EMPTY, false, 0, ServiceEffect.NONE);
        public static final ServiceOutcome IGNORED = new ServiceOutcome(
                true, "", 0L, ItemStack.EMPTY, false, 0, ServiceEffect.NONE);

        public static ServiceOutcome reply(String dialogueKey) {
            return new ServiceOutcome(true, dialogueKey, 0L, ItemStack.EMPTY, false, 0, ServiceEffect.NONE);
        }
    }

    public static ServiceOutcome evaluateBlacksmithCollect(
            IAttachmentHolder ordersHolder,
            CalendarDate today,
            long timeOfDay) {
        Optional<PendingOrder> orderOpt = ordersHolder.getData(PlayerToolOrders.ORDERS).blacksmithOrder();
        if (orderOpt.isEmpty()) {
            return ServiceOutcome.NOT_HANDLED;
        }
        PendingOrder order = orderOpt.get();
        long remaining = order.remainingDays(today.elapsedDays());
        if (remaining > 0L) {
            return ServiceOutcome.reply("harvestfestival.quest.trade.upgrade.wait|" + remaining);
        }
        if (!isBlacksmithOpen(today, timeOfDay)) {
            return ServiceOutcome.reply("harvestfestival.quest.trade.upgrade.closed.start");
        }
        PlayerToolOrders.clearBlacksmithOrderOn(ordersHolder);
        ItemStack result = order.resultTool().copyWithCount(1);
        PlayerTracking.markObtainedOn(ordersHolder, result);
        return new ServiceOutcome(
                true,
                "harvestfestival.quest.trade.upgrade.done|" + itemDisplayArg(result),
                0L,
                result,
                true,
                COMPLETION_XP,
                ServiceEffect.BLACKSMITH_COMPLETE);
    }

    public static ServiceOutcome evaluateBlacksmithRepair(
            IAttachmentHolder ordersHolder,
            ItemStack mainHand,
            List<ItemStack> inventoryStacks,
            long playerGold,
            CalendarDate today,
            long timeOfDay) {
        if (ordersHolder.getData(PlayerToolOrders.ORDERS).blacksmithOrder().isPresent()) {
            return ServiceOutcome.IGNORED;
        }
        if (!isBlacksmithOpen(today, timeOfDay)) {
            return ServiceOutcome.reply("harvestfestival.quest.trade.upgrade.closed.start");
        }
        Optional<ToolServiceBridge.RepairSpec> repairOpt = BRIDGE.get().resolveBlacksmithRepair(mainHand);
        if (repairOpt.isEmpty()) {
            return ServiceOutcome.NOT_HANDLED;
        }
        ToolServiceBridge.RepairSpec spec = repairOpt.get();
        if (playerGold < spec.goldCost()) {
            return ServiceOutcome.reply("harvestfestival.quest.trade.upgrade.repair.gold|" + spec.goldCost());
        }
        var matcher = new QuestDefinition.ItemMatcher(Optional.empty(), Optional.of(spec.materialId()));
        if (QuestEngine.countMatching(inventoryStacks, matcher::matches) < 1) {
            return ServiceOutcome.reply(
                    "harvestfestival.quest.trade.upgrade.repair.material|" + itemDescriptionKey(spec.materialId()));
        }
        ItemStack repairedCopy = BRIDGE.get().createRepairedCopy(mainHand);
        if (repairedCopy.isEmpty()) {
            return ServiceOutcome.NOT_HANDLED;
        }
        if (!QuestEngine.consumeMatching(inventoryStacks, matcher::matches, 1)) {
            return ServiceOutcome.reply(
                    "harvestfestival.quest.trade.upgrade.repair.material|" + itemDescriptionKey(spec.materialId()));
        }
        int days = blacksmithRepairDays(today.weekday());
        mainHand.shrink(1);
        PlayerToolOrders.setBlacksmithOrderOn(
                ordersHolder, new PendingOrder(repairedCopy, today.elapsedDays(), days));
        return new ServiceOutcome(
                true,
                "harvestfestival.quest.trade.upgrade.repair.start",
                -spec.goldCost(),
                ItemStack.EMPTY,
                false,
                0,
                ServiceEffect.NONE);
    }

    public static ServiceOutcome evaluateBlacksmithUpgrade(
            IAttachmentHolder ordersHolder,
            ItemStack mainHand,
            List<ItemStack> inventoryStacks,
            long playerGold,
            CalendarDate today,
            long timeOfDay) {
        if (ordersHolder.getData(PlayerToolOrders.ORDERS).blacksmithOrder().isPresent()) {
            return ServiceOutcome.IGNORED;
        }
        if (!isBlacksmithOpen(today, timeOfDay)) {
            return ServiceOutcome.reply("harvestfestival.quest.trade.upgrade.closed.start");
        }
        // Repair always takes priority over upgrade when holding a repairable damaged tool.
        if (BRIDGE.get().resolveBlacksmithRepair(mainHand).isPresent()) {
            return ServiceOutcome.NOT_HANDLED;
        }
        Optional<ToolServiceBridge.UpgradeSpec> upgradeOpt = BRIDGE.get().resolveBlacksmithUpgrade(mainHand);
        if (upgradeOpt.isEmpty()) {
            return ServiceOutcome.NOT_HANDLED;
        }
        double mastery = BRIDGE.get().masteryLevel(mainHand);
        if (mastery < 100.0D) {
            return ServiceOutcome.reply("harvestfestival.quest.trade.upgrade.level");
        }
        ToolServiceBridge.UpgradeSpec spec = upgradeOpt.get();
        if (playerGold < spec.goldCost()) {
            return ServiceOutcome.reply("harvestfestival.quest.trade.upgrade.gold|" + spec.goldCost());
        }
        var matcher = new QuestDefinition.ItemMatcher(Optional.empty(), Optional.of(spec.materialId()));
        if (QuestEngine.countMatching(inventoryStacks, matcher::matches) < spec.materialCount()) {
            return ServiceOutcome.reply(
                    "harvestfestival.quest.trade.upgrade.material|"
                            + spec.materialCount() + "|" + itemDescriptionKey(spec.materialId()));
        }
        if (!QuestEngine.consumeMatching(inventoryStacks, matcher::matches, spec.materialCount())) {
            return ServiceOutcome.reply(
                    "harvestfestival.quest.trade.upgrade.material|"
                            + spec.materialCount() + "|" + itemDescriptionKey(spec.materialId()));
        }
        int days = blacksmithUpgradeDays(today.weekday());
        mainHand.shrink(1);
        PlayerToolOrders.setBlacksmithOrderOn(
                ordersHolder, new PendingOrder(spec.resultTool().copyWithCount(1), today.elapsedDays(), days));
        return new ServiceOutcome(
                true,
                "harvestfestival.quest.trade.upgrade.accept",
                -spec.goldCost(),
                ItemStack.EMPTY,
                false,
                0,
                ServiceEffect.NONE);
    }

    public static ServiceOutcome evaluatePriestCollect(IAttachmentHolder ordersHolder, CalendarDate today) {
        Optional<PendingOrder> orderOpt = ordersHolder.getData(PlayerToolOrders.ORDERS).blessingOrder();
        if (orderOpt.isEmpty()) {
            return ServiceOutcome.NOT_HANDLED;
        }
        PendingOrder order = orderOpt.get();
        long remaining = order.remainingDays(today.elapsedDays());
        if (remaining > 0L) {
            return ServiceOutcome.reply("harvestfestival.quest.trade.cursed.wait|" + remaining);
        }
        PlayerToolOrders.clearBlessingOrderOn(ordersHolder);
        ItemStack result = order.resultTool().copyWithCount(1);
        PlayerTracking.markObtainedOn(ordersHolder, result);
        return new ServiceOutcome(
                true,
                "harvestfestival.quest.trade.cursed.done|" + itemDisplayArg(result),
                0L,
                result,
                true,
                COMPLETION_XP,
                ServiceEffect.PRIEST_COMPLETE);
    }

    public static ServiceOutcome evaluatePriestBless(
            IAttachmentHolder ordersHolder,
            ItemStack mainHand,
            long playerGold,
            boolean cheaperUnlocked,
            CalendarDate today) {
        if (ordersHolder.getData(PlayerToolOrders.ORDERS).blessingOrder().isPresent()) {
            return ServiceOutcome.IGNORED;
        }
        if (!BRIDGE.get().isCursedTool(mainHand)) {
            return ServiceOutcome.NOT_HANDLED;
        }
        long cost = priestBlessingCost(cheaperUnlocked);
        if (playerGold < cost) {
            return ServiceOutcome.reply("harvestfestival.quest.trade.cursed.gold|" + cost);
        }
        Optional<ItemStack> blessedOpt = BRIDGE.get().createBlessedCopy(mainHand);
        if (blessedOpt.isEmpty()) {
            return ServiceOutcome.NOT_HANDLED;
        }
        mainHand.shrink(1);
        PlayerToolOrders.setBlessingOrderOn(
                ordersHolder, new PendingOrder(blessedOpt.get(), today.elapsedDays(), BLESSING_DAYS));
        return new ServiceOutcome(
                true,
                "harvestfestival.quest.trade.cursed.accept",
                -cost,
                ItemStack.EMPTY,
                false,
                0,
                ServiceEffect.NONE);
    }

    public static ServiceOutcome evaluatePriestRepair(
            ItemStack mainHand,
            long playerGold,
            boolean cheaperUnlocked) {
        if (!BRIDGE.get().isDamagedBlessedTool(mainHand)) {
            return ServiceOutcome.NOT_HANDLED;
        }
        long cost = priestRepairCost(cheaperUnlocked);
        if (playerGold < cost) {
            return ServiceOutcome.reply("harvestfestival.quest.trade.bless.gold|" + cost);
        }
        mainHand.setDamageValue(0);
        return new ServiceOutcome(
                true,
                "harvestfestival.quest.trade.bless.done|" + itemDisplayArg(mainHand),
                -cost,
                ItemStack.EMPTY,
                false,
                COMPLETION_XP,
                ServiceEffect.PRIEST_COMPLETE);
    }

    public static ServiceOutcome evaluateJadeTrade(
            QuestProgressData progress,
            ItemStack mainHand,
            ItemStack offhand) {
        if (!isJadeToolTradeActive(progress)) {
            return ServiceOutcome.NOT_HANDLED;
        }
        ItemStack sourceHand = mainHand;
        Optional<ToolServiceBridge.JadeTradeSpec> matchOpt = BRIDGE.get().matchJadeTrade(mainHand);
        if (matchOpt.isEmpty()) {
            sourceHand = offhand;
            matchOpt = BRIDGE.get().matchJadeTrade(offhand);
        }
        if (matchOpt.isEmpty()) {
            return ServiceOutcome.NOT_HANDLED;
        }
        ToolServiceBridge.JadeTradeSpec spec = matchOpt.get();
        Item rewardItem = BuiltInRegistries.ITEM.getOptional(spec.rewardItemId()).orElse(Items.AIR);
        if (rewardItem == Items.AIR) {
            return ServiceOutcome.NOT_HANDLED;
        }
        sourceHand.shrink(1);
        return new ServiceOutcome(
                true,
                spec.dialogueKey(),
                0L,
                new ItemStack(rewardItem, 1),
                false,
                0,
                ServiceEffect.NONE);
    }

    // --- NpcChatHooks integration ---

    public static List<NpcSelectionOption> collectOptions(ServerPlayer player, Identifier npcId) {
        if (player == null || npcId == null || player.isSpectator()) {
            return List.of();
        }
        var server = player.level().getServer();
        if (server == null) {
            return List.of();
        }
        CalendarDate today = WorldCalendar.get(server);
        QuestProgressData quests = PlayerQuests.get(player);
        ToolServiceOrdersData orders = PlayerToolOrders.get(player);
        ItemStack mainHand = player.getMainHandItem();
        ItemStack offhand = player.getOffhandItem();

        if (DANIEL_ID.equals(npcId) && quests.isCompleted(MEET_DANIEL_ID)) {
            return collectDanielOptions(player, today, orders, mainHand);
        }
        if (THOMAS_ID.equals(npcId) && quests.isCompleted(MEET_THOMAS_ID)) {
            return collectThomasOptions(quests, today, orders, mainHand);
        }
        if (JADE_ID.equals(npcId) && isJadeToolTradeActive(quests)) {
            return collectJadeOptions(mainHand, offhand);
        }
        return List.of();
    }

    private static List<NpcSelectionOption> collectDanielOptions(
            ServerPlayer player,
            CalendarDate today,
            ToolServiceOrdersData orders,
            ItemStack mainHand) {
        if (orders.blacksmithOrder().isPresent()) {
            PendingOrder order = orders.blacksmithOrder().get();
            String labelKey = order.isReady(today.elapsedDays())
                    ? "harvestfestival.npc.tooltip.blacksmith.collect"
                    : "harvestfestival.npc.tooltip.blacksmith.status";
            return List.of(new NpcSelectionOption(
                    OPT_BLACKSMITH_COLLECT,
                    ActionKind.SERVER_ACTION,
                    labelKey,
                    ""));
        }
        Optional<ToolServiceBridge.RepairSpec> repairOpt = BRIDGE.get().resolveBlacksmithRepair(mainHand);
        if (repairOpt.isPresent()) {
            ToolServiceBridge.RepairSpec spec = repairOpt.get();
            int owned = countItem(player.getInventory(), spec.materialId());
            return List.of(new NpcSelectionOption(
                    OPT_BLACKSMITH_REPAIR,
                    ActionKind.SERVER_ACTION,
                    "harvestfestival.npc.tooltip.blacksmith.repair",
                    "",
                    true,
                    spec.materialId().toString(),
                    owned,
                    1,
                    ""));
        }
        Optional<ToolServiceBridge.UpgradeSpec> upgradeOpt = BRIDGE.get().resolveBlacksmithUpgrade(mainHand);
        if (upgradeOpt.isPresent()) {
            ToolServiceBridge.UpgradeSpec spec = upgradeOpt.get();
            int owned = countItem(player.getInventory(), spec.materialId());
            return List.of(new NpcSelectionOption(
                    OPT_BLACKSMITH_UPGRADE,
                    ActionKind.SERVER_ACTION,
                    "harvestfestival.npc.tooltip.blacksmith.upgrade",
                    "",
                    true,
                    spec.materialId().toString(),
                    owned,
                    spec.materialCount(),
                    ""));
        }
        return List.of();
    }

    private static List<NpcSelectionOption> collectThomasOptions(
            QuestProgressData quests,
            CalendarDate today,
            ToolServiceOrdersData orders,
            ItemStack mainHand) {
        List<NpcSelectionOption> options = new ArrayList<>();
        if (orders.blessingOrder().isPresent()) {
            PendingOrder order = orders.blessingOrder().get();
            String labelKey = order.isReady(today.elapsedDays())
                    ? "harvestfestival.npc.tooltip.priest.collect"
                    : "harvestfestival.npc.tooltip.priest.status";
            options.add(new NpcSelectionOption(
                    OPT_PRIEST_COLLECT,
                    ActionKind.SERVER_ACTION,
                    labelKey,
                    ""));
        } else if (BRIDGE.get().isCursedTool(mainHand)) {
            options.add(new NpcSelectionOption(
                    OPT_PRIEST_BLESS,
                    ActionKind.SERVER_ACTION,
                    "harvestfestival.npc.tooltip.priest.bless",
                    ""));
        }
        if (BRIDGE.get().isDamagedBlessedTool(mainHand)) {
            options.add(new NpcSelectionOption(
                    OPT_PRIEST_REPAIR,
                    ActionKind.SERVER_ACTION,
                    "harvestfestival.npc.tooltip.priest.repair",
                    ""));
        }
        return List.copyOf(options);
    }

    private static List<NpcSelectionOption> collectJadeOptions(ItemStack mainHand, ItemStack offhand) {
        ItemStack source = ItemStack.EMPTY;
        if (BRIDGE.get().matchJadeTrade(mainHand).isPresent()) {
            source = mainHand;
        } else if (BRIDGE.get().matchJadeTrade(offhand).isPresent()) {
            source = offhand;
        }
        if (source.isEmpty()) {
            return List.of();
        }
        Identifier sourceId = BuiltInRegistries.ITEM.getKey(source.getItem());
        return List.of(new NpcSelectionOption(
                OPT_JADE_TRADE_TOOL,
                ActionKind.SERVER_ACTION,
                "harvestfestival.npc.tooltip.jade.trade_tool",
                "",
                true,
                sourceId.toString(),
                1,
                1,
                ""));
    }

    public static boolean handleOption(ServerPlayer player, HfNpcEntity npc, String optionId) {
        if (player == null || npc == null || optionId == null || !optionId.startsWith("service.")) {
            return false;
        }
        var server = player.level().getServer();
        if (server == null) {
            return false;
        }
        Identifier npcId = npc.getNpcId();
        var defOpt = NpcRegistry.INSTANCE.get(npcId);
        if (defOpt.isEmpty()) {
            return false;
        }

        CalendarDate today = WorldCalendar.get(server);
        long timeOfDay = WorldCalendar.timeOfDay(server);
        QuestProgressData quests = PlayerQuests.get(player);
        long gold = EconomyService.get().getGold(player);
        Inventory inventory = player.getInventory();
        ItemStack mainHand = player.getMainHandItem();
        ItemStack offhand = player.getOffhandItem();

        ServiceOutcome outcome = switch (optionId) {
            case OPT_BLACKSMITH_COLLECT -> (DANIEL_ID.equals(npcId) && quests.isCompleted(MEET_DANIEL_ID))
                    ? evaluateBlacksmithCollect(player, today, timeOfDay)
                    : ServiceOutcome.NOT_HANDLED;
            case OPT_BLACKSMITH_REPAIR -> (DANIEL_ID.equals(npcId) && quests.isCompleted(MEET_DANIEL_ID))
                    ? evaluateBlacksmithRepair(player, mainHand, collectInventoryStacks(inventory), gold, today, timeOfDay)
                    : ServiceOutcome.NOT_HANDLED;
            case OPT_BLACKSMITH_UPGRADE -> (DANIEL_ID.equals(npcId) && quests.isCompleted(MEET_DANIEL_ID))
                    ? evaluateBlacksmithUpgrade(player, mainHand, collectInventoryStacks(inventory), gold, today, timeOfDay)
                    : ServiceOutcome.NOT_HANDLED;
            case OPT_PRIEST_COLLECT -> (THOMAS_ID.equals(npcId) && quests.isCompleted(MEET_THOMAS_ID))
                    ? evaluatePriestCollect(player, today)
                    : ServiceOutcome.NOT_HANDLED;
            case OPT_PRIEST_BLESS -> (THOMAS_ID.equals(npcId) && quests.isCompleted(MEET_THOMAS_ID))
                    ? evaluatePriestBless(player, mainHand, gold, quests.isCompleted(THOMAS_CHEAPER_BLESSING_ID), today)
                    : ServiceOutcome.NOT_HANDLED;
            case OPT_PRIEST_REPAIR -> (THOMAS_ID.equals(npcId) && quests.isCompleted(MEET_THOMAS_ID))
                    ? evaluatePriestRepair(mainHand, gold, quests.isCompleted(THOMAS_CHEAPER_BLESSING_ID))
                    : ServiceOutcome.NOT_HANDLED;
            case OPT_JADE_TRADE_TOOL -> JADE_ID.equals(npcId)
                    ? evaluateJadeTrade(quests, mainHand, offhand)
                    : ServiceOutcome.NOT_HANDLED;
            default -> ServiceOutcome.NOT_HANDLED;
        };

        if (!outcome.handled()) {
            return false;
        }
        if (outcome.goldDelta() != 0L) {
            EconomyService.get().addGold(player, outcome.goldDelta());
        }
        inventory.setChanged();
        player.inventoryMenu.broadcastChanges();

        if (!outcome.deliveredTool().isEmpty()) {
            QuestActions.deliverStack(player, outcome.deliveredTool(), 1);
        }
        if (outcome.markObtained() && !outcome.deliveredTool().isEmpty()) {
            PlayerTracking.markObtained(player, outcome.deliveredTool());
        }
        if (outcome.xpReward() > 0) {
            player.giveExperiencePoints(outcome.xpReward());
        }
        playEffect(player, npc, outcome.effect());

        if (!outcome.dialogueKey().isEmpty()) {
            npc.sendChatWithContext(player, defOpt.get(), npcId, outcome.dialogueKey());
        }
        return true;
    }

    private static void playEffect(ServerPlayer player, HfNpcEntity npc, ServiceEffect effect) {
        if (effect == ServiceEffect.NONE || !(player.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        SoundEvent sound = effect == ServiceEffect.BLACKSMITH_COMPLETE
                ? SoundEvents.ANVIL_USE
                : BRIDGE.get().blessingSound();
        ParticleOptions particle = effect == ServiceEffect.BLACKSMITH_COMPLETE
                ? ParticleTypes.SMOKE
                : ParticleTypes.HAPPY_VILLAGER;
        serverLevel.playSound(null, player.getX(), player.getY(), player.getZ(),
                sound, SoundSource.NEUTRAL, 0.25F, 1.0F);
        RandomSource rand = serverLevel.getRandom();
        for (int i = 0; i < 32; i++) {
            double px = npc.getX() + rand.nextFloat() + rand.nextFloat() - 1.0D;
            double py = npc.getY() + 0.25D + rand.nextFloat() + rand.nextFloat();
            double pz = npc.getZ() + rand.nextFloat() + rand.nextFloat() - 1.0D;
            serverLevel.sendParticles(particle, px, py, pz, 1, 0.0D, 0.0D, 0.0D, 0.0D);
        }
    }

    private static int countItem(Inventory inventory, Identifier itemId) {
        var matcher = new QuestDefinition.ItemMatcher(Optional.empty(), Optional.of(itemId));
        return QuestEngine.countMatching(collectInventoryStacks(inventory), matcher::matches);
    }

    private static List<ItemStack> collectInventoryStacks(Inventory inventory) {
        List<ItemStack> stacks = new ArrayList<>(Inventory.INVENTORY_SIZE + 1);
        for (int slot = 0; slot < Inventory.INVENTORY_SIZE; slot++) {
            stacks.add(inventory.getItem(slot));
        }
        stacks.add(inventory.getItem(Inventory.SLOT_OFFHAND));
        return stacks;
    }
}
