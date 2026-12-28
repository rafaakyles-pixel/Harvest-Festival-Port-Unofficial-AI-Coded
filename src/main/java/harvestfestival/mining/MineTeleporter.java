package harvestfestival.mining;

import harvestfestival.calendar.Season;
import harvestfestival.calendar.SeasonService;
import harvestfestival.town.Town;
import harvestfestival.town.TownAnchor;
import harvestfestival.town.TownBuildingRecord;
import harvestfestival.town.TownSavedData;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Portal, internal floor-block, escape rope, and /hf mine teleportation logic. */
public final class MineTeleporter {
    public static final int INTERNAL_COOLDOWN_TICKS = 100;
    public static final int LIVING_COOLDOWN_TICKS = 150;
    public static final int OTHER_COOLDOWN_TICKS = 20;

    private MineTeleporter() {}

    public static void preloadChunks(ServerLevel mineLevel, int mineId, int floor) {
        MineSavedData data = MineSavedData.get(mineLevel);
        Optional<BlockPos> saved = data.getPortal(mineId, floor);
        if (saved.isPresent() && MineMath.getFloor(saved.get()) == floor) {
            preloadAroundChunk(mineLevel, saved.get().getX() >> 4, saved.get().getZ() >> 4);
            return;
        }
        int sectionX = Math.floorDiv(floor - 1, MineMath.MAX_FLOORS);
        int xStart = sectionX * MineMath.CHUNK_BOUNDARY;
        int zStart = mineId * MineMath.CHUNK_BOUNDARY;
        ChunkGenerator generator = mineLevel.getChunkSource().getGenerator();
        Season season = SeasonService.get().getSeason(mineLevel);
        MineLayoutGenerator.SectionColumn column = generator instanceof MineChunkGenerator mineGen
                ? mineGen.getOrGenerateSection(mineLevel.getSeed(), sectionX, mineId, season)
                : MineLayoutGenerator.generateColumn(mineLevel.getSeed(), sectionX, mineId, season);
        int floorY = MineMath.portalBaseYForFloor(floor) - 1;
        MineLayoutGenerator.FloorLayout layout = column.floorByChunkY(floorY);
        if (layout.hasPortal()) {
            int portalChunkX = xStart + (layout.portalX() >> 4);
            int portalChunkZ = zStart + (layout.portalZ() >> 4);
            preloadAroundChunk(mineLevel, portalChunkX, portalChunkZ);
            return;
        }
        for (int x = xStart; x < xStart + MineMath.CHUNK_BOUNDARY; x++) {
            for (int z = zStart; z < zStart + MineMath.CHUNK_BOUNDARY; z++) {
                mineLevel.getChunk(x, z, ChunkStatus.FULL, true);
            }
        }
    }

    private static void preloadAroundChunk(ServerLevel level, int cx, int cz) {
        int[][] offsets = {{0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (int[] off : offsets) {
            level.getChunk(cx + off[0], cz + off[1], ChunkStatus.FULL, true);
        }
    }

    /** Resolves and caches the portal centre for {@code (mineId, floor)} (fixes MineManager.java:172 saving toCheck). */
    public static BlockPos resolveMinePortalCenter(ServerLevel mineLevel, int mineId, int floor) {
        MineSavedData data = MineSavedData.get(mineLevel);
        Optional<BlockPos> saved = data.getPortal(mineId, floor);
        if (saved.isPresent() && MineMath.getFloor(saved.get()) == floor) {
            return saved.get();
        }
        BlockPos found = scanForPortalCenter(mineId, floor, pos -> mineLevel.getBlockState(pos));
        if (found != null) {
            data.setPortal(mineId, floor, found);
            return found;
        }
        // Defensive fallback if an extreme seed had no portal wall+air pair in the 10x10 section
        BlockPos fallbackCenter = new BlockPos(
                MineMath.sectionChunkXStart(floor) * 16 + 8,
                MineMath.portalBaseYForFloor(floor),
                MineMath.sectionChunkZStart(mineId) * 16 + 8);
        carveFallbackPortalRoom(mineLevel, fallbackCenter, floor == 1);
        data.setPortal(mineId, floor, fallbackCenter);
        return fallbackCenter;
    }

    static @Nullable BlockPos scanForPortalCenter(
            int mineId, int floor, Function<BlockPos, BlockState> stateLookup) {
        int startX = MineMath.sectionChunkXStart(floor) * 16;
        int startZ = MineMath.sectionChunkZStart(mineId) * 16;
        int y = MineMath.portalBaseYForFloor(floor);
        MinePortalBlock portalBlock = MiningContent.MINE_PORTAL.get();
        for (int x = 0; x < MineMath.SECTION_SIZE; x++) {
            for (int z = 0; z < MineMath.SECTION_SIZE; z++) {
                BlockPos toCheck = new BlockPos(startX + x, y, startZ + z);
                BlockState state = stateLookup.apply(toCheck);
                if (state.is(portalBlock)) {
                    return toCheck;
                }
            }
        }
        return null;
    }

    private static void carveFallbackPortalRoom(ServerLevel level, BlockPos center, boolean exitPortal) {
        BlockState dirt = MiningContent.MINE_DIRT.get().defaultBlockState();
        BlockState wall = MiningContent.MINE_STONE.get().defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                level.setBlock(center.offset(dx, -1, dz), dirt, Block.UPDATE_CLIENTS);
                for (int dy = 0; dy <= 2; dy++) {
                    level.setBlock(center.offset(dx, dy, dz), air, Block.UPDATE_CLIENTS);
                }
            }
        }
        // Natural stone frame around the 1x2 vertical portal
        level.setBlock(center.offset(-1, 0, 0), wall, Block.UPDATE_CLIENTS);
        level.setBlock(center.offset(-1, 1, 0), wall, Block.UPDATE_CLIENTS);
        level.setBlock(center.offset(0, 0, -1), wall, Block.UPDATE_CLIENTS);
        level.setBlock(center.offset(0, 1, -1), wall, Block.UPDATE_CLIENTS);
        level.setBlock(center.offset(0, 0, 1), wall, Block.UPDATE_CLIENTS);
        level.setBlock(center.offset(0, 1, 1), wall, Block.UPDATE_CLIENTS);
        level.setBlock(center.offset(0, 2, -1), wall, Block.UPDATE_CLIENTS);
        level.setBlock(center.offset(0, 2, 0), wall, Block.UPDATE_CLIENTS);
        level.setBlock(center.offset(0, 2, 1), wall, Block.UPDATE_CLIENTS);

        BlockState portalState = MiningContent.MINE_PORTAL.get().defaultBlockState()
                .setValue(MinePortalBlock.KIND, exitPortal ? MinePortalBlock.PortalKind.EXIT : MinePortalBlock.PortalKind.INTERNAL)
                .setValue(MinePortalBlock.AXIS, Direction.Axis.Z);
        level.setBlock(center, portalState, Block.UPDATE_CLIENTS);
        level.setBlock(center.above(), portalState, Block.UPDATE_CLIENTS);
    }

