package harvestfestival.npcs;

import harvestfestival.core.HfCore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Entity and item registrations for Harvest Festival NPCs. */
public final class NpcContent {
    private static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.ENTITY_TYPE, HfCore.MOD_ID);
    private static final DeferredRegister.Items ITEMS =
            DeferredRegister.createItems(HfCore.MOD_ID);

    public static final DeferredItem<Item> BLUE_FEATHER = ITEMS.registerItem(
            "blue_feather",
            Item::new,
            props -> props.stacksTo(1));

    public static final DeferredHolder<EntityType<?>, EntityType<HfNpcEntity>> NPC = ENTITIES.register("npc",
            () -> EntityType.Builder.of(HfNpcEntity::new, MobCategory.MISC)
                    .sized(0.6F, 1.8F)
                    .clientTrackingRange(10)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE,
                            Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "npc"))));

    private NpcContent() {}

    public static void register(IEventBus modBus) {
        ENTITIES.register(modBus);
        ITEMS.register(modBus);
        OpenNpcChatPayload.register(modBus);
        modBus.addListener(NpcContent::attributes);
    }

    public static boolean spawnMineNpc(
            ServerLevel level, Identifier npcId, BlockPos pos, ItemStack mainHand, ItemStack offHand) {
        HfNpcEntity entity = NPC.get().create(level, EntitySpawnReason.EVENT);
        if (entity == null) {
            return false;
        }
        entity.setNpcId(npcId.toString());
        entity.setPersistenceRequired();
        entity.setPos(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D);
        entity.setItemInHand(InteractionHand.MAIN_HAND, mainHand);
        entity.setDropChance(EquipmentSlot.MAINHAND, 0.0F);
        entity.setItemInHand(InteractionHand.OFF_HAND, offHand);
        entity.setDropChance(EquipmentSlot.OFFHAND, 0.0F);
        return level.addFreshEntity(entity);
    }

    private static void attributes(EntityAttributeCreationEvent event) {
        event.put(NPC.get(), HfNpcEntity.createAttributes().build());
    }
}
