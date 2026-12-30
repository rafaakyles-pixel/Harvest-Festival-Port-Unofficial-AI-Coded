package harvestfestival.mining;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import harvestfestival.crops.CropTestSupport;
import harvestfestival.shipping.ShippingPrices;
import java.awt.image.BufferedImage;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import javax.imageio.ImageIO;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.resources.MultiPackResourceManager;
import net.minecraft.server.packs.resources.PreparableReloadListener;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.chicken.ChickenSoundVariants;
import net.minecraft.world.entity.animal.cow.CowSoundVariants;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

/** Tests for Fatia 49-C: dark mine entities, spawn rules, biome spawners, loot tables, drops, prices, and MIT assets. */
class MiningDarkMobsTest {
    @TempDir Path directory;

    @Test
    void darkEntitiesAttributesDimensionsSoundsSlowFallAndPickResult() {
        CropTestSupport.bindItems();

        // Registry keys, category, peaceful restriction, dimensions, eye height, and default loot tables
        assertEntityType(MiningContent.DARK_CHICK.get(), "dark_chick", 0.4F, 0.7F, 0.7F);
        assertEntityType(MiningContent.DARK_CHICKEN.get(), "dark_chicken", 0.4F, 0.7F, 0.7F);
        assertEntityType(MiningContent.DARK_SHEEP.get(), "dark_sheep", 1.4F, 1.4F, 0.95F * 1.4F);
        assertEntityType(MiningContent.DARK_COW.get(), "dark_cow", 0.9F, 1.4F, 1.3F);

        // Attributes matching approved 28/12/2026 speed rebalance (all melee modifiers > 1.0)
        var chickAttr = DarkChickEntity.createAttributes().build();
        assertEquals(2.0D, chickAttr.getValue(Attributes.MAX_HEALTH));
        assertEquals(0.5D, chickAttr.getValue(Attributes.ATTACK_DAMAGE));
        assertEquals(0.25D, chickAttr.getValue(Attributes.MOVEMENT_SPEED));
        assertEquals(1.15D, DarkChickEntity.MELEE_SPEED);
        assertEquals(1.1F, DarkChickEntity.STEP_PITCH);

        var chickenAttr = DarkChickenEntity.createAttributes().build();
        assertEquals(8.0D, chickenAttr.getValue(Attributes.MAX_HEALTH));
        assertEquals(1.0D, chickenAttr.getValue(Attributes.ATTACK_DAMAGE));
        assertEquals(0.23D, chickenAttr.getValue(Attributes.MOVEMENT_SPEED));
        assertEquals(1.10D, DarkChickenEntity.MELEE_SPEED);

        var sheepAttr = DarkSheepEntity.createAttributes().build();
        assertEquals(20.0D, sheepAttr.getValue(Attributes.MAX_HEALTH));
        assertEquals(2.5D, sheepAttr.getValue(Attributes.ATTACK_DAMAGE));
        assertEquals(0.21D, sheepAttr.getValue(Attributes.MOVEMENT_SPEED));
        assertEquals(1.10D, DarkSheepEntity.MELEE_SPEED);

        var cowAttr = DarkCowEntity.createAttributes().build();
        assertEquals(30.0D, cowAttr.getValue(Attributes.MAX_HEALTH));
        assertEquals(5.0D, cowAttr.getValue(Attributes.ATTACK_DAMAGE));
        assertEquals(0.20D, cowAttr.getValue(Attributes.MOVEMENT_SPEED));
        assertEquals(1.05D, DarkCowEntity.MELEE_SPEED);
        assertTrue(DarkChickEntity.MELEE_SPEED > 1.0D
                && DarkChickenEntity.MELEE_SPEED > 1.0D
                && DarkSheepEntity.MELEE_SPEED > 1.0D
                && DarkCowEntity.MELEE_SPEED > 1.0D);

        // Spawner items map 1-to-1 to DarkMobType
        assertEquals(DarkMobType.COW, MiningContent.DARK_COW_SPAWNER.get().mobType());
        assertEquals(DarkMobType.SHEEP, MiningContent.DARK_SHEEP_SPAWNER.get().mobType());
        assertEquals(DarkMobType.CHICKEN, MiningContent.DARK_CHICKEN_SPAWNER.get().mobType());
        assertEquals(DarkMobType.CHICK, MiningContent.DARK_CHICK_SPAWNER.get().mobType());

        // Slow-fall damping applies only when airborne and descending
        Vec3 falling = new Vec3(0.1D, -0.5D, -0.2D);
        Vec3 damped = DarkPoultryEntity.applySlowFall(false, falling);
        assertEquals(0.1D, damped.x, 1e-6D);
        assertEquals(-0.3D, damped.y, 1e-6D);
        assertEquals(-0.2D, damped.z, 1e-6D);
        assertSame(falling, DarkPoultryEntity.applySlowFall(true, falling));
        Vec3 rising = new Vec3(0.0D, 0.4D, 0.0D);
        assertSame(rising, DarkPoultryEntity.applySlowFall(false, rising));

        // Direct sound, fall immunity, cluster size, and pickResult checks via uninitialized stubs?
        // Construct via Unsafe is unnecessary; verify pure static sound references & entity fall immunity tag below.
        var chickenSounds = SoundEvents.CHICKEN_SOUNDS.get(ChickenSoundVariants.SoundSet.CLASSIC).adultSounds();
        assertNotNull(chickenSounds.ambientSound().value());
        assertNotNull(chickenSounds.hurtSound().value());
        assertNotNull(chickenSounds.deathSound().value());
        assertNotNull(chickenSounds.stepSound().value());
        assertNotNull(SoundEvents.SHEEP_AMBIENT);
        assertNotNull(SoundEvents.SHEEP_HURT);
        assertNotNull(SoundEvents.SHEEP_DEATH);
        assertNotNull(SoundEvents.SHEEP_STEP);
        var cowSounds = SoundEvents.COW_SOUNDS.get(CowSoundVariants.SoundSet.CLASSIC);
        assertNotNull(cowSounds.ambientSound().value());
        assertNotNull(cowSounds.hurtSound().value());
        assertNotNull(cowSounds.deathSound().value());
        assertNotNull(cowSounds.stepSound().value());

        // Check overridden instance methods directly without ticking a ServerLevel
        assertDoesNotThrow(() -> {
            DarkChickEntity chick = allocate(DarkChickEntity.class);
            assertEquals(DarkMobType.CHICK, chick.darkMobType());
            assertEquals(1, chick.getMaxSpawnClusterSize());
            assertEquals(1.1F, chick.stepSoundPitch());
            assertEquals(chickenSounds.ambientSound().value(), chick.getAmbientSound());
            assertEquals(chickenSounds.hurtSound().value(), chick.getHurtSound(null));
            assertEquals(chickenSounds.deathSound().value(), chick.getDeathSound());
            assertEquals(chickenSounds.stepSound().value(), chick.stepSoundEvent());
            assertFalse(chick.causeFallDamage(25.0D, 1.0F, null));
            assertTrue(chick.getPickResult().is(MiningContent.DARK_CHICK_SPAWNER.get()));

            DarkChickenEntity chicken = allocate(DarkChickenEntity.class);
            assertEquals(DarkMobType.CHICKEN, chicken.darkMobType());
            assertEquals(1, chicken.getMaxSpawnClusterSize());
            assertEquals(1.0F, chicken.stepSoundPitch());
            assertEquals(chickenSounds.ambientSound().value(), chicken.getAmbientSound());
            assertEquals(chickenSounds.stepSound().value(), chicken.stepSoundEvent());
            assertFalse(chicken.causeFallDamage(25.0D, 1.0F, null));
            assertTrue(chicken.getPickResult().is(MiningContent.DARK_CHICKEN_SPAWNER.get()));

            DarkSheepEntity sheep = allocate(DarkSheepEntity.class);
            assertEquals(DarkMobType.SHEEP, sheep.darkMobType());
            assertEquals(1, sheep.getMaxSpawnClusterSize());
            assertEquals(SoundEvents.SHEEP_AMBIENT, sheep.getAmbientSound());
            assertEquals(SoundEvents.SHEEP_HURT, sheep.getHurtSound(null));
            assertEquals(SoundEvents.SHEEP_DEATH, sheep.getDeathSound());
            assertTrue(sheep.getPickResult().is(MiningContent.DARK_SHEEP_SPAWNER.get()));

            DarkCowEntity cow = allocate(DarkCowEntity.class);
            assertEquals(DarkMobType.COW, cow.darkMobType());
            assertEquals(1, cow.getMaxSpawnClusterSize());
            assertEquals(0.4F, cow.getSoundVolume());
            SoundEvent cowAmbient = cow.getAmbientSound();
            assertEquals(cowSounds.ambientSound().value(), cowAmbient);
            assertEquals(cowSounds.hurtSound().value(), cow.getHurtSound(null));
            assertEquals(cowSounds.deathSound().value(), cow.getDeathSound());
            assertEquals(cowSounds.stepSound().value(), cow.stepSoundEvent());
            assertTrue(cow.getPickResult().is(MiningContent.DARK_COW_SPAWNER.get()));
        });
    }

