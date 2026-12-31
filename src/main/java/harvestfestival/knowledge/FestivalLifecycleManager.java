package harvestfestival.knowledge;

import harvestfestival.buildings.BuildingFestivalGrounds;
import harvestfestival.calendar.CalendarDate;
import harvestfestival.calendar.FestivalData;
import harvestfestival.calendar.FestivalDefinition;
import harvestfestival.calendar.FestivalRegistry;
import harvestfestival.calendar.NewDayEvent;
import harvestfestival.core.HfCore;
import harvestfestival.player.PlayerTracking;
import harvestfestival.town.Town;
import harvestfestival.town.TownFestivalData;
import harvestfestival.town.TownSavedData;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Coordinates per-town festival lifecycle: eve invitation letter delivery, acceptance scheduling,
 * note learning, NewDayEvent transitions, and per-town festival ground overlay swapping.
 */
public final class FestivalLifecycleManager {
    public static final Identifier NEW_YEARS_EVE_ID =
            Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "new_years_eve");

    private FestivalLifecycleManager() {}

    public static void registerEvents() {
        LetterService.addAcceptListener(FestivalLifecycleManager::onLetterAccepted);
        // Run after LetterService.onNewDay (NORMAL) so a New Year's letter delivered on Winter 30
        // (with festival season=spring) is not immediately expired during the same NewDayEvent pass.
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, FestivalLifecycleManager::onNewDay);
    }

    /** Handles accepting a festival invitation letter: teaches its note and schedules it in the town. */
    public static void onLetterAccepted(ServerPlayer player, LetterDefinition letter, Optional<UUID> sourceTown) {
        if (player == null || letter == null || letter.festival().isEmpty()) {
            return;
        }
        Identifier festivalId = letter.festival().get().id();
        Optional<FestivalDefinition> defOpt = FestivalRegistry.INSTANCE.get(festivalId);
        if (defOpt.isEmpty()) {
            return;
        }
        FestivalDefinition def = defOpt.get();
        def.note().ifPresent(noteId -> PlayerTracking.learnNote(player, noteId));

        TownSavedData townData = TownSavedData.get(player.level());
        Optional<UUID> townIdOpt = sourceTown != null && sourceTown.isPresent()
                ? sourceTown
                : townData.findClosest(player.blockPosition()).map(Town::id);
        if (townIdOpt.isEmpty()) {
            return;
        }
        townData.scheduleFestival(townIdOpt.get(), def.id(), def.length());
        player.sendSystemMessage(Component.translatable(
                "harvestfestival.festival.scheduled",
                Component.translatable(def.nameKey())));
    }

    /** Pure check returning the eve festival eligible for letter delivery to {@code town} on {@code date}. */
    public static Optional<FestivalDefinition> findEligibleEveFestival(
            Town town,
            CalendarDate date,
            Function<CalendarDate, Optional<FestivalDefinition>> byLetterDate) {
        if (town == null || date == null || !town.hasBuiltBuilding(BuildingFestivalGrounds.FESTIVALS_BUILDING_ID)) {
            return Optional.empty();
        }
        Optional<FestivalDefinition> candidate = byLetterDate.apply(date);
        if (candidate.isEmpty()) {
            return Optional.empty();
        }
        FestivalDefinition def = candidate.get();
        if (!def.playable()) {
            return Optional.empty();
        }
        if (def.requiresBuilding().isPresent() && !town.hasBuiltBuilding(def.requiresBuilding().get())) {
            return Optional.empty();
        }
        return Optional.of(def);
    }

    /**
     * Pure state + mailbox transition for one town on a new day.
     * Returns the previous and next active festival IDs (for overlay swap / announcement) when changed.
     */
    public static DayTransition advanceTownStateAndLetters(
            TownSavedData townData,
            Town town,
            CalendarDate yesterday,
            CalendarDate today,
            Function<CalendarDate, Optional<FestivalDefinition>> byLetterDate) {
        TownFestivalData prev = townData.getFestivalData(town.id());
        TownFestivalData next = prev.advanceDay(today.day(), NEW_YEARS_EVE_ID);
        if (!next.equals(prev)) {
            townData.setFestivalData(town.id(), next);
        }

        boolean lettersChanged = false;
        Optional<FestivalDefinition> newEve = findEligibleEveFestival(town, today, byLetterDate);
        if (newEve.isPresent()) {
            Optional<FestivalDefinition> oldEve = findEligibleEveFestival(town, yesterday, byLetterDate);
            if (!newEve.equals(oldEve)) {
                if (oldEve.isPresent()) {
                    lettersChanged |= townData.removeLetter(town.id(), oldEve.get().id());
                }
                lettersChanged |= townData.addLetter(town.id(), newEve.get().id());
            }
        }
        return new DayTransition(prev.activeFestival(), next.activeFestival(), lettersChanged);
    }

    public record DayTransition(
            Optional<Identifier> previousActive,
            Optional<Identifier> currentActive,
            boolean lettersChanged) {
        public boolean festivalChanged() {
            return !previousActive.equals(currentActive);
        }
    }

    private static void onNewDay(NewDayEvent event) {
        MinecraftServer server = event.getServer();
        CalendarDate yesterday = event.getPreviousDate();
        CalendarDate today = event.getCurrentDate();
        Optional<FestivalDefinition> override = FestivalData.getOverride(server);

        for (ServerLevel level : server.getAllLevels()) {
            TownSavedData townData = TownSavedData.get(level);
            if (townData.all().isEmpty()) {
                continue;
            }
            boolean anyLettersChanged = false;
            for (Town town : townData.all()) {
                DayTransition transition = advanceTownStateAndLetters(
                        townData, town, yesterday, today, FestivalRegistry.INSTANCE::findByLetterDate);
                if (transition.lettersChanged()) {
                    anyLettersChanged = true;
                }
                if (override.isEmpty() && transition.festivalChanged()) {
                    Optional<FestivalDefinition> prevDef =
                            transition.previousActive().flatMap(FestivalRegistry.INSTANCE::get);
                    Optional<FestivalDefinition> currDef =
                            transition.currentActive().flatMap(FestivalRegistry.INSTANCE::get);
                    BuildingFestivalGrounds.swapTownFestivalOverlay(level, town, prevDef, currDef);
                    Optional<Component> announcement = FestivalData.festivalAnnouncement(currDef);
                    if (announcement.isPresent()) {
                        Component message = announcement.get();
                        for (ServerPlayer player : level.players()) {
                            player.sendSystemMessage(message);
                        }
                    }
                }
            }
            if (anyLettersChanged) {
                LetterService.syncTownMailboxForLevel(level);
            }
        }
    }
}
