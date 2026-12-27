package harvestfestival.animals;

import com.google.gson.JsonParser;
import com.mojang.serialization.Lifecycle;
import harvestfestival.core.HfTags;
import harvestfestival.core.SizeableSize;
import harvestfestival.crops.CropTestSupport;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.RegistrationInfo;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.util.ProblemReporter;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AnimalBlocksTest {
    @Test
    void blockEntityPersistenceFillLevelsChickRollsAndShapesMatchOriginal() {
        CropTestSupport.bindItems();
        RegistryAccess registries = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);

        // Trough fill level buckets
        assertEquals(0, TroughBlockEntity.computeFillLevel(0, 40));
        assertEquals(1, TroughBlockEntity.computeFillLevel(10, 40));
        assertEquals(2, TroughBlockEntity.computeFillLevel(25, 40));
        assertEquals(3, TroughBlockEntity.computeFillLevel(40, 40));

        // Trough persistence round-trip
        TroughBlockEntity trough = new TroughBlockEntity(BlockPos.ZERO, AnimalContent.TROUGH.get().defaultBlockState());
        trough.setMasterFillAmount(25);
        TagValueOutput tOut = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registries);
        trough.saveAdditional(tOut);
        CompoundTag tTag = tOut.buildResult();

        TroughBlockEntity tLoaded = new TroughBlockEntity(BlockPos.ZERO, AnimalContent.TROUGH.get().defaultBlockState());
        tLoaded.loadAdditional(TagValueInput.create(ProblemReporter.DISCARDING, registries, tTag));
        assertEquals(25, tLoaded.fillAmount());

        // Feeder persistence round-trip
        FeederBlockEntity feeder = new FeederBlockEntity(BlockPos.ZERO, AnimalContent.FEEDING_TRAY.get().defaultBlockState());
        feeder.setFillAmount(70);
        TagValueOutput fOut = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registries);
        feeder.saveAdditional(fOut);
        CompoundTag fTag = fOut.buildResult();

        FeederBlockEntity fLoaded = new FeederBlockEntity(BlockPos.ZERO, AnimalContent.FEEDING_TRAY.get().defaultBlockState());
        fLoaded.loadAdditional(TagValueInput.create(ProblemReporter.DISCARDING, registries, fTag));
        assertEquals(70, fLoaded.fillAmount());

        // Nest persistence round-trip + quantized relationship on takeEgg
        NestBlockEntity nest = new NestBlockEntity(BlockPos.ZERO, AnimalContent.NEST.get().defaultBlockState());
        nest.setEgg(SizeableProductItem.createStack(AnimalContent.EGG.get(), SizeableSize.LARGE, 1), 18_400);
        TagValueOutput nOut = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registries);
        nest.saveAdditional(nOut);
        CompoundTag nTag = nOut.buildResult();

        NestBlockEntity nLoaded = new NestBlockEntity(BlockPos.ZERO, AnimalContent.NEST.get().defaultBlockState());
        nLoaded.loadAdditional(TagValueInput.create(ProblemReporter.DISCARDING, registries, nTag));
        assertFalse(nLoaded.isEmpty());
        assertEquals(SizeableSize.LARGE, nLoaded.eggSize().orElseThrow());
        assertEquals(18_400, nLoaded.relationship());
        var taken = nLoaded.takeEgg();
        assertEquals(17_500, taken.get(AnimalContent.EGG_RELATIONSHIP.get()));
        assertTrue(nLoaded.isEmpty());

        // Incubator persistence + insert egg + chick count roll bounds
        IncubatorBlockEntity inc = new IncubatorBlockEntity(BlockPos.ZERO, AnimalContent.INCUBATOR.get().defaultBlockState());
        assertTrue(inc.tryInsertEgg(taken));
        assertFalse(inc.tryInsertEgg(taken)); // Already occupied
        assertEquals(7, inc.daysRemaining());
        TagValueOutput iOut = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registries);
        inc.saveAdditional(iOut);
        CompoundTag iTag = iOut.buildResult();

        IncubatorBlockEntity iLoaded = new IncubatorBlockEntity(BlockPos.ZERO, AnimalContent.INCUBATOR.get().defaultBlockState());
        iLoaded.loadAdditional(TagValueInput.create(ProblemReporter.DISCARDING, registries, iTag));
        assertEquals(7, iLoaded.daysRemaining());
        assertEquals(SizeableSize.LARGE, iLoaded.eggSize().orElseThrow());
        assertEquals(17_500, iLoaded.relationship());

        RandomSource random = RandomSource.create(77L);
        for (int i = 0; i < 100; i++) {
            assertEquals(1, IncubatorBlockEntity.rollChickCount(SizeableSize.SMALL, random));
            int med = IncubatorBlockEntity.rollChickCount(SizeableSize.MEDIUM, random);
            assertTrue(med >= 1 && med <= 2);
            int lrg = IncubatorBlockEntity.rollChickCount(SizeableSize.LARGE, random);
            assertTrue(lrg >= 1 && lrg <= 3);
        }

        // Client update sync tags + read-only fill/insert guards + middle trough split
        assertEquals(25, tLoaded.getUpdateTag(registries).getIntOr("fill_amount", 0));
        assertArrayEquals(new int[]{40, 40}, TroughBlockEntity.splitFillOnMiddleBreak(120));
        assertArrayEquals(new int[]{28, 27}, TroughBlockEntity.splitFillOnMiddleBreak(55));
        assertArrayEquals(new int[]{1, 0}, TroughBlockEntity.splitFillOnMiddleBreak(1));
        assertArrayEquals(new int[]{0, 0}, TroughBlockEntity.splitFillOnMiddleBreak(0));

        assertFalse(tLoaded.canFill(ItemStack.EMPTY));
        ItemStack taggedWheat = taggedStack(Items.WHEAT, "minecraft:wheat", HfTags.ANIMAL_FOOD_GRASS);
        assertTrue(tLoaded.canFill(taggedWheat));
        assertEquals(25, tLoaded.fillAmount());
        tLoaded.setMasterFillAmount(40);
        assertFalse(tLoaded.canFill(taggedWheat));

        assertEquals(70, fLoaded.getUpdateTag(registries).getIntOr("fill_amount", 0));
        ItemStack taggedFeed = taggedStack(AnimalContent.CHICKEN_FEED.get(), "harvestfestival:chicken_feed", HfTags.ANIMAL_FOOD_SEED);
        assertTrue(fLoaded.canFill(taggedFeed));
        assertEquals(70, fLoaded.fillAmount());
        fLoaded.setFillAmount(FeederBlockEntity.MAX_FILL);
        assertFalse(fLoaded.canFill(taggedFeed));

        assertEquals(0, nLoaded.getUpdateTag(registries).getIntOr("relationship", -1));

        assertEquals(7, iLoaded.getUpdateTag(registries).getIntOr("days_remaining", 0));
        assertFalse(iLoaded.canInsertEgg(taken));
        assertEquals(7, iLoaded.daysRemaining());

        // Shapes sanity (including 16-state model-matched trough shapes for straight and L-shaped connections)
        assertEquals(0.75D, TroughBlock.SHAPE.bounds().maxY, 0.001D);
        assertEquals(1.5D, TroughBlock.ANIMAL_COLLISION_SHAPE.bounds().maxY, 0.001D);
        var troughBase = AnimalContent.TROUGH.get().defaultBlockState();
        // Single trough (all false): 4 outer corner feet, open gap underneath center
        assertEquals(0.75D, TroughBlock.shapeFor(troughBase).bounds().maxY, 0.001D);
        assertTrue(TroughBlock.SINGLE_SHAPE.toAabbs().stream()
                .noneMatch(box -> box.minY < 0.05D && box.minX < 0.5D && box.maxX > 0.5D));
        // Straight EW middle (east=true, west=true): 0 feet, entire underside open (minY == 3/16)
        assertEquals(3.0D / 16.0D, TroughBlock.shapeFor(troughBase
                .setValue(TroughBlock.EAST, true)
                .setValue(TroughBlock.WEST, true)).bounds().minY, 0.001D);
        // Straight NS middle (north=true, south=true): 0 feet, entire underside open (minY == 3/16)
        assertEquals(3.0D / 16.0D, TroughBlock.shapeFor(troughBase
                .setValue(TroughBlock.NORTH, true)
                .setValue(TroughBlock.SOUTH, true)).bounds().minY, 0.001D);
        // End trough (west=true): 2 East feet only
        var endWest = TroughBlock.shapeFor(troughBase.setValue(TroughBlock.WEST, true));
        assertEquals(0.75D, endWest.bounds().maxY, 0.001D);
        assertEquals(2L, endWest.toAabbs().stream().filter(box -> box.minY < 0.05D).count());
        // L-corner trough (north=true, east=true): 1 SW foot only, open under NE/NW/SE
        var cornerNE = TroughBlock.shapeFor(troughBase
                .setValue(TroughBlock.NORTH, true)
                .setValue(TroughBlock.EAST, true));
        assertEquals(0.75D, cornerNE.bounds().maxY, 0.001D);
        assertEquals(1L, cornerNE.toAabbs().stream().filter(box -> box.minY < 0.05D).count());
        assertTrue(cornerNE.toAabbs().stream()
                .filter(box -> box.minY < 0.05D)
                .allMatch(box -> box.maxX <= 0.5D && box.minZ >= 0.5D));

        // Trough graph merging (straight and L bridging) & BFS splitting on break
        assertEquals(List.of(0, 1), TroughBlockEntity.selectGroupsToMerge(List.of(1, 1), TroughBlockEntity.MAX_WIDTH));
        assertEquals(List.of(0), TroughBlockEntity.selectGroupsToMerge(List.of(2), TroughBlockEntity.MAX_WIDTH));
        assertEquals(List.of(0), TroughBlockEntity.selectGroupsToMerge(List.of(1), TroughBlockEntity.MAX_WIDTH));
        assertEquals(List.of(), TroughBlockEntity.selectGroupsToMerge(List.of(3), TroughBlockEntity.MAX_WIDTH));
        assertEquals(List.of(0), TroughBlockEntity.selectGroupsToMerge(List.of(2, 1), TroughBlockEntity.MAX_WIDTH));

        // Breaking end of 1x3 -> 1 component of size 2
        assertEquals(1, TroughBlockEntity.splitConnectedComponents(List.of(
                new BlockPos(1, 64, 0), new BlockPos(2, 64, 0))).size());
        // Breaking middle of 1x3 -> 2 components of size 1
        var straightSplit = TroughBlockEntity.splitConnectedComponents(List.of(
                new BlockPos(0, 64, 0), new BlockPos(2, 64, 0)));
        assertEquals(2, straightSplit.size());
        assertEquals(1, straightSplit.get(0).size());
        assertEquals(1, straightSplit.get(1).size());
        // Breaking end of L-shape -> 1 component of size 2
        assertEquals(1, TroughBlockEntity.splitConnectedComponents(List.of(
                new BlockPos(0, 64, 0), new BlockPos(1, 64, 0))).size());
        // Breaking corner of L-shape -> 2 components of size 1
        var lSplit = TroughBlockEntity.splitConnectedComponents(List.of(
                new BlockPos(1, 64, 0), new BlockPos(0, 64, 1)));
        assertEquals(2, lSplit.size());
        assertEquals(1, lSplit.get(0).size());
        assertEquals(1, lSplit.get(1).size());

        assertEquals(0, TroughBlock.foodParticleCount(troughBase.setValue(TroughBlock.FILL_LEVEL, 0)));
        assertEquals(6, TroughBlock.foodParticleCount(troughBase.setValue(TroughBlock.FILL_LEVEL, 1)));
        assertEquals(12, TroughBlock.foodParticleCount(troughBase.setValue(TroughBlock.FILL_LEVEL, 2)));
        assertEquals(18, TroughBlock.foodParticleCount(troughBase.setValue(TroughBlock.FILL_LEVEL, 3)));
        var feederBase = AnimalContent.FEEDING_TRAY.get().defaultBlockState();
        assertEquals(0, FeederBlock.foodParticleCount(feederBase.setValue(FeederBlock.FILLED, false)));
        assertEquals(10, FeederBlock.foodParticleCount(feederBase.setValue(FeederBlock.FILLED, true)));
        var nestBase = AnimalContent.NEST.get().defaultBlockState();
        assertEquals(0, NestBlock.eggParticleCount(nestBase.setValue(NestBlock.EGG, NestBlock.EggState.EMPTY)));
        assertEquals(8, NestBlock.eggParticleCount(nestBase.setValue(NestBlock.EGG, NestBlock.EggState.SMALL)));
        assertEquals(8, NestBlock.eggParticleCount(nestBase.setValue(NestBlock.EGG, NestBlock.EggState.MEDIUM)));
        assertEquals(8, NestBlock.eggParticleCount(nestBase.setValue(NestBlock.EGG, NestBlock.EggState.LARGE)));
        var incBase = AnimalContent.INCUBATOR.get().defaultBlockState();
        assertEquals(0, IncubatorBlock.eggParticleCount(incBase.setValue(IncubatorBlock.FILL, IncubatorBlock.FillState.EMPTY)));
        assertEquals(8, IncubatorBlock.eggParticleCount(incBase.setValue(IncubatorBlock.FILL, IncubatorBlock.FillState.SMALL)));
        assertEquals(8, IncubatorBlock.eggParticleCount(incBase.setValue(IncubatorBlock.FILL, IncubatorBlock.FillState.MEDIUM)));
        assertEquals(8, IncubatorBlock.eggParticleCount(incBase.setValue(IncubatorBlock.FILL, IncubatorBlock.FillState.LARGE)));
        assertNotNull(AnimalContent.TROUGH_FODDER_PARTICLE.get());
        assertNotNull(AnimalContent.FEEDER_FEED_PARTICLE.get());
        assertNotNull(AnimalContent.EGG_CONTENT_PARTICLE.get());

        assertEquals(0.075D, FeederBlock.SHAPE.bounds().maxY, 0.001D);
        assertEquals(0.35D, NestBlock.SHAPE.bounds().maxY, 0.001D);
        assertEquals(0.2D, NestBlock.COLLISION_SHAPE.bounds().maxY, 0.001D);
        assertEquals(0.7D, IncubatorBlock.NORTH_SHAPE.bounds().maxY, 0.001D);
    }

    @Test
    void blockstatesModelsLootTagsAndTexturesAreValid() throws Exception {
        ClassLoader cl = AnimalBlocksTest.class.getClassLoader();
        Path root = findProjectRoot();

        for (String id : List.of("trough", "feeding_tray", "nest", "incubator")) {
            assertNotNull(cl.getResource("assets/harvestfestival/blockstates/" + id + ".json"), "Missing blockstate: " + id);
            assertNotNull(cl.getResource("assets/harvestfestival/items/" + id + ".json"), "Missing item def: " + id);
            assertNotNull(cl.getResource("data/harvestfestival/loot_table/blocks/" + id + ".json"), "Missing loot table: " + id);
        }

        // Verify trough blockstate uses multipart format
        try (var in = cl.getResourceAsStream("assets/harvestfestival/blockstates/trough.json")) {
            assertNotNull(in, "Missing trough blockstate");
            var bs = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            assertTrue(bs.has("multipart"), "trough blockstate must use multipart");
            assertTrue(bs.getAsJsonArray("multipart").size() >= 30);
        }

        // Verify legacy obsolete trough models were removed (no orphan assets)
        for (String orphan : List.of(
                "trough_single_fill1", "trough_single_fill2", "trough_single_fill3",
                "trough_end", "trough_end_fill1", "trough_end_fill2", "trough_end_fill3",
                "trough_middle", "trough_middle_fill1", "trough_middle_fill2", "trough_middle_fill3")) {
            assertFalse(Files.exists(root.resolve("src/main/resources/assets/harvestfestival/models/block/" + orphan + ".json")),
                    "Orphan legacy model still exists: " + orphan);
        }

        // Parse every block model as strict JSON (no BOM, valid syntax)
        // and verify modular trough fodder bounds sit strictly inside the wooden walls.
        for (String model : List.of(
                "trough_single",
                "trough_base_center", "trough_side_closed", "trough_side_open",
                "trough_corner_outer", "trough_corner_along_a", "trough_corner_along_b", "trough_corner_inner",
                "trough_fodder_center_1", "trough_fodder_center_2", "trough_fodder_center_3",
                "trough_fodder_arm_1", "trough_fodder_arm_2", "trough_fodder_arm_3",
                "feeding_tray", "feeding_tray_empty",
                "nest", "nest_small", "nest_medium", "nest_large",
                "incubator", "incubator_small", "incubator_medium", "incubator_large")) {
            try (var in = cl.getResourceAsStream("assets/harvestfestival/models/block/" + model + ".json")) {
                assertNotNull(in, "Missing model: " + model);
                var obj = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
                if (model.startsWith("trough_fodder_center_")) {
                    var fodder = obj.getAsJsonArray("elements").get(0).getAsJsonObject();
                    var from = fodder.getAsJsonArray("from");
                    var to = fodder.getAsJsonArray("to");
                    assertEquals(2.0D, from.get(0).getAsDouble(), 0.001D, model + " from.x");
                    assertEquals(14.0D, to.get(0).getAsDouble(), 0.001D, model + " to.x");
                    assertEquals(2.0D, from.get(2).getAsDouble(), 0.001D, model + " from.z");
                    assertEquals(14.0D, to.get(2).getAsDouble(), 0.001D, model + " to.z");
                } else if (model.startsWith("trough_fodder_arm_")) {
                    var fodder = obj.getAsJsonArray("elements").get(0).getAsJsonObject();
                    var from = fodder.getAsJsonArray("from");
                    var to = fodder.getAsJsonArray("to");
                    assertEquals(2.0D, from.get(0).getAsDouble(), 0.001D, model + " from.x");
                    assertEquals(14.0D, to.get(0).getAsDouble(), 0.001D, model + " to.x");
                    assertEquals(0.0D, from.get(2).getAsDouble(), 0.001D, model + " from.z");
                    assertEquals(2.0D, to.get(2).getAsDouble(), 0.001D, model + " to.z");
                }
                if (model.equals("feeding_tray_empty") || model.equals("feeding_tray")) {
                    assertEquals("minecraft:block/block", obj.get("parent").getAsString(), model + " parent");
                    assertTrue(obj.has("display") && obj.getAsJsonObject("display").has("gui"), model + " display.gui");
                }
                if (model.equals("feeding_tray_empty") || model.equals("feeding_tray")
                        || model.equals("trough_base_center") || model.equals("trough_single")
                        || model.equals("nest") || model.equals("incubator")) {
                    assertEquals("minecraft:block/dark_oak_planks",
                            obj.getAsJsonObject("textures").get("particle").getAsString(),
                            model + " textures.particle");
                }
            }
        }

        // Verify no redundant particles/*.json exist for registerSpecial break particles
        for (String particleId : List.of("trough_fodder_break", "feeder_feed_break", "egg_content_break")) {
            assertFalse(Files.exists(root.resolve("src/main/resources/assets/harvestfestival/particles/" + particleId + ".json")),
                    "Redundant particle json exists for registerSpecial type: " + particleId);
        }

        // Verify SHA256 of block textures
        List<String[]> pairs = List.of(
                new String[]{"textures/models/trough.png", "textures/block/trough.png"},
                new String[]{"textures/models/feeding_tray.png", "textures/block/feeding_tray.png"},
                new String[]{"textures/models/feeding_tray_filled.png", "textures/block/feeding_tray_filled.png"},
                new String[]{"textures/models/nest.png", "textures/block/nest.png"},
                new String[]{"textures/models/incubator.png", "textures/block/incubator.png"},
                new String[]{"textures/models/egg.png", "textures/block/egg.png"},
                new String[]{"textures/blocks/fodder.png", "textures/block/fodder.png"});
        for (String[] pair : pairs) {
            Path orig = root.resolve("reference/original-1.12.2/src/main/resources/assets/harvestfestival/" + pair[0]);
            Path port = root.resolve("src/main/resources/assets/harvestfestival/" + pair[1]);
            assertTrue(Files.isRegularFile(port), "Missing block texture: " + port);
            assertEquals(sha256(orig), sha256(port), "SHA256 mismatch for " + pair[1]);
        }

        // animal_food/seed includes chicken_feed
        try (var in = cl.getResourceAsStream("data/harvestfestival/tags/item/animal_food/seed.json")) {
            assertNotNull(in);
            var values = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8))
                    .getAsJsonObject().getAsJsonArray("values");
            List<String> list = new java.util.ArrayList<>();
            values.forEach(e -> list.add(e.getAsString()));
            assertTrue(list.contains("harvestfestival:chicken_feed"));
        }

        // animal_edible_grass includes vanilla green & dry grasses, excludes planted harvestfestival:grass
        try (var in = cl.getResourceAsStream("data/harvestfestival/tags/block/animal_edible_grass.json")) {
            assertNotNull(in, "Missing tag: animal_edible_grass.json");
            var values = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8))
                    .getAsJsonObject().getAsJsonArray("values");
            List<String> list = new java.util.ArrayList<>();
            values.forEach(e -> list.add(e.getAsString()));
            assertTrue(list.containsAll(List.of(
                    "minecraft:short_grass",
                    "minecraft:tall_grass",
                    "minecraft:short_dry_grass",
                    "minecraft:tall_dry_grass")));
            assertFalse(list.contains("harvestfestival:grass"));
        }

        // mineable/axe includes all 4 blocks
        try (var in = Files.newBufferedReader(
                root.resolve("src/main/resources/data/minecraft/tags/block/mineable/axe.json"),
                StandardCharsets.UTF_8)) {
            var values = JsonParser.parseReader(in)
                    .getAsJsonObject().getAsJsonArray("values");
            List<String> list = new java.util.ArrayList<>();
            values.forEach(e -> list.add(e.getAsString()));
            assertTrue(list.containsAll(List.of(
                    "harvestfestival:trough",
                    "harvestfestival:feeding_tray",
                    "harvestfestival:nest",
                    "harvestfestival:incubator")));
        }
    }

    private static ItemStack taggedStack(Item item, String id, TagKey<Item> tag) {
        var registry = new MappedRegistry<Item>(Registries.ITEM, Lifecycle.stable());
        var holder = registry.register(
                ResourceKey.create(Registries.ITEM, Identifier.parse(id)),
                item,
                RegistrationInfo.BUILT_IN);
        registry.bindTags(Map.of(tag, List.of(holder)));
        registry.freeze();
        holder.bindComponents(DataComponentMap.builder().set(DataComponents.MAX_STACK_SIZE, 64).build());
        return new ItemStack(holder, 1);
    }

    private static Path findProjectRoot() {
        Path dir = Path.of("").toAbsolutePath().normalize();
        while (dir != null) {
            if (Files.isDirectory(dir.resolve("src/main/resources"))
                    && Files.isDirectory(dir.resolve("reference/original-1.12.2"))) {
                return dir;
            }
            dir = dir.getParent();
        }
        fail("Could not locate project root from " + Path.of("").toAbsolutePath());
        return null;
    }

    private static String sha256(Path file) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        return HexFormat.of().formatHex(digest.digest(Files.readAllBytes(file)));
    }
}
