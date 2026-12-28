package harvestfestival.mining;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jspecify.annotations.Nullable;

/**
 * Server-side manual elevator selection and ride countdown manager (no static world leaks,
 * no per-player EventBus listeners). Cleaned up on logout, dimension change, and server stop.
 */
public final class MineElevatorManager {
    public static final int MIN_COUNTDOWN_TICKS = 60;
    public static final int MAX_COUNTDOWN_TICKS = 600;
    public static final int TICKS_PER_FLOOR = 5;
    public static final int WARN_INTERVAL_TICKS = 20;
    private static final long UNLINKED_NOTICE_COOLDOWN_TICKS = 60L;

    public record ActiveRide(BlockPos originBase, BlockPos twinBase, int remainingTicks) {}

    public enum RideOutcome {
        CONTINUE,
        WARN_SECONDS,
        COMPLETE,
        CANCEL
    }

    public record StepResult(RideOutcome outcome, int remainingTicks, int warnSeconds) {}

    private static final Map<UUID, BlockPos> SELECTIONS = new HashMap<>();
    private static final Map<UUID, ActiveRide> ACTIVE_RIDES = new HashMap<>();
    private static final Map<UUID, Long> LAST_UNLINKED_NOTICE = new HashMap<>();

    private MineElevatorManager() {}

    /** Exact countdown formula matching {@code TeleportPlayer}: {@code clamp(5 * |floor1 - floor2|, 60, 600)}. */
    public static int countdownTicks(int floor1, int floor2) {
        return Math.clamp(TICKS_PER_FLOOR * Math.abs(floor1 - floor2), MIN_COUNTDOWN_TICKS, MAX_COUNTDOWN_TICKS);
    }

    /** Player yaw facing outward from the elevator wall ({@code SOUTH=0, WEST=90, NORTH=180, EAST=270}). */
    public static float elevatorExitYaw(Direction facing) {
        return (facing == null ? Direction.NORTH : facing).toYRot();
    }

    public static boolean isBoxInsideElevator(AABB box, BlockPos originBase) {
        int minX = Mth.floor(box.minX + 0.001D);
        int maxX = Mth.floor(box.maxX - 0.001D);
        int minY = Mth.floor(box.minY + 0.001D);
        int maxY = Mth.floor(box.maxY - 0.001D);
        int minZ = Mth.floor(box.minZ + 0.001D);
        int maxZ = Mth.floor(box.maxZ - 0.001D);
        int ex = originBase.getX();
        int ez = originBase.getZ();
        int eyBottom = originBase.getY();
        int eyTop = eyBottom + 1;
        return ex >= minX && ex <= maxX
                && ez >= minZ && ez <= maxZ
                && ((eyBottom >= minY && eyBottom <= maxY) || (eyTop >= minY && eyTop <= maxY));
    }

    public static StepResult stepRide(ActiveRide ride, boolean stillInside) {
        if (!stillInside) {
            return new StepResult(RideOutcome.CANCEL, 0, 0);
        }
        int next = ride.remainingTicks() - 1;
        if (next <= 0) {
            return new StepResult(RideOutcome.COMPLETE, 0, 0);
        }
        if (next % WARN_INTERVAL_TICKS == 0) {
            return new StepResult(RideOutcome.WARN_SECONDS, next, next / WARN_INTERVAL_TICKS);
        }
        return new StepResult(RideOutcome.CONTINUE, next, 0);
    }

    public static @Nullable BlockPos getSelection(UUID playerId) {
        return SELECTIONS.get(playerId);
    }

    public static void setSelection(UUID playerId, BlockPos pos) {
        SELECTIONS.put(playerId, pos.immutable());
    }

    public static void clearSelection(UUID playerId) {
        SELECTIONS.remove(playerId);
    }

    public static @Nullable ActiveRide getActiveRide(UUID playerId) {
        return ACTIVE_RIDES.get(playerId);
    }

    public static int activeRideCount() {
        return ACTIVE_RIDES.size();
    }

    public static int selectionCount() {
        return SELECTIONS.size();
    }

