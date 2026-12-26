package harvestfestival.npcs;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.Strictness;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.JsonOps;
import harvestfestival.core.HfCore;
import harvestfestival.calendar.BirthdayDate;
import harvestfestival.calendar.CalendarDate;
import harvestfestival.calendar.Season;
import harvestfestival.calendar.Weather;
import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.RandomSource;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.neoforge.event.AddServerReloadListenersEvent;

/** Reloadable datapack registry for NPC definitions and their dialogue entries. */
public final class NpcRegistry extends SimplePreparableReloadListener<Map<Identifier, NpcDefinition>> {
    public static final NpcRegistry INSTANCE = new NpcRegistry();
    public static final String TIBERIUS_FIRST_KEY = "harvestfestival.npc.tiberius.first";
    public static final String TIBERIUS_TIME_KEY = "harvestfestival.npc.tiberius.time";
    public static final String GENERIC_SHOP_FESTIVAL_CLOSED_KEY = "harvestfestival.npc.shop.closed_festival";
    private static final String DIRECTORY = "npcs";

    public record CalendarDialogue(String key, int yearsPassed) {}
    private static final Gson JSON = new GsonBuilder().setStrictness(Strictness.STRICT).create();
    private volatile Map<Identifier, NpcDefinition> active = Map.of();

    private NpcRegistry() {}

    public static void register(AddServerReloadListenersEvent event) {
        event.addListener(Identifier.fromNamespaceAndPath(HfCore.MOD_ID, DIRECTORY), INSTANCE);
    }

    @Override
    protected Map<Identifier, NpcDefinition> prepare(ResourceManager manager, ProfilerFiller profiler) {
        return read(manager.listResources(DIRECTORY, id -> id.getNamespace().equals(HfCore.MOD_ID)
                && id.getPath().endsWith(".json")), message -> LogUtils.getLogger().warn(message));
    }

    static Map<Identifier, NpcDefinition> read(Map<Identifier, Resource> resources, Consumer<String> warn) {
        Map<Identifier, NpcDefinition> loaded = new HashMap<>();
        for (var entry : resources.entrySet()) {
            try (var reader = entry.getValue().openAsReader()) {
                var json = JSON.fromJson(reader, JsonObject.class);
                if (json == null) throw new IllegalArgumentException("empty JSON");
                var def = NpcDefinition.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
                loaded.put(def.id(), def);
            } catch (IOException | RuntimeException ex) {
                warn.accept("Ignoring NPC definition " + entry.getKey() + ": " + ex.getMessage());
            }
        }
        return Map.copyOf(loaded);
    }

    @Override
    protected void apply(Map<Identifier, NpcDefinition> definitions, ResourceManager manager, ProfilerFiller profiler) {
        active = Map.copyOf(definitions);
    }

    public Optional<NpcDefinition> get(Identifier id) {
        return Optional.ofNullable(active.get(id));
    }

    public Set<Identifier> ids() {
        return active.keySet();
    }

    public boolean isMarriageCandidate(Identifier npcId) {
        return get(npcId).map(NpcDefinition::marriageCandidate).orElse(false);
    }

    public static List<String> availableGreetings(NpcDefinition npc, Predicate<Identifier> completedQuests) {
        return availableGreetings(npc, Optional.empty(), Optional.empty(), completedQuests);
    }

    public static List<String> availableGreetings(
            NpcDefinition npc,
            Optional<Season> season,
            Optional<Weather> weather,
            Predicate<Identifier> completedQuests) {
        return npc.dialogues().stream()
                .filter(entry -> entry.isSelectable(completedQuests, season, weather))
                .filter(entry -> "greeting".equals(entry.type()))
                .map(NpcDefinition.DialogueEntry::key)
                .distinct()
                .toList();
    }

    public static Optional<String> selectGreeting(NpcDefinition npc, RandomSource random) {
        return selectGreeting(npc, random, id -> false);
    }

    public static Optional<String> selectGreeting(
            NpcDefinition npc, RandomSource random, Predicate<Identifier> completedQuests) {
        List<String> candidates = availableGreetings(npc, completedQuests);
        if (candidates.isEmpty()) return Optional.empty();
        return Optional.of(candidates.get(random.nextInt(candidates.size())));
    }

    public static List<String> availableFestivalDialogues(
            NpcDefinition npc, Identifier festivalId, Predicate<Identifier> completedQuests) {
        return availableFestivalDialogues(npc, festivalId, Optional.empty(), Optional.empty(), completedQuests);
    }

    public static List<String> availableFestivalDialogues(
            NpcDefinition npc,
            Identifier festivalId,
            Optional<Season> season,
            Optional<Weather> weather,
            Predicate<Identifier> completedQuests) {
        if (festivalId == null) {
            return List.of();
        }
        return npc.dialogues().stream()
                .filter(entry -> entry.isSelectable(completedQuests, season, weather))
                .filter(entry -> "festival".equals(entry.type()))
                .filter(entry -> entry.festival().map(festivalId::equals).orElse(false))
                .map(NpcDefinition.DialogueEntry::key)
                .distinct()
                .toList();
    }

    public static Optional<String> selectFestivalDialogue(
            NpcDefinition npc, Identifier festivalId, RandomSource random) {
        return selectFestivalDialogue(npc, festivalId, random, id -> false);
    }

