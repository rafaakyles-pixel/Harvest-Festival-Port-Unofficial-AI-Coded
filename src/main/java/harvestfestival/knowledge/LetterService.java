package harvestfestival.knowledge;

import harvestfestival.calendar.CalendarDate;
import harvestfestival.calendar.NewDayEvent;
import harvestfestival.town.Town;
import harvestfestival.town.TownSavedData;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiConsumer;
import java.util.function.Function;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.Nullable;

/** Authoritative mailbox letter selection, delivery, accept/reject hooks, expiry, and town presence sync. */
public final class LetterService {
    @FunctionalInterface
    public interface LetterAcceptListener {
        void onLetterAccepted(ServerPlayer player, LetterDefinition letter, Optional<UUID> townId);
    }

    @FunctionalInterface
    public interface LetterRejectListener {
        void onLetterRejected(ServerPlayer player, LetterDefinition letter, Optional<UUID> townId);
    }

    public record PendingLetter(LetterDefinition definition, boolean fromTown, Optional<UUID> townId) {
        public PendingLetter {
            Objects.requireNonNull(definition, "definition");
            townId = townId == null ? Optional.empty() : townId;
        }
    }

    public enum SendResult {
        SENT_PLAYER,
        SENT_TOWN,
        UNKNOWN_LETTER,
        NO_TOWN_IN_RANGE
    }

    public enum ActionResult {
        ACCEPTED,
        REJECTED,
        UNKNOWN_LETTER,
        NOT_REJECTABLE,
        NOT_PRESENT
    }

    public record ClearResult(int personalCleared, int townCleared, boolean hadTownInRange) {}

    private static final int TOWN_SYNC_INTERVAL_TICKS = 20;
    private static final CopyOnWriteArrayList<LetterAcceptListener> ACCEPT_LISTENERS = new CopyOnWriteArrayList<>();
    private static final CopyOnWriteArrayList<LetterRejectListener> REJECT_LISTENERS = new CopyOnWriteArrayList<>();
    private static final Map<UUID, Boolean> LAST_SENT_TOWN_UNREAD = new ConcurrentHashMap<>();
    private static int tickCounter;

    private LetterService() {}

    public static void addAcceptListener(LetterAcceptListener listener) {
        ACCEPT_LISTENERS.addIfAbsent(Objects.requireNonNull(listener, "listener"));
    }

    public static void removeAcceptListener(LetterAcceptListener listener) {
        ACCEPT_LISTENERS.remove(listener);
    }

    public static void addRejectListener(LetterRejectListener listener) {
        REJECT_LISTENERS.addIfAbsent(Objects.requireNonNull(listener, "listener"));
    }

    public static void removeRejectListener(LetterRejectListener listener) {
        REJECT_LISTENERS.remove(listener);
    }

    public static void registerEvents() {
        NeoForge.EVENT_BUS.addListener(LetterService::onNewDay);
        NeoForge.EVENT_BUS.addListener(LetterService::onPlayerLoggedIn);
        NeoForge.EVENT_BUS.addListener(LetterService::onPlayerRespawn);
        NeoForge.EVENT_BUS.addListener(LetterService::onPlayerChangedDimension);
        NeoForge.EVENT_BUS.addListener(LetterService::onPlayerLoggedOut);
        NeoForge.EVENT_BUS.addListener(LetterService::onServerTick);
        NeoForge.EVENT_BUS.addListener(LetterService::onServerStopped);
    }

    public static boolean hasRegisteredLetters(
            Map<Identifier, Integer> letters,
            Function<Identifier, Optional<LetterDefinition>> lookup) {
        if (letters == null || letters.isEmpty()) {
            return false;
        }
        for (Identifier id : letters.keySet()) {
            if (lookup.apply(id).isPresent()) {
                return true;
            }
        }
        return false;
    }

    /** Selects the highest-priority pending letter from personal and town mailboxes deterministically. */
    public static Optional<PendingLetter> selectHighestPriority(
            LetterData personal,
            Map<Identifier, Integer> townLetters,
            Optional<UUID> townId,
            Function<Identifier, Optional<LetterDefinition>> lookup) {
        Map<Identifier, PendingLetter> candidates = new LinkedHashMap<>();

        if (personal != null) {
            for (Identifier id : personal.letters().keySet()) {
                lookup.apply(id).ifPresent(def ->
                        candidates.put(id, new PendingLetter(def, false, Optional.empty())));
            }
        }

        if (townLetters != null && townId != null && townId.isPresent()) {
            for (Identifier id : townLetters.keySet()) {
                lookup.apply(id).ifPresent(def -> {
                    PendingLetter existing = candidates.get(id);
                    if (existing == null || def.townLetter()) {
                        candidates.put(id, new PendingLetter(def, true, townId));
                    }
                });
            }
        }

        if (candidates.isEmpty()) {
            return Optional.empty();
        }

        return candidates.values().stream()
                .min(Comparator.comparing((PendingLetter p) -> p.definition().priority())
                        .thenComparing(p -> p.definition().id().toString()));
    }

