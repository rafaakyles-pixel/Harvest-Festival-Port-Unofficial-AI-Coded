package harvestfestival.quests;

import harvestfestival.calendar.FestivalData;
import harvestfestival.calendar.FestivalDefinition;
import harvestfestival.calendar.NewDayEvent;
import harvestfestival.calendar.WorldCalendar;
import harvestfestival.core.HfCore;
import harvestfestival.core.SizeableSize;
import harvestfestival.npcs.HfNpcEntity;
import harvestfestival.npcs.NpcDefinition;
import harvestfestival.npcs.NpcRegistry;
import harvestfestival.npcs.NpcSelectionOption;
import harvestfestival.npcs.NpcSelectionOption.ActionKind;
import harvestfestival.player.PlayerRelationships;
import harvestfestival.quests.QuestWorldBridge.ContestAnimalSnapshot;
import harvestfestival.quests.QuestWorldBridge.ContestSpecies;
import harvestfestival.quests.QuestWorldBridge.TownRef;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Engine for the 3 animal contests (Chicken, Cow, Sheep), supporting both Harvest Festival
 * and domesticated vanilla animals (ranch_tag) via QuestWorldBridge without violating the DAG.
 */
public final class AnimalContestService {
    public static final String OPT_EXPLAIN = "contest.explain";
    public static final String OPT_ENTER = "contest.enter";
    public static final String OPT_CHANGE = "contest.change";
    public static final String OPT_START = "contest.start";
    public static final String OPT_JUDGING = "contest.judging";

    public static final long CASHMERE_SWEATER_SELL_VALUE = 3000L;
    public static final int WHITE_DYE_RGB = 0xFFFFFF;
    public static final double BROADCAST_RADIUS = 64.0D;
    private static final double STALL_SEARCH_RADIUS = 5.0D;
    private static final double FALLBACK_HOST_SEARCH_RADIUS = 16.0D;
    private static final int JUDGE_STEP_TICKS = 40;
    private static final int TOTAL_STALLS = 4;

    private static final UUID GLOBAL_FALLBACK_TOWN = new UUID(0L, 0L);

    public enum ContestPlace {
        FIRST(2500),
        SECOND(1000),
        THIRD(250);

        public final int happiness;

        ContestPlace(int happiness) {
            this.happiness = happiness;
        }
    }

    public enum ContestKind {
        CHICKEN(
                id("chicken"),
                id("ashlee"),
                ContestSpecies.CHICKEN,
                "chicken",
                List.of(
                        new BlockPos(6, 1, 12),
                        new BlockPos(10, 1, 21),
                        new BlockPos(27, 1, 20),
                        new BlockPos(27, 1, 5)),
                List.of(
                        id("katlin"), id("jade"), id("abi"), id("fenn"),
                        id("girafi"), id("yulif"), id("jenni")),
                List.of(
                        "Spock", "Taco", "Torchic", "Sugar", "Nugget", "Robin", "Robyn",
                        "Brenda", "Cora", "Maggie", "Peanut", "Pebbles", "Chica", "Cheyenne")),
        COW(
                id("cow"),
                id("candice"),
                ContestSpecies.COW,
                "cow",
                List.of(
                        new BlockPos(10, 1, 13),
                        new BlockPos(17, 1, 8),
                        new BlockPos(23, 1, 15),
                        new BlockPos(27, 1, 22)),
                List.of(
                        id("jim"), id("jenni"), id("girafi"), id("yulif"), id("fenn"), id("abi")),
                List.of(
                        "Anabelle", "Maybelle", "Daisy", "Miltank", "Bessie", "Clarabelle",
                        "Dorothy", "Ella", "Molly", "Bella", "Bertha")),
        SHEEP(
                id("sheep"),
                id("jim"),
                ContestSpecies.SHEEP,
                "sheep",
                List.of(
                        new BlockPos(6, 1, 12),
                        new BlockPos(10, 1, 21),
                        new BlockPos(27, 1, 20),
                        new BlockPos(27, 1, 5)),
                List.of(
                        id("katlin"), id("jade"), id("candice"), id("cloe"), id("girafi"), id("jenni")),
                List.of(
                        "Fluffy", "Flaafy", "Maisy", "Mareep", "Shaggy", "Fae",
                        "Emma", "Dolly", "Sally", "Larry", "Shaun"));

