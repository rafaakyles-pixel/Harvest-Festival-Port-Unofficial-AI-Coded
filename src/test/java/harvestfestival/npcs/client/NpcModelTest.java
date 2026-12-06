package harvestfestival.npcs.client;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NpcModelTest {
    @Test void originalWideArmsAndMirroredLegsBakeWithModernHumanoidParts() {
        var root = NpcClient.layer().bakeRoot();
        var model = new HumanoidModel<HumanoidRenderState>(root);
        var random = RandomSource.create(24);
        var arm = model.leftArm.getRandomCube(random);
        assertEquals(4F, arm.maxX - arm.minX);
        assertEquals(12F, arm.maxY - arm.minY);
        assertEquals(4F, arm.maxZ - arm.minZ);
        assertEquals(5F, model.leftArm.x);
        assertEquals(-5F, model.rightArm.x);
        assertEquals(1.9F, model.leftLeg.x);
        assertEquals(-1.9F, model.rightLeg.x);
        assertFalse(model.hat.isEmpty());
        assertEquals(8, root.getAllParts().size());
        model.setupAnim(new HumanoidRenderState());
        assertTrue(Float.isFinite(model.leftArm.xRot));
    }
}
