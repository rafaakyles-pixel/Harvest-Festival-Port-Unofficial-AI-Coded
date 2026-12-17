package harvestfestival.crops;

import harvestfestival.core.HfClientConfig;
import java.util.List;
import net.minecraft.client.color.block.BlockTintSources;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.common.tooltip.TooltipLocation;
import net.neoforged.neoforge.event.RegisterTooltipAppendersEvent;

@EventBusSubscriber(modid = "harvestfestival", value = Dist.CLIENT)
public final class OrchardClient {
    @SubscribeEvent public static void logout(net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut event) {
        OrchardSync.clearClient();
        CropTooltipSync.clearClient();
    }
    @SubscribeEvent public static void colors(RegisterColorHandlersEvent.BlockTintSources event) {
        event.register(List.of(BlockTintSources.foliage()), FieldResources.WEED.get());
        OrchardContent.TREES.values().forEach(tree -> event.register(List.of(BlockTintSources.foliage()), tree.leaves().get()));
    }
    @SubscribeEvent public static void registerTooltips(RegisterTooltipAppendersEvent event) {
        event.registerAppender(TooltipLocation.POST_CUSTOM, (stack, context, display, player, flag, builder) -> {
            if (display.hideTooltip() || !HfClientConfig.showSeedTooltips()) {
                return;
            }
            CropTooltipInfo info = CropTooltipSync.clientMatch(stack);
            if (info != null) {
                CropTooltipFormatter.formatCropSeed(info).forEach(builder);
            }
        });
    }
}