    @Test
    void darkMobSpawnRulesExactFloorsModulosDensityAndPeaceful() {
        // Non-positive floors always fail even with animalsOnEveryFloor
        for (DarkMobType type : DarkMobType.values()) {
            assertFalse(DarkMobSpawnRules.isFloorEligible(type, 0, false));
            assertFalse(DarkMobSpawnRules.isFloorEligible(type, -5, false));
            assertFalse(DarkMobSpawnRules.isFloorEligible(type, 0, true));
            assertFalse(DarkMobSpawnRules.isFloorEligible(type, -10, true));
        }

        // Dark Chick: floor >= 10, (floor - 3) % 7 == 0, < 2 in radius 16
        assertFalse(DarkMobSpawnRules.isFloorEligible(DarkMobType.CHICK, 3));
        assertFalse(DarkMobSpawnRules.isFloorEligible(DarkMobType.CHICK, 9));
        assertTrue(DarkMobSpawnRules.isFloorEligible(DarkMobType.CHICK, 10));
        assertTrue(DarkMobSpawnRules.isFloorEligible(DarkMobType.CHICK, 17));
        assertTrue(DarkMobSpawnRules.isFloorEligible(DarkMobType.CHICK, 24));
        for (int f = 11; f <= 16; f++) {
            assertFalse(DarkMobSpawnRules.isFloorEligible(DarkMobType.CHICK, f), "Chick floor " + f);
            assertTrue(DarkMobSpawnRules.isFloorEligible(DarkMobType.CHICK, f, true));
        }
        assertTrue(DarkMobSpawnRules.canNaturallySpawn(DarkMobType.CHICK, Difficulty.EASY, true, true, 10, 0));
        assertTrue(DarkMobSpawnRules.canNaturallySpawn(DarkMobType.CHICK, Difficulty.NORMAL, true, true, 10, 1));
        assertFalse(DarkMobSpawnRules.canNaturallySpawn(DarkMobType.CHICK, Difficulty.HARD, true, true, 10, 2));

        // Dark Chicken: floor >= 43, (floor + 1) % 11 == 0, < 1 in radius 16
        assertFalse(DarkMobSpawnRules.isFloorEligible(DarkMobType.CHICKEN, 32));
        assertFalse(DarkMobSpawnRules.isFloorEligible(DarkMobType.CHICKEN, 42));
        assertTrue(DarkMobSpawnRules.isFloorEligible(DarkMobType.CHICKEN, 43));
        assertTrue(DarkMobSpawnRules.isFloorEligible(DarkMobType.CHICKEN, 54));
        assertTrue(DarkMobSpawnRules.isFloorEligible(DarkMobType.CHICKEN, 65));
        assertFalse(DarkMobSpawnRules.isFloorEligible(DarkMobType.CHICKEN, 44));
        assertTrue(DarkMobSpawnRules.isFloorEligible(DarkMobType.CHICKEN, 44, true));
        assertTrue(DarkMobSpawnRules.canNaturallySpawn(DarkMobType.CHICKEN, Difficulty.EASY, true, true, 43, 0));
        assertFalse(DarkMobSpawnRules.canNaturallySpawn(DarkMobType.CHICKEN, Difficulty.EASY, true, true, 43, 1));

        // Dark Sheep: floor >= 85, (floor + 6) % 13 == 0, < 1 in radius 24
        assertFalse(DarkMobSpawnRules.isFloorEligible(DarkMobType.SHEEP, 72));
        assertFalse(DarkMobSpawnRules.isFloorEligible(DarkMobType.SHEEP, 84));
        assertTrue(DarkMobSpawnRules.isFloorEligible(DarkMobType.SHEEP, 85));
        assertTrue(DarkMobSpawnRules.isFloorEligible(DarkMobType.SHEEP, 98));
        assertTrue(DarkMobSpawnRules.isFloorEligible(DarkMobType.SHEEP, 111));
        assertFalse(DarkMobSpawnRules.isFloorEligible(DarkMobType.SHEEP, 86));
        assertTrue(DarkMobSpawnRules.isFloorEligible(DarkMobType.SHEEP, 86, true));
        assertTrue(DarkMobSpawnRules.canNaturallySpawn(DarkMobType.SHEEP, Difficulty.NORMAL, true, true, 85, 0));
        assertFalse(DarkMobSpawnRules.canNaturallySpawn(DarkMobType.SHEEP, Difficulty.NORMAL, true, true, 85, 1));

        // Dark Cow: floor >= 127, (floor - 8) % 17 == 0, < 1 in radius 32
        assertFalse(DarkMobSpawnRules.isFloorEligible(DarkMobType.COW, 110));
        assertFalse(DarkMobSpawnRules.isFloorEligible(DarkMobType.COW, 126));
        assertTrue(DarkMobSpawnRules.isFloorEligible(DarkMobType.COW, 127));
        assertTrue(DarkMobSpawnRules.isFloorEligible(DarkMobType.COW, 144));
        assertTrue(DarkMobSpawnRules.isFloorEligible(DarkMobType.COW, 161));
        assertFalse(DarkMobSpawnRules.isFloorEligible(DarkMobType.COW, 128));
        assertTrue(DarkMobSpawnRules.isFloorEligible(DarkMobType.COW, 128, true));
        assertTrue(DarkMobSpawnRules.canNaturallySpawn(DarkMobType.COW, Difficulty.HARD, true, true, 127, 0));
        assertFalse(DarkMobSpawnRules.canNaturallySpawn(DarkMobType.COW, Difficulty.HARD, true, true, 127, 1));

        // Difficulty, dimension, and floor block guards
        assertFalse(DarkMobSpawnRules.canNaturallySpawn(DarkMobType.CHICK, Difficulty.PEACEFUL, true, true, 10, 0));
        assertFalse(DarkMobSpawnRules.canNaturallySpawn(DarkMobType.COW, Difficulty.PEACEFUL, true, true, 127, 0));
        assertFalse(DarkMobSpawnRules.canNaturallySpawn(DarkMobType.CHICK, Difficulty.NORMAL, false, true, 10, 0));
        assertFalse(DarkMobSpawnRules.canNaturallySpawn(DarkMobType.CHICK, Difficulty.NORMAL, true, false, 10, 0));

        // Density boxes isolate vertically to +-3 around the floor
        BlockPos origin = new BlockPos(10, 50, 20);
        AABB chickBox = DarkMobSpawnRules.densityBox(origin, DarkMobType.CHICK);
        assertEquals(33.0D, chickBox.getXsize(), 1e-6D);
        assertEquals(7.0D, chickBox.getYsize(), 1e-6D);
        assertEquals(33.0D, chickBox.getZsize(), 1e-6D);
        assertEquals(49.0D, DarkMobSpawnRules.densityBox(origin, DarkMobType.SHEEP).getXsize(), 1e-6D);
        assertEquals(65.0D, DarkMobSpawnRules.densityBox(origin, DarkMobType.COW).getXsize(), 1e-6D);
    }

