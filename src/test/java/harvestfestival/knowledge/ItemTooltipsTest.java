package harvestfestival.knowledge;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import harvestfestival.calendar.Season;
import harvestfestival.crops.CropDefinitions;
import harvestfestival.crops.CropTestSupport;
import harvestfestival.crops.CropTooltipFormatter;
import harvestfestival.crops.CropTooltipInfo;
import harvestfestival.crops.CropTooltipSync;
import harvestfestival.crops.OrchardSync;
import harvestfestival.shipping.ShippingPriceSync;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class ItemTooltipsTest {
    @TempDir Path directory;

    @Test
    void cropAndTreeSeedTooltipsReflectRealDatapackDefinitionsAndSyncRoundTrip() throws Exception {
        try (var fixture = new CropTestSupport(directory)) {
            var turnip = CropTooltipInfo.fromDefinition(
                    CropDefinitions.INSTANCE.get(Identifier.parse("harvestfestival:turnip")));
            assertEquals(List.of(Season.SPRING), turnip.seasons());
            assertEquals(4, turnip.growthDays());
            assertEquals(0, turnip.regrowDays());
            assertTrue(turnip.requiresWater());
            assertFalse(turnip.requiresSickle());

            var cucumber = CropTooltipInfo.fromDefinition(
                    CropDefinitions.INSTANCE.get(Identifier.parse("harvestfestival:cucumber")));
            assertEquals(9, cucumber.growthDays());
            assertEquals(3, cucumber.regrowDays());
            assertEquals(8, cucumber.maxHarvests());
            List<Component> cucumberLines = CropTooltipFormatter.formatCropSeed(cucumber);
            assertEquals("tooltip.harvestfestival.crop.season",
                    assertInstanceOf(TranslatableContents.class, cucumberLines.get(0).getContents()).getKey());
            assertEquals("tooltip.harvestfestival.crop.days",
                    assertInstanceOf(TranslatableContents.class, cucumberLines.get(1).getContents()).getKey());
            assertEquals("tooltip.harvestfestival.crop.regrow_limited",
                    assertInstanceOf(TranslatableContents.class, cucumberLines.get(2).getContents()).getKey());

            // Grass: requires sickle, no water, 3 seasons, maxHarvests=1 (must NOT display regrowth line)
            var grass = CropTooltipInfo.fromDefinition(
                    CropDefinitions.INSTANCE.get(Identifier.parse("harvestfestival:grass")));
            assertTrue(grass.requiresSickle());
            assertFalse(grass.requiresWater());
            assertEquals(0, grass.regrowDays());
            assertEquals(List.of(Season.SPRING, Season.SUMMER, Season.AUTUMN), grass.seasons());
            List<Component> grassLines = CropTooltipFormatter.formatCropSeed(grass);
            assertEquals("tooltip.harvestfestival.crop.requires_sickle",
                    assertInstanceOf(TranslatableContents.class, grassLines.get(0).getContents()).getKey());
            assertEquals("tooltip.harvestfestival.crop.no_water",
                    assertInstanceOf(TranslatableContents.class, grassLines.get(1).getContents()).getKey());
            assertEquals("tooltip.harvestfestival.crop.seasons",
                    assertInstanceOf(TranslatableContents.class, grassLines.get(2).getContents()).getKey());
            assertEquals("tooltip.harvestfestival.crop.days",
                    assertInstanceOf(TranslatableContents.class, grassLines.get(3).getContents()).getKey());
            assertEquals(4, grassLines.size());

            // CropTooltipSync snapshot codec round-trip
            var snapshot = CropTooltipSync.buildServerSnapshot();
            assertEquals(20, snapshot.crops().size());
            var json = CropTooltipSync.Snapshot.CODEC.encodeStart(JsonOps.INSTANCE, snapshot).getOrThrow();
            var decoded = CropTooltipSync.Snapshot.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
            assertEquals(snapshot, decoded);
        }

        List<Component> treeLines = CropTooltipFormatter.formatTreeSeed(new OrchardSync.Info(16, 22, 2, "summer"));
        assertEquals(4, treeLines.size());
        assertEquals("tooltip.harvestfestival.tree_water",
                assertInstanceOf(TranslatableContents.class, treeLines.get(0).getContents()).getKey());
        assertEquals(5, assertInstanceOf(TranslatableContents.class, treeLines.get(1).getContents()).getArgs()[0]);
        assertEquals(15, assertInstanceOf(TranslatableContents.class, treeLines.get(2).getContents()).getArgs()[0]);
    }

    @Test
    void shippingValueTooltipRespectsShipmentRevealAndSyncCodecAndLangKeys() throws Exception {
        assertEquals(Optional.empty(), ItemTooltipModel.formatShippingValue(0L, 0L));
        assertEquals(Optional.empty(), ItemTooltipModel.formatShippingValue(0L, 10L));

        Component hidden = ItemTooltipModel.formatShippingValue(150L, 0L).orElseThrow();
        assertEquals("tooltip.harvestfestival.shipping.value_hidden",
                assertInstanceOf(TranslatableContents.class, hidden.getContents()).getKey());

        Component revealed = ItemTooltipModel.formatShippingValue(1250L, 3L).orElseThrow();
        var contents = assertInstanceOf(TranslatableContents.class, revealed.getContents());
        assertEquals("tooltip.harvestfestival.shipping.value", contents.getKey());
        assertEquals("1,250", contents.getArgs()[0]);

        var priceSnapshot = new ShippingPriceSync.Snapshot(Map.of(
                Identifier.parse("harvestfestival:turnip"), 60L,
                Identifier.parse("minecraft:potato"), 80L));
        var encoded = ShippingPriceSync.Snapshot.CODEC.encodeStart(JsonOps.INSTANCE, priceSnapshot).getOrThrow();
        var decoded = ShippingPriceSync.Snapshot.CODEC.parse(JsonOps.INSTANCE, encoded).getOrThrow();
        assertEquals(priceSnapshot, decoded);

        ClassLoader cl = ItemTooltipsTest.class.getClassLoader();
        for (String langFile : List.of("assets/harvestfestival/lang/en_us.json", "assets/harvestfestival/lang/pt_br.json")) {
            try (var stream = cl.getResourceAsStream(langFile)) {
                assertNotNull(stream, "Missing lang file: " + langFile);
                JsonObject json = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
                for (String key : List.of(
                        "tooltip.harvestfestival.crop.requires_sickle",
                        "tooltip.harvestfestival.crop.no_water",
                        "tooltip.harvestfestival.crop.season",
                        "tooltip.harvestfestival.crop.seasons",
                        "tooltip.harvestfestival.crop.days",
                        "tooltip.harvestfestival.crop.regrow",
                        "tooltip.harvestfestival.crop.regrow_limited",
                        "tooltip.harvestfestival.shipping.value",
                        "tooltip.harvestfestival.shipping.value_hidden")) {
                    assertTrue(json.has(key), "Missing translation key " + key + " in " + langFile);
                }
            }
        }
    }
}