        public final Identifier festivalId;
        public final Identifier hostNpcId;
        public final ContestSpecies species;
        public final String prefix;
        public final List<BlockPos> stalls;
        public final List<Identifier> rivalNpcs;
        public final List<String> rivalNames;

        ContestKind(
                Identifier festivalId,
                Identifier hostNpcId,
                ContestSpecies species,
                String prefix,
                List<BlockPos> stalls,
                List<Identifier> rivalNpcs,
                List<String> rivalNames) {
            this.festivalId = festivalId;
            this.hostNpcId = hostNpcId;
            this.species = species;
            this.prefix = prefix;
            this.stalls = stalls;
            this.rivalNpcs = rivalNpcs;
            this.rivalNames = rivalNames;
        }

        public static Optional<ContestKind> byFestivalId(Identifier id) {
            if (id == null) {
                return Optional.empty();
            }
            for (ContestKind kind : values()) {
                if (kind.festivalId.equals(id)) {
                    return Optional.of(kind);
                }
            }
            return Optional.empty();
        }
    }

    public record ContestEntry(
            int stall,
            Optional<UUID> playerId,
            Optional<Identifier> npcId,
            UUID animalId,
            String cachedName,
            boolean temporary) {}

    public record ScoredEntry(ContestEntry entry, int score, String animalName) {}

    private static final class TownContestState {
        final ContestKind kind;
        final ServerLevel level;
        final UUID townId;
        BlockPos hostOrigin;
        final Map<Integer, ContestEntry> entries = new LinkedHashMap<>();
        boolean judging;
        boolean finished;
        int judgeStep;
        int ticksUntilNext;

        TownContestState(ContestKind kind, ServerLevel level, UUID townId, BlockPos hostOrigin) {
            this.kind = kind;
            this.level = level;
            this.townId = townId;
            this.hostOrigin = hostOrigin;
        }

        Optional<ContestEntry> entryForPlayer(UUID playerId) {
            for (ContestEntry entry : entries.values()) {
                if (entry.playerId().isPresent() && entry.playerId().get().equals(playerId)) {
                    return Optional.of(entry);
                }
            }
            return Optional.empty();
        }
    }

    private static final Map<UUID, TownContestState> STATES = new ConcurrentHashMap<>();

    private AnimalContestService() {}

    public static void registerEvents() {
        NeoForge.EVENT_BUS.addListener(AnimalContestService::onNewDay);
        NeoForge.EVENT_BUS.addListener(AnimalContestService::onServerTick);
        NeoForge.EVENT_BUS.addListener(AnimalContestService::onServerStopped);
    }

    // --- Pure scoring & reward rules (unit-tested) ---

    public static boolean isContestTime(long timeOfDay) {
        return timeOfDay >= 6000L && timeOfDay <= 18000L;
    }

    /** Exact scoring formula matching AnimalContestEntry.java:51-89. */
    public static int computeScore(ContestAnimalSnapshot s) {
        if (s == null) {
            return 0;
        }
        int score = s.happiness();
        if (s.livestock()) {
            if (s.hasEaten()) score += 1000;
            if (s.hadTreat()) score += 3000;
            if (s.isClean()) score += 3000;
            if (s.beenLoved()) score += 2000;
        } else {
            if (s.hasEaten()) score += 1000;
            if (s.hadTreat()) score += 5000;
            if (s.beenLoved()) score += 3000;
        }
        if (s.isSick()) {
            score -= 25000;
        }
        return score;
    }

    public static int judgeTextTier(int score) {
        return Math.max(0, Math.min(9, (int) Math.floor(score / 3000.0D)));
    }

    /** Ranks scored entries in descending score order (tie-breaking by stall number). */
    public static List<ScoredEntry> rankEntries(List<ScoredEntry> raw) {
        List<ScoredEntry> sorted = new ArrayList<>(raw);
        sorted.sort(Comparator.comparingInt(ScoredEntry::score).reversed()
                .thenComparingInt(se -> se.entry().stall()));
        return List.copyOf(sorted);
    }

