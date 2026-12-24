package harvestfestival.gathering;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.SharedConstants;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.block.Blocks;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class GatheringFlowersAndRitualTest {
    private static final List<String> FLOWER_IDS = List.of(
            "goddess_flower",
            "moondrop_flower",
            "toy_flower",
            "pinkcat_flower",
            "blue_magic_flower",
            "red_magic_flower");

    private static final Map<String, Long> EXPECTED_PRICES = Map.of(
            "moondrop_flower", 60L,
            "toy_flower", 130L,
            "pinkcat_flower", 70L,
            "blue_magic_flower", 80L,
            "red_magic_flower", 200L);

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        for (var flower : GatheringContent.ALL_FLOWERS) {
            flower.get().asItem().builtInRegistryHolder()
                    .bindComponents(DataComponentMap.builder().set(DataComponents.MAX_STACK_SIZE, 64).build());
        }
    }

    @Test
    void flowersAndGoddessWaterHaveExpectedMetadataNonDrainabilityAssetsTagsPricesAndTranslations() throws Exception {
        assertEquals(6, GatheringContent.ALL_FLOWERS.size());
        assertEquals(FLOWER_IDS, GatheringContent.ALL_FLOWERS.stream()
                .map(b -> BuiltInRegistries.BLOCK.getKey(b.get()).getPath()).toList());

        // Goddess flower AQUA name, tooltip, and 50-tick initial lifespan
        Item goddessFlowerItem = GatheringContent.GODDESS_FLOWER.get().asItem();
        assertInstanceOf(GoddessFlowerItem.class, goddessFlowerItem);
        ItemStack stack = new ItemStack(goddessFlowerItem);
        assertEquals(TextColor.fromLegacyFormat(ChatFormatting.AQUA), stack.getHoverName().getStyle().getColor());
        var tooltipLines = new java.util.ArrayList<Component>();
        goddessFlowerItem.appendHoverText(
                stack, Item.TooltipContext.EMPTY, TooltipDisplay.DEFAULT, tooltipLines::add, TooltipFlag.NORMAL);
        assertTrue(tooltipLines.stream().anyMatch(c -> c.toString().contains(GoddessFlowerItem.TOOLTIP_KEY)));
        assertEquals(GoddessRitualRules.FLOWER_WATER_TICKS, goddessFlowerItem.getEntityLifespan(stack, null));

        // Goddess water is NOT drainable by buckets
        GoddessWaterBlock waterBlock = GatheringContent.GODDESS_WATER.get();
        assertTrue(waterBlock.pickupBlock(null, null, null, waterBlock.defaultBlockState()).isEmpty());
        assertTrue(waterBlock.getPickupSound().isEmpty());
        assertSame(Items.AIR, GatheringContent.GODDESS_WATER_STILL.get().getBucket());
        assertSame(Items.AIR, GatheringContent.GODDESS_WATER_FLOWING.get().getBucket());

        // Assets: sound, textures, mcmeta, blockstates, models, items, loot tables
        assertResourceExists("assets/harvestfestival/sounds.json");
        assertResourceExists("assets/harvestfestival/sounds/goddess.ogg");
        assertResourceExists("assets/harvestfestival/textures/block/goddess_still.png");
        assertResourceExists("assets/harvestfestival/textures/block/goddess_still.png.mcmeta");
        assertResourceExists("assets/harvestfestival/textures/block/goddess_flow.png");
        assertResourceExists("assets/harvestfestival/textures/block/goddess_flow.png.mcmeta");
        assertResourceExists("assets/harvestfestival/blockstates/goddess_water.json");
        assertResourceExists("assets/harvestfestival/models/block/goddess_water.json");

        JsonObject en = readJson("assets/harvestfestival/lang/en_us.json");
        JsonObject pt = readJson("assets/harvestfestival/lang/pt_br.json");
        assertTrue(en.has("harvestfestival.tooltip.flower"));
        assertTrue(pt.has("harvestfestival.tooltip.flower"));
        assertTrue(en.has("block.harvestfestival.goddess_water"));
        assertTrue(pt.has("block.harvestfestival.goddess_water"));
        assertTrue(en.has("fluid_type.harvestfestival.goddess_water"));
        assertTrue(pt.has("fluid_type.harvestfestival.goddess_water"));
        assertTrue(en.has("subtitles.harvestfestival.goddess_spawn"));
        assertTrue(pt.has("subtitles.harvestfestival.goddess_spawn"));

        for (String id : FLOWER_IDS) {
            assertResourceExists("assets/harvestfestival/textures/block/" + id + ".png");
            assertResourceExists("assets/harvestfestival/blockstates/" + id + ".json");
            assertResourceExists("assets/harvestfestival/models/block/" + id + ".json");
            assertResourceExists("assets/harvestfestival/models/item/" + id + ".json");
            assertResourceExists("assets/harvestfestival/items/" + id + ".json");
            JsonObject loot = readJson("data/harvestfestival/loot_table/blocks/" + id + ".json");
            String droppedItem = loot.getAsJsonArray("pools").get(0).getAsJsonObject()
                    .getAsJsonArray("entries").get(0).getAsJsonObject().get("name").getAsString();
            assertEquals("harvestfestival:" + id, droppedItem);
            assertTrue(en.has("block.harvestfestival." + id), "Missing en_us block." + id);
            assertTrue(pt.has("block.harvestfestival." + id), "Missing pt_br block." + id);
            assertTrue(en.has("item.harvestfestival." + id), "Missing en_us item." + id);
            assertTrue(pt.has("item.harvestfestival." + id), "Missing pt_br item." + id);
        }

        // Shipping prices: 5 wild flowers priced; goddess_flower omitted (0G)
        assertNull(getClass().getClassLoader()
                .getResource("data/harvestfestival/shipping_prices/items/harvestfestival/goddess_flower.json"));
        for (var entry : EXPECTED_PRICES.entrySet()) {
            JsonObject priceJson = readJson(
                    "data/harvestfestival/shipping_prices/items/harvestfestival/" + entry.getKey() + ".json");
            assertEquals(entry.getValue().longValue(), priceJson.get("price").getAsLong(), entry.getKey());
        }

        // Tags
        assertTagContains("data/harvestfestival/tags/block/flowers.json", FLOWER_IDS.stream().map(id -> "harvestfestival:" + id).toList());
        assertTagContains("data/harvestfestival/tags/item/flowers.json", FLOWER_IDS.stream().map(id -> "harvestfestival:" + id).toList());
        assertTagContains("data/minecraft/tags/block/flowers.json", List.of("#harvestfestival:flowers"));
        assertTagContains("data/minecraft/tags/item/flowers.json", List.of("#harvestfestival:flowers"));
        assertTagContains("data/minecraft/tags/fluid/water.json",
                List.of("harvestfestival:goddess_water", "harvestfestival:flowing_goddess_water"));
        assertTagContains("data/harvestfestival/tags/item/gifts/flower.json", List.of("#harvestfestival:flowers"));

        // Sound event registered
        assertEquals(Identifier.parse("harvestfestival:goddess_spawn"),
                BuiltInRegistries.SOUND_EVENT.getKey(GatheringContent.GODDESS_SPAWN_SOUND.get()));
    }

    @Test
    void vaseRitualRulesAndWaterExpireLogicMatchOriginalContract() {
        // Exact layout: water == 2 && flower == 2
        assertTrue(GoddessRitualRules.isValidRitualLayout(2, 2));
        assertFalse(GoddessRitualRules.isValidRitualLayout(1, 2));
        assertFalse(GoddessRitualRules.isValidRitualLayout(3, 2));
        assertFalse(GoddessRitualRules.isValidRitualLayout(2, 1));
        assertFalse(GoddessRitualRules.isValidRitualLayout(2, 3));

        // Cooldown, stick requirement, and filled pot requirement
        assertTrue(GoddessRitualRules.shouldCancelPotInteraction(true, true, 2, 2));
        assertFalse(GoddessRitualRules.shouldCancelPotInteraction(false, true, 2, 2));
        assertFalse(GoddessRitualRules.shouldCancelPotInteraction(true, false, 2, 2));
        assertFalse(GoddessRitualRules.shouldCancelPotInteraction(true, true, 1, 2));
        assertTrue(GoddessRitualRules.canTriggerRitual(true, true, 2, 2, 5000L, 4000L));
        assertFalse(GoddessRitualRules.canTriggerRitual(true, true, 2, 2, 4999L, 4000L));
        // Still cancels pot interaction during cooldown so client/server never pop out or duplicate the flower
        assertTrue(GoddessRitualRules.shouldCancelPotInteraction(true, true, 2, 2));
        assertFalse(GoddessRitualRules.canTriggerRitual(false, true, 2, 2, 5000L, 0L));
        assertFalse(GoddessRitualRules.canTriggerRitual(true, false, 2, 2, 5000L, 0L));

        assertFalse(GoddessRitualRules.isFilledFlowerPot(Blocks.FLOWER_POT.defaultBlockState()));
        assertFalse(GoddessRitualRules.isFilledFlowerPot(Blocks.STONE.defaultBlockState()));
        assertTrue(GoddessRitualRules.isPlantlike(GatheringContent.MOONDROP_FLOWER.get().defaultBlockState()));
        assertTrue(GoddessRitualRules.isPlantlike(Blocks.SUGAR_CANE.defaultBlockState()));
        assertTrue(GoddessRitualRules.isPlantlike(Blocks.CACTUS.defaultBlockState()));
        assertFalse(GoddessRitualRules.isPlantlike(Blocks.COBBLESTONE.defaultBlockState()));

        // Conversion chance is 1/9
        int hits = 0;
        RandomSource random = RandomSource.create(42L);
        for (int i = 0; i < 9000; i++) {
            if (GoddessRitualRules.shouldConvertPot(random)) {
                hits++;
            }
        }
        assertTrue(hits > 850 && hits < 1150, "Expected ~1000 conversions out of 9000, got " + hits);

        // Flower expiration in water vs dry ground (returned 24000-tick flowers never re-summon the Goddess)
        assertEquals(GoddessRitualRules.FlowerExpireOutcome.SUMMON_GODDESS,
                GoddessRitualRules.evaluateFlowerExpire(true, 50));
        assertEquals(GoddessRitualRules.FlowerExpireOutcome.EXPIRE,
                GoddessRitualRules.evaluateFlowerExpire(true, 24000));
        assertEquals(GoddessRitualRules.FlowerExpireOutcome.EXTEND_TO_NORMAL,
                GoddessRitualRules.evaluateFlowerExpire(false, 50));
        assertEquals(5950, GoddessRitualRules.extraLifeToNormal(50));
        assertEquals(GoddessRitualRules.FlowerExpireOutcome.EXPIRE,
                GoddessRitualRules.evaluateFlowerExpire(false, 6000));
        assertEquals(0, GoddessRitualRules.extraLifeToNormal(6000));
    }

    private static void assertTagContains(String path, List<String> expected) throws Exception {
        // Check all matching resources on classpath so mod overrides of data/minecraft/tags/* are found alongside vanilla
        List<String> actual = new java.util.ArrayList<>();
        var urls = GatheringFlowersAndRitualTest.class.getClassLoader().getResources(path);
        boolean foundAny = false;
        while (urls.hasMoreElements()) {
            foundAny = true;
            try (InputStream in = urls.nextElement().openStream()) {
                JsonObject tag = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
                JsonArray values = tag.getAsJsonArray("values");
                for (JsonElement elem : values) {
                    actual.add(elem.isJsonPrimitive() ? elem.getAsString() : elem.getAsJsonObject().get("id").getAsString());
                }
            }
        }
        assertTrue(foundAny, "Missing tag resource: " + path);
        for (String req : expected) {
            assertTrue(actual.contains(req), "Tag " + path + " missing " + req + " (found: " + actual + ")");
        }
    }

    private static void assertResourceExists(String path) throws Exception {
        try (InputStream in = GatheringFlowersAndRitualTest.class.getClassLoader().getResourceAsStream(path)) {
            assertNotNull(in, "Missing resource: " + path);
            assertTrue(in.readAllBytes().length > 0, "Empty resource: " + path);
        }
    }

    private static JsonObject readJson(String path) throws Exception {
        try (InputStream in = GatheringFlowersAndRitualTest.class.getClassLoader().getResourceAsStream(path)) {
            assertNotNull(in, "Missing JSON resource: " + path);
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }
}
