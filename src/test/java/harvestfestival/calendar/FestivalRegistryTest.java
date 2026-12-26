package harvestfestival.calendar;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FestivalRegistryTest {
    private static final List<String> FESTIVAL_IDS = List.of(
            "new_years", "cooking", "chicken", "cow",
            "harvest", "sheep", "starry_night", "new_years_eve"
    );

    private static byte[] readClasspathResource(String path) throws Exception {
        try (InputStream stream = FestivalRegistryTest.class.getResourceAsStream(path)) {
            assertNotNull(stream, "Missing classpath resource: " + path);
            return stream.readAllBytes();
        }
    }

    @Test
    void loadsAllEightOriginalFestivalsFromDatapackJsonAndResolvesByDate() throws Exception {
        Map<Identifier, Resource> entries = new LinkedHashMap<>();
        for (String id : FESTIVAL_IDS) {
            byte[] bytes = readClasspathResource("/data/harvestfestival/festivals/" + id + ".json");
            entries.put(
                    Identifier.parse("harvestfestival:festivals/" + id + ".json"),
                    new Resource(null, () -> new ByteArrayInputStream(bytes)));
        }

        var warnings = new ArrayList<String>();
        Map<Identifier, FestivalDefinition> loaded = FestivalRegistry.read(entries, warnings::add);
        assertTrue(warnings.isEmpty(), () -> "Unexpected warnings: " + warnings);
        assertEquals(8, loaded.size());

        Map<String, CalendarDate> expectedDates = Map.of(
                "new_years", CalendarDate.of(1, Season.SPRING, 1),
                "cooking", CalendarDate.of(22, Season.SPRING, 1),
                "chicken", CalendarDate.of(7, Season.SUMMER, 1),
                "cow", CalendarDate.of(20, Season.SUMMER, 1),
                "harvest", CalendarDate.of(9, Season.AUTUMN, 1),
                "sheep", CalendarDate.of(21, Season.AUTUMN, 1),
                "starry_night", CalendarDate.of(24, Season.WINTER, 1),
                "new_years_eve", CalendarDate.of(30, Season.WINTER, 1)
        );

        JsonObject enUs = new Gson().fromJson(
                new String(readClasspathResource("/assets/harvestfestival/lang/en_us.json"), StandardCharsets.UTF_8),
                JsonObject.class);
        JsonObject ptBr = new Gson().fromJson(
                new String(readClasspathResource("/assets/harvestfestival/lang/pt_br.json"), StandardCharsets.UTF_8),
                JsonObject.class);

        for (String id : FESTIVAL_IDS) {
            Identifier fullId = Identifier.fromNamespaceAndPath("harvestfestival", id);
            FestivalDefinition def = loaded.get(fullId);
            assertNotNull(def, "Missing festival: " + fullId);
            assertEquals("harvestfestival.festival." + id, def.nameKey());
            assertTrue(enUs.has(def.nameKey()), "Missing en_us key: " + def.nameKey());
            assertTrue(ptBr.has(def.nameKey()), "Missing pt_br key: " + def.nameKey());

            CalendarDate expectedDate = expectedDates.get(id);
            assertEquals(expectedDate.season(), def.season());
            assertEquals(expectedDate.day(), def.day());
            assertFalse(def.shopsOpen(), "Expected shops_open=false for " + fullId);
            assertEquals(Optional.of(def), FestivalRegistry.findByDate(loaded, expectedDate));

            CalendarDate yearFiveDate = CalendarDate.of(expectedDate.day(), expectedDate.season(), 5);
            assertEquals(Optional.of(def), FestivalRegistry.findByDate(loaded, yearFiveDate));
        }

        assertEquals(Optional.empty(), FestivalRegistry.findByDate(loaded, CalendarDate.of(25, Season.WINTER, 1)));
        assertTrue(enUs.has("harvestfestival.festival.today"));
        assertTrue(ptBr.has("harvestfestival.festival.today"));

        // Proportional scaling across variable season lengths.
        FestivalDefinition newYears = loaded.get(Identifier.parse("harvestfestival:new_years"));
        FestivalDefinition cow = loaded.get(Identifier.parse("harvestfestival:cow"));
        FestivalDefinition newYearsEve = loaded.get(Identifier.parse("harvestfestival:new_years_eve"));
        for (int dps : new int[]{30, 60, 300, 3000}) {
            assertEquals(1, newYears.dayFor(dps));
            assertTrue(newYears.matches(CalendarDate.of(1, Season.SPRING, 1, dps)));
            assertEquals(dps, newYearsEve.dayFor(dps));
            assertTrue(newYearsEve.matches(CalendarDate.of(dps, Season.WINTER, 1, dps)));
            if (dps > 30) {
                assertFalse(newYearsEve.matches(CalendarDate.of(30, Season.WINTER, 1, dps)));
                assertFalse(cow.matches(CalendarDate.of(20, Season.SUMMER, 1, dps)));
            }
            int cowDay = cow.dayFor(dps);
            assertEquals(Optional.of(cow), FestivalRegistry.findByDate(loaded, CalendarDate.of(cowDay, Season.SUMMER, 1, dps)));
        }
        assertEquals(40, cow.dayFor(60));
        assertEquals(197, cow.dayFor(300));
    }

    @Test
    void rejectsInvalidAndDuplicateFestivalsWithWarningsWithoutAffectingValidOnes() {
        Map<Identifier, Resource> entries = new LinkedHashMap<>();
        entries.put(Identifier.parse("harvestfestival:festivals/a_valid.json"),
                resource("{\"id\":\"harvestfestival:new_years\",\"season\":\"spring\",\"day\":1,\"name_key\":\"harvestfestival.festival.new_years\"}"));
        entries.put(Identifier.parse("harvestfestival:festivals/b_duplicate.json"),
                resource("{\"id\":\"harvestfestival:new_years\",\"season\":\"summer\",\"day\":2,\"name_key\":\"harvestfestival.festival.dup\"}"));
        entries.put(Identifier.parse("harvestfestival:festivals/c_bad_day.json"),
                resource("{\"id\":\"harvestfestival:bad_day\",\"season\":\"spring\",\"day\":31,\"name_key\":\"x\"}"));
        entries.put(Identifier.parse("harvestfestival:festivals/d_blank_name.json"),
                resource("{\"id\":\"harvestfestival:blank\",\"season\":\"spring\",\"day\":2,\"name_key\":\"  \"}"));
        entries.put(Identifier.parse("harvestfestival:festivals/e_malformed.json"),
                resource("{"));

        var warnings = new ArrayList<String>();
        Map<Identifier, FestivalDefinition> loaded = FestivalRegistry.read(entries, warnings::add);
        assertEquals(1, loaded.size());
        FestivalDefinition kept = loaded.get(Identifier.parse("harvestfestival:new_years"));
        assertNotNull(kept);
        assertEquals(Season.SPRING, kept.season());
        assertEquals(1, kept.day());
        assertEquals(4, warnings.size());
    }

    @Test
    void festivalDataCodecOverridePrecedenceAndAnnouncementWorkCorrectly() {
        FestivalData empty = new FestivalData(Optional.empty());
        JsonElement encodedEmpty = FestivalData.CODEC.encodeStart(JsonOps.INSTANCE, empty).getOrThrow();
        FestivalData decodedEmpty = FestivalData.CODEC.parse(JsonOps.INSTANCE, encodedEmpty).getOrThrow();
        assertEquals(Optional.empty(), decodedEmpty.overrideFestival());

        Identifier cookingId = Identifier.parse("harvestfestival:cooking");
        empty.setOverride(cookingId);
        assertTrue(empty.isDirty());

        JsonElement encodedOverride = FestivalData.CODEC.encodeStart(JsonOps.INSTANCE, empty).getOrThrow();
        FestivalData decodedOverride = FestivalData.CODEC.parse(JsonOps.INSTANCE, encodedOverride).getOrThrow();
        assertEquals(Optional.of(cookingId), decodedOverride.overrideFestival());

        assertTrue(empty.clearOverride());
        assertFalse(empty.clearOverride());
        assertEquals(Optional.empty(), empty.overrideFestival());

        FestivalDefinition cooking = new FestivalDefinition(
                cookingId, Season.SPRING, 22, "harvestfestival.festival.cooking");
        assertFalse(cooking.shopsOpen());
        Optional<Component> announcement = FestivalData.festivalAnnouncement(Optional.of(cooking));
        assertTrue(announcement.isPresent());
        assertEquals(Optional.empty(), FestivalData.festivalAnnouncement(Optional.empty()));

        var openMarketJson = new Gson().fromJson(
                "{\"id\":\"harvestfestival:open_market\",\"season\":\"summer\",\"day\":5,\"name_key\":\"harvestfestival.festival.market\",\"shops_open\":true}",
                JsonObject.class);
        FestivalDefinition openMarket = FestivalDefinition.CODEC.parse(JsonOps.INSTANCE, openMarketJson).getOrThrow();
        assertTrue(openMarket.shopsOpen());

        var omittedJson = new Gson().fromJson(
                "{\"id\":\"harvestfestival:legacy\",\"season\":\"summer\",\"day\":6,\"name_key\":\"harvestfestival.festival.legacy\"}",
                JsonObject.class);
        assertFalse(FestivalDefinition.CODEC.parse(JsonOps.INSTANCE, omittedJson).getOrThrow().shopsOpen());
    }

    private static Resource resource(String body) {
        return new Resource(null, () -> new ByteArrayInputStream(body.getBytes(StandardCharsets.UTF_8)));
    }
}