    /** White leather chestplate named "Cashmere Sweater" with SellValue = 3000L (QuestContestSheep.java:78-84). */
    public static ItemStack createCashmereSweater() {
        ItemStack sweater = new ItemStack(Items.LEATHER_CHESTPLATE, 1);
        sweater.set(DataComponents.CUSTOM_NAME, Component.literal("Cashmere Sweater"));
        sweater.set(DataComponents.DYED_COLOR, new DyedItemColor(WHITE_DYE_RGB));
        CompoundTag tag = new CompoundTag();
        tag.putLong(HfCore.SELL_VALUE_TAG, CASHMERE_SWEATER_SELL_VALUE);
        sweater.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        return sweater;
    }

    public static ItemStack createPrize(ContestKind kind, ContestPlace place, QuestWorldBridge bridge) {
        return switch (kind) {
            case CHICKEN -> switch (place) {
                case FIRST -> bridge.createSizeableReward(ContestSpecies.CHICKEN, SizeableSize.LARGE, 3);
                case SECOND -> bridge.createSizeableReward(ContestSpecies.CHICKEN, SizeableSize.MEDIUM, 2);
                case THIRD -> bridge.createSizeableReward(ContestSpecies.CHICKEN, SizeableSize.SMALL, 1);
            };
            case COW -> switch (place) {
                case FIRST -> bridge.createSizeableReward(ContestSpecies.COW, SizeableSize.LARGE, 3);
                case SECOND -> bridge.createSizeableReward(ContestSpecies.COW, SizeableSize.MEDIUM, 2);
                case THIRD -> new ItemStack(Items.WHEAT, 1);
            };
            case SHEEP -> switch (place) {
                case FIRST -> createCashmereSweater();
                case SECOND -> new ItemStack(Items.MUSHROOM_STEW, 1);
                case THIRD -> new ItemStack(Items.WHEAT, 1);
            };
        };
    }

    // --- Lifecycle & cleanup ---

    public static void resetSessionState() {
        QuestWorldBridge world = DailyQuestService.bridge();
        for (TownContestState state : STATES.values()) {
            discardTemporaryAnimals(world, state);
        }
        STATES.clear();
    }

    private static void discardTemporaryAnimals(QuestWorldBridge world, TownContestState state) {
        for (ContestEntry entry : state.entries.values()) {
            if (entry.temporary()) {
                world.discardContestEntity(state.level, entry.animalId());
            }
        }
    }

    private static void onNewDay(NewDayEvent event) {
        resetSessionState();
    }

    private static void onServerStopped(ServerStoppedEvent event) {
        resetSessionState();
    }

    // --- NpcChatHooks integration ---

    public static List<NpcSelectionOption> collectOptions(ServerPlayer player, Identifier npcId) {
        if (player == null || npcId == null || player.isSpectator()) {
            return List.of();
        }
        MinecraftServer server = player.level().getServer();
        if (server == null) {
            return List.of();
        }
        Optional<FestivalDefinition> festivalOpt = FestivalData.getActiveAt(player.level(), player.blockPosition());
        if (festivalOpt.isEmpty()) {
            return List.of();
        }
        Optional<ContestKind> kindOpt = ContestKind.byFestivalId(festivalOpt.get().id());
        if (kindOpt.isEmpty()) {
            return List.of();
        }
        ContestKind kind = kindOpt.get();
        if (!kind.hostNpcId.equals(npcId) || !isContestTime(WorldCalendar.timeOfDay(server))) {
            return List.of();
        }
        UUID townKey = resolveTownKey(player.level(), player.blockPosition());
        TownContestState state = STATES.get(townKey);
        if (state != null && state.kind == kind) {
            if (state.finished) {
                return List.of();
            }
            if (state.judging) {
                return List.of(new NpcSelectionOption(
                        OPT_JUDGING,
                        ActionKind.SERVER_ACTION,
                        "harvestfestival.quest.festival." + kind.prefix + ".judging",
                        "harvestfestival.festival." + kind.prefix,
                        false, "", 0, 0, ""));
            }
            if (state.entryForPlayer(player.getUUID()).isPresent()) {
                return List.of(
                        new NpcSelectionOption(
                                OPT_START,
                                ActionKind.SERVER_ACTION,
                                "harvestfestival.quest.festival." + kind.prefix + ".yes",
                                "harvestfestival.quest.festival." + kind.prefix + ".start"),
                        new NpcSelectionOption(
                                OPT_CHANGE,
                                ActionKind.SERVER_ACTION,
                                "harvestfestival.quest.festival." + kind.prefix + ".change",
                                "harvestfestival.festival." + kind.prefix));
            }
        }
        return List.of(
                new NpcSelectionOption(
                        OPT_EXPLAIN,
                        ActionKind.SERVER_ACTION,
                        "harvestfestival.quest.festival." + kind.prefix + ".how",
                        "harvestfestival.festival." + kind.prefix),
                new NpcSelectionOption(
                        OPT_ENTER,
                        ActionKind.SERVER_ACTION,
                        "harvestfestival.quest.festival." + kind.prefix + ".ready",
                        "harvestfestival.festival." + kind.prefix));
    }

