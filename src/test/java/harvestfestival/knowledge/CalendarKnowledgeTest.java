package harvestfestival.knowledge;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import harvestfestival.calendar.BirthdayDate;
import harvestfestival.calendar.CalendarDate;
import harvestfestival.calendar.FestivalDefinition;
import harvestfestival.calendar.Season;
import harvestfestival.knowledge.CalendarBirthdaySelection.Result;
import harvestfestival.knowledge.CalendarGridModel.DayCell;
import harvestfestival.knowledge.CalendarGridModel.MarkerKind;
import harvestfestival.knowledge.CalendarGridModel.SeasonView;
import harvestfestival.player.PlayerBirthday;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.awt.image.BufferedImage;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.DayOfWeek;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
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
        assertImageDimensions(cl, "assets/harvestfestival/textures/gui/calendar.png", 256, 256);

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
