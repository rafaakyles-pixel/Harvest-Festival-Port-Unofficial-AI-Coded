package harvestfestival.animals;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.chicken.ChickenSoundVariant;
import net.minecraft.world.entity.animal.chicken.ChickenSoundVariants;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Non-mixin head-carrying state for managed poultry.
 * <p>
 * Minecraft 26.2 rejects {@code Entity.startRiding(player)} because {@code EntityTypes.PLAYER}
 * is registered with {@code .noSave()} ({@code canSerialize() == false}).
 */
public final class CarriedPoultry {
    private static final double HEAD_CLEARANCE = 0.02D;
    private static final long DISMOUNT_GRACE_TICKS = 2L;

    private record CarriedEntry(int poultryId, long pickupGameTime) {}

    private static final Map<UUID, CarriedEntry> SERVER_CARRIED = new ConcurrentHashMap<>();
    private static final Map<Integer, Integer> CLIENT_CARRIED = new ConcurrentHashMap<>();

    private CarriedPoultry() {}

    public static boolean isCarrying(@Nullable Player player) {
        if (player == null) {
            return false;
        }
        return player.level().isClientSide()
                ? CLIENT_CARRIED.containsKey(player.getId())
                : SERVER_CARRIED.containsKey(player.getUUID());
    }

    public static boolean isCarried(@Nullable Entity entity) {
        if (entity == null) {
            return false;
        }
        int id = entity.getId();
        if (entity.level().isClientSide()) {
            return CLIENT_CARRIED.containsValue(id);
        }
        for (CarriedEntry entry : SERVER_CARRIED.values()) {
            if (entry.poultryId() == id) {
                return true;
            }
        }
        return false;
    }

    public static boolean tryPickup(ServerPlayer player, Animal poultry) {
        if (player == null || poultry == null || isCarrying(player) || isCarried(poultry)) {
            return false;
        }
        if (!poultry.isAlive() || !AnimalContent.isManaged(poultry)) {
            return false;
        }
        if (!AnimalContent.getStats(poultry).species().isPoultry()) {
            return false;
        }
        SERVER_CARRIED.put(player.getUUID(), new CarriedEntry(poultry.getId(), player.level().getGameTime()));
        poultry.setInvulnerable(true);
        poultry.setNoGravity(true);
        poultry.noPhysics = true;
        poultry.getNavigation().stop();
        poultry.fallDistance = 0.0D;
        snapToHead(player, poultry, false);
        AnimalNetwork.syncCarriedPoultry(player, poultry.getId());
        return true;
    }

    public static boolean dismount(ServerPlayer player, @Nullable Vec3 targetPos, boolean grantLove) {
        if (player == null) {
            return false;
        }
        CarriedEntry entry = SERVER_CARRIED.get(player.getUUID());
        if (entry == null) {
            return false;
        }
        if (grantLove && player.level().getGameTime() - entry.pickupGameTime() < DISMOUNT_GRACE_TICKS) {
            return false;
        }
        SERVER_CARRIED.remove(player.getUUID(), entry);

        Entity entity = player.level().getEntity(entry.poultryId());
        if (entity instanceof Animal poultry) {
            restorePhysics(poultry);
            Vec3 look = player.getLookAngle();
            Vec3 drop = targetPos != null
                    ? targetPos
                    : new Vec3(player.getX() + look.x * 1.1D, player.getY() + 0.1D, player.getZ() + look.z * 1.1D);
            poultry.setPos(drop.x, drop.y, drop.z);
            poultry.setDeltaMovement(look.x * 0.15D, 0.1D, look.z * 0.15D);
            // Snap client to ground BEFORE happiness hearts arrive so hearts appear on the ground chicken.
            AnimalNetwork.syncCarriedPoultry(player, -1, Optional.of(drop));
            if (grantLove && AnimalContent.isManaged(poultry)) {
                AnimalStats stats = AnimalContent.getStats(poultry);
                AnimalStats.ActionOutcome outcome = stats.dismount();
                if (outcome.changed()) {
                    AnimalContent.setStats(poultry, outcome.stats());
                    AnimalNetwork.syncToTracking(poultry, outcome.stats());
                    if (outcome.happinessDelta() != 0) {
                        AnimalNetwork.broadcastHappiness(poultry, outcome.happinessDelta());
                    }
                    AnimalEvents.learnCareNotes(player, stats.species());
                    playChickenSound(poultry);
                }
            }
        } else {
            AnimalNetwork.syncCarriedPoultry(player, -1, Optional.empty());
        }
        return true;
    }

