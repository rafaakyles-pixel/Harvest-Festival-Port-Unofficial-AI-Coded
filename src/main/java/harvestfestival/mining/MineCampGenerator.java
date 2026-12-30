package harvestfestival.mining;

import harvestfestival.core.HfCore;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootTable;
import org.jspecify.annotations.Nullable;

/**
 * Generates Brandon's initial camp on floor 1 of each mineId (once per mine).
 * Decoupled from {@code harvestfestival.npcs} via {@link MinerNpcSpawner}, wired in {@code HarvestFestival}.
 */
public final class MineCampGenerator {
    public static final ResourceKey<LootTable> MINER_CHEST_LOOT_TABLE = ResourceKey.create(
            Registries.LOOT_TABLE,
            Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "chests/miner"));

    public static final List<String> SIGN_LINE_KEYS = List.of(
            "harvestfestival.shop.miner",
            "harvestfestival.shop.miner.sign1",
            "harvestfestival.shop.miner.sign2",
            "harvestfestival.shop.miner.sign3");

    private static final int MAX_RANDOM_ATTEMPTS = 128;
    private static final int FALLBACK_NPC_RADIUS = 12;
    private static final int FALLBACK_PROP_RADIUS = 6;

    @FunctionalInterface
    public interface MinerNpcSpawner {
        boolean spawnMiner(ServerLevel level, BlockPos pos);
    }

    public record CampPlan(
            BlockPos brandonPos,
            Optional<BlockPos> torchPos,
            Optional<BlockPos> chestPos,
            Optional<Direction> chestFacing,
            Optional<BlockPos> signPos,
            int signRotation
    ) {}

    private MineCampGenerator() {}

    /** Protects every existing non-air block (portal, ladders, elevator, stone, dirt, ore nodes, player blocks). */
    public static boolean isProtectedMineBlock(BlockState state) {
        return state == null || !state.isAir();
    }

    public static boolean isSafeCampPos(Function<BlockPos, BlockState> stateLookup, BlockPos pos) {
        if (pos == null || stateLookup == null) {
            return false;
        }
        return !isProtectedMineBlock(stateLookup.apply(pos))
                && !isProtectedMineBlock(stateLookup.apply(pos.above()))
                && stateLookup.apply(pos.below()).is(MiningContent.MINE_DIRT.get());
    }

    public static Direction chooseChestFacing(
            Function<BlockPos, BlockState> stateLookup, BlockPos chestPos, RandomSource random) {
        if (!stateLookup.apply(chestPos.east()).isAir()) {
            return Direction.WEST;
        }
        if (!stateLookup.apply(chestPos.west()).isAir()) {
            return Direction.EAST;
        }
        if (!stateLookup.apply(chestPos.north()).isAir()) {
            return Direction.SOUTH;
        }
        if (!stateLookup.apply(chestPos.south()).isAir()) {
            return Direction.NORTH;
        }
        return Direction.Plane.HORIZONTAL.getRandomDirection(random);
    }

    public static SignText applyMinerSignText(SignText base) {
        SignText updated = base;
        for (int i = 0; i < SIGN_LINE_KEYS.size(); i++) {
            updated = updated.setMessage(i, Component.translatable(SIGN_LINE_KEYS.get(i)));
        }
        return updated;
    }

    public static Optional<CampPlan> planCamp(
            BlockPos portalCenter,
            @Nullable BlockPos preferredNpcPos,
            Function<BlockPos, BlockState> stateLookup,
            RandomSource random) {
        if (portalCenter == null || stateLookup == null || random == null) {
            return Optional.empty();
        }
        BlockPos brandonPos = resolveBrandonPos(portalCenter, preferredNpcPos, stateLookup);
        if (brandonPos == null) {
            return Optional.empty();
        }

        BlockPos torchPos = null;
        BlockPos chestPos = null;
        BlockPos signPos = null;

        for (int i = 0; i < MAX_RANDOM_ATTEMPTS; i++) {
            BlockPos candidate = brandonPos.offset(random.nextInt(7) - 3, 0, random.nextInt(7) - 3);
            if (isUsed(candidate, brandonPos, torchPos, chestPos, signPos)) {
                continue;
            }
            if (!isSafeCampPos(stateLookup, candidate)) {
                continue;
            }
            if (torchPos == null) {
                torchPos = candidate.immutable();
            } else if (chestPos == null) {
                chestPos = candidate.immutable();
            } else if (signPos == null) {
                signPos = candidate.immutable();
            }
            if (torchPos != null && chestPos != null && signPos != null) {
                break;
            }
        }

        if (torchPos == null || chestPos == null || signPos == null) {
            for (int r = 1; r <= FALLBACK_PROP_RADIUS && (torchPos == null || chestPos == null || signPos == null); r++) {
                for (int dx = -r; dx <= r && (torchPos == null || chestPos == null || signPos == null); dx++) {
                    for (int dz = -r; dz <= r && (torchPos == null || chestPos == null || signPos == null); dz++) {
                        if (Math.max(Math.abs(dx), Math.abs(dz)) != r) {
                            continue;
                        }
                        BlockPos candidate = brandonPos.offset(dx, 0, dz);
                        if (isUsed(candidate, brandonPos, torchPos, chestPos, signPos)) {
                            continue;
                        }
                        if (!isSafeCampPos(stateLookup, candidate)) {
                            continue;
                        }
                        if (torchPos == null) {
                            torchPos = candidate.immutable();
                        } else if (chestPos == null) {
                            chestPos = candidate.immutable();
                        } else if (signPos == null) {
                            signPos = candidate.immutable();
                        }
                    }
                }
            }
        }

        Optional<Direction> chestFacing = chestPos != null
                ? Optional.of(chooseChestFacing(stateLookup, chestPos, random))
                : Optional.empty();
        int signRotation = random.nextInt(16);

        return Optional.of(new CampPlan(
                brandonPos.immutable(),
                Optional.ofNullable(torchPos),
                Optional.ofNullable(chestPos),
                chestFacing,
                Optional.ofNullable(signPos),
                signRotation));
    }

    private static @Nullable BlockPos resolveBrandonPos(
            BlockPos portalCenter,
            @Nullable BlockPos preferredNpcPos,
            Function<BlockPos, BlockState> stateLookup) {
        if (preferredNpcPos != null && isSafeCampPos(stateLookup, preferredNpcPos)) {
            return preferredNpcPos;
        }
        for (int r = 1; r <= FALLBACK_NPC_RADIUS; r++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) {
                        continue;
                    }
                    BlockPos candidate = portalCenter.offset(dx, 0, dz);
                    if (isSafeCampPos(stateLookup, candidate)) {
                        return candidate;
                    }
                }
            }
        }
        return null;
    }

    private static boolean isUsed(
            BlockPos candidate,
            BlockPos brandonPos,
            @Nullable BlockPos torchPos,
            @Nullable BlockPos chestPos,
            @Nullable BlockPos signPos) {
        return candidate.equals(brandonPos)
                || candidate.equals(torchPos)
                || candidate.equals(chestPos)
                || candidate.equals(signPos);
    }

    static boolean runCampGeneration(
            MineSavedData data,
            int mineId,
            Supplier<Optional<CampPlan>> planner,
            Predicate<CampPlan> executor) {
        if (data.hasGeneratedMiner(mineId)) {
            return false;
        }
        Optional<CampPlan> planOpt = planner.get();
        if (planOpt.isEmpty()) {
            return false;
        }
        if (!executor.test(planOpt.get())) {
            return false;
        }
        data.markGeneratedMiner(mineId);
        return true;
    }

    public static boolean generateIfNeeded(ServerLevel mineLevel, int mineId, MinerNpcSpawner npcSpawner) {
        if (mineLevel == null || npcSpawner == null || !MiningDimension.isMine(mineLevel)) {
            return false;
        }
        MineSavedData data = MineSavedData.get(mineLevel);
        if (data.hasGeneratedMiner(mineId)) {
            return false;
        }
        BlockState wallFallback = MiningContent.MINE_STONE.get().defaultBlockState();
        Function<BlockPos, BlockState> stateLookup =
                pos -> mineLevel.isLoaded(pos) ? mineLevel.getBlockState(pos) : wallFallback;

        return runCampGeneration(
                data,
                mineId,
                () -> {
                    MineTeleporter.preloadChunks(mineLevel, mineId, 1);
                    BlockPos portalCenter = MineTeleporter.resolveMinePortalCenter(mineLevel, mineId, 1);
                    BlockPos preferred = MineTeleporter.findSafeMineSpawn(mineLevel, portalCenter).pos();
                    return planCamp(portalCenter, preferred, stateLookup, mineLevel.getRandom());
                },
                plan -> executePlan(mineLevel, plan, stateLookup, npcSpawner));
    }

    private static boolean executePlan(
            ServerLevel mineLevel,
            CampPlan plan,
            Function<BlockPos, BlockState> stateLookup,
            MinerNpcSpawner npcSpawner) {
        if (!isSafeCampPos(stateLookup, plan.brandonPos())) {
            return false;
        }
        if (!npcSpawner.spawnMiner(mineLevel, plan.brandonPos())) {
            return false;
        }
        if (plan.torchPos().isPresent() && isSafeCampPos(stateLookup, plan.torchPos().get())) {
            mineLevel.setBlock(plan.torchPos().get(), Blocks.TORCH.defaultBlockState(), Block.UPDATE_ALL);
        }
        if (plan.chestPos().isPresent() && isSafeCampPos(stateLookup, plan.chestPos().get())) {
            BlockPos chestPos = plan.chestPos().get();
            Direction facing = plan.chestFacing().orElse(Direction.NORTH);
            mineLevel.setBlock(
                    chestPos,
                    Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, facing),
                    Block.UPDATE_ALL);
            if (mineLevel.getBlockEntity(chestPos) instanceof RandomizableContainerBlockEntity container) {
                container.setLootTable(MINER_CHEST_LOOT_TABLE);
                container.setLootTableSeed(mineLevel.getRandom().nextLong());
            }
        }
        if (plan.signPos().isPresent() && isSafeCampPos(stateLookup, plan.signPos().get())) {
            BlockPos signPos = plan.signPos().get();
            mineLevel.setBlock(
                    signPos,
                    Blocks.OAK_SIGN.defaultBlockState().setValue(StandingSignBlock.ROTATION, plan.signRotation()),
                    Block.UPDATE_ALL);
            if (mineLevel.getBlockEntity(signPos) instanceof SignBlockEntity sign) {
                sign.updateText(MineCampGenerator::applyMinerSignText, true);
            }
        }
        return true;
    }
}