    public static boolean handleOption(ServerPlayer player, HfNpcEntity npc, String optionId) {
        if (player == null || npc == null || optionId == null || player.isSpectator()) {
            return false;
        }
        if (!OPT_EXPLAIN.equals(optionId)
                && !OPT_ENTER.equals(optionId)
                && !OPT_CHANGE.equals(optionId)
                && !OPT_START.equals(optionId)) {
            return false;
        }
        MinecraftServer server = player.level().getServer();
        if (server == null) {
            return false;
        }
        Optional<FestivalDefinition> festivalOpt = FestivalData.getActiveAt(player.level(), npc.blockPosition());
        if (festivalOpt.isEmpty()) {
            return false;
        }
        Optional<ContestKind> kindOpt = ContestKind.byFestivalId(festivalOpt.get().id());
        if (kindOpt.isEmpty()) {
            return false;
        }
        ContestKind kind = kindOpt.get();
        if (!kind.hostNpcId.equals(npc.getNpcId()) || !isContestTime(WorldCalendar.timeOfDay(server))) {
            return false;
        }
        Optional<NpcDefinition> defOpt = NpcRegistry.INSTANCE.get(npc.getNpcId());
        if (defOpt.isEmpty()) {
            return false;
        }

        ServerLevel level = player.level();
        UUID townKey = resolveTownKey(level, npc.blockPosition());
        TownContestState state = STATES.compute(townKey, (k, existing) -> {
            if (existing == null || existing.kind != kind) {
                if (existing != null) {
                    discardTemporaryAnimals(DailyQuestService.bridge(), existing);
                }
                return new TownContestState(kind, level, townKey, npc.blockPosition());
            }
            existing.hostOrigin = npc.blockPosition();
            return existing;
        });

        if (state.finished || state.judging) {
            return false;
        }

        return switch (optionId) {
            case OPT_EXPLAIN -> {
                npc.sendChatWithContext(player, defOpt.get(), npc.getNpcId(),
                        "harvestfestival.quest.festival." + kind.prefix + ".explain");
                yield true;
            }
            case OPT_ENTER -> handleEnter(player, npc, defOpt.get(), state, false);
            case OPT_CHANGE -> handleEnter(player, npc, defOpt.get(), state, true);
            case OPT_START -> handleStart(player, npc, defOpt.get(), state);
            default -> false;
        };
    }

