package harvestfestival.buildings;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/** Per-dimension persistent FIFO queue of progressive building construction jobs. */
public final class BuildingQueueSavedData extends SavedData {
    public static final Codec<BuildingQueueSavedData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            BuildingConstructionJob.CODEC.listOf().optionalFieldOf("jobs", List.of())
                    .forGetter(data -> List.copyOf(data.jobs))
    ).apply(instance, BuildingQueueSavedData::new));

    public static final SavedDataType<BuildingQueueSavedData> TYPE = new SavedDataType<>(
            Identifier.parse("harvestfestival:building_queue"),
            BuildingQueueSavedData::new,
            CODEC);

    private final List<BuildingConstructionJob> jobs = new ArrayList<>();

    public BuildingQueueSavedData() {}

    BuildingQueueSavedData(List<BuildingConstructionJob> loaded) {
        if (loaded != null) {
            this.jobs.addAll(loaded);
        }
    }

    public static BuildingQueueSavedData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(TYPE);
    }

    public List<BuildingConstructionJob> all() {
        return List.copyOf(jobs);
    }

    public List<BuildingConstructionJob> jobsForTown(UUID townId) {
        if (townId == null) {
            return List.of();
        }
        return jobs.stream().filter(job -> townId.equals(job.townId())).toList();
    }

    public Optional<BuildingConstructionJob> currentJob(UUID townId) {
        if (townId == null) {
            return Optional.empty();
        }
        for (BuildingConstructionJob job : jobs) {
            if (townId.equals(job.townId())) {
                return Optional.of(job);
            }
        }
        return Optional.empty();
    }

    public boolean hasActiveJob(UUID townId) {
        return currentJob(townId).isPresent();
    }

    public boolean isBuildingInProgress(UUID townId, Identifier buildingId) {
        if (townId == null || buildingId == null) {
            return false;
        }
        for (BuildingConstructionJob job : jobs) {
            if (townId.equals(job.townId()) && buildingId.equals(job.buildingId())) {
                return true;
            }
        }
        return false;
    }

    public boolean enqueue(BuildingConstructionJob job) {
        if (job == null || job.isFinished()) {
            return false;
        }
        for (BuildingConstructionJob existing : jobs) {
            if (existing.townId().equals(job.townId())
                    && existing.buildingId().equals(job.buildingId())
                    && existing.origin().equals(job.origin())) {
                return false;
            }
        }
        jobs.add(job);
        setDirty();
        return true;
    }

    public boolean updateCurrentJob(UUID townId, BuildingConstructionJob updated) {
        if (townId == null || updated == null) {
            return false;
        }
        for (int i = 0; i < jobs.size(); i++) {
            BuildingConstructionJob current = jobs.get(i);
            if (townId.equals(current.townId())) {
                if (updated.isFinished()) {
                    jobs.remove(i);
                } else {
                    jobs.set(i, updated);
                }
                setDirty();
                return true;
            }
        }
        return false;
    }

    public boolean completeCurrentJob(UUID townId) {
        if (townId == null) {
            return false;
        }
        for (int i = 0; i < jobs.size(); i++) {
            if (townId.equals(jobs.get(i).townId())) {
                jobs.remove(i);
                setDirty();
                return true;
            }
        }
        return false;
    }

    public boolean removeJobsForBuilding(UUID townId, Identifier buildingId, BlockPos origin) {
        if (townId == null || buildingId == null) {
            return false;
        }
        boolean removed = jobs.removeIf(job ->
                townId.equals(job.townId())
                        && buildingId.equals(job.buildingId())
                        && (origin == null || origin.equals(job.origin())));
        if (removed) {
            setDirty();
        }
        return removed;
    }
}
