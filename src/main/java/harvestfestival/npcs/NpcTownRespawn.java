package harvestfestival.npcs;

import harvestfestival.calendar.NewDayEvent;
import harvestfestival.town.Town;
import harvestfestival.town.TownAnchor;
import harvestfestival.town.TownSavedData;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;

/** Handles town inhabitant deduplication and daily respawn of missing/dead town NPCs. */
public final class NpcTownRespawn {
    private static final int MAX_RESPAWN_ATTEMPTS = 64;

    private NpcTownRespawn() {}

    public static boolean isDuplicateInhabitant(
            Identifier npcId,
            UUID candidateUuid,
            Town town,
            Predicate<UUID> isLivingLoaded) {
        if (npcId == null || town == null || HfNpcEntity.isInvulnerableNpc(npcId)) {
            return false;
        }
        Optional<UUID> existing = town.inhabitantUuid(npcId);
        if (existing.isEmpty()) {
            return false;
        }
        UUID existingUuid = existing.get();
        if (existingUuid.equals(candidateUuid)) {
            return false;
        }
        return isLivingLoaded.test(existingUuid);
    }

    public static List<Identifier> selectInhabitantsToRespawn(Town town, Predicate<UUID> isLivingLoaded) {
        if (town == null) {
            return List.of();
        }
        List<Identifier> result = new ArrayList<>();
        for (var entry : town.inhabitants().entrySet()) {
            Identifier npcId = entry.getKey();
            if (HfNpcEntity.isInvulnerableNpc(npcId)) {
                continue;
            }
            Optional<UUID> existing = entry.getValue();
            if (existing.isEmpty() || !isLivingLoaded.test(existing.get())) {
                result.add(npcId);
            }
        }
        result.sort(Comparator.comparing(Identifier::toString));
        return List.copyOf(result);
    }

    public static BlockPos resolveRespawnPos(Town town, NpcDefinition def) {
        if (town == null) {
            return BlockPos.ZERO;
        }
        if (def == null) {
            return town.center();
        }
        return def.schedule()
                .flatMap(NpcSchedule::defaultTarget)
                .map(NpcSchedule.Target::location)
                .flatMap(town::anchorPos)
                .orElse(town.center());
    }

    public static Optional<Direction> resolveRespawnFacing(Town town, NpcDefinition def) {
        if (town == null || def == null) {
            return Optional.empty();
        }
        return def.schedule()
                .flatMap(NpcSchedule::defaultTarget)
                .map(NpcSchedule.Target::location)
                .flatMap(town::anchor)
                .map(TownAnchor::facing);
    }

    public static Optional<HfNpcEntity> findLivingInhabitant(ServerLevel level, Town town, Identifier npcId) {
        if (level == null || town == null || npcId == null) {
            return Optional.empty();
        }
        Optional<UUID> uuidOpt = town.inhabitantUuid(npcId);
        if (uuidOpt.isEmpty()) {
            return Optional.empty();
        }
        Entity entity = level.getEntity(uuidOpt.get());
        if (entity instanceof HfNpcEntity npc && npc.isAlive() && !npc.isRemoved() && npcId.equals(npc.getNpcId())) {
            return Optional.of(npc);
        }
        return Optional.empty();
    }

    public static Optional<HfNpcEntity> spawnInhabitantAt(
            ServerLevel level,
            TownSavedData townData,
            Town town,
            Identifier npcId,
            BlockPos preferredPos,
            Optional<Direction> preferredFacing) {
        if (level == null || townData == null || town == null || npcId == null) {
            return Optional.empty();
        }
        Optional<NpcDefinition> defOpt = NpcRegistry.INSTANCE.get(npcId);
        if (defOpt.isEmpty()) {
            townData.ensureInhabitant(town.id(), npcId);
            return Optional.empty();
        }
        HfNpcEntity entity = NpcContent.NPC.get().create(level, EntitySpawnReason.EVENT);
        if (entity == null) {
            townData.ensureInhabitant(town.id(), npcId);
            return Optional.empty();
        }
        entity.setNpcId(npcId.toString());
        entity.setTownId(town.id());

        BlockPos base = (preferredPos != null && level.isLoaded(preferredPos)) ? preferredPos : town.center();
        BlockPos spawnPos = findSafeSpawnPos(level, entity, base);
        entity.setPos(spawnPos.getX() + 0.5D, spawnPos.getY(), spawnPos.getZ() + 0.5D);
        preferredFacing.ifPresent(facing -> {
            float yaw = facing.toYRot();
            entity.setYRot(yaw);
            entity.setYHeadRot(yaw);
            entity.setYBodyRot(yaw);
        });
        if (level.addFreshEntity(entity)) {
            townData.registerInhabitant(town.id(), npcId, entity.getUUID());
            return Optional.of(entity);
        }
        townData.ensureInhabitant(town.id(), npcId);
        return Optional.empty();
    }

