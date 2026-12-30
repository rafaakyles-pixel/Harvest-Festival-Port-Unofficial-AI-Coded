package harvestfestival.quests;

import harvestfestival.calendar.NewDayEvent;
import harvestfestival.calendar.Season;
import harvestfestival.calendar.SeasonService;
import harvestfestival.calendar.WorldCalendar;
import harvestfestival.core.HfCore;
import harvestfestival.economy.EconomyService;
import harvestfestival.npcs.HfNpcEntity;
import harvestfestival.npcs.NpcRegistry;
import harvestfestival.npcs.NpcSelectionOption;
import harvestfestival.npcs.NpcSelectionOption.ActionKind;
import harvestfestival.player.PlayerRelationships;
import harvestfestival.quests.QuestWorldBridge.DailyQuestInstance;
import harvestfestival.quests.QuestWorldBridge.DailyQuestType;
import harvestfestival.quests.QuestWorldBridge.TownBoardState;
import harvestfestival.quests.QuestWorldBridge.TownRef;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Authoritative service for town daily recurring quests (collect_materials, collect_crops, slay),
 * board interaction, dark mob kill tracking, and NPC turn-in dialogue hooks.
 */
public final class DailyQuestService {
    public static final int RELATIONSHIP_REWARD = 2500;
    public static final long SLAY_GOLD_PER_KILL = 1000L;
    public static final double MAX_BOARD_DISTANCE_SQR = 64.0D;

    public static final String OPT_COLLECT_MATERIALS = "daily.collect_materials";
    public static final String OPT_COLLECT_CROPS = "daily.collect_crops";
    public static final String OPT_SLAY = "daily.slay";

