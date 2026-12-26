package harvestfestival.crops;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/** World writes must succeed before the logical stage is committed. No items are emitted here. */
public final class CropGrowth {
    private static final Map<ServerLevel, List<CapturedCrop>> CAPTURED = new WeakHashMap<>();

    private CropGrowth() {}

    public interface Target {
        boolean replaceWithFruit();
        boolean ensureTop(CropState next);
    }

    static record CapturedCrop(
            BlockPos pos,
            CropState before,
            BlockState expectedBase,
            BlockPos topPos,
            BlockState expectedTop) {}

    static boolean matchesExpected(CapturedCrop captured, Function<BlockPos, BlockState> stateAt) {
        if (!stateAt.apply(captured.pos()).equals(captured.expectedBase())) return false;
        return captured.topPos() == null || captured.expectedTop() == null
                || stateAt.apply(captured.topPos()).equals(captured.expectedTop());
    }

    static void finishCaptured(CapturedCrop captured, Function<BlockPos, BlockState> stateAt, Consumer<CropState> rollback) {
        if (!matchesExpected(captured, stateAt)) {
            rollback.accept(captured.before());
        }
    }

    static void settleEntries(
            List<CapturedCrop> list,
            Predicate<BlockPos> available,
            Function<BlockPos, BlockState> stateAt,
            BiConsumer<BlockPos, CropState> rollback,
            Consumer<BlockPos> notify) {
        for (int i = list.size() - 1; i >= 0; i--) {
            var captured = list.get(i);
            if (!available.test(captured.pos())
                    || (captured.topPos() != null && !available.test(captured.topPos()))) {
                continue;
            }
            boolean matched = matchesExpected(captured, stateAt);
            if (!matched) {
                rollback.accept(captured.pos(), captured.before());
            } else {
                notify.accept(captured.pos());
                if (captured.topPos() != null) {
                    notify.accept(captured.topPos());
                }
            }
        }
    }

    private static void settleCaptured(ServerLevel level) {
        if (CAPTURED.isEmpty()) return;
        var list = CAPTURED.remove(level);
        if (list == null || list.isEmpty()) return;
        settleEntries(
                list,
                pos -> TreeGrowth.available(level, pos),
                level::getBlockState,
                (pos, before) -> {
                    if (level.getBlockEntity(pos) instanceof CropBlockEntity restored && !restored.isRemoved()) {
                        restored.setCrop(before);
                    }
                },
                pos -> level.updateNeighborsAt(pos, level.getBlockState(pos).getBlock()));
    }

    public static void afterTick(LevelTickEvent.Post event) {
        if (CAPTURED.isEmpty() || !(event.getLevel() instanceof ServerLevel level)) return;
        if (level.captureBlockSnapshots || level.restoringBlockSnapshots || !level.capturedBlockSnapshots.isEmpty()) return;
        settleCaptured(level);
    }

    public static void stopped(ServerStoppedEvent event) {
        CAPTURED.entrySet().removeIf(entry -> entry.getKey().getServer() == event.getServer());
    }

    public static boolean apply(CropBlockEntity entity, CropDefinition definition, CropState next, Target target) {
        var before = entity.crop();
        if (definition == null || entity.isRemoved() || !before.crop().equals(definition.id())
                || !before.crop().equals(next.crop())) return false;
        if (!next.dead() && definition.form().transforms() && before.stage() < next.stage()
                && next.stage() == definition.maturity()) {
            if (entity.commitHarvest(before, null, target::replaceWithFruit)) return true;
            entity.setCrop(new CropState(before.crop(), before.stage(), next.dryDays(), false, before.harvests()));
            return false;
        }
        if (definition.form().doubled() && next.stage() >= definition.form().doubleFrom()
                && !target.ensureTop(next)) {
            // An obstruction cannot be overwritten, including after a datapack reload.
            return false;
        }
        if (entity.isRemoved()) return false;
        entity.setCrop(next);
        return true;
    }

    static boolean advance(ServerLevel level, CropBlockEntity entity, CropDefinition definition, CropState next) {
        if (level.restoringBlockSnapshots) return false;
        if (!level.captureBlockSnapshots) {
            settleCaptured(level);
            return advanceNow(level, entity, definition, next);
        }
        var pos = entity.getBlockPos().immutable();
        var before = entity.crop();
        var topPos = definition != null && definition.form().doubled() && next.stage() >= definition.form().doubleFrom()
                ? pos.above().immutable() : null;
        if (!advanceNow(level, entity, definition, next)) return false;
        var expectedBase = level.getBlockState(pos);
        var expectedTop = topPos == null ? null : level.getBlockState(topPos);
        CAPTURED.computeIfAbsent(level, ignored -> new ArrayList<>())
                .add(new CapturedCrop(pos, before, expectedBase, topPos, expectedTop));
        return true;
    }

    private static boolean advanceNow(ServerLevel level, CropBlockEntity entity, CropDefinition definition, CropState next) {
        if (CropDeath.replace(level, entity, definition, next)) return true;
        var pos = entity.getBlockPos();
        return apply(entity, definition, next, new Target() {
            public boolean replaceWithFruit() {
                var block = BuiltInRegistries.BLOCK.getOptional(definition.form().matureBlock());
                return block.isPresent() && level.getBlockEntity(pos) == entity
                        && level.setBlock(pos, block.get().defaultBlockState(), Block.UPDATE_ALL)
                        && level.getBlockState(pos).is(block.get());
            }
            public boolean ensureTop(CropState state) {
                var above = pos.above();
                if (!level.isInWorldBounds(above) || !level.hasChunkAt(above)) return false;
                var existing = level.getBlockState(above);
                if (!existing.isAir() && !existing.is(CropContent.CROP_TOP.get())) return false;
                var top = CropContent.CROP_TOP.get().defaultBlockState()
                        .setValue(CropTopBlock.STAGE, Math.min(11, state.stage()))
                        .setValue(CropBlock.WITHERED, state.dead());
                return (existing.equals(top) || level.setBlock(above, top, Block.UPDATE_ALL))
                        && level.getBlockEntity(pos) == entity && level.getBlockState(above).equals(top);
            }
        });
    }
}
