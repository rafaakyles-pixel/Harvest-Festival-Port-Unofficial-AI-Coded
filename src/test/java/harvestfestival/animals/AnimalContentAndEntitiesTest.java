package harvestfestival.animals;

import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AnimalContentAndEntitiesTest {
    @Test
    void entitiesAndAttributesMatchOriginal1122() {
        assertEquals(Identifier.parse("harvestfestival:cow"), BuiltInRegistries.ENTITY_TYPE.getKey(AnimalContent.COW.get()));
        assertEquals(Identifier.parse("harvestfestival:sheep"), BuiltInRegistries.ENTITY_TYPE.getKey(AnimalContent.SHEEP.get()));
        assertEquals(Identifier.parse("harvestfestival:chicken"), BuiltInRegistries.ENTITY_TYPE.getKey(AnimalContent.CHICKEN.get()));

        assertEquals(0.9F, AnimalContent.COW.get().getWidth(), 0.001F);
        assertEquals(1.4F, AnimalContent.COW.get().getHeight(), 0.001F);
        assertEquals(0.9F, HfCowEntity.ADULT_DIMENSIONS.width(), 0.001F);
        assertEquals(1.4F, HfCowEntity.ADULT_DIMENSIONS.height(), 0.001F);
        assertEquals(0.45F, HfCowEntity.BABY_DIMENSIONS.width(), 0.001F);
        assertEquals(0.7F, HfCowEntity.BABY_DIMENSIONS.height(), 0.001F);

        assertEquals(50.0D, HfCowEntity.createAttributes().build().getValue(Attributes.MAX_HEALTH));
        assertEquals(60.0D, HfSheepEntity.createAttributes().build().getValue(Attributes.MAX_HEALTH));
        assertEquals(20.0D, HfChickenEntity.createAttributes().build().getValue(Attributes.MAX_HEALTH));

        assertEquals(12, AnimalSpecies.COW.minLifespanYears());
        assertEquals(20, AnimalSpecies.COW.maxLifespanYears());
        assertEquals(1, AnimalSpecies.COW.daysBetweenProduction());
        assertEquals(8, AnimalSpecies.SHEEP.minLifespanYears());
        assertEquals(12, AnimalSpecies.SHEEP.maxLifespanYears());
        assertEquals(7, AnimalSpecies.SHEEP.daysBetweenProduction());
        assertEquals(3, AnimalSpecies.CHICKEN.minLifespanYears());
        assertEquals(10, AnimalSpecies.CHICKEN.maxLifespanYears());
        assertEquals(1, AnimalSpecies.CHICKEN.daysBetweenProduction());
    }

    @Test
    void spawnersRanchTagRecipeFoodTagsAndEntityTexturesExistWithExactHashes() throws Exception {
        ClassLoader cl = AnimalContentAndEntitiesTest.class.getClassLoader();

        assertEquals(AnimalSpecies.COW, AnimalContent.COW_SPAWNER.get().species());
        assertEquals(AnimalSpecies.SHEEP, AnimalContent.SHEEP_SPAWNER.get().species());
        assertEquals(AnimalSpecies.CHICKEN, AnimalContent.CHICKEN_SPAWNER.get().species());

        // Client item models for spawners & ranch_tag
        for (String id : List.of("cow_spawner", "sheep_spawner", "chicken_spawner", "ranch_tag")) {
            assertNotNull(cl.getResource("assets/harvestfestival/items/" + id + ".json"), "Missing items/" + id + ".json");
        }

        // Recipe for ranch_tag
        try (var in = cl.getResourceAsStream("data/harvestfestival/recipe/ranch_tag.json")) {
            assertNotNull(in);
            var obj = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            assertEquals("harvestfestival:ranch_tag", obj.getAsJsonObject("result").get("id").getAsString());
        }

        // Animal food and domesticatable tags
        for (String tag : List.of(
                "data/harvestfestival/tags/item/animal_food/grass.json",
                "data/harvestfestival/tags/item/animal_food/seed.json",
                "data/harvestfestival/tags/entity_type/domesticatable/cow.json",
                "data/harvestfestival/tags/entity_type/domesticatable/sheep.json",
                "data/harvestfestival/tags/entity_type/domesticatable/chicken.json")) {
            assertNotNull(cl.getResource(tag), "Missing tag: " + tag);
        }

        Path root = findProjectRoot();
        // 7 MIT entity textures copied with exact SHA256
        for (String tex : List.of(
                "cow_adult.png", "cow_child.png",
                "sheep_adult.png", "sheep_adult_sheared.png", "sheep_child.png",
                "chicken_adult.png", "chicken_child.png")) {
            Path orig = root.resolve("reference/original-1.12.2/src/main/resources/assets/harvestfestival/textures/entity/" + tex);
            Path port = root.resolve("src/main/resources/assets/harvestfestival/textures/entity/" + tex);
            assertTrue(Files.isRegularFile(port), "Missing entity texture: " + port);
            assertEquals(sha256(orig), sha256(port), "SHA256 mismatch for " + tex);
        }

        // No dark animal orphan textures copied
        assertFalse(Files.exists(root.resolve("src/main/resources/assets/harvestfestival/textures/entity/dark_cow.png")));
        assertFalse(Files.exists(root.resolve("src/main/resources/assets/harvestfestival/textures/entity/dark_sheep.png")));
        assertFalse(Files.exists(root.resolve("src/main/resources/assets/harvestfestival/textures/entity/dark_chicken.png")));
        assertFalse(Files.exists(root.resolve("src/main/resources/assets/harvestfestival/textures/entity/dark_chick.png")));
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
