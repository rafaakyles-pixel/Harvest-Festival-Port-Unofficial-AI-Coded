package harvestfestival.gathering;

import harvestfestival.core.HfCore;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterFluidModelsEvent;

/** Registers modern 26.2 fluid rendering sprites for Harvest Festival's Goddess Water. */
@EventBusSubscriber(modid = HfCore.MOD_ID, value = Dist.CLIENT)
public final class GatheringClient {
    private GatheringClient() {}

    @SubscribeEvent
    public static void registerFluidModels(RegisterFluidModelsEvent event) {
        event.register(
                new FluidModel.Unbaked(
                        new Material(Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "block/goddess_still")),
                        new Material(Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "block/goddess_flow")),
                        null,
                        null),
                GatheringContent.GODDESS_WATER_STILL,
                GatheringContent.GODDESS_WATER_FLOWING);
    }
}
