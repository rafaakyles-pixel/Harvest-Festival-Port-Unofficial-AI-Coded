package harvestfestival.mining;

import com.mojang.serialization.MapCodec;
import harvestfestival.core.HfCore;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiConsumer;
import java.util.function.Predicate;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Item, block, and listener registrations for Harvest Festival mining base content (Fatia 49-A). */
public final class MiningContent {
    @FunctionalInterface
    public interface ObtainedListener {
        void onObtained(Player player, ItemStack stack);
    }

    @FunctionalInterface
    public interface MiningNoteListener {
        void onMiningNoteTrigger(Player player);
    }

    @FunctionalInterface
    public interface ObtainedCheck {
        boolean hasObtained(Player player, Identifier itemId);
    }

    @FunctionalInterface
    public interface ElevatorNoteListener {
        void onElevatorNoteTrigger(Player player);
    }

    public static final Identifier MINING_NOTE_ID = Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "mining");
    public static final Identifier ELEVATOR_NOTE_ID = Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "elevator");

    private static final ObtainedListener NO_OP_OBTAINED = (player, stack) -> {};
    private static final ObtainedCheck NO_OBTAINED_CHECK = (player, itemId) -> false;
    private static final MiningNoteListener NO_OP_NOTE = player -> {};
    private static final ElevatorNoteListener NO_OP_ELEVATOR_NOTE = player -> {};
    private static final Predicate<Entity> NO_NPC_CHECK = entity -> false;
    private static final BiConsumer<ServerLevel, Integer> NO_OP_MINE_ENTRY = (level, mineId) -> {};
    private static final AtomicReference<ObtainedListener> OBTAINED_LISTENER =
            new AtomicReference<>(NO_OP_OBTAINED);
    private static final AtomicReference<ObtainedCheck> OBTAINED_CHECK =
            new AtomicReference<>(NO_OBTAINED_CHECK);
    private static final AtomicReference<MiningNoteListener> NOTE_LISTENER =
            new AtomicReference<>(NO_OP_NOTE);
    private static final AtomicReference<ElevatorNoteListener> ELEVATOR_NOTE_LISTENER =
            new AtomicReference<>(NO_OP_ELEVATOR_NOTE);
    private static final AtomicReference<Predicate<Entity>> NPC_ENTITY_CHECK =
            new AtomicReference<>(NO_NPC_CHECK);
    private static final AtomicReference<BiConsumer<ServerLevel, Integer>> MINE_ENTRY_HOOK =
            new AtomicReference<>(NO_OP_MINE_ENTRY);

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(HfCore.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(HfCore.MOD_ID);
    private static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.ENTITY_TYPE, HfCore.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, HfCore.MOD_ID);
    private static final DeferredRegister<MapCodec<? extends ChunkGenerator>> CHUNK_GENERATORS =
            DeferredRegister.create(Registries.CHUNK_GENERATOR, HfCore.MOD_ID);
    private static final DeferredRegister<MapCodec<? extends LootItemCondition>> LOOT_CONDITIONS =
            DeferredRegister.create(Registries.LOOT_CONDITION_TYPE, HfCore.MOD_ID);

    public static final DeferredHolder<MapCodec<? extends ChunkGenerator>, MapCodec<MineChunkGenerator>> MINE_CHUNK_GENERATOR =
            CHUNK_GENERATORS.register("mine", () -> MineChunkGenerator.CODEC);

    // 8 mine loot conditions (Fatia 49-B2)
    public static final DeferredHolder<MapCodec<? extends LootItemCondition>, MapCodec<MineLootConditions.FromFloorCondition>> LOOT_FROM =
            LOOT_CONDITIONS.register("from", () -> MineLootConditions.FromFloorCondition.MAP_CODEC);
    public static final DeferredHolder<MapCodec<? extends LootItemCondition>, MapCodec<MineLootConditions.BetweenFloorCondition>> LOOT_BETWEEN =
            LOOT_CONDITIONS.register("between", () -> MineLootConditions.BetweenFloorCondition.MAP_CODEC);
    public static final DeferredHolder<MapCodec<? extends LootItemCondition>, MapCodec<MineLootConditions.Between100FloorCondition>> LOOT_BETWEEN_100 =
            LOOT_CONDITIONS.register("between100", () -> MineLootConditions.Between100FloorCondition.MAP_CODEC);
    public static final DeferredHolder<MapCodec<? extends LootItemCondition>, MapCodec<MineLootConditions.EndsInFloorCondition>> LOOT_ENDS =
            LOOT_CONDITIONS.register("ends", () -> MineLootConditions.EndsInFloorCondition.MAP_CODEC);
    public static final DeferredHolder<MapCodec<? extends LootItemCondition>, MapCodec<MineLootConditions.ExactFloorCondition>> LOOT_EXACT =
            LOOT_CONDITIONS.register("exact", () -> MineLootConditions.ExactFloorCondition.MAP_CODEC);
    public static final DeferredHolder<MapCodec<? extends LootItemCondition>, MapCodec<MineLootConditions.MultipleOfFloorCondition>> LOOT_MULTIPLE =
            LOOT_CONDITIONS.register("multiple", () -> MineLootConditions.MultipleOfFloorCondition.MAP_CODEC);
    public static final DeferredHolder<MapCodec<? extends LootItemCondition>, MapCodec<MineLootConditions.ObtainedCondition>> LOOT_OBTAINED =
            LOOT_CONDITIONS.register("obtained", () -> MineLootConditions.ObtainedCondition.MAP_CODEC);
    public static final DeferredHolder<MapCodec<? extends LootItemCondition>, MapCodec<MineLootConditions.SeasonalCondition>> LOOT_SEASON =
            LOOT_CONDITIONS.register("season", () -> MineLootConditions.SeasonalCondition.MAP_CODEC);

    private static final Map<String, DeferredItem<MiningMaterialItem>> MATERIALS_MUTABLE = new LinkedHashMap<>();
    private static final Map<OreNodeType, DeferredBlock<OreBlock>> ORES_MUTABLE = new LinkedHashMap<>();
    private static final Map<MineStoneBlock.Variant, DeferredBlock<MineStoneBlock>> STONES_MUTABLE = new LinkedHashMap<>();
    private static final Map<String, DeferredBlock<MineDirtBlock>> DIRTS_MUTABLE = new LinkedHashMap<>();

    // 19 exclusive HF materials (copper_ingot, gold_ingot, amethyst_shard, diamond, emerald reuse vanilla)
    public static final DeferredItem<MiningMaterialItem> JUNK_ORE = material("junk_ore", null);
    public static final DeferredItem<MiningMaterialItem> SILVER = material("silver", null);
    public static final DeferredItem<MiningMaterialItem> MYSTRIL = material("mystril", null);
    public static final DeferredItem<MiningMaterialItem> MYTHIC_STONE = material("mythic_stone", ChatFormatting.GREEN);
    public static final DeferredItem<MiningMaterialItem> ADAMANTITE = material("adamantite", null);
    public static final DeferredItem<MiningMaterialItem> AGATE = material("agate", null);
    public static final DeferredItem<MiningMaterialItem> ALEXANDRITE = material("alexandrite", null);
    public static final DeferredItem<MiningMaterialItem> FLUORITE = material("fluorite", null);
    public static final DeferredItem<MiningMaterialItem> MOON_STONE = material("moon_stone", null);
    public static final DeferredItem<MiningMaterialItem> ORICHALC = material("orichalc", null);
    public static final DeferredItem<MiningMaterialItem> PERIDOT = material("peridot", null);
    public static final DeferredItem<MiningMaterialItem> PINK_DIAMOND = material("pink_diamond", null);
    public static final DeferredItem<MiningMaterialItem> RUBY = material("ruby", null);
    public static final DeferredItem<MiningMaterialItem> SAND_ROSE = material("sand_rose", null);
    public static final DeferredItem<MiningMaterialItem> TOPAZ = material("topaz", null);
    public static final DeferredItem<MiningMaterialItem> JADE = material("jade", null);
    public static final DeferredItem<MiningMaterialItem> COIN_COPPER = material("coin_copper", null);
    public static final DeferredItem<MiningMaterialItem> COIN_SILVER = material("coin_silver", null);
    public static final DeferredItem<MiningMaterialItem> COIN_GOLD = material("coin_gold", null);

    // 12 ore nodes
    public static final DeferredBlock<OreBlock> ORE_ROCK = ore(OreNodeType.ROCK);
    public static final DeferredBlock<OreBlock> ORE_COPPER = ore(OreNodeType.COPPER);
    public static final DeferredBlock<OreBlock> ORE_SILVER = ore(OreNodeType.SILVER);
    public static final DeferredBlock<OreBlock> ORE_GOLD = ore(OreNodeType.GOLD);
    public static final DeferredBlock<OreBlock> ORE_MYSTRIL = ore(OreNodeType.MYSTRIL);
    public static final DeferredBlock<OreBlock> ORE_GEM = ore(OreNodeType.GEM);
    public static final DeferredBlock<OreBlock> ORE_EMERALD = ore(OreNodeType.EMERALD);
    public static final DeferredBlock<OreBlock> ORE_DIAMOND = ore(OreNodeType.DIAMOND);
    public static final DeferredBlock<OreBlock> ORE_RUBY = ore(OreNodeType.RUBY);
    public static final DeferredBlock<OreBlock> ORE_AMETHYST = ore(OreNodeType.AMETHYST);
    public static final DeferredBlock<OreBlock> ORE_TOPAZ = ore(OreNodeType.TOPAZ);
    public static final DeferredBlock<OreBlock> ORE_JADE = ore(OreNodeType.JADE);

    // 8 mine stone blocks (real, 6 decorative walls, ladder hole)
    public static final DeferredBlock<MineStoneBlock> MINE_STONE = stone(MineStoneBlock.Variant.REAL);
    public static final DeferredBlock<MineStoneBlock> MINE_STONE_DECORATIVE_BLANK = stone(MineStoneBlock.Variant.DECORATIVE_BLANK);
    public static final DeferredBlock<MineStoneBlock> MINE_STONE_DECORATIVE_PURPLE = stone(MineStoneBlock.Variant.DECORATIVE_PURPLE);
    public static final DeferredBlock<MineStoneBlock> MINE_STONE_DECORATIVE_SILVER = stone(MineStoneBlock.Variant.DECORATIVE_SILVER);
    public static final DeferredBlock<MineStoneBlock> MINE_STONE_DECORATIVE_GREEN = stone(MineStoneBlock.Variant.DECORATIVE_GREEN);
    public static final DeferredBlock<MineStoneBlock> MINE_STONE_DECORATIVE_BLUE = stone(MineStoneBlock.Variant.DECORATIVE_BLUE);
    public static final DeferredBlock<MineStoneBlock> MINE_STONE_DECORATIVE_RED = stone(MineStoneBlock.Variant.DECORATIVE_RED);
    public static final DeferredBlock<MineStoneBlock> MINE_LADDER_HOLE = stone(MineStoneBlock.Variant.LADDER_HOLE);

    // 2 mine dirt blocks (real indestructible, decorative)
    public static final DeferredBlock<MineDirtBlock> MINE_DIRT = dirt("mine_dirt", false);
    public static final DeferredBlock<MineDirtBlock> MINE_DIRT_DECORATIVE = dirt("mine_dirt_decorative", true);

    // Portal, ladders (real indestructible hidden + decorative creative), and escape rope (Fatia 49-B1)
    public static final DeferredBlock<MinePortalBlock> MINE_PORTAL = portal();
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MinePortalBlockEntity>> MINE_PORTAL_BE =
            BLOCK_ENTITIES.register("mine_portal",
                    () -> new BlockEntityType<>(MinePortalBlockEntity::new, MINE_PORTAL.get()));
    public static final DeferredBlock<MineLadderBlock> MINE_LADDER = ladder("mine_ladder", false);
    public static final DeferredBlock<MineLadderBlock> MINE_LADDER_DECORATIVE = ladder("mine_ladder_decorative", true);
    public static final DeferredItem<EscapeRopeItem> ESCAPE_ROPE = ITEMS.registerItem(
            "escape_rope",
            EscapeRopeItem::new,
            props -> props);

    // Manual elevator & cable (Fatia 49-B2)
    public static final DeferredBlock<MineElevatorBlock> MINE_ELEVATOR = BLOCKS.registerBlock(
            "mine_elevator",
            MineElevatorBlock::new,
            props -> props.strength(-1.0F, 60000000.0F)
                    .sound(SoundType.WOOD)
                    .noOcclusion()
                    .noLootTable()
                    .pushReaction(PushReaction.BLOCK)
                    .isValidSpawn((state, level, pos, entity) -> false));
    public static final DeferredItem<MineElevatorBlockItem> MINE_ELEVATOR_ITEM = ITEMS.registerItem(
            "mine_elevator",
            props -> new MineElevatorBlockItem(MINE_ELEVATOR.get(), props),
            props -> props.stacksTo(1).useBlockDescriptionPrefix());
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MineElevatorBlockEntity>> MINE_ELEVATOR_BE =
            BLOCK_ENTITIES.register("mine_elevator",
                    () -> new BlockEntityType<>(MineElevatorBlockEntity::new, MINE_ELEVATOR.get()));
    public static final DeferredItem<ElevatorCableItem> ELEVATOR_CABLE = ITEMS.registerItem(
            "elevator_cable",
            ElevatorCableItem::new,
            props -> props);

    // Dark mine creatures, drops & spawners (Fatia 49-C)
    public static final DeferredHolder<EntityType<?>, EntityType<DarkChickEntity>> DARK_CHICK = ENTITIES.register(
            "dark_chick",
            () -> EntityType.Builder.of(DarkChickEntity::new, MobCategory.MONSTER)
                    .sized(0.4F, 0.7F)
                    .eyeHeight(0.7F)
                    .clientTrackingRange(8)
                    .notInPeaceful()
                    .build(entityKey("dark_chick")));
    public static final DeferredHolder<EntityType<?>, EntityType<DarkChickenEntity>> DARK_CHICKEN = ENTITIES.register(
            "dark_chicken",
            () -> EntityType.Builder.of(DarkChickenEntity::new, MobCategory.MONSTER)
                    .sized(0.4F, 0.7F)
                    .eyeHeight(0.7F)
                    .clientTrackingRange(8)
                    .notInPeaceful()
                    .build(entityKey("dark_chicken")));
    public static final DeferredHolder<EntityType<?>, EntityType<DarkSheepEntity>> DARK_SHEEP = ENTITIES.register(
            "dark_sheep",
            () -> EntityType.Builder.of(DarkSheepEntity::new, MobCategory.MONSTER)
                    .sized(1.4F, 1.4F)
                    .eyeHeight(0.95F * 1.4F)
                    .clientTrackingRange(8)
                    .notInPeaceful()
                    .build(entityKey("dark_sheep")));
    public static final DeferredHolder<EntityType<?>, EntityType<DarkCowEntity>> DARK_COW = ENTITIES.register(
            "dark_cow",
            () -> EntityType.Builder.of(DarkCowEntity::new, MobCategory.MONSTER)
                    .sized(0.9F, 1.4F)
                    .eyeHeight(1.3F)
                    .clientTrackingRange(8)
                    .notInPeaceful()
                    .build(entityKey("dark_cow")));

    public static final DeferredItem<Item> BLACK_FEATHER = ITEMS.registerSimpleItem("black_feather");
    public static final DeferredItem<Item> BLACK_LEATHER = ITEMS.registerSimpleItem("black_leather");
    public static final DeferredItem<DarkSpawnerItem> DARK_COW_SPAWNER = ITEMS.registerItem(
            "dark_cow_spawner",
            props -> new DarkSpawnerItem(DarkMobType.COW, props),
            props -> props);
    public static final DeferredItem<DarkSpawnerItem> DARK_SHEEP_SPAWNER = ITEMS.registerItem(
            "dark_sheep_spawner",
            props -> new DarkSpawnerItem(DarkMobType.SHEEP, props),
            props -> props);
    public static final DeferredItem<DarkSpawnerItem> DARK_CHICKEN_SPAWNER = ITEMS.registerItem(
            "dark_chicken_spawner",
            props -> new DarkSpawnerItem(DarkMobType.CHICKEN, props),
            props -> props);
    public static final DeferredItem<DarkSpawnerItem> DARK_CHICK_SPAWNER = ITEMS.registerItem(
            "dark_chick_spawner",
            props -> new DarkSpawnerItem(DarkMobType.CHICK, props),
            props -> props);

    public static final Map<String, DeferredItem<MiningMaterialItem>> ALL_MATERIALS =
            Collections.unmodifiableMap(MATERIALS_MUTABLE);
    public static final Map<OreNodeType, DeferredBlock<OreBlock>> ALL_ORES =
            Collections.unmodifiableMap(ORES_MUTABLE);
    public static final Map<MineStoneBlock.Variant, DeferredBlock<MineStoneBlock>> ALL_STONES =
            Collections.unmodifiableMap(STONES_MUTABLE);
    public static final Map<String, DeferredBlock<MineDirtBlock>> ALL_DIRTS =
            Collections.unmodifiableMap(DIRTS_MUTABLE);

    private static DeferredItem<MiningMaterialItem> material(String id, ChatFormatting nameColor) {
        DeferredItem<MiningMaterialItem> item = ITEMS.registerItem(
                id,
                props -> new MiningMaterialItem(props, nameColor),
                props -> props);
        MATERIALS_MUTABLE.put(id, item);
        return item;
    }

    private static DeferredBlock<OreBlock> ore(OreNodeType type) {
        DeferredBlock<OreBlock> block = BLOCKS.registerBlock(
                type.blockId(),
                props -> type == OreNodeType.ROCK ? new OreRockBlock(props) : new OreBlock(type, props),
                props -> props.strength(-1.0F, 3600000.0F)
                        .sound(SoundType.STONE)
                        .noOcclusion()
                        .noLootTable()
                        .pushReaction(PushReaction.BLOCK)
                        .isValidSpawn((state, level, pos, entity) -> false));
        ITEMS.registerSimpleBlockItem(block);
        ORES_MUTABLE.put(type, block);
        return block;
    }

    private static DeferredBlock<MineStoneBlock> stone(MineStoneBlock.Variant variant) {
        DeferredBlock<MineStoneBlock> block = BLOCKS.registerBlock(
                variant.blockId(),
                props -> new MineStoneBlock(variant, props),
                props -> {
                    if (variant.decorative()) {
                        return props.strength(4.0F, 14.0F)
                                .sound(SoundType.STONE)
                                .requiresCorrectToolForDrops()
                                .isValidSpawn((state, level, pos, entity) -> false);
                    }
                    return props.strength(-1.0F, 60000000.0F)
                            .sound(SoundType.STONE)
                            .noLootTable()
                            .pushReaction(PushReaction.BLOCK)
                            .isValidSpawn((state, level, pos, entity) -> false);
                });
        if (variant.decorative()) {
            ITEMS.registerItem(
                    variant.blockId(),
                    props -> new CosmeticBlockItem(block.get(), props),
                    props -> props.useBlockDescriptionPrefix());
        } else {
            ITEMS.registerSimpleBlockItem(block);
        }
        STONES_MUTABLE.put(variant, block);
        return block;
    }

    private static DeferredBlock<MineDirtBlock> dirt(String id, boolean decorative) {
        DeferredBlock<MineDirtBlock> block = BLOCKS.registerBlock(
                id,
                props -> new MineDirtBlock(decorative, props),
                props -> decorative
                        ? props.strength(0.5F).sound(SoundType.GRAVEL)
                        : props.strength(-1.0F, 6000000.0F)
                                .sound(SoundType.GRAVEL)
                                .noLootTable()
                                .pushReaction(PushReaction.BLOCK));
        if (decorative) {
            ITEMS.registerItem(
                    id,
                    props -> new CosmeticBlockItem(block.get(), props),
                    props -> props.useBlockDescriptionPrefix());
        } else {
            ITEMS.registerSimpleBlockItem(block);
        }
        DIRTS_MUTABLE.put(id, block);
        return block;
    }

    private static DeferredBlock<MinePortalBlock> portal() {
        DeferredBlock<MinePortalBlock> block = BLOCKS.registerBlock(
                "mine_portal",
                MinePortalBlock::new,
                props -> props.strength(-1.0F, 60000000.0F)
                        .sound(SoundType.STONE)
                        .noLootTable()
                        .pushReaction(PushReaction.BLOCK)
                        .isValidSpawn((state, level, pos, entity) -> false)
                        .lightLevel(state -> state.getValue(MinePortalBlock.KIND) == MinePortalBlock.PortalKind.EXIT ? 15 : 0));
        ITEMS.registerSimpleBlockItem(block);
        return block;
    }

    private static DeferredBlock<MineLadderBlock> ladder(String id, boolean decorative) {
        DeferredBlock<MineLadderBlock> block = BLOCKS.registerBlock(
                id,
                props -> new MineLadderBlock(decorative, props),
                props -> decorative
                        ? props.strength(1.0F).sound(SoundType.WOOD).noOcclusion()
                        : props.strength(-1.0F, 3600000.0F)
                                .sound(SoundType.WOOD)
                                .noOcclusion()
                                .noLootTable()
                                .pushReaction(PushReaction.BLOCK));
        ITEMS.registerSimpleBlockItem(block);
        return block;
    }

    private MiningContent() {}

    private static ResourceKey<EntityType<?>> entityKey(String name) {
        return ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(HfCore.MOD_ID, name));
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        ENTITIES.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        CHUNK_GENERATORS.register(modBus);
        LOOT_CONDITIONS.register(modBus);
        modBus.addListener(MiningContent::registerAttributes);
        modBus.addListener(MiningContent::registerSpawnPlacements);
    }

    private static void registerAttributes(EntityAttributeCreationEvent event) {
        event.put(DARK_CHICK.get(), DarkChickEntity.createAttributes().build());
        event.put(DARK_CHICKEN.get(), DarkChickenEntity.createAttributes().build());
        event.put(DARK_SHEEP.get(), DarkSheepEntity.createAttributes().build());
        event.put(DARK_COW.get(), DarkCowEntity.createAttributes().build());
    }

    private static void registerSpawnPlacements(RegisterSpawnPlacementsEvent event) {
        event.register(
                DARK_CHICK.get(),
                SpawnPlacementTypes.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (type, level, reason, pos, random) -> DarkMobSpawnRules.checkDarkMobSpawnRules(
                        DarkMobType.CHICK, DarkChickEntity.class, type, level, reason, pos, random),
                RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(
                DARK_CHICKEN.get(),
                SpawnPlacementTypes.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (type, level, reason, pos, random) -> DarkMobSpawnRules.checkDarkMobSpawnRules(
                        DarkMobType.CHICKEN, DarkChickenEntity.class, type, level, reason, pos, random),
                RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(
                DARK_SHEEP.get(),
                SpawnPlacementTypes.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (type, level, reason, pos, random) -> DarkMobSpawnRules.checkDarkMobSpawnRules(
                        DarkMobType.SHEEP, DarkSheepEntity.class, type, level, reason, pos, random),
                RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(
                DARK_COW.get(),
                SpawnPlacementTypes.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (type, level, reason, pos, random) -> DarkMobSpawnRules.checkDarkMobSpawnRules(
                        DarkMobType.COW, DarkCowEntity.class, type, level, reason, pos, random),
                RegisterSpawnPlacementsEvent.Operation.REPLACE);
    }

    public static void setObtainedListener(ObtainedListener listener) {
        OBTAINED_LISTENER.set(listener != null ? listener : NO_OP_OBTAINED);
    }

    public static void resetObtainedListener() {
        OBTAINED_LISTENER.set(NO_OP_OBTAINED);
    }

    public static void notifyObtained(Player player, ItemStack stack) {
        if (player != null && stack != null && !stack.isEmpty()) {
            OBTAINED_LISTENER.get().onObtained(player, stack);
        }
    }

    public static void setObtainedCheck(ObtainedCheck check) {
        OBTAINED_CHECK.set(check != null ? check : NO_OBTAINED_CHECK);
    }

    public static void resetObtainedCheck() {
        OBTAINED_CHECK.set(NO_OBTAINED_CHECK);
    }

    public static boolean hasObtained(Player player, Identifier itemId) {
        return player != null && itemId != null && OBTAINED_CHECK.get().hasObtained(player, itemId);
    }

    public static void setMiningNoteListener(MiningNoteListener listener) {
        NOTE_LISTENER.set(listener != null ? listener : NO_OP_NOTE);
    }

    public static void resetMiningNoteListener() {
        NOTE_LISTENER.set(NO_OP_NOTE);
    }

    public static void notifyMiningNote(Player player) {
        if (player != null) {
            NOTE_LISTENER.get().onMiningNoteTrigger(player);
        }
    }

    public static void setElevatorNoteListener(ElevatorNoteListener listener) {
        ELEVATOR_NOTE_LISTENER.set(listener != null ? listener : NO_OP_ELEVATOR_NOTE);
    }

    public static void resetElevatorNoteListener() {
        ELEVATOR_NOTE_LISTENER.set(NO_OP_ELEVATOR_NOTE);
    }

    public static void notifyElevatorNote(Player player) {
        if (player != null) {
            ELEVATOR_NOTE_LISTENER.get().onElevatorNoteTrigger(player);
        }
    }

    public static void setNpcEntityCheck(Predicate<Entity> check) {
        NPC_ENTITY_CHECK.set(check != null ? check : NO_NPC_CHECK);
    }

    public static void resetNpcEntityCheck() {
        NPC_ENTITY_CHECK.set(NO_NPC_CHECK);
    }

    public static boolean isNpcEntity(Entity entity) {
        return entity != null && NPC_ENTITY_CHECK.get().test(entity);
    }

    /** Reserved hook for 49-D (Brandon camp, chest, and sign generation on first mine entry). */
    public static void setMineEntryHook(BiConsumer<ServerLevel, Integer> hook) {
        MINE_ENTRY_HOOK.set(hook != null ? hook : NO_OP_MINE_ENTRY);
    }

    public static void resetMineEntryHook() {
        MINE_ENTRY_HOOK.set(NO_OP_MINE_ENTRY);
    }

    public static void notifyMineEntry(ServerLevel mineLevel, int mineId) {
        if (mineLevel != null) {
            MINE_ENTRY_HOOK.get().accept(mineLevel, mineId);
        }
    }
}
