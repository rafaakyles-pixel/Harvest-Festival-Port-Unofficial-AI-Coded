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
import java.util.Optional;
import java.util.regex.Pattern;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class QuestRegistryTest {
    private static final List<String> QUEST_FILES = List.of(
            "meet_jenni",
            "meet_brandon",
            "meet_tiberius",
            "meet_jim",
            "meet_ashlee",
            "open_wednesdays",
            "sell_sprinkler",
            "sell_ores",
            "tutorial_intro",
            "tutorial_carpenter",
            "trade_carpenter",
            "tutorial_crops",
            "trade_seeds",
            "meet_daniel",
            "daniel_cursed_notes",
            "meet_thomas",
            "thomas_cheaper_blessing",
            "seeds_cabbage",
            "seeds_pineapple",
            "seeds_sweet_potato",
            "seeds_progress"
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
                assertEquals(0, quest.reward().relationship(),
                        "Meeting quest should not grant invented RP: " + quest.id());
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
        assertEquals(0, meetJenni.reward().relationship());
        assertTrue(meetJenni.reward().items().isEmpty());
        assertEquals(4, meetJenni.reward().seasonalItems().size());
        assertEquals(Identifier.parse("harvestfestival:cucumber_seeds"),
                meetJenni.reward().seasonalItems().get(harvestfestival.calendar.Season.SPRING).getFirst().item());
        assertEquals(Identifier.parse("harvestfestival:tomato_seeds"),
                meetJenni.reward().seasonalItems().get(harvestfestival.calendar.Season.SUMMER).getFirst().item());
        assertEquals(Identifier.parse("harvestfestival:eggplant_seeds"),
                meetJenni.reward().seasonalItems().get(harvestfestival.calendar.Season.AUTUMN).getFirst().item());
        assertEquals(Identifier.parse("harvestfestival:cucumber_seeds"),
                meetJenni.reward().seasonalItems().get(harvestfestival.calendar.Season.WINTER).getFirst().item());
        assertEquals(List.of(Identifier.parse("harvestfestival:supermarket")), meetJenni.reward().notes());

        QuestDefinition tutorialIntro = table.byId().get(Identifier.parse("harvestfestival:tutorial_intro"));
        assertNotNull(tutorialIntro);
        assertEquals(Identifier.parse("harvestfestival:goddess"), tutorialIntro.npcId());
        assertTrue(tutorialIntro.realQuest());
        assertTrue(tutorialIntro.autoTrigger());
        assertEquals(List.of(Identifier.parse("harvestfestival:goddess")), tutorialIntro.reward().notes());
        assertEquals(2, tutorialIntro.reward().items().size());
        assertEquals(Identifier.parse("harvestfestival:stats_book"), tutorialIntro.reward().items().get(0).item());
        assertEquals(Identifier.parse("harvestfestival:goddess_flower"), tutorialIntro.reward().items().get(1).item());
        assertEquals(4, tutorialIntro.reward().items().get(1).count());

        QuestDefinition tutorialCarpenter = table.byId().get(Identifier.parse("harvestfestival:tutorial_carpenter"));
        assertNotNull(tutorialCarpenter);
        assertEquals(Identifier.parse("harvestfestival:goddess"), tutorialCarpenter.npcId());
        assertEquals(List.of(Identifier.parse("harvestfestival:tutorial_intro")), tutorialCarpenter.requiresQuests());
        assertEquals(1000L, tutorialCarpenter.reward().gold());
        assertEquals(24, tutorialCarpenter.objective().count());
        assertTrue(tutorialCarpenter.objective().consume());
        assertEquals(List.of(Identifier.parse("harvestfestival:blueprints")), tutorialCarpenter.reward().notes());
        assertEquals(Optional.of(Identifier.parse("harvestfestival:carpenter")),
                tutorialCarpenter.reward().items().getFirst().buildingId());

        QuestDefinition tradeCarpenter = table.byId().get(Identifier.parse("harvestfestival:trade_carpenter"));
        assertNotNull(tradeCarpenter);
        assertTrue(tradeCarpenter.repeatable());
        assertEquals(List.of(Identifier.parse("harvestfestival:tutorial_carpenter")), tradeCarpenter.requiresQuests());
        assertEquals(24, tradeCarpenter.objective().count());
        assertEquals(Optional.of(Identifier.parse("harvestfestival:carpenter")),
                tradeCarpenter.reward().items().getFirst().buildingId());

        QuestDefinition tutorialCrops = table.byId().get(Identifier.parse("harvestfestival:tutorial_crops"));
        assertNotNull(tutorialCrops);
        assertEquals(Identifier.parse("harvestfestival:jade"), tutorialCrops.npcId());
        assertEquals(List.of(Identifier.parse("harvestfestival:tutorial_carpenter")), tutorialCrops.requiresQuests());
        assertEquals(0, tutorialCrops.reward().relationship());
        assertEquals(9, tutorialCrops.objective().count());
        assertFalse(tutorialCrops.objective().consume());
        assertEquals(3, tutorialCrops.startReward().items().size());
        assertEquals(List.of(Identifier.parse("harvestfestival:farming")), tutorialCrops.startReward().notes());
        assertEquals(List.of(Identifier.parse("harvestfestival:sickle")), tutorialCrops.reward().notes());
        assertEquals(4, tutorialCrops.reward().seasonalItems().size());

        QuestDefinition tradeSeeds = table.byId().get(Identifier.parse("harvestfestival:trade_seeds"));
        assertNotNull(tradeSeeds);
        assertEquals(Identifier.parse("harvestfestival:jade"), tradeSeeds.npcId());
        assertTrue(tradeSeeds.repeatable());
        assertEquals(List.of(Identifier.parse("harvestfestival:tutorial_crops")), tradeSeeds.requiresQuests());
        assertEquals(List.of(Identifier.parse("harvestfestival:meet_jenni")), tradeSeeds.requiresNotQuests());
        assertEquals(List.of(
                harvestfestival.calendar.Season.SPRING,
                harvestfestival.calendar.Season.SUMMER,
                harvestfestival.calendar.Season.AUTUMN), tradeSeeds.seasons());
        assertEquals(new QuestDefinition.TradeLimit(10, 5, 3), tradeSeeds.tradeLimit().orElseThrow());
        assertEquals(5, tradeSeeds.objective().count());
        assertTrue(tradeSeeds.objective().consume());
        assertEquals(3, tradeSeeds.reward().seasonalItems().size());
        assertEquals(Identifier.parse("harvestfestival:tutorial_turnip_seeds"),
                tradeSeeds.reward().rareItem().orElseThrow().item());
        assertEquals(30, tradeSeeds.reward().rareItem().orElseThrow().chanceDenominator());

        QuestDefinition meetTiberius = table.byId().get(Identifier.parse("harvestfestival:meet_tiberius"));
        assertNotNull(meetTiberius);
        assertEquals(0L, meetTiberius.reward().gold());
        assertEquals(0, meetTiberius.reward().relationship());
        assertEquals(2, meetTiberius.reward().items().size());
        assertEquals(Identifier.parse("minecraft:clock"), meetTiberius.reward().items().get(0).item());
        assertEquals(Identifier.parse("harvestfestival:calendar"), meetTiberius.reward().items().get(1).item());

        QuestDefinition wednesday = table.byId().get(Identifier.parse("harvestfestival:open_wednesdays"));
        assertNotNull(wednesday);
        assertEquals(Identifier.parse("harvestfestival:jenni"), wednesday.npcId());
        assertEquals(15_000, wednesday.minRelationship());
        assertEquals(List.of(Identifier.parse("harvestfestival:meet_jenni")), wednesday.requiresQuests());
        assertTrue(wednesday.reward().items().isEmpty());
        assertEquals(4, wednesday.reward().seasonalItems().size());
        assertEquals(Identifier.parse("harvestfestival:cabbage_seeds"),
                wednesday.reward().seasonalItems().get(harvestfestival.calendar.Season.SPRING).getFirst().item());
        assertEquals(Identifier.parse("harvestfestival:pineapple_seeds"),
                wednesday.reward().seasonalItems().get(harvestfestival.calendar.Season.SUMMER).getFirst().item());
        assertEquals(Identifier.parse("harvestfestival:green_pepper_seeds"),
                wednesday.reward().seasonalItems().get(harvestfestival.calendar.Season.AUTUMN).getFirst().item());

        QuestDefinition sprinkler = table.byId().get(Identifier.parse("harvestfestival:sell_sprinkler"));
        assertNotNull(sprinkler);
        assertEquals(Identifier.parse("harvestfestival:yulif"), sprinkler.npcId());
        assertEquals(15_000, sprinkler.minRelationship());
        assertEquals(List.of(Identifier.parse("harvestfestival:tutorial_carpenter")), sprinkler.requiresQuests());
        assertEquals(Identifier.parse("harvestfestival:iron_sprinkler"), sprinkler.reward().items().getFirst().item());

        QuestDefinition meetBrandon = table.byId().get(Identifier.parse("harvestfestival:meet_brandon"));
        assertNotNull(meetBrandon);
        assertEquals(Identifier.parse("harvestfestival:brandon"), meetBrandon.npcId());
        assertFalse(meetBrandon.realQuest());
        assertEquals(QuestDefinition.ObjectiveType.DELIVER, meetBrandon.objective().type());
        assertEquals(Optional.of(Identifier.parse("harvestfestival:junk_ore")),
                meetBrandon.objective().item().orElseThrow().item());
        assertEquals(3, meetBrandon.objective().count());
        assertFalse(meetBrandon.objective().consume());
        assertEquals(1, meetBrandon.startReward().items().size());
        assertEquals(Identifier.parse("harvestfestival:hammer"), meetBrandon.startReward().items().getFirst().item());
        assertEquals(List.of(Identifier.parse("harvestfestival:hammer")), meetBrandon.startReward().notes());
        assertEquals(1, meetBrandon.reward().items().size());
        assertEquals(Identifier.parse("harvestfestival:junk_ore"), meetBrandon.reward().items().getFirst().item());
        assertEquals(10, meetBrandon.reward().items().getFirst().count());
        assertEquals(List.of(
                Identifier.parse("harvestfestival:mining"),
                Identifier.parse("harvestfestival:hammer")), meetBrandon.reward().notes());

        // Verify QuestEngine flow for meet_brandon: ACCEPT -> STARTED(startReward) -> REMINDER -> DELIVER -> COMPLETED(consume=false)
        QuestProgressData empty = QuestProgressData.EMPTY;
        var offerAccept = QuestEngine.selectOffer(List.of(meetBrandon), empty, 0, q -> false).orElseThrow();
        assertEquals(QuestEngine.ActionKind.ACCEPT, offerAccept.kind());
        var started = QuestEngine.evaluateAction(meetBrandon, empty, 0, false);
        assertEquals(QuestEngine.TransitionResultKind.STARTED, started.kind());
        assertTrue(started.shouldGrantStartRewards());
        QuestProgressData active = empty.start(meetBrandon.id());
        var offerReminder = QuestEngine.selectOffer(List.of(meetBrandon), active, 0, q -> false).orElseThrow();
        assertEquals(QuestEngine.ActionKind.REMINDER, offerReminder.kind());
        var reminder = QuestEngine.evaluateAction(meetBrandon, active, 0, false);
        assertEquals(QuestEngine.TransitionResultKind.REMINDER, reminder.kind());
        var offerDeliver = QuestEngine.selectOffer(List.of(meetBrandon), active, 0, q -> true).orElseThrow();
        assertEquals(QuestEngine.ActionKind.DELIVER, offerDeliver.kind());
        var completed = QuestEngine.evaluateAction(meetBrandon, active, 0, true);
        assertEquals(QuestEngine.TransitionResultKind.COMPLETED, completed.kind());
        assertFalse(completed.shouldConsumeItems());
        assertTrue(completed.shouldGrantRewards());
        assertTrue(completed.markCompleted());

        QuestDefinition sellOres = table.byId().get(Identifier.parse("harvestfestival:sell_ores"));
        assertNotNull(sellOres);
        assertEquals(Identifier.parse("harvestfestival:brandon"), sellOres.npcId());
        assertTrue(sellOres.realQuest());
        assertEquals(15_000, sellOres.minRelationship());
        assertEquals(List.of(Identifier.parse("harvestfestival:meet_brandon")), sellOres.requiresQuests());
        assertEquals(QuestDefinition.ObjectiveType.TALK, sellOres.objective().type());
        assertEquals(1, sellOres.reward().items().size());
        assertEquals(Identifier.parse("minecraft:diamond"), sellOres.reward().items().getFirst().item());
        assertEquals(1, sellOres.reward().items().getFirst().count());

        QuestDefinition meetDaniel = table.byId().get(Identifier.parse("harvestfestival:meet_daniel"));
        assertNotNull(meetDaniel);
        assertEquals(Identifier.parse("harvestfestival:daniel"), meetDaniel.npcId());
        assertFalse(meetDaniel.realQuest());
        assertEquals(Identifier.parse("minecraft:copper_ingot"), meetDaniel.reward().items().getFirst().item());
        assertEquals(10, meetDaniel.reward().items().getFirst().count());
        assertEquals(List.of(
                Identifier.parse("harvestfestival:upgrading"),
                Identifier.parse("harvestfestival:repairing")), meetDaniel.reward().notes());

        QuestDefinition danielNotes = table.byId().get(Identifier.parse("harvestfestival:daniel_cursed_notes"));
        assertNotNull(danielNotes);
        assertEquals(Identifier.parse("harvestfestival:daniel"), danielNotes.npcId());
        assertTrue(danielNotes.realQuest());
        assertEquals(15_000, danielNotes.minRelationship());
        assertEquals(List.of(Identifier.parse("harvestfestival:meet_daniel")), danielNotes.requiresQuests());
        assertEquals(List.of(Identifier.parse("harvestfestival:secret_cursed")), danielNotes.reward().notes());

        QuestDefinition meetThomas = table.byId().get(Identifier.parse("harvestfestival:meet_thomas"));
        assertNotNull(meetThomas);
        assertEquals(Identifier.parse("harvestfestival:thomas"), meetThomas.npcId());
        assertFalse(meetThomas.realQuest());

        QuestDefinition thomasCheaper = table.byId().get(Identifier.parse("harvestfestival:thomas_cheaper_blessing"));
        assertNotNull(thomasCheaper);
        assertEquals(Identifier.parse("harvestfestival:thomas"), thomasCheaper.npcId());
        assertTrue(thomasCheaper.realQuest());
        assertEquals(15_000, thomasCheaper.minRelationship());
        assertEquals(List.of(Identifier.parse("harvestfestival:meet_thomas")), thomasCheaper.requiresQuests());

        QuestDefinition seedsCabbage = table.byId().get(Identifier.parse("harvestfestival:seeds_cabbage"));
        assertNotNull(seedsCabbage);
        assertEquals(List.of(harvestfestival.calendar.Season.SPRING), seedsCabbage.seasons());
        assertEquals(new QuestDefinition.SeasonalShippedRequirement(harvestfestival.calendar.Season.SPRING, 1000),
                seedsCabbage.minSeasonalCropsShipped().orElseThrow());
        assertEquals(Optional.of("cabbage"), seedsCabbage.reward().advancementEvent());

        QuestDefinition seedsPineapple = table.byId().get(Identifier.parse("harvestfestival:seeds_pineapple"));
        assertNotNull(seedsPineapple);
        assertEquals(List.of(harvestfestival.calendar.Season.SUMMER), seedsPineapple.seasons());
        assertEquals(new QuestDefinition.SeasonalShippedRequirement(harvestfestival.calendar.Season.SUMMER, 1000),
                seedsPineapple.minSeasonalCropsShipped().orElseThrow());
        assertEquals(Optional.of("pineapple"), seedsPineapple.reward().advancementEvent());

        QuestDefinition seedsSweetPotato = table.byId().get(Identifier.parse("harvestfestival:seeds_sweet_potato"));
        assertNotNull(seedsSweetPotato);
        assertEquals(List.of(harvestfestival.calendar.Season.AUTUMN), seedsSweetPotato.seasons());
        assertEquals(new QuestDefinition.SeasonalShippedRequirement(harvestfestival.calendar.Season.AUTUMN, 1000),
                seedsSweetPotato.minSeasonalCropsShipped().orElseThrow());
        assertEquals(Optional.of("sweet_potato"), seedsSweetPotato.reward().advancementEvent());

        QuestDefinition seedsProgress = table.byId().get(Identifier.parse("harvestfestival:seeds_progress"));
        assertNotNull(seedsProgress);
        assertEquals(List.of(harvestfestival.calendar.Season.SUMMER, harvestfestival.calendar.Season.AUTUMN),
                seedsProgress.seasons());
        assertEquals(List.of(
                Identifier.parse("harvestfestival:cafe"),
                Identifier.parse("harvestfestival:blacksmith"),
                Identifier.parse("harvestfestival:fishing_hut"),
                Identifier.parse("harvestfestival:festivals")), seedsProgress.requiresBuildings());
        assertTrue(seedsProgress.reward().advancementEvent().isEmpty());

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