    @Test
    void biomeSpawnersAndEntityLootTablesDecodeAndRollCleanly() throws Exception {
        CropTestSupport.bindItems();
        Path root = findProjectRoot();
        Path dataDir = root.resolve("src/main/resources/data/harvestfestival");

        // Parse biome/mine.json via real MobSpawnSettings.CODEC
        JsonObject biomeJson = readJson(dataDir.resolve("worldgen/biome/mine.json"));
        MobSpawnSettings spawnSettings = MobSpawnSettings.CODEC.codec()
                .parse(JsonOps.INSTANCE, biomeJson)
                .getOrThrow();
        var monsterEntries = spawnSettings.getMobs(MobCategory.MONSTER).unwrap();
        assertEquals(5, monsterEntries.size());
        Map<String, Integer> weights = new LinkedHashMap<>();
        for (var weighted : monsterEntries) {
            var data = weighted.value();
            weights.put(BuiltInRegistries.ENTITY_TYPE.getKey(data.type()).toString(), weighted.weight());
            assertEquals(1, data.minCount());
            assertEquals(1, data.maxCount());
        }
        assertEquals(Map.of(
                "harvestfestival:dark_chick", 26,
                "harvestfestival:dark_chicken", 25,
                "harvestfestival:dark_sheep", 24,
                "harvestfestival:dark_cow", 23,
                "minecraft:bat", 2), weights);
        for (MobCategory cat : MobCategory.values()) {
            if (cat != MobCategory.MONSTER) {
                assertTrue(spawnSettings.getMobs(cat).isEmpty(), "Expected empty spawner list for " + cat);
            }
        }

        // Compose RegistryOps with built-in registries + stub Enchantments.LOOTING holder for LootTable.DIRECT_CODEC
        HolderLookup.Provider provider = providerWithLooting();
        var ops = RegistryOps.create(JsonOps.INSTANCE, provider);

        // 1. dark_chick: always 1 black_feather without looting
        Path chickPath = dataDir.resolve("loot_table/entities/dark_chick.json");
        JsonObject chickJson = readJson(chickPath);
        LootTable chickTable = LootTable.DIRECT_CODEC.parse(ops, chickJson).getOrThrow();
        List<ItemStack> chickDrops = rollOnce(chickTable, provider, 1L);
        assertEquals(1, chickDrops.size());
        assertTrue(chickDrops.getFirst().is(MiningContent.BLACK_FEATHER.get()));
        assertEquals(1, chickDrops.getFirst().getCount());
        assertTrue(Files.readString(chickPath, StandardCharsets.UTF_8).contains("minecraft:enchanted_count_increase"));
        assertTrue(Files.readString(chickPath, StandardCharsets.UTF_8).contains("minecraft:looting"));

        // 2. dark_chicken: black_feather (0..2) + chicken (1)
        Path chickenPath = dataDir.resolve("loot_table/entities/dark_chicken.json");
        LootTable chickenTable = LootTable.DIRECT_CODEC.parse(ops, readJson(chickenPath)).getOrThrow();
        Set<Item> chickenSeen = rollMany(chickenTable, provider, 120);
        assertTrue(chickenSeen.contains(MiningContent.BLACK_FEATHER.get()));
        assertTrue(chickenSeen.contains(Items.CHICKEN));
        String chickenRaw = Files.readString(chickenPath, StandardCharsets.UTF_8);
        assertTrue(chickenRaw.contains("minecraft:furnace_smelt"));
        assertTrue(chickenRaw.contains("is_on_fire"));

        // 3. dark_sheep: gray_wool + nested minecraft:entities/sheep
        Path sheepPath = dataDir.resolve("loot_table/entities/dark_sheep.json");
        JsonObject sheepJson = readJson(sheepPath);
        LootTable sheepTable = LootTable.DIRECT_CODEC.parse(ops, sheepJson).getOrThrow();
        assertEquals("minecraft:gray_wool",
                sheepJson.getAsJsonArray("pools").get(0).getAsJsonObject()
                        .getAsJsonArray("entries").get(0).getAsJsonObject().get("name").getAsString());
        JsonObject sheepNested = sheepJson.getAsJsonArray("pools").get(1).getAsJsonObject()
                .getAsJsonArray("entries").get(0).getAsJsonObject();
        assertEquals("minecraft:loot_table", sheepNested.get("type").getAsString());
        assertEquals("minecraft:entities/sheep", sheepNested.get("value").getAsString());
        Set<Item> sheepSeen = rollMany(sheepTable, provider, 10);
        assertTrue(sheepSeen.contains(Items.WOOL.gray()));

        // 4. dark_cow: black_leather (0..2) + beef (1..3)
        Path cowPath = dataDir.resolve("loot_table/entities/dark_cow.json");
        LootTable cowTable = LootTable.DIRECT_CODEC.parse(ops, readJson(cowPath)).getOrThrow();
        Set<Item> cowSeen = rollMany(cowTable, provider, 120);
        assertTrue(cowSeen.contains(MiningContent.BLACK_LEATHER.get()));
        assertTrue(cowSeen.contains(Items.BEEF));
        String cowRaw = Files.readString(cowPath, StandardCharsets.UTF_8);
        assertTrue(cowRaw.contains("minecraft:furnace_smelt"));
        assertTrue(cowRaw.contains("is_on_fire"));
    }

