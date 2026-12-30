package harvestfestival.npcs;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import harvestfestival.calendar.BirthdayDate;
import harvestfestival.calendar.CalendarDate;
import harvestfestival.calendar.Season;
import harvestfestival.calendar.Weather;
import harvestfestival.player.RelationStatus;
import harvestfestival.player.RelationshipData;
import io.netty.buffer.Unpooled;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NpcRegistryTest {
    private static final List<String> ALL_NPC_IDS = List.of(
            "goddess", "yulif", "jade", "jamie",
            "ashlee", "jim", "jenni", "candice", "daniel",
            "brandon", "liara", "katlin", "jacob", "thomas",
            "cloe", "abi", "girafi", "tiberius", "fenn"
    );

    private static final Map<String, Integer> NEW_NPC_GREETING_COUNTS = Map.ofEntries(
            Map.entry("ashlee", 11),
            Map.entry("jim", 9),
            Map.entry("jenni", 12),
            Map.entry("candice", 12),
            Map.entry("daniel", 13),
            Map.entry("brandon", 12),
            Map.entry("liara", 14),
            Map.entry("katlin", 11),
            Map.entry("jacob", 11),
            Map.entry("thomas", 4),
            Map.entry("cloe", 12),
            Map.entry("abi", 15),
            Map.entry("girafi", 10),
            Map.entry("tiberius", 12),
            Map.entry("fenn", 3)
    );

    private static final Set<String> ALLOWED_PENDING_SYSTEMS = Set.of(
            "shops", "quests", "buildings"
    );

    private static byte[] readClasspathResource(String path) throws Exception {
        try (InputStream stream = NpcRegistryTest.class.getResourceAsStream(path)) {
            assertNotNull(stream, "Missing classpath resource: " + path);
            return stream.readAllBytes();
        }
    }

    @Test
    void loadsAllNineteenNpcsWithValidTexturesAgesDialoguesAndLangKeys() throws Exception {
        Map<Identifier, Resource> entries = new LinkedHashMap<>();
        for (String name : ALL_NPC_IDS) {
            byte[] bytes = readClasspathResource("/data/harvestfestival/npcs/harvestfestival/" + name + ".json");
            entries.put(
                    Identifier.parse("harvestfestival:npcs/harvestfestival/" + name + ".json"),
                    new Resource(null, () -> new ByteArrayInputStream(bytes)));
        }

        var warnings = new ArrayList<String>();
        Map<Identifier, NpcDefinition> loaded = NpcRegistry.read(entries, warnings::add);
        assertTrue(warnings.isEmpty(), () -> "Unexpected warnings: " + warnings);
        assertEquals(19, loaded.size());

        JsonObject enUs = new Gson().fromJson(
                new String(readClasspathResource("/assets/harvestfestival/lang/en_us.json"), StandardCharsets.UTF_8),
                JsonObject.class);
        JsonObject ptBr = new Gson().fromJson(
                new String(readClasspathResource("/assets/harvestfestival/lang/pt_br.json"), StandardCharsets.UTF_8),
                JsonObject.class);

        Set<String> childIds = Set.of("abi", "fenn");
        Set<String> elderIds = Set.of("katlin", "thomas", "jamie");

        for (String name : ALL_NPC_IDS) {
            Identifier expectedId = Identifier.fromNamespaceAndPath("harvestfestival", name);
            NpcDefinition def = loaded.get(expectedId);
            assertNotNull(def, "Missing NPC definition: " + expectedId);
            assertEquals(expectedId, def.id());

            Identifier expectedTexture = Identifier.fromNamespaceAndPath("harvestfestival", "textures/entity/" + name + ".png");
            assertEquals(expectedTexture, def.texture());
            readClasspathResource("/assets/" + expectedTexture.getNamespace() + "/" + expectedTexture.getPath());

            assertFalse(def.slim(), "Expected slim=false for " + name);
            if ("goddess".equals(name)) {
                assertEquals(1.2F, def.height());
                assertEquals(0.6F, def.offset());
            } else {
                assertEquals(1.0F, def.height(), "Unexpected height for " + name);
                assertEquals(0.0F, def.offset(), "Unexpected offset for " + name);
            }

            NpcDefinition.Age expectedAge = childIds.contains(name)
                    ? NpcDefinition.Age.CHILD
                    : elderIds.contains(name) ? NpcDefinition.Age.ELDER : NpcDefinition.Age.ADULT;
            assertEquals(expectedAge, def.age(), "Unexpected age for " + name);

            assertTrue(def.eyeHeight().isPresent(), "Missing eye_height for " + name);
            float expectedHitboxHeight = (expectedAge == NpcDefinition.Age.CHILD ? 1.05F : 1.8F) * def.height();
            float eyeHeight = def.eyeHeight().orElseThrow();
            assertTrue(eyeHeight > 0.0F && eyeHeight < expectedHitboxHeight,
                    "Out-of-bounds eye_height " + eyeHeight + " for " + name);

            assertTrue(enUs.has(def.nameKey()), "Missing en_us name: " + def.nameKey());
            assertTrue(ptBr.has(def.nameKey()), "Missing pt_br name: " + def.nameKey());

            List<String> availableGreetings = new ArrayList<>();
            for (NpcDefinition.DialogueEntry entry : def.dialogues()) {
                if (entry.isAvailable()) {
                    assertTrue(enUs.has(entry.key()), "Missing en_us key: " + entry.key());
                    assertTrue(ptBr.has(entry.key()), "Missing pt_br key: " + entry.key());
                    if ("greeting".equals(entry.type())) {
                        availableGreetings.add(entry.key());
                    }
                } else {
                    String sys = entry.requiresSystem().orElseThrow();
                    assertTrue(ALLOWED_PENDING_SYSTEMS.contains(sys),
                            "Unexpected requires_system '" + sys + "' in " + name);
                }
            }

            if (NEW_NPC_GREETING_COUNTS.containsKey(name)) {
                int expectedCount = NEW_NPC_GREETING_COUNTS.get(name);
                List<String> expectedGreetings = new ArrayList<>();
                for (int i = 1; i <= expectedCount; i++) {
                    expectedGreetings.add("harvestfestival.npc." + name + ".greeting" + i);
                }
                assertEquals(expectedGreetings, availableGreetings, "Greeting mismatch for " + name);
            }
        }
    }

    @Test
    void loadsAllNineteenNpcBirthdaysWithExpectedSeasonAndDay() throws Exception {
        Map<String, BirthdayDate> expected = Map.ofEntries(
                Map.entry("goddess", new BirthdayDate(Season.SPRING, 8)),
                Map.entry("yulif", new BirthdayDate(Season.SUMMER, 19)),
                Map.entry("jade", new BirthdayDate(Season.SPRING, 14)),
                Map.entry("jamie", new BirthdayDate(Season.SUMMER, 8)),
                Map.entry("ashlee", new BirthdayDate(Season.AUTUMN, 16)),
                Map.entry("jim", new BirthdayDate(Season.SPRING, 26)),
                Map.entry("jenni", new BirthdayDate(Season.WINTER, 7)),
                Map.entry("candice", new BirthdayDate(Season.AUTUMN, 5)),
                Map.entry("daniel", new BirthdayDate(Season.WINTER, 1)),
                Map.entry("brandon", new BirthdayDate(Season.AUTUMN, 13)),
                Map.entry("liara", new BirthdayDate(Season.SPRING, 17)),
                Map.entry("katlin", new BirthdayDate(Season.SUMMER, 12)),
                Map.entry("jacob", new BirthdayDate(Season.AUTUMN, 28)),
                Map.entry("thomas", new BirthdayDate(Season.SUMMER, 9)),
                Map.entry("cloe", new BirthdayDate(Season.SPRING, 3)),
                Map.entry("abi", new BirthdayDate(Season.WINTER, 27)),
                Map.entry("girafi", new BirthdayDate(Season.AUTUMN, 2)),
                Map.entry("tiberius", new BirthdayDate(Season.WINTER, 15)),
                Map.entry("fenn", new BirthdayDate(Season.SUMMER, 25))
        );
        assertEquals(ALL_NPC_IDS.size(), expected.size());

        Gson gson = new Gson();
        for (String name : ALL_NPC_IDS) {
            String raw = new String(
                    readClasspathResource("/data/harvestfestival/birthdays/harvestfestival/" + name + ".json"),
                    StandardCharsets.UTF_8);
            JsonElement json = gson.fromJson(raw, JsonElement.class);
            BirthdayDate parsed = BirthdayDate.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
            assertEquals(expected.get(name), parsed, "Birthday mismatch for " + name);
        }
    }

    @Test
    void formatsDialoguePlaceholdersAndHandlesInvalidFormatsSafely() {
        assertEquals("Hello Steve!",
                NpcDialogueText.format("Hello %4$s!", 500L, "Nobody", "Steve", "Alice"));
        assertEquals("100% tool",
                NpcDialogueText.format("100%% tool", 500L, "Nobody", "Steve", "Daniel"));
        assertEquals("Simple greeting.",
                NpcDialogueText.format("Simple greeting.", 500L, "Nobody", "Steve", "Cloe"));
        assertEquals("50% off",
                NpcDialogueText.format("50% off", 500L, "Nobody", "Steve", "Jenni"));
    }

    @Test
    void selectGreetingSkipsPendingSystemsAndSelectsAvailableGreetings() {
        var npc = new NpcDefinition(
                Identifier.parse("harvestfestival:test"),
                NpcDefinition.Age.ADULT,
                1.0F,
                0.0F,
                Optional.empty(),
                false,
                Identifier.parse("harvestfestival:textures/entity/jamie.png"),
                List.of(
                        new NpcDefinition.DialogueEntry("pending.quest", "greeting", Optional.empty(), Optional.of("quests")),
                        new NpcDefinition.DialogueEntry("available.greeting", "greeting", Optional.empty(), Optional.empty()),
                        new NpcDefinition.DialogueEntry("weather.sunny", "weather_tomorrow", Optional.of("sunny"), Optional.empty())
                )
        );
        RandomSource random = RandomSource.create(42L);
        for (int i = 0; i < 10; i++) {
            assertEquals(Optional.of("available.greeting"), NpcRegistry.selectGreeting(npc, random));
        }
    }

    @Test
    void selectWeatherDialogueMatchesTomorrowWeather() throws Exception {
        byte[] bytes = readClasspathResource("/data/harvestfestival/npcs/harvestfestival/goddess.json");
        Map<Identifier, NpcDefinition> loaded = NpcRegistry.read(
                Map.of(Identifier.parse("harvestfestival:npcs/harvestfestival/goddess.json"),
                        new Resource(null, () -> new ByteArrayInputStream(bytes))),
                w -> {});
        NpcDefinition goddess = loaded.get(Identifier.parse("harvestfestival:goddess"));
        assertNotNull(goddess);

        RandomSource random = RandomSource.create(123L);
        for (Weather weather : Weather.values()) {
            Optional<String> selected = NpcRegistry.selectWeatherDialogue(goddess, weather, random);
            assertTrue(selected.isPresent(), "Missing weather dialogue for " + weather);
            assertTrue(selected.get().startsWith("harvestfestival.npc.goddess.weather." + weather.getSerializedName()));
        }
    }

    @Test
    void invalidNpcJsonIsIgnoredWithWarningWithoutDiscardingValidSiblings() {
        var warnings = new ArrayList<String>();
        Map<Identifier, Resource> entries = Map.of(
                Identifier.parse("harvestfestival:npcs/harvestfestival/valid.json"),
                new Resource(null, () -> new ByteArrayInputStream(
                        ("{\"id\":\"harvestfestival:valid\",\"texture\":\"harvestfestival:textures/entity/jamie.png\"}")
                                .getBytes(StandardCharsets.UTF_8))),
                Identifier.parse("harvestfestival:npcs/harvestfestival/broken.json"),
                new Resource(null, () -> new ByteArrayInputStream("{".getBytes(StandardCharsets.UTF_8)))
        );
        Map<Identifier, NpcDefinition> loaded = NpcRegistry.read(entries, warnings::add);
        assertEquals(1, loaded.size());
        assertTrue(loaded.containsKey(Identifier.parse("harvestfestival:valid")));
        assertEquals(1, warnings.size());
    }

    @Test
    void tiberiusCalendarDialogueCalculatesYearsSinceBirthdayWithFallback() throws Exception {
        byte[] bytes = readClasspathResource("/data/harvestfestival/npcs/harvestfestival/tiberius.json");
        Map<Identifier, NpcDefinition> loaded = NpcRegistry.read(
                Map.of(Identifier.parse("harvestfestival:npcs/harvestfestival/tiberius.json"),
                        new Resource(null, () -> new ByteArrayInputStream(bytes))),
                w -> {});
        NpcDefinition tiberius = loaded.get(Identifier.parse("harvestfestival:tiberius"));
        assertNotNull(tiberius);

        assertEquals(
                Optional.of(new NpcRegistry.CalendarDialogue(NpcRegistry.TIBERIUS_FIRST_KEY, 0)),
                NpcRegistry.selectCalendarDialogue(tiberius, Optional.empty(), CalendarDate.of(15, Season.WINTER, 5)));

        Optional<BirthdayDate> spring10 = Optional.of(new BirthdayDate(Season.SPRING, 10));
        assertEquals(
                Optional.of(new NpcRegistry.CalendarDialogue(NpcRegistry.TIBERIUS_FIRST_KEY, 0)),
                NpcRegistry.selectCalendarDialogue(tiberius, spring10, CalendarDate.of(9, Season.SPRING, 1)));
        assertEquals(
                Optional.of(new NpcRegistry.CalendarDialogue(NpcRegistry.TIBERIUS_FIRST_KEY, 0)),
                NpcRegistry.selectCalendarDialogue(tiberius, spring10, CalendarDate.of(10, Season.SPRING, 1)));
        assertEquals(
                Optional.of(new NpcRegistry.CalendarDialogue(NpcRegistry.TIBERIUS_FIRST_KEY, 0)),
                NpcRegistry.selectCalendarDialogue(tiberius, spring10, CalendarDate.of(9, Season.SPRING, 2)));
        assertEquals(
                Optional.of(new NpcRegistry.CalendarDialogue(NpcRegistry.TIBERIUS_TIME_KEY, 1)),
                NpcRegistry.selectCalendarDialogue(tiberius, spring10, CalendarDate.of(10, Season.SPRING, 2)));
        assertEquals(
                Optional.of(new NpcRegistry.CalendarDialogue(NpcRegistry.TIBERIUS_TIME_KEY, 3)),
                NpcRegistry.selectCalendarDialogue(tiberius, spring10, CalendarDate.of(20, Season.AUTUMN, 4)));

        Optional<BirthdayDate> winter30 = Optional.of(new BirthdayDate(Season.WINTER, 30));
        assertEquals(0, NpcRegistry.yearsSinceBirthday(winter30, CalendarDate.of(29, Season.WINTER, 2)));
        assertEquals(1, NpcRegistry.yearsSinceBirthday(winter30, CalendarDate.of(30, Season.WINTER, 2)));

        for (int dps : new int[]{60, 300}) {
            int springScaled = spring10.orElseThrow().dayFor(dps);
            int winterScaled = winter30.orElseThrow().dayFor(dps);
            assertEquals(0, NpcRegistry.yearsSinceBirthday(spring10, CalendarDate.of(springScaled - 1, Season.SPRING, 2, dps)));
            assertEquals(1, NpcRegistry.yearsSinceBirthday(spring10, CalendarDate.of(springScaled, Season.SPRING, 2, dps)));
            assertEquals(3, NpcRegistry.yearsSinceBirthday(spring10, CalendarDate.of(dps / 2, Season.AUTUMN, 4, dps)));
            assertEquals(0, NpcRegistry.yearsSinceBirthday(winter30, CalendarDate.of(winterScaled - 1, Season.WINTER, 2, dps)));
            assertEquals(1, NpcRegistry.yearsSinceBirthday(winter30, CalendarDate.of(winterScaled, Season.WINTER, 2, dps)));
            assertTrue(RelationshipData.isChristmas(CalendarDate.of(CalendarDate.scaleDay(RelationshipData.CHRISTMAS_DAY, dps), Season.WINTER, 1, dps)));
            assertFalse(RelationshipData.isChristmas(CalendarDate.of(RelationshipData.CHRISTMAS_DAY, Season.WINTER, 1, dps)));
        }

        JsonObject enUs = new Gson().fromJson(
                new String(readClasspathResource("/assets/harvestfestival/lang/en_us.json"), StandardCharsets.UTF_8),
                JsonObject.class);
        JsonObject ptBr = new Gson().fromJson(
                new String(readClasspathResource("/assets/harvestfestival/lang/pt_br.json"), StandardCharsets.UTF_8),
                JsonObject.class);
        assertEquals(
                "Looks like you've been in this town for 3 years.",
                NpcDialogueText.formatSingleArg(enUs.get(NpcRegistry.TIBERIUS_TIME_KEY).getAsString(), 3));
        assertEquals(
                "Parece que você está nesta cidade há 3 anos.",
                NpcDialogueText.formatSingleArg(ptBr.get(NpcRegistry.TIBERIUS_TIME_KEY).getAsString(), 3));
        assertTrue(enUs.has("harvestfestival.npc.tooltip.calendar"));
        assertTrue(ptBr.has("harvestfestival.npc.tooltip.calendar"));
    }

    @Test
    void openNpcChatPayloadAndGiveNpcGiftPayloadStreamCodecsRoundTripAllVariants() {
        var payloads = List.of(
                new OpenNpcChatPayload(
                        42,
                        "harvestfestival:jade",
                        "harvestfestival.npc.jade.name",
                        "harvestfestival:textures/entity/jade.png",
                        "harvestfestival.npc.jade.greeting1",
                        250L,
                        "Steve",
                        100,
                        "",
                        "",
                        -1,
                        true,
                        false,
                        "",
                        "",
                        "",
                        "",
                        "",
                        false
                ),
                new OpenNpcChatPayload(
                        7,
                        "harvestfestival:goddess",
                        "harvestfestival.npc.goddess.name",
                        "harvestfestival:textures/entity/goddess.png",
                        "harvestfestival.npc.goddess.greeting1",
                        1000L,
                        "Steve",
                        5_000,
                        "harvestfestival.npc.tooltip.weather",
                        "harvestfestival.npc.goddess.weather.rain1",
                        -1,
                        false,
                        false,
                        "",
                        "",
                        "",
                        "",
                        "",
                        false
                ),
                new OpenNpcChatPayload(
                        99,
                        "harvestfestival:tiberius",
                        "harvestfestival.npc.tiberius.name",
                        "harvestfestival:textures/entity/tiberius.png",
                        "harvestfestival.npc.tiberius.greeting10",
                        500L,
                        "Steve",
                        25_000,
                        "harvestfestival.npc.tooltip.calendar",
                        "harvestfestival.npc.tiberius.time",
                        4,
                        true,
                        true,
                        "",
                        "",
                        "",
                        "",
                        "harvestfestival.npc.jenni.name",
                        false
                ),
                new OpenNpcChatPayload(
                        105,
                        "harvestfestival:jenni",
                        "harvestfestival.npc.jenni.name",
                        "harvestfestival:textures/entity/jenni.png",
                        "harvestfestival.npc.jenni.greeting1",
                        1500L,
                        "Steve",
                        50_000,
                        "harvestfestival.npc.tooltip.clock",
                        "harvestfestival.npc.jenni.shop",
                        -1,
                        true,
                        true,
                        "harvestfestival:open_wednesdays",
                        "harvestfestival.npc.tooltip.quest.talk",
                        "harvestfestival.quest.open_wednesdays.title",
                        "",
                        "harvestfestival.npc.jenni.name",
                        true
                ),
                new OpenNpcChatPayload(
                        106,
                        "harvestfestival:katlin",
                        "harvestfestival.npc.katlin.name",
                        "harvestfestival:textures/entity/katlin.png",
                        "harvestfestival.npc.katlin.greeting1",
                        200L,
                        "Steve",
                        0,
                        "",
                        "",
                        -1,
                        true,
                        false,
                        "harvestfestival:deliver_turnips",
                        "harvestfestival.npc.tooltip.quest.talk",
                        "harvestfestival.quest.deliver_turnips.title",
                        "harvestfestival.quest.deliver_turnips.start",
                        "",
                        false,
                        ""
                ),
                new OpenNpcChatPayload(
                        107,
                        "harvestfestival:jenni",
                        "harvestfestival.npc.jenni.name",
                        "harvestfestival:textures/entity/jenni.png",
                        "harvestfestival.npc.jenni.festival.cooking1",
                        500L,
                        "Steve",
                        1_000,
                        "harvestfestival.npc.tooltip.clock",
                        "harvestfestival.npc.jenni.shop",
                        -1,
                        true,
                        false,
                        "",
                        "",
                        "",
                        "",
                        "",
                        false,
                        "harvestfestival.npc.jenni.shop.festival_closed"
                )
        );
        var buffer = Unpooled.buffer();
        try {
            assertFalse(payloads.get(0).hasQuestButton());
            assertFalse(payloads.get(0).hasQuestTitle());
            assertFalse(payloads.get(0).hasQuestPreview());
            assertFalse(payloads.get(0).hasPlayerSpouse());
            assertFalse(payloads.get(0).hasShopClosedDialogue());
            assertTrue(payloads.get(2).hasPlayerSpouse());
            assertFalse(payloads.get(2).marriedToNpc());
            assertTrue(payloads.get(3).hasQuestButton());
            assertTrue(payloads.get(3).hasQuestTitle());
            assertFalse(payloads.get(3).hasQuestPreview());
            assertTrue(payloads.get(3).hasPlayerSpouse());
            assertTrue(payloads.get(3).marriedToNpc());
            assertTrue(payloads.get(4).hasQuestButton());
            assertTrue(payloads.get(4).hasQuestTitle());
            assertTrue(payloads.get(4).hasQuestPreview());
            assertFalse(payloads.get(5).shopOpen());
            assertTrue(payloads.get(5).hasShopClosedDialogue());
            for (OpenNpcChatPayload payload : payloads) {
                OpenNpcChatPayload.STREAM_CODEC.encode(buffer, payload);
                assertEquals(payload, OpenNpcChatPayload.STREAM_CODEC.decode(buffer));
                assertFalse(buffer.isReadable());
            }
            var giftPayload = new GiveNpcGiftPayload(12345);
            GiveNpcGiftPayload.STREAM_CODEC.encode(buffer, giftPayload);
            assertEquals(giftPayload, GiveNpcGiftPayload.STREAM_CODEC.decode(buffer));
            assertFalse(buffer.isReadable());

            var closePayload = new CloseNpcChatPayload(67890);
            CloseNpcChatPayload.STREAM_CODEC.encode(buffer, closePayload);
            assertEquals(closePayload, CloseNpcChatPayload.STREAM_CODEC.decode(buffer));
            assertFalse(buffer.isReadable());
        } finally {
            buffer.release();
        }
    }

    @Test
    void selectGiftDialogueResolvesSpecificAndGenericKeysInBothLanguages() throws Exception {
        Map<Identifier, Resource> entries = new LinkedHashMap<>();
        for (String name : ALL_NPC_IDS) {
            byte[] bytes = readClasspathResource("/data/harvestfestival/npcs/harvestfestival/" + name + ".json");
            entries.put(
                    Identifier.parse("harvestfestival:npcs/harvestfestival/" + name + ".json"),
                    new Resource(null, () -> new ByteArrayInputStream(bytes)));
        }
        Map<Identifier, NpcDefinition> loaded = NpcRegistry.read(entries, msg -> fail("Unexpected warning: " + msg));
        JsonObject enUs = new Gson().fromJson(
                new String(readClasspathResource("/assets/harvestfestival/lang/en_us.json"), StandardCharsets.UTF_8),
                JsonObject.class);
        JsonObject ptBr = new Gson().fromJson(
                new String(readClasspathResource("/assets/harvestfestival/lang/pt_br.json"), StandardCharsets.UTF_8),
                JsonObject.class);

        List<String> suffixes = List.of("awesome", "good", "decent", "dislike", "bad", "terrible", "reject", "no");
        for (String name : ALL_NPC_IDS) {
            NpcDefinition def = loaded.get(Identifier.fromNamespaceAndPath("harvestfestival", name));
            assertNotNull(def);
            for (String suffix : suffixes) {
                String key = NpcRegistry.selectGiftDialogue(def, suffix);
                assertTrue(enUs.has(key), "Missing en_us gift dialogue key: " + key);
                assertTrue(ptBr.has(key), "Missing pt_br gift dialogue key: " + key);
            }
        }

        NpcDefinition katlin = loaded.get(Identifier.parse("harvestfestival:katlin"));
        assertEquals("harvestfestival.npc.katlin.gift.no", NpcRegistry.selectGiftDialogue(katlin, "no"));
        assertEquals("harvestfestival.npc.katlin.gift.reject", NpcRegistry.selectGiftDialogue(katlin, "reject"));

        NpcDefinition goddess = loaded.get(Identifier.parse("harvestfestival:goddess"));
        assertEquals("harvestfestival.npc.goddess.gift.no", NpcRegistry.selectGiftDialogue(goddess, "no"));
        assertEquals("harvestfestival.npc.goddess.gift.reject", NpcRegistry.selectGiftDialogue(goddess, "reject"));

        NpcDefinition jade = loaded.get(Identifier.parse("harvestfestival:jade"));
        assertEquals("harvestfestival.npc.jade.gift.awesome", NpcRegistry.selectGiftDialogue(jade, "awesome"));
        assertEquals("harvestfestival.npc.generic.adult.gift.no", NpcRegistry.selectGiftDialogue(jade, "no"));
        assertEquals("harvestfestival.npc.generic.adult.gift.reject", NpcRegistry.selectGiftDialogue(jade, "reject"));

        NpcDefinition jamie = loaded.get(Identifier.parse("harvestfestival:jamie"));
        assertEquals("harvestfestival.npc.jamie.gift.good", NpcRegistry.selectGiftDialogue(jamie, "good"));
        assertEquals("harvestfestival.npc.jamie.gift.no", NpcRegistry.selectGiftDialogue(jamie, "no"));
        assertEquals("harvestfestival.npc.generic.elder.gift.reject", NpcRegistry.selectGiftDialogue(jamie, "reject"));

        NpcDefinition abi = loaded.get(Identifier.parse("harvestfestival:abi"));
        assertEquals("harvestfestival.npc.abi.gift.awesome", NpcRegistry.selectGiftDialogue(abi, "awesome"));
        assertEquals("harvestfestival.npc.generic.child.gift.no", NpcRegistry.selectGiftDialogue(abi, "no"));
        assertEquals("harvestfestival.npc.generic.child.gift.reject", NpcRegistry.selectGiftDialogue(abi, "reject"));

        assertTrue(enUs.has("harvestfestival.npc.tooltip.gift"));
        assertTrue(ptBr.has("harvestfestival.npc.tooltip.gift"));
        assertTrue(enUs.has("harvestfestival.npc.tooltip.clock"));
        assertTrue(ptBr.has("harvestfestival.npc.tooltip.clock"));
        assertTrue(enUs.has("harvestfestival.npc.tooltip.shop"));
        assertTrue(ptBr.has("harvestfestival.npc.tooltip.shop"));

        for (String shopNpc : List.of("jenni", "yulif", "brandon", "jim", "ashlee", "daniel")) {
            NpcDefinition def = loaded.get(Identifier.fromNamespaceAndPath("harvestfestival", shopNpc));
            assertEquals(Optional.of("harvestfestival.npc." + shopNpc + ".shop"),
                    NpcRegistry.selectShopDialogue(def),
                    "Expected active .shop dialogue for " + shopNpc);
        }
    }

    @Test
    void questConditionedDialoguesFilterGreetingsAndSwitchJenniShopDialogue() throws Exception {
        Identifier wednesdayQuest = Identifier.parse("harvestfestival:open_wednesdays");
        var npc = new NpcDefinition(
                Identifier.parse("harvestfestival:test_quest_npc"),
                NpcDefinition.Age.ADULT,
                1.0F,
                0.0F,
                Optional.empty(),
                false,
                Identifier.parse("harvestfestival:textures/entity/jenni.png"),
                List.of(
                        new NpcDefinition.DialogueEntry("greeting.before", "greeting", Optional.empty(), Optional.empty(),
                                Optional.empty(), Optional.of(wednesdayQuest)),
                        new NpcDefinition.DialogueEntry("greeting.after", "greeting", Optional.empty(), Optional.empty(),
                                Optional.of(wednesdayQuest), Optional.empty())
                )
        );
        RandomSource random = RandomSource.create(7L);
        assertEquals(Optional.of("greeting.before"), NpcRegistry.selectGreeting(npc, random, q -> false));
        assertEquals(Optional.of("greeting.after"), NpcRegistry.selectGreeting(npc, random, wednesdayQuest::equals));

        byte[] bytes = readClasspathResource("/data/harvestfestival/npcs/harvestfestival/jenni.json");
        NpcDefinition jenni = NpcRegistry.read(
                Map.of(Identifier.parse("harvestfestival:npcs/harvestfestival/jenni.json"),
                        new Resource(null, () -> new ByteArrayInputStream(bytes))),
                msg -> fail("Unexpected warning: " + msg))
                .get(Identifier.parse("harvestfestival:jenni"));
        assertNotNull(jenni);
        assertEquals(Optional.of("harvestfestival.npc.jenni.shop"),
                NpcRegistry.selectShopDialogue(jenni, q -> false));
        assertEquals(Optional.of("harvestfestival.npc.jenni.shop.wednesday"),
                NpcRegistry.selectShopDialogue(jenni, wednesdayQuest::equals));
    }

    @Test
    void codecSupportsOptionalEyeHeightAndRejectsNonPositiveValues() {
        var gson = new Gson();
        var omitted = NpcDefinition.CODEC.parse(JsonOps.INSTANCE, gson.fromJson(
                "{\"id\":\"harvestfestival:a\",\"texture\":\"harvestfestival:textures/entity/jamie.png\"}",
                JsonObject.class)).getOrThrow();
        assertTrue(omitted.eyeHeight().isEmpty());

        var custom = NpcDefinition.CODEC.parse(JsonOps.INSTANCE, gson.fromJson(
                "{\"id\":\"harvestfestival:b\",\"eye_height\":1.67,\"texture\":\"harvestfestival:textures/entity/tiberius.png\"}",
                JsonObject.class)).getOrThrow();
        assertEquals(Optional.of(1.67F), custom.eyeHeight());

        var invalid = NpcDefinition.CODEC.parse(JsonOps.INSTANCE, gson.fromJson(
                "{\"id\":\"harvestfestival:c\",\"eye_height\":0.0,\"texture\":\"harvestfestival:textures/entity/jamie.png\"}",
                JsonObject.class));
        assertTrue(invalid.isError());
    }

    @Test
    void allNineteenNpcNamesAreUniqueIdenticalAcrossLanguagesAndConsistentInDialogues() throws Exception {
        JsonObject enUs = new Gson().fromJson(
                new String(readClasspathResource("/assets/harvestfestival/lang/en_us.json"), StandardCharsets.UTF_8),
                JsonObject.class);
        JsonObject ptBr = new Gson().fromJson(
                new String(readClasspathResource("/assets/harvestfestival/lang/pt_br.json"), StandardCharsets.UTF_8),
                JsonObject.class);

        Set<String> seenNames = new HashSet<>();
        for (String id : ALL_NPC_IDS) {
            String key = "harvestfestival.npc." + id + ".name";
            assertTrue(enUs.has(key), "Missing en_us name key: " + key);
            assertTrue(ptBr.has(key), "Missing pt_br name key: " + key);
            String enName = enUs.get(key).getAsString();
            String ptName = ptBr.get(key).getAsString();
            assertFalse(enName.isBlank(), "Blank en_us name for " + id);
            assertEquals(enName, ptName, "Name mismatch between en_us and pt_br for " + id);
            assertTrue(seenNames.add(enName), "Duplicate NPC display name: " + enName);
        }
        assertEquals(19, seenNames.size());

        Pattern forbiddenLegacyNames = Pattern.compile(
                "\\b(Déborah|James|Jéssica|Alice|Dionísio|Íris|Eduardo|Edu|Anastácia|Tibério|Bernardo|Jonas|Lara|Jacob)\\b");
        for (var entry : ptBr.entrySet()) {
            if (entry.getKey().startsWith("harvestfestival.npc.")) {
                String value = entry.getValue().getAsString();
                assertFalse(forbiddenLegacyNames.matcher(value).find(),
                        "Legacy divergent NPC name found in pt_br key '" + entry.getKey() + "': " + value);
            }
        }
    }

    @Test
    void allNineteenNpcsHaveActiveFestivalDialoguesAndTranslatedKeysForAllEightFestivals() throws Exception {
        List<Identifier> festivals = List.of(
                Identifier.parse("harvestfestival:new_years"),
                Identifier.parse("harvestfestival:cooking"),
                Identifier.parse("harvestfestival:chicken"),
                Identifier.parse("harvestfestival:cow"),
                Identifier.parse("harvestfestival:harvest"),
                Identifier.parse("harvestfestival:sheep"),
                Identifier.parse("harvestfestival:starry_night"),
                Identifier.parse("harvestfestival:new_years_eve")
        );

        Map<Identifier, Resource> entries = new LinkedHashMap<>();
        for (String name : ALL_NPC_IDS) {
            byte[] bytes = readClasspathResource("/data/harvestfestival/npcs/harvestfestival/" + name + ".json");
            entries.put(
                    Identifier.parse("harvestfestival:npcs/harvestfestival/" + name + ".json"),
                    new Resource(null, () -> new ByteArrayInputStream(bytes)));
        }
        Map<Identifier, NpcDefinition> loaded = NpcRegistry.read(entries, msg -> fail("Unexpected warning: " + msg));

        JsonObject enUs = new Gson().fromJson(
                new String(readClasspathResource("/assets/harvestfestival/lang/en_us.json"), StandardCharsets.UTF_8),
                JsonObject.class);
        JsonObject ptBr = new Gson().fromJson(
                new String(readClasspathResource("/assets/harvestfestival/lang/pt_br.json"), StandardCharsets.UTF_8),
                JsonObject.class);

        Pattern legacyEnNames = Pattern.compile("\\b(Abi|Jaimii|Jamie|Jacob|Girafi)\\b");
        RandomSource random = RandomSource.create(99L);

        for (String npcName : ALL_NPC_IDS) {
            NpcDefinition def = loaded.get(Identifier.fromNamespaceAndPath("harvestfestival", npcName));
            assertNotNull(def);

            long festivalEntries = def.dialogues().stream()
                    .filter(e -> "festival".equals(e.type()) && e.isAvailable())
                    .count();
            assertEquals(16L, festivalEntries, "Expected 16 active festival dialogues for " + npcName);

            for (Identifier festivalId : festivals) {
                Optional<String> selected = NpcRegistry.selectFestivalDialogue(def, festivalId, random);
                assertTrue(selected.isPresent(), "Missing festival dialogue for " + npcName + " on " + festivalId);
                String key = selected.get();
                assertTrue(enUs.has(key), "Missing en_us festival dialogue: " + key);
                assertTrue(ptBr.has(key), "Missing pt_br festival dialogue: " + key);
            }

            assertEquals(Optional.empty(),
                    NpcRegistry.selectFestivalDialogue(def, Identifier.parse("harvestfestival:unknown"), random));
            assertEquals(Optional.empty(), NpcRegistry.selectFestivalDialogue(def, null, random));
        }

        for (var entry : enUs.entrySet()) {
            if (entry.getKey().startsWith("harvestfestival.npc.") && entry.getKey().contains(".festival.")) {
                String enVal = entry.getValue().getAsString();
                assertFalse(legacyEnNames.matcher(enVal).find(),
                        "Legacy NPC name found in en_us key '" + entry.getKey() + "': " + enVal);
                assertTrue(ptBr.has(entry.getKey()), "Missing pt_br key for " + entry.getKey());
                String ptVal = ptBr.get(entry.getKey()).getAsString();
                assertEquals(enVal.contains("%4$s"), ptVal.contains("%4$s"),
                        "Placeholder mismatch for " + entry.getKey());
            }
        }

        for (String cmdKey : List.of(
                "commands.harvestfestival.festival.unknown",
                "commands.harvestfestival.festival.none",
                "commands.harvestfestival.festival.get.natural",
                "commands.harvestfestival.festival.get.override",
                "commands.harvestfestival.festival.set",
                "commands.harvestfestival.festival.cleared",
                "commands.harvestfestival.festival.clear_none")) {
            assertTrue(enUs.has(cmdKey), "Missing en_us key: " + cmdKey);
            assertTrue(ptBr.has(cmdKey), "Missing pt_br key: " + cmdKey);
        }
    }

    @Test
    void marriageCandidatesDialoguesProposalResolutionAndPlaceholders() throws Exception {
        Set<String> expectedEligible = Set.of(
                "goddess", "yulif", "jade", "ashlee", "jim", "jenni", "candice",
                "daniel", "brandon", "liara", "jacob", "cloe", "girafi", "tiberius"
        );
        Set<String> expectedIneligible = Set.of("abi", "fenn", "jamie", "katlin", "thomas");

        Map<Identifier, Resource> entries = new LinkedHashMap<>();
        for (String name : ALL_NPC_IDS) {
            byte[] bytes = readClasspathResource("/data/harvestfestival/npcs/harvestfestival/" + name + ".json");
            entries.put(
                    Identifier.parse("harvestfestival:npcs/harvestfestival/" + name + ".json"),
                    new Resource(null, () -> new ByteArrayInputStream(bytes)));
        }
        Map<Identifier, NpcDefinition> loaded = NpcRegistry.read(entries, msg -> fail("Unexpected warning: " + msg));

        JsonObject enUs = new Gson().fromJson(
                new String(readClasspathResource("/assets/harvestfestival/lang/en_us.json"), StandardCharsets.UTF_8),
                JsonObject.class);
        JsonObject ptBr = new Gson().fromJson(
                new String(readClasspathResource("/assets/harvestfestival/lang/pt_br.json"), StandardCharsets.UTF_8),
                JsonObject.class);

        for (String id : expectedEligible) {
            NpcDefinition def = loaded.get(Identifier.fromNamespaceAndPath("harvestfestival", id));
            assertNotNull(def);
            assertTrue(def.marriageCandidate(), "Expected marriage_candidate=true for " + id);

            String acceptKey = NpcRegistry.selectMarriageDialogue(def, true).orElseThrow();
            String rejectKey = NpcRegistry.selectMarriageDialogue(def, false).orElseThrow();
            assertEquals("harvestfestival.npc." + id + ".marriage.accept", acceptKey);
            assertEquals("harvestfestival.npc." + id + ".marriage.reject", rejectKey);
            assertTrue(enUs.has(acceptKey), "Missing en_us: " + acceptKey);
            assertTrue(ptBr.has(acceptKey), "Missing pt_br: " + acceptKey);
            assertTrue(enUs.has(rejectKey), "Missing en_us: " + rejectKey);
            assertTrue(ptBr.has(rejectKey), "Missing pt_br: " + rejectKey);
        }

        for (String id : expectedIneligible) {
            NpcDefinition def = loaded.get(Identifier.fromNamespaceAndPath("harvestfestival", id));
            assertNotNull(def);
            assertFalse(def.marriageCandidate(), "Expected marriage_candidate=false for " + id);
            assertTrue(NpcRegistry.selectMarriageDialogue(def, true).isEmpty());
            assertTrue(NpcRegistry.selectMarriageDialogue(def, false).isEmpty());
        }

        // Proposal resolution: eligible + single + 50_000 RP (including goddess)
        NpcDefinition goddess = loaded.get(Identifier.parse("harvestfestival:goddess"));
        NpcDefinition jenni = loaded.get(Identifier.parse("harvestfestival:jenni"));
        NpcDefinition jade = loaded.get(Identifier.parse("harvestfestival:jade"));
        NpcDefinition abi = loaded.get(Identifier.parse("harvestfestival:abi"));
        NpcDefinition katlin = loaded.get(Identifier.parse("harvestfestival:katlin"));

        RelationshipData goddessReady = RelationshipData.EMPTY.withPoints(goddess.id(), 50_000);
        assertEquals(
                new NpcGifts.ProposalOutcome(true, true, "harvestfestival.npc.goddess.marriage.accept"),
                NpcGifts.resolveMarriageProposal(goddess, goddessReady));

        RelationshipData jenniLow = RelationshipData.EMPTY.withPoints(jenni.id(), 49_999);
        assertEquals(
                new NpcGifts.ProposalOutcome(false, false, "harvestfestival.npc.jenni.marriage.reject"),
                NpcGifts.resolveMarriageProposal(jenni, jenniLow));

        RelationshipData marriedToJenni = RelationshipData.EMPTY
                .withPoints(jenni.id(), 50_000)
                .withPoints(jade.id(), 50_000)
                .propose(jenni.id(), true);
        assertEquals(
                new NpcGifts.ProposalOutcome(false, false, NpcGifts.ALREADY_MARRIED_DIALOGUE_KEY),
                NpcGifts.resolveMarriageProposal(jade, marriedToJenni));
        assertEquals(
                new NpcGifts.ProposalOutcome(false, false, NpcGifts.ALREADY_SPOUSE_DIALOGUE_KEY),
                NpcGifts.resolveMarriageProposal(jenni, marriedToJenni));

        assertEquals(
                "Haha, we're already married, Steve! Keep that Blue Feather as a keepsake.",
                NpcDialogueText.format(enUs.get(NpcGifts.ALREADY_SPOUSE_DIALOGUE_KEY).getAsString(),
                        0L, "Jenni", "Steve", "Steve", "Jenni"));
        assertEquals(
                "Haha, nós já somos casados, Steve! Guarde essa Pena Azul de lembrança.",
                NpcDialogueText.format(ptBr.get(NpcGifts.ALREADY_SPOUSE_DIALOGUE_KEY).getAsString(),
                        0L, "Jenni", "Steve", "Steve", "Jenni"));
        assertEquals(
                "You're already married to Jenni, Steve! I can't accept this Blue Feather.",
                NpcDialogueText.format(enUs.get(NpcGifts.ALREADY_MARRIED_DIALOGUE_KEY).getAsString(),
                        0L, "Jenni", "Nobody", "Steve", "Jade"));
        assertEquals(
                "Você já é casado com Jenni, Steve! Não posso aceitar essa Pena Azul.",
                NpcDialogueText.format(ptBr.get(NpcGifts.ALREADY_MARRIED_DIALOGUE_KEY).getAsString(),
                        0L, "Jenni", "Nobody", "Steve", "Jade"));

        // Non-marriageable NPCs refuse with gift.no without consuming
        assertEquals(
                new NpcGifts.ProposalOutcome(false, false, "harvestfestival.npc.generic.child.gift.no"),
                NpcGifts.resolveMarriageProposal(abi, RelationshipData.EMPTY.withPoints(abi.id(), 50_000)));
        assertEquals(
                new NpcGifts.ProposalOutcome(false, false, "harvestfestival.npc.katlin.gift.no"),
                NpcGifts.resolveMarriageProposal(katlin, RelationshipData.EMPTY.withPoints(katlin.id(), 50_000)));

        // Placeholders %2$s (player spouse or nolover) and %3$s (NPC spouse or nolover)
        assertEquals("Lover: Jenni / Steve",
                NpcDialogueText.format("Lover: %2$s / %3$s", 0L, "Jenni", "Steve", "Steve", "Jenni"));
        assertEquals("Lover: Nobody / Nobody",
                NpcDialogueText.format("Lover: %2$s / %3$s", 0L, "Nobody", "Steve", "Jenni"));

        // Blue feather item assets and lang keys
        for (String key : List.of(
                "item.harvestfestival.blue_feather",
                "harvestfestival.nolover",
                "harvestfestival.npc.spouse_badge",
                NpcGifts.ALREADY_SPOUSE_DIALOGUE_KEY,
                NpcGifts.ALREADY_MARRIED_DIALOGUE_KEY)) {
            assertTrue(enUs.has(key), "Missing en_us key: " + key);
            assertTrue(ptBr.has(key), "Missing pt_br key: " + key);
        }
        readClasspathResource("/assets/harvestfestival/textures/item/blue_feather.png");
        readClasspathResource("/assets/harvestfestival/items/blue_feather.json");
        readClasspathResource("/assets/harvestfestival/models/item/blue_feather.json");
    }

    @Test
    void shopFestivalClosedDialogueResolvesPerShopkeeperAndFallsBackToGeneric() throws Exception {
        List<String> shopkeepers = List.of("jenni", "yulif", "brandon", "jim", "ashlee", "tiberius");
        Map<Identifier, Resource> entries = new LinkedHashMap<>();
        for (String name : shopkeepers) {
            byte[] bytes = readClasspathResource("/data/harvestfestival/npcs/harvestfestival/" + name + ".json");
            entries.put(Identifier.parse("harvestfestival:npcs/harvestfestival/" + name + ".json"),
                    new Resource(null, () -> new ByteArrayInputStream(bytes)));
        }
        byte[] jadeBytes = readClasspathResource("/data/harvestfestival/npcs/harvestfestival/jade.json");
        entries.put(Identifier.parse("harvestfestival:npcs/harvestfestival/jade.json"),
                new Resource(null, () -> new ByteArrayInputStream(jadeBytes)));

        Map<Identifier, NpcDefinition> loaded = NpcRegistry.read(entries, msg -> fail("Unexpected warning: " + msg));
        JsonObject enUs = new Gson().fromJson(
                new String(readClasspathResource("/assets/harvestfestival/lang/en_us.json"), StandardCharsets.UTF_8),
                JsonObject.class);
        JsonObject ptBr = new Gson().fromJson(
                new String(readClasspathResource("/assets/harvestfestival/lang/pt_br.json"), StandardCharsets.UTF_8),
                JsonObject.class);

        for (String name : shopkeepers) {
            NpcDefinition def = loaded.get(Identifier.fromNamespaceAndPath("harvestfestival", name));
            assertNotNull(def);
            String expectedKey = "harvestfestival.npc." + name + ".shop.festival_closed";
            assertEquals(expectedKey, NpcRegistry.selectShopFestivalClosedDialogue(def, q -> false));
            assertTrue(enUs.has(expectedKey), "Missing en_us key: " + expectedKey);
            assertTrue(ptBr.has(expectedKey), "Missing pt_br key: " + expectedKey);
        }

        NpcDefinition jade = loaded.get(Identifier.parse("harvestfestival:jade"));
        assertNotNull(jade);
        assertEquals(
                NpcRegistry.GENERIC_SHOP_FESTIVAL_CLOSED_KEY,
                NpcRegistry.selectShopFestivalClosedDialogue(jade, q -> false));
        assertTrue(enUs.has(NpcRegistry.GENERIC_SHOP_FESTIVAL_CLOSED_KEY));
        assertTrue(ptBr.has(NpcRegistry.GENERIC_SHOP_FESTIVAL_CLOSED_KEY));
    }
}
