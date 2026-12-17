package harvestfestival.quests;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class QuestRegistryTest {
    private static final List<String> QUEST_FILES = List.of(
            "meet_jenni",
            "meet_yulif",
            "meet_jade",
            "meet_brandon",
            "meet_tiberius",
            "meet_jim",
            "meet_ashlee",
            "open_wednesdays",
            "sell_sprinkler",
            "deliver_turnips",
            "deliver_logs",
            "deliver_stone"
    );

    private static byte[] readClasspathResource(String path) throws Exception {
        try (InputStream stream = QuestRegistryTest.class.getResourceAsStream(path)) {
            assertNotNull(stream, "Missing classpath resource: " + path);
            return stream.readAllBytes();
        }
    }

    @Test
    void loadsAllElevenRealQuestsWithValidNpcsPrerequisitesAndTranslations() throws Exception {
        Map<Identifier, Resource> entries = new LinkedHashMap<>();
        for (String name : QUEST_FILES) {
            byte[] bytes = readClasspathResource("/data/harvestfestival/quests/" + name + ".json");
            entries.put(
                    Identifier.parse("harvestfestival:quests/" + name + ".json"),
                    new Resource(null, () -> new ByteArrayInputStream(bytes)));
        }

        var warnings = new ArrayList<String>();
        QuestRegistry.Table table = QuestRegistry.read(entries, warnings::add);
        assertTrue(warnings.isEmpty(), () -> "Unexpected quest load warnings: " + warnings);
        assertEquals(QUEST_FILES.size(), table.byId().size());

        JsonObject enUs = new Gson().fromJson(
                new String(readClasspathResource("/assets/harvestfestival/lang/en_us.json"), StandardCharsets.UTF_8),
                JsonObject.class);
        JsonObject ptBr = new Gson().fromJson(
                new String(readClasspathResource("/assets/harvestfestival/lang/pt_br.json"), StandardCharsets.UTF_8),
                JsonObject.class);

        Pattern forbiddenLegacyNames = Pattern.compile(
                "\\b(Déborah|James|Jéssica|Alice|Dionísio|Íris|Eduardo|Edu|Anastácia|Tibério|Bernardo|Jonas|Lara|Jacob)\\b");

        for (QuestDefinition quest : table.byId().values()) {
            readClasspathResource("/data/harvestfestival/npcs/harvestfestival/" + quest.npcId().getPath() + ".json");
            for (Identifier prereq : quest.requiresQuests()) {
                assertTrue(table.byId().containsKey(prereq),
                        "Missing prerequisite quest " + prereq + " in " + quest.id());
            }
            assertTrue(enUs.has(quest.titleKey()), "Missing en_us quest title: " + quest.titleKey());
            assertTrue(ptBr.has(quest.titleKey()), "Missing pt_br quest title: " + quest.titleKey());
            assertTrue(enUs.has(quest.dialogues().completeKey()),
                    "Missing en_us complete dialogue: " + quest.dialogues().completeKey());
            assertTrue(ptBr.has(quest.dialogues().completeKey()),
                    "Missing pt_br complete dialogue: " + quest.dialogues().completeKey());
            quest.dialogues().startKey().ifPresent(key -> {
                assertTrue(enUs.has(key), "Missing en_us start dialogue: " + key);
                assertTrue(ptBr.has(key), "Missing pt_br start dialogue: " + key);
            });
            quest.dialogues().reminderKey().ifPresent(key -> {
                assertTrue(enUs.has(key), "Missing en_us reminder dialogue: " + key);
                assertTrue(ptBr.has(key), "Missing pt_br reminder dialogue: " + key);
            });
            if (quest.id().getPath().startsWith("meet_")) {
                assertEquals(0L, quest.reward().gold(),
                        "Meeting quest should not grant silent gold: " + quest.id());
                assertFalse(quest.realQuest(),
                        "Meeting quest should have real_quest = false: " + quest.id());
            } else {
                assertTrue(quest.realQuest(),
                        "Non-meeting quest should default to real_quest = true: " + quest.id());
            }
            if (quest.reward().gold() > 0L) {
                String expectedGold = quest.reward().gold() + "G";
                assertTrue(enUs.get(quest.dialogues().completeKey()).getAsString().contains(expectedGold),
                        "en_us complete dialogue must mention " + expectedGold + " for " + quest.id());
                assertTrue(ptBr.get(quest.dialogues().completeKey()).getAsString().contains(expectedGold),
                        "pt_br complete dialogue must mention " + expectedGold + " for " + quest.id());
                quest.dialogues().startKey().ifPresent(key -> {
                    assertTrue(enUs.get(key).getAsString().contains(expectedGold),
                            "en_us start dialogue must mention " + expectedGold + " for " + quest.id());
                    assertTrue(ptBr.get(key).getAsString().contains(expectedGold),
                            "pt_br start dialogue must mention " + expectedGold + " for " + quest.id());
                });
            }
        }

        for (var entry : ptBr.entrySet()) {
            if (entry.getKey().startsWith("harvestfestival.quest.") || entry.getKey().startsWith("harvestfestival.npc.")) {
                String value = entry.getValue().getAsString();
                assertFalse(forbiddenLegacyNames.matcher(value).find(),
                        "Legacy divergent NPC name found in pt_br key '" + entry.getKey() + "': " + value);
            }
        }

        QuestDefinition meetJenni = table.byId().get(Identifier.parse("harvestfestival:meet_jenni"));
        assertNotNull(meetJenni);
        assertEquals(0L, meetJenni.reward().gold());
        assertEquals(1, meetJenni.reward().items().size());
        assertEquals(Identifier.parse("harvestfestival:cucumber_seeds"), meetJenni.reward().items().getFirst().item());
        assertEquals(4, meetJenni.reward().items().getFirst().count());
        assertEquals(List.of(Identifier.parse("harvestfestival:supermarket")), meetJenni.reward().notes());

        QuestDefinition meetJade = table.byId().get(Identifier.parse("harvestfestival:meet_jade"));
        assertNotNull(meetJade);
        assertEquals(Identifier.parse("harvestfestival:jade"), meetJade.npcId());
        assertEquals(List.of(Identifier.parse("harvestfestival:meet_yulif")), meetJade.requiresQuests());
        assertEquals(0L, meetJade.reward().gold());
        assertEquals(4, meetJade.reward().items().size());
        assertEquals(
                List.of(
                        Identifier.parse("harvestfestival:farming"),
                        Identifier.parse("harvestfestival:sickle")),
                meetJade.reward().notes());

        QuestDefinition meetTiberius = table.byId().get(Identifier.parse("harvestfestival:meet_tiberius"));
        assertNotNull(meetTiberius);
        assertEquals(0L, meetTiberius.reward().gold());
        assertEquals(1, meetTiberius.reward().items().size());
        assertEquals(Identifier.parse("minecraft:clock"), meetTiberius.reward().items().getFirst().item());
        assertEquals(1, meetTiberius.reward().items().getFirst().count());

        QuestDefinition wednesday = table.byId().get(Identifier.parse("harvestfestival:open_wednesdays"));
        assertNotNull(wednesday);
        assertEquals(Identifier.parse("harvestfestival:jenni"), wednesday.npcId());
        assertEquals(15_000, wednesday.minRelationship());
        assertEquals(List.of(Identifier.parse("harvestfestival:meet_jenni")), wednesday.requiresQuests());
        assertEquals(1, wednesday.reward().items().size());
        assertEquals(Identifier.parse("harvestfestival:cabbage_seeds"), wednesday.reward().items().getFirst().item());
        assertEquals(2, wednesday.reward().items().getFirst().count());

        QuestDefinition sprinkler = table.byId().get(Identifier.parse("harvestfestival:sell_sprinkler"));
        assertNotNull(sprinkler);
        assertEquals(Identifier.parse("harvestfestival:yulif"), sprinkler.npcId());
        assertEquals(15_000, sprinkler.minRelationship());
        assertEquals(List.of(Identifier.parse("harvestfestival:meet_yulif")), sprinkler.requiresQuests());
        assertEquals(Identifier.parse("harvestfestival:iron_sprinkler"), sprinkler.reward().items().getFirst().item());

        QuestDefinition turnips = table.byId().get(Identifier.parse("harvestfestival:deliver_turnips"));
        assertNotNull(turnips);
        assertEquals(QuestDefinition.ObjectiveType.DELIVER, turnips.objective().type());
        assertEquals(5, turnips.objective().count());
        assertEquals(600L, turnips.reward().gold());
        assertTrue(turnips.objective().item().orElseThrow().tag().isPresent());

        QuestDefinition logs = table.byId().get(Identifier.parse("harvestfestival:deliver_logs"));
        assertNotNull(logs);
        assertEquals(320L, logs.reward().gold());

        QuestDefinition stone = table.byId().get(Identifier.parse("harvestfestival:deliver_stone"));
        assertNotNull(stone);
        assertEquals(400L, stone.reward().gold());

        for (String suffix : List.of("talk", "accept", "deliver", "reminder")) {
            String key = "harvestfestival.npc.tooltip.quest." + suffix;
            assertTrue(enUs.has(key), "Missing en_us key: " + key);
            assertTrue(ptBr.has(key), "Missing pt_br key: " + key);
        }
        for (String suffix : List.of("unknown", "list.header", "list.active", "list.active_empty",
                "list.completed", "list.completed_empty", "complete", "revoke", "purge")) {
            String key = "commands.harvestfestival.quest." + suffix;
            assertTrue(enUs.has(key), "Missing en_us command key: " + key);
            assertTrue(ptBr.has(key), "Missing pt_br command key: " + key);
        }
    }

    @Test
    void rejectsInvalidAndDuplicateQuestDefinitionsWithoutDiscardingValidSiblings() {
        String validJson = """
                {
                  "id": "harvestfestival:alpha",
                  "npc": "harvestfestival:jenni",
                  "objective": { "type": "talk" },
                  "dialogues": { "complete": "harvestfestival.quest.alpha.complete" }
                }
                """;
        String duplicateJson = """
                {
                  "id": "harvestfestival:alpha",
                  "npc": "harvestfestival:yulif",
                  "objective": { "type": "talk" },
                  "dialogues": { "complete": "harvestfestival.quest.dup.complete" }
                }
                """;
        String deliverMissingItemJson = """
                {
                  "id": "harvestfestival:bad_deliver",
                  "npc": "harvestfestival:yulif",
                  "objective": { "type": "deliver", "count": 5 },
                  "dialogues": { "complete": "harvestfestival.quest.bad.complete" }
                }
                """;
        String talkWithItemJson = """
                {
                  "id": "harvestfestival:bad_talk",
                  "npc": "harvestfestival:yulif",
                  "objective": { "type": "talk", "item": "minecraft:stone" },
                  "dialogues": { "complete": "harvestfestival.quest.bad.complete" }
                }
                """;
        String negativeRewardJson = """
                {
                  "id": "harvestfestival:bad_reward",
                  "npc": "harvestfestival:yulif",
                  "objective": { "type": "talk" },
                  "dialogues": { "complete": "harvestfestival.quest.bad.complete" },
                  "reward": { "gold": -10 }
                }
                """;

        Map<Identifier, Resource> resources = new LinkedHashMap<>();
        resources.put(Identifier.parse("harvestfestival:quests/01_valid.json"), resource(validJson));
        resources.put(Identifier.parse("harvestfestival:quests/02_broken.json"), resource("{"));
        resources.put(Identifier.parse("harvestfestival:quests/03_duplicate.json"), resource(duplicateJson));
        resources.put(Identifier.parse("harvestfestival:quests/04_bad_deliver.json"), resource(deliverMissingItemJson));
        resources.put(Identifier.parse("harvestfestival:quests/05_bad_talk.json"), resource(talkWithItemJson));
        resources.put(Identifier.parse("harvestfestival:quests/06_bad_reward.json"), resource(negativeRewardJson));

        var warnings = new ArrayList<String>();
        QuestRegistry.Table table = QuestRegistry.read(resources, warnings::add);
        assertEquals(1, table.byId().size());
        assertTrue(table.byId().containsKey(Identifier.parse("harvestfestival:alpha")));
        assertEquals("harvestfestival.quest.alpha.title",
                table.byId().get(Identifier.parse("harvestfestival:alpha")).titleKey());
        assertEquals(5, warnings.size());
    }

    private static Resource resource(String raw) {
        byte[] bytes = raw.getBytes(StandardCharsets.UTF_8);
        return new Resource(null, () -> new ByteArrayInputStream(bytes));
    }
}
