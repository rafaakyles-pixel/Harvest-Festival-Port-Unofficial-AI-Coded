package harvestfestival;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import harvestfestival.animals.AnimalContent;
import harvestfestival.animals.SizeableProductItem;
import harvestfestival.calendar.BirthdayDate;
import harvestfestival.calendar.CalendarDate;
import harvestfestival.calendar.Season;
import harvestfestival.core.EventTrigger;
import harvestfestival.core.SizeableContract;
import harvestfestival.core.SizeableSize;
import harvestfestival.crops.CropTestSupport;
import harvestfestival.economy.PlayerGold;
import harvestfestival.mining.MiningContent;
import harvestfestival.mining.MiningDimension;
import harvestfestival.player.PlayerBirthday;
import harvestfestival.player.PlayerRelationships;
import harvestfestival.quests.QuestActions;
import harvestfestival.quests.QuestDefinition;
import harvestfestival.shipping.PlayerShipping;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.triggers.Criterion;
import net.minecraft.advancements.DisplayInfo;
import net.minecraft.advancements.predicates.ContextAwarePredicate;
import net.minecraft.advancements.predicates.ItemPredicate;
import net.minecraft.advancements.triggers.ChangeDimensionTrigger;
import net.minecraft.advancements.triggers.InventoryChangeTrigger;
import net.minecraft.advancements.triggers.KilledTrigger;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.attachment.AttachmentHolder;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AdvancementsTest {
    private static final Set<String> EXPECTED_IDS = Set.of(
            "root", "summon", "harvest", "onion", "spinach",
            "cucumber", "tomato", "eggplant", "strawberry", "corn", "green_pepper",
            "cabbage", "pineapple", "sweet_potato",
            "first_shipping", "millionaire", "first_christmas", "birthday", "friend",
            "egger", "egger_large", "milker", "milker_large",
            "the_mine", "junk", "copper", "silver", "gold", "mystril",
            "kill_chick", "kill_chicken", "kill_sheep", "kill_cow"
    );

    private static final List<String> EXPECTED_LANG_BASES = List.of(
            "root", "summon", "harvest", "onion", "spinach",
            "cucumber", "tomato", "eggplant", "strawberries", "corn", "greenPepper",
            "cabbage", "pineapple", "sweetPotatoes",
            "firstShipping", "millionaire", "firstChristmas", "birthday", "friend",
            "egger", "eggerLarge", "milker", "milkerLarge",
            "theMine", "junk", "copper", "silver", "gold", "mystril",
            "killChick", "killChicken", "killSheep", "killCow"
    );

    private static final Map<String, EntityType<?>> KILL_ENTITY_TYPES = Map.of(
            "kill_chick", MiningContent.DARK_CHICK.get(),
            "kill_chicken", MiningContent.DARK_CHICKEN.get(),
            "kill_sheep", MiningContent.DARK_SHEEP.get(),
            "kill_cow", MiningContent.DARK_COW.get()
    );

    private static final Pattern FORBIDDEN_LEGACY_NAMES = Pattern.compile(
            "\\b(Déborah|James|Jéssica|Alice|Dionísio|Íris|Eduardo|Edu|Anastácia|Tibério|Bernardo|Jonas|Lara|Jacob)\\b");

    @Test
    void allThirtyThreeAdvancementsDecodeWithValidTreeIconsPredicatesAndNoLegacyFields() throws Exception {
        CropTestSupport.bindItems();
        Path projectRoot = findProjectRoot();
        Path tasksDir = projectRoot.resolve("src/main/resources/data/harvestfestival/advancement/tasks");
        assertTrue(Files.isDirectory(tasksDir), "Missing advancement directory: " + tasksDir);
        assertFalse(Files.exists(projectRoot.resolve("src/main/resources/data/harvestfestival/advancements")),
                "Legacy plural advancements/ directory must not exist");

        var foundIds = new TreeSet<String>();
        try (var stream = Files.list(tasksDir)) {
            for (Path file : stream.filter(p -> p.toString().endsWith(".json")).sorted().toList()) {
                String name = file.getFileName().toString();
                foundIds.add(name.substring(0, name.length() - ".json".length()));
            }
        }
        assertFalse(foundIds.contains("cooking"), "cooking advancement must remain deferred to Phase 4");
        assertFalse(foundIds.contains("recipes"), "recipes advancement must remain deferred to Phase 4");
        assertEquals(new TreeSet<>(EXPECTED_IDS), foundIds, "Expected exact 33 core advancement files");

        var ops = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY)
                .createSerializationContext(JsonOps.INSTANCE);
        var gson = new Gson();
        Map<Identifier, Advancement> decoded = new LinkedHashMap<>();

        for (String id : foundIds) {
            Path file = tasksDir.resolve(id + ".json");
            JsonObject json = gson.fromJson(Files.readString(file, StandardCharsets.UTF_8), JsonObject.class);
            assertNoLegacyDataOrItemFields(id, json);

            Advancement adv = Advancement.CODEC.parse(ops, json)
                    .getOrThrow(err -> new AssertionError("Failed to decode advancement " + id + ": " + err));
            decoded.put(Identifier.fromNamespaceAndPath("harvestfestival", "tasks/" + id), adv);

            DisplayInfo display = adv.display().orElseThrow(() -> new AssertionError("Missing display on " + id));
            Item iconItem = display.getIcon().item().value();
            assertNotEquals(Items.AIR, iconItem, "Icon item must be registered and non-air for " + id);
        }

        // Validate tree: exactly one root, zero orphans, zero cycles
        Identifier rootId = Identifier.fromNamespaceAndPath("harvestfestival", "tasks/root");
        Map<Identifier, Optional<Identifier>> parents = new HashMap<>();
        for (var entry : decoded.entrySet()) {
            Identifier key = entry.getKey();
            Optional<Identifier> parent = entry.getValue().parent();
            if (key.equals(rootId)) {
                assertTrue(parent.isEmpty(), "Root advancement must not have a parent");
            } else {
                assertTrue(parent.isPresent(), "Non-root advancement must have a parent: " + key);
                assertTrue(decoded.containsKey(parent.get()),
                        "Orphan advancement " + key + " references missing parent " + parent.get());
            }
            parents.put(key, parent);
        }
        for (Identifier key : decoded.keySet()) {
            Set<Identifier> visited = new HashSet<>();
            Identifier cursor = key;
            while (cursor != null) {
                assertTrue(visited.add(cursor), "Cycle detected in advancement tree at " + cursor);
                cursor = parents.get(cursor).orElse(null);
            }
        }

        // Validate root background & flags
        DisplayInfo rootDisplay = decoded.get(rootId).display().orElseThrow();
        var bg = rootDisplay.getBackground().orElseThrow();
        assertEquals(Identifier.parse("harvestfestival:block/mine/mine_wall"), bg.id());
        try (InputStream tex = AdvancementsTest.class.getResourceAsStream(
                "/assets/" + bg.texturePath().getNamespace() + "/" + bg.texturePath().getPath())) {
            assertNotNull(tex, "Root background texture missing on classpath: " + bg.texturePath());
        }
        assertFalse(rootDisplay.shouldShowToast());
        assertFalse(rootDisplay.shouldAnnounceChat());

        // Validate sizeable icons and criteria predicates
        assertIconSize(decoded, "egger", SizeableSize.SMALL);
        assertIconSize(decoded, "milker", SizeableSize.SMALL);
        assertIconSize(decoded, "egger_large", SizeableSize.LARGE);
        assertIconSize(decoded, "milker_large", SizeableSize.LARGE);

        assertSizePredicate(decoded, "egger", AnimalContent.EGG.get(), true, true, true);
        assertSizePredicate(decoded, "milker", AnimalContent.MILK.get(), true, true, true);
        assertSizePredicate(decoded, "egger_large", AnimalContent.EGG.get(), false, false, true);
        assertSizePredicate(decoded, "milker_large", AnimalContent.MILK.get(), false, false, true);

        // Validate the_mine dimension trigger
        Criterion<?> mineCriterion = decoded.get(Identifier.parse("harvestfestival:tasks/the_mine"))
                .criteria().get("entered_dim");
        assertNotNull(mineCriterion);
        assertInstanceOf(ChangeDimensionTrigger.TriggerInstance.class, mineCriterion.triggerInstance());
        assertEquals(Optional.of(MiningDimension.DIMENSION),
                ((ChangeDimensionTrigger.TriggerInstance) mineCriterion.triggerInstance()).to());

        // Validate dark mob kill triggers
        for (var entry : KILL_ENTITY_TYPES.entrySet()) {
            Criterion<?> killCriterion = decoded.get(Identifier.parse("harvestfestival:tasks/" + entry.getKey()))
                    .criteria().get("kill");
            assertNotNull(killCriterion, "Missing kill criterion on " + entry.getKey());
            var killInst = assertInstanceOf(KilledTrigger.TriggerInstance.class, killCriterion.triggerInstance());
            assertTrue(killInst.entity().isPresent(), "Missing entity predicate on " + entry.getKey());
            JsonElement encodedEntity = ContextAwarePredicate.CODEC
                    .encodeStart(ops, killInst.entity().get())
                    .getOrThrow();
            JsonObject condObj = encodedEntity.getAsJsonArray().get(0).getAsJsonObject();
            assertEquals("minecraft:entity_properties", condObj.get("condition").getAsString());
            JsonObject predObj = condObj.getAsJsonObject("predicate");
            assertTrue(predObj.has("minecraft:entity_type"),
                    "Missing minecraft:entity_type predicate on " + entry.getKey());
            Identifier expectedTypeId = BuiltInRegistries.ENTITY_TYPE.getKey(entry.getValue());
            assertEquals(expectedTypeId.toString(), predObj.get("minecraft:entity_type").getAsString(),
                    "Entity predicate mismatch on " + entry.getKey());
        }
    }

    @Test
    void eventTriggerCodecRoundTripsValidatesAndMatches() {
        assertSame(EventTrigger.TRIGGER.get(), BuiltInRegistries.TRIGGER_TYPES.getValue(EventTrigger.ID));

        var original = new EventTrigger.TriggerInstance(Optional.empty(), EventTrigger.FIRST_SHIPPING);
        JsonElement encoded = EventTrigger.TriggerInstance.CODEC.encodeStart(JsonOps.INSTANCE, original)
                .getOrThrow();
        assertEquals("first_shipping", encoded.getAsJsonObject().get("name").getAsString());

        EventTrigger.TriggerInstance roundTripped = EventTrigger.TriggerInstance.CODEC.parse(JsonOps.INSTANCE, encoded)
                .getOrThrow();
        assertEquals(original, roundTripped);
        assertTrue(roundTripped.matches(EventTrigger.FIRST_SHIPPING));
        assertFalse(roundTripped.matches(EventTrigger.MILLIONAIRE));
        assertFalse(roundTripped.matches(null));

        JsonObject blank = new JsonObject();
        blank.addProperty("name", "   ");
        assertTrue(EventTrigger.TriggerInstance.CODEC.parse(JsonOps.INSTANCE, blank).error().isPresent());
        assertThrows(IllegalArgumentException.class, () -> new EventTrigger.TriggerInstance(Optional.empty(), ""));
    }

    @Test
    void allFourteenCustomEventsTriggerFromTheirOwningSystems() throws Exception {
        CropTestSupport.bindItems();
        List<String> fired = new ArrayList<>();

        // 1. first_shipping
        Items.STICK.builtInRegistryHolder().bindComponents(DataComponentMap.builder()
                .set(DataComponents.MAX_STACK_SIZE, 64).build());
        var shipHolder = new AttachmentHolder() {};
        assertTrue(PlayerShipping.pay(shipHolder, fired::add).isEmpty());
        assertTrue(fired.isEmpty());
        ItemStack stick = new ItemStack(Items.STICK);
        CompoundTag custom = new CompoundTag();
        custom.putLong("SellValue", 50L);
        stick.set(DataComponents.CUSTOM_DATA, CustomData.of(custom));
        assertTrue(PlayerShipping.depositInto(shipHolder, stick));
        assertTrue(PlayerShipping.pay(shipHolder, fired::add).isPresent());
        assertEquals(List.of(EventTrigger.FIRST_SHIPPING), fired);

        // 2. millionaire
        fired.clear();
        var goldHolder = new AttachmentHolder() {};
        PlayerGold.addTo(goldHolder, 999_999L, fired::add);
        assertTrue(fired.isEmpty());
        PlayerGold.addTo(goldHolder, 1L, fired::add);
        assertEquals(List.of(EventTrigger.MILLIONAIRE), fired);
        fired.clear();
        PlayerGold.setOn(goldHolder, 999_999L, fired::add);
        assertTrue(fired.isEmpty());
        PlayerGold.setOn(goldHolder, 1_000_000L, fired::add);
        assertEquals(List.of(EventTrigger.MILLIONAIRE), fired);

        // 3. first_christmas, birthday, and 6 year 2/3 crop unlock events
        var bday = Optional.of(new BirthdayDate(Season.SPRING, 10));
        assertTrue(PlayerBirthday.dailyAdvancementEvents(bday, CalendarDate.of(10, Season.SPRING, 1L)).isEmpty());
        assertEquals(List.of(EventTrigger.FIRST_CHRISTMAS),
                PlayerBirthday.dailyAdvancementEvents(Optional.empty(), CalendarDate.of(25, Season.WINTER, 1L)));
        assertEquals(List.of(EventTrigger.FIRST_CHRISTMAS),
                PlayerBirthday.dailyAdvancementEvents(Optional.empty(),
                        CalendarDate.of(CalendarDate.scaleDay(25, 60), Season.WINTER, 1L, 60)));
        assertEquals(List.of(EventTrigger.BIRTHDAY, EventTrigger.CUCUMBER),
                PlayerBirthday.dailyAdvancementEvents(bday, CalendarDate.of(10, Season.SPRING, 2L)));
        assertEquals(List.of(EventTrigger.TOMATO),
                PlayerBirthday.dailyAdvancementEvents(bday, CalendarDate.of(1, Season.SUMMER, 2L)));
        assertEquals(List.of(EventTrigger.EGGPLANT),
                PlayerBirthday.dailyAdvancementEvents(bday, CalendarDate.of(1, Season.AUTUMN, 2L)));
        assertTrue(PlayerBirthday.dailyAdvancementEvents(bday, CalendarDate.of(1, Season.WINTER, 2L)).isEmpty());
        assertEquals(List.of(EventTrigger.CUCUMBER, EventTrigger.STRAWBERRY),
                PlayerBirthday.dailyAdvancementEvents(bday, CalendarDate.of(1, Season.SPRING, 3L)));
        assertEquals(List.of(EventTrigger.TOMATO, EventTrigger.CORN),
                PlayerBirthday.dailyAdvancementEvents(bday, CalendarDate.of(1, Season.SUMMER, 3L)));
        assertEquals(List.of(EventTrigger.EGGPLANT, EventTrigger.GREEN_PEPPER),
                PlayerBirthday.dailyAdvancementEvents(bday, CalendarDate.of(1, Season.AUTUMN, 3L)));
        assertTrue(PlayerBirthday.dailyAdvancementEvents(bday, CalendarDate.of(1, Season.WINTER, 3L)).isEmpty());

        // 4. make_friend
        var relHolder = new AttachmentHolder() {};
        Identifier npc = Identifier.parse("harvestfestival:jenni");
        fired.clear();
        PlayerRelationships.setPointsOn(relHolder, npc, 4_999, fired::add);
        assertTrue(fired.isEmpty());
        PlayerRelationships.addPointsOn(relHolder, npc, 1, fired::add);
        assertEquals(List.of(EventTrigger.MAKE_FRIEND), fired);
        fired.clear();
        PlayerRelationships.setPointsOn(relHolder, npc, 4_900, fired::add);
        assertTrue(PlayerRelationships.talkToOn(relHolder, npc, fired::add));
        assertEquals(List.of(EventTrigger.MAKE_FRIEND), fired);
        fired.clear();
        PlayerRelationships.setPointsOn(relHolder, npc, 4_500, fired::add);
        assertTrue(PlayerRelationships.giveGiftOn(relHolder, npc, 500, false, false, fired::add));
        assertEquals(List.of(EventTrigger.MAKE_FRIEND), fired);

        // 5. cabbage, pineapple, sweet_potato from quest JSONs
        Path root = findProjectRoot();
        var gson = new Gson();
        Map<String, String> questEvents = Map.of(
                "seeds_cabbage", EventTrigger.CABBAGE,
                "seeds_pineapple", EventTrigger.PINEAPPLE,
                "seeds_sweet_potato", EventTrigger.SWEET_POTATO
        );
        for (var entry : questEvents.entrySet()) {
            Path questFile = root.resolve("src/main/resources/data/harvestfestival/quests/" + entry.getKey() + ".json");
            JsonObject questJson = gson.fromJson(Files.readString(questFile, StandardCharsets.UTF_8), JsonObject.class);
            QuestDefinition def = QuestDefinition.CODEC.parse(JsonOps.INSTANCE, questJson).getOrThrow();
            assertEquals(Optional.of(entry.getValue()), def.reward().advancementEvent());
            fired.clear();
            QuestActions.dispatchRewardAdvancement(def.reward(), fired::add);
            assertEquals(List.of(entry.getValue()), fired);
        }
    }

    @Test
    void allAdvancementTranslationsExistInEnUsAndPtBrWithoutLegacyNames() throws Exception {
        var gson = new Gson();
        JsonObject enUs;
        JsonObject ptBr;
        try (InputStream s = AdvancementsTest.class.getResourceAsStream("/assets/harvestfestival/lang/en_us.json")) {
            assertNotNull(s);
            enUs = gson.fromJson(new String(s.readAllBytes(), StandardCharsets.UTF_8), JsonObject.class);
        }
        try (InputStream s = AdvancementsTest.class.getResourceAsStream("/assets/harvestfestival/lang/pt_br.json")) {
            assertNotNull(s);
            ptBr = gson.fromJson(new String(s.readAllBytes(), StandardCharsets.UTF_8), JsonObject.class);
        }

        assertEquals(33, EXPECTED_LANG_BASES.size());
        for (String base : EXPECTED_LANG_BASES) {
            for (String key : List.of(
                    "advancement.harvestfestival." + base,
                    "advancement.harvestfestival." + base + ".desc")) {
                assertTrue(enUs.has(key), "Missing en_us key: " + key);
                assertTrue(ptBr.has(key), "Missing pt_br key: " + key);
                String enVal = enUs.get(key).getAsString();
                String ptVal = ptBr.get(key).getAsString();
                assertFalse(enVal.isBlank(), "Blank en_us value for " + key);
                assertFalse(ptVal.isBlank(), "Blank pt_br value for " + key);
                assertFalse(FORBIDDEN_LEGACY_NAMES.matcher(ptVal).find(),
                        "Forbidden legacy name in pt_br key '" + key + "': " + ptVal);
            }
        }
        for (String omitted : List.of("cooking", "recipes", "visitor", "marriage")) {
            assertFalse(enUs.has("advancement.harvestfestival." + omitted));
            assertFalse(ptBr.has("advancement.harvestfestival." + omitted));
        }
    }

    private static void assertIconSize(Map<Identifier, Advancement> decoded, String id, SizeableSize expected) {
        DisplayInfo display = decoded.get(Identifier.parse("harvestfestival:tasks/" + id)).display().orElseThrow();
        ItemStack icon = display.getIcon().create();
        assertEquals(expected, SizeableContract.getOptionalSize(icon).orElse(null),
                "Unexpected size component on icon of " + id);
    }

    private static void assertSizePredicate(
            Map<Identifier, Advancement> decoded,
            String id,
            SizeableProductItem item,
            boolean acceptSmall,
            boolean acceptMedium,
            boolean acceptLarge) {
        Criterion<?> crit = decoded.get(Identifier.parse("harvestfestival:tasks/" + id)).criteria().get("item");
        assertNotNull(crit);
        var inv = assertInstanceOf(InventoryChangeTrigger.TriggerInstance.class, crit.triggerInstance());
        assertEquals(1, inv.items().size());
        ItemPredicate predicate = inv.items().getFirst();
        assertEquals(acceptSmall, predicate.test(SizeableProductItem.createStack(item, SizeableSize.SMALL, 1)),
                id + " SMALL mismatch");
        assertEquals(acceptMedium, predicate.test(SizeableProductItem.createStack(item, SizeableSize.MEDIUM, 1)),
                id + " MEDIUM mismatch");
        assertEquals(acceptLarge, predicate.test(SizeableProductItem.createStack(item, SizeableSize.LARGE, 1)),
                id + " LARGE mismatch");
    }

    private static void assertNoLegacyDataOrItemFields(String id, JsonObject json) {
        assertNoDataKeyRecursive(id, "", json);
        if (json.has("display")) {
            JsonObject icon = json.getAsJsonObject("display").getAsJsonObject("icon");
            assertFalse(icon.has("item"), "Legacy 'item' field in display.icon of " + id);
            assertTrue(icon.has("id"), "Missing modern 'id' field in display.icon of " + id);
        }
        JsonObject criteria = json.getAsJsonObject("criteria");
        for (var entry : criteria.entrySet()) {
            JsonObject crit = entry.getValue().getAsJsonObject();
            if (crit.has("conditions")) {
                JsonObject cond = crit.getAsJsonObject("conditions");
                if (cond.has("items")) {
                    for (JsonElement elem : cond.getAsJsonArray("items")) {
                        JsonObject itemObj = elem.getAsJsonObject();
                        assertFalse(itemObj.has("item"), "Legacy singular 'item' field in criteria of " + id);
                        assertTrue(itemObj.has("items"), "Missing modern 'items' field in criteria of " + id);
                    }
                }
            }
        }
    }

    private static void assertNoDataKeyRecursive(String id, String path, JsonElement element) {
        if (element.isJsonObject()) {
            for (var entry : element.getAsJsonObject().entrySet()) {
                assertNotEquals("data", entry.getKey(),
                        "Legacy 'data' field found in " + id + " at " + path + "." + entry.getKey());
                assertNoDataKeyRecursive(id, path + "." + entry.getKey(), entry.getValue());
            }
        } else if (element.isJsonArray()) {
            int i = 0;
            for (JsonElement child : element.getAsJsonArray()) {
                assertNoDataKeyRecursive(id, path + "[" + i++ + "]", child);
            }
        }
    }

    private static Path findProjectRoot() {
        Path dir = Path.of("").toAbsolutePath().normalize();
        while (dir != null) {
            if (Files.isDirectory(dir.resolve("src/main/resources/data/harvestfestival"))) {
                return dir;
            }
            dir = dir.getParent();
        }
        fail("Could not locate project root from " + Path.of("").toAbsolutePath());
        return null;
    }
}