    @Test
    void pricesTagsSixMitTexturesModelsAndTranslationsAreValid() throws Exception {
        CropTestSupport.bindItems();
        Path root = findProjectRoot();
        Path refAssets = root.resolve("reference/original-1.12.2/src/main/resources/assets/harvestfestival");
        Path portAssets = root.resolve("src/main/resources/assets/harvestfestival");
        Path portData = root.resolve("src/main/resources/data");

        // Shipping prices (50G / 150G) loaded via real ShippingPrices reload listener
        Path dataDir = directory.resolve("data");
        for (String rel : List.of(
                "harvestfestival/shipping_prices/items/harvestfestival/black_feather.json",
                "harvestfestival/shipping_prices/items/harvestfestival/black_leather.json")) {
            Path dst = dataDir.resolve(rel);
            Files.createDirectories(dst.getParent());
            Files.copy(portData.resolve(rel), dst);
        }
        try (var manager = new MultiPackResourceManager(
                PackType.SERVER_DATA,
                List.of(new PathPackResources(
                        new PackLocationInfo("dark-drops-test", Component.literal("Dark drops"), PackSource.DEFAULT, Optional.empty()),
                        directory)))) {
            PreparableReloadListener.PreparationBarrier barrier = CompletableFutureBarrier::done;
            ShippingPrices.INSTANCE.reload(
                    new PreparableReloadListener.SharedState(manager),
                    Runnable::run,
                    barrier,
                    Runnable::run).join();
            assertEquals(50L, ShippingPrices.INSTANCE.price(new ItemStack(MiningContent.BLACK_FEATHER.get())));
            assertEquals(150L, ShippingPrices.INSTANCE.price(new ItemStack(MiningContent.BLACK_LEATHER.get())));
        }

        // Tags: #c:feathers, #c:leathers, gifts/blacklist, fall_damage_immune, and NOT in #harvestfestival:materials
        assertTagContains(portData, "c/tags/item/feathers.json", "harvestfestival:black_feather");
        assertTagContains(portData, "c/tags/item/leathers.json", "harvestfestival:black_leather");
        String materials = Files.readString(portData.resolve("harvestfestival/tags/item/materials.json"), StandardCharsets.UTF_8);
        assertFalse(materials.contains("black_feather"));
        assertFalse(materials.contains("black_leather"));
        for (String spawner : List.of(
                "harvestfestival:dark_cow_spawner",
                "harvestfestival:dark_sheep_spawner",
                "harvestfestival:dark_chicken_spawner",
                "harvestfestival:dark_chick_spawner")) {
            assertTagContains(portData, "harvestfestival/tags/item/gifts/blacklist.json", spawner);
        }
        assertTagContains(portData, "minecraft/tags/entity_type/fall_damage_immune.json", "harvestfestival:dark_chicken");
        assertTagContains(portData, "minecraft/tags/entity_type/fall_damage_immune.json", "harvestfestival:dark_chick");

        // 6 MIT textures with exact dimensions & SHA-256
        var sha = MessageDigest.getInstance("SHA-256");
        assertMitTexture(sha, refAssets.resolve("textures/entity/dark_cow.png"),
                portAssets.resolve("textures/entity/dark_cow.png"), 128, 128);
        assertMitTexture(sha, refAssets.resolve("textures/entity/dark_sheep.png"),
                portAssets.resolve("textures/entity/dark_sheep.png"), 128, 64);
        assertMitTexture(sha, refAssets.resolve("textures/entity/dark_chicken.png"),
                portAssets.resolve("textures/entity/dark_chicken.png"), 64, 32);
        assertMitTexture(sha, refAssets.resolve("textures/entity/dark_chick.png"),
                portAssets.resolve("textures/entity/dark_chick.png"), 64, 32);
        assertMitTexture(sha, refAssets.resolve("textures/items/feather.png"),
                portAssets.resolve("textures/item/black_feather.png"), 16, 16);
        assertMitTexture(sha, refAssets.resolve("textures/items/leather.png"),
                portAssets.resolve("textures/item/black_leather.png"), 16, 16);

        // Item definitions & generated models
        for (String drop : List.of("black_feather", "black_leather")) {
            JsonObject itemDef = readJson(portAssets.resolve("items/" + drop + ".json"));
            assertEquals("harvestfestival:item/" + drop,
                    itemDef.getAsJsonObject("model").get("model").getAsString());
            JsonObject model = readJson(portAssets.resolve("models/item/" + drop + ".json"));
            assertEquals("harvestfestival:item/" + drop,
                    model.getAsJsonObject("textures").get("layer0").getAsString());
        }
        Map<String, String> expectedEggs = Map.of(
                "dark_cow_spawner", "minecraft:item/cow_spawn_egg",
                "dark_sheep_spawner", "minecraft:item/sheep_spawn_egg",
                "dark_chicken_spawner", "minecraft:item/chicken_spawn_egg",
                "dark_chick_spawner", "minecraft:item/chicken_spawn_egg");
        for (var entry : expectedEggs.entrySet()) {
            JsonObject itemDef = readJson(portAssets.resolve("items/" + entry.getKey() + ".json"));
            assertEquals(entry.getValue(), itemDef.getAsJsonObject("model").get("model").getAsString());
        }

        // Translations in both en_us.json and pt_br.json
        List<String> keys = List.of(
                "entity.harvestfestival.dark_cow",
                "entity.harvestfestival.dark_sheep",
                "entity.harvestfestival.dark_chicken",
                "entity.harvestfestival.dark_chick",
                "item.harvestfestival.black_feather",
                "item.harvestfestival.black_leather",
                "item.harvestfestival.dark_cow_spawner",
                "item.harvestfestival.dark_sheep_spawner",
                "item.harvestfestival.dark_chicken_spawner",
                "item.harvestfestival.dark_chick_spawner");
        for (String lang : List.of("en_us.json", "pt_br.json")) {
            JsonObject obj = readJson(portAssets.resolve("lang/" + lang));
            for (String key : keys) {
                assertTrue(obj.has(key), "Missing " + key + " in " + lang);
                assertFalse(obj.get(key).getAsString().isBlank(), "Blank " + key + " in " + lang);
            }
        }
    }