    /** Pure authoritative handler for accepting or rejecting a letter across personal and town stores. */
    public static ActionResult applyActionOn(
            IAttachmentHolder playerHolder,
            @Nullable TownSavedData townData,
            Optional<UUID> townId,
            Identifier letterId,
            boolean accept,
            Function<Identifier, Optional<LetterDefinition>> lookup,
            BiConsumer<LetterDefinition, Optional<UUID>> onAccept,
            BiConsumer<LetterDefinition, Optional<UUID>> onReject) {
        Optional<LetterDefinition> defOpt = lookup.apply(letterId);
        if (defOpt.isEmpty()) {
            return ActionResult.UNKNOWN_LETTER;
        }
        LetterDefinition def = defOpt.get();
        if (!accept && !def.rejectable()) {
            return ActionResult.NOT_REJECTABLE;
        }

        boolean removed = false;
        Optional<UUID> sourceTown = Optional.empty();

        if (def.townLetter()) {
            if (townData != null && townId.isPresent() && townData.removeLetter(townId.get(), letterId)) {
                removed = true;
                sourceTown = townId;
            } else if (PlayerLetters.removeOn(playerHolder, letterId)) {
                removed = true;
            }
        } else {
            if (PlayerLetters.removeOn(playerHolder, letterId)) {
                removed = true;
            } else if (townData != null && townId.isPresent() && townData.removeLetter(townId.get(), letterId)) {
                removed = true;
                sourceTown = townId;
            }
        }

        if (!removed) {
            return ActionResult.NOT_PRESENT;
        }

        if (accept) {
            if (onAccept != null) {
                onAccept.accept(def, sourceTown);
            }
            return ActionResult.ACCEPTED;
        } else {
            if (onReject != null) {
                onReject.accept(def, sourceTown);
            }
            return ActionResult.REJECTED;
        }
    }

    /** Advances all towns' pending letters by one day and removes expired entries. */
    public static boolean advanceTownsDay(
            TownSavedData townData,
            CalendarDate today,
            Function<Identifier, Optional<LetterDefinition>> lookup) {
        boolean anyChanged = false;
        for (Town town : townData.all()) {
            Map<Identifier, Integer> current = townData.getLetters(town.id());
            if (current.isEmpty()) {
                continue;
            }
            Map<Identifier, Integer> updated = new LinkedHashMap<>();
            for (var entry : current.entrySet()) {
                Identifier id = entry.getKey();
                int nextDays = Math.max(0, entry.getValue()) + 1;
                Optional<LetterDefinition> def = lookup.apply(id);
                if (def.isPresent() && def.get().isExpired(today, nextDays)) {
                    continue;
                }
                updated.put(id, nextDays);
            }
            if (townData.updateLetters(town.id(), updated)) {
                anyChanged = true;
            }
        }
        return anyChanged;
    }

    public static void openMailbox(ServerPlayer player) {
        TownSavedData townData = TownSavedData.get(player.level());
        Optional<Town> closest = townData.findClosest(player.blockPosition());
        Optional<UUID> townId = closest.map(Town::id);
        Map<Identifier, Integer> townLetters = townId.map(townData::getLetters).orElse(Map.of());

        Optional<PendingLetter> pending = selectHighestPriority(
                PlayerLetters.get(player),
                townLetters,
                townId,
                LetterRegistry.INSTANCE::get);

        if (pending.isEmpty()) {
            player.sendOverlayMessage(Component.translatable("harvestfestival.mailbox.empty"));
            return;
        }
        KnowledgeNetwork.sendOpenLetter(player, LetterSnapshot.of(pending.get().definition()));
    }

