package harvestfestival.mining;

import harvestfestival.core.HfCore;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.ChatFormatting;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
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

    public static final Identifier MINING_NOTE_ID = Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "mining");

    private static final ObtainedListener NO_OP_OBTAINED = (player, stack) -> {};
    private static final MiningNoteListener NO_OP_NOTE = player -> {};
    private static final AtomicReference<ObtainedListener> OBTAINED_LISTENER =
            new AtomicReference<>(NO_OP_OBTAINED);
    private static final AtomicReference<MiningNoteListener> NOTE_LISTENER =
            new AtomicReference<>(NO_OP_NOTE);

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(HfCore.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(HfCore.MOD_ID);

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
                props -> new OreBlock(type, props),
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

    private MiningContent() {}

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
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
}
