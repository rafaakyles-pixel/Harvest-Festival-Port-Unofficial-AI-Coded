package harvestfestival.npcs;

import harvestfestival.calendar.NewDayEvent;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Tracks which daily greetings or festival lines each player has already heard from each NPC today. */
public final class NpcDailyDialogueTracker {
    public static final NpcDailyDialogueTracker SERVER = new NpcDailyDialogueTracker();

    private record PlayerNpcKey(UUID playerId, Identifier npcId) {}

    private final Map<PlayerNpcKey, Set<String>> spokenByPair = new ConcurrentHashMap<>();

    public NpcDailyDialogueTracker() {}

    public List<String> remaining(UUID playerId, Identifier npcId, List<String> eligibleKeys) {
        Objects.requireNonNull(playerId, "playerId");
        Objects.requireNonNull(npcId, "npcId");
        if (eligibleKeys == null || eligibleKeys.isEmpty()) {
            return List.of();
        }
        Set<String> spoken = spokenByPair.get(new PlayerNpcKey(playerId, npcId));
        return eligibleKeys.stream()
                .filter(key -> key != null && !key.isEmpty())
                .distinct()
                .filter(key -> spoken == null || !spoken.contains(key))
                .toList();
    }

    public boolean hasUnused(UUID playerId, Identifier npcId, List<String> eligibleKeys) {
        return !remaining(playerId, npcId, eligibleKeys).isEmpty();
    }

    public Optional<String> selectAndMark(
            UUID playerId, Identifier npcId, List<String> eligibleKeys, RandomSource random) {
        Objects.requireNonNull(random, "random");
        List<String> candidates = remaining(playerId, npcId, eligibleKeys);
        if (candidates.isEmpty()) {
            return Optional.empty();
        }
        String chosen = candidates.get(random.nextInt(candidates.size()));
        spokenByPair.computeIfAbsent(new PlayerNpcKey(playerId, npcId), k -> ConcurrentHashMap.newKeySet())
                .add(chosen);
        return Optional.of(chosen);
    }

    public boolean isSpoken(UUID playerId, Identifier npcId, String dialogueKey) {
        Objects.requireNonNull(playerId, "playerId");
        Objects.requireNonNull(npcId, "npcId");
        if (dialogueKey == null || dialogueKey.isEmpty()) {
            return false;
        }
        Set<String> spoken = spokenByPair.get(new PlayerNpcKey(playerId, npcId));
        return spoken != null && spoken.contains(dialogueKey);
    }

    public int spokenCount(UUID playerId, Identifier npcId) {
        Objects.requireNonNull(playerId, "playerId");
        Objects.requireNonNull(npcId, "npcId");
        Set<String> spoken = spokenByPair.get(new PlayerNpcKey(playerId, npcId));
        return spoken == null ? 0 : spoken.size();
    }

    public void resetAll() {
        spokenByPair.clear();
    }

    public static void onNewDay(NewDayEvent event) {
        SERVER.resetAll();
    }

    public static void onServerStopped(ServerStoppedEvent event) {
        SERVER.resetAll();
    }
}