    private static void assertEntityType(EntityType<?> type, String id, float width, float height, float eyeHeight) {
        assertEquals(Identifier.fromNamespaceAndPath("harvestfestival", id), BuiltInRegistries.ENTITY_TYPE.getKey(type));
        assertEquals(MobCategory.MONSTER, type.getCategory());
        assertFalse(type.isAllowedInPeaceful());
        assertEquals(width, type.getWidth(), 1e-4F);
        assertEquals(height, type.getHeight(), 1e-4F);
        assertEquals(eyeHeight, type.getDimensions().eyeHeight(), 1e-4F);
        assertEquals(
                Optional.of(ResourceKey.create(Registries.LOOT_TABLE,
                        Identifier.fromNamespaceAndPath("harvestfestival", "entities/" + id))),
                type.getDefaultLootTable());
    }

    private static HolderLookup.Provider providerWithLooting() {
        var base = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        Holder<Enchantment> looting = Holder.Reference.createStandAlone(null, Enchantments.LOOTING);
        HolderLookup.RegistryLookup<Enchantment> enchantLookup = new HolderLookup.RegistryLookup<>() {
            @Override public ResourceKey<? extends net.minecraft.core.Registry<? extends Enchantment>> key() { return Registries.ENCHANTMENT; }
            @Override public com.mojang.serialization.Lifecycle registryLifecycle() { return com.mojang.serialization.Lifecycle.stable(); }
            @Override public Stream<Holder.Reference<Enchantment>> listElements() { return Stream.of((Holder.Reference<Enchantment>) looting); }
            @Override public Stream<net.minecraft.core.HolderSet.Named<Enchantment>> listTags() { return Stream.empty(); }
            @Override public Optional<Holder.Reference<Enchantment>> get(ResourceKey<Enchantment> key) {
                return Enchantments.LOOTING.equals(key) ? Optional.of((Holder.Reference<Enchantment>) looting) : Optional.empty();
            }
            @Override public Optional<net.minecraft.core.HolderSet.Named<Enchantment>> get(TagKey<Enchantment> key) { return Optional.empty(); }
        };
        return new HolderLookup.Provider() {
            @Override public Stream<ResourceKey<? extends net.minecraft.core.Registry<?>>> listRegistryKeys() {
                return Stream.concat(base.listRegistryKeys(), Stream.of(Registries.ENCHANTMENT));
            }
            @SuppressWarnings("unchecked")
            @Override public <T> Optional<? extends HolderLookup.RegistryLookup<T>> lookup(
                    ResourceKey<? extends net.minecraft.core.Registry<? extends T>> registryKey) {
                if (Registries.ENCHANTMENT.equals(registryKey)) {
                    return Optional.of((HolderLookup.RegistryLookup<T>) enchantLookup);
                }
                return base.lookup(registryKey);
            }
        };
    }

