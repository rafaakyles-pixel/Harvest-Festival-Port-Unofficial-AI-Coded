package harvestfestival.animals;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import harvestfestival.crops.CropTestSupport;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AnimalToolsAndTreatsTest {
    @Test
    void toolsDurabilityTreatsPregnancyAndDismountMatchOriginal() {
        CropTestSupport.bindItems();
        RandomSource random = RandomSource.create(42L);

        assertEquals(512, new ItemStack(AnimalContent.MILKER.get()).get(DataComponents.MAX_DAMAGE));
        assertEquals(512, new ItemStack(AnimalContent.BRUSH.get()).get(DataComponents.MAX_DAMAGE));

        // Treats: generic +20, matching +30, incorrect -50; once per day
        AnimalStats cow = AnimalStats.createDefault(AnimalSpecies.COW, null);
        var gen = cow.treat(null);
        assertTrue(gen.changed());
        assertEquals(20, gen.happinessDelta());
        assertEquals(1, gen.stats().genericTreats());
        assertFalse(gen.stats().treat(AnimalSpecies.COW).changed());

        var spec = cow.treat(AnimalSpecies.COW);
        assertEquals(30, spec.happinessDelta());
        assertEquals(1, spec.stats().typeTreats());

        var wrong = cow.treat(AnimalSpecies.SHEEP);
        assertEquals(-50, wrong.happinessDelta());
        assertEquals(0, wrong.stats().typeTreats());

        // Upgrade productsPerDay when enough generic (7) and cow (24) treats are consumed
        AnimalStats treatedCow = cow;
        for (int i = 0; i < 7; i++) {
            treatedCow = treatedCow.treat(null).stats().feed().stats().newDay(i + 1L, 30, random).stats();
        }
        for (int i = 0; i < 24; i++) {
            treatedCow = treatedCow.treat(AnimalSpecies.COW).stats().feed().stats().newDay(i + 8L, 30, random).stats();
        }
        assertEquals(2, treatedCow.productsPerDay());

        // Miracle Potion pregnancy: blocked on baby/chicken, succeeds on adult livestock, gives birth on day 7
        assertFalse(cow.impregnate(true).changed());
        assertFalse(AnimalStats.createDefault(AnimalSpecies.CHICKEN, null).impregnate(false).changed());
        AnimalStats pregnant = cow.impregnate(false).stats();
        assertTrue(pregnant.pregnant());
        assertFalse(pregnant.impregnate(false).changed());

        for (long d = 1; d <= 6; d++) {
            var outcome = pregnant.feed().stats().newDay(d, 30, random);
            assertFalse(outcome.gaveBirth(), "Should not give birth before day 7");
            pregnant = outcome.stats();
        }
        var birthOutcome = pregnant.feed().stats().newDay(7L, 30, random);
        assertTrue(birthOutcome.gaveBirth());
        assertFalse(birthOutcome.stats().pregnant());
        assertEquals(0, birthOutcome.stats().daysPregnant());

        // Litter size always in [1, 5]
        for (int i = 0; i < 100; i++) {
            int litter = AnimalStats.rollLitterSize(random);
            assertTrue(litter >= 1 && litter <= 5);
        }

        // Chicken dismount grants daily love once per day
        AnimalStats chicken = AnimalStats.createDefault(AnimalSpecies.CHICKEN, null);
        var dismount1 = chicken.dismount();
        assertTrue(dismount1.changed());
        assertEquals(100, dismount1.happinessDelta());
        assertTrue(dismount1.stats().thrown());
        assertTrue(dismount1.stats().beenLoved());
        assertFalse(dismount1.stats().dismount().changed());

        // Milking eligibility
        assertTrue(MilkerItem.canMilk(false, cow));
        assertFalse(MilkerItem.canMilk(true, cow));
        assertFalse(MilkerItem.canMilk(false, AnimalStats.createDefault(AnimalSpecies.SHEEP, null)));

        // Egg relationship quantization (multiples of 2500)
        assertEquals(0, NestBlockEntity.quantizeRelationship(2499));
        assertEquals(2500, NestBlockEntity.quantizeRelationship(2500));
        assertEquals(2500, NestBlockEntity.quantizeRelationship(4999));
        assertEquals(17500, NestBlockEntity.quantizeRelationship(18200));

        // CarriedPoultryPayload round-trip (pickup without dropPos + dismount with ground dropPos)
        io.netty.buffer.ByteBuf buf = io.netty.buffer.Unpooled.buffer();
        CarriedPoultryPayload pickup = new CarriedPoultryPayload(12, 345);
        CarriedPoultryPayload.STREAM_CODEC.encode(buf, pickup);
        assertEquals(pickup, CarriedPoultryPayload.STREAM_CODEC.decode(buf));
        buf.clear();

        CarriedPoultryPayload dismount = new CarriedPoultryPayload(
                12, -1, java.util.Optional.of(new net.minecraft.world.phys.Vec3(10.5D, 64.0D, -3.25D)));
        CarriedPoultryPayload.STREAM_CODEC.encode(buf, dismount);
        CarriedPoultryPayload decodedDismount = CarriedPoultryPayload.STREAM_CODEC.decode(buf);
        assertEquals(dismount, decodedDismount);
        assertTrue(decodedDismount.dropPos().isPresent());
        buf.release();

        CarriedPoultry.clearClient();
        CarriedPoultry.applyClientSync(12, 345, null);
        assertEquals(345, CarriedPoultry.getClientCarriedId(12));
        CarriedPoultry.applyClientSync(12, -1, null);
        assertNull(CarriedPoultry.getClientCarriedId(12));
        CarriedPoultry.clearClient();
    }

    @Test
    void assetsBlacklistPriceSoundAndLangMatchOriginalHashes() throws Exception {
        ClassLoader cl = AnimalToolsAndTreatsTest.class.getClassLoader();
        Path root = findProjectRoot();

        // Chicken feed shipping price = 1G
        try (var in = cl.getResourceAsStream("data/harvestfestival/shipping_prices/items/harvestfestival/chicken_feed.json")) {
            assertNotNull(in);
            JsonObject obj = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            assertEquals(1L, obj.get("price").getAsLong());
        }

        // Gift blacklist includes animal tools
        try (var in = cl.getResourceAsStream("data/harvestfestival/tags/item/gifts/blacklist.json")) {
            assertNotNull(in);
            JsonArray values = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8))
                    .getAsJsonObject().getAsJsonArray("values");
            List<String> list = new java.util.ArrayList<>();
            values.forEach(e -> list.add(e.getAsString()));
            assertTrue(list.containsAll(List.of(
                    "harvestfestival:milker",
                    "harvestfestival:brush",
                    "harvestfestival:medicine",
                    "harvestfestival:miracle_potion")));
        }

        // MIT textures SHA256
        List<String[]> pairs = List.of(
                new String[]{"textures/items/milker.png", "textures/item/milker.png"},
                new String[]{"textures/items/brush.png", "textures/item/brush.png"},
                new String[]{"textures/items/medicine.png", "textures/item/medicine.png"},
                new String[]{"textures/items/miracle_potion.png", "textures/item/miracle_potion.png"},
                new String[]{"textures/items/feed.png", "textures/item/chicken_feed.png"},
                new String[]{"textures/items/treats/generic.png", "textures/item/treat_generic.png"},
                new String[]{"textures/items/treats/cow.png", "textures/item/treat_cow.png"},
                new String[]{"textures/items/treats/sheep.png", "textures/item/treat_sheep.png"},
                new String[]{"textures/items/treats/chicken.png", "textures/item/treat_chicken.png"},
                new String[]{"sounds/brush1.ogg", "sounds/brush1.ogg"},
                new String[]{"sounds/brush2.ogg", "sounds/brush2.ogg"},
                new String[]{"sounds/brush3.ogg", "sounds/brush3.ogg"});
        for (String[] pair : pairs) {
            Path orig = root.resolve("reference/original-1.12.2/src/main/resources/assets/harvestfestival/" + pair[0]);
            Path port = root.resolve("src/main/resources/assets/harvestfestival/" + pair[1]);
            assertTrue(Files.isRegularFile(port), "Missing asset: " + port);
            assertEquals(sha256(orig), sha256(port), "SHA256 mismatch for " + pair[1]);
        }

        // No unused cat/dog/other treat textures
        for (String orphan : List.of("cat", "dog", "other")) {
            assertFalse(Files.exists(root.resolve("src/main/resources/assets/harvestfestival/textures/item/treat_" + orphan + ".png")));
        }

        // sounds.json has brush
        try (var in = cl.getResourceAsStream("assets/harvestfestival/sounds.json")) {
            assertNotNull(in);
            JsonObject sounds = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            assertTrue(sounds.has("brush"));
        }

        // Lang keys present in en_us and pt_br
        for (String lang : List.of("assets/harvestfestival/lang/en_us.json", "assets/harvestfestival/lang/pt_br.json")) {
            try (var in = cl.getResourceAsStream(lang)) {
                assertNotNull(in);
                JsonObject json = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
                for (String key : List.of(
                        "item.harvestfestival.milker",
                        "item.harvestfestival.brush",
                        "item.harvestfestival.medicine",
                        "item.harvestfestival.miracle_potion",
                        "item.harvestfestival.chicken_feed",
                        "harvestfestival.tool.chicken.feed.tooltip",
                        "item.harvestfestival.treat_generic",
                        "item.harvestfestival.treat_cow",
                        "item.harvestfestival.treat_sheep",
                        "item.harvestfestival.treat_chicken",
                        "subtitles.harvestfestival.brush")) {
                    assertTrue(json.has(key), "Missing key " + key + " in " + lang);
                }
            }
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
