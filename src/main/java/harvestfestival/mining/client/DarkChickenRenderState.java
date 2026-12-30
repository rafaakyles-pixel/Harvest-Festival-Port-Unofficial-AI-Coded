package harvestfestival.mining.client;

import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;

/** Render state holding interpolated wing-flap values for DarkChicken and DarkChick. */
public final class DarkChickenRenderState extends LivingEntityRenderState {
    public float flap;
    public float flapSpeed;
}
