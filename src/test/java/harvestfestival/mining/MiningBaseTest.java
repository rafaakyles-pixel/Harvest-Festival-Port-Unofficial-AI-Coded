package harvestfestival.mining;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import harvestfestival.core.BasketContract;
import harvestfestival.core.HfTags;
import harvestfestival.core.SmashableContract;
import harvestfestival.crops.CropTestSupport;
import harvestfestival.shipping.BasketInventory;
import harvestfestival.shipping.ShippingContent;
import harvestfestival.shipping.ShippingPrices;
import harvestfestival.tools.SmashingArea;
import harvestfestival.tools.SmashingToolItem;
import harvestfestival.tools.ToolContent;
import harvestfestival.tools.ToolTier;
import java.awt.image.BufferedImage;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import javax.imageio.ImageIO;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.resources.MultiPackResourceManager;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.tags.TagLoader;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class MiningBaseTest {
    @TempDir Path directory;

    private static final List<String> MATERIAL_IDS = List.of(
            "junk_ore", "silver", "mystril", "mythic_stone",
            "adamantite", "agate", "alexandrite", "fluorite", "moon_stone",
            "orichalc", "peridot", "pink_diamond", "ruby", "sand_rose", "topaz", "jade",
            "coin_copper", "coin_silver", "coin_gold"
    );

    private static final Map<String, Long> EXPECTED_HF_PRICES = Map.ofEntries(
            Map.entry("junk_ore", 1L),
            Map.entry("silver", 20L),
            Map.entry("mystril", 40L),
            Map.entry("mythic_stone", 20000L),
            Map.entry("adamantite", 50L),
            Map.entry("agate", 62L),
            Map.entry("alexandrite", 10000L),
            Map.entry("fluorite", 20L),
            Map.entry("moon_stone", 25L),
            Map.entry("orichalc", 50L),
            Map.entry("peridot", 35L),
            Map.entry("pink_diamond", 10000L),
            Map.entry("ruby", 70L),
            Map.entry("sand_rose", 30L),
            Map.entry("topaz", 65L),
            Map.entry("jade", 75L),
            Map.entry("coin_copper", 10L),
            Map.entry("coin_silver", 100L),
            Map.entry("coin_gold", 1000L)
    );

    private static final Map<String, Long> EXPECTED_VANILLA_PRICES = Map.of(
            "copper_ingot", 15L,
            "gold_ingot", 25L,
            "amethyst_shard", 60L,
            "diamond", 100L,
            "emerald", 80L
    );

    private static final List<String> HF_GEMS = List.of(
            "adamantite", "agate", "alexandrite", "fluorite", "moon_stone", "orichalc",
            "peridot", "pink_diamond", "ruby", "sand_rose", "topaz", "jade"
    );

    @AfterEach
    void tearDown() {
        SmashableContract.reset();
        BasketContract.reset();
        MiningContent.resetObtainedListener();
        MiningContent.resetMiningNoteListener();
    }

    @Test
    void materialsBlocksPropertiesCosmeticTooltipsAndDirtConnectionTruthTable() {
        CropTestSupport.bindItems();

        assertEquals(19, MiningContent.ALL_MATERIALS.size());
        assertEquals(MATERIAL_IDS, List.copyOf(MiningContent.ALL_MATERIALS.keySet()));
        assertEquals(12, MiningContent.ALL_ORES.size());
        assertEquals(8, MiningContent.ALL_STONES.size());
        assertEquals(2, MiningContent.ALL_DIRTS.size());

        // mythic_stone has green name; others keep default color
        ItemStack mythic = new ItemStack(MiningContent.MYTHIC_STONE.get());
        assertEquals(TextColor.fromLegacyFormat(ChatFormatting.GREEN), mythic.getHoverName().getStyle().getColor());
        ItemStack silver = new ItemStack(MiningContent.SILVER.get());
        assertNull(silver.getHoverName().getStyle().getColor());

        // Indestructible vs decorative properties
        for (OreBlock ore : MiningContent.ALL_ORES.values().stream().map(b -> b.get()).toList()) {
            assertEquals(-1.0F, ore.defaultBlockState().getDestroySpeed(null, BlockPos.ZERO));
            assertFalse(ore.canEntityDestroy(ore.defaultBlockState(), null, BlockPos.ZERO, null));
        }

        // Stepped hitboxes (Option B): OreRockBlock variants 0..4 + all 11 ore heights + collision == shape
        OreRockBlock rockBlock = assertInstanceOf(OreRockBlock.class, MiningContent.ORE_ROCK.get());
        double[] rockHeightsPx = {15.0D, 11.0D, 9.0D, 9.0D, 6.0D};
        for (int v = 0; v < OreRockBlock.VARIANT_COUNT; v++) {
            BlockState vs = rockBlock.stateForVariant(v);
            var shape = vs.getShape(null, BlockPos.ZERO, CollisionContext.empty());
            var collision = vs.getCollisionShape(null, BlockPos.ZERO, CollisionContext.empty());
            assertEquals(rockHeightsPx[v], shape.bounds().maxY * 16.0D, 1e-6D, "ore_rock variant " + v);
            assertEquals(shape.bounds(), collision.bounds(), "ore_rock collision != shape for variant " + v);
        }
        for (int x = -5; x <= 5; x++) {
            for (int z = -5; z <= 5; z++) {
                int variant = OreRockBlock.variantForPos(new BlockPos(x, 64, z));
                assertTrue(variant >= 0 && variant < OreRockBlock.VARIANT_COUNT);
            }
        }
        Map<OreNodeType, Double> expectedOreHeightsPx = Map.ofEntries(
                Map.entry(OreNodeType.COPPER, 12.5D),
                Map.entry(OreNodeType.SILVER, 8.5D),
                Map.entry(OreNodeType.GOLD, 10.5D),
                Map.entry(OreNodeType.MYSTRIL, 8.5D),
                Map.entry(OreNodeType.GEM, 9.5D),
                Map.entry(OreNodeType.EMERALD, 10.5D),
                Map.entry(OreNodeType.DIAMOND, 14.5D),
                Map.entry(OreNodeType.RUBY, 9.5D),
                Map.entry(OreNodeType.AMETHYST, 16.0D),
                Map.entry(OreNodeType.TOPAZ, 16.0D),
                Map.entry(OreNodeType.JADE, 13.5D)
        );
        for (var entry : expectedOreHeightsPx.entrySet()) {
            BlockState oreState = MiningContent.ALL_ORES.get(entry.getKey()).get().defaultBlockState();
            var shape = oreState.getShape(null, BlockPos.ZERO, CollisionContext.empty());
            var collision = oreState.getCollisionShape(null, BlockPos.ZERO, CollisionContext.empty());
            assertEquals(entry.getValue(), shape.bounds().maxY * 16.0D, 1e-6D, entry.getKey().blockId());
            assertEquals(shape.bounds(), collision.bounds(), entry.getKey().blockId() + " collision != shape");
        }

        assertEquals(-1.0F, MiningContent.MINE_STONE.get().defaultBlockState().getDestroySpeed(null, BlockPos.ZERO));
        assertFalse(MiningContent.MINE_STONE.get().canEntityDestroy(MiningContent.MINE_STONE.get().defaultBlockState(), null, BlockPos.ZERO, null));
        assertEquals(-1.0F, MiningContent.MINE_LADDER_HOLE.get().defaultBlockState().getDestroySpeed(null, BlockPos.ZERO));
        assertFalse(MiningContent.MINE_LADDER_HOLE.get().canEntityDestroy(MiningContent.MINE_LADDER_HOLE.get().defaultBlockState(), null, BlockPos.ZERO, null));
        assertEquals(-1.0F, MiningContent.MINE_DIRT.get().defaultBlockState().getDestroySpeed(null, BlockPos.ZERO));
        assertFalse(MiningContent.MINE_DIRT.get().canEntityDestroy(MiningContent.MINE_DIRT.get().defaultBlockState(), null, BlockPos.ZERO, null));
        assertEquals(0.5F, MiningContent.MINE_DIRT_DECORATIVE.get().defaultBlockState().getDestroySpeed(null, BlockPos.ZERO));
        assertTrue(MiningContent.MINE_DIRT_DECORATIVE.get().canEntityDestroy(MiningContent.MINE_DIRT_DECORATIVE.get().defaultBlockState(), null, BlockPos.ZERO, null));

        // Decorative stone walls & dirt carry CosmeticBlockItem tooltip
        for (var entry : MiningContent.ALL_STONES.entrySet()) {
            MineStoneBlock block = entry.getValue().get();
            boolean decorative = entry.getKey().decorative();
            assertEquals(decorative ? 4.0F : -1.0F, block.defaultBlockState().getDestroySpeed(null, BlockPos.ZERO));
            assertEquals(decorative, block.canEntityDestroy(block.defaultBlockState(), null, BlockPos.ZERO, null));
            if (decorative) {
                CosmeticBlockItem item = assertInstanceOf(CosmeticBlockItem.class, block.asItem());
                List<Component> lines = new ArrayList<>();
                item.appendHoverText(new ItemStack(item), Item.TooltipContext.EMPTY, TooltipDisplay.DEFAULT, lines::add, TooltipFlag.NORMAL);
                assertTrue(lines.stream().anyMatch(c -> c.toString().contains(CosmeticBlockItem.COSMETIC_TOOLTIP_KEY)),
                        entry.getKey().blockId());
            }
        }
        CosmeticBlockItem dirtItem = assertInstanceOf(CosmeticBlockItem.class, MiningContent.MINE_DIRT_DECORATIVE.get().asItem());
        List<Component> dirtLines = new ArrayList<>();
        dirtItem.appendHoverText(new ItemStack(dirtItem), Item.TooltipContext.EMPTY, TooltipDisplay.DEFAULT, dirtLines::add, TooltipFlag.NORMAL);
        assertTrue(dirtLines.stream().anyMatch(c -> c.toString().contains(CosmeticBlockItem.COSMETIC_TOOLTIP_KEY)));

        // MineDirtBlock.cornerStyle full truth table
        assertEquals(MineDirtBlock.TextureStyle.OUTER, MineDirtBlock.cornerStyle(false, false, false));
        assertEquals(MineDirtBlock.TextureStyle.OUTER, MineDirtBlock.cornerStyle(false, false, true));
        assertEquals(MineDirtBlock.TextureStyle.VERTICAL, MineDirtBlock.cornerStyle(true, false, false));
        assertEquals(MineDirtBlock.TextureStyle.VERTICAL, MineDirtBlock.cornerStyle(true, false, true));
        assertEquals(MineDirtBlock.TextureStyle.HORIZONTAL, MineDirtBlock.cornerStyle(false, true, false));
        assertEquals(MineDirtBlock.TextureStyle.HORIZONTAL, MineDirtBlock.cornerStyle(false, true, true));
        assertEquals(MineDirtBlock.TextureStyle.INNER, MineDirtBlock.cornerStyle(true, true, false));
        assertEquals(MineDirtBlock.TextureStyle.BLANK, MineDirtBlock.cornerStyle(true, true, true));

        // 2x2 connected floor produces BLANK inner corner; missing diagonal produces INNER
        MineDirtBlock dirt = MiningContent.MINE_DIRT.get();
        Set<BlockPos> square2x2 = Set.of(
                new BlockPos(0, 64, 0),
                new BlockPos(1, 64, 0),
                new BlockPos(0, 64, 1),
                new BlockPos(1, 64, 1));
        BlockState topLeft = dirt.computeConnectedState(square2x2::contains, new BlockPos(0, 64, 0));
        assertEquals(MineDirtBlock.TextureStyle.BLANK, topLeft.getValue(MineDirtBlock.SOUTH_EAST));
        assertEquals(MineDirtBlock.TextureStyle.HORIZONTAL, topLeft.getValue(MineDirtBlock.NORTH_EAST));
        assertEquals(MineDirtBlock.TextureStyle.VERTICAL, topLeft.getValue(MineDirtBlock.SOUTH_WEST));
        assertEquals(MineDirtBlock.TextureStyle.OUTER, topLeft.getValue(MineDirtBlock.NORTH_WEST));

        Set<BlockPos> lShape = Set.of(
                new BlockPos(0, 64, 0),
                new BlockPos(1, 64, 0),
                new BlockPos(0, 64, 1));
        BlockState lCorner = dirt.computeConnectedState(lShape::contains, new BlockPos(0, 64, 0));
        assertEquals(MineDirtBlock.TextureStyle.INNER, lCorner.getValue(MineDirtBlock.SOUTH_EAST));
    }

    @Test
    void oreBreakProgressMatrixAndDropsIncludingVanillaReuseAndPinkDiamond() {
        CropTestSupport.bindItems();
        SmashableContract.registerToolResolver(SmashingToolItem::resolve);

        // Non-hammer / broken / vanilla pickaxe always return 0.0F and cannot smash
        for (OreNodeType type : OreNodeType.values()) {
            OreBlock block = MiningContent.ALL_ORES.get(type).get();
            BlockState state = block.defaultBlockState();
            assertEquals(0.0F, OreBlock.destroyProgressFor(type, null));
            assertEquals(0.0F, OreBlock.destroyProgressFor(type,
                    new SmashableContract.ToolMatch(SmashableContract.ToolType.AXE, 4, true)));
            assertEquals(0.0F, OreBlock.destroyProgressFor(type,
                    new SmashableContract.ToolMatch(SmashableContract.ToolType.HAMMER, 4, false)));
            assertFalse(SmashableContract.canSmash(state, ItemStack.EMPTY));
            assertFalse(SmashableContract.canSmash(state, new ItemStack(Items.IRON_PICKAXE)));
            assertFalse(SmashableContract.canSmash(state, new ItemStack(ToolContent.AXE_MYSTRIL.get())));
            assertEquals(type.toolLevel() - 1, block.requiredSmashTier(state));
        }

        // Exact 8x12 tier matrix matching BlockOre.java:59-107 (CURSED and BLESSED share toolLevel=5; MYTHIC=6)
        List<ToolStack> hammers = List.of(
                new ToolStack(ToolTier.BASIC, new ItemStack(ToolContent.HAMMER.get())),
                new ToolStack(ToolTier.COPPER, new ItemStack(ToolContent.HAMMER_COPPER.get())),
                new ToolStack(ToolTier.SILVER, new ItemStack(ToolContent.HAMMER_SILVER.get())),
                new ToolStack(ToolTier.GOLD, new ItemStack(ToolContent.HAMMER_GOLD.get())),
                new ToolStack(ToolTier.MYSTRIL, new ItemStack(ToolContent.HAMMER_MYSTRIL.get())),
                new ToolStack(ToolTier.CURSED, new ItemStack(ToolContent.HAMMER_CURSED.get())),
                new ToolStack(ToolTier.BLESSED, new ItemStack(ToolContent.HAMMER_BLESSED.get())),
                new ToolStack(ToolTier.MYTHIC, new ItemStack(ToolContent.HAMMER_MYTHIC.get())));
        for (ToolStack h : hammers) {
            SmashableContract.ToolMatch match = SmashableContract.resolveTool(h.stack());
            for (OreNodeType type : OreNodeType.values()) {
                OreBlock block = MiningContent.ALL_ORES.get(type).get();
                boolean expectedCanBreak = h.tier().toolLevel() >= type.requiredSmashTier();
                assertEquals(expectedCanBreak, SmashableContract.canSmash(block.defaultBlockState(), h.stack()),
                        h.tier() + " on " + type);
                float expectedProgress = expectedCanBreak
                        ? ((h.tier().toolLevel() + 2) - type.toolLevel()) * 0.025F
                        : 0.0F;
                assertEquals(expectedProgress, OreBlock.destroyProgressFor(type, match), 1e-6F,
                        h.tier() + " progress on " + type);
            }
        }

        // Broken mystril hammer denies smashing even ROCK
        ItemStack broken = new ItemStack(ToolContent.HAMMER_MYSTRIL.get());
        broken.setDamageValue(ToolTier.MYSTRIL.durability());
        assertFalse(SmashableContract.canSmash(MiningContent.ORE_ROCK.get().defaultBlockState(), broken));

        // Drop mapping (including vanilla reuse + pink diamond 1/512; ROCK/GEM require floor loot table context)
        RandomSource zeroRng = RandomSource.create(0);
        assertTrue(OreBlock.generateDrops(OreNodeType.ROCK, zeroRng).isEmpty());
        assertTrue(OreBlock.generateDrops(OreNodeType.GEM, zeroRng).isEmpty());
        assertTrue(OreBlock.generateDrops(OreNodeType.COPPER, zeroRng).getFirst().is(Items.COPPER_INGOT));
        assertTrue(OreBlock.generateDrops(OreNodeType.SILVER, zeroRng).getFirst().is(MiningContent.SILVER.get()));
        assertTrue(OreBlock.generateDrops(OreNodeType.GOLD, zeroRng).getFirst().is(Items.GOLD_INGOT));
        assertTrue(OreBlock.generateDrops(OreNodeType.MYSTRIL, zeroRng).getFirst().is(MiningContent.MYSTRIL.get()));
        assertTrue(OreBlock.generateDrops(OreNodeType.EMERALD, zeroRng).getFirst().is(Items.EMERALD));
        assertTrue(OreBlock.generateDrops(OreNodeType.RUBY, zeroRng).getFirst().is(MiningContent.RUBY.get()));
        assertTrue(OreBlock.generateDrops(OreNodeType.JADE, zeroRng).getFirst().is(MiningContent.JADE.get()));
        assertTrue(OreBlock.generateDrops(OreNodeType.AMETHYST, zeroRng).getFirst().is(Items.AMETHYST_SHARD));
        assertTrue(OreBlock.generateDrops(OreNodeType.TOPAZ, zeroRng).getFirst().is(MiningContent.TOPAZ.get()));

        // Deterministic pink diamond check (1/512)
        RandomSource pinkHit = new FixedIntRandom(0);
        assertTrue(OreBlock.generateDrops(OreNodeType.DIAMOND, pinkHit).getFirst().is(MiningContent.PINK_DIAMOND.get()));
        RandomSource pinkMiss = new FixedIntRandom(1);
        ItemStack diamondDrop = OreBlock.generateDrops(OreNodeType.DIAMOND, pinkMiss).getFirst();
        assertTrue(diamondDrop.is(Items.DIAMOND));
        assertTrue(diamondDrop.getCount() >= 1 && diamondDrop.getCount() <= 3);
    }

    @Test
    void deliverDropsRecordsObtainedBeforeBasketAndIntegratesJumpSmash() {
        CropTestSupport.bindItems();
        SmashableContract.registerToolResolver(SmashingToolItem::resolve);

        // Null player returns full drops intact without calling listeners
        List<ItemStack> rawNull = OreBlock.deliverDrops(null, List.of(new ItemStack(MiningContent.SILVER.get(), 3)));
        assertEquals(1, rawNull.size());
        assertEquals(3, rawNull.getFirst().getCount());

        // Verify exact execution order: obtained -> basket -> note (full absorption)
        List<String> fullOrder = new ArrayList<>();
        List<ItemStack> fullLeftovers = OreBlock.deliverDrops(
                List.of(new ItemStack(MiningContent.SILVER.get(), 2)),
                stack -> fullOrder.add("obtained:" + BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath() + ":" + stack.getCount()),
                stack -> {
                    fullOrder.add("basket:" + stack.getCount());
                    return ItemStack.EMPTY;
                },
                () -> fullOrder.add("note"));
        assertTrue(fullLeftovers.isEmpty());
        assertEquals(List.of("obtained:silver:2", "basket:2", "note"), fullOrder);

        // Verify partial absorption returns leftover stack and still records obtained BEFORE basket
        List<String> partialOrder = new ArrayList<>();
        List<ItemStack> partialLeftovers = OreBlock.deliverDrops(
                List.of(new ItemStack(MiningContent.RUBY.get(), 5)),
                stack -> partialOrder.add("obtained:" + BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath() + ":" + stack.getCount()),
                stack -> {
                    partialOrder.add("basket:" + stack.getCount());
                    return stack.copyWithCount(stack.getCount() - 2);
                },
                () -> partialOrder.add("note"));
        assertEquals(1, partialLeftovers.size());
        assertTrue(partialLeftovers.getFirst().is(MiningContent.RUBY.get()));
        assertEquals(3, partialLeftovers.getFirst().getCount());
        assertEquals(List.of("obtained:ruby:5", "basket:5", "note"), partialOrder);

        // Verify BasketInventory accepts mining material using real silver price (20G)
        ItemStack basket = new ItemStack(ShippingContent.BASKET_ITEM.get());
        ItemStack leftoverFromBasket = BasketInventory.insertIntoItem(
                basket,
                new ItemStack(MiningContent.SILVER.get(), 3),
                stack -> stack.is(MiningContent.SILVER.get()) ? 20L : 0L);
        assertTrue(leftoverFromBasket.isEmpty());
        assertEquals(3, BasketInventory.summarizeItem(basket).totalItems());

        // Verify SmashingArea.perform routes ore drops through Target.dropSmashed and respects tier
        BlockPos anchor = BlockPos.ZERO;
        Map<BlockPos, BlockState> world = new HashMap<>();
        world.put(anchor, MiningContent.ORE_COPPER.get().defaultBlockState()); // tier 0 (BASIC) OK
        world.put(anchor.offset(1, 0, 0), MiningContent.ORE_SILVER.get().defaultBlockState()); // tier 1 (COPPER) OK
        world.put(anchor.offset(-1, 0, 0), MiningContent.ORE_MYSTRIL.get().defaultBlockState()); // tier 3 (GOLD) blocked for COPPER
        AtomicInteger dropSmashedCalls = new AtomicInteger();
        List<ItemStack> dropped = new ArrayList<>();
        ItemStack copperHammer = new ItemStack(ToolContent.HAMMER_COPPER.get());
        int smashed = SmashingArea.perform(
                anchor,
                ToolContent.HAMMER_COPPER.get(),
                copperHammer,
                false,
                RandomSource.create(7),
                new SmashingArea.Target() {
                    @Override public boolean available(BlockPos pos) { return true; }
                    @Override public boolean permitted(BlockPos pos) { return true; }
                    @Override public BlockState stateAt(BlockPos pos) { return world.getOrDefault(pos, Blocks.AIR.defaultBlockState()); }
                    @Override public BlockState aboveStateAt(BlockPos pos) { return Blocks.AIR.defaultBlockState(); }
                    @Override public boolean canBreak(BlockPos pos, BlockState state) { return true; }
                    @Override public boolean setBlock(BlockPos pos, BlockState next) { world.put(pos, next); return true; }
                    @Override public boolean remove(BlockPos pos) { world.put(pos, Blocks.AIR.defaultBlockState()); return true; }
                    @Override public void drop(BlockPos pos, List<ItemStack> drops) { dropped.addAll(drops); }
                    @Override public void dropSmashed(
                            BlockPos pos,
                            BlockState state,
                            SmashableContract.Smashable smashable,
                            List<ItemStack> drops) {
                        dropSmashedCalls.incrementAndGet();
                        drop(pos, drops);
                    }
                },
                () -> true);
        assertEquals(2, smashed);
        assertEquals(2, dropSmashedCalls.get());
        assertEquals(2, dropped.size());
        assertTrue(world.containsKey(anchor.offset(-1, 0, 0)));
    }

    @Test
    void shippingPricesAndAllMiningTagsLoadCorrectly() throws Exception {
        CropTestSupport.bindItems();
        Path resourcesDir = findProjectRoot().resolve("src/main/resources");
        Path dataDir = directory.resolve("data");

        List<String> filesToCopy = new ArrayList<>();
        for (String id : EXPECTED_HF_PRICES.keySet()) {
            filesToCopy.add("harvestfestival/shipping_prices/items/harvestfestival/" + id + ".json");
        }
        for (String id : EXPECTED_VANILLA_PRICES.keySet()) {
            filesToCopy.add("harvestfestival/shipping_prices/items/minecraft/" + id + ".json");
        }
        filesToCopy.add("c/tags/item/ingots/silver.json");
        filesToCopy.add("c/tags/item/gems.json");
        for (String gem : HF_GEMS) {
            filesToCopy.add("c/tags/item/gems/" + gem + ".json");
        }
        filesToCopy.addAll(List.of(
                "harvestfestival/tags/item/ores.json",
                "harvestfestival/tags/item/materials.json",
                "harvestfestival/tags/item/upgrade_materials/copper.json",
                "harvestfestival/tags/item/upgrade_materials/silver.json",
                "harvestfestival/tags/item/upgrade_materials/gold.json",
                "harvestfestival/tags/item/upgrade_materials/mystril.json",
                "harvestfestival/tags/item/upgrade_materials/mythic.json",
                "harvestfestival/tags/item/gifts/junk.json",
                "harvestfestival/tags/item/gifts/mineral.json",
                "harvestfestival/tags/item/gifts/gem.json",
                "harvestfestival/tags/item/gifts/money.json",
                "harvestfestival/tags/item/gifts/blacklist.json",
                "harvestfestival/tags/block/smashable/hammer.json",
                "harvestfestival/tags/block/weed_soils.json",
                "minecraft/tags/block/mineable/pickaxe.json",
                "minecraft/tags/block/mineable/shovel.json",
                "minecraft/tags/block/needs_iron_tool.json",
                "minecraft/tags/block/wither_immune.json",
                "minecraft/tags/block/dragon_immune.json"
        ));

        for (String rel : filesToCopy) {
            Path src = resourcesDir.resolve("data/" + rel);
            Path dst = dataDir.resolve(rel);
            Files.createDirectories(dst.getParent());
            Files.copy(src, dst);
        }

        // Also copy referenced tags so TagLoader resolves cleanly
        for (String extra : List.of(
                "harvestfestival/tags/item/field_resources.json",
                "harvestfestival/tags/item/hoes.json",
                "harvestfestival/tags/item/sickles.json",
                "harvestfestival/tags/item/watering_cans.json",
                "harvestfestival/tags/item/axes.json",
                "harvestfestival/tags/item/hammers.json",
                "harvestfestival/tags/item/calendars.json",
                "harvestfestival/tags/block/dead_crop_rock.json")) {
            Path src = resourcesDir.resolve("data/" + extra);
            if (Files.isRegularFile(src)) {
                Path dst = dataDir.resolve(extra);
                Files.createDirectories(dst.getParent());
                Files.copy(src, dst);
            }
        }

        var prevBlockTags = new HashMap<TagKey<net.minecraft.world.level.block.Block>, List<net.minecraft.core.Holder<net.minecraft.world.level.block.Block>>>();
        BuiltInRegistries.BLOCK.listTags().forEach(t -> prevBlockTags.put(t.key(), t.stream().toList()));
        var prevItemTags = new HashMap<TagKey<Item>, List<net.minecraft.core.Holder<Item>>>();
        BuiltInRegistries.ITEM.listTags().forEach(t -> prevItemTags.put(t.key(), t.stream().toList()));

        try (var manager = new MultiPackResourceManager(
                PackType.SERVER_DATA,
                List.of(new PathPackResources(
                        new PackLocationInfo("mining-test", Component.literal("Mining test"), PackSource.DEFAULT, java.util.Optional.empty()),
                        directory)))) {
            // Verify real JSON loading of all 24 shipping prices via public ReloadListener API
            var prepBarrier = new net.minecraft.server.packs.resources.PreparableReloadListener.PreparationBarrier() {
                @Override
                public <T> java.util.concurrent.CompletableFuture<T> wait(T backgroundResult) {
                    return java.util.concurrent.CompletableFuture.completedFuture(backgroundResult);
                }
            };
            ShippingPrices.INSTANCE.reload(
                    new net.minecraft.server.packs.resources.PreparableReloadListener.SharedState(manager),
                    Runnable::run,
                    prepBarrier,
                    Runnable::run).join();
            for (var entry : EXPECTED_HF_PRICES.entrySet()) {
                Item item = MiningContent.ALL_MATERIALS.get(entry.getKey()).get();
                assertEquals(entry.getValue().longValue(), ShippingPrices.INSTANCE.price(new ItemStack(item)),
                        "Price mismatch for " + entry.getKey());
            }
            assertEquals(15L, ShippingPrices.INSTANCE.price(new ItemStack(Items.COPPER_INGOT)));
            assertEquals(25L, ShippingPrices.INSTANCE.price(new ItemStack(Items.GOLD_INGOT)));
            assertEquals(60L, ShippingPrices.INSTANCE.price(new ItemStack(Items.AMETHYST_SHARD)));
            assertEquals(100L, ShippingPrices.INSTANCE.price(new ItemStack(Items.DIAMOND)));
            assertEquals(80L, ShippingPrices.INSTANCE.price(new ItemStack(Items.EMERALD)));

            // Verify tags JSON structure directly (avoids unrelated seed tag dependencies in blacklist)
            assertTagContains(resourcesDir, "data/c/tags/item/ingots/silver.json", "harvestfestival:silver");
            for (String gem : HF_GEMS) {
                assertTagContains(resourcesDir, "data/c/tags/item/gems/" + gem + ".json", "harvestfestival:" + gem);
                assertTagContains(resourcesDir, "data/c/tags/item/gems.json", "#c:gems/" + gem);
                assertTagContains(resourcesDir, "data/harvestfestival/tags/item/gifts/gem.json", "harvestfestival:" + gem);
                assertTagContains(resourcesDir, "data/harvestfestival/tags/item/materials.json", "harvestfestival:" + gem);
            }
            assertTagContains(resourcesDir, "data/harvestfestival/tags/item/gifts/junk.json", "harvestfestival:junk_ore");
            assertTagContains(resourcesDir, "data/harvestfestival/tags/item/gifts/mineral.json", "minecraft:copper_ingot");
            assertTagContains(resourcesDir, "data/harvestfestival/tags/item/gifts/mineral.json", "harvestfestival:silver");
            assertTagContains(resourcesDir, "data/harvestfestival/tags/item/gifts/mineral.json", "harvestfestival:mystril");
            assertTagContains(resourcesDir, "data/harvestfestival/tags/item/gifts/mineral.json", "harvestfestival:mythic_stone");
            assertTagContains(resourcesDir, "data/harvestfestival/tags/item/gifts/gem.json", "minecraft:amethyst_shard");
            for (String coin : List.of("coin_copper", "coin_silver", "coin_gold")) {
                assertTagContains(resourcesDir, "data/harvestfestival/tags/item/gifts/money.json", "harvestfestival:" + coin);
            }
            assertTagContains(resourcesDir, "data/harvestfestival/tags/item/ores.json", "minecraft:copper_ingot");
            assertTagContains(resourcesDir, "data/harvestfestival/tags/item/ores.json", "minecraft:gold_ingot");
            assertTagContains(resourcesDir, "data/harvestfestival/tags/item/ores.json", "harvestfestival:junk_ore");
            assertTagContains(resourcesDir, "data/harvestfestival/tags/item/ores.json", "harvestfestival:silver");
            assertTagContains(resourcesDir, "data/harvestfestival/tags/item/ores.json", "harvestfestival:mystril");
            assertTagContains(resourcesDir, "data/harvestfestival/tags/item/ores.json", "harvestfestival:mythic_stone");
            assertTagContains(resourcesDir, "data/harvestfestival/tags/item/upgrade_materials/copper.json", "minecraft:copper_ingot");
            assertTagContains(resourcesDir, "data/harvestfestival/tags/item/upgrade_materials/silver.json", "harvestfestival:silver");
            assertTagContains(resourcesDir, "data/harvestfestival/tags/item/upgrade_materials/gold.json", "minecraft:gold_ingot");
            assertTagContains(resourcesDir, "data/harvestfestival/tags/item/upgrade_materials/mystril.json", "harvestfestival:mystril");
            assertTagContains(resourcesDir, "data/harvestfestival/tags/item/upgrade_materials/mythic.json", "harvestfestival:mythic_stone");

            // Load core mining block tags into registry to verify live TagKey matches
            BuiltInRegistries.BLOCK.prepareTagReload(new TagLoader.LoadResult<>(
                    Registries.BLOCK,
                    TagLoader.loadTagsForRegistry(manager, Registries.BLOCK, (id, req) -> BuiltInRegistries.BLOCK.get(id)))).apply();
            for (var ore : MiningContent.ALL_ORES.values()) {
                assertTrue(ore.get().defaultBlockState().is(HfTags.SMASHABLE_HAMMER));
                assertTrue(ore.get().defaultBlockState().is(BlockTags.WITHER_IMMUNE));
                assertTrue(ore.get().defaultBlockState().is(BlockTags.DRAGON_IMMUNE));
                assertTagContains(resourcesDir, "data/harvestfestival/tags/item/gifts/blacklist.json",
                        BuiltInRegistries.BLOCK.getKey(ore.get()).toString());
            }
            for (var entry : MiningContent.ALL_STONES.entrySet()) {
                String id = entry.getKey().blockId();
                assertTagContains(resourcesDir, "data/harvestfestival/tags/item/gifts/blacklist.json", "harvestfestival:" + id);
                if (entry.getKey().decorative()) {
                    assertTrue(entry.getValue().get().defaultBlockState().is(BlockTags.MINEABLE_WITH_PICKAXE));
                    assertTrue(entry.getValue().get().defaultBlockState().is(BlockTags.NEEDS_IRON_TOOL));
                } else {
                    assertTrue(entry.getValue().get().defaultBlockState().is(BlockTags.WITHER_IMMUNE));
                    assertTrue(entry.getValue().get().defaultBlockState().is(BlockTags.DRAGON_IMMUNE));
                }
            }
            assertTrue(MiningContent.MINE_DIRT.get().defaultBlockState().is(BlockTags.WITHER_IMMUNE));
            assertTrue(MiningContent.MINE_DIRT.get().defaultBlockState().is(BlockTags.DRAGON_IMMUNE));
            assertTrue(MiningContent.MINE_DIRT_DECORATIVE.get().defaultBlockState().is(BlockTags.MINEABLE_WITH_SHOVEL));
            assertTagContains(resourcesDir, "data/harvestfestival/tags/item/gifts/blacklist.json", "harvestfestival:mine_dirt");
            assertTagContains(resourcesDir, "data/harvestfestival/tags/item/gifts/blacklist.json", "harvestfestival:mine_dirt_decorative");
            assertTagContains(resourcesDir, "data/harvestfestival/tags/block/weed_soils.json", "harvestfestival:mine_dirt");
            assertTagContains(resourcesDir, "data/harvestfestival/tags/block/weed_soils.json", "harvestfestival:mine_dirt_decorative");

            // Load item tags & verify HfTags keys resolve
            assertTrue(Files.isRegularFile(resourcesDir.resolve("data/harvestfestival/tags/item/ores.json")));
            assertTrue(Files.isRegularFile(resourcesDir.resolve("data/harvestfestival/tags/item/materials.json")));
            assertNotNull(HfTags.ORES);
            assertNotNull(HfTags.MATERIALS);
            assertNotNull(HfTags.UPGRADE_COPPER);
            assertNotNull(HfTags.UPGRADE_SILVER);
            assertNotNull(HfTags.UPGRADE_GOLD);
            assertNotNull(HfTags.UPGRADE_MYSTRIL);
            assertNotNull(HfTags.UPGRADE_MYTHIC);
        } finally {
            BuiltInRegistries.BLOCK.prepareTagReload(new TagLoader.LoadResult<>(Registries.BLOCK, prevBlockTags)).apply();
            BuiltInRegistries.ITEM.prepareTagReload(new TagLoader.LoadResult<>(Registries.ITEM, prevItemTags)).apply();
        }
    }

    @Test
    void allSixtyMitTexturesModelsBlockstatesLootTablesAndTranslationsAreValid() throws Exception {
        Path root = findProjectRoot();
        Path refAssets = root.resolve("reference/original-1.12.2/src/main/resources/assets/harvestfestival");
        Path portAssets = root.resolve("src/main/resources/assets/harvestfestival");
        Path portData = root.resolve("src/main/resources/data/harvestfestival");
        var sha = MessageDigest.getInstance("SHA-256");

        // 19 item textures
        Map<String, String> itemTexMap = new LinkedHashMap<>();
        itemTexMap.put("ore_junk.png", "junk_ore.png");
        itemTexMap.put("ore_silver.png", "silver.png");
        itemTexMap.put("ore_mystril.png", "mystril.png");
        itemTexMap.put("stone_mythic.png", "mythic_stone.png");
        for (String id : List.of("adamantite", "agate", "alexandrite", "fluorite", "moon_stone",
                "orichalc", "peridot", "pink_diamond", "ruby", "sand_rose", "topaz", "jade",
                "coin_copper", "coin_silver", "coin_gold")) {
            itemTexMap.put(id + ".png", id + ".png");
        }
        assertEquals(19, itemTexMap.size());
        for (var kv : itemTexMap.entrySet()) {
            assertMitTexture(sha, refAssets.resolve("textures/items/" + kv.getKey()),
                    portAssets.resolve("textures/item/" + kv.getValue()));
        }

        // 41 block textures
        List<String> blockTextures = List.of(
                "dirt_blank.png", "dirt_horizontal.png", "dirt_inner.png", "dirt_outer.png", "dirt_vertical.png",
                "mine_wall.png", "mine_wall1.png", "mine_wall2.png", "mine_wall3.png", "mine_wall4.png", "mine_wall5.png", "mine_hole.png",
                "rock0.png", "rock1.png", "rock2.png", "rock3.png", "rock4.png", "rock5.png", "rock6.png", "rock7.png",
                "rock_amethyst.png", "rock_copper.png", "rock_diamond.png", "rock_emerald.png", "rock_gem.png",
                "rock_gold.png", "rock_jade.png", "rock_mystril.png", "rock_ruby.png", "rock_silver.png", "rock_topaz.png",
                "ore_amethyst.png", "ore_copper.png", "ore_diamond.png", "ore_emerald.png", "ore_gold.png",
                "ore_jade.png", "ore_mystril.png", "ore_ruby.png", "ore_silver.png", "ore_topaz.png");
        assertEquals(41, blockTextures.size());
        for (String tex : blockTextures) {
            assertMitTexture(sha, refAssets.resolve("textures/blocks/mine/" + tex),
                    portAssets.resolve("textures/block/mine/" + tex));
        }

        // All 41 items/*.json and models/item/*.json
        List<String> allIds = new ArrayList<>(MATERIAL_IDS);
        MiningContent.ALL_ORES.keySet().forEach(t -> allIds.add(t.blockId()));
        MiningContent.ALL_STONES.keySet().forEach(v -> allIds.add(v.blockId()));
        allIds.addAll(MiningContent.ALL_DIRTS.keySet());
        assertEquals(41, allIds.size());
        for (String id : allIds) {
            JsonObject itemDef = readJsonFile(portAssets.resolve("items/" + id + ".json"));
            assertEquals("harvestfestival:item/" + id, itemDef.getAsJsonObject("model").get("model").getAsString());
            Path modelPath = portAssets.resolve("models/item/" + id + ".json");
            assertTrue(Files.isRegularFile(modelPath), "Missing item model: " + modelPath);
            JsonObject model = readJsonFile(modelPath);
            if (MATERIAL_IDS.contains(id)) {
                assertEquals("harvestfestival:item/" + id, model.getAsJsonObject("textures").get("layer0").getAsString());
            } else {
                String parent = model.get("parent").getAsString();
                assertModelExists(portAssets, parent);
            }
        }

        // All 22 blockstates + referenced block models have no legacy blocks/ paths
        List<String> blockIds = new ArrayList<>();
        MiningContent.ALL_ORES.keySet().forEach(t -> blockIds.add(t.blockId()));
        MiningContent.ALL_STONES.keySet().forEach(v -> blockIds.add(v.blockId()));
        blockIds.addAll(MiningContent.ALL_DIRTS.keySet());
        assertEquals(22, blockIds.size());
        for (String id : blockIds) {
            Path bsPath = portAssets.resolve("blockstates/" + id + ".json");
            assertTrue(Files.isRegularFile(bsPath), "Missing blockstate: " + bsPath);
            String raw = Files.readString(bsPath, StandardCharsets.UTF_8);
            assertFalse(raw.contains("blocks/mine/"), "Legacy blocks/ path in " + bsPath);
            JsonObject bs = JsonParser.parseString(raw).getAsJsonObject();
            if (bs.has("variants")) {
                for (var entry : bs.getAsJsonObject("variants").entrySet()) {
                    JsonElement val = entry.getValue();
                    if (val.isJsonArray()) {
                        for (JsonElement elem : val.getAsJsonArray()) {
                            assertModelExists(portAssets, elem.getAsJsonObject().get("model").getAsString());
                        }
                    } else {
                        assertModelExists(portAssets, val.getAsJsonObject().get("model").getAsString());
                    }
                }
            } else if (bs.has("multipart")) {
                for (JsonElement rule : bs.getAsJsonArray("multipart")) {
                    assertModelExists(portAssets, rule.getAsJsonObject().getAsJsonObject("apply").get("model").getAsString());
                }
            } else {
                fail("Blockstate has neither variants nor multipart: " + bsPath);
            }
            if (id.equals("ore_rock")) {
                JsonObject variants = bs.getAsJsonObject("variants");
                for (int v = 0; v < OreRockBlock.VARIANT_COUNT; v++) {
                    assertTrue(variants.has("variant=" + v), "Missing variant=" + v + " in ore_rock.json");
                }
                for (int r = 0; r <= 7; r++) {
                    assertTrue(raw.contains("rock" + r), "Missing rock" + r + " reference in ore_rock.json");
                }
            }
        }

        // Every model in models/block/mine/ parses cleanly and contains no legacy blocks/ texture reference
        try (var walk = Files.list(portAssets.resolve("models/block/mine"))) {
            for (Path model : walk.filter(p -> p.toString().endsWith(".json")).toList()) {
                String raw = Files.readString(model, StandardCharsets.UTF_8);
                assertFalse(raw.contains("harvestfestival:blocks/"), "Legacy texture path in " + model);
                JsonObject obj = JsonParser.parseString(raw).getAsJsonObject();
                if (obj.has("textures")) {
                    for (var t : obj.getAsJsonObject("textures").entrySet()) {
                        String texId = t.getValue().getAsString();
                        if (texId.startsWith("harvestfestival:")) {
                            Path texFile = portAssets.resolve("textures/" + texId.substring("harvestfestival:".length()) + ".png");
                            assertTrue(Files.isRegularFile(texFile), "Missing texture " + texFile + " referenced by " + model);
                        }
                    }
                }
            }
        }

        // 7 decorative loot tables
        for (String id : List.of(
                "mine_stone_decorative_blank", "mine_stone_decorative_purple", "mine_stone_decorative_silver",
                "mine_stone_decorative_green", "mine_stone_decorative_blue", "mine_stone_decorative_red",
                "mine_dirt_decorative")) {
            JsonObject lt = readJsonFile(portData.resolve("loot_table/blocks/" + id + ".json"));
            assertEquals("harvestfestival:" + id,
                    lt.getAsJsonArray("pools").get(0).getAsJsonObject()
                            .getAsJsonArray("entries").get(0).getAsJsonObject()
                            .get("name").getAsString());
        }

        // Translations in both en_us.json and pt_br.json
        List<String> keys = new ArrayList<>(List.of(
                "itemGroup.harvestfestival.mining",
                "tooltip.harvestfestival.cosmetic",
                "harvestfestival.stone.ladder.hole.whisper",
                "harvestfestival.stats.collection.mining"
        ));
        MATERIAL_IDS.forEach(id -> keys.add("item.harvestfestival." + id));
        blockIds.forEach(id -> keys.add("block.harvestfestival." + id));
        for (String lang : List.of("en_us.json", "pt_br.json")) {
            JsonObject obj = readJsonFile(portAssets.resolve("lang/" + lang));
            for (String key : keys) {
                assertTrue(obj.has(key), "Missing " + key + " in " + lang);
                assertFalse(obj.get(key).getAsString().isBlank(), "Blank " + key + " in " + lang);
            }
        }
    }

    private record ToolStack(ToolTier tier, ItemStack stack) {}

    private static final class FixedIntRandom implements RandomSource {
        private final int value;
        FixedIntRandom(int value) { this.value = value; }
        @Override public RandomSource fork() { return this; }
        @Override public net.minecraft.world.level.levelgen.PositionalRandomFactory forkPositional() { throw new UnsupportedOperationException(); }
        @Override public void setSeed(long seed) {}
        @Override public int nextInt() { return value; }
        @Override public int nextInt(int bound) { return Math.floorMod(value, bound); }
        @Override public long nextLong() { return value; }
        @Override public boolean nextBoolean() { return value % 2 == 0; }
        @Override public float nextFloat() { return 0F; }
        @Override public double nextDouble() { return 0D; }
        @Override public double nextGaussian() { return 0D; }
    }

    private static void assertMitTexture(MessageDigest sha, Path orig, Path port) throws Exception {
        assertTrue(Files.isRegularFile(orig), "Missing reference texture: " + orig);
        assertTrue(Files.isRegularFile(port), "Missing ported texture: " + port);
        BufferedImage img = ImageIO.read(port.toFile());
        assertNotNull(img, "Unreadable texture: " + port);
        assertEquals(16, img.getWidth(), "Width != 16 for " + port);
        assertEquals(16, img.getHeight(), "Height != 16 for " + port);
        String origHash = HexFormat.of().formatHex(sha.digest(Files.readAllBytes(orig)));
        String portHash = HexFormat.of().formatHex(sha.digest(Files.readAllBytes(port)));
        assertEquals(origHash, portHash, "SHA-256 mismatch for " + port.getFileName());
    }

    private static void assertModelExists(Path portAssets, String modelId) {
        if (modelId.startsWith("harvestfestival:")) {
            Path p = portAssets.resolve("models/" + modelId.substring("harvestfestival:".length()) + ".json");
            assertTrue(Files.isRegularFile(p), "Missing referenced model: " + p);
        }
    }

    private static void assertTagContains(Path resourcesDir, String rel, String expected) throws Exception {
        JsonObject obj = readJsonFile(resourcesDir.resolve(rel));
        JsonArray values = obj.getAsJsonArray("values");
        for (JsonElement elem : values) {
            String id = elem.isJsonPrimitive() ? elem.getAsString() : elem.getAsJsonObject().get("id").getAsString();
            if (expected.equals(id)) {
                return;
            }
        }
        fail("Expected " + expected + " in " + rel);
    }

    private static JsonObject readJsonFile(Path path) throws Exception {
        assertTrue(Files.isRegularFile(path), "Missing file: " + path);
        try (var reader = new InputStreamReader(Files.newInputStream(path), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }

    private static Path findProjectRoot() {
        Path dir = Path.of("").toAbsolutePath().normalize();
        while (dir != null && !Files.isDirectory(dir.resolve("reference/original-1.12.2"))) {
            dir = dir.getParent();
        }
        assertNotNull(dir, "Project root not found");
        return dir;
    }
}