    public static final List<Identifier> DARK_MOBS = List.of(
            Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "dark_chick"),
            Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "dark_chicken"),
            Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "dark_sheep"),
            Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "dark_cow"));

    /** Approved replacement for discarded HFCooking.MEAL rewards in collect_crops (3x, or 10x with 10% chance). */
    public static final List<Identifier> KATLIN_MEAL_REWARDS = List.of(
            Identifier.withDefaultNamespace("bread"),
            Identifier.withDefaultNamespace("baked_potato"),
            Identifier.withDefaultNamespace("pumpkin_pie"),
            Identifier.withDefaultNamespace("cookie"),
            Identifier.withDefaultNamespace("golden_carrot"),
            Identifier.withDefaultNamespace("cooked_beef"));

    private static final TagKey<Item> LOGS_TAG =
            TagKey.create(Registries.ITEM, Identifier.withDefaultNamespace("logs"));
    private static final TagKey<Item> STONES_TAG =
            TagKey.create(Registries.ITEM, Identifier.parse("c:stones"));

    private static final AtomicReference<QuestWorldBridge> BRIDGE =
            new AtomicReference<>(QuestWorldBridge.DEFAULT_NOOP);
    private static final Map<ResourceKey<Level>, Set<BlockPos>> LOADED_BOARDS = new ConcurrentHashMap<>();

    private DailyQuestService() {}

    public static void setBridge(QuestWorldBridge bridge) {
        BRIDGE.set(Objects.requireNonNull(bridge, "bridge"));
    }

    public static QuestWorldBridge bridge() {
        return BRIDGE.get();
    }

    public static void resetBridge() {
        BRIDGE.set(QuestWorldBridge.DEFAULT_NOOP);
    }

    public static void registerEvents() {
        NeoForge.EVENT_BUS.addListener(DailyQuestService::onNewDay);
        NeoForge.EVENT_BUS.addListener(DailyQuestService::onLivingDeath);
        NeoForge.EVENT_BUS.addListener(DailyQuestService::onServerStopped);
    }

    // --- Loaded board tracking (no force-loading) ---

    public static void registerLoadedBoard(ServerLevel level, BlockPos pos) {
        if (level == null || pos == null) {
            return;
        }
        LOADED_BOARDS.computeIfAbsent(level.dimension(), ignored -> ConcurrentHashMap.newKeySet())
                .add(pos.immutable());
        updateBoardBlockActive(level, pos);
    }

    public static void unregisterLoadedBoard(ServerLevel level, BlockPos pos) {
        if (level == null || pos == null) {
            return;
        }
        Set<BlockPos> set = LOADED_BOARDS.get(level.dimension());
        if (set != null) {
            set.remove(pos);
        }
    }

    public static boolean hasBoardOfferAt(ServerLevel level, BlockPos pos) {
        QuestWorldBridge world = BRIDGE.get();
        return world.resolveTown(level, pos)
                .map(ref -> world.getTownBoardState(ref.level(), ref.townId()).hasOffer())
                .orElse(false);
    }

    private static void updateBoardBlockActive(ServerLevel level, BlockPos pos) {
        if (!level.isLoaded(pos)) {
            return;
        }
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof QuestBoardBlock)) {
            return;
        }
        boolean active = hasBoardOfferAt(level, pos);
        if (state.getValue(QuestBoardBlock.ACTIVE) != active) {
            level.setBlock(pos, state.setValue(QuestBoardBlock.ACTIVE, active), Block.UPDATE_CLIENTS);
        }
    }

    private static void syncLoadedBoardsForLevel(ServerLevel level) {
        Set<BlockPos> boards = LOADED_BOARDS.get(level.dimension());
        if (boards == null || boards.isEmpty()) {
            return;
        }
        for (BlockPos pos : List.copyOf(boards)) {
            if (!level.isLoaded(pos)) {
                continue;
            }
            BlockState state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof QuestBoardBlock)) {
                boards.remove(pos);
                continue;
            }
            boolean active = hasBoardOfferAt(level, pos);
            if (state.getValue(QuestBoardBlock.ACTIVE) != active) {
                level.setBlock(pos, state.setValue(QuestBoardBlock.ACTIVE, active), Block.UPDATE_CLIENTS);
            }
        }
    }

    // --- Pure deterministic rules ---

    public static TownBoardState rollDailyQuest(
            TownBoardState current,
            Season season,
            long today,
            Predicate<Identifier> hasInhabitant,
            List<Identifier> seasonCrops,
            RandomSource random) {
        List<DailyQuestType> candidates = new ArrayList<>(3);
        for (DailyQuestType type : DailyQuestType.values()) {
            if (type == DailyQuestType.COLLECT_CROPS && (season == Season.WINTER || seasonCrops.isEmpty())) {
                continue;
            }
            if (!hasInhabitant.test(type.npcId())) {
                continue;
            }
            if (current.activeOf(type).isPresent()) {
                continue;
            }
            if (current.isOnCooldown(type, today)) {
                continue;
            }
            candidates.add(type);
        }
        if (candidates.isEmpty()) {
            return new TownBoardState(Optional.empty(), current.active(), current.lastCompletedDay());
        }
        DailyQuestType chosen = candidates.get(random.nextInt(candidates.size()));
        DailyQuestInstance generated = switch (chosen) {
            case COLLECT_MATERIALS -> generateMaterialsQuest(today, random);
            case COLLECT_CROPS -> generateCropsQuest(today, seasonCrops, random);
            case SLAY -> generateSlayQuest(today, random);
        };
        return new TownBoardState(Optional.of(generated), current.active(), current.lastCompletedDay());
    }

    private static DailyQuestInstance generateMaterialsQuest(long today, RandomSource random) {
        boolean wood = random.nextBoolean();
        int amount = (8 * (1 + random.nextInt(16))) + random.nextInt(16);
        boolean silver = false;
        if (amount >= 128 && random.nextInt(30) == 0) {
            silver = true;
            amount = (int) (amount * 4.5D);
        }
        return new DailyQuestInstance(DailyQuestType.COLLECT_MATERIALS, amount, 0, wood, silver, "", today);
    }

    private static DailyQuestInstance generateCropsQuest(long today, List<Identifier> seasonCrops, RandomSource random) {
        int amount = 1 + random.nextInt(10);
        Identifier cropId = seasonCrops.get(random.nextInt(seasonCrops.size()));
        return new DailyQuestInstance(DailyQuestType.COLLECT_CROPS, amount, 0, false, false, cropId.toString(), today);
    }

    private static DailyQuestInstance generateSlayQuest(long today, RandomSource random) {
        int amount = 1 + random.nextInt(10);
        Identifier mobId = DARK_MOBS.get(random.nextInt(DARK_MOBS.size()));
        return new DailyQuestInstance(DailyQuestType.SLAY, amount, 0, false, false, mobId.toString(), today);
    }

    public static OpenQuestBoardPayload formatBoardPayload(BlockPos boardPos, Optional<DailyQuestInstance> offered) {
        if (offered.isEmpty()) {
            return new OpenQuestBoardPayload(boardPos, false, "harvestfestival.quest.none", List.of());
        }
        DailyQuestInstance q = offered.get();
        return switch (q.type()) {
            case COLLECT_MATERIALS -> {
                String matKey = q.wood()
                        ? "harvestfestival.quest.collect.materials.wood"
                        : "harvestfestival.quest.collect.materials.stone";
                String toolKey = q.wood()
                        ? (q.silver()
                                ? "harvestfestival.quest.collect.materials.axe.silver"
                                : "harvestfestival.quest.collect.materials.axe")
                        : (q.silver()
                                ? "harvestfestival.quest.collect.materials.pick.silver"
                                : "harvestfestival.quest.collect.materials.pick");
                long gold = materialsGoldReward(q.wood(), q.targetAmount());
                yield new OpenQuestBoardPayload(
                        boardPos,
                        true,
                        "harvestfestival.quest.collect.materials.task",
                        List.of(String.valueOf(q.targetAmount()), matKey, toolKey, String.valueOf(gold)));
            }
            case COLLECT_CROPS -> new OpenQuestBoardPayload(
                    boardPos,
                    true,
                    "harvestfestival.quest.collect.crops.task",
                    List.of(String.valueOf(q.targetAmount()), itemDescriptionKey(q.targetId())));
            case SLAY -> new OpenQuestBoardPayload(
                    boardPos,
                    true,
                    "harvestfestival.quest.slay.task",
                    List.of(
                            String.valueOf(q.targetAmount()),
                            entityDescriptionKey(q.targetId()),
                            String.valueOf(slayGoldReward(q.targetAmount()))));
        };
    }

    public static long materialsGoldReward(boolean wood, int amount) {
        return wood ? amount * 10L : amount * 20L;
    }

    public static long slayGoldReward(int amount) {
        return SLAY_GOLD_PER_KILL * amount;
    }

    public static int katlinMealCount(RandomSource random) {
        return random.nextInt(10) == 0 ? 10 : 3;
    }

    public static Identifier pickKatlinMeal(RandomSource random) {
        return KATLIN_MEAL_REWARDS.get(random.nextInt(KATLIN_MEAL_REWARDS.size()));
    }

    public static String formatStatsBookDescription(DailyQuestInstance instance) {
        return switch (instance.type()) {
            case COLLECT_MATERIALS -> {
                String matKey = instance.wood()
                        ? "harvestfestival.quest.collect.materials.wood"
                        : "harvestfestival.quest.collect.materials.stone";
                yield "harvestfestival.quest.collect.materials.desc|" + instance.targetAmount() + "|" + matKey;
            }
            case COLLECT_CROPS -> "harvestfestival.quest.collect.crops.desc|"
                    + instance.targetAmount() + "|" + itemDescriptionKey(instance.targetId());
            case SLAY -> instance.isReady()
                    ? "harvestfestival.quest.slay.talk"
                    : "harvestfestival.quest.slay.desc|"
                            + Math.max(0, instance.targetAmount() - instance.progress())
                            + "|" + entityDescriptionKey(instance.targetId());
        };
    }

    public static Identifier statsBookIcon(DailyQuestInstance instance) {
        return switch (instance.type()) {
            case COLLECT_MATERIALS -> Identifier.withDefaultNamespace(instance.wood() ? "oak_log" : "stone");
            case COLLECT_CROPS -> {
                Identifier parsed = Identifier.tryParse(instance.targetId());
                yield parsed != null ? parsed : Identifier.withDefaultNamespace("wheat");
            }
            case SLAY -> Identifier.withDefaultNamespace("iron_sword");
        };
    }

    public static String titleKeyFor(DailyQuestType type) {
        return switch (type) {
            case COLLECT_MATERIALS -> "harvestfestival.quest.collect.materials.title";
            case COLLECT_CROPS -> "harvestfestival.quest.collect.crops.title";
            case SLAY -> "harvestfestival.quest.slay.title";
        };
    }

    public static QuestDefinition.ItemMatcher materialsMatcher(boolean wood) {
        return new QuestDefinition.ItemMatcher(Optional.of(wood ? LOGS_TAG : STONES_TAG), Optional.empty());
    }

    public static String optionIdFor(DailyQuestType type) {
        return switch (type) {
            case COLLECT_MATERIALS -> OPT_COLLECT_MATERIALS;
            case COLLECT_CROPS -> OPT_COLLECT_CROPS;
            case SLAY -> OPT_SLAY;
        };
    }

    public static Optional<DailyQuestType> typeForOptionId(String optionId) {
        if (optionId == null) {
            return Optional.empty();
        }
        return switch (optionId) {
            case OPT_COLLECT_MATERIALS -> Optional.of(DailyQuestType.COLLECT_MATERIALS);
            case OPT_COLLECT_CROPS -> Optional.of(DailyQuestType.COLLECT_CROPS);
            case OPT_SLAY -> Optional.of(DailyQuestType.SLAY);
            default -> Optional.empty();
        };
    }

    // --- Event handlers ---

    private static void onNewDay(NewDayEvent event) {
        MinecraftServer server = event.getServer();
        Season season = SeasonService.get().getSeason(server);
        long today = event.getCurrentDate().elapsedDays();
        QuestWorldBridge world = BRIDGE.get();
        List<Identifier> seasonCrops = world.collectableCropsForSeason(season);

        for (ServerLevel level : server.getAllLevels()) {
            boolean anyChanged = false;
            for (UUID townId : world.allTownIds(level)) {
                TownBoardState current = world.getTownBoardState(level, townId);
                TownBoardState next = rollDailyQuest(
                        current,
                        season,
                        today,
                        npcId -> world.townHasInhabitant(level, townId, npcId),
                        seasonCrops,
                        level.getRandom());
                if (!next.equals(current)) {
                    world.setTownBoardState(level, townId, next);
                    anyChanged = true;
                }
            }
            if (anyChanged) {
                syncLoadedBoardsForLevel(level);
            }
        }
    }

    private static void onLivingDeath(LivingDeathEvent event) {
        if (!(event.getSource().getEntity() instanceof ServerPlayer player)) {
            return;
        }
        Identifier mobId = BuiltInRegistries.ENTITY_TYPE.getKey(event.getEntity().getType());
        if (mobId == null || !DARK_MOBS.contains(mobId)) {
            return;
        }
        QuestWorldBridge world = BRIDGE.get();
        Optional<TownRef> refOpt = world.resolveTown(player.level(), player.blockPosition());
        if (refOpt.isEmpty()) {
            return;
        }
        TownRef ref = refOpt.get();
        TownBoardState current = world.getTownBoardState(ref.level(), ref.townId());
        TownBoardState updated = current.withIncrementedSlay(mobId);
        if (!updated.equals(current)) {
            world.setTownBoardState(ref.level(), ref.townId(), updated);
        }
    }

    private static void onServerStopped(ServerStoppedEvent event) {
        LOADED_BOARDS.clear();
    }

    // --- Board interaction ---

    public static void openQuestBoard(ServerPlayer player, BlockPos boardPos) {
        if (player == null || boardPos == null) {
            return;
        }
        updateBoardBlockActive(player.level(), boardPos);
        QuestWorldBridge world = BRIDGE.get();
        Optional<DailyQuestInstance> offered = world.resolveTown(player.level(), boardPos)
                .flatMap(ref -> world.getTownBoardState(ref.level(), ref.townId()).offered());
        PacketDistributor.sendToPlayer(player, formatBoardPayload(boardPos, offered));
    }

    public static void handleAcceptQuest(ServerPlayer player, BlockPos boardPos) {
        if (player == null || boardPos == null || player.isSpectator()) {
            return;
        }
        if (boardPos.distToCenterSqr(player.position()) > MAX_BOARD_DISTANCE_SQR) {
            return;
        }
        ServerLevel level = player.level();
        if (!level.isLoaded(boardPos) || !(level.getBlockState(boardPos).getBlock() instanceof QuestBoardBlock)) {
            return;
        }
        QuestWorldBridge world = BRIDGE.get();
        Optional<TownRef> refOpt = world.resolveTown(level, boardPos);
        if (refOpt.isEmpty()) {
            PacketDistributor.sendToPlayer(player, formatBoardPayload(boardPos, Optional.empty()));
            return;
        }
        TownRef ref = refOpt.get();
        TownBoardState current = world.getTownBoardState(ref.level(), ref.townId());
        if (current.offered().isEmpty()) {
            PacketDistributor.sendToPlayer(player, formatBoardPayload(boardPos, Optional.empty()));
            return;
        }
        DailyQuestInstance offer = current.offered().get();
        if (current.activeOf(offer.type()).isPresent()) {
            world.setTownBoardState(ref.level(), ref.townId(), current.withAccepted());
            syncLoadedBoardsForLevel(ref.level());
            PacketDistributor.sendToPlayer(player, formatBoardPayload(boardPos, Optional.empty()));
            return;
        }
        TownBoardState next = current.withAccepted();
        world.setTownBoardState(ref.level(), ref.townId(), next);
        syncLoadedBoardsForLevel(ref.level());
        player.sendOverlayMessage(Component.translatable(
                "harvestfestival.quest.board.accepted",
                Component.translatable(titleKeyFor(offer.type()))));
        PacketDistributor.sendToPlayer(player, formatBoardPayload(boardPos, Optional.empty()));
    }

    // --- NPC dialogue hooks ---

    public static List<NpcSelectionOption> collectOptions(ServerPlayer player, Identifier npcId) {
        if (player == null || npcId == null || player.isSpectator()) {
            return List.of();
        }
        QuestWorldBridge world = BRIDGE.get();
        Optional<TownRef> refOpt = world.resolveTown(player.level(), player.blockPosition());
        if (refOpt.isEmpty()) {
            return List.of();
        }
        TownRef ref = refOpt.get();
        TownBoardState state = world.getTownBoardState(ref.level(), ref.townId());
        if (state.active().isEmpty()) {
            return List.of();
        }
        List<NpcSelectionOption> options = new ArrayList<>();
        for (DailyQuestInstance instance : state.active()) {
            if (!instance.type().npcId().equals(npcId)) {
                continue;
            }
            switch (instance.type()) {
                case COLLECT_MATERIALS -> {
                    QuestDefinition.ItemMatcher matcher = materialsMatcher(instance.wood());
                    int owned = QuestEngine.countMatching(collectInventoryStacks(player.getInventory()), matcher::matches);
                    String iconId = instance.wood() ? "minecraft:oak_log" : "minecraft:stone";
                    String tagLabel = instance.wood() ? "tag.item.minecraft.logs" : "tag.item.c.stones";
                    options.add(new NpcSelectionOption(
                            OPT_COLLECT_MATERIALS,
                            ActionKind.SERVER_ACTION,
                            "harvestfestival.npc.tooltip.daily.deliver",
                            titleKeyFor(instance.type()),
                            true,
                            iconId,
                            owned,
                            instance.targetAmount(),
                            owned > 0 ? "" : tagLabel));
                }
                case COLLECT_CROPS -> {
                    Identifier cropId = Identifier.tryParse(instance.targetId());
                    if (cropId == null) {
                        continue;
                    }
                    QuestDefinition.ItemMatcher matcher =
                            new QuestDefinition.ItemMatcher(Optional.empty(), Optional.of(cropId));
                    int owned = QuestEngine.countMatching(collectInventoryStacks(player.getInventory()), matcher::matches);
                    options.add(new NpcSelectionOption(
                            OPT_COLLECT_CROPS,
                            ActionKind.SERVER_ACTION,
                            "harvestfestival.npc.tooltip.daily.deliver",
                            titleKeyFor(instance.type()),
                            true,
                            cropId.toString(),
                            owned,
                            instance.targetAmount(),
                            ""));
                }
                case SLAY -> {
                    String labelKey = instance.isReady()
                            ? "harvestfestival.npc.tooltip.daily.complete"
                            : "harvestfestival.npc.tooltip.daily.progress";
                    options.add(new NpcSelectionOption(
                            OPT_SLAY,
                            ActionKind.SERVER_ACTION,
                            labelKey,
                            titleKeyFor(instance.type()),
                            true,
                            "minecraft:iron_sword",
                            instance.progress(),
                            instance.targetAmount(),
                            ""));
                }
            }
        }
        return options.isEmpty() ? List.of() : List.copyOf(options);
    }

    public static boolean handleOption(ServerPlayer player, HfNpcEntity npc, String optionId) {
        if (player == null || npc == null || player.isSpectator()) {
            return false;
        }
        Optional<DailyQuestType> typeOpt = typeForOptionId(optionId);
        if (typeOpt.isEmpty()) {
            return false;
        }
        DailyQuestType type = typeOpt.get();
        Identifier npcId = npc.getNpcId();
        if (!type.npcId().equals(npcId)) {
            return false;
        }
        var defOpt = NpcRegistry.INSTANCE.get(npcId);
        if (defOpt.isEmpty()) {
            return false;
        }
        var server = player.level().getServer();
        if (server == null) {
            return false;
        }
        QuestWorldBridge world = BRIDGE.get();
        Optional<TownRef> refOpt = world.resolveTown(player.level(), player.blockPosition());
        if (refOpt.isEmpty()) {
            return false;
        }
        TownRef ref = refOpt.get();
        TownBoardState current = world.getTownBoardState(ref.level(), ref.townId());
        Optional<DailyQuestInstance> activeOpt = current.activeOf(type);
        if (activeOpt.isEmpty()) {
            return false;
        }
        DailyQuestInstance instance = activeOpt.get();
        long today = WorldCalendar.get(server).elapsedDays();
        RandomSource rand = player.getRandom();

        String replyKey;
        switch (type) {
            case COLLECT_MATERIALS -> {
                QuestDefinition.ItemMatcher matcher = materialsMatcher(instance.wood());
                if (!QuestActions.consumeItems(player, matcher, instance.targetAmount())) {
                    String matKey = instance.wood()
                            ? "harvestfestival.quest.collect.materials.wood"
                            : "harvestfestival.quest.collect.materials.stone";
                    replyKey = "harvestfestival.quest.collect.materials.desc|" + instance.targetAmount() + "|" + matKey;
                } else {
                    // Mark completed BEFORE granting rewards to prevent duplication
                    world.setTownBoardState(ref.level(), ref.townId(), current.withCompleted(type, today));
                    PlayerRelationships.addPoints(player, npcId, RELATIONSHIP_REWARD);
                    EconomyService.get().addGold(player, materialsGoldReward(instance.wood(), instance.targetAmount()));
                    ItemStack tool = world.createToolReward(instance.wood(), instance.silver());
                    if (!tool.isEmpty()) {
                        QuestActions.deliverStack(player, tool, 1);
                    }
                    replyKey = "harvestfestival.quest.collect.materials.complete" + (1 + rand.nextInt(3));
                }
            }
            case COLLECT_CROPS -> {
                Identifier cropId = Identifier.tryParse(instance.targetId());
                if (cropId == null) {
                    return false;
                }
                QuestDefinition.ItemMatcher matcher =
                        new QuestDefinition.ItemMatcher(Optional.empty(), Optional.of(cropId));
                if (!QuestActions.consumeItems(player, matcher, instance.targetAmount())) {
                    replyKey = "harvestfestival.quest.collect.crops.desc|"
                            + instance.targetAmount() + "|" + itemDescriptionKey(instance.targetId());
                } else {
                    world.setTownBoardState(ref.level(), ref.townId(), current.withCompleted(type, today));
                    PlayerRelationships.addPoints(player, npcId, RELATIONSHIP_REWARD);
                    Identifier mealId = pickKatlinMeal(rand);
                    Item mealItem = BuiltInRegistries.ITEM.getOptional(mealId).orElse(Items.BREAD);
                    QuestActions.deliverStack(player, new ItemStack(mealItem, 1), katlinMealCount(rand));
                    replyKey = "harvestfestival.quest.collect.crops.complete" + (1 + rand.nextInt(3));
                }
            }
            case SLAY -> {
                if (!instance.isReady()) {
                    int remaining = Math.max(0, instance.targetAmount() - instance.progress());
                    replyKey = "harvestfestival.quest.slay.desc|"
                            + remaining + "|" + entityDescriptionKey(instance.targetId());
                } else {
                    world.setTownBoardState(ref.level(), ref.townId(), current.withCompleted(type, today));
                    PlayerRelationships.addPoints(player, npcId, RELATIONSHIP_REWARD);
                    EconomyService.get().addGold(player, slayGoldReward(instance.targetAmount()));
                    replyKey = "harvestfestival.quest.slay.complete" + (1 + rand.nextInt(3));
                }
            }
            default -> {
                return false;
            }
        }
        npc.sendChatWithContext(player, defOpt.get(), npcId, replyKey);
        return true;
    }

    // --- Admin helpers for /hf quest board ---

    public static Optional<DailyQuestInstance> forceRollForTown(ServerLevel level, UUID townId) {
        MinecraftServer server = level.getServer();
        Season season = SeasonService.get().getSeason(server);
        long today = WorldCalendar.get(server).elapsedDays();
        QuestWorldBridge world = BRIDGE.get();
        TownBoardState current = world.getTownBoardState(level, townId);
        TownBoardState next = rollDailyQuest(
                current,
                season,
                today,
                npcId -> world.townHasInhabitant(level, townId, npcId),
                world.collectableCropsForSeason(season),
                level.getRandom());
        world.setTownBoardState(level, townId, next);
        syncLoadedBoardsForLevel(level);
        return next.offered();
    }

    public static void clearForTown(ServerLevel level, UUID townId) {
        BRIDGE.get().setTownBoardState(level, townId, TownBoardState.EMPTY);
        syncLoadedBoardsForLevel(level);
    }

    public static List<DailyQuestInstance> activeQuestsForPlayer(ServerPlayer player) {
        if (player == null) {
            return List.of();
        }
        QuestWorldBridge world = BRIDGE.get();
        return world.resolveTown(player.level(), player.blockPosition())
                .map(ref -> world.getTownBoardState(ref.level(), ref.townId()).active())
                .orElse(List.of());
    }

    // --- Translation helpers ---

    public static String itemDescriptionKey(String rawItemId) {
        Identifier id = Identifier.tryParse(rawItemId);
        if (id == null) {
            return rawItemId == null ? "" : rawItemId;
        }
        return BuiltInRegistries.ITEM.getOptional(id)
                .filter(item -> item != Items.AIR)
                .map(Item::getDescriptionId)
                .orElseGet(() -> "item." + id.getNamespace() + "." + id.getPath());
    }

    public static String entityDescriptionKey(String rawEntityId) {
        Identifier id = Identifier.tryParse(rawEntityId);
        if (id == null) {
            return rawEntityId == null ? "" : rawEntityId;
        }
        return BuiltInRegistries.ENTITY_TYPE.getOptional(id)
                .map(EntityType::getDescriptionId)
                .orElseGet(() -> "entity." + id.getNamespace() + "." + id.getPath());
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
