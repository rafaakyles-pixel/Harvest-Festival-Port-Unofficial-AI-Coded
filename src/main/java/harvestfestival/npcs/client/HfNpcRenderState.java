package harvestfestival.npcs.client;

import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.resources.Identifier;

/** Render state for Harvest Festival NPCs. */
public class HfNpcRenderState extends HumanoidRenderState {
    public Identifier texture = Identifier.parse("harvestfestival:textures/entity/jamie.png");
    public boolean slim;
    public float heightScale = 1.0F;
    public float renderOffset = 0.0F;
    public float headShakeYawOffset = 0.0F;
}
