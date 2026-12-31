package harvestfestival.quests;

import harvestfestival.calendar.CalendarDate;
import harvestfestival.calendar.FestivalData;
import harvestfestival.calendar.FestivalDefinition;
import harvestfestival.calendar.NewDayEvent;
import harvestfestival.calendar.WorldCalendar;
import harvestfestival.core.HfCore;
import harvestfestival.economy.EconomyService;
import harvestfestival.npcs.HfNpcEntity;
import harvestfestival.npcs.NpcDefinition;
import harvestfestival.npcs.NpcRegistry;
import harvestfestival.npcs.NpcSelectionOption;
import harvestfestival.npcs.NpcSelectionOption.ActionKind;
import harvestfestival.player.PlayerRelationships;
import harvestfestival.player.RelationStatus;
import harvestfestival.quests.QuestWorldBridge.TownRef;
import it.unimi.dsi.fastutil.ints.IntList;
import java.util.ArrayList;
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
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.item.component.Fireworks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Coordinates the 4 social festivals via modern NPC chat options:
 * New Year's, New Year's Eve, Harvest Festival, and Starry Night.
 */
public final class FestivalService {
    public static final Identifier NEW_YEARS_ID = Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "new_years");
    public static final Identifier NEW_YEARS_EVE_ID = Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "new_years_eve");
    public static final Identifier HARVEST_ID = Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "harvest");
    public static final Identifier STARRY_NIGHT_ID = Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "starry_night");

    public static final Identifier YULIF_ID = Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "yulif");
    public static final Identifier JADE_ID = Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "jade");
    public static final Identifier JAMIE_ID = Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "jamie");
    public static final Identifier GIRAFI_ID = Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "girafi");

    public static final String OPT_NEW_YEARS_CLAIM = "festival.new_years.claim";
    public static final String OPT_NEW_YEARS_EVE_COUNTDOWN = "festival.new_years_eve.countdown";
    public static final String OPT_HARVEST_START = "festival.harvest.start";
    public static final String OPT_STARRY_NIGHT_INVITE = "festival.starry_night.invite";
    public static final String OPT_STARRY_NIGHT_BEGIN = "festival.starry_night.begin";

    public static final BlockPos HARVEST_POT_OFFSET = new BlockPos(13, 2, 14);
    public static final List<BlockPos> FIREWORK_OFFSETS = List.of(
            new BlockPos(8, 1, 11),
            new BlockPos(8, 1, 15),
            new BlockPos(8, 1, 19),
            new BlockPos(8, 1, 23));

    public static final long CANARD_DUCHENE_SELL_VALUE = 5000L;
    public static final int NEW_YEARS_EVE_RP_BONUS = 500;
    public static final int STARRY_INVITED_RP_BONUS = 5000;
    public static final int STARRY_FAMILY_RP_BONUS = 2500;
    public static final double COUNTDOWN_RADIUS = 64.0D;
    private static final int COUNTDOWN_STEP_TICKS = 20;

    private static final UUID GLOBAL_FALLBACK_TOWN = new UUID(0L, 0L);

    private static final Set<String> CLAIMED_NEW_YEARS = ConcurrentHashMap.newKeySet();
    private static final Map<UUID, ActiveCountdown> ACTIVE_COUNTDOWNS = new ConcurrentHashMap<>();
    private static final Set<UUID> HARVEST_STARTED_TOWNS = ConcurrentHashMap.newKeySet();
    private static final Map<UUID, StarryState> STARRY_BY_PLAYER = new ConcurrentHashMap<>();

    private record StarryState(Optional<Identifier> invitedNpc, boolean completed) {
        static final StarryState EMPTY = new StarryState(Optional.empty(), false);
    }

    private static final class ActiveCountdown {
        final ServerLevel level;
        final UUID townId;
        final BlockPos origin;
        final Identifier speakerNpcId;
        int remainingNumber = 5;
        int ticksUntilNext = 0;

        ActiveCountdown(ServerLevel level, UUID townId, BlockPos origin, Identifier speakerNpcId) {
            this.level = level;
            this.townId = townId;
            this.origin = origin;
            this.speakerNpcId = speakerNpcId;
        }
    }

    private FestivalService() {}

    public static void registerEvents() {
        NeoForge.EVENT_BUS.addListener(FestivalService::onNewDay);
        NeoForge.EVENT_BUS.addListener(FestivalService::onServerTick);
        NeoForge.EVENT_BUS.addListener(FestivalService::onServerStopped);
    }

    // --- Pure schedule/reward rules (unit-tested) ---

    public static boolean isNewYearsTime(long timeOfDay) {
        return timeOfDay >= 10000L && timeOfDay <= 18000L;
    }

    public static boolean isNewYearsEveTime(long timeOfDay) {
        return timeOfDay < 6000L || (timeOfDay >= 18000L && timeOfDay <= 24000L);
    }

    public static boolean isHarvestTime(long timeOfDay) {
        return timeOfDay >= 8000L && timeOfDay <= 20000L;
    }

    public static boolean isStarryNightDinnerTime(long timeOfDay) {
        return timeOfDay >= 18000L || timeOfDay < 6000L;
    }

    public static int harvestRelationshipDelta(int potScore) {
        int clamped = Math.max(1, Math.min(10, potScore));
        return (clamped - 5) * 500;
    }

    public static boolean isNewYearsNpc(Identifier npcId) {
        return YULIF_ID.equals(npcId)
                || JADE_ID.equals(npcId)
                || JAMIE_ID.equals(npcId)
                || GIRAFI_ID.equals(npcId);
    }

    public static boolean isNewYearsEveHost(Identifier npcId) {
        return YULIF_ID.equals(npcId) || JAMIE_ID.equals(npcId);
    }

    public static ItemStack createCanardDucheneGift() {
        ItemStack wine = new ItemStack(Items.HONEY_BOTTLE, 1);
        wine.set(DataComponents.CUSTOM_NAME, Component.literal("Canard-Duchêne"));
        CompoundTag tag = new CompoundTag();
        tag.putLong(HfCore.SELL_VALUE_TAG, CANARD_DUCHENE_SELL_VALUE);
        wine.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        return wine;
    }

    // --- Session reset ---

    public static void resetSessionState() {
        CLAIMED_NEW_YEARS.clear();
        ACTIVE_COUNTDOWNS.clear();
        HARVEST_STARTED_TOWNS.clear();
        STARRY_BY_PLAYER.clear();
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
        Identifier festivalId = festivalOpt.get().id();
        long time = WorldCalendar.timeOfDay(server);
        List<NpcSelectionOption> options = new ArrayList<>(2);

        if (NEW_YEARS_ID.equals(festivalId)) {
            if (isNewYearsNpc(npcId)
                    && isNewYearsTime(time)
                    && !CLAIMED_NEW_YEARS.contains(claimKey(player.getUUID(), npcId))) {
                options.add(new NpcSelectionOption(
                        OPT_NEW_YEARS_CLAIM,
                        ActionKind.SERVER_ACTION,
                        "harvestfestival.festival.new_years.option",
                        "harvestfestival.festival.new_years"));
            }
        } else if (NEW_YEARS_EVE_ID.equals(festivalId)) {
            UUID townKey = resolveTownKey(player.level(), player.blockPosition());
            if (isNewYearsEveHost(npcId)
                    && isNewYearsEveTime(time)
                    && !ACTIVE_COUNTDOWNS.containsKey(townKey)) {
                options.add(new NpcSelectionOption(
                        OPT_NEW_YEARS_EVE_COUNTDOWN,
                        ActionKind.SERVER_ACTION,
                        "harvestfestival.quest.festival.new.years.eve.option1",
                        "harvestfestival.quest.festival.new.years.eve.question"));
            }
        } else if (HARVEST_ID.equals(festivalId)) {
            UUID townKey = resolveTownKey(player.level(), player.blockPosition());
            if (JADE_ID.equals(npcId)
                    && isHarvestTime(time)
                    && !HARVEST_STARTED_TOWNS.contains(townKey)) {
                options.add(new NpcSelectionOption(
                        OPT_HARVEST_START,
                        ActionKind.SERVER_ACTION,
                        "harvestfestival.quest.festival.harvest.yes",
                        "harvestfestival.quest.festival.harvest.ready"));
            }
        } else if (STARRY_NIGHT_ID.equals(festivalId)) {
            StarryState state = STARRY_BY_PLAYER.getOrDefault(player.getUUID(), StarryState.EMPTY);
            if (!state.completed()) {
                if (state.invitedNpc().isEmpty()) {
                    Optional<NpcDefinition> defOpt = NpcRegistry.INSTANCE.get(npcId);
                    if (defOpt.isPresent() && defOpt.get().canInvite()) {
                        options.add(new NpcSelectionOption(
                                OPT_STARRY_NIGHT_INVITE,
                                ActionKind.SERVER_ACTION,
                                "harvestfestival.quest.festival.starry.night.invite",
                                "harvestfestival.festival.starry_night"));
                    }
                } else if (state.invitedNpc().get().equals(npcId)) {
                    boolean dinnerTime = isStarryNightDinnerTime(time);
                    options.add(new NpcSelectionOption(
                            OPT_STARRY_NIGHT_BEGIN,
                            ActionKind.SERVER_ACTION,
                            dinnerTime
                                    ? "harvestfestival.quest.festival.starry.night.go"
                                    : "harvestfestival.festival.starry_night.wait_option",
                            "harvestfestival.quest.festival.starry.night.ready",
                            dinnerTime,
                            "",
                            0,
                            0,
                            ""));
                }
            }
        }

        return options.isEmpty() ? List.of() : List.copyOf(options);
    }

    public static boolean handleOption(ServerPlayer player, HfNpcEntity npc, String optionId) {
        if (player == null || npc == null || optionId == null || player.isSpectator()) {
            return false;
        }
        MinecraftServer server = player.level().getServer();
        if (server == null) {
            return false;
        }
        Identifier npcId = npc.getNpcId();
        Optional<NpcDefinition> defOpt = NpcRegistry.INSTANCE.get(npcId);
        if (defOpt.isEmpty()) {
            return false;
        }
        Optional<FestivalDefinition> festivalOpt = FestivalData.getActiveAt(player.level(), npc.blockPosition());
        if (festivalOpt.isEmpty()) {
            return false;
        }
        Identifier festivalId = festivalOpt.get().id();
        long time = WorldCalendar.timeOfDay(server);

        return switch (optionId) {
            case OPT_NEW_YEARS_CLAIM -> NEW_YEARS_ID.equals(festivalId)
                    && handleNewYearsClaim(player, npc, defOpt.get(), time);
            case OPT_NEW_YEARS_EVE_COUNTDOWN -> NEW_YEARS_EVE_ID.equals(festivalId)
                    && handleNewYearsEveStart(player, npc, defOpt.get(), time);
            case OPT_HARVEST_START -> HARVEST_ID.equals(festivalId)
                    && handleHarvestStart(player, npc, defOpt.get(), time);
            case OPT_STARRY_NIGHT_INVITE -> STARRY_NIGHT_ID.equals(festivalId)
                    && handleStarryInvite(player, npc, defOpt.get());
            case OPT_STARRY_NIGHT_BEGIN -> STARRY_NIGHT_ID.equals(festivalId)
                    && handleStarryBegin(player, npc, defOpt.get(), time);
            default -> false;
        };
    }

    // --- 1. New Year's ---

    private static boolean handleNewYearsClaim(
            ServerPlayer player, HfNpcEntity npc, NpcDefinition def, long time) {
        Identifier npcId = npc.getNpcId();
        if (!isNewYearsNpc(npcId) || !isNewYearsTime(time)) {
            return false;
        }
        String key = claimKey(player.getUUID(), npcId);
        if (!CLAIMED_NEW_YEARS.add(key)) {
            return false;
        }
        String dialogueKey;
        if (YULIF_ID.equals(npcId)) {
            // Replacement for discarded 7x toasted riceballs
            QuestActions.deliverStack(player, new ItemStack(Items.BAKED_POTATO, 1), 7);
            dialogueKey = "harvestfestival.quest.festival.new.years.riceballs";
        } else if (JADE_ID.equals(npcId)) {
            // Replacement for discarded 3x bamboo rice
            QuestActions.deliverStack(player, new ItemStack(Items.PUMPKIN_PIE, 1), 3);
            dialogueKey = "harvestfestival.quest.festival.new.years.rice";
        } else if (JAMIE_ID.equals(npcId)) {
            int stipend = Math.max(0, PlayerRelationships.getPoints(player, npcId));
            if (stipend > 0) {
                EconomyService.get().addGold(player, stipend);
            }
            dialogueKey = "harvestfestival.quest.festival.new.years.gold";
        } else if (GIRAFI_ID.equals(npcId)) {
            // Replacement for discarded wine with identical custom name and SellValue = 5000L
            QuestActions.deliverStack(player, createCanardDucheneGift(), 1);
            dialogueKey = "harvestfestival.quest.festival.new.years.wine";
        } else {
            return false;
        }
        npc.sendChatWithContext(player, def, npcId, dialogueKey);
        return true;
    }

    // --- 2. New Year's Eve ---

    private static boolean handleNewYearsEveStart(
            ServerPlayer player, HfNpcEntity npc, NpcDefinition def, long time) {
        Identifier npcId = npc.getNpcId();
        if (!isNewYearsEveHost(npcId) || !isNewYearsEveTime(time)) {
            return false;
        }
        ServerLevel level = player.level();
        UUID townKey = resolveTownKey(level, npc.blockPosition());
        if (ACTIVE_COUNTDOWNS.containsKey(townKey)) {
            return false;
        }
        ActiveCountdown countdown = new ActiveCountdown(level, townKey, npc.blockPosition(), npcId);
        ACTIVE_COUNTDOWNS.put(townKey, countdown);
        broadcastNear(level, npc.blockPosition(),
                Component.translatable("harvestfestival.script.new.years.eve.intro"));
        npc.sendChatWithContext(player, def, npcId, "harvestfestival.script.new.years.eve.intro");
        return true;
    }

    private static void onServerTick(ServerTickEvent.Post event) {
        if (ACTIVE_COUNTDOWNS.isEmpty()) {
            return;
        }
        MinecraftServer server = event.getServer();
        for (var it = ACTIVE_COUNTDOWNS.entrySet().iterator(); it.hasNext(); ) {
            var entry = it.next();
            ActiveCountdown cd = entry.getValue();
            if (cd.ticksUntilNext > 0) {
                cd.ticksUntilNext--;
                continue;
            }
            if (cd.remainingNumber > 0) {
                broadcastNear(cd.level, cd.origin,
                        Component.translatable("harvestfestival.script.new.years.eve." + cd.remainingNumber));
                cd.remainingNumber--;
                cd.ticksUntilNext = COUNTDOWN_STEP_TICKS;
            } else {
                it.remove();
                finishNewYearsEve(server, cd);
            }
        }
    }

    private static void finishNewYearsEve(MinecraftServer server, ActiveCountdown cd) {
        launchFireworksShow(cd.level, cd.townId, cd.origin);
        broadcastNear(cd.level, cd.origin,
                Component.translatable("harvestfestival.script.new.years.eve.0"));

        AABB box = new AABB(cd.origin).inflate(COUNTDOWN_RADIUS);
        List<ServerPlayer> nearbyPlayers = cd.level.getEntitiesOfClass(ServerPlayer.class, box);
        for (ServerPlayer player : nearbyPlayers) {
            for (Identifier npcId : NpcRegistry.INSTANCE.ids()) {
                if (PlayerRelationships.hasStatus(player, npcId, RelationStatus.MET)) {
                    PlayerRelationships.addPoints(player, npcId, NEW_YEARS_EVE_RP_BONUS);
                }
            }
        }

        if (!GLOBAL_FALLBACK_TOWN.equals(cd.townId)) {
            DailyQuestService.bridge().markTownFestivalCompleted(cd.level, cd.townId);
        }

        CalendarDate current = WorldCalendar.get(server);
        long targetTick = WorldCalendar.nextNewYearEveLastTick(current);
        WorldCalendar.setTicksWithoutRebase(server, targetTick);
    }

    private static void launchFireworksShow(ServerLevel level, UUID townId, BlockPos fallbackOrigin) {
        int[][] colorSets = {
                {2437522, 4312372},
                {11743532, 14602026},
                {11743532, 14602026},
                {2437522, 4312372}
        };
        int[] fadeColors = {2437522, 11743532, 11743532, 2437522};
        FireworkExplosion.Shape[] shapes = {
                FireworkExplosion.Shape.SMALL_BALL,
                FireworkExplosion.Shape.LARGE_BALL,
                FireworkExplosion.Shape.LARGE_BALL,
                FireworkExplosion.Shape.SMALL_BALL
        };
        QuestWorldBridge world = DailyQuestService.bridge();
        for (int i = 0; i < FIREWORK_OFFSETS.size(); i++) {
            final int index = i;
            BlockPos launchPos = (!GLOBAL_FALLBACK_TOWN.equals(townId)
                    ? world.resolveParkOffset(level, townId, FIREWORK_OFFSETS.get(index))
                    : Optional.<BlockPos>empty())
                    .orElseGet(() -> fallbackOrigin.offset((index - 1) * 2, 1, 2));
            ItemStack rocketStack = new ItemStack(Items.FIREWORK_ROCKET, 1);
            FireworkExplosion explosion = new FireworkExplosion(
                    shapes[i],
                    IntList.of(colorSets[i]),
                    IntList.of(fadeColors[i]),
                    true,
                    false);
            rocketStack.set(DataComponents.FIREWORKS, new Fireworks(i == 1 || i == 2 ? 2 : 1, List.of(explosion)));
            FireworkRocketEntity rocket = new FireworkRocketEntity(
                    level,
                    launchPos.getX() + 0.5D,
                    launchPos.getY() + 0.5D,
                    launchPos.getZ() + 0.5D,
                    rocketStack);
            level.addFreshEntity(rocket);
        }
    }

    // --- 3. Harvest Festival ---

    private static boolean handleHarvestStart(
            ServerPlayer player, HfNpcEntity npc, NpcDefinition def, long time) {
        Identifier npcId = npc.getNpcId();
        if (!JADE_ID.equals(npcId) || !isHarvestTime(time)) {
            return false;
        }
        ServerLevel level = player.level();
        UUID townKey = resolveTownKey(level, npc.blockPosition());
        if (!HARVEST_STARTED_TOWNS.add(townKey)) {
            return false;
        }

        QuestWorldBridge world = DailyQuestService.bridge();
        @Nullable FestivalPotBlockEntity pot = findHarvestPot(level, townKey, npc.blockPosition());
        int score = pot != null ? pot.getScore() : 5;
        int rpDelta = harvestRelationshipDelta(score);

        Set<UUID> participants = new java.util.LinkedHashSet<>();
        if (pot != null) {
            participants.addAll(pot.contributors());
        }
        participants.add(player.getUUID());

        Set<Identifier> inhabitants = !GLOBAL_FALLBACK_TOWN.equals(townKey)
                ? world.townInhabitants(level, townKey)
                : Set.of();
        if (inhabitants.isEmpty()) {
            inhabitants = Set.of(JADE_ID);
        }

        MinecraftServer server = level.getServer();
        if (server != null) {
            for (UUID participantId : participants) {
                ServerPlayer target = server.getPlayerList().getPlayer(participantId);
                if (target != null) {
                    for (Identifier inhabitantId : inhabitants) {
                        PlayerRelationships.addPoints(target, inhabitantId, rpDelta);
                    }
                }
            }
        }

        if (pot != null) {
            pot.markTastingFinished();
        }
        if (!GLOBAL_FALLBACK_TOWN.equals(townKey)) {
            world.markTownFestivalCompleted(level, townKey);
        }

        int clampedScore = Math.max(1, Math.min(10, score));
        npc.sendChatWithContext(player, def, npcId, "harvestfestival.quest.festival.harvest.decide." + clampedScore);
        return true;
    }

    private static @Nullable FestivalPotBlockEntity findHarvestPot(
            ServerLevel level, UUID townKey, BlockPos npcPos) {
        if (!GLOBAL_FALLBACK_TOWN.equals(townKey)) {
            Optional<BlockPos> parkPotPos = DailyQuestService.bridge()
                    .resolveParkOffset(level, townKey, HARVEST_POT_OFFSET);
            if (parkPotPos.isPresent()
                    && level.isLoaded(parkPotPos.get())
                    && level.getBlockEntity(parkPotPos.get()) instanceof FestivalPotBlockEntity pot) {
                return pot;
            }
        }
        // Fallback scan around Jade (supports testing via /hf festival set without a built Park).
        for (BlockPos scan : BlockPos.betweenClosed(npcPos.offset(-8, -3, -8), npcPos.offset(8, 3, 8))) {
            if (level.isLoaded(scan) && level.getBlockEntity(scan) instanceof FestivalPotBlockEntity pot) {
                return pot;
            }
        }
        return null;
    }

    // --- 4. Starry Night ---

    private static boolean handleStarryInvite(ServerPlayer player, HfNpcEntity npc, NpcDefinition def) {
        if (!def.canInvite()) {
            return false;
        }
        StarryState current = STARRY_BY_PLAYER.getOrDefault(player.getUUID(), StarryState.EMPTY);
        if (current.completed() || current.invitedNpc().isPresent()) {
            return false;
        }
        STARRY_BY_PLAYER.put(player.getUUID(), new StarryState(Optional.of(npc.getNpcId()), false));
        npc.sendChatWithContext(player, def, npc.getNpcId(), "harvestfestival.festival.starry_night.invited");
        return true;
    }

    private static boolean handleStarryBegin(
            ServerPlayer player, HfNpcEntity npc, NpcDefinition def, long time) {
        StarryState current = STARRY_BY_PLAYER.getOrDefault(player.getUUID(), StarryState.EMPTY);
        if (current.completed()
                || current.invitedNpc().isEmpty()
                || !current.invitedNpc().get().equals(npc.getNpcId())) {
            return false;
        }
        if (!isStarryNightDinnerTime(time)) {
            npc.sendChatWithContext(player, def, npc.getNpcId(), "harvestfestival.festival.starry_night.wait_evening");
            return true;
        }
        STARRY_BY_PLAYER.put(player.getUUID(), new StarryState(current.invitedNpc(), true));
        PlayerRelationships.addPoints(player, npc.getNpcId(), STARRY_INVITED_RP_BONUS);
        for (Identifier familyMember : def.family()) {
            PlayerRelationships.addPoints(player, familyMember, STARRY_FAMILY_RP_BONUS);
        }
        ServerLevel level = player.level();
        level.sendParticles(
                ParticleTypes.HEART,
                npc.getX(), npc.getY() + 1.5D, npc.getZ(),
                8, 0.4D, 0.4D, 0.4D, 0.05D);
        player.sendSystemMessage(Component.translatable("harvestfestival.festival.starry_night.welcome"));
        npc.sendChatWithContext(player, def, npc.getNpcId(), "harvestfestival.festival.starry_night.goodbye");
        return true;
    }

    // --- Helpers ---

    private static String claimKey(UUID playerId, Identifier npcId) {
        return playerId + ":" + npcId;
    }

    private static UUID resolveTownKey(ServerLevel level, BlockPos pos) {
        return DailyQuestService.bridge().resolveTown(level, pos)
                .map(TownRef::townId)
                .orElse(GLOBAL_FALLBACK_TOWN);
    }

    private static void broadcastNear(ServerLevel level, BlockPos origin, Component message) {
        AABB box = new AABB(origin).inflate(COUNTDOWN_RADIUS);
        for (ServerPlayer player : level.getEntitiesOfClass(ServerPlayer.class, box)) {
            player.sendSystemMessage(message);
        }
    }
}