    public static Optional<String> selectFestivalDialogue(
            NpcDefinition npc, Identifier festivalId, RandomSource random, Predicate<Identifier> completedQuests) {
        List<String> candidates = availableFestivalDialogues(npc, festivalId, completedQuests);
        if (candidates.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(candidates.get(random.nextInt(candidates.size())));
    }

    public static List<String> eligibleDailyDialogues(
            NpcDefinition npc, Optional<Identifier> activeFestivalId, Predicate<Identifier> completedQuests) {
        return eligibleDailyDialogues(npc, activeFestivalId, Optional.empty(), Optional.empty(), completedQuests);
    }

    public static List<String> eligibleDailyDialogues(
            NpcDefinition npc,
            Optional<Identifier> activeFestivalId,
            Optional<Season> season,
            Optional<Weather> weather,
            Predicate<Identifier> completedQuests) {
        if (activeFestivalId.isPresent()) {
            List<String> festivalDialogues = availableFestivalDialogues(
                    npc, activeFestivalId.get(), season, weather, completedQuests);
            if (!festivalDialogues.isEmpty()) {
                return festivalDialogues;
            }
        }
        return availableGreetings(npc, season, weather, completedQuests);
    }

    public static Optional<String> selectWeatherDialogue(NpcDefinition npc, Weather tomorrow, RandomSource random) {
        String targetWeather = tomorrow.getSerializedName();
        List<NpcDefinition.DialogueEntry> candidates = npc.dialogues().stream()
                .filter(NpcDefinition.DialogueEntry::isAvailable)
                .filter(entry -> "weather_tomorrow".equals(entry.type()))
                .filter(entry -> entry.weather().map(targetWeather::equals).orElse(false))
                .toList();
        if (candidates.isEmpty()) return Optional.empty();
        return Optional.of(candidates.get(random.nextInt(candidates.size())).key());
    }

    /** Computes whole years elapsed since the player's year-1 birthday, returning 0 if unset or not yet reached. */
    public static int yearsSinceBirthday(Optional<BirthdayDate> birthday, CalendarDate today) {
        if (birthday.isEmpty()) {
            return 0;
        }
        BirthdayDate date = birthday.get();
        int daysPerSeason = today.daysPerSeason();
        CalendarDate firstBirthday = CalendarDate.of(date.dayFor(daysPerSeason), date.season(), 1, daysPerSeason);
        long daysSince = today.elapsedDays() - firstBirthday.elapsedDays();
        if (daysSince <= 0) {
            return 0;
        }
        return (int) Math.min(Integer.MAX_VALUE, daysSince / today.daysPerYear());
    }

    public static Optional<CalendarDialogue> selectCalendarDialogue(
            NpcDefinition npc, Optional<BirthdayDate> birthday, CalendarDate today) {
        int years = yearsSinceBirthday(birthday, today);
        String targetKey = years <= 0 ? TIBERIUS_FIRST_KEY : TIBERIUS_TIME_KEY;
        boolean available = npc.dialogues().stream()
                .filter(NpcDefinition.DialogueEntry::isAvailable)
                .anyMatch(entry -> "info_time".equals(entry.type()) && targetKey.equals(entry.key()));
        return available ? Optional.of(new CalendarDialogue(targetKey, years)) : Optional.empty();
    }

    public static String selectGiftDialogue(NpcDefinition npc, String suffix) {
        String specificKey = npc.id().getNamespace() + ".npc." + npc.id().getPath() + ".gift." + suffix;
        boolean hasSpecific = npc.dialogues().stream()
                .filter(NpcDefinition.DialogueEntry::isAvailable)
                .anyMatch(entry -> "gift".equals(entry.type()) && specificKey.equals(entry.key()));
        if (hasSpecific) {
            return specificKey;
        }
        return "harvestfestival.npc.generic." + npc.age().name().toLowerCase(Locale.ROOT) + ".gift." + suffix;
    }

    public static Optional<String> selectMarriageDialogue(NpcDefinition npc, boolean accepted) {
        String targetKey = npc.id().getNamespace() + ".npc." + npc.id().getPath()
                + ".marriage." + (accepted ? "accept" : "reject");
        boolean available = npc.dialogues().stream()
                .filter(NpcDefinition.DialogueEntry::isAvailable)
                .anyMatch(entry -> "marriage".equals(entry.type()) && targetKey.equals(entry.key()));
        return available ? Optional.of(targetKey) : Optional.empty();
    }

    public static Optional<String> selectShopDialogue(NpcDefinition npc) {
        return selectShopDialogue(npc, id -> false);
    }

    public static Optional<String> selectShopDialogue(NpcDefinition npc, Predicate<Identifier> completedQuests) {
        List<NpcDefinition.DialogueEntry> candidates = npc.dialogues().stream()
                .filter(entry -> entry.isSelectable(completedQuests))
                .filter(entry -> "shop".equals(entry.type()))
                .toList();
        if (candidates.isEmpty()) {
            return Optional.empty();
        }
        for (NpcDefinition.DialogueEntry candidate : candidates) {
            if (candidate.requiresQuest().isPresent()) {
                return Optional.of(candidate.key());
            }
        }
        for (NpcDefinition.DialogueEntry candidate : candidates) {
            if (candidate.key().endsWith(".shop")) {
                return Optional.of(candidate.key());
            }
        }
        return Optional.of(candidates.getFirst().key());
    }

    public static String selectShopFestivalClosedDialogue(
            NpcDefinition npc, Predicate<Identifier> completedQuests) {
        return npc.dialogues().stream()
                .filter(entry -> entry.isSelectable(completedQuests))
                .filter(entry -> "shop_festival_closed".equals(entry.type()))
                .map(NpcDefinition.DialogueEntry::key)
                .findFirst()
                .orElse(GENERIC_SHOP_FESTIVAL_CLOSED_KEY);
    }
}
