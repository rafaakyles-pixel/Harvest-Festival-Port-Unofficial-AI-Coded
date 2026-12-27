package harvestfestival.animals;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import harvestfestival.core.SizeableContract;
import harvestfestival.core.SizeableSize;
import harvestfestival.crops.CropTestSupport;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SizeableProductsTest {

    @Test
    void sizeableDataComponentFoodValuesAndFormattedNamesMatchOriginal() {
        CropTestSupport.bindItems();

        assertEquals(0, SizeableSize.SMALL.relationshipRequirement());
        assertEquals(9000, SizeableSize.MEDIUM.relationshipRequirement());
        assertEquals(18000, SizeableSize.LARGE.relationshipRequirement());

        // Egg: 3/4/5 hunger, 0.8F saturation
        for (int i = 0; i < SizeableSize.values().length; i++) {
            SizeableSize size = SizeableSize.values()[i];
            ItemStack egg = SizeableProductItem.createStack(AnimalContent.EGG.get(), size, 1);
            assertEquals(size, SizeableContract.getSize(egg));
            FoodProperties eggFood = egg.get(DataComponents.FOOD);
            assertNotNull(eggFood);
            assertEquals(3 + i, eggFood.nutrition());
            assertEquals(0.8F, eggFood.saturation() / (2.0F * eggFood.nutrition()), 0.001F);
            assertTrue(egg.has(DataComponents.CONSUMABLE));

            // Milk: 2/3/4 hunger, 0.6F saturation
            ItemStack milk = SizeableProductItem.createStack(AnimalContent.MILK.get(), size, 1);
            assertEquals(size, SizeableContract.getSize(milk));
            FoodProperties milkFood = milk.get(DataComponents.FOOD);
            assertNotNull(milkFood);
            assertEquals(2 + i, milkFood.nutrition());
            assertEquals(0.6F, milkFood.saturation() / (2.0F * milkFood.nutrition()), 0.001F);
            assertTrue(milk.has(DataComponents.CONSUMABLE));

            // Wool: non-edible
            ItemStack wool = SizeableProductItem.createStack(AnimalContent.WOOL.get(), size, 1);
            assertEquals(size, SizeableContract.getSize(wool));
            assertNull(wool.get(DataComponents.FOOD));
            assertNull(wool.get(DataComponents.CONSUMABLE));

            var nameContents = assertInstanceOf(TranslatableContents.class, egg.getHoverName().getContents());
            assertEquals("harvestfestival.sizeable.format", nameContents.getKey());
        }

        // SizeableSize stream codec round-trip
        for (SizeableSize size : SizeableSize.values()) {
            ByteBuf buf = Unpooled.buffer();
            try {
                SizeableSize.STREAM_CODEC.encode(buf, size);
                assertEquals(size, SizeableSize.STREAM_CODEC.decode(buf));
                assertEquals(0, buf.readableBytes());
            } finally {
                buf.release();
            }
        }
    }

    @Test
    void giftTagsAssetsAndTranslationsMatchOriginalHashes() throws Exception {
        ClassLoader cl = SizeableProductsTest.class.getClassLoader();

        // Gift and common tags
        assertTagContains(cl, "data/c/tags/item/eggs.json", "harvestfestival:egg");
        assertTagContains(cl, "data/harvestfestival/tags/item/gifts/egg.json", "harvestfestival:egg");
        assertTagContains(cl, "data/harvestfestival/tags/item/gifts/milk.json", "harvestfestival:milk");
        assertTagContains(cl, "data/harvestfestival/tags/item/gifts/wool.json", "harvestfestival:wool");
        assertTagContains(cl, "data/harvestfestival/tags/item/gifts/blacklist.json", "harvestfestival:cow_spawner");
        assertTagContains(cl, "data/harvestfestival/tags/item/gifts/blacklist.json", "harvestfestival:sheep_spawner");
        assertTagContains(cl, "data/harvestfestival/tags/item/gifts/blacklist.json", "harvestfestival:chicken_spawner");
        assertTagContains(cl, "data/harvestfestival/tags/item/gifts/blacklist.json", "harvestfestival:ranch_tag");

        Path root = findProjectRoot();
        // Item models and select component definitions
        for (String product : List.of("egg", "milk", "wool")) {
            try (var in = cl.getResourceAsStream("assets/harvestfestival/items/" + product + ".json")) {
                assertNotNull(in, "Missing client item model: " + product);
                JsonObject obj = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
                JsonObject model = obj.getAsJsonObject("model");
                assertEquals("minecraft:select", model.get("type").getAsString());
                assertEquals("minecraft:component", model.get("property").getAsString());
                assertEquals("harvestfestival:size", model.get("component").getAsString());
            }
            for (String size : List.of("small", "medium", "large")) {
                String name = product + "_" + size;
                assertNotNull(cl.getResource("assets/harvestfestival/models/item/" + name + ".json"));
                Path orig = root.resolve("reference/original-1.12.2/src/main/resources/assets/harvestfestival/textures/items/" + name + ".png");
                Path port = root.resolve("src/main/resources/assets/harvestfestival/textures/item/" + name + ".png");
                assertTrue(Files.isRegularFile(port), "Missing texture: " + port);
                assertEquals(sha256(orig), sha256(port), "SHA256 mismatch for " + name + ".png");
            }
        }

        // No mayonnaise asset leaked into port
        assertNull(cl.getResource("assets/harvestfestival/items/mayonnaise.json"));
        assertNull(cl.getResource("assets/harvestfestival/textures/item/mayonnaise_small.png"));

        // Lang keys in both languages
        for (String lang : List.of("assets/harvestfestival/lang/en_us.json", "assets/harvestfestival/lang/pt_br.json")) {
            try (var in = cl.getResourceAsStream(lang)) {
                assertNotNull(in);
                JsonObject json = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
                for (String key : List.of(
                        "itemGroup.harvestfestival.farming",
                        "itemGroup.harvestfestival.animals",
                        "item.harvestfestival.egg",
                        "item.harvestfestival.milk",
                        "item.harvestfestival.wool",
                        "harvestfestival.sizeable.format",
                        "harvestfestival.sizeable.small",
                        "harvestfestival.sizeable.medium",
                        "harvestfestival.sizeable.large")) {
                    assertTrue(json.has(key), "Missing key " + key + " in " + lang);
                }
            }
        }
    }

    private static void assertTagContains(ClassLoader cl, String path, String value) throws Exception {
        try (var in = cl.getResourceAsStream(path)) {
            assertNotNull(in, "Missing tag file: " + path);
            JsonArray values = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8))
                    .getAsJsonObject().getAsJsonArray("values");
            boolean found = false;
            for (var el : values) {
                if (el.isJsonPrimitive() && value.equals(el.getAsString())) {
                    found = true;
                    break;
                }
            }
            assertTrue(found, "Tag " + path + " missing " + value);
        }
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