    public record SpawnPlacement(BlockPos pos, float yRot) {}

    public static SpawnPlacement findSafeMineSpawn(ServerLevel mineLevel, BlockPos portalCenter) {
        BlockState portalState = mineLevel.getBlockState(portalCenter);
        if (portalState.is(MiningContent.MINE_PORTAL.get())) {
            boolean isAxisX = portalState.getValue(MinePortalBlock.AXIS) == Direction.Axis.X;
            for (int distance = 2; distance < 9; distance++) {
                SpawnPlacement hit = tryDistance(mineLevel, portalCenter, isAxisX, distance);
                if (hit != null) {
                    return hit;
                }
            }
            SpawnPlacement adjacent = tryDistance(mineLevel, portalCenter, isAxisX, 1);
            if (adjacent != null) {
                return adjacent;
            }
        }
        return new SpawnPlacement(portalCenter, 0.0F);
    }

    private static @Nullable SpawnPlacement tryDistance(
            ServerLevel mineLevel, BlockPos portalCenter, boolean isAxisX, int distance) {
        if (isAxisX) {
            BlockPos north = portalCenter.north(distance);
            if (isStandable(mineLevel, north)) {
                return new SpawnPlacement(north, 180.0F);
            }
            BlockPos south = portalCenter.south(distance);
            if (isStandable(mineLevel, south)) {
                return new SpawnPlacement(south, 0.0F);
            }
        } else {
            BlockPos east = portalCenter.east(distance);
            if (isStandable(mineLevel, east)) {
                return new SpawnPlacement(east, 270.0F);
            }
            BlockPos west = portalCenter.west(distance);
            if (isStandable(mineLevel, west)) {
                return new SpawnPlacement(west, 90.0F);
            }
        }
        return null;
    }

    private static boolean isStandable(ServerLevel level, BlockPos pos) {
        return isPassable(level, pos) && isPassable(level, pos.above());
    }

    private static boolean isPassable(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.isAir() || state.getCollisionShape(level, pos).isEmpty();
    }

    private static BlockPos ensureOverworldStandable(ServerLevel overworld, BlockPos target) {
        if (isStandable(overworld, target)) {
            return target;
        }
        for (int dy = 1; dy <= 4; dy++) {
            BlockPos above = target.above(dy);
            if (isStandable(overworld, above)) {
                return above;
            }
        }
        return target;
    }

    public static @Nullable TeleportTransition createMineTransition(
            ServerLevel currentLevel, Entity entity, BlockPos entryPos) {
        MinecraftServer server = currentLevel.getServer();
        ServerLevel overworld = server.overworld();
        int mineId = TownSavedData.get(overworld).getMineIdForBuilding(entryPos, MiningDimension.MINING_HILL_ID);
        if (mineId < 0) {
            return null;
        }
        return createMineTransitionById(server, entity, mineId);
    }

