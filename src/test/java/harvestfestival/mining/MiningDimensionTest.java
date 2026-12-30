package harvestfestival.mining;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.serialization.JsonOps;
import harvestfestival.calendar.Season;
import harvestfestival.crops.CropTestSupport;
import harvestfestival.mining.command.MineCommands;
import java.awt.image.BufferedImage;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import javax.imageio.ImageIO;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.resources.MultiPackResourceManager;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.tags.TagLoader;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.biome.FixedBiomeSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class MiningDimensionTest {
    @TempDir Path directory;

    @AfterEach
    void tearDown() {
        MineOreRegistry.INSTANCE.reset();
        MineSavedData.clearCache();
        MineChunkGenerator.clearAllCaches();
        MiningContent.resetNpcEntityCheck();
        MiningContent.resetMineEntryHook();
    }

    @Test
    void mineMathMatchesOriginalConstantsFloorsHolesOreChanceAndOverworldReturn() {
        assertEquals(6, MineMath.FLOOR_HEIGHT);
        assertEquals(42, MineMath.MAX_FLOORS);
        assertEquals(10, MineMath.CHUNK_BOUNDARY);
        assertEquals(0, MineMath.COPPER_FLOOR);
        assertEquals(43, MineMath.SILVER_FLOOR);
        assertEquals(85, MineMath.GOLD_FLOOR);
        assertEquals(127, MineMath.MYSTRIL_FLOOR);
        assertEquals(29, MineMath.HOLE_FLOORS.size());

        // Floor and mineId coordinates
        assertEquals(1, MineMath.getFloor(0, 247));
        assertEquals(42, MineMath.getFloor(0, 1));
        assertEquals(43, MineMath.getFloor(10, 247));
        assertEquals(84, MineMath.getFloor(10, 1));
        assertEquals(0, MineMath.getMineId(0));
        assertEquals(0, MineMath.getMineId(9));
        assertEquals(1, MineMath.getMineId(10));
        assertEquals(2, MineMath.getMineId(new BlockPos(0, 64, 320)));

        // Portal floors
        assertTrue(MineMath.isFloorWithPortal(1));
        assertTrue(MineMath.isFloorWithPortal(42));
        assertTrue(MineMath.isFloorWithPortal(43));
        assertTrue(MineMath.isFloorWithPortal(84));
        assertFalse(MineMath.isFloorWithPortal(0));
        assertFalse(MineMath.isFloorWithPortal(2));
        assertTrue(MineMath.isTopPortalFloor(1));
        assertTrue(MineMath.isTopPortalFloor(43));
        assertFalse(MineMath.isTopPortalFloor(42));
        assertEquals(247, MineMath.portalBaseYForFloor(1));
        assertEquals(1, MineMath.portalBaseYForFloor(42));

        // Hole floors: all 29 fixed + 1/4 above 127
        for (int floor : MineMath.HOLE_FLOORS) {
            assertTrue(MineMath.isHoleFloor(floor, new FixedNextIntRandom(3)), "Fixed hole floor " + floor);
        }
        assertFalse(MineMath.isHoleFloor(12, new FixedNextIntRandom(0)));
        assertFalse(MineMath.isHoleFloor(128, new FixedNextIntRandom(1)));
        assertTrue(MineMath.isHoleFloor(128, new FixedNextIntRandom(0)));

        // Ore chance bounds and 17/13/11/7 modifiers
        assertEquals(18, MineMath.getOreChance(Season.SPRING, 1, new FixedNextIntRandom(10)));
        assertEquals(10, MineMath.getOreChance(Season.SPRING, 1, new FixedNextIntRandom(0)));
        assertEquals(14, MineMath.getOreChance(Season.WINTER, 1, new FixedNextIntRandom(8)));
        assertEquals(7, MineMath.getOreChance(Season.WINTER, 1, new FixedNextIntRandom(0)));
        assertEquals(6, MineMath.getOreChance(Season.WINTER, 7, new FixedNextIntRandom(0))); // 7 - 1 clamped to 6
        assertEquals(8, MineMath.getOreChance(Season.SPRING, 17, new FixedNextIntRandom(0))); // 10 - 5 clamped to 8
        assertEquals(12, MineMath.getOreChance(Season.SPRING, 13, new FixedNextIntRandom(5))); // 15 - 3
        assertEquals(13, MineMath.getOreChance(Season.SPRING, 11, new FixedNextIntRandom(5))); // 15 - 2
        assertEquals(14, MineMath.getOreChance(Season.SPRING, 7, new FixedNextIntRandom(5)));  // 15 - 1

        // Overworld return pos & yaw for all 4 rotations
        BlockPos front = new BlockPos(100, 64, 200);
        assertEquals(new BlockPos(88, 61, 200), MineMath.overworldReturnPos(front, Rotation.NONE));
        assertEquals(new BlockPos(100, 61, 188), MineMath.overworldReturnPos(front, Rotation.CLOCKWISE_90));
        assertEquals(new BlockPos(112, 61, 200), MineMath.overworldReturnPos(front, Rotation.CLOCKWISE_180));
        assertEquals(new BlockPos(100, 61, 212), MineMath.overworldReturnPos(front, Rotation.COUNTERCLOCKWISE_90));
        assertEquals(270.0F, MineMath.overworldReturnYaw(Rotation.NONE));
        assertEquals(0.0F, MineMath.overworldReturnYaw(Rotation.CLOCKWISE_90));
        assertEquals(90.0F, MineMath.overworldReturnYaw(Rotation.CLOCKWISE_180));
        assertEquals(180.0F, MineMath.overworldReturnYaw(Rotation.COUNTERCLOCKWISE_90));
    }

    @Test
    void oreRegistryLoadsRealJsonTablesWithWeightsWeedAndOreRockVariants() throws Exception {
        CropTestSupport.bindItems();
        Path resourcesDir = findProjectRoot().resolve("src/main/resources/data/harvestfestival/mining/ores");
        Map<Identifier, Resource> resources = new LinkedHashMap<>();
        try (var walk = Files.list(resourcesDir)) {
            for (Path file : walk.filter(p -> p.toString().endsWith(".json")).sorted().toList()) {
                Identifier id = Identifier.fromNamespaceAndPath("harvestfestival", "mining/ores/" + file.getFileName());
                byte[] bytes = Files.readAllBytes(file);
                resources.put(id, new Resource(null, () -> new java.io.ByteArrayInputStream(bytes)));
            }
        }
        List<String> warnings = new ArrayList<>();
        var table = MineOreRegistry.read(resources, id -> BuiltInRegistries.BLOCK.containsKey(id), warnings::add);
        assertTrue(warnings.isEmpty(), "Unexpected warnings: " + warnings);

        // Standard total weight: 40 + 100 + 6 + 6 + 7 + 5 + 8 + 6 + 5 + 4 + 5 + 3 = 195
        assertEquals(195.0D, table.pool(Season.SPRING).totalWeight(), 1e-6D);
        assertEquals(195.0D, table.pool(Season.SUMMER).totalWeight(), 1e-6D);
        assertEquals(195.0D, table.pool(Season.AUTUMN).totalWeight(), 1e-6D);
        // Winter total weight: 110 + 9 + 5 + 6 + 10 + 6 + 10 + 7 + 5 + 4 + 5 + 3 = 180
        assertEquals(180.0D, table.pool(Season.WINTER).totalWeight(), 1e-6D);

        assertTrue(table.pool(Season.SPRING).entries().stream()
                .anyMatch(e -> e.blockId().equals(Identifier.parse("harvestfestival:weed")) && e.weight() == 40.0D));
        assertTrue(table.pool(Season.SPRING).entries().stream()
                .anyMatch(e -> e.blockId().equals(Identifier.parse("harvestfestival:ore_jade")) && e.minFloor() == 85));
        assertTrue(table.pool(Season.WINTER).entries().stream()
                .anyMatch(e -> e.blockId().equals(Identifier.parse("harvestfestival:ore_gem")) && e.weight() == 5.0D));
        assertTrue(table.pool(Season.WINTER).entries().stream()
                .anyMatch(e -> e.blockId().equals(Identifier.parse("harvestfestival:ore_jade")) && e.minFloor() == 127));

        MineOreRegistry.INSTANCE.setForTest(table);
        // First entry in Spring (weed, weight 40/195) resolved at floor 1
        BlockState weedState = MineOreRegistry.INSTANCE.pickBlockState(
                Season.SPRING, 1, new BlockPos(5, 248, 5), new FixedDoubleRandom(0.01D)).orElseThrow();
        assertEquals(Identifier.parse("harvestfestival:weed"), BuiltInRegistries.BLOCK.getKey(weedState.getBlock()));

        // OreRockBlock variant is deterministic per position
        BlockPos posA = new BlockPos(12, 248, 34);
        BlockState rock1 = MineOreRegistry.INSTANCE.pickBlockState(
                Season.SPRING, 1, posA, new FixedDoubleRandom(0.35D)).orElseThrow();
        BlockState rock2 = MineOreRegistry.INSTANCE.pickBlockState(
                Season.SPRING, 1, posA, new FixedDoubleRandom(0.35D)).orElseThrow();
        assertInstanceOf(OreRockBlock.class, rock1.getBlock());
        assertEquals(rock1, rock2);
        assertEquals(OreRockBlock.variantForPos(posA), rock1.getValue(OreRockBlock.VARIANT));

        // Silver entry (min_floor 43) rejected on floor 1
        assertTrue(table.pickBlockId(Season.SPRING, 1, new FixedDoubleRandom(0.80D)).isEmpty());
        assertEquals(Optional.of(Identifier.parse("harvestfestival:ore_silver")),
                table.pickBlockId(Season.SPRING, 43, new FixedDoubleRandom(0.80D)));
    }

    @Test
    void layoutGeneratorChunkCacheBugFixesAndSavedDataCodec() {
        CropTestSupport.bindItems();

        // Deterministic layout generation independent of call order
        var colA = MineLayoutGenerator.generateColumn(12345L, 0, 0, Season.SPRING);
        var colB = MineLayoutGenerator.generateColumn(12345L, 0, 0, Season.SPRING);
        assertEquals(MineMath.MAX_FLOORS, colA.floors().length);
        for (int f = 0; f < MineMath.MAX_FLOORS; f++) {
            assertEquals(colA.floors()[f].ladderX(), colB.floors()[f].ladderX());
            assertEquals(colA.floors()[f].ladderZ(), colB.floors()[f].ladderZ());
            assertTrue(colA.floors()[f].ladderX() >= 0 && colA.floors()[f].ladderX() < MineMath.SECTION_SIZE);
            assertTrue(colA.floors()[f].ladderZ() >= 0 && colA.floors()[f].ladderZ() < MineMath.SECTION_SIZE);
            int floorNum = MineMath.getFloor(0, f * MineMath.FLOOR_HEIGHT);
            if (MineMath.isFloorWithPortal(floorNum)) {
                assertTrue(colA.floors()[f].hasPortal(), "Portal floor " + floorNum + " must precompute portal coords");
                assertEquals(colA.floors()[f].portalX(), colB.floors()[f].portalX());
                assertEquals(colA.floors()[f].portalZ(), colB.floors()[f].portalZ());
                assertEquals(colA.floors()[f].portalAxisX(), colB.floors()[f].portalAxisX());
                assertTrue(colA.floors()[f].portalX() >= 0 && colA.floors()[f].portalX() < MineMath.SECTION_SIZE);
                assertTrue(colA.floors()[f].portalZ() >= 0 && colA.floors()[f].portalZ() < MineMath.SECTION_SIZE);
            } else {
                assertFalse(colA.floors()[f].hasPortal(), "Non-portal floor " + floorNum + " must not have portal");
            }
        }

        // Generator instance cache clears cleanly via clearAllCaches()
        MineChunkGenerator gen = new MineChunkGenerator(new FixedBiomeSource(null));
        gen.getOrGenerateSection(99L, 0, 0, Season.WINTER);
        assertEquals(1, gen.cachedSectionCount());
        MineChunkGenerator.clearAllCaches();
        assertEquals(0, gen.cachedSectionCount());

        // Fix #1: MiningChunk.java:244 bug (x - 1 >= 16 -> x - 1 >= 0) in isZLineAir
        BlockState[][][] buffer = new BlockState[16][MineMath.WORLD_HEIGHT][16];
        BlockState wall = MiningContent.MINE_STONE.get().defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();
        for (int x = 0; x < 16; x++) {
            for (int y = 0; y < 8; y++) {
                for (int z = 0; z < 16; z++) {
                    buffer[x][y][z] = wall;
                }
            }
        }
        buffer[4][1][5] = air;
        buffer[4][1][6] = air;
        buffer[4][1][7] = air;
        assertTrue(MineChunkGenerator.isZLineWall(buffer, 5, 1, 6, MiningContent.MINE_STONE.get()));
        assertTrue(MineChunkGenerator.isZLineAir(buffer, 5, 1, 6),
                "isZLineAir must detect air on the x - 1 side (fixed from x - 1 >= 16)");

        // Fix #2: MineTeleporter.scanForPortalCenter returns the actual toCheck position
        BlockPos expectedCenter = new BlockPos(12, 247, 34);
        BlockState centerState = MiningContent.MINE_PORTAL.get().defaultBlockState()
                .setValue(MinePortalBlock.KIND, MinePortalBlock.PortalKind.EXIT);
        BlockPos scanned = MineTeleporter.scanForPortalCenter(0, 1,
                pos -> pos.equals(expectedCenter) ? centerState : wall);
        assertEquals(expectedCenter, scanned);

        // MineSavedData atomic setPortalIfAbsent + codec round-trip + miner flag
        var saved = new MineSavedData();
        assertTrue(saved.setPortalIfAbsent(0, 1, expectedCenter));
        assertFalse(saved.setPortalIfAbsent(0, 1, new BlockPos(1, 2, 3)));
        assertEquals(Optional.of(expectedCenter), saved.getPortal(0, 1));
        assertTrue(saved.markGeneratedMiner(0));
        assertFalse(saved.markGeneratedMiner(0));
        assertTrue(saved.hasGeneratedMiner(0));

        Tag nbt = MineSavedData.CODEC.encodeStart(NbtOps.INSTANCE, saved).getOrThrow();
        MineSavedData reloaded = MineSavedData.CODEC.parse(NbtOps.INSTANCE, nbt).getOrThrow();
        assertEquals(Optional.of(expectedCenter), reloaded.getPortal(0, 1));
        assertTrue(reloaded.hasGeneratedMiner(0));
    }

    @Test
    void portalVariantsLightCollisionNpcFilterLaddersHoleOpeningAndEscapeRope() {
        CropTestSupport.bindItems();

        MinePortalBlock portal = MiningContent.MINE_PORTAL.get();
        assertEquals(3, MinePortalBlock.PortalKind.values().length);
        assertEquals(6, portal.getStateDefinition().getPossibleStates().size());
        assertEquals(-1.0F, portal.defaultBlockState().getDestroySpeed(null, BlockPos.ZERO));
        assertFalse(portal.canEntityDestroy(portal.defaultBlockState(), null, BlockPos.ZERO, null));
        assertEquals(net.minecraft.world.level.block.RenderShape.INVISIBLE,
                portal.defaultBlockState().getRenderShape());
        assertNotNull(portal.newBlockEntity(BlockPos.ZERO, portal.defaultBlockState()));

        // Light 15 only on EXIT portal kind
        for (MinePortalBlock.PortalKind kind : MinePortalBlock.PortalKind.values()) {
            for (Direction.Axis axis : List.of(Direction.Axis.X, Direction.Axis.Z)) {
                BlockState s = portal.defaultBlockState()
                        .setValue(MinePortalBlock.KIND, kind)
                        .setValue(MinePortalBlock.AXIS, axis);
                assertEquals(kind == MinePortalBlock.PortalKind.EXIT ? 15 : 0, s.getLightEmission(),
                        kind + "/" + axis);
            }
        }

        // Passable collision (Shapes.empty()) and 2px recessed outline shapes
        BlockState pStateX = portal.defaultBlockState().setValue(MinePortalBlock.AXIS, Direction.Axis.X);
        BlockState pStateZ = portal.defaultBlockState().setValue(MinePortalBlock.AXIS, Direction.Axis.Z);
        assertTrue(pStateX.getCollisionShape(null, BlockPos.ZERO, CollisionContext.empty()).isEmpty());
        assertTrue(pStateZ.getCollisionShape(null, BlockPos.ZERO, CollisionContext.empty()).isEmpty());
        assertEquals(2.0D, pStateX.getShape(null, BlockPos.ZERO, CollisionContext.empty()).bounds().minZ * 16.0D, 1e-6D);
        assertEquals(14.0D, pStateX.getShape(null, BlockPos.ZERO, CollisionContext.empty()).bounds().maxZ * 16.0D, 1e-6D);
        assertEquals(2.0D, pStateZ.getShape(null, BlockPos.ZERO, CollisionContext.empty()).bounds().minX * 16.0D, 1e-6D);
        assertEquals(14.0D, pStateZ.getShape(null, BlockPos.ZERO, CollisionContext.empty()).bounds().maxX * 16.0D, 1e-6D);

        // Rotation toggles horizontal axis on 90/270 deg
        assertEquals(Direction.Axis.Z, pStateX.rotate(Rotation.CLOCKWISE_90).getValue(MinePortalBlock.AXIS));
        assertEquals(Direction.Axis.X, pStateZ.rotate(Rotation.COUNTERCLOCKWISE_90).getValue(MinePortalBlock.AXIS));
        assertEquals(Direction.Axis.X, pStateX.rotate(Rotation.CLOCKWISE_180).getValue(MinePortalBlock.AXIS));

        // Portal entity filter separates eligibility (post-handlePortal cooldown) from entry cooldown
        assertFalse(MinePortalBlock.isEligiblePortalEntity(null));
        assertFalse(MinePortalBlock.canEntityUsePortal(null));
        MiningContent.setNpcEntityCheck(entity -> true);
        assertFalse(MiningContent.isNpcEntity(null));
        MiningContent.resetNpcEntityCheck();

        // isIrreplaceableByAir preserves weeds, ore nodes, and portals while allowing mine stone carving
        BlockState weedBlockState = BuiltInRegistries.BLOCK.getOptional(Identifier.parse("harvestfestival:weed"))
                .orElseThrow().defaultBlockState();
        assertTrue(MineChunkGenerator.isIrreplaceableByAir(weedBlockState));
        assertTrue(MineChunkGenerator.isIrreplaceableByAir(MiningContent.ORE_ROCK.get().defaultBlockState()));
        assertTrue(MineChunkGenerator.isIrreplaceableByAir(portal.defaultBlockState()));
        assertFalse(MineChunkGenerator.isIrreplaceableByAir(MiningContent.MINE_STONE.get().defaultBlockState()));
        assertFalse(MineChunkGenerator.isIrreplaceableByAir(MiningContent.MINE_DIRT.get().defaultBlockState()));
        assertFalse(MineChunkGenerator.isIrreplaceableByAir(MiningContent.MINE_LADDER.get().defaultBlockState()));
        assertFalse(MineChunkGenerator.isIrreplaceableByAir(MiningContent.MINE_LADDER_HOLE.get().defaultBlockState()));
        assertFalse(MineChunkGenerator.isIrreplaceableByAir(Blocks.AIR.defaultBlockState()));

        // placePortal1x2 places exactly 2 vertical blocks with expected kind & axis
        BlockState[][][] buf = new BlockState[16][MineMath.WORLD_HEIGHT][16];
        BlockState airState = Blocks.AIR.defaultBlockState();
        for (int x = 0; x < 16; x++) {
            for (int y = 0; y < 8; y++) {
                for (int z = 0; z < 16; z++) {
                    buf[x][y][z] = airState;
                }
            }
        }
        MineChunkGenerator.placePortal1x2(buf, 5, 1, 6, true, false);
        assertTrue(buf[5][1][6].is(portal));
        assertTrue(buf[5][2][6].is(portal));
        assertEquals(MinePortalBlock.PortalKind.EXIT, buf[5][1][6].getValue(MinePortalBlock.KIND));
        assertEquals(Direction.Axis.Z, buf[5][1][6].getValue(MinePortalBlock.AXIS));
        assertEquals(buf[5][1][6], buf[5][2][6]);
        assertTrue(buf[5][1][5].isAir());
        assertTrue(buf[5][1][7].isAir());

        MineChunkGenerator.placePortal1x2(buf, 9, 1, 9, false, true);
        assertEquals(MinePortalBlock.PortalKind.INTERNAL, buf[9][1][9].getValue(MinePortalBlock.KIND));
        assertEquals(Direction.Axis.X, buf[9][1][9].getValue(MinePortalBlock.AXIS));
        assertEquals(buf[9][1][9], buf[9][2][9]);

        // Ladders: real indestructible vs decorative 1.0F, 4 directional shapes, independent from wall support
        MineLadderBlock realLadder = MiningContent.MINE_LADDER.get();
        MineLadderBlock decLadder = MiningContent.MINE_LADDER_DECORATIVE.get();
        assertEquals(-1.0F, realLadder.defaultBlockState().getDestroySpeed(null, BlockPos.ZERO));
        assertFalse(realLadder.canEntityDestroy(realLadder.defaultBlockState(), null, BlockPos.ZERO, null));
        assertEquals(1.0F, decLadder.defaultBlockState().getDestroySpeed(null, BlockPos.ZERO));
        assertTrue(decLadder.canEntityDestroy(decLadder.defaultBlockState(), null, BlockPos.ZERO, null));
        assertEquals(MineLadderBlock.NORTH_SHAPE, realLadder.defaultBlockState()
                .setValue(MineLadderBlock.FACING, Direction.NORTH).getShape(null, BlockPos.ZERO, CollisionContext.empty()));
        assertEquals(MineLadderBlock.EAST_SHAPE, decLadder.defaultBlockState()
                .setValue(MineLadderBlock.FACING, Direction.EAST).getShape(null, BlockPos.ZERO, CollisionContext.empty()));

        // MineStoneBlock ladder hole helper copies facing from ladder below
        net.minecraft.world.item.Items.LADDER.builtInRegistryHolder().bindComponents(
                net.minecraft.core.component.DataComponentMap.builder()
                        .set(net.minecraft.core.component.DataComponents.MAX_STACK_SIZE, 64)
                        .build());
        assertTrue(MineStoneBlock.isMineLadderItem(new ItemStack(decLadder)));
        assertTrue(MineStoneBlock.isMineLadderItem(new ItemStack(realLadder)));
        assertFalse(MineStoneBlock.isMineLadderItem(new ItemStack(Blocks.LADDER)));
        BlockState below = realLadder.defaultBlockState().setValue(MineLadderBlock.FACING, Direction.WEST);
        BlockState opened = MineStoneBlock.openLadderState(below, null);
        assertTrue(opened.is(realLadder));
        assertEquals(Direction.WEST, opened.getValue(MineLadderBlock.FACING));

        // EscapeRopeItem is registered and non-empty
        assertFalse(new ItemStack(MiningContent.ESCAPE_ROPE.get()).isEmpty());
    }

    @Test
    void mineCommandTreeRequiresOpLevelAndValidatesMineIdBounds() {
        var dispatcher = new CommandDispatcher<CommandSourceStack>();
        var buildContext = CommandBuildContext.simple(HolderLookup.Provider.create(java.util.stream.Stream.empty()),
                FeatureFlags.DEFAULT_FLAGS);
        MineCommands.register(new RegisterCommandsEvent(dispatcher, Commands.CommandSelection.ALL, buildContext));

        var mineNode = dispatcher.getRoot().getChild("hf").getChild("mine");
        assertNotNull(mineNode);
        var selfMineId = mineNode.getChild("mineId");
        var playerMineId = mineNode.getChild("player").getChild("mineId");
        assertNotNull(selfMineId.getCommand());
        assertNotNull(playerMineId.getCommand());
        assertThrows(NullPointerException.class, () -> mineNode.getRequirement().test(null));

        // Verify valid bounds (0..31999) via Brigadier argument type
        var selfArg = assertInstanceOf(
                com.mojang.brigadier.tree.ArgumentCommandNode.class, selfMineId);
        var playerArg = assertInstanceOf(
                com.mojang.brigadier.tree.ArgumentCommandNode.class, playerMineId);
        for (var arg : List.of(selfArg, playerArg)) {
            var intType = assertInstanceOf(
                    com.mojang.brigadier.arguments.IntegerArgumentType.class, arg.getType());
            assertEquals(0, intType.getMinimum());
            assertEquals(31999, intType.getMaximum());
        }

        // Verify requirement check rejects lower permissions and accepts gamemasters
        CommandSourceStack nonOp = new CommandSourceStack(
                net.minecraft.commands.CommandSource.NULL,
                net.minecraft.world.phys.Vec3.ZERO,
                net.minecraft.world.phys.Vec2.ZERO,
                null,
                net.minecraft.server.permissions.PermissionSet.NO_PERMISSIONS,
                "test",
                net.minecraft.network.chat.Component.literal("test"),
                null,
                null);
        CommandSourceStack op = new CommandSourceStack(
                net.minecraft.commands.CommandSource.NULL,
                net.minecraft.world.phys.Vec3.ZERO,
                net.minecraft.world.phys.Vec2.ZERO,
                null,
                net.minecraft.server.permissions.PermissionSet.ALL_PERMISSIONS,
                "op",
                net.minecraft.network.chat.Component.literal("op"),
                null,
                null);
        assertFalse(mineNode.canUse(nonOp));
        assertTrue(mineNode.canUse(op));
        var validZero = dispatcher.parse("hf mine 0", op);
        assertTrue(validZero.getExceptions().isEmpty());
        assertNotNull(validZero.getContext().getCommand());
        var validMax = dispatcher.parse("hf mine 31999", op);
        assertTrue(validMax.getExceptions().isEmpty());
        assertNotNull(validMax.getContext().getCommand());
        // Out-of-range mineId falls through to the sibling EntityArgument.player() node without a mineId command
        assertNull(dispatcher.parse("hf mine -1", op).getContext().getCommand());
        assertNull(dispatcher.parse("hf mine 32000", op).getContext().getCommand());
    }

    @Test
    void dimensionJsonsTwentyMitTexturesModelsTagsAndTranslationsAreValid() throws Exception {
        CropTestSupport.bindItems();
        Path root = findProjectRoot();
        Path refAssets = root.resolve("reference/original-1.12.2/src/main/resources/assets/harvestfestival");
        Path portAssets = root.resolve("src/main/resources/assets/harvestfestival");
        Path portData = root.resolve("src/main/resources/data");

        // Dimension, dimension_type, and biome JSONs
        JsonObject dimType = readJson(portData.resolve("harvestfestival/dimension_type/mine.json"));
        assertEquals(0, dimType.get("min_y").getAsInt());
        assertEquals(256, dimType.get("height").getAsInt());
        assertFalse(dimType.get("has_skylight").getAsBoolean());
        assertTrue(dimType.get("has_ceiling").getAsBoolean());
        assertTrue(dimType.get("ambient_light").getAsDouble() > 0.0D);
        assertEquals("never", dimType.getAsJsonObject("attributes")
                .getAsJsonObject("minecraft:gameplay/bed_rule").get("can_sleep").getAsString());
        assertFalse(dimType.getAsJsonObject("attributes")
                .get("minecraft:gameplay/respawn_anchor_works").getAsBoolean());

        JsonObject biome = readJson(portData.resolve("harvestfestival/worldgen/biome/mine.json"));
        assertEquals(0, biome.getAsJsonArray("features").size());
        Map<String, Integer> expectedMonsterWeights = Map.of(
                "harvestfestival:dark_chick", 26,
                "harvestfestival:dark_chicken", 25,
                "harvestfestival:dark_sheep", 24,
                "harvestfestival:dark_cow", 23,
                "minecraft:bat", 2);
        for (var entry : biome.getAsJsonObject("spawners").entrySet()) {
            var arr = entry.getValue().getAsJsonArray();
            if ("monster".equals(entry.getKey())) {
                assertEquals(5, arr.size(), "Expected 5 monster spawners in biome/mine.json");
                Map<String, Integer> actual = new LinkedHashMap<>();
                for (var elem : arr) {
                    JsonObject sp = elem.getAsJsonObject();
                    actual.put(sp.get("type").getAsString(), sp.get("weight").getAsInt());
                    assertEquals(1, sp.get("minCount").getAsInt());
                    assertEquals(1, sp.get("maxCount").getAsInt());
                }
                assertEquals(expectedMonsterWeights, actual);
            } else {
                assertEquals(0, arr.size(), "Spawner not empty: " + entry.getKey());
            }
        }

        JsonObject dim = readJson(portData.resolve("harvestfestival/dimension/mine.json"));
        assertEquals("harvestfestival:mine", dim.get("type").getAsString());
        assertEquals("harvestfestival:mine", dim.getAsJsonObject("generator").get("type").getAsString());

        // 2 remaining MIT textures (ladder.png + escape_rope.png) and zero orphaned legacy portal_*.png
        var sha = MessageDigest.getInstance("SHA-256");
        assertMitTexture(sha,
                refAssets.resolve("textures/models/ladder.png"),
                portAssets.resolve("textures/block/mine/ladder.png"));
        assertMitTexture(sha,
                refAssets.resolve("textures/items/escape_rope.png"),
                portAssets.resolve("textures/item/escape_rope.png"));
        try (var walk = Files.list(portAssets.resolve("textures/block/mine"))) {
            assertTrue(walk.noneMatch(p -> p.getFileName().toString().startsWith("portal_")),
                    "Orphaned legacy portal_*.png texture found");
        }
        try (var walk = Files.list(portAssets.resolve("models/block/mine"))) {
            assertTrue(walk.noneMatch(p -> p.getFileName().toString().startsWith("portal_")),
                    "Orphaned legacy portal_*.json model found");
        }

        // Custom End-portal-style shader covers all 3 modes (0=overworld, 1=internal, 2=exit)
        Path shaderPath = portAssets.resolve("shaders/core/rendertype_mine_portal.fsh");
        assertTrue(Files.isRegularFile(shaderPath), "Missing custom mine portal fragment shader");
        String shaderSrc = Files.readString(shaderPath, StandardCharsets.UTF_8);
        assertTrue(shaderSrc.contains("MINE_PORTAL_MODE == 0"));
        assertTrue(shaderSrc.contains("MINE_PORTAL_MODE == 1"));
        assertTrue(shaderSrc.contains("MINE_PORTAL_MODE == 2"));
        assertTrue(shaderSrc.contains("PORTAL_LAYERS"));

        // Portal blockstate has all 6 variants (axis={x,z}, kind={overworld,exit,internal})
        JsonObject portalBs = readJson(portAssets.resolve("blockstates/mine_portal.json"));
        assertEquals(6, portalBs.getAsJsonObject("variants").size());
        for (MinePortalBlock.PortalKind kind : MinePortalBlock.PortalKind.values()) {
            for (String axis : List.of("x", "z")) {
                String key = "axis=" + axis + ",kind=" + kind.getSerializedName();
                assertTrue(portalBs.getAsJsonObject("variants").has(key), "Missing variant: " + key);
            }
        }

        // Ladder blockstates & models exist with no legacy paths
        for (String id : List.of("mine_ladder", "mine_ladder_decorative")) {
            JsonObject bs = readJson(portAssets.resolve("blockstates/" + id + ".json"));
            assertEquals(4, bs.getAsJsonObject("variants").size());
        }
        for (String id : List.of("mine_portal", "mine_ladder", "mine_ladder_decorative", "escape_rope")) {
            assertTrue(Files.isRegularFile(portAssets.resolve("items/" + id + ".json")), "Missing items/" + id + ".json");
            assertTrue(Files.isRegularFile(portAssets.resolve("models/item/" + id + ".json")), "Missing models/item/" + id + ".json");
        }
        JsonObject portalItemModel = readJson(portAssets.resolve("models/item/mine_portal.json"));
        String portalParent = portalItemModel.get("parent").getAsString();
        assertTrue(portalParent.startsWith("harvestfestival:"));
        assertTrue(Files.isRegularFile(
                portAssets.resolve("models/" + portalParent.substring("harvestfestival:".length()) + ".json")),
                "Missing mine_portal item model parent: " + portalParent);

        // Decorative ladder loot table
        JsonObject ladderLt = readJson(portData.resolve("harvestfestival/loot_table/blocks/mine_ladder_decorative.json"));
        assertEquals("harvestfestival:mine_ladder_decorative",
                ladderLt.getAsJsonArray("pools").get(0).getAsJsonObject()
                        .getAsJsonArray("entries").get(0).getAsJsonObject().get("name").getAsString());

        // Block tags loaded into registry
        Path tagDir = directory.resolve("data");
        List<String> tagFiles = List.of(
                "minecraft/tags/block/climbable.json",
                "minecraft/tags/block/mineable/axe.json",
                "minecraft/tags/block/wither_immune.json",
                "minecraft/tags/block/dragon_immune.json",
                "harvestfestival/tags/block/dead_crop_wood.json");
        for (String rel : tagFiles) {
            Path dst = tagDir.resolve(rel);
            Files.createDirectories(dst.getParent());
            Files.copy(portData.resolve(rel), dst);
        }
        var prevTags = new java.util.HashMap<TagKey<net.minecraft.world.level.block.Block>,
                List<net.minecraft.core.Holder<net.minecraft.world.level.block.Block>>>();
        BuiltInRegistries.BLOCK.listTags().forEach(t -> prevTags.put(t.key(), t.stream().toList()));
        try (var manager = new MultiPackResourceManager(
                PackType.SERVER_DATA,
                List.of(new PathPackResources(
                        new PackLocationInfo("mine-dim-test", net.minecraft.network.chat.Component.literal("Mine dim test"),
                                PackSource.DEFAULT, Optional.empty()),
                        directory)))) {
            BuiltInRegistries.BLOCK.prepareTagReload(new TagLoader.LoadResult<>(
                    Registries.BLOCK,
                    TagLoader.loadTagsForRegistry(manager, Registries.BLOCK, (id, req) -> BuiltInRegistries.BLOCK.get(id)))).apply();
            assertTrue(MiningContent.MINE_LADDER.get().defaultBlockState().is(BlockTags.CLIMBABLE));
            assertTrue(MiningContent.MINE_LADDER_DECORATIVE.get().defaultBlockState().is(BlockTags.CLIMBABLE));
            assertTrue(MiningContent.MINE_LADDER_DECORATIVE.get().defaultBlockState().is(BlockTags.MINEABLE_WITH_AXE));
            assertTrue(MiningContent.MINE_PORTAL.get().defaultBlockState().is(BlockTags.WITHER_IMMUNE));
            assertTrue(MiningContent.MINE_PORTAL.get().defaultBlockState().is(BlockTags.DRAGON_IMMUNE));
            assertTrue(MiningContent.MINE_LADDER.get().defaultBlockState().is(BlockTags.WITHER_IMMUNE));
            assertTrue(MiningContent.MINE_LADDER.get().defaultBlockState().is(BlockTags.DRAGON_IMMUNE));
        } finally {
            BuiltInRegistries.BLOCK.prepareTagReload(new TagLoader.LoadResult<>(Registries.BLOCK, prevTags)).apply();
        }

        // Gift blacklist contains all 4 new items/blocks
        String blacklist = Files.readString(portData.resolve("harvestfestival/tags/item/gifts/blacklist.json"), StandardCharsets.UTF_8);
        for (String id : List.of("mine_portal", "mine_ladder", "mine_ladder_decorative", "escape_rope")) {
            assertTrue(blacklist.contains("harvestfestival:" + id), "Missing from gift blacklist: " + id);
        }

        // Translations in both en_us.json and pt_br.json
        List<String> keys = List.of(
                "block.harvestfestival.mine_portal",
                "block.harvestfestival.mine_ladder",
                "block.harvestfestival.mine_ladder_decorative",
                "item.harvestfestival.escape_rope",
                "harvestfestival.mine.format",
                "commands.harvestfestival.mine.teleported",
                "commands.harvestfestival.mine.dimension_missing");
        for (String lang : List.of("en_us.json", "pt_br.json")) {
            JsonObject obj = readJson(portAssets.resolve("lang/" + lang));
            for (String key : keys) {
                assertTrue(obj.has(key), "Missing " + key + " in " + lang);
                assertFalse(obj.get(key).getAsString().isBlank(), "Blank " + key + " in " + lang);
            }
        }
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

    private static JsonObject readJson(Path path) throws Exception {
        try (var reader = new InputStreamReader(Files.newInputStream(path), StandardCharsets.UTF_8)) {
            JsonElement elem = JsonParser.parseReader(reader);
            return elem.getAsJsonObject();
        }
    }

    private static Path findProjectRoot() {
        Path dir = Path.of("").toAbsolutePath().normalize();
        while (dir != null) {
            if (Files.isDirectory(dir.resolve("src/main/java/harvestfestival"))) {
                return dir;
            }
            dir = dir.getParent();
        }
        fail("Could not locate project root");
        return null;
    }

    private static final class FixedNextIntRandom extends Random {
        private final int fixed;
        FixedNextIntRandom(int fixed) { this.fixed = fixed; }
        @Override public int nextInt(int bound) { return Math.floorMod(fixed, bound); }
    }

    private static final class FixedDoubleRandom extends Random {
        private final double fixed;
        FixedDoubleRandom(double fixed) { this.fixed = fixed; }
        @Override public double nextDouble() { return fixed; }
    }
}
