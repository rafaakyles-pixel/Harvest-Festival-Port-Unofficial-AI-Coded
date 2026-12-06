package harvestfestival.npcs;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class NpcContent {
    private static final DeferredRegister<EntityType<?>> TYPES =
            DeferredRegister.create(Registries.ENTITY_TYPE, "harvestfestival");
    public static final DeferredHolder<EntityType<?>, EntityType<JamieEntity>> JAMIE =
            TYPES.register("jamie", id -> EntityType.Builder.of(JamieEntity::new, MobCategory.MISC)
                    .sized(0.6F, 1.6F).clientTrackingRange(5).updateInterval(3)
                    .noLootTable().build(ResourceKey.create(Registries.ENTITY_TYPE, id)));

    private NpcContent() {}

    public static void register(IEventBus bus) {
        TYPES.register(bus);
        bus.addListener(NpcContent::attributes);
    }

    private static void attributes(EntityAttributeCreationEvent event) {
        event.put(JAMIE.get(), JamieEntity.createMobAttributes().build());
    }
}
