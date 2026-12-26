package harvestfestival.tools;

import com.google.gson.JsonParser;
import harvestfestival.core.HfTags;
import harvestfestival.core.SmashableContract;
import harvestfestival.crops.CropContent;
import harvestfestival.crops.CropTestSupport;
import harvestfestival.crops.FieldResources;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class SmashingToolTest {
    @TempDir Path directory;

    private static final List<ToolTier> TIERS = List.of(
            ToolTier.BASIC, ToolTier.COPPER, ToolTier.SILVER, ToolTier.GOLD, ToolTier.MYSTRIL);

    @AfterEach
    void tearDown() {
        SmashableContract.reset();
    }

    @Test
    void axesAndHammersMatchOriginalStatsBrokenStateTagsAndHaveNoTreeTasks() throws Exception {
        try (var fixture = new CropTestSupport(directory)) {
            SmashableContract.registerToolResolver(SmashingToolItem::resolve);
            // Temporarily bind vanilla incorrect_for_*_tool tags (CropTestSupport restores tags on close)
            var mergedBlockTags = new HashMap<net.minecraft.tags.TagKey<net.minecraft.world.level.block.Block>, List<net.minecraft.core.Holder<net.minecraft.world.level.block.Block>>>();
            BuiltInRegistries.BLOCK.listTags().forEach(t -> mergedBlockTags.put(t.key(), t.stream().toList()));
            mergedBlockTags.put(net.minecraft.tags.BlockTags.INCORRECT_FOR_STONE_TOOL, List.of(
                    FieldResources.ALL.get("boulder_small").get().builtInRegistryHolder(),
                    FieldResources.ALL.get("boulder_medium").get().builtInRegistryHolder(),
                    FieldResources.ALL.get("boulder_large").get().builtInRegistryHolder()));
            mergedBlockTags.put(net.minecraft.tags.BlockTags.INCORRECT_FOR_IRON_TOOL, List.of(
                    FieldResources.ALL.get("boulder_large").get().builtInRegistryHolder()));
            BuiltInRegistries.BLOCK.prepareTagReload(
                    new net.minecraft.tags.TagLoader.LoadResult<>(net.minecraft.core.registries.Registries.BLOCK, mergedBlockTags)).apply();

            double[] axeDamage = {6, 8, 8, 8, 8};
            double[] axeSpeed = {-3.2, -3.1, -3.1, -3.0, -3.0};
            double[] hammerDamage = {3, 3.5, 4, 4.5, 5};
            double[] eff = {1.5, 2.5, 4.0, 7.0, 10.0};
            float[] smashEffort = {3.0F, 1.25F, 0.333F, 0.222F, 0.055F};
            int[] smashFront = {0, 1, 2, 3, 5};
            int[] wh = {0, 0, 0, 1, 1};
            int[] depth = {0, 0, 2, 0, 2};
            int[] durability = {128, 256, 768, 1152, 3456};
            int[] treeHits = {7, 6, 5, 4, 3};

            List<AxeItem> axes = List.of(
                    ToolContent.AXE.get(), ToolContent.AXE_COPPER.get(), ToolContent.AXE_SILVER.get(),
                    ToolContent.AXE_GOLD.get(), ToolContent.AXE_MYSTRIL.get());
            List<HammerItem> hammers = List.of(
                    ToolContent.HAMMER.get(), ToolContent.HAMMER_COPPER.get(), ToolContent.HAMMER_SILVER.get(),
                    ToolContent.HAMMER_GOLD.get(), ToolContent.HAMMER_MYSTRIL.get());

            for (int i = 0; i < TIERS.size(); i++) {
                ToolTier tier = TIERS.get(i);
                assertEquals(durability[i], tier.durability());
                assertEquals(smashEffort[i], tier.smashingEffort());
                assertEquals(smashFront[i], tier.smashFront());
                assertEquals(eff[i], tier.efficiency());
                assertEquals(wh[i], tier.hammerWidthHeight());
                assertEquals(depth[i], tier.hammerDepth());
                assertEquals(treeHits[i], tier.axeTreeHits());

                ItemStack axeStack = new ItemStack(axes.get(i));
                assertTrue(axeStack.is(HfTags.AXES));
                assertTrue(axeStack.is(ItemTags.AXES));
                assertEquals(axeDamage[i], attr(axeStack, Attributes.ATTACK_DAMAGE), 1e-5);
                assertEquals(axeSpeed[i], attr(axeStack, Attributes.ATTACK_SPEED), 1e-5);
                assertEquals(eff[i], axes.get(i).getDestroySpeed(axeStack, FieldResources.ALL.get("branch_small").get().defaultBlockState()), 1e-5);
                assertEquals(1.0F, axes.get(i).getDestroySpeed(axeStack, Blocks.STONE.defaultBlockState()), 1e-5);

                // Level 100 increases efficiency to (101/50) * base
                axeStack.set(ToolContent.FARM_TOOL_STATE.get(), new FarmToolState(100.0, 0, false));
                assertEquals((float) ((101.0 / 50.0) * eff[i]),
                        axes.get(i).getDestroySpeed(axeStack, FieldResources.ALL.get("branch_small").get().defaultBlockState()), 1e-4);

                // Broken tool stays unusable with 0.05F speed and broken name
                axeStack.setDamageValue(tier.durability());
                assertFalse(SmashingToolItem.canUse(axeStack));
                assertFalse(SmashableContract.resolveTool(axeStack).usable());
                assertEquals(0.05F, axes.get(i).getDestroySpeed(axeStack, FieldResources.ALL.get("branch_small").get().defaultBlockState()), 1e-5);
                assertTrue(axeStack.getHoverName().getString().contains("Broken")
                        || axeStack.getHoverName().getString().contains("quebrado")
                        || axeStack.getHoverName().toString().contains("axe.broken"));

                ItemStack hammerStack = new ItemStack(hammers.get(i));
                assertTrue(hammerStack.is(HfTags.HAMMERS));
                assertTrue(hammerStack.is(ItemTags.PICKAXES));
                assertEquals(hammerDamage[i], attr(hammerStack, Attributes.ATTACK_DAMAGE), 1e-5);
                assertEquals(-3.0, attr(hammerStack, Attributes.ATTACK_SPEED), 1e-5);
                assertEquals(eff[i], hammers.get(i).getDestroySpeed(hammerStack, FieldResources.ALL.get("stone_small").get().defaultBlockState()), 1e-5);
                assertEquals(1.0F, hammers.get(i).getDestroySpeed(hammerStack, FieldResources.ALL.get("branch_small").get().defaultBlockState()), 1e-5);

                // Harvest level check on HF rocks (basic=stone, copper=iron, silver+=diamond+)
                BlockState stoneSmall = FieldResources.ALL.get("stone_small").get().defaultBlockState();
                BlockState boulderSmall = FieldResources.ALL.get("boulder_small").get().defaultBlockState();
                BlockState boulderLarge = FieldResources.ALL.get("boulder_large").get().defaultBlockState();
                assertTrue(hammers.get(i).isCorrectToolForDrops(hammerStack, stoneSmall));
                assertEquals(tier.ordinal() >= ToolTier.COPPER.ordinal(),
                        hammers.get(i).isCorrectToolForDrops(hammerStack, boulderSmall), tier.name());
                assertEquals(tier.ordinal() >= ToolTier.SILVER.ordinal(),
                        hammers.get(i).isCorrectToolForDrops(hammerStack, boulderLarge), tier.name());

                // Broken hammer denies drops on all tiers
                ItemStack brokenHammer = hammerStack.copy();
                brokenHammer.setDamageValue(tier.durability());
                assertFalse(hammers.get(i).isCorrectToolForDrops(brokenHammer, stoneSmall), tier.name());

                // No right-click charge/discharge
                assertEquals(0, axes.get(i).getUseDuration(axeStack, null));
                assertEquals(0, hammers.get(i).getUseDuration(hammerStack, null));
            }
        }
    }

    @Test
    void axeChopStateAndTreeTasksDetectAndFellTreesByTierAndLogsPerTick() throws Exception {
        try (var fixture = new CropTestSupport(directory)) {
            // AxeChopState hit counting, reset on different block, clear, and CODEC round-trip
            ItemStack axe = new ItemStack(ToolContent.AXE_SILVER.get());
            BlockPos base = new BlockPos(0, 64, 0);
            BlockPos other = new BlockPos(2, 64, 0);
            assertEquals(1, AxeChopState.hit(axe, base));
            assertEquals(2, AxeChopState.hit(axe, base));
            var encoded = AxeChopState.CODEC.encodeStart(com.mojang.serialization.JsonOps.INSTANCE, AxeChopState.get(axe)).getOrThrow();
            assertEquals(AxeChopState.get(axe), AxeChopState.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE, encoded).getOrThrow());
            assertEquals(1, AxeChopState.hit(axe, other));
            AxeChopState.clear(axe);
            assertNull(AxeChopState.get(axe));

            // findTree detects vanilla tree and rejects bare log / insufficient leaves / non-log
            Set<BlockPos> logs = new java.util.HashSet<>();
            Set<BlockPos> leaves = new java.util.HashSet<>();
            for (int y = 0; y < 5; y++) logs.add(base.above(y));
            leaves.add(base.offset(0, 5, 0));
            leaves.add(base.offset(1, 4, 0));
            leaves.add(base.offset(-1, 4, 0));
            leaves.add(base.offset(0, 4, 1));
            leaves.add(base.offset(0, 4, -1));
            assertTrue(TreeTasks.findTree(base, logs::contains, leaves::contains));
            assertFalse(TreeTasks.findTree(base.below(), logs::contains, leaves::contains));
            assertFalse(TreeTasks.findTree(base, logs::contains, p -> p.equals(base.offset(0, 5, 0))));

            // Mature HF fruit tree (5+ leaves adjacent to log top) also matches
            Set<BlockPos> hfLogs = Set.of(base, base.above(), base.above(2));
            Set<BlockPos> hfLeaves = Set.of(
                    base.offset(1, 2, 0), base.offset(-1, 2, 0), base.offset(0, 2, 1),
                    base.offset(0, 2, -1), base.offset(0, 3, 0));
            assertTrue(TreeTasks.findTree(base, hfLogs::contains, hfLeaves::contains));

            // ChopSession breaks at most 4 logs per tick, respects canceled log, drops all at player when done
            Set<BlockPos> sessionLogs = new java.util.HashSet<>();
            for (int y = 0; y < 6; y++) sessionLogs.add(base.above(y));
            sessionLogs.add(base.offset(1, 3, 0)); // side branch
            BlockPos canceled = base.above(5);
            List<ItemStack> playerDrops = new ArrayList<>();
            var session = new TreeTasks.ChopSession(base);
            var rule = new ToolEffortSettings.Rule(true, 27, true, true, true, false, false, true, false, false, true, false);
            var adapter = new TreeTasks.WorldAdapter() {
                @Override public boolean available(BlockPos pos) { return true; }
                @Override public boolean isLog(BlockPos pos) { return sessionLogs.contains(pos); }
                @Override public boolean permitted(BlockPos pos) { return true; }
                @Override public boolean canBreak(BlockPos pos) { return !pos.equals(canceled); }
                @Override public List<ItemStack> collectDrops(BlockPos pos) { return List.of(new ItemStack(Items.OAK_LOG, 1)); }
                @Override public boolean remove(BlockPos pos) { return sessionLogs.remove(pos); }
                @Override public void spawnDropsAtPlayer(List<ItemStack> drops) { playerDrops.addAll(drops); }
            };
            int tick1 = session.step(TreeTasks.LOGS_PER_TICK, () -> SmashingToolItem.canUse(axe, ToolTier.SILVER), adapter,
                    () -> SmashingToolItem.performTask(axe, ToolTier.SILVER, false, rule, d -> d, ignored -> {}));
            assertEquals(4, tick1);
            assertFalse(session.isFinished());
            assertTrue(playerDrops.isEmpty(), "Drops spawn only when felling finishes");

            int tick2 = session.step(TreeTasks.LOGS_PER_TICK, () -> SmashingToolItem.canUse(axe, ToolTier.SILVER), adapter,
                    () -> SmashingToolItem.performTask(axe, ToolTier.SILVER, false, rule, d -> d, ignored -> {}));
            assertEquals(2, tick2);
            assertTrue(sessionLogs.contains(canceled));
            // Finish drains remaining empty queue and emits accumulated drops at player
            session.step(TreeTasks.LOGS_PER_TICK, () -> SmashingToolItem.canUse(axe, ToolTier.SILVER), adapter,
                    () -> SmashingToolItem.performTask(axe, ToolTier.SILVER, false, rule, d -> d, ignored -> {}));
            assertTrue(session.isFinished());
            assertEquals(6, playerDrops.stream().mapToInt(ItemStack::getCount).sum());
            assertEquals(6, axe.getDamageValue());

            // Stops immediately when tool hits max durability and keeps broken tool
            ItemStack fragile = new ItemStack(ToolContent.AXE.get());
            fragile.setDamageValue(ToolTier.BASIC.durability() - 1);
            Set<BlockPos> fragileLogs = new java.util.HashSet<>(List.of(base, base.above(), base.above(2)));
            List<ItemStack> fragileDrops = new ArrayList<>();
            var fragileSession = new TreeTasks.ChopSession(base);
            var fragileAdapter = new TreeTasks.WorldAdapter() {
                @Override public boolean available(BlockPos pos) { return true; }
                @Override public boolean isLog(BlockPos pos) { return fragileLogs.contains(pos); }
                @Override public boolean permitted(BlockPos pos) { return true; }
                @Override public boolean canBreak(BlockPos pos) { return true; }
                @Override public List<ItemStack> collectDrops(BlockPos pos) { return List.of(new ItemStack(Items.OAK_LOG, 1)); }
                @Override public boolean remove(BlockPos pos) { return fragileLogs.remove(pos); }
                @Override public void spawnDropsAtPlayer(List<ItemStack> drops) { fragileDrops.addAll(drops); }
            };
            int brokenCount = fragileSession.step(TreeTasks.LOGS_PER_TICK, () -> SmashingToolItem.canUse(fragile, ToolTier.BASIC),
                    fragileAdapter, () -> SmashingToolItem.performTask(fragile, ToolTier.BASIC, false, rule, d -> d, ignored -> {}));
            assertEquals(1, brokenCount);
            assertTrue(fragileSession.isFinished());
            assertEquals(ToolTier.BASIC.durability(), fragile.getDamageValue());
            assertFalse(SmashingToolItem.canUse(fragile));
            assertEquals(1, fragileDrops.size());
        }
    }

    @Test
    void jumpSmashHandlesSurvivalDropsCostsCanceledEventsBrokenStopFarmlandAndCreative() throws Exception {
        try (var fixture = new CropTestSupport(directory)) {
            SmashableContract.registerToolResolver(SmashingToolItem::resolve);
            var rule = new ToolEffortSettings.Rule(true, 27, true, true, true, false, false, true, false, false, true, false);

            assertFalse(SmashingArea.isFallingForSmash(-0.5, -0.5, 2.0, true));
            assertFalse(SmashingArea.isFallingForSmash(0.0, 0.0, 0.0, false));
            assertTrue(SmashingArea.isFallingForSmash(-0.1, 0.0, 0.0, false));
            assertTrue(SmashingArea.isFallingForSmash(0.0, -0.2, 0.0, false));
            assertTrue(SmashingArea.isFallingForSmash(0.0, 0.0, 0.3, false));

            assertEquals(1, SmashingArea.positions(BlockPos.ZERO, ToolTier.BASIC).size());
            assertEquals(9, SmashingArea.positions(BlockPos.ZERO, ToolTier.COPPER).size());
            assertEquals(25, SmashingArea.positions(BlockPos.ZERO, ToolTier.SILVER).size());
            assertEquals(49, SmashingArea.positions(BlockPos.ZERO, ToolTier.GOLD).size());
            assertEquals(121, SmashingArea.positions(BlockPos.ZERO, ToolTier.MYSTRIL).size());

            // Survival Axe jump-smash with canceled position and last-durability stop
            BlockPos anchor = BlockPos.ZERO;
            Map<BlockPos, BlockState> world = new HashMap<>();
            world.put(anchor, FieldResources.ALL.get("branch_small").get().defaultBlockState());
            world.put(anchor.offset(1, 0, 0), FieldResources.ALL.get("branch_medium").get().defaultBlockState());
            world.put(anchor.offset(-1, 0, 0), FieldResources.ALL.get("branch_small").get().defaultBlockState()); // canceled
            world.put(anchor.offset(0, 0, 1), FieldResources.ALL.get("stump_large").get().defaultBlockState()); // too high tier

            List<ItemStack> dropped = new ArrayList<>();
            List<Float> exhaustion = new ArrayList<>();
            ItemStack axeCopper = new ItemStack(ToolContent.AXE_COPPER.get());
            axeCopper.setDamageValue(ToolTier.COPPER.durability() - 2);
            var target = mapSmashTarget(world, Map.of(), Set.of(anchor.offset(-1, 0, 0)), dropped);
            int count = SmashingArea.perform(anchor, ToolContent.AXE_COPPER.get(), axeCopper, false, RandomSource.create(0), target,
                    () -> SmashingToolItem.performTask(axeCopper, ToolTier.COPPER, false, rule, d -> d, exhaustion::add));
            assertEquals(2, count);
            assertEquals(ToolTier.COPPER.durability(), axeCopper.getDamageValue());
            assertFalse(SmashingToolItem.canUse(axeCopper));
            assertEquals(2, exhaustion.size());
            assertEquals(4F / 27F * 1.25F, exhaustion.getFirst(), 1e-6);
            assertEquals(3, dropped.stream().mapToInt(ItemStack::getCount).sum());
            assertTrue(world.containsKey(anchor.offset(-1, 0, 0)));
            assertTrue(world.containsKey(anchor.offset(0, 0, 1)));

            // Hammer jump-smash flattens empty farmland and protects farmland with crop above
            Map<BlockPos, BlockState> farmWorld = new HashMap<>();
            Map<BlockPos, BlockState> above = new HashMap<>();
            farmWorld.put(anchor, Blocks.FARMLAND.defaultBlockState());
            farmWorld.put(anchor.offset(1, 0, 0), Blocks.FARMLAND.defaultBlockState());
            above.put(anchor.offset(1, 0, 0), CropContent.CROP.get().defaultBlockState());
            farmWorld.put(anchor.offset(0, 0, 1), FieldResources.ALL.get("stone_large").get().defaultBlockState());
            List<ItemStack> farmDrops = new ArrayList<>();
            ItemStack hammerSilver = new ItemStack(ToolContent.HAMMER_SILVER.get());
            int hCount = SmashingArea.perform(anchor, ToolContent.HAMMER_SILVER.get(), hammerSilver, false, RandomSource.create(0),
                    mapSmashTarget(farmWorld, above, Set.of(), farmDrops),
                    () -> SmashingToolItem.performTask(hammerSilver, ToolTier.SILVER, false, rule, d -> d, exhaustion::add));
            assertEquals(2, hCount);
            assertTrue(farmWorld.get(anchor).is(Blocks.DIRT));
            assertTrue(farmWorld.get(anchor.offset(1, 0, 0)).is(Blocks.FARMLAND));
            assertTrue(farmWorld.get(anchor.offset(0, 0, 1)).isAir());
            assertEquals(4, farmDrops.getFirst().getCount());
            assertTrue(farmDrops.getFirst().is(Items.STONE));

            // Creative jump-smash clears area without drops, level, damage, or effort
            Map<BlockPos, BlockState> creativeWorld = new HashMap<>();
            creativeWorld.put(anchor, FieldResources.ALL.get("stone_small").get().defaultBlockState());
            creativeWorld.put(anchor.offset(1, 0, 1), FieldResources.ALL.get("boulder_large").get().defaultBlockState());
            List<ItemStack> creativeDrops = new ArrayList<>();
            List<Float> creativeExhaust = new ArrayList<>();
            ItemStack hammerMystril = new ItemStack(ToolContent.HAMMER_MYSTRIL.get());
            int cCount = SmashingArea.perform(anchor, ToolContent.HAMMER_MYSTRIL.get(), hammerMystril, true, RandomSource.create(0),
                    mapSmashTarget(creativeWorld, Map.of(), Set.of(), creativeDrops),
                    () -> SmashingToolItem.performTask(hammerMystril, ToolTier.MYSTRIL, true, rule, d -> d, creativeExhaust::add));
            assertEquals(2, cCount);
            assertTrue(creativeDrops.isEmpty());
            assertTrue(creativeExhaust.isEmpty());
            assertEquals(0, hammerMystril.getDamageValue());
            assertEquals(0.0, FarmToolState.get(hammerMystril).level());
        }
    }

    @Test
    void hammerMiningAreaDimensionsAndSurvivalAndCreativeExecution() throws Exception {
        try (var fixture = new CropTestSupport(directory)) {
            BlockPos anchor = new BlockPos(10, 64, 10);
            assertEquals(1, HammerArea.positions(anchor, Direction.NORTH, Direction.SOUTH, ToolTier.BASIC).size());
            assertEquals(2, HammerArea.positions(anchor, Direction.NORTH, Direction.SOUTH, ToolTier.COPPER).size());
            assertEquals(6, HammerArea.positions(anchor, Direction.NORTH, Direction.SOUTH, ToolTier.SILVER).size());
            assertEquals(9, HammerArea.positions(anchor, Direction.NORTH, Direction.SOUTH, ToolTier.GOLD).size());
            assertEquals(27, HammerArea.positions(anchor, Direction.NORTH, Direction.SOUTH, ToolTier.MYSTRIL).size());

            // Verify all 6 faces and 4 horizontal facings produce distinct valid rectangles containing anchor
            for (Direction face : Direction.values()) {
                for (Direction facing : List.of(Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST)) {
                    List<BlockPos> area = HammerArea.positions(anchor, face, facing, ToolTier.MYSTRIL);
                    assertEquals(27, area.size());
                    assertEquals(27, area.stream().distinct().count());
                    assertTrue(area.contains(anchor));
                }
            }

            // Survival execution: center gets task only (engine owns removal/drops), neighbor removed & harvested
            ItemStack gold = new ItemStack(ToolContent.HAMMER_GOLD.get());
            List<BlockPos> area = HammerArea.positions(anchor, Direction.NORTH, Direction.SOUTH, ToolTier.GOLD);
            AtomicInteger neighborRemoved = new AtomicInteger();
            AtomicInteger neighborHarvested = new AtomicInteger();
            AtomicInteger tasks = new AtomicInteger();
            BlockPos blocked = area.stream().filter(p -> !p.equals(anchor)).findFirst().orElseThrow();
            int mined = HammerArea.perform(anchor, area, gold, false, new HammerArea.Target() {
                @Override public boolean isStone(BlockPos pos) { return true; }
                @Override public HammerArea.Candidate prepare(BlockPos pos, boolean center) {
                    if (pos.equals(blocked)) return null;
                    return new HammerArea.Candidate() {
                        @Override public boolean canHarvest() { return true; }
                        @Override public boolean remove(boolean harvest) {
                            assertTrue(harvest);
                            neighborRemoved.incrementAndGet();
                            return true;
                        }
                        @Override public void destroyed() {}
                        @Override public void harvest() { neighborHarvested.incrementAndGet(); }
                    };
                }
            }, () -> { tasks.incrementAndGet(); return true; });
            assertEquals(8, mined);
            assertEquals(8, tasks.get());
            assertEquals(7, neighborRemoved.get());
            assertEquals(7, neighborHarvested.get());

            // Creative execution: center ignored (engine owns it), neighbors removed without drops/tasks
            AtomicInteger cRemoved = new AtomicInteger();
            AtomicInteger cHarvested = new AtomicInteger();
            AtomicInteger cTasks = new AtomicInteger();
            int cMined = HammerArea.perform(anchor, area, gold, true, new HammerArea.Target() {
                @Override public boolean isStone(BlockPos pos) { return true; }
                @Override public HammerArea.Candidate prepare(BlockPos pos, boolean center) {
                    return new HammerArea.Candidate() {
                        @Override public boolean canHarvest() { return false; }
                        @Override public boolean remove(boolean harvest) {
                            assertFalse(harvest);
                            cRemoved.incrementAndGet();
                            return true;
                        }
                        @Override public void destroyed() {}
                        @Override public void harvest() { cHarvested.incrementAndGet(); }
                    };
                }
            }, () -> { cTasks.incrementAndGet(); return true; });
            assertEquals(8, cMined);
            assertEquals(0, cTasks.get());
            assertEquals(8, cRemoved.get());
            assertEquals(0, cHarvested.get());
        }
    }

    @Test
    void assetsSoundsBlacklistAndHashesMatchMitReference() throws Exception {
        Path root = Path.of("").toAbsolutePath().normalize();
        while (root != null && !Files.isDirectory(root.resolve("reference/original-1.12.2"))) {
            root = root.getParent();
        }
        assertNotNull(root);
        var digest = MessageDigest.getInstance("SHA-256");
        for (String family : List.of("axe", "hammer")) {
            for (String tier : List.of("basic", "copper", "silver", "gold", "mystril")) {
                String texName = family + "_" + tier + ".png";
                Path orig = root.resolve("reference/original-1.12.2/src/main/resources/assets/harvestfestival/textures/items/tools/" + texName);
                Path port = root.resolve("src/main/resources/assets/harvestfestival/textures/item/tools/" + texName);
                assertTrue(Files.isRegularFile(port), "Missing texture " + port);
                assertEquals(HexFormat.of().formatHex(digest.digest(Files.readAllBytes(orig))),
                        HexFormat.of().formatHex(digest.digest(Files.readAllBytes(port))), texName);

                String id = tier.equals("basic") ? family : family + "_" + tier;
                assertTrue(Files.isRegularFile(root.resolve("src/main/resources/assets/harvestfestival/items/" + id + ".json")));
                assertTrue(Files.isRegularFile(root.resolve("src/main/resources/assets/harvestfestival/models/item/" + id + ".json")));
            }
        }
        for (String snd : List.of("smash_wood.ogg", "smash_rock.ogg", "tree1.ogg", "tree2.ogg", "tree3.ogg", "tree_fall.ogg")) {
            Path orig = root.resolve("reference/original-1.12.2/src/main/resources/assets/harvestfestival/sounds/" + snd);
            Path port = root.resolve("src/main/resources/assets/harvestfestival/sounds/" + snd);
            assertTrue(Files.isRegularFile(port), "Missing sound " + port);
            assertEquals(HexFormat.of().formatHex(digest.digest(Files.readAllBytes(orig))),
                    HexFormat.of().formatHex(digest.digest(Files.readAllBytes(port))), snd);
        }
        try (var stream = SmashingToolTest.class.getClassLoader().getResourceAsStream("assets/harvestfestival/sounds.json")) {
            assertNotNull(stream);
            var json = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
            assertTrue(json.has("smash_wood"));
            assertTrue(json.has("smash_rock"));
            assertTrue(json.has("tree_chop"));
            assertTrue(json.has("tree_fall"));
        }
        try (var stream = SmashingToolTest.class.getClassLoader()
                .getResourceAsStream("data/harvestfestival/tags/item/gifts/blacklist.json")) {
            assertNotNull(stream);
            var json = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
            var values = json.getAsJsonArray("values").asList().stream().map(e -> e.getAsString()).toList();
            assertTrue(values.contains("#harvestfestival:axes"));
            assertTrue(values.contains("#harvestfestival:hammers"));
        }
    }

    private static double attr(ItemStack stack, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute) {
        return stack.getOrDefault(DataComponents.ATTRIBUTE_MODIFIERS,
                        net.minecraft.world.item.component.ItemAttributeModifiers.EMPTY)
                .modifiers().stream()
                .filter(m -> m.attribute().equals(attribute))
                .mapToDouble(m -> m.modifier().amount())
                .findFirst().orElse(Double.NaN);
    }

    private static SmashingArea.Target mapSmashTarget(
            Map<BlockPos, BlockState> world,
            Map<BlockPos, BlockState> above,
            Set<BlockPos> canceled,
            List<ItemStack> dropped) {
        return new SmashingArea.Target() {
            @Override public boolean available(BlockPos pos) { return true; }
            @Override public boolean permitted(BlockPos pos) { return true; }
            @Override public BlockState stateAt(BlockPos pos) { return world.getOrDefault(pos, Blocks.AIR.defaultBlockState()); }
            @Override public BlockState aboveStateAt(BlockPos pos) { return above.getOrDefault(pos, Blocks.AIR.defaultBlockState()); }
            @Override public boolean canBreak(BlockPos pos, BlockState state) { return !canceled.contains(pos); }
            @Override public boolean setBlock(BlockPos pos, BlockState next) { world.put(pos, next); return true; }
            @Override public boolean remove(BlockPos pos) { world.put(pos, Blocks.AIR.defaultBlockState()); return true; }
            @Override public void drop(BlockPos pos, List<ItemStack> drops) { dropped.addAll(drops); }
        };
    }
}
