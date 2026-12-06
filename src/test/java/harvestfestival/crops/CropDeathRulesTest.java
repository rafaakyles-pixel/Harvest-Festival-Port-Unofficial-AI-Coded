package harvestfestival.crops;

import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class CropDeathRulesTest {
    @TempDir Path directory;
    @Test void rejectsMissingNegativeFractionalWrongTypesZeroAndOverflow() {
        for (String value : new String[]{"null", "true", "\"25\"", "[]", "{}", "-1", "0.5", "2147483648"})
            assertThrows(IllegalArgumentException.class, () -> CropDeathRules.parse(JsonParser.parseString(
                    "{\"withered\":" + value + ",\"wood\":30,\"rock\":9,\"weed\":36}").getAsJsonObject()));
        assertThrows(IllegalArgumentException.class, () -> CropDeathRules.parse(JsonParser.parseString("{}").getAsJsonObject()));
        assertThrows(IllegalArgumentException.class, () -> new CropDeathRules.Weights(0,0,0,0));
        assertThrows(IllegalArgumentException.class, () -> new CropDeathRules.Weights(Integer.MAX_VALUE,1,0,0));
    }
    @Test void reloadPublishesValidatedWeightsAndDoesNotChangeDeadCrops() throws Exception {
        try (var resources = new CropTestSupport(directory)) {
            var file = directory.resolve("data/harvestfestival/crop_settings/death.json");
            Files.createDirectories(file.getParent());
            try (var input = getClass().getResourceAsStream("/data/harvestfestival/crop_settings/death.json")) { Files.copy(input, file); }
            var rules = CropDeathRules.INSTANCE;
            assertEquals(CropDeathRules.DEFAULT, rules.prepare(resources.manager, null));
            var dead = new CropState(CropTestSupport.turnip().id(), 2, 3, true, 0);
            for (int selected = 0; selected < 4; selected++) {
                int[] weights = new int[4]; weights[selected] = 1;
                Files.writeString(file, "{\"withered\":"+weights[0]+",\"wood\":"+weights[1]+",\"rock\":"+weights[2]+",\"weed\":"+weights[3]+"}");
                rules.apply(rules.prepare(resources.manager, null), resources.manager, null);
                assertEquals(CropDeath.Result.values()[selected], CropDeath.roll(bound -> { assertEquals(1,bound); return 0; }));
                assertFalse(CropDeath.eligible(dead, dead, CropTestSupport.turnip()));
            }
            var previous = rules.weights();
            Files.writeString(file, "{}");
            assertThrows(IllegalArgumentException.class, () -> rules.prepare(resources.manager, null));
            assertEquals(previous, rules.weights());
            Files.delete(file);
            assertThrows(IllegalArgumentException.class, () -> rules.prepare(resources.manager, null));
        } finally { CropDeathRules.INSTANCE.reset(); }
    }
    @Test void everyWitheredStateUsesUnscaledUntintedVanillaBushModel() throws Exception {
        for (String block : new String[]{"crop", "crop_top"}) {
            try (var reader = new java.io.InputStreamReader(getClass().getResourceAsStream(
                    "/assets/harvestfestival/blockstates/"+block+".json"))) {
                var variants = JsonParser.parseReader(reader).getAsJsonObject().getAsJsonObject("variants");
                assertEquals("harvestfestival:block/crop_withered", variants.getAsJsonObject("withered=true").get("model").getAsString());
                assertTrue(variants.keySet().stream().allMatch(key -> key.equals("withered=true") || key.endsWith("withered=false")));
            }
        }
        try (var reader = new java.io.InputStreamReader(getClass().getResourceAsStream("/assets/harvestfestival/models/block/crop_withered.json"))) {
            var model = JsonParser.parseReader(reader).getAsJsonObject();
            assertEquals("minecraft:block/dead_bush", model.get("parent").getAsString());
            assertEquals(2, model.size());
            assertEquals("minecraft:cutout", model.get("render_type").getAsString());
        }
    }
}