    private static boolean handleEnter(
            ServerPlayer player, HfNpcEntity npc, NpcDefinition def, TownContestState state, boolean changing) {
        QuestWorldBridge world = DailyQuestService.bridge();
        pruneInvalidEntries(world, state);

        Set<UUID> excluded = new HashSet<>();
        Optional<ContestEntry> prevPlayerEntry = state.entryForPlayer(player.getUUID());
        for (ContestEntry e : state.entries.values()) {
            excluded.add(e.animalId());
        }

        int chosenStall = -1;
        Optional<ContestAnimalSnapshot> found = Optional.empty();
        for (int stall = 1; stall <= TOTAL_STALLS; stall++) {
            ContestEntry existing = state.entries.get(stall);
            if (existing != null && (existing.playerId().isEmpty() || !existing.playerId().get().equals(player.getUUID()))) {
                continue;
            }
            BlockPos searchCenter = resolveStallWorldPos(world, state, stall);
            Optional<ContestAnimalSnapshot> candidate = world.findClosestManagedAnimal(
                    state.level, searchCenter, STALL_SEARCH_RADIUS, state.kind.species, player.getUUID(), excluded);
            if (candidate.isPresent()) {
                chosenStall = stall;
                found = candidate;
                break;
            }
        }

        // Fallback scan around host when testing via /hf festival set without a built Park
        if (found.isEmpty()) {
            Optional<ContestAnimalSnapshot> fallback = world.findClosestManagedAnimal(
                    state.level, state.hostOrigin, FALLBACK_HOST_SEARCH_RADIUS,
                    state.kind.species, player.getUUID(), excluded);
            if (fallback.isPresent()) {
                int freeStall = findFreeStallForPlayer(state, player.getUUID());
                if (freeStall > 0) {
                    chosenStall = freeStall;
                    found = fallback;
                }
            }
        }

        if (found.isEmpty()) {
            String key = changing
                    ? "harvestfestival.contest.no_other"
                    : "harvestfestival.quest.festival." + state.kind.prefix + ".none";
            npc.sendChatWithContext(player, def, npc.getNpcId(), key);
            return true;
        }

        prevPlayerEntry.ifPresent(prev -> state.entries.remove(prev.stall()));
        ContestAnimalSnapshot snap = found.get();
        state.entries.put(chosenStall, new ContestEntry(
                chosenStall,
                Optional.of(player.getUUID()),
                Optional.empty(),
                snap.entityId(),
                snap.displayName(),
                false));

        player.sendSystemMessage(Component.translatable(
                "harvestfestival.contest.entered", snap.displayName(), chosenStall));
        npc.sendChatWithContext(player, def, npc.getNpcId(),
                "harvestfestival.quest.festival." + state.kind.prefix + ".start");
        return true;
    }

    private static boolean handleStart(
            ServerPlayer player, HfNpcEntity npc, NpcDefinition def, TownContestState state) {
        QuestWorldBridge world = DailyQuestService.bridge();
        pruneInvalidEntries(world, state);
        if (state.entryForPlayer(player.getUUID()).isEmpty()) {
            npc.sendChatWithContext(player, def, npc.getNpcId(),
                    "harvestfestival.quest.festival." + state.kind.prefix + ".none");
            return true;
        }

        // Fill remaining stalls with rival NPCs and temporary animals (mirrors ContestEntries.startContest)
        Set<String> usedNames = new HashSet<>();
        for (ContestEntry e : state.entries.values()) {
            usedNames.add(e.cachedName());
        }
        Set<Identifier> usedNpcs = new HashSet<>();
        Set<Identifier> townInhabitants = !GLOBAL_FALLBACK_TOWN.equals(state.townId)
                ? world.townInhabitants(state.level, state.townId)
                : Set.of();
        RandomSource rand = state.level.getRandom();

        for (int stall = 1; stall <= TOTAL_STALLS; stall++) {
            if (state.entries.containsKey(stall)) {
                continue;
            }
            Identifier rivalNpc = pickNextRivalNpc(state.kind, townInhabitants, usedNpcs, rand);
            String rivalName = pickNextRivalName(state.kind, usedNames, rand);
            BlockPos spawnPos = resolveStallWorldPos(world, state, stall);
            int randomHappiness = rand.nextInt(20000);
            Optional<UUID> spawnedId = world.spawnTemporaryContestAnimal(
                    state.level, spawnPos, state.kind.species, rivalName, randomHappiness);
            if (spawnedId.isPresent()) {
                state.entries.put(stall, new ContestEntry(
                        stall,
                        Optional.empty(),
                        Optional.of(rivalNpc),
                        spawnedId.get(),
                        rivalName,
                        true));
            }
        }

        state.judging = true;
        state.judgeStep = 1;
        state.ticksUntilNext = 0;
        npc.sendChatWithContext(player, def, npc.getNpcId(),
                "harvestfestival.quest.festival." + state.kind.prefix + ".selected");
        return true;
    }