    public static @Nullable TeleportTransition createMineTransitionById(
            MinecraftServer server, Entity entity, int mineId) {
        ServerLevel mineLevel = server.getLevel(MiningDimension.DIMENSION);
        if (mineLevel == null) {
            return null;
        }
        preloadChunks(mineLevel, mineId, 1);
        MineSavedData.get(mineLevel).onTeleportToMine(mineLevel, mineId);
        BlockPos portalCenter = resolveMinePortalCenter(mineLevel, mineId, 1);
        SpawnPlacement placement = findSafeMineSpawn(mineLevel, portalCenter);
        int cooldown = entity instanceof LivingEntity ? LIVING_COOLDOWN_TICKS : OTHER_COOLDOWN_TICKS;
        return new TeleportTransition(
                mineLevel,
                new Vec3(placement.pos().getX() + 0.5D, placement.pos().getY() + 0.1D, placement.pos().getZ() + 0.5D),
                Vec3.ZERO,
                placement.yRot(),
                entity.getXRot(),
                target -> {
                    target.setPortalCooldown(cooldown);
                    TeleportTransition.PLACE_PORTAL_TICKET.onTransition(target);
                    if (target instanceof ServerPlayer sp) {
                        sp.sendSystemMessage(Component.translatable("harvestfestival.mine.format", 1), true);
                    }
                });
    }

    public static @Nullable TeleportTransition createInternalTransition(
            ServerLevel mineLevel, Entity entity, BlockPos entryPos) {
        int mineId = MineMath.getMineId(entryPos);
        int floor = MineMath.getFloor(entryPos);
        int newFloor = MineMath.isTopPortalFloor(floor) ? floor - 1 : floor + 1;
        if (newFloor < 1) {
            return null;
        }
        preloadChunks(mineLevel, mineId, newFloor);
        MineSavedData.get(mineLevel).onTeleportToMine(mineLevel, mineId);
        BlockPos portalCenter = resolveMinePortalCenter(mineLevel, mineId, newFloor);
        SpawnPlacement placement = findSafeMineSpawn(mineLevel, portalCenter);
        return new TeleportTransition(
                mineLevel,
                new Vec3(placement.pos().getX() + 0.5D, placement.pos().getY() + 0.1D, placement.pos().getZ() + 0.5D),
                Vec3.ZERO,
                placement.yRot(),
                entity.getXRot(),
                target -> {
                    target.setPortalCooldown(INTERNAL_COOLDOWN_TICKS);
                    if (target instanceof ServerPlayer sp) {
                        sp.sendSystemMessage(Component.translatable("harvestfestival.mine.format", newFloor), true);
                    }
                });
    }

    public static @Nullable TeleportTransition createOverworldTransition(ServerLevel currentLevel, Entity entity) {
        ServerLevel overworld = currentLevel.getServer().overworld();
        int mineId = MineMath.getMineId(entity.blockPosition());
        Optional<Town> townOpt = TownSavedData.get(overworld).findTownByMineId(mineId);

        BlockPos targetPos;
        float yaw = entity.getYRot();
        if (townOpt.isPresent()) {
            Town town = townOpt.get();
            Optional<TownBuildingRecord> hillOpt = town.building(MiningDimension.MINING_HILL_ID);
            if (hillOpt.isPresent()) {
                Rotation rotation = hillOpt.get().rotation();
                Optional<TownAnchor> frontAnchor = town.anchor(MiningDimension.MINE_FRONT_ANCHOR);
                if (frontAnchor.isPresent()) {
                    targetPos = MineMath.overworldReturnPos(frontAnchor.get().pos(), rotation);
                } else {
                    targetPos = MineMath.overworldReturnPosFromOrigin(hillOpt.get().origin(), rotation);
                }
                yaw = MineMath.overworldReturnYaw(rotation);
            } else {
                targetPos = town.center();
            }
        } else {
            targetPos = overworld.getRespawnData().pos();
        }

        BlockPos safePos = ensureOverworldStandable(overworld, targetPos);
        int cooldown = entity instanceof LivingEntity ? LIVING_COOLDOWN_TICKS : OTHER_COOLDOWN_TICKS;
        float finalYaw = yaw;
        return new TeleportTransition(
                overworld,
                new Vec3(safePos.getX() + 0.5D, safePos.getY() + 0.1D, safePos.getZ() + 0.5D),
                Vec3.ZERO,
                finalYaw,
                entity.getXRot(),
                target -> {
                    target.setPortalCooldown(cooldown);
                    TeleportTransition.PLACE_PORTAL_TICKET.onTransition(target);
                    if (target instanceof ServerPlayer sp) {
                        sp.sendSystemMessage(Component.translatable("harvestfestival.mine.format", 1), true);
                    }
                });
    }

    public static boolean teleportToMine(Entity entity, int mineId) {
        if (!(entity.level() instanceof ServerLevel serverLevel)) {
            return false;
        }
        TeleportTransition transition = createMineTransitionById(serverLevel.getServer(), entity, mineId);
        if (transition == null) {
            return false;
        }
        return entity.teleport(transition) != null;
    }

    public static boolean teleportToOverworld(Entity entity) {
        if (!(entity.level() instanceof ServerLevel serverLevel)) {
            return false;
        }
        TeleportTransition transition = createOverworldTransition(serverLevel, entity);
        if (transition == null) {
            return false;
        }
        return entity.teleport(transition) != null;
    }
}