    public static ActionResult handleAction(ServerPlayer player, LetterActionPayload payload) {
        TownSavedData townData = TownSavedData.get(player.level());
        Optional<UUID> townId = townData.findClosest(player.blockPosition()).map(Town::id);
        boolean[] townTouched = {false};

        ActionResult result = applyActionOn(
                player,
                townData,
                townId,
                payload.letterId(),
                payload.accept(),
                LetterRegistry.INSTANCE::get,
                (def, sourceTown) -> {
                    townTouched[0] = sourceTown.isPresent();
                    for (LetterAcceptListener listener : ACCEPT_LISTENERS) {
                        listener.onLetterAccepted(player, def, sourceTown);
                    }
                },
                (def, sourceTown) -> {
                    townTouched[0] = sourceTown.isPresent();
                    for (LetterRejectListener listener : REJECT_LISTENERS) {
                        listener.onLetterRejected(player, def, sourceTown);
                    }
                });

        if (townTouched[0]) {
            syncTownMailboxForLevel(player.level());
        }
        return result;
    }

    public static SendResult sendLetter(ServerPlayer player, Identifier letterId) {
        Optional<LetterDefinition> defOpt = LetterRegistry.INSTANCE.get(letterId);
        if (defOpt.isEmpty()) {
            return SendResult.UNKNOWN_LETTER;
        }
        LetterDefinition def = defOpt.get();
        if (def.townLetter()) {
            TownSavedData townData = TownSavedData.get(player.level());
            Optional<Town> closest = townData.findClosest(player.blockPosition());
            if (closest.isEmpty()) {
                return SendResult.NO_TOWN_IN_RANGE;
            }
            townData.addLetter(closest.get().id(), letterId);
            syncTownMailboxForLevel(player.level());
            return SendResult.SENT_TOWN;
        }
        PlayerLetters.add(player, letterId);
        return SendResult.SENT_PLAYER;
    }

    public static ClearResult clearLetters(ServerPlayer player) {
        int personalCleared = PlayerLetters.clear(player);
        TownSavedData townData = TownSavedData.get(player.level());
        Optional<Town> closest = townData.findClosest(player.blockPosition());
        int townCleared = 0;
        if (closest.isPresent()) {
            UUID townId = closest.get().id();
            townCleared = townData.getLetters(townId).size();
            if (townData.clearLetters(townId)) {
                syncTownMailboxForLevel(player.level());
            }
        }
        return new ClearResult(personalCleared, townCleared, closest.isPresent());
    }

    public static List<Identifier> listTownLetters(ServerPlayer player) {
        TownSavedData townData = TownSavedData.get(player.level());
        Optional<Town> closest = townData.findClosest(player.blockPosition());
        if (closest.isEmpty()) {
            return List.of();
        }
        return new ArrayList<>(townData.getLetters(closest.get().id()).keySet());
    }

    public static Optional<Town> closestTown(ServerPlayer player) {
        return TownSavedData.get(player.level()).findClosest(player.blockPosition());
    }

    private static void onNewDay(NewDayEvent event) {
        MinecraftServer server = event.getServer();
        CalendarDate today = event.getCurrentDate();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            PlayerLetters.advanceDay(player, today, LetterRegistry.INSTANCE::get);
        }
        for (ServerLevel level : server.getAllLevels()) {
            TownSavedData townData = TownSavedData.get(level);
            if (advanceTownsDay(townData, today, LetterRegistry.INSTANCE::get)) {
                syncTownMailboxForLevel(level);
            }
        }
    }

    private static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            syncTownMailbox(player, true);
        }
    }

    private static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            syncTownMailbox(player, true);
        }
    }

    private static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            syncTownMailbox(player, true);
        }
    }

    private static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        LAST_SENT_TOWN_UNREAD.remove(event.getEntity().getUUID());
    }

    private static void onServerTick(ServerTickEvent.Post event) {
        if (++tickCounter < TOWN_SYNC_INTERVAL_TICKS) {
            return;
        }
        tickCounter = 0;
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            syncTownMailbox(player, false);
        }
    }

    private static void onServerStopped(ServerStoppedEvent event) {
        LAST_SENT_TOWN_UNREAD.clear();
        tickCounter = 0;
    }

    private static void syncTownMailboxForLevel(ServerLevel level) {
        for (ServerPlayer player : level.players()) {
            syncTownMailbox(player, true);
        }
    }

    private static void syncTownMailbox(ServerPlayer player, boolean force) {
        TownSavedData townData = TownSavedData.get(player.level());
        boolean hasTownUnread = townData.findClosest(player.blockPosition())
                .map(town -> hasRegisteredLetters(townData.getLetters(town.id()), LetterRegistry.INSTANCE::get))
                .orElse(false);
        Boolean previous = LAST_SENT_TOWN_UNREAD.put(player.getUUID(), hasTownUnread);
        if (force || previous == null || previous != hasTownUnread) {
            KnowledgeNetwork.sendSyncTownMailbox(player, hasTownUnread);
        }
    }
}