    private static void onServerTick(ServerTickEvent.Post event) {
        if (STATES.isEmpty()) {
            return;
        }
        MinecraftServer server = event.getServer();
        QuestWorldBridge world = DailyQuestService.bridge();
        for (TownContestState state : STATES.values()) {
            if (!state.judging || state.finished) {
                continue;
            }
            if (state.ticksUntilNext > 0) {
                state.ticksUntilNext--;
                continue;
            }
            if (state.judgeStep <= TOTAL_STALLS) {
                int stall = state.judgeStep;
                ContestEntry entry = state.entries.get(stall);
                if (entry != null) {
                    Optional<ContestAnimalSnapshot> snapOpt =
                            world.inspectManagedAnimal(state.level, entry.animalId(), state.kind.species);
                    if (snapOpt.isPresent()) {
                        ContestAnimalSnapshot snap = snapOpt.get();
                        int score = computeScore(snap);
                        int tier = judgeTextTier(score);
                        Component remark = Component.translatable(
                                "harvestfestival.script." + state.kind.prefix + ".judge." + tier);
                        broadcastNear(state.level, state.hostOrigin, Component.translatable(
                                "harvestfestival.script." + state.kind.prefix + ".judge",
                                snap.displayName(), remark));
                    } else {
                        broadcastNear(state.level, state.hostOrigin, Component.translatable(
                                "harvestfestival.script." + state.kind.prefix + ".judge.none"));
                    }
                } else {
                    broadcastNear(state.level, state.hostOrigin, Component.translatable(
                            "harvestfestival.script." + state.kind.prefix + ".judge.none"));
                }
                state.judgeStep++;
                state.ticksUntilNext = JUDGE_STEP_TICKS;
            } else if (state.judgeStep == TOTAL_STALLS + 1) {
                broadcastNear(state.level, state.hostOrigin, Component.translatable(
                        "harvestfestival.script." + state.kind.prefix + ".finish"));
                state.judgeStep++;
                state.ticksUntilNext = JUDGE_STEP_TICKS;
            } else {
                finishContest(server, world, state);
            }
        }
    }

    private static void finishContest(MinecraftServer server, QuestWorldBridge world, TownContestState state) {
        List<ScoredEntry> scored = new ArrayList<>(state.entries.size());
        for (ContestEntry entry : state.entries.values()) {
            Optional<ContestAnimalSnapshot> snapOpt =
                    world.inspectManagedAnimal(state.level, entry.animalId(), state.kind.species);
            int score = snapOpt.map(AnimalContestService::computeScore).orElse(-25000);
            String name = snapOpt.map(ContestAnimalSnapshot::displayName).orElse(entry.cachedName());
            scored.add(new ScoredEntry(entry, score, name));
        }

        List<ScoredEntry> ranked = rankEntries(scored);
        if (ranked.size() >= 3) {
            ScoredEntry first = ranked.get(0);
            ScoredEntry second = ranked.get(1);
            ScoredEntry third = ranked.get(2);
            broadcastNear(state.level, state.hostOrigin, Component.translatable(
                    "harvestfestival.script." + state.kind.prefix + ".winner",
                    ownerComponent(server, third.entry()), third.animalName(),
                    ownerComponent(server, second.entry()), second.animalName(),
                    ownerComponent(server, first.entry()), first.animalName()));
        }

        ContestPlace[] places = ContestPlace.values();
        for (int i = 0; i < Math.min(places.length, ranked.size()); i++) {
            ContestPlace place = places[i];
            ContestEntry winner = ranked.get(i).entry();
            if (winner.playerId().isPresent()) {
                ServerPlayer player = server.getPlayerList().getPlayer(winner.playerId().get());
                if (player != null) {
                    ItemStack prize = createPrize(state.kind, place, world);
                    if (!prize.isEmpty()) {
                        QuestActions.deliverStack(player, prize, prize.getCount());
                    }
                    world.rewardContestAnimal(state.level, winner.animalId(),
                            place.happiness, place == ContestPlace.FIRST);
                    for (Identifier npcId : state.kind.rivalNpcs) {
                        PlayerRelationships.addPoints(player, npcId, place.happiness);
                    }
                    state.level.sendParticles(
                            place == ContestPlace.FIRST ? ParticleTypes.HEART : ParticleTypes.HAPPY_VILLAGER,
                            player.getX(), player.getY() + 1.5D, player.getZ(),
                            12, 0.5D, 0.4D, 0.5D, 0.05D);
                }
            }
        }

        discardTemporaryAnimals(world, state);
        state.judging = false;
        state.finished = true;
        if (!GLOBAL_FALLBACK_TOWN.equals(state.townId)) {
            world.markTownFestivalCompleted(state.level, state.townId);
        }
    }

