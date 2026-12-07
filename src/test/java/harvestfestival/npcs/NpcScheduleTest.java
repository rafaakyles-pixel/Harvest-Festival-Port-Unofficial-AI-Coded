package harvestfestival.npcs;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import harvestfestival.calendar.CalendarDate;
import harvestfestival.calendar.Season;
import harvestfestival.calendar.WorldCalendar;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.DayOfWeek;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NpcScheduleTest {
    private static final List<String> SCHEDULED_NPC_IDS = List.of(
            "yulif", "jade", "jenni", "candice", "jim", "ashlee", "jacob", "liara", "katlin",
            "daniel", "tiberius", "fenn", "thomas", "jamie", "cloe", "abi", "girafi"
    );

    private static byte[] readClasspathResource(String path) throws Exception {
        try (InputStream stream = NpcScheduleTest.class.getResourceAsStream(path)) {
            assertNotNull(stream, "Missing classpath resource: " + path);
            return stream.readAllBytes();
        }
    }

    @Test
    void worldCalendarTimeOfDayMatchesOriginalSixAmOffset() {
        assertEquals(6000L, WorldCalendar.timeOfDay(0L));
        assertEquals(12000L, WorldCalendar.timeOfDay(6000L));
        assertEquals(0L, WorldCalendar.timeOfDay(18000L));
        assertEquals(5999L, WorldCalendar.timeOfDay(23999L));
        assertEquals(6000L, WorldCalendar.timeOfDay(24000L * 15L));
    }

    @Test
    void scheduleResolvesSeasonWeekdayInSundayOrderTimeRangesAndDefaultFallback() {
        var json = new Gson().fromJson("""
                {
                  "default_location": "home",
                  "default_distance": 3.0,
                  "entries": [
                    { "season": "spring", "weekday": "sunday", "time": 0, "location": "bed", "distance": 2.0 },
                    { "season": "spring", "weekday": "sunday", "time": 8000, "location": "church", "distance": 1.0, "updates_before_teleport": 3 },
                    { "season": "spring", "weekday": "monday", "time": 0, "location": "bed", "distance": 2.0 },
                    { "season": "spring", "weekday": "monday", "time": 9000, "location": "work", "distance": 1.0 },
                    { "season": "spring", "weekday": "saturday", "time": 12000, "location": "park" },
                    { "season": "winter", "weekday": "sunday", "time": 10000, "location": "fireplace" }
                  ]
                }
                """, JsonObject.class);

        NpcSchedule schedule = NpcSchedule.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();

        // Exact time and intermediate time on Sunday in Spring
        assertEquals("bed", schedule.resolve(Season.SPRING, DayOfWeek.SUNDAY, 0L).orElseThrow().location());
        assertEquals("bed", schedule.resolve(Season.SPRING, DayOfWeek.SUNDAY, 7999L).orElseThrow().location());
        var church = schedule.resolve(Season.SPRING, DayOfWeek.SUNDAY, 8000L).orElseThrow();
        assertEquals("church", church.location());
        assertEquals(1.0D, church.distance());
        assertEquals(3, church.updatesBeforeTeleport());

        // Weekdays between Monday and Friday inherit Monday's schedule (Sunday-first order)
        assertEquals("work", schedule.resolve(Season.SPRING, DayOfWeek.WEDNESDAY, 10000L).orElseThrow().location());
        assertEquals("work", schedule.resolve(Season.SUMMER, DayOfWeek.FRIDAY, 9000L).orElseThrow().location());
        // Autumn inherits Spring; Saturday before 12000 falls back to default_location
        assertEquals("home", schedule.resolve(Season.AUTUMN, DayOfWeek.SATURDAY, 6000L).orElseThrow().location());
        assertEquals("park", schedule.resolve(Season.AUTUMN, DayOfWeek.SATURDAY, 12000L).orElseThrow().location());

        // Winter overrides Spring; before 10000 falls back to default_location
        assertEquals("home", schedule.resolve(Season.WINTER, DayOfWeek.SUNDAY, 8000L).orElseThrow().location());
        assertEquals("fireplace", schedule.resolve(Season.WINTER, DayOfWeek.SUNDAY, 10000L).orElseThrow().location());
    }

    @Test
    void codecRejectsInvalidWeekdayOrBlankLocation() {
        var gson = new Gson();
        var badWeekday = NpcSchedule.CODEC.parse(JsonOps.INSTANCE, gson.fromJson("""
                {
                  "entries": [
                    { "season": "spring", "weekday": "funday", "time": 0, "location": "park" }
                  ]
                }
                """, JsonObject.class));
        assertTrue(badWeekday.isError());

        var badLocation = NpcSchedule.CODEC.parse(JsonOps.INSTANCE, gson.fromJson("""
                {
                  "default_location": "   "
                }
                """, JsonObject.class));
        assertTrue(badLocation.isError());
    }

    @Test
    void loadsAllNineteenNpcSchedulesMatchingOriginalExpectations() throws Exception {
        Map<Identifier, Resource> entries = new LinkedHashMap<>();
        for (String name : SCHEDULED_NPC_IDS) {
            byte[] bytes = readClasspathResource("/data/harvestfestival/npcs/harvestfestival/" + name + ".json");
            entries.put(Identifier.parse("harvestfestival:npcs/harvestfestival/" + name + ".json"),
                    new Resource(null, () -> new ByteArrayInputStream(bytes)));
        }
        for (String unscheduled : List.of("goddess", "brandon")) {
            byte[] bytes = readClasspathResource("/data/harvestfestival/npcs/harvestfestival/" + unscheduled + ".json");
            entries.put(Identifier.parse("harvestfestival:npcs/harvestfestival/" + unscheduled + ".json"),
                    new Resource(null, () -> new ByteArrayInputStream(bytes)));
        }

        Map<Identifier, NpcDefinition> loaded = NpcRegistry.read(entries, msg -> fail("Unexpected warning: " + msg));
        assertEquals(19, loaded.size());

        assertTrue(loaded.get(Identifier.parse("harvestfestival:goddess")).schedule().isEmpty());
        assertTrue(loaded.get(Identifier.parse("harvestfestival:brandon")).schedule().isEmpty());

        for (String name : SCHEDULED_NPC_IDS) {
            NpcDefinition def = loaded.get(Identifier.fromNamespaceAndPath("harvestfestival", name));
            assertTrue(def.schedule().isPresent(), "Missing schedule for " + name);
            assertTrue(def.schedule().get().resolve(Season.SPRING, DayOfWeek.WEDNESDAY, 10000L).isPresent());
        }

        NpcSchedule yulif = loaded.get(Identifier.parse("harvestfestival:yulif")).schedule().orElseThrow();
        var yulifWork = yulif.resolve(Season.SPRING, DayOfWeek.SUNDAY, 9000L).orElseThrow();
        assertEquals("carpenter.door", yulifWork.location());
        assertEquals(1.0D, yulifWork.distance());
        assertEquals(3, yulifWork.updatesBeforeTeleport());

        NpcSchedule katlin = loaded.get(Identifier.parse("harvestfestival:katlin")).schedule().orElseThrow();
        assertEquals("church.pew.centre", katlin.resolve(Season.SPRING, DayOfWeek.SUNDAY, 7000L).orElseThrow().location());
        assertEquals("goddess.left", katlin.resolve(Season.SPRING, DayOfWeek.SATURDAY, 7000L).orElseThrow().location());
    }

    @Test
    void allScheduledEntriesUseReachableDailyTimesAndCandiceResolvesCleanly() throws Exception {
        Map<Identifier, Resource> entries = new LinkedHashMap<>();
        for (String name : SCHEDULED_NPC_IDS) {
            byte[] bytes = readClasspathResource("/data/harvestfestival/npcs/harvestfestival/" + name + ".json");
            entries.put(Identifier.parse("harvestfestival:npcs/harvestfestival/" + name + ".json"),
                    new Resource(null, () -> new ByteArrayInputStream(bytes)));
        }
        Map<Identifier, NpcDefinition> loaded = NpcRegistry.read(entries, msg -> fail("Unexpected warning: " + msg));

        for (String name : SCHEDULED_NPC_IDS) {
            NpcSchedule schedule = loaded.get(Identifier.fromNamespaceAndPath("harvestfestival", name))
                    .schedule().orElseThrow();
            for (NpcSchedule.Entry entry : schedule.entries()) {
                assertTrue(entry.time() >= 0L && entry.time() < CalendarDate.TICKS_PER_DAY,
                        "Unreachable schedule time " + entry.time() + " in " + name);
            }
        }

        NpcSchedule candice = loaded.get(Identifier.parse("harvestfestival:candice")).schedule().orElseThrow();
        assertEquals("market.customer", candice.resolve(Season.SPRING, DayOfWeek.SUNDAY, 23750L).orElseThrow().location());
        assertEquals("candice", candice.resolve(Season.SPRING, DayOfWeek.MONDAY, 0L).orElseThrow().location());
    }

    @Test
    void yulifAndAshleeTransitionAcrossDailyTimeMarkers() throws Exception {
        Map<Identifier, Resource> entries = new LinkedHashMap<>();
        for (String name : List.of("yulif", "ashlee")) {
            byte[] bytes = readClasspathResource("/data/harvestfestival/npcs/harvestfestival/" + name + ".json");
            entries.put(Identifier.parse("harvestfestival:npcs/harvestfestival/" + name + ".json"),
                    new Resource(null, () -> new ByteArrayInputStream(bytes)));
        }
        Map<Identifier, NpcDefinition> loaded = NpcRegistry.read(entries, msg -> fail("Unexpected warning: " + msg));

        NpcSchedule yulif = loaded.get(Identifier.parse("harvestfestival:yulif")).schedule().orElseThrow();
        assertEquals("carpenter.downstairs",
                yulif.resolve(Season.SPRING, DayOfWeek.SUNDAY, WorldCalendar.timeOfDay(18000L)).orElseThrow().location());
        assertEquals("carpenter.entrance",
                yulif.resolve(Season.SPRING, DayOfWeek.SUNDAY, WorldCalendar.timeOfDay(2000L)).orElseThrow().location());
        assertEquals("carpenter.door",
                yulif.resolve(Season.SPRING, DayOfWeek.SUNDAY, WorldCalendar.timeOfDay(3000L)).orElseThrow().location());
        assertEquals("carpenter.downstairs",
                yulif.resolve(Season.SPRING, DayOfWeek.SUNDAY, WorldCalendar.timeOfDay(11000L)).orElseThrow().location());
        assertEquals("carpenter.entrance",
                yulif.resolve(Season.SPRING, DayOfWeek.SUNDAY, WorldCalendar.timeOfDay(15000L)).orElseThrow().location());

        NpcSchedule ashlee = loaded.get(Identifier.parse("harvestfestival:ashlee")).schedule().orElseThrow();
        assertEquals("carpenter.entrance",
                ashlee.resolve(Season.SPRING, DayOfWeek.SUNDAY, WorldCalendar.timeOfDay(0L)).orElseThrow().location());
        assertEquals("church.right",
                ashlee.resolve(Season.SPRING, DayOfWeek.SUNDAY, WorldCalendar.timeOfDay(1500L)).orElseThrow().location());
        assertEquals("ashlee",
                ashlee.resolve(Season.SPRING, DayOfWeek.SUNDAY, WorldCalendar.timeOfDay(6000L)).orElseThrow().location());
        assertEquals("poultry.work",
                ashlee.resolve(Season.SPRING, DayOfWeek.MONDAY, WorldCalendar.timeOfDay(0L)).orElseThrow().location());
        assertEquals("market.front",
                ashlee.resolve(Season.SPRING, DayOfWeek.MONDAY, WorldCalendar.timeOfDay(7000L)).orElseThrow().location());
        assertEquals("park.bench",
                ashlee.resolve(Season.SPRING, DayOfWeek.MONDAY, WorldCalendar.timeOfDay(9000L)).orElseThrow().location());
        assertEquals("ashlee",
                ashlee.resolve(Season.SPRING, DayOfWeek.MONDAY, WorldCalendar.timeOfDay(12000L)).orElseThrow().location());
    }

    @Test
    void holidaySchedulesTakePrecedenceOverNormalScheduleAndFallbackWhenAbsent() throws Exception {
        var json = new Gson().fromJson("""
                {
                  "default_location": "home",
                  "entries": [
                    { "season": "spring", "weekday": "sunday", "time": 0, "location": "normal_bed" },
                    { "season": "spring", "weekday": "sunday", "time": 9000, "location": "normal_work" }
                  ],
                  "holiday_entries": [
                    { "festival": "harvestfestival:cooking", "time": 6000, "location": "park.centre", "distance": 1.5, "updates_before_teleport": 3 },
                    { "festival": "harvestfestival:cooking", "time": 18000, "location": "home" }
                  ]
                }
                """, JsonObject.class);

        NpcSchedule custom = NpcSchedule.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
        Identifier cooking = Identifier.parse("harvestfestival:cooking");
        Identifier harvest = Identifier.parse("harvestfestival:harvest");

        // Before first holiday time marker (6000), falls back to normal schedule
        assertEquals("normal_bed",
                custom.resolve(Season.SPRING, DayOfWeek.SUNDAY, 3000L, Optional.of(cooking)).orElseThrow().location());
        // During festival window, holiday overrides normal_work
        var holidaySpot = custom.resolve(Season.SPRING, DayOfWeek.SUNDAY, 10000L, Optional.of(cooking)).orElseThrow();
        assertEquals("park.centre", holidaySpot.location());
        assertEquals(1.5D, holidaySpot.distance());
        assertEquals(3, holidaySpot.updatesBeforeTeleport());
        // Festival without holiday entries falls back to normal schedule
        assertEquals("normal_work",
                custom.resolve(Season.SPRING, DayOfWeek.SUNDAY, 10000L, Optional.of(harvest)).orElseThrow().location());

        // Real 17 scheduled NPCs: validate reachable holiday times and key festival targets
        Map<Identifier, Resource> entries = new LinkedHashMap<>();
        for (String name : SCHEDULED_NPC_IDS) {
            byte[] bytes = readClasspathResource("/data/harvestfestival/npcs/harvestfestival/" + name + ".json");
            entries.put(Identifier.parse("harvestfestival:npcs/harvestfestival/" + name + ".json"),
                    new Resource(null, () -> new ByteArrayInputStream(bytes)));
        }
        Map<Identifier, NpcDefinition> loaded = NpcRegistry.read(entries, msg -> fail("Unexpected warning: " + msg));
        for (String name : SCHEDULED_NPC_IDS) {
            NpcSchedule schedule = loaded.get(Identifier.fromNamespaceAndPath("harvestfestival", name))
                    .schedule().orElseThrow();
            assertFalse(schedule.holidayEntries().isEmpty(), "Expected holiday_entries for " + name);
            for (NpcSchedule.HolidayEntry holiday : schedule.holidayEntries()) {
                assertTrue(holiday.time() >= 0L && holiday.time() < CalendarDate.TICKS_PER_DAY,
                        "Unreachable holiday schedule time " + holiday.time() + " in " + name);
            }
        }

        NpcSchedule yulif = loaded.get(Identifier.parse("harvestfestival:yulif")).schedule().orElseThrow();
        assertEquals("park.bench",
                yulif.resolve(Season.SPRING, DayOfWeek.MONDAY, 9000L, Optional.of(cooking)).orElseThrow().location());
        assertEquals("noodles",
                yulif.resolve(Season.WINTER, DayOfWeek.WEDNESDAY, 17000L,
                        Optional.of(Identifier.parse("harvestfestival:new_years_eve"))).orElseThrow().location());

        NpcSchedule daniel = loaded.get(Identifier.parse("harvestfestival:daniel")).schedule().orElseThrow();
        assertEquals("festival.sheep.danieru",
                daniel.resolve(Season.AUTUMN, DayOfWeek.FRIDAY, 6000L,
                        Optional.of(Identifier.parse("harvestfestival:sheep"))).orElseThrow().location());
        // Daniel has no cooking entries, so he falls back to normal schedule
        assertEquals("blacksmith.work",
                daniel.resolve(Season.SPRING, DayOfWeek.SUNDAY, 10000L, Optional.of(cooking)).orElseThrow().location());

        NpcSchedule girafi = loaded.get(Identifier.parse("harvestfestival:girafi")).schedule().orElseThrow();
        assertEquals("newyear.right",
                girafi.resolve(Season.SPRING, DayOfWeek.MONDAY, 11500L,
                        Optional.of(Identifier.parse("harvestfestival:new_years"))).orElseThrow().location());
        assertEquals("girafi",
                girafi.resolve(Season.WINTER, DayOfWeek.SUNDAY, 6000L,
                        Optional.of(Identifier.parse("harvestfestival:starry_night"))).orElseThrow().location());
    }
}
