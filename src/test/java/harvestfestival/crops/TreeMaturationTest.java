package harvestfestival.crops;

import java.nio.file.Path;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.NbtOps;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class TreeMaturationTest {
    @TempDir Path directory;
    private static final BlockPos ROOT = new BlockPos(15, 64, 15);
    static class World implements TreeGrowth.Placement {
        final Map<BlockPos, BlockState> blocks = new LinkedHashMap<>();
        final TreeProducers data;
        BlockPos fail;
        World(TreeProducers data) { this.data = data; }
        public boolean available(BlockPos pos) { return true; }
        public BlockState get(BlockPos pos) { return blocks.getOrDefault(pos, Blocks.AIR.defaultBlockState()); }
        public boolean replaceable(BlockPos pos, BlockState state) { return state.isAir() || pos.equals(ROOT) || pos.equals(ROOT.above()); }
        public boolean bush(BlockState state) { return false; }
        public boolean set(BlockPos pos, BlockState state) {
            if (pos.equals(fail)) { fail = null; return false; }
            var old = get(pos); if (state.isAir()) blocks.remove(pos); else blocks.put(pos, state);
            data.changed(pos, old, state, false); return true;
        }
        public void notify(BlockPos pos) {}
    }
    @Test void fiveSpeciesFourRotationsReplaceBothHfPartsAndKeepOneProducer() throws Exception {
        try (var fixture = new CropTestSupport(directory)) {
            for (var species : OrchardContent.TREES.keySet()) for (var rotation : Rotation.values()) {
                var definition = TreeDefinitions.INSTANCE.get(species);
                assertTrue(definition.matureTrunk().is(species.equals("banana") ? Blocks.JUNGLE_LOG : Blocks.OAK_LOG));
                var content = OrchardContent.TREES.get(species);
                var base = content.base().get().defaultBlockState().setValue(TreeBlock.APPEARANCE, 2);
                var top = content.top().get().defaultBlockState();
                var p = new TreeProducers.Producer(UUID.randomUUID().toString(), ROOT, species, definition.maturity()-1,
                        80, false, Map.of(ROOT, base));
                var data = new TreeProducers(List.of(p)); var world = new World(data);
                world.blocks.put(ROOT, base); world.blocks.put(ROOT.above(), top);
                var plan = TreeGrowth.matureTemplate(definition, ROOT, rotation);
                assertTrue(data.convert(p, plan, () -> TreeGrowth.place(plan, world), world::get));
                data.matured(p, plan, pos -> true, world::get);
                assertEquals(plan, world.blocks); assertEquals(1, data.trees.size());
                assertSame(p, data.at(ROOT)); assertSame(p, data.at(ROOT.above()));
                assertEquals(80, p.lastCycle); assertEquals(definition.maturity()-1, p.stage);
                assertEquals(List.of(p), data.virtualAt(ROOT)); assertEquals(List.of(p), data.virtualAt(ROOT.above()));
                assertFalse(world.blocks.values().stream().anyMatch(s -> s.getBlock() instanceof TreeBlock || s.getBlock() instanceof TreeTopBlock));
            }
        }
    }
    @Test void failedConversionRollsBackCrownAndBothLinksWithoutChangingCounters() throws Exception {
        try (var fixture = new CropTestSupport(directory)) {
            for (var species : OrchardContent.TREES.keySet()) for (var failed : List.of(ROOT, ROOT.above())) {
                var p = TreeProducersTest.mature(species, 39);
                var data = new TreeProducers(List.of(p)); var world = new World(data); world.blocks.putAll(p.trunks);
                var before = Map.copyOf(world.blocks); var links = Map.copyOf(p.trunks);
                var plan = new LinkedHashMap<BlockPos, BlockState>();
                var log = TreeDefinitions.INSTANCE.get(species).matureTrunk();
                plan.put(ROOT.east(), log); plan.put(ROOT, log); plan.put(ROOT.above(), log);
                world.fail = failed;
                assertFalse(data.convert(p, plan, () -> TreeGrowth.commit(world, plan), world::get));
                assertEquals(before, world.blocks); assertEquals(links, p.trunks);
                assertEquals(1, data.trees.size()); assertEquals(39, p.stage); assertEquals(50, p.lastCycle);
                assertFalse(data.converting(ROOT)); assertFalse(data.converting(ROOT.above()));
            }
        }
    }
    @Test void capturedMaturationCommitsOneProducerAfterPlacementAcceptance() throws Exception {
        capturedMaturation(false);
    }
    @Test void canceledCapturedMaturationRestoresStageAndOriginalLinks() throws Exception {
        capturedMaturation(true);
    }
    private void capturedMaturation(boolean canceled) throws Exception {
        try (var fixture = new CropTestSupport(directory)) {
            for (var species : OrchardContent.TREES.keySet()) {
                var definition = TreeDefinitions.INSTANCE.get(species);
                var p = TreeProducersTest.mature(species, definition.maturity() - 1);
                p.mature = false;
                p.trunks.keySet().removeIf(pos -> !pos.equals(ROOT) && !pos.equals(ROOT.above()));
                var data = new TreeProducers(List.of(p));
                var world = new World(data); world.blocks.putAll(p.trunks);
                var before = Map.copyOf(world.blocks);
                var growth = data.beginCaptured(p);
                var plan = TreeGrowth.matureTemplate(definition, ROOT, Rotation.NONE);
                assertTrue(data.convert(p, plan, () -> TreeGrowth.place(plan, world), world::get));
                data.matured(p, plan, pos -> true, world::get);
                p.stage++;
                growth.expected.putAll(plan);
                assertTrue(data.converting(ROOT));
                if (canceled) {
                    // Model NeoForge restoring block snapshots after Item.useOn has returned.
                    var positions = new HashSet<>(world.blocks.keySet()); positions.addAll(before.keySet());
                    for (var pos : positions) world.set(pos, before.getOrDefault(pos, Blocks.AIR.defaultBlockState()));
                }
                data.finishCaptured(growth, world::get);
                data.reconcile(pos -> true, world::get);
                assertEquals(1, data.trees.size()); assertSame(p, data.at(ROOT));
                assertEquals(50, p.lastCycle);
                assertEquals(canceled ? definition.maturity()-1 : definition.maturity(), p.stage);
                assertEquals(!canceled, p.mature);
                if (canceled) assertEquals(before, p.trunks);
                else assertTrue(p.trunks.size() > before.size());
                assertFalse(data.converting(ROOT));
            }
        }
    }
    @Test void canceledFruitPlacementRestoresMatureGrowthCounter() throws Exception {
        try (var fixture = new CropTestSupport(directory)) {
            var p = TreeProducersTest.mature("peach", 39);
            var data = new TreeProducers(List.of(p));
            var growth = data.beginCaptured(p);
            p.stage = 37;
            growth.expected.put(ROOT.east(), OrchardContent.TREES.get("peach").fruit().get().defaultBlockState());
            data.finishCaptured(growth, pos -> Blocks.AIR.defaultBlockState());
            assertEquals(39, p.stage); assertTrue(p.mature);
            assertSame(p, data.at(ROOT)); assertEquals(1, data.trees.size());
        }
    }
    @Test void legacyConversionOnlyTouchesPresentOwnedMaturePartsAndIsIdempotent() throws Exception {
        try (var fixture = new CropTestSupport(directory)) {
            for (var species : OrchardContent.TREES.keySet()) {
                var p = TreeProducersTest.mature(species, 39); var data = new TreeProducers(List.of(p));
                var world = new World(data); world.blocks.putAll(p.trunks);
                var definition = TreeDefinitions.INSTANCE.get(species);
                data.sever(ROOT); world.blocks.remove(ROOT);
                var plan = TreeGrowth.legacyPlan(p, definition, world::get);
                assertEquals(Set.of(ROOT.above()), plan.keySet());
                assertTrue(data.convert(p, plan, () -> TreeGrowth.commit(world, plan), world::get));
                assertTrue(world.get(ROOT).isAir()); assertNull(data.at(ROOT));
                assertTrue(TreeGrowth.legacyPlan(p, definition, world::get).isEmpty());
                world.blocks.put(ROOT, OrchardContent.TREES.get(species).base().get().defaultBlockState().setValue(TreeBlock.APPEARANCE, 3));
                assertTrue(TreeGrowth.legacyPlan(p, definition, world::get).isEmpty()); // unowned replacement is not adopted
            }
        }
    }
    @Test void saveReloadKeepsUuidCyclesAndVirtualPointsForVanillaRoots() throws Exception {
        try (var fixture = new CropTestSupport(directory)) {
            var registry = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
            for (var species : OrchardContent.TREES.keySet()) {
                var p = TreeProducersTest.mature(species, 39); var data = new TreeProducers(List.of(p));
                var world = new World(data); world.blocks.putAll(p.trunks);
                var plan = TreeGrowth.legacyPlan(p, TreeDefinitions.INSTANCE.get(species), world::get);
                assertTrue(data.convert(p, plan, () -> TreeGrowth.commit(world, plan), world::get));
                var ops = registry.createSerializationContext(NbtOps.INSTANCE);
                var reload = TreeProducers.CODEC.parse(ops, TreeProducers.CODEC.encodeStart(ops, data).getOrThrow()).getOrThrow();
                var loaded = reload.at(ROOT); assertNotNull(loaded); assertEquals(p.id, loaded.id);
                assertEquals(39, loaded.stage); assertEquals(50, loaded.lastCycle);
                assertEquals(List.of(loaded), reload.virtualAt(ROOT)); assertEquals(List.of(loaded), reload.virtualAt(ROOT.above()));
                assertFalse(reload.beginCycle(loaded, 50, pos -> true)); assertTrue(reload.beginCycle(loaded, 51, pos -> true));
                reload.sever(ROOT); reload.sever(ROOT.above());
                assertEquals(1, reload.trees.size()); reload.sever(TreeProducersTest.LOG); assertTrue(reload.trees.isEmpty());
            }
        }
    }
    @Test void bonemealOnlyRecognizesOriginalOwnedPositionsBelowMaximum() throws Exception {
        try (var fixture = new CropTestSupport(directory)) {
            for (var species : OrchardContent.TREES.keySet()) {
                var definition = TreeDefinitions.INSTANCE.get(species);
                var p = TreeProducersTest.mature(species, definition.regrow()); var data = new TreeProducers(List.of(p));
                assertSame(p, data.bonemealTarget(ROOT)); assertSame(p, data.bonemealTarget(ROOT.above()));
                assertNull(data.bonemealTarget(TreeProducersTest.LOG)); assertNull(data.bonemealTarget(ROOT.west()));
                data.sever(ROOT); assertNull(data.bonemealTarget(ROOT)); assertSame(p, data.bonemealTarget(ROOT.above()));
                p.stage = definition.maximum(); assertNull(data.bonemealTarget(ROOT.above()));
            }
        }
    }
}
