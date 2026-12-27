package harvestfestival.animals;

import com.mojang.serialization.Codec;
import harvestfestival.core.HfCore;
import harvestfestival.core.SizeableContract;
import harvestfestival.core.SizeableSize;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Entity, block, item, component, sound, and attachment registrations for Harvest Festival animals. */
public final class AnimalContent {
    private static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.ENTITY_TYPE, HfCore.MOD_ID);
    private static final DeferredRegister.Blocks BLOCKS =
            DeferredRegister.createBlocks(HfCore.MOD_ID);
    private static final DeferredRegister.Items ITEMS =
            DeferredRegister.createItems(HfCore.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, HfCore.MOD_ID);
    private static final DeferredRegister<DataComponentType<?>> COMPONENTS =
            DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, HfCore.MOD_ID);
    private static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(Registries.SOUND_EVENT, HfCore.MOD_ID);
    private static final DeferredRegister<ParticleType<?>> PARTICLES =
            DeferredRegister.create(Registries.PARTICLE_TYPE, HfCore.MOD_ID);
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, HfCore.MOD_ID);

    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> TROUGH_FODDER_PARTICLE =
            PARTICLES.register("trough_fodder_break", () -> new SimpleParticleType(false));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> FEEDER_FEED_PARTICLE =
            PARTICLES.register("feeder_feed_break", () -> new SimpleParticleType(false));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> EGG_CONTENT_PARTICLE =
            PARTICLES.register("egg_content_break", () -> new SimpleParticleType(false));

    public static final Supplier<AttachmentType<AnimalStats>> ANIMAL_STATS = ATTACHMENTS.register(
            "animal_stats",
            () -> AttachmentType.builder(AnimalStats::unmanaged)
                    .serialize(AnimalStats.CODEC.fieldOf("stats"))
                    .build());

    public static final Supplier<DataComponentType<Integer>> EGG_RELATIONSHIP = COMPONENTS.register(
            "egg_relationship",
            () -> DataComponentType.<Integer>builder()
                    .persistent(Codec.INT)
                    .networkSynchronized(ByteBufCodecs.VAR_INT)
                    .build());

    public static final DeferredHolder<SoundEvent, SoundEvent> BRUSH_SOUND = SOUNDS.register(
            "brush",
            () -> SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "brush")));

    public static final DeferredHolder<EntityType<?>, EntityType<HfCowEntity>> COW = ENTITIES.register(
            "cow",
            () -> EntityType.Builder.of(HfCowEntity::new, MobCategory.CREATURE)
                    .sized(0.9F, 1.4F)
                    .eyeHeight(1.4F * 0.65F)
                    .clientTrackingRange(10)
                    .build(entityKey("cow")));

    public static final DeferredHolder<EntityType<?>, EntityType<HfSheepEntity>> SHEEP = ENTITIES.register(
            "sheep",
            () -> EntityType.Builder.of(HfSheepEntity::new, MobCategory.CREATURE)
                    .sized(0.9F, 1.0F)
                    .eyeHeight(1.0F * 0.65F)
                    .clientTrackingRange(10)
                    .build(entityKey("sheep")));

    public static final DeferredHolder<EntityType<?>, EntityType<HfChickenEntity>> CHICKEN = ENTITIES.register(
            "chicken",
            () -> EntityType.Builder.of(HfChickenEntity::new, MobCategory.CREATURE)
                    .sized(0.4F, 0.7F)
                    .eyeHeight(0.644F)
                    .clientTrackingRange(10)
                    .build(entityKey("chicken")));

    // 48-A items
    public static final DeferredItem<SizeableProductItem> EGG = ITEMS.registerItem(
            "egg",
            props -> new SizeableProductItem(SizeableProductItem.ProductType.EGG, props),
            props -> props.component(SizeableContract.SIZE.get(), SizeableSize.SMALL)
                    .food(SizeableProductItem.foodPropertiesFor(
                            SizeableProductItem.ProductType.EGG, SizeableSize.SMALL)));

    public static final DeferredItem<SizeableProductItem> MILK = ITEMS.registerItem(
            "milk",
            props -> new SizeableProductItem(SizeableProductItem.ProductType.MILK, props),
            props -> props.component(SizeableContract.SIZE.get(), SizeableSize.SMALL)
                    .food(SizeableProductItem.foodPropertiesFor(
                            SizeableProductItem.ProductType.MILK, SizeableSize.SMALL)));

    public static final DeferredItem<SizeableProductItem> WOOL = ITEMS.registerItem(
            "wool",
            props -> new SizeableProductItem(SizeableProductItem.ProductType.WOOL, props),
            props -> props.component(SizeableContract.SIZE.get(), SizeableSize.SMALL));

    public static final DeferredItem<AnimalSpawnerItem> COW_SPAWNER = ITEMS.registerItem(
            "cow_spawner",
            props -> new AnimalSpawnerItem(AnimalSpecies.COW, props),
            props -> props);

    public static final DeferredItem<AnimalSpawnerItem> SHEEP_SPAWNER = ITEMS.registerItem(
            "sheep_spawner",
            props -> new AnimalSpawnerItem(AnimalSpecies.SHEEP, props),
            props -> props);

    public static final DeferredItem<AnimalSpawnerItem> CHICKEN_SPAWNER = ITEMS.registerItem(
            "chicken_spawner",
            props -> new AnimalSpawnerItem(AnimalSpecies.CHICKEN, props),
            props -> props);

    public static final DeferredItem<RanchTagItem> RANCH_TAG = ITEMS.registerItem(
            "ranch_tag",
            RanchTagItem::new,
            props -> props);

    // 48-B tools and treats
    public static final DeferredItem<MilkerItem> MILKER = ITEMS.registerItem(
            "milker",
            MilkerItem::new,
            props -> props.stacksTo(1).durability(MilkerItem.MAX_DURABILITY));

    public static final DeferredItem<BrushItem> BRUSH = ITEMS.registerItem(
            "brush",
            BrushItem::new,
            props -> props.stacksTo(1).durability(BrushItem.MAX_DURABILITY));

    public static final DeferredItem<AnimalMedicineItem> MEDICINE = ITEMS.registerItem(
            "medicine",
            AnimalMedicineItem::new,
            props -> props.stacksTo(64));

    public static final DeferredItem<MiraclePotionItem> MIRACLE_POTION = ITEMS.registerItem(
            "miracle_potion",
            MiraclePotionItem::new,
            props -> props.stacksTo(64));

    public static final DeferredItem<ChickenFeedItem> CHICKEN_FEED = ITEMS.registerItem(
            "chicken_feed",
            ChickenFeedItem::new,
            props -> props.stacksTo(64));

    public static final DeferredItem<AnimalTreatItem> TREAT_GENERIC = ITEMS.registerItem(
            "treat_generic",
            props -> new AnimalTreatItem(null, props),
            props -> props.stacksTo(64));

    public static final DeferredItem<AnimalTreatItem> TREAT_COW = ITEMS.registerItem(
            "treat_cow",
            props -> new AnimalTreatItem(AnimalSpecies.COW, props),
            props -> props.stacksTo(64));

    public static final DeferredItem<AnimalTreatItem> TREAT_SHEEP = ITEMS.registerItem(
            "treat_sheep",
            props -> new AnimalTreatItem(AnimalSpecies.SHEEP, props),
            props -> props.stacksTo(64));

    public static final DeferredItem<AnimalTreatItem> TREAT_CHICKEN = ITEMS.registerItem(
            "treat_chicken",
            props -> new AnimalTreatItem(AnimalSpecies.CHICKEN, props),
            props -> props.stacksTo(64));

    // 48-B blocks & BlockItems & BlockEntityTypes
    public static final DeferredBlock<TroughBlock> TROUGH = BLOCKS.registerBlock(
            "trough",
            TroughBlock::new,
            props -> props.strength(1.5F).sound(SoundType.WOOD).noOcclusion());
    public static final DeferredItem<BlockItem> TROUGH_ITEM = ITEMS.registerSimpleBlockItem(TROUGH);

    public static final DeferredBlock<FeederBlock> FEEDING_TRAY = BLOCKS.registerBlock(
            "feeding_tray",
            FeederBlock::new,
            props -> props.strength(0.5F).sound(SoundType.WOOD).noOcclusion());
    public static final DeferredItem<BlockItem> FEEDING_TRAY_ITEM = ITEMS.registerSimpleBlockItem(FEEDING_TRAY);

    public static final DeferredBlock<NestBlock> NEST = BLOCKS.registerBlock(
            "nest",
            NestBlock::new,
            props -> props.strength(0.5F).sound(SoundType.WOOD).noOcclusion());
    public static final DeferredItem<BlockItem> NEST_ITEM = ITEMS.registerSimpleBlockItem(NEST);

    public static final DeferredBlock<IncubatorBlock> INCUBATOR = BLOCKS.registerBlock(
            "incubator",
            IncubatorBlock::new,
            props -> props.strength(1.5F).sound(SoundType.WOOD).noOcclusion());
    public static final DeferredItem<BlockItem> INCUBATOR_ITEM = ITEMS.registerSimpleBlockItem(INCUBATOR);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TroughBlockEntity>> TROUGH_ENTITY =
            BLOCK_ENTITIES.register("trough", () -> new BlockEntityType<>(TroughBlockEntity::new, TROUGH.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FeederBlockEntity>> FEEDER_ENTITY =
            BLOCK_ENTITIES.register("feeding_tray", () -> new BlockEntityType<>(FeederBlockEntity::new, FEEDING_TRAY.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<NestBlockEntity>> NEST_ENTITY =
            BLOCK_ENTITIES.register("nest", () -> new BlockEntityType<>(NestBlockEntity::new, NEST.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<IncubatorBlockEntity>> INCUBATOR_ENTITY =
            BLOCK_ENTITIES.register("incubator", () -> new BlockEntityType<>(IncubatorBlockEntity::new, INCUBATOR.get()));

    private AnimalContent() {}

    private static ResourceKey<EntityType<?>> entityKey(String name) {
        return ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(HfCore.MOD_ID, name));
    }

    public static void register(IEventBus modBus) {
        ENTITIES.register(modBus);
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        COMPONENTS.register(modBus);
        SOUNDS.register(modBus);
        PARTICLES.register(modBus);
        ATTACHMENTS.register(modBus);
        modBus.addListener(AnimalContent::attributes);
    }

    private static void attributes(EntityAttributeCreationEvent event) {
        event.put(COW.get(), HfCowEntity.createAttributes().build());
        event.put(SHEEP.get(), HfSheepEntity.createAttributes().build());
        event.put(CHICKEN.get(), HfChickenEntity.createAttributes().build());
    }

    public static AnimalStats getStats(Entity entity) {
        if (entity == null) {
            return AnimalStats.UNMANAGED;
        }
        return entity.getData(ANIMAL_STATS.get());
    }

    public static void setStats(Entity entity, AnimalStats stats) {
        if (entity != null && stats != null) {
            entity.setData(ANIMAL_STATS.get(), stats);
        }
    }

    public static boolean isManaged(Entity entity) {
        return entity != null && entity.hasData(ANIMAL_STATS.get()) && entity.getData(ANIMAL_STATS.get()).domesticated();
    }
}
