package harvestfestival.core;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HfClientConfigTest {
    @Test
    void defaultsClampsAndFallbackSettingsWorkIndependently() {
        HfClientSettings def = HfClientSettings.DEFAULT;
        assertTrue(def.enableDateHud());
        assertTrue(def.enableGoldHud());
        assertTrue(def.clock24h());
        assertFalse(def.hideDateTexture());
        assertFalse(def.hideGoldTexture());
        assertTrue(def.showToolWireframe());
        assertTrue(def.showBuildingPreview());
        assertTrue(def.enableDialogueCamera());
        assertTrue(def.hideHudDuringDialogue());
        assertTrue(def.showSeedTooltips());
        assertTrue(def.showToolTooltips());
        assertTrue(def.showShippingValueTooltips());

        HfClientSettings clamped = new HfClientSettings(
                true, true, false,
                999, -999, true,
                50, -50, true,
                false, false, false, false, false, false, false);
        assertEquals(HfClientSettings.DATE_X_MAX, clamped.dateX());
        assertEquals(HfClientSettings.DATE_Y_MIN, clamped.dateY());
        assertEquals(HfClientSettings.GOLD_X_MAX, clamped.goldX());
        assertEquals(HfClientSettings.GOLD_Y_MIN, clamped.goldY());

        try {
            HfClientConfig.resetFallbackForTests();
            assertEquals(HfClientSettings.DEFAULT, HfClientConfig.current());
            HfClientConfig.apply(clamped);
            assertEquals(clamped, HfClientConfig.current());
            assertFalse(HfClientConfig.showToolWireframe());
            assertFalse(HfClientConfig.showBuildingPreview());
            assertFalse(HfClientConfig.enableDialogueCamera());
            assertFalse(HfClientConfig.hideHudDuringDialogue());
            assertFalse(HfClientConfig.showSeedTooltips());
            assertFalse(HfClientConfig.showToolTooltips());
            assertFalse(HfClientConfig.showShippingValueTooltips());
            assertNotNull(HfClientConfig.SPEC);
        } finally {
            HfClientConfig.resetFallbackForTests();
        }
    }

    @Test
    void configurationTranslationKeysExistInEnUsAndPtBr() throws Exception {
        ClassLoader cl = HfClientConfigTest.class.getClassLoader();
        List<String> keys = List.of(
                "harvestfestival.configuration.title",
                "harvestfestival.configuration.section.harvestfestival.client.toml",
                "harvestfestival.configuration.section.harvestfestival.client.toml.title",
                "harvestfestival.configuration.hud",
                "harvestfestival.configuration.hud.tooltip",
                "harvestfestival.configuration.hud.enableDateHud",
                "harvestfestival.configuration.hud.enableDateHud.tooltip",
                "harvestfestival.configuration.hud.enableGoldHud",
                "harvestfestival.configuration.hud.enableGoldHud.tooltip",
                "harvestfestival.configuration.hud.clock24h",
                "harvestfestival.configuration.hud.clock24h.tooltip",
                "harvestfestival.configuration.hud.hideDateTexture",
                "harvestfestival.configuration.hud.hideDateTexture.tooltip",
                "harvestfestival.configuration.hud.dateX",
                "harvestfestival.configuration.hud.dateX.tooltip",
                "harvestfestival.configuration.hud.dateY",
                "harvestfestival.configuration.hud.dateY.tooltip",
                "harvestfestival.configuration.hud.hideGoldTexture",
                "harvestfestival.configuration.hud.hideGoldTexture.tooltip",
                "harvestfestival.configuration.hud.goldX",
                "harvestfestival.configuration.hud.goldX.tooltip",
                "harvestfestival.configuration.hud.goldY",
                "harvestfestival.configuration.hud.goldY.tooltip",
                "harvestfestival.configuration.tools",
                "harvestfestival.configuration.tools.tooltip",
                "harvestfestival.configuration.tools.showToolWireframe",
                "harvestfestival.configuration.tools.showToolWireframe.tooltip",
                "harvestfestival.configuration.buildings",
                "harvestfestival.configuration.buildings.tooltip",
                "harvestfestival.configuration.buildings.showBuildingPreview",
                "harvestfestival.configuration.buildings.showBuildingPreview.tooltip",
                "harvestfestival.configuration.dialogue",
                "harvestfestival.configuration.dialogue.tooltip",
                "harvestfestival.configuration.dialogue.enableDialogueCamera",
                "harvestfestival.configuration.dialogue.enableDialogueCamera.tooltip",
                "harvestfestival.configuration.dialogue.hideHudDuringDialogue",
                "harvestfestival.configuration.dialogue.hideHudDuringDialogue.tooltip",
                "harvestfestival.configuration.tooltips",
                "harvestfestival.configuration.tooltips.tooltip",
                "harvestfestival.configuration.tooltips.showSeedTooltips",
                "harvestfestival.configuration.tooltips.showSeedTooltips.tooltip",
                "harvestfestival.configuration.tooltips.showToolTooltips",
                "harvestfestival.configuration.tooltips.showToolTooltips.tooltip",
                "harvestfestival.configuration.tooltips.showShippingValueTooltips",
                "harvestfestival.configuration.tooltips.showShippingValueTooltips.tooltip"
        );
        for (String langFile : List.of("assets/harvestfestival/lang/en_us.json", "assets/harvestfestival/lang/pt_br.json")) {
            try (var stream = cl.getResourceAsStream(langFile)) {
                assertNotNull(stream, "Missing lang file: " + langFile);
                JsonObject json = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
                for (String key : keys) {
                    assertTrue(json.has(key), "Missing translation key " + key + " in " + langFile);
                }
            }
        }
    }
}