    private static List<ItemStack> rollOnce(LootTable table, HolderGetter.Provider resolver, long seed) throws Exception {
        var params = new LootParams.Builder(null).create(LootContextParamSets.EMPTY);
        var ctor = LootContext.class.getDeclaredConstructor(LootParams.class, RandomSource.class, HolderGetter.Provider.class);
        ctor.setAccessible(true);
        LootContext ctx = ctor.newInstance(params, RandomSource.create(seed), resolver);
        List<ItemStack> out = new ArrayList<>();
        table.getRandomItemsRaw(ctx, out::add);
        return out;
    }

    private static Set<Item> rollMany(LootTable table, HolderGetter.Provider resolver, int rolls) throws Exception {
        Set<Item> seen = new HashSet<>();
        for (int i = 0; i < rolls; i++) {
            for (ItemStack stack : rollOnce(table, resolver, 1000L + i)) {
                if (!stack.isEmpty()) {
                    seen.add(stack.getItem());
                }
            }
        }
        return seen;
    }

    private static void assertTagContains(Path dataRoot, String rel, String expected) throws Exception {
        JsonObject obj = readJson(dataRoot.resolve(rel));
        JsonArray values = obj.getAsJsonArray("values");
        for (JsonElement elem : values) {
            String id = elem.isJsonPrimitive() ? elem.getAsString() : elem.getAsJsonObject().get("id").getAsString();
            if (expected.equals(id)) {
                return;
            }
        }
        fail("Expected " + expected + " in " + rel);
    }

