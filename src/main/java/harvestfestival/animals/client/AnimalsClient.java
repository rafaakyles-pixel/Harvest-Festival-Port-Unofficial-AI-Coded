package harvestfestival.animals.client;

import harvestfestival.animals.AnimalContent;
import harvestfestival.animals.AnimalHappinessPayload;
import harvestfestival.animals.CarriedPoultry;
import harvestfestival.animals.CarriedPoultryPayload;
import harvestfestival.animals.SyncAnimalStatsPayload;
import harvestfestival.core.HfCore;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;

/** Client-only registration for animal models, renderers, carried poultry sync, and packet handlers. */
@EventBusSubscriber(modid = HfCore.MOD_ID, value = Dist.CLIENT)
public final class AnimalsClient {
    private AnimalsClient() {}

    @SubscribeEvent
    public static void clientSetup(FMLClientSetupEvent event) {
        SyncAnimalStatsPayload.setClientHandler(payload -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level != null) {
                Entity entity = mc.level.getEntity(payload.entityId());
                if (entity != null) {
                    AnimalContent.setStats(entity, payload.stats());
                }
            }
        });
        AnimalHappinessPayload.setClientHandler(payload -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null) {
                return;
            }
            Entity entity = mc.level.getEntity(payload.entityId());
            if (entity == null) {
                return;
            }
            double baseY = entity.getY() + Math.max(0.3D, entity.getBbHeight() * 0.5D);
            if (payload.delta() > 0) {
                for (int i = 0; i < 3; i++) {
                    double x = (entity.getX() - 0.5D) + mc.level.getRandom().nextFloat();
                    double y = baseY + mc.level.getRandom().nextFloat() * 0.45D;
                    double z = (entity.getZ() - 0.5D) + mc.level.getRandom().nextFloat();
                    mc.level.addParticle(ParticleTypes.HEART, x, y, z, 0.0D, 0.0D, 0.0D);
                }
            } else if (payload.delta() < 0) {
                for (int i = 0; i < 16; i++) {
                    double x = (entity.getX() - 0.5D) + mc.level.getRandom().nextFloat();
                    double y = baseY + mc.level.getRandom().nextFloat() * 0.5D;
                    double z = (entity.getZ() - 0.5D) + mc.level.getRandom().nextFloat();
                    mc.level.addParticle(ParticleTypes.DAMAGE_INDICATOR, x, y, z, 0.0D, 0.0D, 0.0D);
                }
            }
        });
        CarriedPoultryPayload.setClientHandler(payload -> {
            Minecraft mc = Minecraft.getInstance();
            CarriedPoultry.applyClientSync(
                    payload.playerEntityId(), payload.poultryEntityId(), payload.dropPos(), mc.level);
        });
    }

    @SubscribeEvent
    public static void clientTick(ClientTickEvent.Post event) {
        CarriedPoultry.tickClient(Minecraft.getInstance().level);
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        CarriedPoultry.clearClient();
    }

    @SubscribeEvent
    public static void registerLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(HfCowModel.ADULT_LAYER, HfCowModel::createAdultLayer);
        event.registerLayerDefinition(HfCowModel.CHILD_LAYER, HfCowModel::createChildLayer);
        event.registerLayerDefinition(HfSheepModel.WOOLY_LAYER, HfSheepModel::createWoolyLayer);
        event.registerLayerDefinition(HfSheepModel.SHEARED_LAYER, HfSheepModel::createShearedLayer);
        event.registerLayerDefinition(HfSheepModel.CHILD_LAYER, HfSheepModel::createChildLayer);
        event.registerLayerDefinition(HfChickenModel.ADULT_LAYER, HfChickenModel::createAdultLayer);
        event.registerLayerDefinition(HfChickenModel.CHILD_LAYER, HfChickenModel::createChildLayer);
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(AnimalContent.COW.get(), HfCowRenderer::new);
        event.registerEntityRenderer(AnimalContent.SHEEP.get(), HfSheepRenderer::new);
        event.registerEntityRenderer(AnimalContent.CHICKEN.get(), HfChickenRenderer::new);
    }

    @SubscribeEvent
    public static void registerParticles(RegisterParticleProvidersEvent event) {
        event.registerSpecial(
                AnimalContent.TROUGH_FODDER_PARTICLE.get(),
                new BlockContentBreakParticle.Provider(
                        Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "block/fodder"),
                        0.0F, 1.0F, 0.0F, 1.0F));
        event.registerSpecial(
                AnimalContent.FEEDER_FEED_PARTICLE.get(),
                new BlockContentBreakParticle.Provider(
                        Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "block/feeding_tray_filled"),
                        10.0F / 16.0F, 16.0F / 16.0F, 4.0F / 16.0F, 10.0F / 16.0F));
        event.registerSpecial(
                AnimalContent.EGG_CONTENT_PARTICLE.get(),
                new BlockContentBreakParticle.Provider(
                        Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "block/egg"),
                        0.0F, 0.5F, 0.0F, 0.5F));
    }
}
