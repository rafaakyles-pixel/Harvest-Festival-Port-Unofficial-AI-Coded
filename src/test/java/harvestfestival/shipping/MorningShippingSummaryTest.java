package harvestfestival.shipping;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MorningShippingSummaryTest {
    private static final Identifier TURNIP = Identifier.parse("harvestfestival:turnip");
    private static final Identifier CUCUMBER = Identifier.parse("harvestfestival:cucumber");

    @Test
    void payloadStreamCodecRoundTripAndClientDispatch() {
        List<MorningShippingSummaryPayload> samples = List.of(
                new MorningShippingSummaryPayload(List.of(), 0L),
                new MorningShippingSummaryPayload(
                        List.of(new MorningShippingSummaryPayload.Entry(TURNIP, 1, 60L)),
                        60L
                ),
                new MorningShippingSummaryPayload(
                        List.of(
                                new MorningShippingSummaryPayload.Entry(TURNIP, 4, 240L),
                                new MorningShippingSummaryPayload.Entry(CUCUMBER, 8, 320L)
                        ),
                        560L
                ),
                new MorningShippingSummaryPayload(
                        List.of(new MorningShippingSummaryPayload.Entry(TURNIP, 12, Long.MAX_VALUE)),
                        -42L
                )
        );
        for (MorningShippingSummaryPayload original : samples) {
            ByteBuf buf = Unpooled.buffer();
            try {
                MorningShippingSummaryPayload.STREAM_CODEC.encode(buf, original);
                MorningShippingSummaryPayload decoded = MorningShippingSummaryPayload.STREAM_CODEC.decode(buf);
                assertEquals(original, decoded);
                assertEquals(0, buf.readableBytes());
            } finally {
                buf.release();
            }
        }

        assertThrows(IllegalArgumentException.class, () -> new MorningShippingSummaryPayload.Entry(TURNIP, 0, 10L));

        List<MorningShippingSummaryPayload> dispatched = new ArrayList<>();
        try {
            MorningShippingSummaryPayload.setClientHandler(dispatched::add);
            MorningShippingSummaryPayload sent = samples.get(2);
            MorningShippingSummaryPayload.dispatchClient(sent);
            assertEquals(List.of(sent), dispatched);
        } finally {
            MorningShippingSummaryPayload.setClientHandler(null);
        }
    }

    @Test
    void stateMachineSlidesInHoldsAndSlidesOutToFinished() {
        assertEquals(200, MorningShippingSummaryState.DEFAULT_HOLD_TICKS);

        MorningShippingSummaryState empty = MorningShippingSummaryState.start(
                new MorningShippingSummaryPayload(List.of(), 0L)
        );
        assertEquals(MorningShippingSummaryState.Phase.FINISHED, empty.phase());
        assertFalse(empty.isActive());
        assertSame(empty, empty.tick());

        MorningShippingSummaryPayload singleItem = new MorningShippingSummaryPayload(
                List.of(new MorningShippingSummaryPayload.Entry(TURNIP, 2, 120L)),
                120L
        );
        MorningShippingSummaryState state = MorningShippingSummaryState.start(singleItem, 3);
        assertTrue(state.isActive());
        assertEquals(MorningShippingSummaryState.Phase.SLIDING_IN, state.phase());
        assertEquals(26, state.maxOffset());
        assertEquals(0, state.yOffset());
        assertEquals(200, state.listTopY(200, 0.0F));

        state = state.tick();
        assertEquals(2, state.yOffset());
        assertEquals(0, state.previousYOffset());
        assertEquals(1.0F, state.interpolatedYOffset(0.5F), 0.001F);
        assertEquals(199, state.listTopY(200, 0.5F));

        int slideTicks = 1;
        while (state.phase() == MorningShippingSummaryState.Phase.SLIDING_IN) {
            state = state.tick();
            slideTicks++;
        }
        assertEquals(13, slideTicks);
        assertEquals(MorningShippingSummaryState.Phase.HOLDING, state.phase());
        assertEquals(26, state.yOffset());
        assertEquals(3, state.holdTicksRemaining());

        state = state.tick();
        assertEquals(MorningShippingSummaryState.Phase.HOLDING, state.phase());
        assertEquals(2, state.holdTicksRemaining());
        state = state.tick();
        assertEquals(MorningShippingSummaryState.Phase.HOLDING, state.phase());
        assertEquals(1, state.holdTicksRemaining());
        state = state.tick();
        assertEquals(MorningShippingSummaryState.Phase.SLIDING_OUT, state.phase());
        assertEquals(0, state.holdTicksRemaining());

        int slideOutTicks = 0;
        while (state.phase() == MorningShippingSummaryState.Phase.SLIDING_OUT) {
            state = state.tick();
            slideOutTicks++;
        }
        assertEquals(13, slideOutTicks);
        assertEquals(MorningShippingSummaryState.Phase.FINISHED, state.phase());
        assertEquals(0, state.yOffset());
        assertFalse(state.isActive());
    }

    @Test
    void overflowCappingTotalRowFormattingAndAssets() throws Exception {
        MorningShippingSummaryPayload single = new MorningShippingSummaryPayload(
                List.of(new MorningShippingSummaryPayload.Entry(TURNIP, 1, 60L)),
                60L
        );
        MorningShippingSummaryState singleState = MorningShippingSummaryState.start(single);
        assertFalse(singleState.hasTotalRow());
        assertEquals(0, singleState.overflowCount());
        assertEquals(1, singleState.visibleItems().size());

        List<MorningShippingSummaryPayload.Entry> tenItems = new ArrayList<>();
        for (int i = 1; i <= 10; i++) {
            tenItems.add(new MorningShippingSummaryPayload.Entry(
                    Identifier.parse("harvestfestival:item_" + i),
                    i,
                    i * 100L
            ));
        }
        MorningShippingSummaryState capped = MorningShippingSummaryState.start(
                new MorningShippingSummaryPayload(tenItems, 5_500L)
        );
        assertEquals(MorningShippingSummaryState.MAX_VISIBLE_ITEMS, capped.visibleItems().size());
        assertEquals(2, capped.overflowCount());
        assertTrue(capped.hasTotalRow());
        assertEquals((10 * MorningShippingSummaryState.ROW_HEIGHT) + MorningShippingSummaryState.BOTTOM_MARGIN,
                capped.maxOffset());
        assertEquals("5,500", MorningShippingSummaryState.formatGold(5_500L));

        ClassLoader cl = MorningShippingSummaryTest.class.getClassLoader();
        assertNotNull(cl.getResource("assets/harvestfestival/textures/gui/gui_elements.png"));
        for (String langFile : List.of("assets/harvestfestival/lang/en_us.json", "assets/harvestfestival/lang/pt_br.json")) {
            try (var stream = cl.getResourceAsStream(langFile)) {
                assertNotNull(stream, "Missing lang file: " + langFile);
                JsonObject json = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
                assertTrue(json.has("harvestfestival.hud.shipping.total"), "Missing shipping.total in " + langFile);
                assertTrue(json.has("harvestfestival.hud.shipping.more"), "Missing shipping.more in " + langFile);
            }
        }
    }
}
