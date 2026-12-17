package harvestfestival.calendar;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CalendarHudTest {
    @Test
    void formats24hAnd12hTimesAcrossAllBoundaries() {
        assertEquals("00:00", CalendarHudFormat.formatTime(0L, true));
        assertEquals("12:00AM", CalendarHudFormat.formatTime(0L, false));

        assertEquals("00:30", CalendarHudFormat.formatTime(500L, true));
        assertEquals("12:30AM", CalendarHudFormat.formatTime(500L, false));

        assertEquals("06:00", CalendarHudFormat.formatTime(6000L, true));
        assertEquals("06:00AM", CalendarHudFormat.formatTime(6000L, false));

        assertEquals("11:59", CalendarHudFormat.formatTime(11999L, true));
        assertEquals("11:59AM", CalendarHudFormat.formatTime(11999L, false));

        assertEquals("12:00", CalendarHudFormat.formatTime(12000L, true));
        assertEquals("12:00PM", CalendarHudFormat.formatTime(12000L, false));

        assertEquals("13:15", CalendarHudFormat.formatTime(13250L, true));
        assertEquals("01:15PM", CalendarHudFormat.formatTime(13250L, false));

        assertEquals("23:59", CalendarHudFormat.formatTime(23999L, true));
        assertEquals("11:59PM", CalendarHudFormat.formatTime(23999L, false));

        assertEquals("18:00", CalendarHudFormat.formatTime(-6000L, true));
        assertEquals("06:00PM", CalendarHudFormat.formatTime(42000L, false));
    }

    @Test
    void formatsGoldBalancesDimensionsSeasonTexturesAndComponents() throws Exception {
        assertEquals("0", CalendarHudFormat.formatGold(0L));
        assertEquals("500", CalendarHudFormat.formatGold(500L));
        assertEquals("1,000", CalendarHudFormat.formatGold(1000L));
        assertEquals("-1,250", CalendarHudFormat.formatGold(-1250L));
        assertEquals("1,234,567,890", CalendarHudFormat.formatGold(1_234_567_890L));

        assertTrue(CalendarHudFormat.isDateHudVisible(Level.OVERWORLD));
        ResourceKey<Level> customDim = ResourceKey.create(
                net.minecraft.core.registries.Registries.DIMENSION,
                Identifier.parse("harvestfestival:farm_test")
        );
        assertTrue(CalendarHudFormat.isDateHudVisible(customDim));
        assertFalse(CalendarHudFormat.isDateHudVisible(Level.NETHER));
        assertFalse(CalendarHudFormat.isDateHudVisible(Level.END));
        assertFalse(CalendarHudFormat.isDateHudVisible(null));

        ClassLoader cl = CalendarHudTest.class.getClassLoader();
        for (Season season : Season.values()) {
            Identifier tex = CalendarHudFormat.seasonTexture(season);
            assertEquals("harvestfestival:textures/gui/" + season.serializedName() + ".png", tex.toString());
            assertNotNull(cl.getResource("assets/" + tex.getNamespace() + "/" + tex.getPath()),
                    "Missing season HUD texture: " + tex);
        }
        assertNotNull(cl.getResource("assets/harvestfestival/textures/gui/gui_elements.png"),
                "Missing gui_elements.png texture");

        CalendarDate date = CalendarDate.of(15, Season.AUTUMN, 3);
        var header = assertInstanceOf(TranslatableContents.class, CalendarHudFormat.dateHeader(date).getContents());
        assertEquals("harvestfestival.hud.date", header.getKey());
        assertEquals(15, header.getArgs()[1]);

        var timeLine = assertInstanceOf(TranslatableContents.class,
                CalendarHudFormat.timeLine(date, 9500L, true).getContents());
        assertEquals("harvestfestival.hud.time_line", timeLine.getKey());
        assertEquals("09:30", timeLine.getArgs()[1]);

        var yearLine = assertInstanceOf(TranslatableContents.class, CalendarHudFormat.yearLine(date).getContents());
        assertEquals("harvestfestival.hud.year", yearLine.getKey());
        assertEquals(3L, yearLine.getArgs()[0]);

        for (String langFile : List.of("assets/harvestfestival/lang/en_us.json", "assets/harvestfestival/lang/pt_br.json")) {
            try (var stream = cl.getResourceAsStream(langFile)) {
                assertNotNull(stream, "Missing lang file: " + langFile);
                JsonObject json = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
                for (String key : List.of(
                        "harvestfestival.hud.date",
                        "harvestfestival.hud.time_line",
                        "harvestfestival.hud.year",
                        "harvestfestival.hud.edit.title.date",
                        "harvestfestival.hud.edit.title.gold",
                        "harvestfestival.hud.edit.status",
                        "harvestfestival.hud.edit.texture.shown",
                        "harvestfestival.hud.edit.texture.hidden",
                        "harvestfestival.hud.edit.controls",
                        "harvestfestival.hud.edit.disabled_warning")) {
                    assertTrue(json.has(key), "Missing translation key " + key + " in " + langFile);
                }
            }
        }
    }

    @Test
    void editHudPayloadRoundTripAndClientDispatch() {
        for (HudEditTarget target : HudEditTarget.values()) {
            ByteBuf buf = Unpooled.buffer();
            EditHudPayload original = new EditHudPayload(target);
            EditHudPayload.STREAM_CODEC.encode(buf, original);
            EditHudPayload decoded = EditHudPayload.STREAM_CODEC.decode(buf);
            assertEquals(original, decoded);
            assertEquals(0, buf.readableBytes());
        }

        List<HudEditTarget> received = new ArrayList<>();
        try {
            EditHudPayload.setClientHandler(payload -> received.add(payload.target()));
            EditHudPayload.dispatchClient(new EditHudPayload(HudEditTarget.DATE));
            EditHudPayload.dispatchClient(new EditHudPayload(HudEditTarget.GOLD));
            assertEquals(List.of(HudEditTarget.DATE, HudEditTarget.GOLD), received);
        } finally {
            EditHudPayload.setClientHandler(null);
        }
    }

    @Test
    void clampsHudCoordinatesAndTogglesTexturesIndependently() {
        CalendarHudState clamped = new CalendarHudState(
                true, true, true,
                999, -50, false,
                50, 500, false
        );
        assertEquals(CalendarHudState.DATE_X_MAX, clamped.dateX());
        assertEquals(CalendarHudState.DATE_Y_MIN, clamped.dateY());
        assertEquals(CalendarHudState.GOLD_X_MAX, clamped.goldX());
        assertEquals(CalendarHudState.GOLD_Y_MAX, clamped.goldY());

        CalendarHudState moved = CalendarHudState.DEFAULT
                .move(HudEditTarget.DATE, -100, 200)
                .move(HudEditTarget.GOLD, -200, -10);
        assertEquals(CalendarHudState.DATE_X_MIN, moved.dateX());
        assertEquals(CalendarHudState.DATE_Y_MAX, moved.dateY());
        assertEquals(CalendarHudState.GOLD_X_MIN, moved.goldX());
        assertEquals(CalendarHudState.GOLD_Y_MIN, moved.goldY());

        CalendarHudState toggledDate = CalendarHudState.DEFAULT.toggleHideTexture(HudEditTarget.DATE);
        assertTrue(toggledDate.hideDateTexture());
        assertFalse(toggledDate.hideGoldTexture());

        CalendarHudState toggledGold = toggledDate.toggleHideTexture(HudEditTarget.GOLD);
        assertTrue(toggledGold.hideDateTexture());
        assertTrue(toggledGold.hideGoldTexture());
        assertFalse(toggledGold.toggleHideTexture(HudEditTarget.DATE).hideDateTexture());

        try {
            CalendarHudConfig.resetFallbackForTests();
            assertEquals(CalendarHudState.DEFAULT, CalendarHudConfig.current());
            harvestfestival.core.HfClientConfig.apply(
                    new harvestfestival.core.HfClientSettings(
                            true, true, true, 0, 0, false, 0, 0, false,
                            false, false, false, false, false, false));
            CalendarHudState updated = CalendarHudConfig.apply(
                    CalendarHudState.DEFAULT.move(HudEditTarget.GOLD, -15, 25).toggleHideTexture(HudEditTarget.GOLD));
            assertEquals(-15, updated.goldX());
            assertEquals(25, updated.goldY());
            assertTrue(updated.hideGoldTexture());
            assertEquals(updated, CalendarHudConfig.current());
            assertFalse(harvestfestival.core.HfClientConfig.showToolWireframe());
            assertFalse(harvestfestival.core.HfClientConfig.enableDialogueCamera());
            assertNotNull(CalendarHudConfig.SPEC);
        } finally {
            CalendarHudConfig.resetFallbackForTests();
        }
    }
}
