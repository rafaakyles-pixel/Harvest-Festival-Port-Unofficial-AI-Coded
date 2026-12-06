package harvestfestival.npcs;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class GiftRegistryTest {
    private static final List<String> ALL_NPC_IDS = List.of(
            "goddess", "yulif", "jade", "jamie",
            "ashlee", "jim", "jenni", "candice", "daniel",
            "brandon", "liara", "katlin", "jacob", "thomas",
            "cloe", "abi", "girafi", "tiberius", "fenn"
    );

    private static final Gson GSON = new Gson();

    private record FakeSubject(
            Identifier itemId,
            Set<TagKey<Item>> tags,
            boolean isDamageable,
            boolean placesBlockEntity,
            Set<Identifier> effects
    ) implements GiftSubject {
        @Override
        public boolean is(TagKey<Item> tag) {
            return tags.contains(tag);
        }

        @Override
        public boolean hasEffect(Identifier effectId) {
            return effects.contains(effectId);
        }

        static FakeSubject of(String id, GiftCategory... categories) {
            Set<TagKey<Item>> set = new HashSet<>();
            for (GiftCategory c : categories) {
                set.add(c.tag());
            }
            return new FakeSubject(Identifier.parse(id), Set.copyOf(set), false, false, Set.of());
        }

        FakeSubject withTag(TagKey<Item> tag) {
            Set<TagKey<Item>> next = new HashSet<>(tags);
            next.add(tag);
            return new FakeSubject(itemId, Set.copyOf(next), isDamageable, placesBlockEntity, effects);
        }

        FakeSubject withTag(String tagId) {
            return withTag(TagKey.create(net.minecraft.core.registries.Registries.ITEM, Identifier.parse(tagId)));
        }

        FakeSubject damageable() {
            return new FakeSubject(itemId, tags, true, placesBlockEntity, effects);
        }

        FakeSubject blockEntity() {
            return new FakeSubject(itemId, tags, isDamageable, true, effects);
        }

        FakeSubject withEffect(String effectId) {
            Set<Identifier> next = new HashSet<>(effects);
            next.add(Identifier.parse(effectId));
            return new FakeSubject(itemId, tags, isDamageable, placesBlockEntity, Set.copyOf(next));
        }
    }

    private static byte[] readClasspathResource(String path) throws Exception {
        try (InputStream stream = GiftRegistryTest.class.getResourceAsStream(path)) {
            assertNotNull(stream, "Missing classpath resource: " + path);
            return stream.readAllBytes();
        }
    }

    private static GiftRegistry.Loaded loadAllClasspathPreferences(List<String> warnings) throws Exception {
        Map<Identifier, Resource> entries = new LinkedHashMap<>();
        byte[] defBytes = readClasspathResource("/data/harvestfestival/gift_preferences/default.json");
        entries.put(
                Identifier.parse("harvestfestival:gift_preferences/default.json"),
                new Resource(null, () -> new ByteArrayInputStream(defBytes)));
        for (String name : ALL_NPC_IDS) {
            byte[] bytes = readClasspathResource("/data/harvestfestival/gift_preferences/harvestfestival/" + name + ".json");
            entries.put(
                    Identifier.parse("harvestfestival:gift_preferences/harvestfestival/" + name + ".json"),
                    new Resource(null, () -> new ByteArrayInputStream(bytes)));
        }
        return GiftRegistry.read(entries, warnings::add);
    }

    @Test
    void giftQualityPointsMatchOriginal() {
        assertEquals(1000, GiftQuality.AWESOME.points());
        assertEquals(500, GiftQuality.GOOD.points());
        assertEquals(200, GiftQuality.DECENT.points());
        assertEquals(-200, GiftQuality.DISLIKE.points());
        assertEquals(-400, GiftQuality.BAD.points());
        assertEquals(-800, GiftQuality.TERRIBLE.points());
    }

    @Test
    void blacklistFollowsOriginalBlockEntityCategoryAndDamageableRules() {
        assertTrue(GiftRegistry.isBlacklisted(
                FakeSubject.of("minecraft:chest", GiftCategory.BUILDING).blockEntity()));
        assertTrue(GiftRegistry.isBlacklisted(
                FakeSubject.of("minecraft:iron_pickaxe").damageable()));
        assertFalse(GiftRegistry.isBlacklisted(
                FakeSubject.of("minecraft:carrot_on_a_stick", GiftCategory.JUNK).damageable()));
        assertTrue(GiftRegistry.isBlacklisted(
                FakeSubject.of("harvestfestival:turnip_seeds").withTag(GiftRegistry.BLACKLIST_TAG)));
        assertFalse(GiftRegistry.isBlacklisted(
                FakeSubject.of("minecraft:pumpkin", GiftCategory.VEGETABLE).withTag(GiftRegistry.BLACKLIST_TAG)));
        assertFalse(GiftRegistry.isBlacklisted(
                FakeSubject.of("minecraft:apple", GiftCategory.FRUIT)));
        assertFalse(GiftRegistry.isBlacklisted(
                FakeSubject.of("minecraft:custom_item")));
    }

    @Test
    void resolutionRespectsItemRuleNpcCategoryDefaultCategoryAndFallbackPrecedence() {
        var defaults = new GiftPreferences(
                Map.of(GiftCategory.VEGETABLE, GiftQuality.DECENT, GiftCategory.MINERAL, GiftQuality.BAD),
                List.of(new GiftPreferences.ItemRule(
                        new GiftPreferences.ItemMatcher(Optional.empty(), Optional.of(Identifier.parse("minecraft:diamond"))),
                        GiftQuality.AWESOME,
                        Optional.empty()))
        );
        var npc = new GiftPreferences(
                Map.of(GiftCategory.VEGETABLE, GiftQuality.DISLIKE, GiftCategory.GEM, GiftQuality.BAD),
                List.of(new GiftPreferences.ItemRule(
                        new GiftPreferences.ItemMatcher(Optional.empty(), Optional.of(Identifier.parse("minecraft:carrot"))),
                        GiftQuality.GOOD,
                        Optional.empty()))
        );

        // NPC item rule beats NPC category
        assertEquals(GiftQuality.GOOD, GiftRegistry.resolve(defaults, npc, FakeSubject.of("minecraft:carrot", GiftCategory.VEGETABLE)));
        // Default item rule beats NPC category
        assertEquals(GiftQuality.AWESOME, GiftRegistry.resolve(defaults, npc, FakeSubject.of("minecraft:diamond", GiftCategory.GEM)));
        // NPC category beats default category
        assertEquals(GiftQuality.DISLIKE, GiftRegistry.resolve(defaults, npc, FakeSubject.of("harvestfestival:turnip", GiftCategory.VEGETABLE)));
        // Default category when NPC does not override
        assertEquals(GiftQuality.BAD, GiftRegistry.resolve(defaults, npc, FakeSubject.of("minecraft:coal", GiftCategory.MINERAL)));
        // Uncategorized falls back to DECENT
        assertEquals(GiftQuality.DECENT, GiftRegistry.resolve(defaults, npc, FakeSubject.of("minecraft:untagged")));
    }

    @Test
    void loadsDefaultAndAllNineteenNpcPreferencesWithSampleQualities() throws Exception {
        var warnings = new ArrayList<String>();
        GiftRegistry.Loaded loaded = loadAllClasspathPreferences(warnings);
        assertTrue(warnings.isEmpty(), () -> "Unexpected warnings: " + warnings);
        assertEquals(19, loaded.byNpc().size());
        for (String name : ALL_NPC_IDS) {
            assertTrue(loaded.byNpc().containsKey(Identifier.fromNamespaceAndPath("harvestfestival", name)),
                    "Missing gift preferences for " + name);
        }

        GiftPreferences defaults = loaded.defaults();
        assertEquals(21, defaults.categories().size());

        GiftPreferences abi = loaded.byNpc().get(Identifier.parse("harvestfestival:abi"));
        assertEquals(GiftQuality.AWESOME, GiftRegistry.resolve(defaults, abi, FakeSubject.of("minecraft:sugar", GiftCategory.JUNK)));
        assertEquals(GiftQuality.DISLIKE, GiftRegistry.resolve(defaults, abi, FakeSubject.of("harvestfestival:turnip", GiftCategory.VEGETABLE)));

        GiftPreferences ashlee = loaded.byNpc().get(Identifier.parse("harvestfestival:ashlee"));
        assertEquals(GiftQuality.TERRIBLE, GiftRegistry.resolve(defaults, ashlee, FakeSubject.of("minecraft:beef", GiftCategory.MEAT)));
        assertEquals(GiftQuality.BAD, GiftRegistry.resolve(defaults, ashlee, FakeSubject.of("minecraft:cooked_beef", GiftCategory.MEAT)));

        GiftPreferences tiberius = loaded.byNpc().get(Identifier.parse("harvestfestival:tiberius"));
        GiftSubject regenPotion = FakeSubject.of("minecraft:potion", GiftCategory.MAGIC)
                .withTag("harvestfestival:gifts/potions")
                .withEffect("minecraft:regeneration");
        GiftSubject plainPotion = FakeSubject.of("minecraft:splash_potion", GiftCategory.MAGIC)
                .withTag("harvestfestival:gifts/potions")
                .withEffect("minecraft:swiftness");
        assertEquals(GiftQuality.AWESOME, GiftRegistry.resolve(defaults, tiberius, regenPotion));
        assertEquals(GiftQuality.GOOD, GiftRegistry.resolve(defaults, tiberius, plainPotion));

        GiftPreferences yulif = loaded.byNpc().get(Identifier.parse("harvestfestival:yulif"));
        assertEquals(GiftQuality.BAD, GiftRegistry.resolve(defaults, yulif, FakeSubject.of("harvestfestival:turnip", GiftCategory.VEGETABLE)));

        GiftPreferences katlin = loaded.byNpc().get(Identifier.parse("harvestfestival:katlin"));
        assertEquals(GiftQuality.TERRIBLE, GiftRegistry.resolve(defaults, katlin, FakeSubject.of("minecraft:coal", GiftCategory.MINERAL)));
    }

    @Test
    void warnsOnInvalidPathsJsonAndMissingDefault() {
        var warnings = new ArrayList<String>();
        Map<Identifier, Resource> resources = new LinkedHashMap<>();
        resources.put(
                Identifier.parse("harvestfestival:gift_preferences/stray.json"),
                new Resource(null, () -> new ByteArrayInputStream("{}".getBytes(StandardCharsets.UTF_8))));
        resources.put(
                Identifier.parse("harvestfestival:gift_preferences/harvestfestival/broken.json"),
                new Resource(null, () -> new ByteArrayInputStream("{not valid".getBytes(StandardCharsets.UTF_8))));

        GiftRegistry.Loaded loaded = GiftRegistry.read(resources, warnings::add);
        assertEquals(GiftPreferences.EMPTY, loaded.defaults());
        assertTrue(loaded.byNpc().isEmpty());
        assertEquals(3, warnings.size(), () -> "Expected 3 warnings, got: " + warnings);
    }

    @Test
    void giftTagsExistWithoutDuplicateLiteralItemsAndKeepOptionalConventionTags() throws Exception {
        assertNotNull(GiftRegistryTest.class.getResource("/data/harvestfestival/tags/item/gifts/blacklist.json"));
        assertNotNull(GiftRegistryTest.class.getResource("/data/harvestfestival/tags/item/gifts/potions.json"));

        Map<String, GiftCategory> seenLiteralItems = new HashMap<>();
        for (GiftCategory category : GiftCategory.values()) {
            String path = "/data/harvestfestival/tags/item/gifts/" + category.getSerializedName() + ".json";
            JsonObject tagJson = GSON.fromJson(
                    new String(readClasspathResource(path), StandardCharsets.UTF_8),
                    JsonObject.class);
            assertTrue(tagJson.has("values") && tagJson.get("values").isJsonArray(), "Invalid tag file: " + path);
            Set<String> expanded = new HashSet<>();
            expandTagValues(tagJson, expanded, new HashSet<>());
            for (String itemId : expanded) {
                GiftCategory previous = seenLiteralItems.putIfAbsent(itemId, category);
                assertNull(previous, () -> "Item " + itemId + " duplicated in " + previous + " and " + category);
            }
            if (category == GiftCategory.ART) {
                assertFalse(expanded.contains("minecraft:ink_sac"));
                assertFalse(expanded.contains("minecraft:lapis_lazuli"));
                assertFalse(expanded.contains("minecraft:bone_meal"));
            }
        }
        assertEquals(GiftCategory.KNOWLEDGE, seenLiteralItems.get("minecraft:ink_sac"));
        assertEquals(GiftCategory.GEM, seenLiteralItems.get("minecraft:lapis_lazuli"));
        assertEquals(GiftCategory.MONSTER, seenLiteralItems.get("minecraft:bone_meal"));
    }

    private static void expandTagValues(JsonObject tagJson, Set<String> outItems, Set<String> visitedTags) throws Exception {
        for (JsonElement element : tagJson.getAsJsonArray("values")) {
            if (element.isJsonObject()) {
                JsonObject obj = element.getAsJsonObject();
                String id = obj.get("id").getAsString();
                if (id.startsWith("#c:")) {
                    String localPath = "/data/c/tags/item/" + id.substring(3) + ".json";
                    if (GiftRegistryTest.class.getResource(localPath) == null) {
                        assertTrue(obj.has("required") && !obj.get("required").getAsBoolean(),
                                "Non-local #c: tag must have required:false -> " + id);
                        continue;
                    }
                }
                expandSingleEntry(id, outItems, visitedTags);
            } else {
                String raw = element.getAsString();
                if (raw.startsWith("#c:")) {
                    String localPath = "/data/c/tags/item/" + raw.substring(3) + ".json";
                    assertNotNull(GiftRegistryTest.class.getResource(localPath),
                            "Bare #c: tag without local file must be {id, required:false}: " + raw);
                }
                expandSingleEntry(raw, outItems, visitedTags);
            }
        }
    }

    private static void expandSingleEntry(String raw, Set<String> outItems, Set<String> visitedTags) throws Exception {
        if (raw.startsWith("#harvestfestival:") || raw.startsWith("#c:")) {
            if (!visitedTags.add(raw)) {
                return;
            }
            int colon = raw.indexOf(':');
            String ns = raw.substring(1, colon);
            String path = raw.substring(colon + 1);
            String resourcePath = "/data/" + ns + "/tags/item/" + path + ".json";
            try (InputStream stream = GiftRegistryTest.class.getResourceAsStream(resourcePath)) {
                if (stream == null) {
                    return;
                }
                JsonObject nested = GSON.fromJson(new String(stream.readAllBytes(), StandardCharsets.UTF_8), JsonObject.class);
                expandTagValues(nested, outItems, visitedTags);
            }
        } else if (!raw.startsWith("#")) {
            outItems.add(raw);
        }
    }
}
