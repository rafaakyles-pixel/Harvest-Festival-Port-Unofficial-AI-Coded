package harvestfestival.npcs;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import harvestfestival.calendar.Weather;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NpcRegistryTest {
    private static byte[] readClasspathResource(String path) throws Exception {
        try (InputStream stream = NpcRegistryTest.class.getResourceAsStream(path)) {
            assertNotNull(stream, "Missing classpath resource: " + path);
            return stream.readAllBytes();
        }
    }

    @Test
    void loadsInitialFourNpcsAndAllAvailableDialogueKeysExistInBothLangs() throws Exception {
        Map<Identifier, Resource> entries = new java.util.HashMap<>();
        for (String name : List.of("goddess", "yulif", "jade", "jamie")) {
            byte[] bytes = readClasspathResource("/data/harvestfestival/npcs/harvestfestival/" + name + ".json");
            entries.put(
                    Identifier.parse("harvestfestival:npcs/harvestfestival/" + name + ".json"),
                    new Resource(null, () -> new ByteArrayInputStream(bytes)));
        }

        var warnings = new ArrayList<String>();
        Map<Identifier, NpcDefinition> loaded = NpcRegistry.read(entries, warnings::add);
        assertTrue(warnings.isEmpty(), () -> "Unexpected warnings: " + warnings);
        assertEquals(4, loaded.size());

        JsonObject enUs = new Gson().fromJson(
                new String(readClasspathResource("/assets/harvestfestival/lang/en_us.json"), StandardCharsets.UTF_8),
                JsonObject.class);
        JsonObject ptBr = new Gson().fromJson(
                new String(readClasspathResource("/assets/harvestfestival/lang/pt_br.json"), StandardCharsets.UTF_8),
                JsonObject.class);

        for (NpcDefinition def : loaded.values()) {
            assertTrue(enUs.has(def.nameKey()), "Missing en_us name: " + def.nameKey());
            assertTrue(ptBr.has(def.nameKey()), "Missing pt_br name: " + def.nameKey());
            for (NpcDefinition.DialogueEntry entry : def.dialogues()) {
                if (entry.isAvailable()) {
                    assertTrue(enUs.has(entry.key()), "Missing en_us key: " + entry.key());
                    assertTrue(ptBr.has(entry.key()), "Missing pt_br key: " + entry.key());
                }
            }
        }

        NpcDefinition goddess = loaded.get(Identifier.parse("harvestfestival:goddess"));
        assertNotNull(goddess);
        assertEquals(1.2F, goddess.height());
        assertEquals(0.6F, goddess.offset());
        assertEquals(NpcDefinition.Age.ELDER, loaded.get(Identifier.parse("harvestfestival:jamie")).age());
    }

    @Test
    void selectGreetingSkipsPendingSystemsAndSelectsAvailableGreetings() {
        var npc = new NpcDefinition(
                Identifier.parse("harvestfestival:test"),
                NpcDefinition.Age.ADULT,
                1.0F,
                0.0F,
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
}
