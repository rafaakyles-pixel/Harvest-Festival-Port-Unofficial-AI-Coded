package harvestfestival.buildings;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import harvestfestival.crops.CropTestSupport;
import harvestfestival.town.TownAnchor;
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
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DoorBlock;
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
