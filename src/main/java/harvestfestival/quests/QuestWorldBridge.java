package harvestfestival.quests;

import harvestfestival.calendar.Season;
import harvestfestival.core.HfCore;
import harvestfestival.core.SizeableSize;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/** Decoupled bridge connecting harvestfestival.quests to town, crops, tools, and mine dimensions. */
public interface QuestWorldBridge {
    enum DailyQuestType {
        COLLECT_MATERIALS("collect_materials", 1, Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "yulif")),
        COLLECT_CROPS("collect_crops", 1, Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "katlin")),
        SLAY("slay", 3, Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "brandon"));

        private final String id;
        private final int daysBetween;
        private final Identifier npcId;

        DailyQuestType(String id, int daysBetween, Identifier npcId) {
            this.id = id;
            this.daysBetween = daysBetween;
            this.npcId = npcId;
        }

        public String id() {
            return id;
        }

        public int daysBetween() {
            return daysBetween;
        }

        public Identifier npcId() {
            return npcId;
        }

        public static Optional<DailyQuestType> fromId(String raw) {
            if (raw == null || raw.isEmpty()) {
                return Optional.empty();
            }
            for (DailyQuestType type : values()) {
                if (type.id.equals(raw)) {
                    return Optional.of(type);
                }
            }
            return Optional.empty();
        }
    }

    record DailyQuestInstance(
            DailyQuestType type,
            int targetAmount,
            int progress,
            boolean wood,
            boolean silver,
            String targetId,
            long generatedDay
    ) {
        public DailyQuestInstance {
            if (type == null) {
                throw new IllegalArgumentException("DailyQuestType is required");
            }
            targetAmount = Math.max(0, targetAmount);
            progress = Math.max(0, Math.min(progress, targetAmount));
            targetId = targetId == null ? "" : targetId;
        }

        public boolean isReady() {
            return targetAmount > 0 && progress >= targetAmount;
        }

        public DailyQuestInstance withProgress(int nextProgress) {
            return new DailyQuestInstance(type, targetAmount, nextProgress, wood, silver, targetId, generatedDay);
        }
    }

    record TownBoardState(
            Optional<DailyQuestInstance> offered,
            List<DailyQuestInstance> active,
            Map<DailyQuestType, Long> lastCompletedDay
    ) {
        public static final TownBoardState EMPTY = new TownBoardState(Optional.empty(), List.of(), Map.of());

        public TownBoardState {
            offered = offered == null ? Optional.empty() : offered;
            active = (active == null || active.isEmpty()) ? List.of() : List.copyOf(active);
            if (lastCompletedDay == null || lastCompletedDay.isEmpty()) {
                lastCompletedDay = Map.of();
            } else {
                var copy = new EnumMap<DailyQuestType, Long>(DailyQuestType.class);
                for (var entry : lastCompletedDay.entrySet()) {
                    if (entry.getKey() != null && entry.getValue() != null) {
                        copy.put(entry.getKey(), entry.getValue());
                    }
                }
                lastCompletedDay = copy.isEmpty() ? Map.of() : Map.copyOf(copy);
            }
        }

        public boolean hasOffer() {
            return offered.isPresent();
        }

        public Optional<DailyQuestInstance> activeOf(DailyQuestType type) {
            for (DailyQuestInstance instance : active) {
                if (instance.type() == type) {
                    return Optional.of(instance);
                }
            }
            return Optional.empty();
        }

        public boolean isOnCooldown(DailyQuestType type, long today) {
            Long lastDay = lastCompletedDay.get(type);
            if (lastDay == null) {
                return false;
            }
            return (today - lastDay) < type.daysBetween();
        }

        public TownBoardState withAccepted() {
            if (offered.isEmpty()) {
                return this;
            }
            DailyQuestInstance offer = offered.get();
            if (activeOf(offer.type()).isPresent()) {
                return new TownBoardState(Optional.empty(), active, lastCompletedDay);
            }
            List<DailyQuestInstance> nextActive = new ArrayList<>(active.size() + 1);
            nextActive.addAll(active);
            nextActive.add(offer.withProgress(0));
            return new TownBoardState(Optional.empty(), nextActive, lastCompletedDay);
        }

        public TownBoardState withIncrementedSlay(Identifier mobId) {
            if (mobId == null || active.isEmpty()) {
                return this;
            }
            String expected = mobId.toString();
            boolean changed = false;
            List<DailyQuestInstance> nextActive = new ArrayList<>(active.size());
            for (DailyQuestInstance instance : active) {
                if (instance.type() == DailyQuestType.SLAY
                        && expected.equals(instance.targetId())
                        && instance.progress() < instance.targetAmount()) {
                    nextActive.add(instance.withProgress(instance.progress() + 1));
                    changed = true;
                } else {
                    nextActive.add(instance);
                }
            }
            return changed ? new TownBoardState(offered, nextActive, lastCompletedDay) : this;
        }

        public TownBoardState withCompleted(DailyQuestType type, long today) {
            List<DailyQuestInstance> nextActive = new ArrayList<>(active.size());
            boolean removed = false;
            for (DailyQuestInstance instance : active) {
                if (instance.type() == type) {
                    removed = true;
                } else {
                    nextActive.add(instance);
                }
            }
            if (!removed) {
                return this;
            }
            var nextCompleted = new EnumMap<DailyQuestType, Long>(DailyQuestType.class);
            nextCompleted.putAll(lastCompletedDay);
            nextCompleted.put(type, today);
            return new TownBoardState(offered, nextActive, nextCompleted);
        }

        public boolean isEmpty() {
            return offered.isEmpty() && active.isEmpty() && lastCompletedDay.isEmpty();
        }
    }

    record TownRef(ServerLevel level, UUID townId) {}

    Optional<TownRef> resolveTown(ServerLevel level, BlockPos pos);

    List<UUID> allTownIds(ServerLevel level);

    boolean townHasInhabitant(ServerLevel level, UUID townId, Identifier npcId);

    boolean townHasAllBuiltBuildings(ServerLevel level, UUID townId, List<Identifier> buildingIds);

    TownBoardState getTownBoardState(ServerLevel level, UUID townId);

    void setTownBoardState(ServerLevel level, UUID townId, TownBoardState state);

    List<Identifier> collectableCropsForSeason(Season season);

    List<Identifier> shippableCropsForSeason(Season season);

    ItemStack createToolReward(boolean wood, boolean silver);

    default Set<Identifier> townInhabitants(ServerLevel level, UUID townId) {
        return Set.of();
    }

    default Optional<BlockPos> resolveParkOffset(ServerLevel level, UUID townId, BlockPos localOffset) {
        return Optional.empty();
    }

    enum ContestSpecies {
        CHICKEN("chicken"),
        COW("cow"),
        SHEEP("sheep");

        private final String id;

        ContestSpecies(String id) {
            this.id = id;
        }

        public String id() {
            return id;
        }
    }

    record ContestAnimalSnapshot(
            UUID entityId,
            String displayName,
            int happiness,
            boolean livestock,
            boolean hasEaten,
            boolean hadTreat,
            boolean isClean,
            boolean beenLoved,
            boolean isSick) {}

    default void markTownFestivalCompleted(ServerLevel level, UUID townId) {}

    default Optional<ContestAnimalSnapshot> findClosestManagedAnimal(
            ServerLevel level,
            BlockPos center,
            double radius,
            ContestSpecies species,
            @Nullable UUID preferOwner,
            Set<UUID> excludedIds) {
        return Optional.empty();
    }

    default Optional<ContestAnimalSnapshot> inspectManagedAnimal(
            ServerLevel level, UUID entityId, ContestSpecies species) {
        return Optional.empty();
    }

    default Optional<UUID> spawnTemporaryContestAnimal(
            ServerLevel level, BlockPos pos, ContestSpecies species, String customName, int randomHappiness) {
        return Optional.empty();
    }

    default void discardContestEntity(ServerLevel level, UUID entityId) {}

    default void rewardContestAnimal(
            ServerLevel level, UUID entityId, int happinessBonus, boolean markGolden) {}

    default ItemStack createSizeableReward(ContestSpecies species, SizeableSize size, int count) {
        return ItemStack.EMPTY;
    }

    QuestWorldBridge DEFAULT_NOOP = new QuestWorldBridge() {
        @Override
        public Optional<TownRef> resolveTown(ServerLevel level, BlockPos pos) {
            return Optional.empty();
        }

        @Override
        public List<UUID> allTownIds(ServerLevel level) {
            return List.of();
        }

        @Override
        public boolean townHasInhabitant(ServerLevel level, UUID townId, Identifier npcId) {
            return false;
        }

        @Override
        public boolean townHasAllBuiltBuildings(ServerLevel level, UUID townId, List<Identifier> buildingIds) {
            return buildingIds == null || buildingIds.isEmpty();
        }

        @Override
        public TownBoardState getTownBoardState(ServerLevel level, UUID townId) {
            return TownBoardState.EMPTY;
        }

        @Override
        public void setTownBoardState(ServerLevel level, UUID townId, TownBoardState state) {}

        @Override
        public List<Identifier> collectableCropsForSeason(Season season) {
            return List.of();
        }

        @Override
        public List<Identifier> shippableCropsForSeason(Season season) {
            return List.of();
        }

        @Override
        public ItemStack createToolReward(boolean wood, boolean silver) {
            return ItemStack.EMPTY;
        }
    };
}