    public static void notifyUnlinkedThrottled(ServerPlayer player, long gameTime) {
        UUID id = player.getUUID();
        Long last = LAST_UNLINKED_NOTICE.get(id);
        if (last == null || gameTime - last >= UNLINKED_NOTICE_COOLDOWN_TICKS || gameTime < last) {
            LAST_UNLINKED_NOTICE.put(id, gameTime);
            player.sendSystemMessage(Component.translatable("harvestfestival.elevator.link"));
        }
    }

    public static void enterLinkedElevator(
            ServerLevel level, ServerPlayer player, BlockPos originBase, BlockPos twinBase) {
        UUID id = player.getUUID();
        ActiveRide existing = ACTIVE_RIDES.get(id);
        if (existing != null && existing.originBase().equals(originBase) && existing.twinBase().equals(twinBase)) {
            return;
        }
        int ticks = countdownTicks(MineMath.getFloor(originBase), MineMath.getFloor(twinBase));
        ACTIVE_RIDES.put(id, new ActiveRide(originBase.immutable(), twinBase.immutable(), ticks));
    }

    public static void clearPlayer(UUID playerId) {
        SELECTIONS.remove(playerId);
        ACTIVE_RIDES.remove(playerId);
        LAST_UNLINKED_NOTICE.remove(playerId);
    }

    public static void clearAll() {
        SELECTIONS.clear();
        ACTIVE_RIDES.clear();
        LAST_UNLINKED_NOTICE.clear();
    }

    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        clearPlayer(event.getEntity().getUUID());
    }

    public static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        clearPlayer(event.getEntity().getUUID());
    }

    public static void onServerStopped(ServerStoppedEvent event) {
        clearAll();
    }

    public static void onServerTick(ServerTickEvent.Post event) {
        if (ACTIVE_RIDES.isEmpty()) {
            return;
        }
        MinecraftServer server = event.getServer();
        List<Map.Entry<UUID, ActiveRide>> snapshot = new ArrayList<>(ACTIVE_RIDES.entrySet());
        for (Map.Entry<UUID, ActiveRide> entry : snapshot) {
            UUID playerId = entry.getKey();
            ActiveRide ride = entry.getValue();
            ServerPlayer player = server.getPlayerList().getPlayer(playerId);
            if (player == null || !player.isAlive() || !MiningDimension.isMine(player.level())) {
                ACTIVE_RIDES.remove(playerId);
                continue;
            }
            ServerLevel mineLevel = player.level();
            boolean validOrigin = mineLevel.getBlockEntity(ride.originBase()) instanceof MineElevatorBlockEntity originBe
                    && ride.twinBase().equals(originBe.getTwin());
            boolean inside = validOrigin && isBoxInsideElevator(player.getBoundingBox(), ride.originBase());
            StepResult result = stepRide(ride, inside);
            switch (result.outcome()) {
                case CANCEL -> ACTIVE_RIDES.remove(playerId);
                case CONTINUE -> ACTIVE_RIDES.put(playerId, new ActiveRide(ride.originBase(), ride.twinBase(), result.remainingTicks()));
                case WARN_SECONDS -> {
                    ACTIVE_RIDES.put(playerId, new ActiveRide(ride.originBase(), ride.twinBase(), result.remainingTicks()));
                    player.sendSystemMessage(Component.translatable("harvestfestival.elevator.wait", result.warnSeconds()));
                }
                case COMPLETE -> {
                    ACTIVE_RIDES.remove(playerId);
                    BlockPos twin = ride.twinBase();
                    mineLevel.getChunk(twin.getX() >> 4, twin.getZ() >> 4, ChunkStatus.FULL, true);
                    if (mineLevel.getBlockEntity(twin) instanceof MineElevatorBlockEntity twinBe) {
                        Direction targetFacing = twinBe.getFacing();
                        BlockPos dest = twin.relative(targetFacing);
                        float yaw = elevatorExitYaw(targetFacing);
                        player.teleportTo(
                                mineLevel,
                                dest.getX() + 0.5D,
                                dest.getY() + 0.1D,
                                dest.getZ() + 0.5D,
                                Set.of(),
                                yaw,
                                player.getXRot(),
                                false);
                        player.sendSystemMessage(Component.translatable("harvestfestival.elevator.done"));
                        player.sendSystemMessage(
                                Component.translatable("harvestfestival.mine.format", MineMath.getFloor(twin)), true);
                    }
                }
            }
        }
    }
}
