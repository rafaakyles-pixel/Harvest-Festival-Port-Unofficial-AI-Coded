package harvestfestival.buildings;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import harvestfestival.crops.CropTestSupport;
import harvestfestival.town.Town;
import harvestfestival.town.TownAnchor;
import harvestfestival.town.TownBuildingRecord;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.storage.loot.LootTable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class BuildingRegistryAndTemplateTest {
    @TempDir
    Path directory;

    @Test
    void loadsRealCarpenterDefinitionAndValidatesMetadataAndSpecialBlocks() throws IOException {
        List<String> warnings = new ArrayList<>();
        Resource carpenterResource = classpathResource("data/harvestfestival/buildings/carpenter.json");
        Map<Identifier, BuildingDefinition> loaded = BuildingRegistry.read(
                Map.of(Identifier.parse("harvestfestival:buildings/carpenter.json"), carpenterResource),
                warnings::add);

        assertTrue(warnings.isEmpty(), "Unexpected warnings loading carpenter.json: " + warnings);
        assertEquals(1, loaded.size());

        BuildingDefinition carpenter = loaded.get(Identifier.parse("harvestfestival:carpenter"));
        assertNotNull(carpenter);
        assertEquals(3, carpenter.offsetX());
        assertEquals(-1, carpenter.offsetY());
        assertEquals(8, carpenter.offsetZ());
        assertEquals(Direction.EAST, carpenter.defaultFacing());
        assertFalse(carpenter.canHaveMultiple());
        assertEquals(List.of(
                Identifier.parse("harvestfestival:yulif"),
                Identifier.parse("harvestfestival:jade")), carpenter.inhabitants());
        assertEquals(Optional.of("carpenter.entrance"), carpenter.entranceAnchor());
        assertEquals(Blocks.COBBLESTONE.defaultBlockState(), carpenter.foundationBlock());
        assertEquals(64, carpenter.maxFoundationDepth());

        BuildingTemplate template = carpenter.template();
        assertEquals(377, template.blocks().size());
        assertEquals(10, template.localPillarBase().size());
        for (Rotation rot : Rotation.values()) {
            assertEquals(10, template.worldPillarBase(new BlockPos(10, 64, 10), rot).size());
        }
        BoundingBox bounds = template.localBounds();
        assertEquals(9, bounds.getXSpan());
        assertEquals(9, bounds.getYSpan());
        assertEquals(7, bounds.getZSpan());
        assertEquals(4, template.anchors().size());
        assertEquals(5, template.entities().size());

        List<BuildingTemplate.BlockEntry> signs = template.blocks().stream()
                .filter(entry -> !entry.signLines().isEmpty())
                .toList();
        assertEquals(1, signs.size());
        assertEquals(4, signs.getFirst().signLines().size());
        assertEquals("harvestfestival.shop.carpenter", signs.getFirst().signLines().getFirst());

        List<BuildingTemplate.BlockEntry> chests = template.blocks().stream()
                .filter(entry -> entry.lootTable().isPresent())
                .toList();
        assertEquals(2, chests.size());

        long flowerPots = template.blocks().stream()
                .filter(BuildingTemplate.BlockEntry::randomFlowerPot)
                .count();
        assertEquals(1, flowerPots);

        long doors = template.blocks().stream()
                .filter(entry -> entry.state().is(Blocks.OAK_DOOR))
                .count();
        assertEquals(2, doors);
    }

    @Test
    void loadsRealSupermarketDefinitionWithCarpenterAndValidatesRotationsAndFoundation() throws IOException {
        List<String> warnings = new ArrayList<>();
        Map<Identifier, Resource> resources = new LinkedHashMap<>();
        resources.put(
                Identifier.parse("harvestfestival:buildings/carpenter.json"),
                classpathResource("data/harvestfestival/buildings/carpenter.json"));
        resources.put(
                Identifier.parse("harvestfestival:buildings/supermarket.json"),
                classpathResource("data/harvestfestival/buildings/supermarket.json"));

        Map<Identifier, BuildingDefinition> loaded = BuildingRegistry.read(resources, warnings::add);
        assertTrue(warnings.isEmpty(), "Unexpected warnings loading building definitions: " + warnings);
        assertEquals(2, loaded.size());

        BuildingDefinition supermarket = loaded.get(Identifier.parse("harvestfestival:supermarket"));
        assertNotNull(supermarket);
        assertEquals(7, supermarket.offsetX());
        assertEquals(-1, supermarket.offsetY());
        assertEquals(12, supermarket.offsetZ());
        assertEquals(Direction.EAST, supermarket.defaultFacing());
        assertFalse(supermarket.canHaveMultiple());
        assertEquals(5L, supermarket.tickTime());
        assertEquals(List.of(
                Identifier.parse("harvestfestival:candice"),
                Identifier.parse("harvestfestival:jenni")), supermarket.inhabitants());
        assertEquals(Optional.of("market.front"), supermarket.entranceAnchor());
        assertEquals(Blocks.COBBLESTONE.defaultBlockState(), supermarket.foundationBlock());
        assertEquals(64, supermarket.maxFoundationDepth());

        BuildingTemplate template = supermarket.template();
        assertEquals(1465, template.blocks().size());
        BoundingBox bounds = template.localBounds();
        assertEquals(13, bounds.getXSpan());
        assertEquals(13, bounds.getYSpan());
        assertEquals(15, bounds.getZSpan());
        assertEquals(6, template.anchors().size());
        assertEquals(20, template.entities().size());

        int basePillars = template.localPillarBase().size();
        assertTrue(basePillars >= 4, "Expected at least 4 pillars on supermarket");
        for (Rotation rot : Rotation.values()) {
            assertEquals(basePillars, template.worldPillarBase(new BlockPos(20, 64, 30), rot).size());
        }

        long signs = template.blocks().stream().filter(e -> !e.signLines().isEmpty()).count();
        assertEquals(15, signs);
        long chests = template.blocks().stream().filter(e -> e.lootTable().isPresent()).count();
        assertEquals(3, chests);
        long flowerPots = template.blocks().stream().filter(BuildingTemplate.BlockEntry::randomFlowerPot).count();
        assertEquals(8, flowerPots);
        long cobwebs = template.blocks().stream().filter(BuildingTemplate.BlockEntry::randomCobweb).count();
        assertEquals(5, cobwebs);

        List<BuildingTemplate.BlockEntry> doors = template.blocks().stream()
                .filter(e -> e.state().is(Blocks.OAK_DOOR))
                .toList();
        assertEquals(4, doors.size());
        long lowerDoors = doors.stream().filter(e -> e.state().getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER).count();
        long upperDoors = doors.stream().filter(e -> e.state().getValue(DoorBlock.HALF) == DoubleBlockHalf.UPPER).count();
        assertEquals(2, lowerDoors);
        assertEquals(2, upperDoors);

        long frameLootEntities = template.entities().stream()
                .filter(e -> BuildingTemplate.DecorationEntityEntry.KIND_ITEM_FRAME.equals(e.kind())
                        && e.lootTable().isPresent())
                .count();
        assertEquals(5, frameLootEntities);
        long paintings = template.entities().stream()
                .filter(e -> BuildingTemplate.DecorationEntityEntry.KIND_PAINTING.equals(e.kind()))
                .count();
        assertEquals(3, paintings);

        // Verify supermarket frame loot tables exist and parse as valid JSON
        assertNotNull(readJson("data/harvestfestival/loot_table/frames/market_entry.json"));
        assertNotNull(readJson("data/harvestfestival/loot_table/frames/market_bedroom.json"));

        // Verify foundation computes shallow platform + pillars on a slope beneath supermarket
        BuildingTerrainView slope = new BuildingTerrainView() {
            @Override public int minY() { return -64; }
            @Override public int maxY() { return 320; }
            @Override public boolean isInWorldBounds(BlockPos pos) { return pos.getY() >= -64 && pos.getY() <= 320; }
            @Override public boolean isChunkLoaded(int chunkX, int chunkZ) { return true; }
            @Override public BlockState getBlockState(BlockPos pos) {
                int groundY = pos.getX() >= 10 ? 58 : 63;
                return pos.getY() <= groundY ? Blocks.STONE.defaultBlockState() : Blocks.AIR.defaultBlockState();
            }
            @Override public boolean isProtected(BlockPos pos, BlockState state) { return false; }
            @Override public boolean isSolidSupport(BlockPos pos, BlockState state) { return !state.isAir(); }
        };
        BuildingFoundation.FoundationPlan plan = BuildingFoundation.compute(
                supermarket, new BlockPos(0, 64, 0), Rotation.NONE, slope);
        assertTrue(plan.fullySupported());
        assertEquals(5, plan.maxDepthUsed());
        assertFalse(plan.positions().isEmpty());
    }

    @Test
    void loadsAllEightRealBuildingsAndValidatesMetadataRotationsSpawnDemolitionAndLootTables() throws IOException {
        List<String> buildingIds = List.of(
                "carpenter", "supermarket", "barn", "poultry_farm",
                "fishing_hut", "fishing_hole", "mining_hill", "blacksmith");
        List<String> warnings = new ArrayList<>();
        Map<Identifier, Resource> resources = new LinkedHashMap<>();
        for (String id : buildingIds) {
            resources.put(
                    Identifier.parse("harvestfestival:buildings/" + id + ".json"),
                    classpathResource("data/harvestfestival/buildings/" + id + ".json"));
        }

        Map<Identifier, BuildingDefinition> loaded = BuildingRegistry.read(resources, warnings::add);
        assertTrue(warnings.isEmpty(), "Unexpected warnings loading 8 buildings: " + warnings);
        assertEquals(8, loaded.size());

        record ExpectedBuilding(
                String name, int ox, int oy, int oz,
                List<String> inhabitants, List<String> requirements,
                String entrance, int blocks, int anchors, int entities,
                int signs, int chests, int doors, int doublePlants,
                int flowerPots, int cobwebs, int groundFloorLocalY,
                String sampleNpc, String expectedSpawnAnchor) {}

        List<ExpectedBuilding> specs = List.of(
                new ExpectedBuilding("barn", 6, -1, 8,
                        List.of("harvestfestival:jim"), List.of(), "barn.door",
                        654, 5, 6, 1, 0, 0, 0, 1, 4, 0, "harvestfestival:jim", "jim"),
                new ExpectedBuilding("poultry_farm", 4, -1, 12,
                        List.of("harvestfestival:ashlee"), List.of(), "poultry.door",
                        671, 4, 9, 1, 1, 2, 0, 0, 3, 1, "harvestfestival:ashlee", "ashlee"),
                new ExpectedBuilding("fishing_hut", 6, -1, 8,
                        List.of("harvestfestival:jacob"),
                        List.of("harvestfestival:barn", "harvestfestival:poultry_farm"), "fisher.left",
                        373, 5, 5, 1, 1, 2, 0, 3, 0, 0, "harvestfestival:jacob", "jacob"),
                new ExpectedBuilding("fishing_hole", 5, -5, 12,
                        List.of(), List.of("harvestfestival:fishing_hut"), "pond.pier",
                        343, 5, 0, 7, 0, 0, 14, 0, 0, 4, null, null),
                new ExpectedBuilding("mining_hill", 10, -3, 11,
                        List.of("harvestfestival:brandon"), List.of("harvestfestival:supermarket"), "mine.front",
                        1048, 4, 0, 0, 0, 0, 16, 0, 0, 2, "harvestfestival:brandon", "mine.front"),
                new ExpectedBuilding("blacksmith", 3, -2, 6,
                        List.of("harvestfestival:daniel"), List.of("harvestfestival:mining_hill"), "blacksmith.door",
                        408, 4, 7, 1, 1, 2, 0, 1, 3, 1, "harvestfestival:daniel", "daniel")
        );

        BlockPos origin = new BlockPos(100, 64, 200);
        for (ExpectedBuilding spec : specs) {
            Identifier bid = Identifier.parse("harvestfestival:" + spec.name());
            BuildingDefinition def = loaded.get(bid);
            assertNotNull(def, "Missing building: " + bid);
            assertEquals(spec.ox(), def.offsetX(), spec.name() + " offsetX");
            assertEquals(spec.oy(), def.offsetY(), spec.name() + " offsetY");
            assertEquals(spec.oz(), def.offsetZ(), spec.name() + " offsetZ");
            assertEquals(Direction.EAST, def.defaultFacing());
            assertFalse(def.canHaveMultiple());
            assertEquals(15L, def.tickTime());
            assertEquals(spec.inhabitants().stream().map(Identifier::parse).toList(), def.inhabitants());
            assertEquals(spec.requirements().stream().map(Identifier::parse).toList(), def.requirements());
            assertEquals(Optional.of(spec.entrance()), def.entranceAnchor());
            assertEquals(spec.groundFloorLocalY(), def.groundFloorLocalY(), spec.name() + " groundFloorLocalY");

            BuildingTemplate template = def.template();
            assertEquals(spec.blocks(), template.blocks().size(), spec.name() + " blocks");
            assertEquals(spec.anchors(), template.anchors().size(), spec.name() + " anchors");
            assertEquals(spec.entities(), template.entities().size(), spec.name() + " entities");

            assertEquals(spec.signs(), template.blocks().stream().filter(e -> !e.signLines().isEmpty()).count(), spec.name() + " signs");
            assertEquals(spec.chests(), template.blocks().stream().filter(e -> e.lootTable().isPresent()).count(), spec.name() + " chests");
            assertEquals(spec.flowerPots(), template.blocks().stream().filter(BuildingTemplate.BlockEntry::randomFlowerPot).count(), spec.name() + " flowerPots");
            assertEquals(spec.cobwebs(), template.blocks().stream().filter(BuildingTemplate.BlockEntry::randomCobweb).count(), spec.name() + " cobwebs");

            List<BuildingTemplate.BlockEntry> doorBlocks = template.blocks().stream()
                    .filter(e -> e.state().getBlock() instanceof DoorBlock).toList();
            assertEquals(spec.doors(), doorBlocks.size(), spec.name() + " doors");
            assertEquals(
                    doorBlocks.stream().filter(e -> e.state().getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER).count(),
                    doorBlocks.stream().filter(e -> e.state().getValue(DoorBlock.HALF) == DoubleBlockHalf.UPPER).count(),
                    spec.name() + " door halves must pair");

            List<BuildingTemplate.BlockEntry> doublePlants = template.blocks().stream()
                    .filter(e -> e.state().getBlock() instanceof DoublePlantBlock).toList();
            assertEquals(spec.doublePlants(), doublePlants.size(), spec.name() + " doublePlants");
            assertEquals(
                    doublePlants.stream().filter(e -> e.state().getValue(DoublePlantBlock.HALF) == DoubleBlockHalf.LOWER).count(),
                    doublePlants.stream().filter(e -> e.state().getValue(DoublePlantBlock.HALF) == DoubleBlockHalf.UPPER).count(),
                    spec.name() + " double plant halves must pair");

            // Invariant worldPillarBase, spawn resolution, and demolition plan across all 4 rotations
            int localPillars = def.localPillarBase().size();
            assertTrue(localPillars >= 4, spec.name() + " unexpected pillar count: " + localPillars);
            for (Rotation rot : Rotation.values()) {
                assertEquals(localPillars, def.worldPillarBase(origin, rot).size(), spec.name() + " pillars rot " + rot);

                Map<String, TownAnchor> resolvedAnchors = template.resolveAnchors(origin, rot);
                assertTrue(resolvedAnchors.containsKey(spec.entrance()), spec.name() + " missing entrance anchor");
                if (spec.sampleNpc() != null) {
                    Identifier npcId = Identifier.parse(spec.sampleNpc());
                    BuildingPlacer.SpawnTarget spawn = BuildingPlacer.resolveInhabitantSpawnAnchor(
                            def, resolvedAnchors, npcId, Optional.empty(), origin, rot);
                    assertEquals(resolvedAnchors.get(spec.expectedSpawnAnchor()).pos(), spawn.pos(),
                            spec.name() + " spawn mismatch for " + rot);
                }

                TownBuildingRecord record = new TownBuildingRecord(bid, origin, rot, true);
                Town town = new Town(UUID.randomUUID(), origin, resolvedAnchors, Map.of(), List.of(record));
                BuildingPlacer.DemolitionCleanupPlan demoPlan = BuildingPlacer.collectDemolitionCleanupPlan(
                        town, def, record, id -> Optional.ofNullable(loaded.get(id)));
                assertEquals(template.blocks().size(), demoPlan.blockPositions().size(), spec.name() + " demolition block count");
                List<BuildingTemplate.BlockEntry> decorate = template.blocksForStage(BuildingStage.DECORATE);
                if (!decorate.isEmpty()) {
                    assertEquals(
                            BuildingTemplate.transformPos(origin, decorate.getLast().pos(), rot),
                            demoPlan.blockPositions().getFirst(),
                            spec.name() + " demolition must start with last DECORATE block");
                }
                assertEquals(resolvedAnchors.keySet(), demoPlan.anchorsToRemove(), spec.name() + " demolition anchors");
                assertEquals(Set.copyOf(def.inhabitants()), demoPlan.inhabitantsToRemove(), spec.name() + " demolition inhabitants");
            }

            // Recessed buildings must NOT trigger false LATERAL_OBSTRUCTION on flat terrain at surface Y
            int surfaceY = origin.getY() - spec.oy() - 1;
            BuildingTerrainView flatGround = new BuildingTerrainView() {
                @Override public int minY() { return -64; }
                @Override public int maxY() { return 319; }
                @Override public boolean isInWorldBounds(BlockPos pos) { return pos.getY() >= -64 && pos.getY() <= 319; }
                @Override public boolean isChunkLoaded(int chunkX, int chunkZ) { return true; }
                @Override public BlockState getBlockState(BlockPos pos) {
                    return pos.getY() <= surfaceY ? Blocks.DIRT.defaultBlockState() : Blocks.AIR.defaultBlockState();
                }
                @Override public boolean isProtected(BlockPos pos, BlockState state) { return false; }
                @Override public boolean isSolidSupport(BlockPos pos, BlockState state) { return !state.isAir(); }
            };
            BuildingPlacementValidator.ValidationResult flatResult = BuildingPlacementValidator.validate(
                    Optional.of(def), Level.OVERWORLD, origin, Rotation.NONE, flatGround, List.of(),
                    id -> Optional.ofNullable(loaded.get(id)));
            assertFalse(flatResult.errors().contains(BuildingPlacementError.LATERAL_OBSTRUCTION),
                    spec.name() + " false LATERAL_OBSTRUCTION on flat terrain at surfaceY=" + surfaceY + ": " + flatResult.errors());

            // Solid block strictly above surfaceY MUST still trigger LATERAL_OBSTRUCTION
            BlockPos aboveSurface = origin.offset(0, spec.groundFloorLocalY() + 1, 0);
            Optional<BuildingTemplate.BlockEntry> aboveEntry = template.blocks().stream()
                    .filter(e -> e.pos().getY() > spec.groundFloorLocalY()).findFirst();
            if (aboveEntry.isPresent()) {
                BlockPos blockedWorld = BuildingTemplate.transformPos(origin, aboveEntry.get().pos(), Rotation.NONE);
                BuildingTerrainView obstructed = new BuildingTerrainView() {
                    @Override public int minY() { return -64; }
                    @Override public int maxY() { return 319; }
                    @Override public boolean isInWorldBounds(BlockPos pos) { return pos.getY() >= -64 && pos.getY() <= 319; }
                    @Override public boolean isChunkLoaded(int chunkX, int chunkZ) { return true; }
                    @Override public BlockState getBlockState(BlockPos pos) {
                        if (pos.equals(blockedWorld)) {
                            return Blocks.STONE.defaultBlockState();
                        }
                        return pos.getY() <= surfaceY ? Blocks.DIRT.defaultBlockState() : Blocks.AIR.defaultBlockState();
                    }
                    @Override public boolean isProtected(BlockPos pos, BlockState state) { return false; }
                    @Override public boolean isSolidSupport(BlockPos pos, BlockState state) { return !state.isAir(); }
                };
                BuildingPlacementValidator.ValidationResult obsResult = BuildingPlacementValidator.validate(
                        Optional.of(def), Level.OVERWORLD, origin, Rotation.NONE, obstructed, List.of(),
                        id -> Optional.ofNullable(loaded.get(id)));
                assertTrue(obsResult.errors().contains(BuildingPlacementError.LATERAL_OBSTRUCTION),
                        spec.name() + " must reject solid block above ground floor (" + blockedWorld + ", sample=" + aboveSurface + ")");
            }
        }

        // Verify foundation generation for recessed buildings (blacksmith, mining_hill, fishing_hole)
        for (String recessedName : List.of("blacksmith", "mining_hill", "fishing_hole")) {
            BuildingDefinition recessed = loaded.get(Identifier.parse("harvestfestival:" + recessedName));
            int surfaceY = origin.getY() - recessed.offsetY() - 1;
            int dropGroundY = surfaceY - 6;

            BuildingTerrainView flatView = new BuildingTerrainView() {
                @Override public int minY() { return -64; }
                @Override public int maxY() { return 319; }
                @Override public boolean isInWorldBounds(BlockPos pos) { return pos.getY() >= -64 && pos.getY() <= 319; }
                @Override public boolean isChunkLoaded(int chunkX, int chunkZ) { return true; }
                @Override public BlockState getBlockState(BlockPos pos) {
                    return pos.getY() <= surfaceY ? Blocks.DIRT.defaultBlockState() : Blocks.AIR.defaultBlockState();
                }
                @Override public boolean isProtected(BlockPos pos, BlockState state) { return false; }
                @Override public boolean isSolidSupport(BlockPos pos, BlockState state) { return !state.isAir(); }
            };
            BuildingFoundation.FoundationPlan flatPlan = BuildingFoundation.compute(recessed, origin, Rotation.NONE, flatView);
            assertTrue(flatPlan.fullySupported(), recessedName + " flat should be supported");
            assertEquals(0, flatPlan.positions().size(), recessedName + " flat should need 0 foundation blocks");

            BuildingTerrainView dropView = new BuildingTerrainView() {
                @Override public int minY() { return -64; }
                @Override public int maxY() { return 319; }
                @Override public boolean isInWorldBounds(BlockPos pos) { return pos.getY() >= -64 && pos.getY() <= 319; }
                @Override public boolean isChunkLoaded(int chunkX, int chunkZ) { return true; }
                @Override public BlockState getBlockState(BlockPos pos) {
                    return pos.getY() <= dropGroundY ? Blocks.DIRT.defaultBlockState() : Blocks.AIR.defaultBlockState();
                }
                @Override public boolean isProtected(BlockPos pos, BlockState state) { return false; }
                @Override public boolean isSolidSupport(BlockPos pos, BlockState state) { return !state.isAir(); }
            };
            BuildingFoundation.FoundationPlan dropPlan = BuildingFoundation.compute(recessed, origin, Rotation.NONE, dropView);
            assertTrue(dropPlan.fullySupported(), recessedName + " drop should be supported");
            Set<BlockPos> foundSet = Set.copyOf(dropPlan.positions());
            Set<BlockPos> templatePositions = new java.util.HashSet<>();
            for (BuildingTemplate.BlockEntry entry : recessed.template().blocks()) {
                templatePositions.add(BuildingTemplate.transformPos(origin, entry.pos(), Rotation.NONE));
            }
            for (BlockPos fp : foundSet) {
                assertFalse(templatePositions.contains(fp),
                        recessedName + " foundation must not overlap template block at " + fp);
            }

            if ("blacksmith".equals(recessedName)) {
                assertTrue(recessed.localPillarBase().size() >= 12,
                        "Expected blacksmith to have >= 12 pillars covering front and back");
                // Front floor platform at local (1,1,1) -> foundation directly beneath at (origin.x+1, origin.y, origin.z+1)
                assertTrue(foundSet.contains(origin.offset(1, 0, 1)),
                        "Expected blacksmith front platform block below (1,1,1)");
                // Front corner pillars at local (1,1,1) and (6,1,1) descend down to dropGroundY + 1
                for (int cx : new int[]{1, 6}) {
                    for (int y = origin.getY(); y > dropGroundY; y--) {
                        assertTrue(foundSet.contains(new BlockPos(origin.getX() + cx, y, origin.getZ() + 1)),
                                "Expected blacksmith front pillar at x=" + cx + " y=" + y);
                    }
                }
            } else if ("mining_hill".equals(recessedName)) {
                for (int y : new int[]{0, 1}) {
                    for (int z : new int[]{9, 10, 11}) {
                        for (int x : new int[]{1, 2}) {
                            assertFalse(foundSet.contains(origin.offset(x, y, z)),
                                    "mining_hill foundation must not invade tunnel at (" + x + "," + y + "," + z + ")");
                        }
                    }
                }
            } else if ("fishing_hole".equals(recessedName)) {
                assertTrue(recessed.localFootprintBase().stream().anyMatch(p -> p.getY() == 4),
                        "Expected fishing_hole rim columns at Y=4 in footprint base");
                assertTrue(foundSet.stream().anyMatch(p -> p.getY() == origin.getY() + 3),
                        "Expected fishing_hole foundation beneath suspended rim at Y=4");
            }
        }

        // Verify mining_hill uses a 1x2 harvestfestival:mine_portal at [1, 0..1, 10] framed by editable stone
        BuildingDefinition miningHill = loaded.get(Identifier.parse("harvestfestival:mining_hill"));
        for (int y : new int[]{0, 1}) {
            BlockPos portalPos = new BlockPos(1, y, 10);
            BlockState portalState = miningHill.template().blocks().stream()
                    .filter(e -> e.pos().equals(portalPos))
                    .findFirst().orElseThrow().state();
            assertTrue(portalState.is(harvestfestival.mining.MiningContent.MINE_PORTAL.get()),
                    "Expected mining_hill portal at " + portalPos + " to be mine_portal");
            assertEquals(harvestfestival.mining.MinePortalBlock.PortalKind.OVERWORLD,
                    portalState.getValue(harvestfestival.mining.MinePortalBlock.KIND));
            assertEquals(Direction.Axis.Z,
                    portalState.getValue(harvestfestival.mining.MinePortalBlock.AXIS));

            for (BlockPos stonePos : List.of(new BlockPos(1, y, 9), new BlockPos(1, y, 11), new BlockPos(0, y, 10))) {
                BlockState stoneState = miningHill.template().blocks().stream()
                        .filter(e -> e.pos().equals(stonePos))
                        .findFirst().orElseThrow().state();
                assertTrue(stoneState.is(net.minecraft.world.level.block.Blocks.STONE),
                        "Expected stone frame/backing at " + stonePos);
            }
        }

        // Validate all 7 new loot tables exist, parse structurally, and reference registered items
        List<String> newLootTables = List.of(
                "frames/barn", "frames/poultry", "frames/fishing", "frames/blacksmith",
                "chests/poultry", "chests/fishing", "chests/blacksmith");
        for (String tablePath : newLootTables) {
            JsonObject tableJson = readJson("data/harvestfestival/loot_table/" + tablePath + ".json");
            LootTable parsed = LootTable.DIRECT_CODEC.parse(JsonOps.INSTANCE, tableJson).getOrThrow();
            assertNotNull(parsed, "Failed to decode loot table: " + tablePath);
            for (JsonElement poolElem : tableJson.getAsJsonArray("pools")) {
                for (JsonElement entryElem : poolElem.getAsJsonObject().getAsJsonArray("entries")) {
                    String itemName = entryElem.getAsJsonObject().get("name").getAsString();
                    assertTrue(BuiltInRegistries.ITEM.containsKey(Identifier.parse(itemName)),
                            "Loot table " + tablePath + " references unknown item: " + itemName);
                }
            }
        }
    }

    @Test
    void discardsInvalidDuplicateAndBadAnchorDefinitionsSafely() {
        List<String> warnings = new ArrayList<>();
        String validJson = """
                {
                  "id": "harvestfestival:test_shed",
                  "entrance_anchor": "shed.door",
                  "template": {
                    "blocks": [
                      { "pos": [0, 0, 0], "state": { "Name": "minecraft:oak_planks" } }
                    ],
                    "anchors": [
                      { "name": "shed.door", "pos": [0, 1, 0], "facing": "east" }
                    ]
                  }
                }
                """;
        String badStateJson = """
                {
                  "id": "harvestfestival:bad_state",
                  "template": {
                    "blocks": [
                      { "pos": [0, 0, 0], "state": { "Name": "minecraft:nonexistent_block_xyz" } }
                    ]
                  }
                }
                """;
        String badAnchorJson = """
                {
                  "id": "harvestfestival:bad_anchor",
                  "entrance_anchor": "missing.door",
                  "template": {
                    "blocks": [
                      { "pos": [0, 0, 0], "state": { "Name": "minecraft:stone" } }
                    ],
                    "anchors": [
                      { "name": "other.anchor", "pos": [0, 1, 0], "facing": "north" }
                    ]
                  }
                }
                """;

        Map<Identifier, Resource> resources = new LinkedHashMap<>();
        resources.put(Identifier.parse("harvestfestival:buildings/a_valid.json"), jsonResource(validJson));
        resources.put(Identifier.parse("harvestfestival:buildings/b_duplicate.json"), jsonResource(validJson));
        resources.put(Identifier.parse("harvestfestival:buildings/c_syntax.json"), jsonResource("{ broken json"));
        resources.put(Identifier.parse("harvestfestival:buildings/d_state.json"), jsonResource(badStateJson));
        resources.put(Identifier.parse("harvestfestival:buildings/e_anchor.json"), jsonResource(badAnchorJson));

        Map<Identifier, BuildingDefinition> loaded = BuildingRegistry.read(resources, warnings::add);
        assertEquals(1, loaded.size());
        assertTrue(loaded.containsKey(Identifier.parse("harvestfestival:test_shed")));
        assertEquals(4, warnings.size());
    }

    @Test
    void transformsPositionsStatesFacingsBoundsAndAnchorsAcrossAllFourRotations() {
        BlockPos origin = new BlockPos(100, 64, 200);
        BlockState stairEast = Blocks.DARK_OAK_STAIRS.defaultBlockState()
                .setValue(StairBlock.FACING, Direction.EAST)
                .setValue(StairBlock.HALF, Half.BOTTOM);
        BlockState doorLower = Blocks.OAK_DOOR.defaultBlockState()
                .setValue(DoorBlock.FACING, Direction.EAST)
                .setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER);
        BlockState signEast = Blocks.OAK_WALL_SIGN.defaultBlockState()
                .setValue(WallSignBlock.FACING, Direction.EAST);
        BlockState torchSouth = Blocks.WALL_TORCH.defaultBlockState()
                .setValue(WallTorchBlock.FACING, Direction.SOUTH);
        BlockState logX = Blocks.SPRUCE_LOG.defaultBlockState()
                .setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
        BlockState chestEast = Blocks.CHEST.defaultBlockState()
                .setValue(ChestBlock.FACING, Direction.EAST);

        BuildingTemplate template = new BuildingTemplate(
                List.of(
                        new BuildingTemplate.BlockEntry(new BlockPos(0, 0, 0), Blocks.STONE.defaultBlockState(), BuildingStage.BUILD, List.of(), Optional.empty(), false),
                        new BuildingTemplate.BlockEntry(new BlockPos(4, 0, 2), stairEast, BuildingStage.BUILD, List.of(), Optional.empty(), false)
                ),
                List.of(new BuildingTemplate.AnchorEntry("carpenter.entrance", new BlockPos(4, 1, 1), Direction.EAST, Optional.empty())),
                List.of());

        assertEquals(new BlockPos(104, 64, 202), BuildingTemplate.transformPos(origin, new BlockPos(4, 0, 2), Rotation.NONE));
        assertEquals(new BlockPos(98, 64, 204), BuildingTemplate.transformPos(origin, new BlockPos(4, 0, 2), Rotation.CLOCKWISE_90));
        assertEquals(new BlockPos(96, 64, 198), BuildingTemplate.transformPos(origin, new BlockPos(4, 0, 2), Rotation.CLOCKWISE_180));
        assertEquals(new BlockPos(102, 64, 196), BuildingTemplate.transformPos(origin, new BlockPos(4, 0, 2), Rotation.COUNTERCLOCKWISE_90));

        assertFacing(stairEast, StairBlock.FACING, Rotation.NONE, Direction.EAST);
        assertFacing(stairEast, StairBlock.FACING, Rotation.CLOCKWISE_90, Direction.SOUTH);
        assertFacing(stairEast, StairBlock.FACING, Rotation.CLOCKWISE_180, Direction.WEST);
        assertFacing(stairEast, StairBlock.FACING, Rotation.COUNTERCLOCKWISE_90, Direction.NORTH);

        assertFacing(doorLower, DoorBlock.FACING, Rotation.CLOCKWISE_90, Direction.SOUTH);
        assertFacing(signEast, WallSignBlock.FACING, Rotation.CLOCKWISE_180, Direction.WEST);
        assertFacing(torchSouth, WallTorchBlock.FACING, Rotation.COUNTERCLOCKWISE_90, Direction.EAST);
        assertFacing(chestEast, ChestBlock.FACING, Rotation.CLOCKWISE_90, Direction.SOUTH);

        assertEquals(Direction.Axis.Z, BuildingTemplate.transformState(logX, Rotation.CLOCKWISE_90).getValue(RotatedPillarBlock.AXIS));
        assertEquals(Direction.Axis.X, BuildingTemplate.transformState(logX, Rotation.CLOCKWISE_180).getValue(RotatedPillarBlock.AXIS));
        assertEquals(Direction.Axis.Z, BuildingTemplate.transformState(logX, Rotation.COUNTERCLOCKWISE_90).getValue(RotatedPillarBlock.AXIS));

        assertEquals(new BoundingBox(98, 64, 200, 100, 64, 204), template.worldBounds(origin, Rotation.CLOCKWISE_90));
        Map<String, TownAnchor> rotatedAnchors = template.resolveAnchors(origin, Rotation.CLOCKWISE_180);
        assertEquals(new TownAnchor(new BlockPos(96, 65, 199), Direction.WEST), rotatedAnchors.get("carpenter.entrance"));

        assertEquals(Optional.of(Rotation.NONE), BuildingCommands.parseRotation("0"));
        assertEquals(Optional.of(Rotation.CLOCKWISE_90), BuildingCommands.parseRotation("90"));
        assertEquals(Optional.of(Rotation.CLOCKWISE_180), BuildingCommands.parseRotation("clockwise_180"));
        assertEquals(Optional.of(Rotation.COUNTERCLOCKWISE_90), BuildingCommands.parseRotation("270"));
        assertTrue(BuildingCommands.parseRotation("45").isEmpty());
    }

    @Test
    void blueprintDataComponentBlacklistAssetsAndTranslationsAreConsistent() throws Exception {
        try (var support = new CropTestSupport(directory)) {
            Identifier carpenterId = Identifier.parse("harvestfestival:carpenter");
            ItemStack emptyStack = new ItemStack(BuildingContent.BLUEPRINT.get());
            assertTrue(BlueprintItem.getBuildingId(emptyStack).isEmpty());
            assertEquals(BlueprintItem.DEFAULT_BUILDING_ID, BlueprintItem.getBuildingIdOrDefault(emptyStack));

            ItemStack stack = BlueprintItem.createStack(carpenterId);
            assertEquals(Optional.of(carpenterId), BlueprintItem.getBuildingId(stack));
            Component name = stack.getHoverName();
            assertInstanceOf(TranslatableContents.class, name.getContents());
            assertEquals("harvestfestival.structures.blueprint", ((TranslatableContents) name.getContents()).getKey());

            JsonElement encoded = ItemStack.CODEC.encodeStart(JsonOps.INSTANCE, stack).getOrThrow();
            ItemStack decoded = ItemStack.CODEC.parse(JsonOps.INSTANCE, encoded).getOrThrow();
            assertEquals(Optional.of(carpenterId), BlueprintItem.getBuildingId(decoded));

            BlueprintItem.setBuildingId(decoded, null);
            assertTrue(BlueprintItem.getBuildingId(decoded).isEmpty());
        }

        // Gift blacklist includes harvestfestival:blueprint
        JsonObject blacklist = readJson("data/harvestfestival/tags/item/gifts/blacklist.json");
        JsonArray values = blacklist.getAsJsonArray("values");
        boolean found = false;
        for (JsonElement elem : values) {
            if ("harvestfestival:blueprint".equals(elem.getAsString())) {
                found = true;
                break;
            }
        }
        assertTrue(found, "gifts/blacklist.json must contain harvestfestival:blueprint");

        // Texture and modern item model files exist and are non-empty
        try (InputStream tex = getClass().getClassLoader().getResourceAsStream("assets/harvestfestival/textures/item/blueprint.png")) {
            assertNotNull(tex, "Missing assets/harvestfestival/textures/item/blueprint.png");
            assertTrue(tex.readAllBytes().length > 0, "Empty blueprint.png texture");
        }
        assertNotNull(readJson("assets/harvestfestival/items/blueprint.json"));
        assertNotNull(readJson("assets/harvestfestival/models/item/blueprint.json"));

        // Translation parity for all building, error, blueprint, carpenter sign, and command keys
        JsonObject en = readJson("assets/harvestfestival/lang/en_us.json");
        JsonObject pt = readJson("assets/harvestfestival/lang/pt_br.json");
        List<String> requiredKeys = new ArrayList<>(List.of(
                "item.harvestfestival.blueprint",
                "harvestfestival.structures.blueprint",
                "harvestfestival.structures.carpenter",
                "harvestfestival.structures.carpenter.tooltip",
                "harvestfestival.structures.supermarket",
                "harvestfestival.structures.supermarket.tooltip",
                "harvestfestival.structures.barn",
                "harvestfestival.structures.barn.tooltip",
                "harvestfestival.structures.poultry_farm",
                "harvestfestival.structures.poultry_farm.tooltip",
                "harvestfestival.structures.fishing_hut",
                "harvestfestival.structures.fishing_hut.tooltip",
                "harvestfestival.structures.fishing_hole",
                "harvestfestival.structures.fishing_hole.tooltip",
                "harvestfestival.structures.fishing_hole.sign",
                "harvestfestival.structures.mining_hill",
                "harvestfestival.structures.mining_hill.tooltip",
                "harvestfestival.structures.blacksmith",
                "harvestfestival.structures.blacksmith.tooltip",
                "harvestfestival.structures.cafe",
                "harvestfestival.structures.cafe.tooltip",
                "harvestfestival.structures.festivals",
                "harvestfestival.structures.festivals.tooltip",
                "harvestfestival.structures.clockmaker",
                "harvestfestival.structures.clockmaker.tooltip",
                "harvestfestival.structures.goddess_pond",
                "harvestfestival.structures.goddess_pond.tooltip",
                "harvestfestival.structures.church",
                "harvestfestival.structures.church.tooltip",
                "harvestfestival.structures.townhall",
                "harvestfestival.structures.townhall.tooltip",
                "harvestfestival.shop.cafe",
                "harvestfestival.shop.cafe.sign1",
                "harvestfestival.shop.cafe.sign2",
                "harvestfestival.shop.cafe.sign3",
                "harvestfestival.shop.clockmaker",
                "harvestfestival.shop.clockmaker.sign1",
                "harvestfestival.shop.clockmaker.sign2",
                "harvestfestival.shop.clockmaker.sign3",
                "harvestfestival.festival.cooking.sign.recipes1",
                "harvestfestival.festival.cooking.sign.recipes2",
                "harvestfestival.festival.cooking.sign.granny",
                "harvestfestival.festival.cow.sign.dairy",
                "harvestfestival.festival.cow.sign.by_jim",
                "harvestfestival.festival.cow.sign.cheap_cow",
                "harvestfestival.festival.sheep.sign.miaow",
                "harvestfestival.festival.sheep.sign.granny1",
                "harvestfestival.festival.sheep.sign.granny2",
                "harvestfestival.festival.sheep.sign.maa",
                "harvestfestival.festival.sheep.sign.baa",
                "harvestfestival.festival.sheep.sign.entries",
                "harvestfestival.festival.sheep.sign.with_candice",
                "harvestfestival.festival.sheep.sign.sale",
                "harvestfestival.shop.barn",
                "harvestfestival.shop.barn.sign1",
                "harvestfestival.shop.barn.sign2",
                "harvestfestival.shop.barn.sign3",
                "harvestfestival.shop.poultry",
                "harvestfestival.shop.poultry.sign1",
                "harvestfestival.shop.poultry.sign2",
                "harvestfestival.shop.poultry.sign3",
                "harvestfestival.shop.baitshop",
                "harvestfestival.shop.baitshop.sign1",
                "harvestfestival.shop.baitshop.sign2",
                "harvestfestival.shop.baitshop.sign3",
                "harvestfestival.shop.blacksmith",
                "harvestfestival.shop.blacksmith.sign1",
                "harvestfestival.shop.blacksmith.sign2",
                "harvestfestival.shop.blacksmith.sign3",
                "harvestfestival.shop.carpenter",
                "harvestfestival.shop.carpenter.sign1",
                "harvestfestival.shop.carpenter.sign2",
                "harvestfestival.shop.carpenter.sign3",
                "harvestfestival.shop.general",
                "harvestfestival.shop.general.sign1",
                "harvestfestival.shop.general.sign2",
                "harvestfestival.shop.general.sign3",
                "harvestfestival.building.preview.header",
                "harvestfestival.building.preview.mode.hovering",
                "harvestfestival.building.preview.mode.locked",
                "harvestfestival.building.preview.status.valid",
                "harvestfestival.building.preview.status.invalid",
                "harvestfestival.building.preview.foundation_info",
                "harvestfestival.building.preview.hint.lock",
                "harvestfestival.building.preview.hint.locked_valid",
                "harvestfestival.building.preview.hint.locked_invalid",
                "harvestfestival.building.preview.locked_chat",
                "harvestfestival.building.preview.cancelled",
                "harvestfestival.building.preview.placed",
                "harvestfestival.building.preview.place_failed",
                "harvestfestival.building.preview.no_target",
                "harvestfestival.building.preview.out_of_range",
                "harvestfestival.building.preview.no_permission",
                "harvestfestival.building.preview.invalid_item",
                "commands.harvestfestival.building.list_empty",
                "commands.harvestfestival.building.list_header",
                "commands.harvestfestival.building.list_entry",
                "commands.harvestfestival.building.unknown",
                "commands.harvestfestival.building.invalid_rotation",
                "commands.harvestfestival.building.place_failed",
                "commands.harvestfestival.building.placed"
        ));
        for (BuildingPlacementError error : BuildingPlacementError.values()) {
            requiredKeys.add(error.translationKey());
        }
        for (String key : requiredKeys) {
            assertTrue(en.has(key), "Missing en_us key: " + key);
            assertTrue(pt.has(key), "Missing pt_br key: " + key);
        }
    }

    @Test
    void loadsAllFourteenRealBuildingsAndValidatesBatch2UnlockRulesRotationsSpawnDemolitionAndLootTables() throws IOException {
        List<String> buildingIds = List.of(
                "carpenter", "supermarket", "barn", "poultry_farm",
                "fishing_hut", "fishing_hole", "mining_hill", "blacksmith",
                "cafe", "festivals", "clockmaker", "goddess_pond", "church", "townhall");
        List<String> warnings = new ArrayList<>();
        Map<Identifier, Resource> resources = new LinkedHashMap<>();
        for (String id : buildingIds) {
            resources.put(
                    Identifier.parse("harvestfestival:buildings/" + id + ".json"),
                    classpathResource("data/harvestfestival/buildings/" + id + ".json"));
        }

        Map<Identifier, BuildingDefinition> loaded = BuildingRegistry.read(resources, warnings::add);
        assertTrue(warnings.isEmpty(), "Unexpected warnings loading 14 buildings: " + warnings);
        assertEquals(14, loaded.size());

        record Batch2Spec(
                String name, int ox, int oy, int oz,
                List<String> inhabitants,
                List<String> requirements,
                List<String> requirementsAny,
                int minBuildings, int minInhabitants,
                String entrance, int blocks, int anchors, int entities,
                int signs, int chests, int doors, int doublePlants,
                int flowerPots, int cobwebs,
                String sampleNpc, String scheduleDefault, String expectedSpawnAnchor) {}

        List<Batch2Spec> specs = List.of(
                new Batch2Spec("cafe", 7, -1, 10,
                        List.of("harvestfestival:liara", "harvestfestival:katlin"),
                        List.of("harvestfestival:supermarket"), List.of(), 0, 0,
                        "cafe.door", 1301, 7, 24, 1, 0, 6, 0, 18, 0,
                        "harvestfestival:liara", null, "liara"),
                new Batch2Spec("festivals", 14, -1, 32,
                        List.of("harvestfestival:girafi"),
                        List.of(), List.of("harvestfestival:supermarket", "harvestfestival:barn", "harvestfestival:poultry_farm"), 0, 0,
                        "park.entrance", 1467, 48, 0, 0, 0, 0, 0, 0, 0,
                        "harvestfestival:girafi", null, "girafi"),
                new Batch2Spec("clockmaker", 3, -1, 10,
                        List.of("harvestfestival:tiberius", "harvestfestival:fenn"),
                        List.of("harvestfestival:festivals"), List.of(), 0, 0,
                        "clockworker.door", 827, 4, 15, 9, 1, 8, 0, 1, 5,
                        "harvestfestival:tiberius", null, "tiberius"),
                new Batch2Spec("goddess_pond", 11, -1, 20,
                        List.of("harvestfestival:goddess"),
                        List.of(), List.of(), 5, 0,
                        "goddess.front", 1083, 9, 0, 0, 0, 0, 12, 0, 0,
                        null, null, null),
                new Batch2Spec("church", 6, -1, 13,
                        List.of(),
                        List.of(), List.of(), 0, 9,
                        "church.door", 786, 10, 2, 0, 0, 0, 0, 0, 4,
                        null, null, null),
                new Batch2Spec("townhall", 10, -1, 17,
                        List.of("harvestfestival:jamie", "harvestfestival:thomas", "harvestfestival:cloe", "harvestfestival:abi"),
                        List.of(), List.of(), 9, 0,
                        "townhall.door", 3362, 13, 27, 1, 2, 14, 88, 11, 6,
                        "harvestfestival:thomas", "townhall.bedroom.adult", "townhall.bedroom.adult")
        );

        BlockPos origin = new BlockPos(100, 64, 200);
        for (Batch2Spec spec : specs) {
            Identifier bid = Identifier.parse("harvestfestival:" + spec.name());
            BuildingDefinition def = loaded.get(bid);
            assertNotNull(def, "Missing building: " + bid);
            assertEquals(spec.ox(), def.offsetX(), spec.name() + " offsetX");
            assertEquals(spec.oy(), def.offsetY(), spec.name() + " offsetY");
            assertEquals(spec.oz(), def.offsetZ(), spec.name() + " offsetZ");
            assertEquals(spec.inhabitants().stream().map(Identifier::parse).toList(), def.inhabitants(), spec.name() + " inhabitants");
            assertEquals(spec.requirements().stream().map(Identifier::parse).toList(), def.requirements(), spec.name() + " requirements");
            assertEquals(spec.requirementsAny().stream().map(Identifier::parse).toList(), def.requirementsAny(), spec.name() + " requirementsAny");
            assertEquals(spec.minBuildings(), def.minBuildings(), spec.name() + " minBuildings");
            assertEquals(spec.minInhabitants(), def.minInhabitants(), spec.name() + " minInhabitants");
            assertEquals(Optional.of(spec.entrance()), def.entranceAnchor(), spec.name() + " entranceAnchor");

            BuildingTemplate template = def.template();
            assertEquals(spec.blocks(), template.blocks().size(), spec.name() + " blocks");
            assertEquals(spec.anchors(), template.anchors().size(), spec.name() + " anchors");
            assertEquals(spec.entities(), template.entities().size(), spec.name() + " entities");
            assertEquals(spec.signs(), template.blocks().stream().filter(e -> !e.signLines().isEmpty()).count(), spec.name() + " signs");
            assertEquals(spec.chests(), template.blocks().stream().filter(e -> e.lootTable().isPresent()).count(), spec.name() + " chests");
            assertEquals(spec.flowerPots(), template.blocks().stream().filter(BuildingTemplate.BlockEntry::randomFlowerPot).count(), spec.name() + " flowerPots");
            assertEquals(spec.cobwebs(), template.blocks().stream().filter(BuildingTemplate.BlockEntry::randomCobweb).count(), spec.name() + " cobwebs");

            List<BuildingTemplate.BlockEntry> doorBlocks = template.blocks().stream()
                    .filter(e -> e.state().getBlock() instanceof DoorBlock).toList();
            assertEquals(spec.doors(), doorBlocks.size(), spec.name() + " doors");
            assertEquals(
                    doorBlocks.stream().filter(e -> e.state().getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER).count(),
                    doorBlocks.stream().filter(e -> e.state().getValue(DoorBlock.HALF) == DoubleBlockHalf.UPPER).count(),
                    spec.name() + " door halves must pair");

            List<BuildingTemplate.BlockEntry> doublePlants = template.blocks().stream()
                    .filter(e -> e.state().getBlock() instanceof DoublePlantBlock).toList();
            assertEquals(spec.doublePlants(), doublePlants.size(), spec.name() + " doublePlants");
            assertEquals(
                    doublePlants.stream().filter(e -> e.state().getValue(DoublePlantBlock.HALF) == DoubleBlockHalf.LOWER).count(),
                    doublePlants.stream().filter(e -> e.state().getValue(DoublePlantBlock.HALF) == DoubleBlockHalf.UPPER).count(),
                    spec.name() + " double plant halves must pair");

            // Ensure church's 'thomas' anchor does not claim ownership of thomas as an inhabitant
            if ("church".equals(spec.name())) {
                assertTrue(template.anchor("thomas").orElseThrow().npcId().isEmpty(),
                        "church 'thomas' anchor must not set npcId");
            }

            // Invariant worldPillarBase, spawn resolution, and demolition plan across all 4 rotations
            int localPillars = def.localPillarBase().size();
            assertTrue(localPillars >= 4, spec.name() + " unexpected pillar count: " + localPillars);
            for (Rotation rot : Rotation.values()) {
                assertEquals(localPillars, def.worldPillarBase(origin, rot).size(), spec.name() + " pillars rot " + rot);

                Map<String, TownAnchor> resolvedAnchors = template.resolveAnchors(origin, rot);
                assertTrue(resolvedAnchors.containsKey(spec.entrance()), spec.name() + " missing entrance anchor");
                if (spec.sampleNpc() != null) {
                    Identifier npcId = Identifier.parse(spec.sampleNpc());
                    BuildingPlacer.SpawnTarget spawn = BuildingPlacer.resolveInhabitantSpawnAnchor(
                            def, resolvedAnchors, npcId, Optional.ofNullable(spec.scheduleDefault()), origin, rot);
                    assertEquals(resolvedAnchors.get(spec.expectedSpawnAnchor()).pos(), spawn.pos(),
                            spec.name() + " spawn mismatch for " + rot);
                }

                TownBuildingRecord record = new TownBuildingRecord(bid, origin, rot, true);
                Town town = new Town(UUID.randomUUID(), origin, resolvedAnchors, Map.of(), List.of(record));
                BuildingPlacer.DemolitionCleanupPlan demoPlan = BuildingPlacer.collectDemolitionCleanupPlan(
                        town, def, record, id -> Optional.ofNullable(loaded.get(id)));
                assertEquals(template.blocks().size(), demoPlan.blockPositions().size(), spec.name() + " demolition block count");
                assertEquals(resolvedAnchors.keySet(), demoPlan.anchorsToRemove(), spec.name() + " demolition anchors");
                assertEquals(Set.copyOf(def.inhabitants()), demoPlan.inhabitantsToRemove(), spec.name() + " demolition inhabitants");
            }

            // Flat terrain and slope check
            int surfaceY = origin.getY() - spec.oy() - 1;
            BuildingTerrainView flatGround = new BuildingTerrainView() {
                @Override public int minY() { return -64; }
                @Override public int maxY() { return 319; }
                @Override public boolean isInWorldBounds(BlockPos pos) { return pos.getY() >= -64 && pos.getY() <= 319; }
                @Override public boolean isChunkLoaded(int chunkX, int chunkZ) { return true; }
                @Override public BlockState getBlockState(BlockPos pos) {
                    return pos.getY() <= surfaceY ? Blocks.DIRT.defaultBlockState() : Blocks.AIR.defaultBlockState();
                }
                @Override public boolean isProtected(BlockPos pos, BlockState state) { return false; }
                @Override public boolean isSolidSupport(BlockPos pos, BlockState state) { return !state.isAir(); }
            };
            BuildingPlacementValidator.ValidationResult flatResult = BuildingPlacementValidator.validate(
                    Optional.of(def), Level.OVERWORLD, origin, Rotation.NONE, flatGround, List.of(),
                    id -> Optional.ofNullable(loaded.get(id)));
            assertFalse(flatResult.errors().contains(BuildingPlacementError.LATERAL_OBSTRUCTION),
                    spec.name() + " false LATERAL_OBSTRUCTION on flat terrain: " + flatResult.errors());
        }

        // Verify goddess_pond now uses real harvestfestival:goddess_water (36) and harvestfestival:goddess_flower (7)
        BuildingDefinition goddessPond = loaded.get(Identifier.parse("harvestfestival:goddess_pond"));
        assertEquals(36L, goddessPond.template().blocks().stream()
                .filter(e -> e.state().is(harvestfestival.gathering.GatheringContent.GODDESS_WATER.get())).count());
        assertEquals(7L, goddessPond.template().blocks().stream()
                .filter(e -> e.state().is(harvestfestival.gathering.GatheringContent.GODDESS_FLOWER.get())).count());
        assertEquals(0L, goddessPond.template().blocks().stream().filter(e -> e.state().is(Blocks.WATER)).count());
        assertEquals(0L, goddessPond.template().blocks().stream().filter(e -> e.state().is(Blocks.BLUE_ORCHID)).count());
        assertTrue(harvestfestival.npcs.HfNpcEntity.isInvulnerableNpc(Identifier.parse("harvestfestival:goddess")));

        // Verify townhall quest_block now uses real harvestfestival:quest_board[facing=east,active=false] at [2, 3, 10]
        BuildingDefinition townhall = loaded.get(Identifier.parse("harvestfestival:townhall"));
        BlockState questBoard = townhall.template().blocks().stream()
                .filter(e -> e.pos().equals(new BlockPos(2, 3, 10)))
                .findFirst().orElseThrow().state();
        assertTrue(questBoard.is(harvestfestival.quests.QuestContent.QUEST_BOARD.get()));
        assertEquals(Direction.EAST, questBoard.getValue(harvestfestival.quests.QuestBoardBlock.FACING));
        assertFalse(questBoard.getValue(harvestfestival.quests.QuestBoardBlock.ACTIVE));

        // Verify all 13 new loot tables decode cleanly via LootTable.DIRECT_CODEC and reference registered items
        List<String> newLootTables = List.of(
                "frames/cafe", "frames/clockworker", "frames/church",
                "frames/townhall_child", "frames/townhall_entry", "frames/townhall_mayor",
                "frames/townhall_priest", "frames/townhall_teenager",
                "chests/clockworker_bedroom", "chests/townhall_passage", "chests/townhall_teenager",
                "chests/festival_cow", "chests/festival_sheep");
        for (String tablePath : newLootTables) {
            JsonObject tableJson = readJson("data/harvestfestival/loot_table/" + tablePath + ".json");
            LootTable parsed = LootTable.DIRECT_CODEC.parse(JsonOps.INSTANCE, tableJson).getOrThrow();
            assertNotNull(parsed, "Failed to decode loot table: " + tablePath);
            for (JsonElement poolElem : tableJson.getAsJsonArray("pools")) {
                for (JsonElement entryElem : poolElem.getAsJsonObject().getAsJsonArray("entries")) {
                    String itemName = entryElem.getAsJsonObject().get("name").getAsString();
                    assertTrue(BuiltInRegistries.ITEM.containsKey(Identifier.parse(itemName)),
                            "Loot table " + tablePath + " references unknown item: " + itemName);
                }
            }
        }
    }

    private static void assertFacing(
            BlockState base, EnumProperty<Direction> property, Rotation rotation, Direction expected) {
        assertEquals(expected, BuildingTemplate.transformState(base, rotation).getValue(property));
    }

    private JsonObject readJson(String classpath) throws IOException {
        try (InputStream in = getClass().getClassLoader().getResourceAsStream(classpath)) {
            assertNotNull(in, "Missing resource: " + classpath);
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    private Resource classpathResource(String classpath) {
        return new Resource(DummyPack.INSTANCE, () -> {
            InputStream in = getClass().getClassLoader().getResourceAsStream(classpath);
            if (in == null) {
                throw new IOException("Missing resource: " + classpath);
            }
            return in;
        });
    }

    private static Resource jsonResource(String content) {
        byte[] bytes = content.getBytes(StandardCharsets.UTF_8);
        return new Resource(DummyPack.INSTANCE, () -> new ByteArrayInputStream(bytes));
    }

    private static final class DummyPack implements PackResources {
        static final DummyPack INSTANCE = new DummyPack();

        @Override public net.minecraft.server.packs.resources.IoSupplier<InputStream> getRootResource(String... paths) { return null; }
        @Override public net.minecraft.server.packs.resources.IoSupplier<InputStream> getResource(net.minecraft.server.packs.PackType type, Identifier location) { return null; }
        @Override public void listResources(net.minecraft.server.packs.PackType type, String namespace, String path, ResourceOutput output) {}
        @Override public Set<String> getNamespaces(net.minecraft.server.packs.PackType type) { return Set.of("harvestfestival"); }
        @Override public <T> T getMetadataSection(net.minecraft.server.packs.metadata.MetadataSectionType<T> serializer) { return null; }
        @Override public net.minecraft.server.packs.PackLocationInfo location() { return new net.minecraft.server.packs.PackLocationInfo("test", Component.literal("test"), net.minecraft.server.packs.repository.PackSource.DEFAULT, Optional.empty()); }
        @Override public void close() {}
    }
}