    public static void tickServer(MinecraftServer server) {
        if (SERVER_CARRIED.isEmpty()) {
            return;
        }
        List<Map.Entry<UUID, CarriedEntry>> entries = new ArrayList<>(SERVER_CARRIED.entrySet());
        for (Map.Entry<UUID, CarriedEntry> mapEntry : entries) {
            UUID playerId = mapEntry.getKey();
            CarriedEntry entry = mapEntry.getValue();
            ServerPlayer player = server.getPlayerList().getPlayer(playerId);
            if (player == null || !player.isAlive()) {
                SERVER_CARRIED.remove(playerId, entry);
                continue;
            }
            Entity entity = player.level().getEntity(entry.poultryId());
            if (!(entity instanceof Animal poultry) || !poultry.isAlive() || poultry.level() != player.level()) {
                SERVER_CARRIED.remove(playerId, entry);
                if (entity instanceof Animal stale) {
                    restorePhysics(stale);
                }
                AnimalNetwork.syncCarriedPoultry(player, -1);
                continue;
            }
            poultry.getNavigation().stop();
            poultry.fallDistance = 0.0D;
            snapToHead(player, poultry, false);
        }
    }

    public static void syncToViewer(ServerPlayer viewer, ServerPlayer carrier) {
        if (viewer == null || carrier == null) {
            return;
        }
        CarriedEntry entry = SERVER_CARRIED.get(carrier.getUUID());
        if (entry != null) {
            AnimalNetwork.syncCarriedPoultryToPlayer(viewer, carrier.getId(), entry.poultryId());
        }
    }

    public static void clearServer() {
        SERVER_CARRIED.clear();
    }

    public static void applyClientSync(int playerEntityId, int poultryEntityId, @Nullable Level level) {
        applyClientSync(playerEntityId, poultryEntityId, Optional.empty(), level);
    }

    public static void applyClientSync(
            int playerEntityId, int poultryEntityId, Optional<Vec3> dropPos, @Nullable Level level) {
        Integer previous = poultryEntityId < 0
                ? CLIENT_CARRIED.remove(playerEntityId)
                : CLIENT_CARRIED.put(playerEntityId, poultryEntityId);
        if (level != null && previous != null && previous != poultryEntityId) {
            Entity oldEntity = level.getEntity(previous);
            if (oldEntity != null) {
                oldEntity.noPhysics = false;
                if (poultryEntityId < 0 && dropPos != null && dropPos.isPresent()) {
                    Vec3 pos = dropPos.get();
                    oldEntity.setPos(pos.x, pos.y, pos.z);
                    oldEntity.xo = pos.x;
                    oldEntity.yo = pos.y;
                    oldEntity.zo = pos.z;
                }
            }
        }
    }

    public static void tickClient(@Nullable Level level) {
        if (level == null) {
            CLIENT_CARRIED.clear();
            return;
        }
        if (CLIENT_CARRIED.isEmpty()) {
            return;
        }
        for (Map.Entry<Integer, Integer> entry : new ArrayList<>(CLIENT_CARRIED.entrySet())) {
            Entity carrier = level.getEntity(entry.getKey());
            Entity passenger = level.getEntity(entry.getValue());
            if (!(carrier instanceof Player player) || !player.isAlive()) {
                continue;
            }
            if (!(passenger instanceof Animal poultry) || !poultry.isAlive()) {
                continue;
            }
            poultry.noPhysics = true;
            snapToHead(player, poultry, true);
        }
    }

    public static void clearClient() {
        CLIENT_CARRIED.clear();
    }

    @Nullable
    public static Integer getClientCarriedId(int playerEntityId) {
        return CLIENT_CARRIED.get(playerEntityId);
    }

    private static void snapToHead(Player player, Animal poultry, boolean syncPrevious) {
        double x = player.getX();
        double y = player.getY() + player.getBbHeight() + HEAD_CLEARANCE;
        double z = player.getZ();
        poultry.setPos(x, y, z);
        poultry.setDeltaMovement(Vec3.ZERO);
        float yaw = player.getYRot();
        poultry.setYRot(yaw);
        poultry.yBodyRot = player.yBodyRot;
        poultry.yHeadRot = player.yHeadRot;
        if (syncPrevious) {
            poultry.xo = x;
            poultry.yo = y;
            poultry.zo = z;
            poultry.yRotO = yaw;
            poultry.yBodyRotO = player.yBodyRotO;
            poultry.yHeadRotO = player.yHeadRotO;
        }
    }

    private static void restorePhysics(Animal poultry) {
        poultry.setNoGravity(false);
        poultry.setInvulnerable(false);
        poultry.noPhysics = false;
        poultry.fallDistance = 0.0D;
    }

    private static void playChickenSound(Animal poultry) {
        ChickenSoundVariant variant = SoundEvents.CHICKEN_SOUNDS.get(ChickenSoundVariants.SoundSet.CLASSIC);
        SoundEvent sound = (poultry.isBaby() ? variant.babySounds() : variant.adultSounds()).ambientSound().value();
        poultry.level().playSound(null, poultry.blockPosition(), sound, SoundSource.NEUTRAL, 1.0F, 1.0F);
    }
}