    static boolean isLivingNpcLoaded(ServerLevel level, UUID entityUuid) {
        return isLivingNpcLoaded(level, entityUuid, null);
    }

    static boolean isLivingNpcLoaded(ServerLevel level, UUID entityUuid, Identifier expectedNpcId) {
        if (level == null || entityUuid == null) {
            return false;
        }
        Entity entity = level.getEntity(entityUuid);
        if (!(entity instanceof HfNpcEntity npc) || !npc.isAlive() || npc.isRemoved()) {
            return false;
        }
        return expectedNpcId == null || expectedNpcId.equals(npc.getNpcId());
    }

    public static void onNewDay(NewDayEvent event) {
        for (ServerLevel level : event.getServer().getAllLevels()) {
            TownSavedData townData = TownSavedData.get(level);
            for (Town town : List.copyOf(townData.all())) {
                if (!level.isLoaded(town.center())) {
                    continue;
                }
                townData.removeInhabitant(town.id(), HfNpcEntity.GODDESS_ID);
                Town currentTown = townData.findById(town.id()).orElse(town);
                List<Identifier> toRespawn = selectInhabitantsToRespawn(
                        currentTown,
                        uuid -> isLivingNpcLoaded(level, uuid));
                for (Identifier npcId : toRespawn) {
                    respawnInhabitant(level, townData, currentTown, npcId);
                }
            }
        }
    }

    private static void respawnInhabitant(
            ServerLevel level,
            TownSavedData townData,
            Town town,
            Identifier npcId) {
        Optional<NpcDefinition> defOpt = NpcRegistry.INSTANCE.get(npcId);
        if (defOpt.isEmpty()) {
            return;
        }
        NpcDefinition def = defOpt.get();
        HfNpcEntity entity = NpcContent.NPC.get().create(level, EntitySpawnReason.EVENT);
        if (entity == null) {
            return;
        }
        entity.setNpcId(npcId.toString());
        entity.setTownId(town.id());

        BlockPos anchorBase = resolveRespawnPos(town, def);
        BlockPos base = level.isLoaded(anchorBase) ? anchorBase : town.center();
        BlockPos spawnPos = findSafeSpawnPos(level, entity, base);
        entity.setPos(spawnPos.getX() + 0.5D, spawnPos.getY(), spawnPos.getZ() + 0.5D);
        resolveRespawnFacing(town, def).ifPresent(facing -> {
            float yaw = facing.toYRot();
            entity.setYRot(yaw);
            entity.setYHeadRot(yaw);
            entity.setYBodyRot(yaw);
        });
        if (level.addFreshEntity(entity)) {
            townData.registerInhabitant(town.id(), npcId, entity.getUUID());
        }
    }

    private static BlockPos findSafeSpawnPos(ServerLevel level, HfNpcEntity entity, BlockPos base) {
        if (isFreeAt(level, entity, base)) {
            return base;
        }
        BlockPos above = base.above();
        if (isFreeAt(level, entity, above)) {
            return above;
        }
        RandomSource random = level.getRandom();
        for (int i = 0; i < MAX_RESPAWN_ATTEMPTS; i++) {
            BlockPos candidate = base.offset(
                    random.nextInt(16) - 8,
                    random.nextInt(8),
                    random.nextInt(16) - 8);
            if (isFreeAt(level, entity, candidate)) {
                return candidate;
            }
        }
        return base;
    }

    private static boolean isFreeAt(ServerLevel level, HfNpcEntity entity, BlockPos pos) {
        if (!level.isLoaded(pos)) {
            return false;
        }
        entity.setPos(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D);
        return level.noCollision(entity);
    }
}
