package harvestfestival.knowledge;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import harvestfestival.calendar.BirthdayDate;
import harvestfestival.calendar.CalendarDate;
import harvestfestival.calendar.FestivalDefinition;
import harvestfestival.calendar.Season;
import harvestfestival.knowledge.CalendarBirthdaySelection.Result;
import harvestfestival.knowledge.CalendarGridModel.CalendarMarker;
import harvestfestival.knowledge.CalendarGridModel.DayCell;
import harvestfestival.knowledge.CalendarGridModel.EventSlotStyle;
import harvestfestival.knowledge.CalendarGridModel.GridPage;
import harvestfestival.knowledge.CalendarGridModel.MarkerKind;
import harvestfestival.knowledge.CalendarGridModel.SeasonEvent;
import harvestfestival.knowledge.CalendarGridModel.SeasonView;
import harvestfestival.player.PlayerBirthday;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.awt.image.BufferedImage;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.DayOfWeek;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;
import javax.imageio.ImageIO;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.attachment.AttachmentHolder;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class CalendarKnowledgeTest {
    @TempDir
    Path directory;

    @Test
    void gridLayoutNavigationHighlightAndEventAggregation() {
        SeasonView springY1 = new SeasonView(Season.SPRING, 1L);
        assertFalse(springY1.canGoPrevious());
        assertEquals(springY1, springY1.previous());

        SeasonView summerY1 = springY1.next();
        assertEquals(new SeasonView(Season.SUMMER, 1L), summerY1);
        assertTrue(summerY1.canGoPrevious());
        assertEquals(springY1, summerY1.previous());

        SeasonView winterY1 = summerY1.next().next();
        assertEquals(new SeasonView(Season.WINTER, 1L), winterY1);
        SeasonView springY2 = winterY1.next();
        assertEquals(new SeasonView(Season.SPRING, 2L), springY2);
        assertEquals(winterY1, springY2.previous());

        // Spring Year 1 day 1 is Monday -> 5 rows; Autumn Year 2 day 1 (elapsedDays=180) is Saturday -> 6 rows.
        assertEquals(DayOfWeek.MONDAY, CalendarDate.of(1, Season.SPRING, 1L).weekday());
        assertEquals(5, CalendarGridModel.rowCount(Season.SPRING, 1L));
        assertEquals(DayOfWeek.SATURDAY, CalendarDate.of(1, Season.AUTUMN, 2L).weekday());
        assertEquals(6, CalendarGridModel.rowCount(Season.AUTUMN, 2L));

        assertEquals(0, CalendarGridModel.columnIndex(DayOfWeek.SUNDAY));
        assertEquals(1, CalendarGridModel.columnIndex(DayOfWeek.MONDAY));
        assertEquals(6, CalendarGridModel.columnIndex(DayOfWeek.SATURDAY));

        CalendarDate today = CalendarDate.of(14, Season.SPRING, 1L);
        List<FestivalDefinition> festivals = List.of(
                new FestivalDefinition(
                        Identifier.parse("harvestfestival:new_years"),
                        Season.SPRING,
                        1,
                        "harvestfestival.festival.new_years"),
                new FestivalDefinition(
                        Identifier.parse("harvestfestival:cooking"),
                        Season.SPRING,
                        22,
                        "harvestfestival.festival.cooking"));
        Map<Identifier, BirthdayDate> npcBirthdays = Map.of(
                Identifier.parse("harvestfestival:jade"), new BirthdayDate(Season.SPRING, 14),
                Identifier.parse("harvestfestival:goddess"), new BirthdayDate(Season.SPRING, 8),
                Identifier.parse("harvestfestival:npc/test_example"), new BirthdayDate(Season.SPRING, 15));
        Set<Identifier> metNpcs = Set.of(Identifier.parse("harvestfestival:jade"));

        CalendarSnapshot snapshot = CalendarSnapshot.build(
                today,
                Optional.of(new BirthdayDate(Season.SPRING, 14)),
                festivals,
                npcBirthdays,
                metNpcs::contains);

        assertFalse(snapshot.canChooseBirthday());
        assertEquals(1, snapshot.npcBirthdays().size());
        assertEquals(Identifier.parse("harvestfestival:jade"), snapshot.npcBirthdays().getFirst().npcId());
        assertEquals("harvestfestival.npc.jade.name", snapshot.npcBirthdays().getFirst().nameKey());

        List<DayCell> springCells = CalendarGridModel.buildMonth(springY1, snapshot);
        assertEquals(30, springCells.size());
        assertEquals(1, springCells.get(0).day());
        assertEquals(30, springCells.get(29).day());
        assertEquals(1, springCells.get(0).column());
        assertEquals(0, springCells.get(0).row());
        assertEquals(1, springCells.stream().filter(DayCell::isToday).count());

        // Same day in Year 2 must not be highlighted as today.
        List<DayCell> springY2Cells = CalendarGridModel.buildMonth(springY2, snapshot);
        assertEquals(0, springY2Cells.stream().filter(DayCell::isToday).count());

        // Day 1 has the New Year festival on its actual date (no +1 day shift).
        DayCell day1 = springCells.get(0);
        assertEquals(1, day1.markers().size());
        assertEquals(MarkerKind.FESTIVAL, day1.markers().getFirst().kind());
        assertEquals("harvestfestival.festival.new_years", day1.markers().getFirst().labelKey());

        // Day 14 combines today highlight, player birthday, and met NPC Jade's birthday.
        DayCell day14 = springCells.get(13);
        assertTrue(day14.isToday());
        assertEquals(
                List.of(MarkerKind.PLAYER_BIRTHDAY, MarkerKind.NPC_BIRTHDAY),
                day14.markers().stream().map(CalendarGridModel.CalendarMarker::kind).toList());

        // Day 8 (unmet Goddess) and day 15 (technical test_example) must have no markers.
        assertTrue(springCells.get(7).markers().isEmpty());
        assertTrue(springCells.get(14).markers().isEmpty());

        // Network round-trip and client dispatch hook for OpenCalendarPayload.
        ByteBuf buf = Unpooled.buffer();
        try {
            OpenCalendarPayload original = new OpenCalendarPayload(snapshot);
            OpenCalendarPayload.STREAM_CODEC.encode(buf, original);
            OpenCalendarPayload decoded = OpenCalendarPayload.STREAM_CODEC.decode(buf);
            assertEquals(original, decoded);
            assertEquals(0, buf.readableBytes());
        } finally {
            buf.release();
        }

        List<CalendarSnapshot> dispatched = new ArrayList<>();
        try {
            OpenCalendarPayload.setClientHandler(payload -> dispatched.add(payload.snapshot()));
            OpenCalendarPayload.dispatchClient(new OpenCalendarPayload(snapshot));
            assertEquals(List.of(snapshot), dispatched);
        } finally {
            OpenCalendarPayload.setClientHandler(null);
        }
    }

    @Test
    void birthdaySelectionValidatesAuthorizesAndPersistsOnceInPlayerBirthday() throws Exception {
        for (int seasonOrd : List.of(0, 3, -1, 4)) {
            for (int day : List.of(1, 30, 0, 31)) {
                ByteBuf buf = Unpooled.buffer();
                try {
                    ChooseBirthdayPayload original = new ChooseBirthdayPayload(seasonOrd, day);
                    ChooseBirthdayPayload.STREAM_CODEC.encode(buf, original);
                    ChooseBirthdayPayload decoded = ChooseBirthdayPayload.STREAM_CODEC.decode(buf);
                    assertEquals(original, decoded);
                    assertEquals(0, buf.readableBytes());
                } finally {
                    buf.release();
                }
            }
        }

        var owner = new SavedHolder();
        var other = new SavedHolder();

        // Authorization checks: null sender/target or cross-player target rejected.
        assertEquals(Result.UNAUTHORIZED, CalendarBirthdaySelection.applyToHolder(null, owner, 0, 10));
        assertEquals(Result.UNAUTHORIZED, CalendarBirthdaySelection.applyToHolder(owner, null, 0, 10));
        assertEquals(Result.UNAUTHORIZED, CalendarBirthdaySelection.applyToHolder(owner, other, 0, 10));
        assertEquals(Result.UNAUTHORIZED, CalendarBirthdaySelection.handleServer(null, new ChooseBirthdayPayload(0, 10)));
        assertTrue(PlayerBirthday.getFrom(owner).isEmpty());
        assertTrue(PlayerBirthday.getFrom(other).isEmpty());

        // Date validation checks: invalid season ordinal or day outside 1..30 rejected.
        assertEquals(Result.INVALID_DATE, CalendarBirthdaySelection.applyToHolder(owner, owner, -1, 10));
        assertEquals(Result.INVALID_DATE, CalendarBirthdaySelection.applyToHolder(owner, owner, 4, 10));
        assertEquals(Result.INVALID_DATE, CalendarBirthdaySelection.applyToHolder(owner, owner, 1, 0));
        assertEquals(Result.INVALID_DATE, CalendarBirthdaySelection.applyToHolder(owner, owner, 1, -5));
        assertEquals(Result.INVALID_DATE, CalendarBirthdaySelection.applyToHolder(owner, owner, 1, 31));
        assertTrue(PlayerBirthday.getFrom(owner).isEmpty());

        // First valid selection applies and persists into existing PlayerBirthday.BIRTHDAY attachment.
        BirthdayDate chosen = new BirthdayDate(Season.AUTUMN, 18);
        assertEquals(Result.APPLIED, CalendarBirthdaySelection.applyToHolder(owner, owner, Season.AUTUMN.ordinal(), 18));
        assertEquals(Optional.of(chosen), PlayerBirthday.getFrom(owner));
        assertTrue(PlayerBirthday.getFrom(other).isEmpty());

        // Survives compressed NBT save/load cycle.
        SavedHolder reloaded = reopen(owner);
        assertEquals(Optional.of(chosen), PlayerBirthday.getFrom(reloaded));

        // Second attempt via calendar UI cannot overwrite an already defined birthday.
        assertEquals(Result.ALREADY_DEFINED, CalendarBirthdaySelection.applyToHolder(reloaded, reloaded, Season.WINTER.ordinal(), 5));
        assertEquals(Optional.of(chosen), PlayerBirthday.getFrom(reloaded));

        // After administrative clear (/hf birthday clear), choosing again is allowed.
        PlayerBirthday.clearOn(reloaded);
        assertTrue(PlayerBirthday.getFrom(reloaded).isEmpty());
        assertEquals(Result.APPLIED, CalendarBirthdaySelection.applyToHolder(reloaded, reloaded, Season.WINTER.ordinal(), 5));
        assertEquals(Optional.of(new BirthdayDate(Season.WINTER, 5)), PlayerBirthday.getFrom(reloaded));
    }

    @Test
    void bundledResourcesTexturesShapesAndTranslationsAreValid() throws Exception {
        ClassLoader cl = CalendarKnowledgeTest.class.getClassLoader();

        assertImageDimensions(cl, "assets/harvestfestival/textures/block/calendar.png", 16, 16);
        assertImageDimensions(cl, "assets/harvestfestival/textures/item/calendar.png", 16, 16);
        assertNull(cl.getResource("assets/harvestfestival/textures/gui/calendar.png"),
                "Legacy textures/gui/calendar.png must be removed");

        // Blockstate variants and rotations match 26.2 clockwise Y rotation for Z=0..2 south-facing model.
        JsonObject blockstate = readJson(cl, "assets/harvestfestival/blockstates/calendar.json");
        JsonObject variants = blockstate.getAsJsonObject("variants");
        assertEquals(0, variants.getAsJsonObject("facing=south").has("y")
                ? variants.getAsJsonObject("facing=south").get("y").getAsInt() : 0);
        assertEquals(90, variants.getAsJsonObject("facing=west").get("y").getAsInt());
        assertEquals(180, variants.getAsJsonObject("facing=north").get("y").getAsInt());
        assertEquals(270, variants.getAsJsonObject("facing=east").get("y").getAsInt());

        JsonObject blockModel = readJson(cl, "assets/harvestfestival/models/block/calendar.json");
        assertEquals("harvestfestival:block/calendar", blockModel.getAsJsonObject("textures").get("texture").getAsString());

        JsonObject itemModel = readJson(cl, "assets/harvestfestival/models/item/calendar.json");
        assertEquals("harvestfestival:item/calendar", itemModel.getAsJsonObject("textures").get("layer0").getAsString());

        JsonObject itemDefinition = readJson(cl, "assets/harvestfestival/items/calendar.json");
        assertEquals("harvestfestival:item/calendar", itemDefinition.getAsJsonObject("model").get("model").getAsString());

        JsonObject lootTable = readJson(cl, "data/harvestfestival/loot_table/blocks/calendar.json");
        assertEquals("minecraft:block", lootTable.get("type").getAsString());
        JsonObject firstEntry = lootTable.getAsJsonArray("pools").get(0).getAsJsonObject()
                .getAsJsonArray("entries").get(0).getAsJsonObject();
        assertEquals("harvestfestival:calendar", firstEntry.get("name").getAsString());

        assertTagContains(cl, "data/harvestfestival/tags/block/calendars.json", "harvestfestival:calendar");
        assertTagContains(cl, "data/harvestfestival/tags/block/calendar_invalid_neighbors.json", "minecraft:cactus");
        assertTagContains(cl, "data/harvestfestival/tags/item/calendars.json", "harvestfestival:calendar");
        assertTagContains(cl, "data/harvestfestival/tags/item/gifts/blacklist.json", "#harvestfestival:calendars");

        // Block shapes match original BlockCalendar AABBs and collision shape is empty.
        assertEquals(new AABB(0.0, 0.07125, 0.875, 1.0, 0.94125, 1.0), CalendarBlock.shapeFor(Direction.NORTH).bounds());
        assertEquals(new AABB(0.0, 0.07125, 0.0, 1.0, 0.94125, 0.125), CalendarBlock.shapeFor(Direction.SOUTH).bounds());
        assertEquals(new AABB(0.875, 0.07125, 0.0, 1.0, 0.94125, 1.0), CalendarBlock.shapeFor(Direction.WEST).bounds());
        assertEquals(new AABB(0.0, 0.07125, 0.0, 0.125, 0.94125, 1.0), CalendarBlock.shapeFor(Direction.EAST).bounds());
        assertTrue(KnowledgeContent.CALENDAR.get().defaultBlockState()
                .getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).isEmpty());
        assertNotNull(BoundingBox.infinite()); // ensure block/item registration resolved cleanly
        assertSame(KnowledgeContent.CALENDAR.get(), KnowledgeContent.CALENDAR_ITEM.get().getBlock());

        List<String> requiredKeys = List.of(
                "block.harvestfestival.calendar",
                "item.harvestfestival.calendar",
                "harvestfestival.calendar.sun",
                "harvestfestival.calendar.mon",
                "harvestfestival.calendar.tue",
                "harvestfestival.calendar.wed",
                "harvestfestival.calendar.thu",
                "harvestfestival.calendar.fri",
                "harvestfestival.calendar.sat",
                "harvestfestival.calendar.header",
                "harvestfestival.calendar.previous",
                "harvestfestival.calendar.next",
                "harvestfestival.calendar.tooltip.date",
                "harvestfestival.calendar.tooltip.today",
                "harvestfestival.calendar.tooltip.player_birthday",
                "harvestfestival.npc.tooltip.birthday",
                "harvestfestival.calendar.tooltip.select_birthday",
                "harvestfestival.calendar.birthday.select_prompt",
                "harvestfestival.calendar.birthday.confirm",
                "harvestfestival.calendar.birthday.current");
        for (String langFile : List.of("assets/harvestfestival/lang/en_us.json", "assets/harvestfestival/lang/pt_br.json")) {
            JsonObject lang = readJson(cl, langFile);
            for (String key : requiredKeys) {
                assertTrue(lang.has(key), "Missing translation key " + key + " in " + langFile);
                assertFalse(lang.get(key).getAsString().isBlank(), "Blank translation key " + key + " in " + langFile);
            }
        }
    }

    @Test
    void modularCalendarUiEventsStylesSpritesAndTranslationsAreValid() throws Exception {
        ClassLoader cl = CalendarKnowledgeTest.class.getClassLoader();

        // Ensure migrated source folder was removed so no duplicate assets remain in the JAR.
        assertNull(cl.getResource("assets/harvestfestival/new_sprites/new_sprites_calendar/SPRITES_MANIFEST.md"),
                "new_sprites_calendar must be removed after migration");

        // Validate slot styles, badges, and icons for all 8 existing festivals, birthdays, and fallback.
        Map<String, EventSlotStyle> expectedFestivalStyles = Map.of(
                "new_years", EventSlotStyle.FLOWER,
                "sheep", EventSlotStyle.FLOWER,
                "cooking", EventSlotStyle.HARVEST,
                "chicken", EventSlotStyle.HARVEST,
                "harvest", EventSlotStyle.HARVEST,
                "cow", EventSlotStyle.FISH,
                "starry_night", EventSlotStyle.WINTER,
                "new_years_eve", EventSlotStyle.WINTER);
        for (var entry : expectedFestivalStyles.entrySet()) {
            CalendarMarker marker = new CalendarMarker(
                    MarkerKind.FESTIVAL,
                    Identifier.parse("harvestfestival:" + entry.getKey()),
                    "harvestfestival.festival." + entry.getKey());
            assertEquals(entry.getValue(), CalendarGridModel.slotStyleFor(marker));
            String badge = CalendarGridModel.badgeNameFor(marker);
            String icon = CalendarGridModel.iconNameFor(marker);
            assertImageDimensions(cl, "assets/harvestfestival/textures/gui/sprites/calendar/badges/" + badge + ".png", 9, 9);
            assertImageDimensions(cl, "assets/harvestfestival/textures/gui/sprites/calendar/icons/" + icon + ".png", 16, 16);
        }

        CalendarMarker unknownFestival = new CalendarMarker(
                MarkerKind.FESTIVAL, Identifier.parse("harvestfestival:custom_fest"), "harvestfestival.festival.custom");
        assertEquals(EventSlotStyle.FLOWER, CalendarGridModel.slotStyleFor(unknownFestival));
        assertEquals("badge_flower", CalendarGridModel.badgeNameFor(unknownFestival));
        assertEquals("icon_flower", CalendarGridModel.iconNameFor(unknownFestival));

        CalendarMarker playerBday = new CalendarMarker(
                MarkerKind.PLAYER_BIRTHDAY, null, "harvestfestival.calendar.tooltip.player_birthday");
        CalendarMarker npcBday = new CalendarMarker(
                MarkerKind.NPC_BIRTHDAY, Identifier.parse("harvestfestival:jade"), "harvestfestival.npc.jade.name");
        assertEquals(EventSlotStyle.BIRTHDAY, CalendarGridModel.slotStyleFor(playerBday));
        assertEquals(EventSlotStyle.BIRTHDAY, CalendarGridModel.slotStyleFor(npcBday));
        assertEquals("badge_player_birthday", CalendarGridModel.badgeNameFor(playerBday));
        assertEquals("icon_player_birthday", CalendarGridModel.iconNameFor(playerBday));
        assertEquals("badge_birthday", CalendarGridModel.badgeNameFor(npcBday));
        assertEquals("icon_birthday", CalendarGridModel.iconNameFor(npcBday));

        // Verify season events aggregation, ordering (day asc, priority: FESTIVAL -> PLAYER_BIRTHDAY -> NPC_BIRTHDAY), and tooltip gating.
        CalendarSnapshot snapshot = CalendarSnapshot.build(
                CalendarDate.of(1, Season.SPRING, 1L),
                Optional.of(new BirthdayDate(Season.SPRING, 14)),
                List.of(
                        new FestivalDefinition(Identifier.parse("harvestfestival:cooking"), Season.SPRING, 22, "harvestfestival.festival.cooking"),
                        new FestivalDefinition(Identifier.parse("harvestfestival:new_years"), Season.SPRING, 1, "harvestfestival.festival.new_years"),
                        new FestivalDefinition(Identifier.parse("harvestfestival:harvest"), Season.AUTUMN, 9, "harvestfestival.festival.harvest")),
                Map.of(
                        Identifier.parse("harvestfestival:jade"), new BirthdayDate(Season.SPRING, 14),
                        Identifier.parse("harvestfestival:yulif"), new BirthdayDate(Season.SPRING, 1)),
                id -> true);

        SeasonView springY1 = new SeasonView(Season.SPRING, 1L);
        List<DayCell> cells = CalendarGridModel.buildMonth(springY1, snapshot);
        assertTrue(CalendarGridModel.hasTooltip(cells.get(0)));
        assertFalse(CalendarGridModel.hasTooltip(cells.get(1)));
        assertEquals(MarkerKind.FESTIVAL, CalendarGridModel.primaryMarker(cells.get(0)).orElseThrow().kind());
        assertEquals(MarkerKind.PLAYER_BIRTHDAY, CalendarGridModel.primaryMarker(cells.get(13)).orElseThrow().kind());

        List<SeasonEvent> springEvents = CalendarGridModel.collectSeasonEvents(springY1, snapshot);
        assertEquals(5, springEvents.size());
        assertEquals(1, springEvents.get(0).day());
        assertEquals(MarkerKind.FESTIVAL, springEvents.get(0).marker().kind());
        assertEquals(1, springEvents.get(1).day());
        assertEquals(MarkerKind.NPC_BIRTHDAY, springEvents.get(1).marker().kind());
        assertEquals(14, springEvents.get(2).day());
        assertEquals(MarkerKind.PLAYER_BIRTHDAY, springEvents.get(2).marker().kind());
        assertEquals(14, springEvents.get(3).day());
        assertEquals(MarkerKind.NPC_BIRTHDAY, springEvents.get(3).marker().kind());
        assertEquals(22, springEvents.get(4).day());
        assertEquals(MarkerKind.FESTIVAL, springEvents.get(4).marker().kind());

        // Variable days_per_season (60 and 300) propagate through snapshot codec and grid model.
        for (int dps : new int[]{60, 300}) {
            CalendarDate varToday = CalendarDate.of(dps - 5, Season.SPRING, 1L, dps);
            CalendarSnapshot varSnapshot = CalendarSnapshot.build(
                    varToday,
                    Optional.of(new BirthdayDate(Season.SPRING, 14)),
                    List.of(new FestivalDefinition(Identifier.parse("harvestfestival:new_years"),
                            Season.SPRING, 1, "harvestfestival.festival.new_years")),
                    Map.of(),
                    id -> false);
            ByteBuf buf = Unpooled.buffer();
            try {
                CalendarSnapshot.STREAM_CODEC.encode(buf, varSnapshot);
                CalendarSnapshot decoded = CalendarSnapshot.STREAM_CODEC.decode(buf);
                assertEquals(varSnapshot, decoded);
                assertEquals(dps, decoded.currentDate().daysPerSeason());
                assertEquals(0, buf.readableBytes());
            } finally {
                buf.release();
            }
            List<DayCell> varCells = CalendarGridModel.buildMonth(new SeasonView(Season.SPRING, 1L), varSnapshot);
            assertEquals(dps, varCells.size());
            assertEquals(dps, varCells.getLast().day());
            assertEquals(CalendarGridModel.rowCount(Season.SPRING, 1L, dps), varCells.getLast().row() + 1);
            assertEquals(1, varCells.stream().filter(DayCell::isToday).count());
            assertTrue(varCells.get(dps - 6).isToday());

            CalendarSnapshot winterSnapshot = CalendarSnapshot.build(
                    CalendarDate.of(1, Season.WINTER, 1L, dps),
                    Optional.of(new BirthdayDate(Season.WINTER, 30)),
                    List.of(new FestivalDefinition(Identifier.parse("harvestfestival:new_years_eve"),
                            Season.WINTER, 30, "harvestfestival.festival.new_years_eve")),
                    Map.of(Identifier.parse("harvestfestival:jade"), new BirthdayDate(Season.WINTER, 14)),
                    id -> true);
            List<DayCell> winterCells = CalendarGridModel.buildMonth(new SeasonView(Season.WINTER, 1L), winterSnapshot);
            assertEquals(List.of(MarkerKind.PLAYER_BIRTHDAY, MarkerKind.FESTIVAL),
                    winterCells.get(dps - 1).markers().stream().map(CalendarMarker::kind).toList());
            assertEquals(MarkerKind.FESTIVAL, CalendarGridModel.primaryMarker(winterCells.get(dps - 1)).orElseThrow().kind());
            assertTrue(winterCells.get(29).markers().isEmpty());
            int jadeDay = CalendarDate.scaleDay(14, dps);
            assertEquals(List.of(MarkerKind.NPC_BIRTHDAY),
                    winterCells.get(jadeDay - 1).markers().stream().map(CalendarMarker::kind).toList());
        }

        // Validate modular structural sprites + nine_slice mcmeta files, tracking every active sprite.
        String base = "assets/harvestfestival/textures/gui/sprites/calendar/";
        Set<String> expectedPngs = new TreeSet<>();
        for (String name : List.of("panel_frame", "title_plaque", "season_pill", "calendar_box",
                "sidebar_card", "sidebar_header", "btn_wood", "btn_wood_hover", "btn_wood_disabled")) {
            assertNotNull(cl.getResource(base + name + ".png"), "Missing sprite " + name);
            assertNotNull(cl.getResource(base + name + ".png.mcmeta"), "Missing mcmeta for " + name);
            expectedPngs.add(name + ".png");
        }
        for (String name : List.of("arrow_left", "arrow_left_highlighted", "arrow_left_disabled",
                "arrow_right", "arrow_right_highlighted", "arrow_right_disabled",
                "btn_close", "btn_close_highlighted")) {
            assertImageDimensions(cl, base + name + ".png", 16, 16);
            expectedPngs.add(name + ".png");
        }
        for (String slot : List.of("day_slot", "day_slot_empty", "day_slot_hover", "day_slot_today",
                "day_slot_event_flower", "day_slot_event_fish", "day_slot_event_harvest",
                "day_slot_event_winter", "day_slot_event_birthday")) {
            if (slot.equals("day_slot_event_fish")) {
                assertImageDimensions(cl, base + "slots/" + slot + ".png", 17, 18);
                JsonObject mcmeta = readJson(cl, base + "slots/" + slot + ".png.mcmeta");
                JsonObject scaling = mcmeta.getAsJsonObject("gui").getAsJsonObject("scaling");
                assertEquals(17, scaling.get("width").getAsInt());
                assertEquals(18, scaling.get("height").getAsInt());
            } else {
                assertImageDimensions(cl, base + "slots/" + slot + ".png", 24, 24);
                assertNotNull(cl.getResource(base + "slots/" + slot + ".png.mcmeta"), "Missing mcmeta for slot " + slot);
            }
            expectedPngs.add("slots/" + slot + ".png");
        }

        // Validate all 12 active badges (9x9) and all 11 active icons (16x16).
        for (String badge : List.of("today_star", "badge_birthday", "badge_player_birthday", "badge_new_years",
                "badge_cooking", "badge_chicken", "badge_cow", "badge_harvest", "badge_sheep",
                "badge_winter", "badge_new_years_eve", "badge_flower")) {
            assertImageDimensions(cl, base + "badges/" + badge + ".png", 9, 9);
            expectedPngs.add("badges/" + badge + ".png");
        }
        for (String icon : List.of("icon_birthday", "icon_player_birthday", "icon_new_years", "icon_cooking",
                "icon_chicken", "icon_cow", "icon_harvest", "icon_sheep", "icon_winter",
                "icon_new_years_eve", "icon_flower")) {
            assertImageDimensions(cl, base + "icons/" + icon + ".png", 16, 16);
            expectedPngs.add("icons/" + icon + ".png");
        }

        // Verify relocated orphan sprites are absent from the JAR/classpath.
        assertNull(cl.getResource(base + "badges/badge_fish.png"), "Orphan badge_fish.png must not remain in resources");
        assertNull(cl.getResource(base + "icons/icon_fish.png"), "Orphan icon_fish.png must not remain in resources");
        assertNull(cl.getResource(base + "icons/icon_sun.png"), "Orphan icon_sun.png must not remain in resources");

        // Validate all 28 active seasonal overlays (1:1 botanical composites) and verify removed edges are absent.
        // Unused source parts were moved to ui-staging/calendar_parts/ in Fatia 45.1 / 53-A.
        for (Season season : Season.values()) {
            String rel = "seasons/" + season.serializedName() + "/";
            String s = base + rel;
            assertImageDimensions(cl, s + "corner_tl.png", 64, 48);
            assertImageDimensions(cl, s + "corner_tr.png", 64, 48);
            assertImageDimensions(cl, s + "corner_bl.png", 64, 44);
            assertImageDimensions(cl, s + "corner_br.png", 72, 48);
            assertImageDimensions(cl, s + "pill_accent_left.png", 18, 20);
            assertImageDimensions(cl, s + "pill_accent_right.png", 18, 20);
            assertImageDimensions(cl, s + "edge_top.png", 64, 22);
            expectedPngs.add(rel + "corner_tl.png");
            expectedPngs.add(rel + "corner_tr.png");
            expectedPngs.add(rel + "corner_bl.png");
            expectedPngs.add(rel + "corner_br.png");
            expectedPngs.add(rel + "pill_accent_left.png");
            expectedPngs.add(rel + "pill_accent_right.png");
            expectedPngs.add(rel + "edge_top.png");
            for (String removedEdge : List.of("edge_left.png", "edge_right.png", "edge_bottom.png")) {
                assertNull(cl.getResource(s + removedEdge), "Removed edge sprite must not exist: " + s + removedEdge);
            }
        }

        // Verify sprites/calendar contains strictly the active sprites (zero orphans left behind).
        Path calendarSpritesDir = findResourceDirectory("src/main/resources/" + base);
        Set<String> actualPngs = new TreeSet<>();
        try (Stream<Path> walk = Files.walk(calendarSpritesDir)) {
            walk.filter(Files::isRegularFile)
                    .filter(p -> p.toString().endsWith(".png"))
                    .forEach(p -> actualPngs.add(calendarSpritesDir.relativize(p).toString().replace('\\', '/')));
        }
        assertEquals(expectedPngs, actualPngs, "Calendar sprites directory must match exact active sprite set");

        // Validate ping-pong marquee scrolling helper for long event labels.
        assertEquals(0, CalendarGridModel.marqueeOffset(60, 80, 0.0));
        assertEquals(0, CalendarGridModel.marqueeOffset(60, 80, 2.5));
        assertEquals(0, CalendarGridModel.marqueeOffset(120, 80, 0.5)); // initial pause
        int midScroll = CalendarGridModel.marqueeOffset(120, 80, 1.4 + 0.9);
        assertTrue(midScroll > 0 && midScroll < 40, "Expected mid-scroll offset in (0,40), got " + midScroll);
        assertEquals(40, CalendarGridModel.marqueeOffset(120, 80, 1.4 + 2.0)); // end pause
        int backScroll = CalendarGridModel.marqueeOffset(120, 80, 1.4 + (40.0 / 22.0) + 1.4 + 0.9);
        assertTrue(backScroll > 0 && backScroll < 40, "Expected return-scroll offset in (0,40), got " + backScroll);

        List<String> newUiKeys = List.of(
                "harvestfestival.calendar.season_header",
                "harvestfestival.calendar.sidebar_title",
                "harvestfestival.calendar.sidebar_empty",
                "harvestfestival.calendar.event_day",
                "harvestfestival.calendar.close",
                "harvestfestival.calendar.page.previous",
                "harvestfestival.calendar.page.next",
                "harvestfestival.calendar.page_indicator",
                "harvestfestival.calendar.page_indicator_single",
                "harvestfestival.calendar.tooltip.event_header");
        JsonObject enLang = readJson(cl, "assets/harvestfestival/lang/en_us.json");
        JsonObject ptLang = readJson(cl, "assets/harvestfestival/lang/pt_br.json");
        for (String langFile : List.of("assets/harvestfestival/lang/en_us.json", "assets/harvestfestival/lang/pt_br.json")) {
            JsonObject lang = langFile.endsWith("en_us.json") ? enLang : ptLang;
            for (String key : newUiKeys) {
                assertTrue(lang.has(key), "Missing translation key " + key + " in " + langFile);
                assertFalse(lang.get(key).getAsString().isBlank(), "Blank translation key " + key + " in " + langFile);
            }
        }
        Set<String> enCalendarKeys = new TreeSet<>();
        enLang.keySet().stream().filter(k -> k.startsWith("harvestfestival.calendar.")).forEach(enCalendarKeys::add);
        Set<String> ptCalendarKeys = new TreeSet<>();
        ptLang.keySet().stream().filter(k -> k.startsWith("harvestfestival.calendar.")).forEach(ptCalendarKeys::add);
        assertEquals(enCalendarKeys, ptCalendarKeys, "Calendar translation keys must match between en_us.json and pt_br.json");
    }

    @Test
    void paginationCoversAllDaysPreservesWeekdaysAndLinksSidebarEvents() {
        for (int dps : new int[]{30, 31, 36, 37, 60, 90, 300, 3000}) {
            SeasonView view = new SeasonView(Season.SPRING, 1L);
            Set<Integer> seenStartColumns = new HashSet<>();
            for (int step = 0; step < 7; step++) {
                CalendarDate firstDay = CalendarDate.of(1, view.season(), view.year(), dps);
                int startCol = CalendarGridModel.columnIndex(firstDay.weekday());
                seenStartColumns.add(startCol);

                CalendarSnapshot snapshot = CalendarSnapshot.build(
                        firstDay, Optional.empty(), List.of(), Map.of(), id -> false);
                int expectedPages = CalendarGridModel.pageCount(view.season(), view.year(), dps);
                int totalRows = CalendarGridModel.rowCount(view.season(), view.year(), dps);

                if (dps <= 36) {
                    assertEquals(1, expectedPages, "dps=" + dps + " startCol=" + startCol);
                } else if (dps == 37) {
                    int expected37 = startCol == 6 ? 2 : 1;
                    assertEquals(expected37, expectedPages, "dps=37 startCol=" + startCol);
                }

                List<Integer> seenDays = new ArrayList<>(dps);
                for (int p = 0; p < expectedPages; p++) {
                    GridPage page = CalendarGridModel.buildPage(view, snapshot, p);
                    assertEquals(p, page.pageIndex());
                    assertEquals(expectedPages, page.pageCount());
                    assertEquals(expectedPages > 1, page.isPaginated());
                    assertEquals(p > 0, page.hasPrevious());
                    assertEquals(p + 1 < expectedPages, page.hasNext());
                    assertFalse(page.cells().isEmpty());
                    assertEquals(page.cells().getFirst().day(), page.firstDay());
                    assertEquals(page.cells().getLast().day(), page.lastDay());
                    assertTrue(page.rowCount() >= 1 && page.rowCount() <= CalendarGridModel.MAX_ROWS_PER_PAGE);
                    assertEquals(expectedPages > 1 ? CalendarGridModel.MAX_ROWS_PER_PAGE : totalRows, page.visibleRows());

                    if (dps == 37 && startCol == 6) {
                        if (p == 0) {
                            assertEquals(1, page.firstDay());
                            assertEquals(36, page.lastDay());
                            assertEquals(6, page.rowCount());
                        } else {
                            assertEquals(37, page.firstDay());
                            assertEquals(37, page.lastDay());
                            assertEquals(1, page.cells().size());
                            assertEquals(0, page.cells().getFirst().column());
                            assertEquals(0, page.cells().getFirst().row());
                            assertEquals(6, page.visibleRows());
                        }
                    }

                    for (DayCell cell : page.cells()) {
                        assertTrue(cell.row() >= 0 && cell.row() < CalendarGridModel.MAX_ROWS_PER_PAGE);
                        assertEquals(CalendarGridModel.columnIndex(cell.date().weekday()), cell.column());
                        seenDays.add(cell.day());
                    }
                }

                assertEquals(dps, seenDays.size(), "dps=" + dps + " startCol=" + startCol);
                for (int d = 1; d <= dps; d++) {
                    assertEquals(d, seenDays.get(d - 1), "Gap or duplicate at day " + d + " for dps=" + dps);
                }

                List<DayCell> monthCells = CalendarGridModel.buildMonth(view, snapshot);
                assertEquals(0, CalendarGridModel.slicePage(monthCells, totalRows, -1).pageIndex());
                assertEquals(expectedPages - 1, CalendarGridModel.slicePage(monthCells, totalRows, expectedPages + 5).pageIndex());

                view = view.next();
            }
            assertEquals(7, seenStartColumns.size(), "Expected all 7 start columns for dps=" + dps);
        }

        // Initial page opens on today's page for current season and page 0 for other seasons or years.
        for (int dps : new int[]{90, 3000}) {
            for (int todayDay : new int[]{1, dps / 2, dps}) {
                CalendarDate today = CalendarDate.of(todayDay, Season.SUMMER, 2L, dps);
                SeasonView currentView = SeasonView.ofDate(today);
                int initPage = CalendarGridModel.initialPage(currentView, today);
                assertEquals(CalendarGridModel.pageForDay(Season.SUMMER, 2L, dps, todayDay), initPage);

                CalendarSnapshot snap = CalendarSnapshot.build(today, Optional.empty(), List.of(), Map.of(), id -> false);
                GridPage page = CalendarGridModel.buildPage(currentView, snap, initPage);
                assertEquals(1, page.cells().stream().filter(DayCell::isToday).count());
                assertEquals(todayDay, page.cells().stream().filter(DayCell::isToday).findFirst().orElseThrow().day());

                assertEquals(0, CalendarGridModel.initialPage(currentView.next(), today));
                assertEquals(0, CalendarGridModel.initialPage(new SeasonView(Season.SUMMER, 3L), today));
            }
        }

        // Sidebar event click resolves the exact page containing the event day and marker.
        List<FestivalDefinition> festivals = List.of(
                new FestivalDefinition(Identifier.parse("harvestfestival:new_years"), Season.SPRING, 1, "harvestfestival.festival.new_years"),
                new FestivalDefinition(Identifier.parse("harvestfestival:cooking"), Season.SPRING, 22, "harvestfestival.festival.cooking"));
        Map<Identifier, BirthdayDate> npcBirthdays = Map.of(
                Identifier.parse("harvestfestival:jade"), new BirthdayDate(Season.SPRING, 30));
        for (int dps : new int[]{30, 90, 300, 3000}) {
            CalendarDate today = CalendarDate.of(1, Season.SPRING, 1L, dps);
            CalendarSnapshot snap = CalendarSnapshot.build(
                    today,
                    Optional.of(new BirthdayDate(Season.SPRING, 14)),
                    festivals,
                    npcBirthdays,
                    id -> true);
            SeasonView spring = SeasonView.ofDate(today);
            List<SeasonEvent> events = CalendarGridModel.collectSeasonEvents(spring, snap);
            assertEquals(4, events.size());
            for (SeasonEvent event : events) {
                int targetPage = CalendarGridModel.pageForDay(spring.season(), spring.year(), dps, event.day());
                GridPage page = CalendarGridModel.buildPage(spring, snap, targetPage);
                DayCell matched = page.cells().stream()
                        .filter(c -> c.day() == event.day())
                        .findFirst()
                        .orElseThrow(() -> new AssertionError("Event day " + event.day() + " missing on page " + targetPage));
                assertTrue(matched.markers().contains(event.marker()));
                assertEquals(CalendarGridModel.columnIndex(matched.date().weekday()), matched.column());
            }
        }
    }

    private static Path findResourceDirectory(String relativePath) {
        Path dir = Path.of("").toAbsolutePath().normalize();
        while (dir != null) {
            Path candidate = dir.resolve(relativePath);
            if (Files.isDirectory(candidate)) {
                return candidate;
            }
            dir = dir.getParent();
        }
        fail("Could not locate resource directory " + relativePath + " from " + Path.of("").toAbsolutePath());
        return null;
    }

    private static void assertImageDimensions(ClassLoader cl, String path, int width, int height) throws Exception {
        try (var stream = cl.getResourceAsStream(path)) {
            assertNotNull(stream, "Missing texture: " + path);
            BufferedImage image = ImageIO.read(stream);
            assertNotNull(image, "Unreadable texture: " + path);
            assertEquals(width, image.getWidth(), "Unexpected width for " + path);
            assertEquals(height, image.getHeight(), "Unexpected height for " + path);
        }
    }

    private static JsonObject readJson(ClassLoader cl, String path) throws Exception {
        try (var stream = cl.getResourceAsStream(path)) {
            assertNotNull(stream, "Missing resource: " + path);
            return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    private static void assertTagContains(ClassLoader cl, String path, String expected) throws Exception {
        JsonObject tag = readJson(cl, path);
        JsonArray values = tag.getAsJsonArray("values");
        List<String> entries = new ArrayList<>();
        values.forEach(element -> entries.add(element.getAsString()));
        assertTrue(entries.contains(expected), "Expected " + expected + " in " + path);
    }

    private SavedHolder reopen(SavedHolder holder) throws Exception {
        var file = directory.resolve("calendar-birthday.dat");
        NbtIo.writeCompressed(holder.save(), file);
        var loaded = new SavedHolder();
        loaded.load(NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap()));
        return loaded;
    }

    private static final class SavedHolder extends AttachmentHolder {
        CompoundTag save() {
            var output = TagValueOutput.createWithoutContext(ProblemReporter.DISCARDING);
            serializeAttachments(output);
            return output.buildResult();
        }

        void load(CompoundTag tag) {
            deserializeAttachments(TagValueInput.create(ProblemReporter.DISCARDING,
                    HolderLookup.Provider.create(Stream.empty()), tag));
        }
    }
}