    private static void assertMitTexture(MessageDigest sha, Path orig, Path port, int w, int h) throws Exception {
        assertTrue(Files.isRegularFile(orig), "Missing ref texture: " + orig);
        assertTrue(Files.isRegularFile(port), "Missing port texture: " + port);
        BufferedImage img = ImageIO.read(port.toFile());
        assertNotNull(img, "Unreadable texture: " + port);
        assertEquals(w, img.getWidth(), "Width mismatch for " + port);
        assertEquals(h, img.getHeight(), "Height mismatch for " + port);
        String origHash = HexFormat.of().formatHex(sha.digest(Files.readAllBytes(orig)));
        String portHash = HexFormat.of().formatHex(sha.digest(Files.readAllBytes(port)));
        assertEquals(origHash, portHash, "SHA-256 mismatch for " + port.getFileName());
    }

    private static JsonObject readJson(Path path) throws Exception {
        try (var reader = new InputStreamReader(Files.newInputStream(path), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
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

    @SuppressWarnings("unchecked")
    private static <T> T allocate(Class<T> type) throws Exception {
        var field = Class.forName("sun.misc.Unsafe").getDeclaredField("theUnsafe");
        field.setAccessible(true);
        Object unsafe = field.get(null);
        return (T) unsafe.getClass().getMethod("allocateInstance", Class.class).invoke(unsafe, type);
    }

    private static final class CompletableFutureBarrier {
        static <T> java.util.concurrent.CompletableFuture<T> done(T result) {
            return java.util.concurrent.CompletableFuture.completedFuture(result);
        }
    }
}
