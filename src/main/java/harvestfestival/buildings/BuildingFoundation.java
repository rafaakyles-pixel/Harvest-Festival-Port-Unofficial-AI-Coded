package harvestfestival.buildings;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;

/** Computes a shallow platform beneath the floor plus vertical support pillars down to solid terrain. */
public final class BuildingFoundation {
    private BuildingFoundation() {}

    public record FoundationPlan(
            List<BlockPos> positions,
            BlockState block,
            int maxDepthUsed,
            boolean fullySupported) {
        public FoundationPlan {
            positions = List.copyOf(positions);
        }
    }

    public static FoundationPlan compute(
            BuildingDefinition definition,
            BlockPos origin,
            Rotation rotation,
            BuildingTerrainView terrain) {
        int maxDepth = definition.maxFoundationDepth();
        Set<BlockPos> positions = new LinkedHashSet<>();
        int maxDepthUsed = 0;
        boolean fullySupported = true;

        // Pass A: shallow 1-block platform beneath overhanging floor cells
        if (maxDepth >= 1) {
            for (BlockPos basePos : definition.worldFootprintBase(origin, rotation)) {
                BlockPos below = basePos.below(1);
                if (below.getY() < terrain.minY() || !terrain.isInWorldBounds(below)) {
                    continue;
                }
                BlockState state = terrain.getBlockState(below);
                if (!terrain.isSolidSupport(below, state) && !terrain.isProtected(below, state)) {
                    positions.add(below);
                    maxDepthUsed = Math.max(maxDepthUsed, 1);
                }
            }
        }

        // Pass B: vertical support pillars at corners/buttresses/mid-edges down to solid terrain
        for (BlockPos pillarBase : definition.worldPillarBase(origin, rotation)) {
            if (maxDepth == 0) {
                BlockPos below = pillarBase.below(1);
                if (below.getY() < terrain.minY() || !terrain.isInWorldBounds(below)) {
                    fullySupported = false;
                } else {
                    BlockState state = terrain.getBlockState(below);
                    if (!terrain.isSolidSupport(below, state) && !terrain.isProtected(below, state)) {
                        fullySupported = false;
                    }
                }
                continue;
            }

            boolean columnSupported = false;
            int columnDepth = 0;
            for (int step = 1; step <= maxDepth; step++) {
                BlockPos check = pillarBase.below(step);
                if (check.getY() < terrain.minY() || !terrain.isInWorldBounds(check)) {
                    break;
                }
                BlockState state = terrain.getBlockState(check);
                if (terrain.isSolidSupport(check, state) || terrain.isProtected(check, state)) {
                    columnSupported = true;
                    break;
                }
                positions.add(check);
                columnDepth = step;
            }

            if (!columnSupported) {
                BlockPos supportCheck = pillarBase.below(maxDepth + 1);
                if (supportCheck.getY() >= terrain.minY() && terrain.isInWorldBounds(supportCheck)) {
                    BlockState supportState = terrain.getBlockState(supportCheck);
                    if (terrain.isSolidSupport(supportCheck, supportState)
                            || terrain.isProtected(supportCheck, supportState)) {
                        columnSupported = true;
                    }
                }
            }

            if (!columnSupported) {
                fullySupported = false;
            }
            maxDepthUsed = Math.max(maxDepthUsed, columnDepth);
        }

        return new FoundationPlan(List.copyOf(positions), definition.foundationBlock(), maxDepthUsed, fullySupported);
    }
}