    // --- Helpers ---

    private static Component ownerComponent(MinecraftServer server, ContestEntry entry) {
        if (entry.playerId().isPresent()) {
            ServerPlayer p = server.getPlayerList().getPlayer(entry.playerId().get());
            return p != null ? p.getDisplayName() : Component.literal("Player");
        }
        Identifier npcId = entry.npcId().orElse(id("yulif"));
        return Component.translatable(npcId.getNamespace() + ".npc." + npcId.getPath() + ".name");
    }

    private static void pruneInvalidEntries(QuestWorldBridge world, TownContestState state) {
        state.entries.entrySet().removeIf(e ->
                world.inspectManagedAnimal(state.level, e.getValue().animalId(), state.kind.species).isEmpty());
    }

    private static int findFreeStallForPlayer(TownContestState state, UUID playerId) {
        Optional<ContestEntry> existing = state.entryForPlayer(playerId);
        if (existing.isPresent()) {
            return existing.get().stall();
        }
        for (int stall = 1; stall <= TOTAL_STALLS; stall++) {
            if (!state.entries.containsKey(stall)) {
                return stall;
            }
        }
        return -1;
    }

    private static BlockPos resolveStallWorldPos(QuestWorldBridge world, TownContestState state, int stall) {
        int idx = Math.max(0, Math.min(state.kind.stalls.size() - 1, stall - 1));
        if (!GLOBAL_FALLBACK_TOWN.equals(state.townId)) {
            Optional<BlockPos> parkPos = world.resolveParkOffset(
                    state.level, state.townId, state.kind.stalls.get(idx));
            if (parkPos.isPresent()) {
                return parkPos.get();
            }
        }
        return state.hostOrigin.offset((idx - 1) * 3, 0, 3);
    }

    private static Identifier pickNextRivalNpc(
            ContestKind kind, Set<Identifier> townInhabitants, Set<Identifier> used, RandomSource rand) {
        List<Identifier> pool = new ArrayList<>(kind.rivalNpcs);
        Collections.shuffle(pool, new java.util.Random(rand.nextLong()));
        for (Identifier candidate : pool) {
            if (!used.contains(candidate) && (townInhabitants.isEmpty() || townInhabitants.contains(candidate))) {
                used.add(candidate);
                return candidate;
            }
        }
        for (Identifier candidate : pool) {
            if (!used.contains(candidate)) {
                used.add(candidate);
                return candidate;
            }
        }
        return kind.rivalNpcs.getFirst();
    }

    private static String pickNextRivalName(ContestKind kind, Set<String> used, RandomSource rand) {
        List<String> pool = new ArrayList<>(kind.rivalNames);
        Collections.shuffle(pool, new java.util.Random(rand.nextLong()));
        for (String candidate : pool) {
            if (used.add(candidate)) {
                return candidate;
            }
        }
        return kind.rivalNames.getFirst();
    }

    private static UUID resolveTownKey(ServerLevel level, BlockPos pos) {
        return DailyQuestService.bridge().resolveTown(level, pos)
                .map(TownRef::townId)
                .orElse(GLOBAL_FALLBACK_TOWN);
    }

    private static void broadcastNear(ServerLevel level, BlockPos origin, Component message) {
        AABB box = new AABB(origin).inflate(BROADCAST_RADIUS);
        for (ServerPlayer player : level.getEntitiesOfClass(ServerPlayer.class, box)) {
            player.sendSystemMessage(message);
        }
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(HfCore.MOD_ID, path);
    }
}
