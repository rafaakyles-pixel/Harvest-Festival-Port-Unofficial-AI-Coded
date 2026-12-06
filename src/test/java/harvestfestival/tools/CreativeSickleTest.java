package harvestfestival.tools;

import harvestfestival.crops.*;
import java.nio.file.Path;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class CreativeSickleTest {
    @TempDir Path directory;
    @Test void zeroAndMaximumChargesInFourDirectionsPreserveCenterCostsAndDropCallbacks() throws Exception {
        try (var resources = new CropTestSupport(directory)) {
            for (var item : List.of(ToolContent.SICKLE.get(), ToolContent.SICKLE_COPPER.get(), ToolContent.SICKLE_SILVER.get(),
                    ToolContent.SICKLE_GOLD.get(), ToolContent.SICKLE_MYSTRIL.get())) {
                var tier = ((SickleItem)item).tier();
                for (int charge : new int[]{0,tier.chargeLimit()}) for (var facing : Direction.Plane.HORIZONTAL) {
                    var tool = new ItemStack(item);
                    var before = new SickleState(42,charge,false);
                    tool.set(ToolContent.SICKLE_STATE.get(),before); tool.setDamageValue(7);
                    var field = new SickleAreaTest.Field(tool);
                    var positions = SickleArea.positions(BlockPos.ZERO,facing,ToolTier.charged(charge));
                    for (var pos : positions) field.plant(pos,"cucumber",10,false);
                    var outside = BlockPos.ZERO.relative(facing.getOpposite()); field.plant(outside,"cucumber",10,false);
                    assertEquals(positions.size(),SickleArea.perform(BlockPos.ZERO,facing,tool,true,field,()->fail("creative task")));
                    assertEquals(Set.of(BlockPos.ZERO,outside),field.plants.keySet());
                    assertEquals(positions.size()-1,field.output.size());
                    assertFalse(field.calls.contains("harvest")); assertFalse(field.calls.contains("canHarvest"));
                    assertEquals(7,tool.getDamageValue()); assertEquals(before,SickleState.get(tool));
                    var center = field.prepare(BlockPos.ZERO,true); assertTrue(center.remove()); center.destroyed();
                    assertEquals(positions.size(),field.output.size());
                }
            }
        }
    }
    @Test void doublePlantsProtectEitherHalfAndCutEachAuthorizedPairOnceFromEitherPlane() throws Exception {
        try (var resources = new CropTestSupport(directory)) {
            for (var facing : Direction.Plane.HORIZONTAL) for (boolean upper : new boolean[]{false,true}) {
                var tool = new ItemStack(ToolContent.SICKLE_MYSTRIL.get());
                tool.set(ToolContent.SICKLE_STATE.get(),new SickleState(0,4,false));
                var anchor = upper ? BlockPos.ZERO.above() : BlockPos.ZERO;
                var positions = SickleArea.positions(anchor,facing,ToolTier.MYSTRIL);
                var pairs = new HashSet<BlockPos>(); var removed = new HashSet<BlockPos>();
                for (var pos : positions) { pairs.add(pos); pairs.add(upper ? pos.below() : pos.above()); }
                var protectedPosition = positions.getFirst();
                var denied = upper ? protectedPosition.below() : protectedPosition.above();
                var target = new SickleArea.Target() {
                    public boolean isCrop(BlockPos pos) { return pairs.contains(pos); }
                    public SickleArea.Candidate prepare(BlockPos pos, boolean center) {
                        var other = upper ? pos.below() : pos.above();
                        if (!CropPair.permitted(pos,other,p -> !p.equals(denied))) return null;
                        return new SickleArea.Candidate() {
                            public boolean canHarvest() { fail("creative harvestability"); return false; }
                            public boolean remove() { assertTrue(removed.add(pos)); return pairs.remove(pos) && pairs.remove(other); }
                            public void destroyed() { assertFalse(pairs.contains(pos)); }
                            public void harvest() { fail("creative vanilla drops/exhaustion"); }
                        };
                    }
                };
                assertEquals(24,SickleArea.perform(anchor,facing,tool,true,target,()->fail("creative task")));
                assertEquals(23,removed.size());
                assertTrue(pairs.contains(protectedPosition)); assertTrue(pairs.contains(denied));
                assertTrue(pairs.contains(anchor)); assertTrue(pairs.contains(upper ? anchor.below() : anchor.above()));
            }
        }
    }
}
