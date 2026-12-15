package harvestfestival.shipping;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import net.minecraft.resources.Identifier;

/** Pure timing and layout state machine for the transient morning shipping HUD summary. */
public record MorningShippingSummaryState(
        MorningShippingSummaryPayload payload,
        Phase phase,
        int yOffset,
        int previousYOffset,
        int holdTicksRemaining,
        int maxOffset
) {
    public static final Identifier ELEMENTS_TEXTURE = Identifier.parse("harvestfestival:textures/gui/gui_elements.png");
    public static final int TEXTURE_ATLAS_SIZE = 256;
    public static final int COIN_U = 244;
    public static final int COIN_V = 0;
    public static final int COIN_SIZE = 12;
    public static final int ROW_HEIGHT = 20;
    public static final int BOTTOM_MARGIN = 6;
    public static final int SLIDE_IN_PX_PER_TICK = 2;
    public static final int SLIDE_OUT_PX_PER_TICK = 2;
    public static final int DEFAULT_HOLD_TICKS = 200;
    public static final int MAX_VISIBLE_ITEMS = 8;

    public enum Phase {
        SLIDING_IN,
        HOLDING,
        SLIDING_OUT,
        FINISHED
    }

    public MorningShippingSummaryState {
        Objects.requireNonNull(payload, "payload");
        Objects.requireNonNull(phase, "phase");
    }

    public static MorningShippingSummaryState start(MorningShippingSummaryPayload payload) {
        return start(payload, DEFAULT_HOLD_TICKS);
    }

    public static MorningShippingSummaryState start(MorningShippingSummaryPayload payload, int holdTicks) {
        Objects.requireNonNull(payload, "payload");
        int size = payload.items().size();
        if (size == 0) {
            return new MorningShippingSummaryState(payload, Phase.FINISHED, 0, 0, 0, 0);
        }
        int visibleCount = Math.min(size, MAX_VISIBLE_ITEMS);
        boolean hasOverflowRow = size > MAX_VISIBLE_ITEMS;
        boolean hasTotalRow = size > 1;
        int rowCount = visibleCount + (hasOverflowRow ? 1 : 0) + (hasTotalRow ? 1 : 0);
        int maxOffset = (rowCount * ROW_HEIGHT) + BOTTOM_MARGIN;
        return new MorningShippingSummaryState(payload, Phase.SLIDING_IN, 0, 0, Math.max(0, holdTicks), maxOffset);
    }

    public MorningShippingSummaryState tick() {
        return switch (phase) {
            case SLIDING_IN -> {
                int nextY = Math.min(maxOffset, yOffset + SLIDE_IN_PX_PER_TICK);
                if (nextY >= maxOffset) {
                    Phase nextPhase = holdTicksRemaining > 0 ? Phase.HOLDING : Phase.SLIDING_OUT;
                    yield new MorningShippingSummaryState(payload, nextPhase, maxOffset, yOffset, holdTicksRemaining, maxOffset);
                }
                yield new MorningShippingSummaryState(payload, Phase.SLIDING_IN, nextY, yOffset, holdTicksRemaining, maxOffset);
            }
            case HOLDING -> {
                if (holdTicksRemaining <= 1) {
                    yield new MorningShippingSummaryState(payload, Phase.SLIDING_OUT, yOffset, yOffset, 0, maxOffset);
                }
                yield new MorningShippingSummaryState(payload, Phase.HOLDING, yOffset, yOffset, holdTicksRemaining - 1, maxOffset);
            }
            case SLIDING_OUT -> {
                int nextY = Math.max(0, yOffset - SLIDE_OUT_PX_PER_TICK);
                if (nextY <= 0) {
                    yield new MorningShippingSummaryState(payload, Phase.FINISHED, 0, yOffset, 0, maxOffset);
                }
                yield new MorningShippingSummaryState(payload, Phase.SLIDING_OUT, nextY, yOffset, 0, maxOffset);
            }
            case FINISHED -> this;
        };
    }

    public boolean isActive() {
        return phase != Phase.FINISHED;
    }

    public List<MorningShippingSummaryPayload.Entry> visibleItems() {
        int limit = Math.min(payload.items().size(), MAX_VISIBLE_ITEMS);
        return payload.items().subList(0, limit);
    }

    public int overflowCount() {
        return Math.max(0, payload.items().size() - MAX_VISIBLE_ITEMS);
    }

    public boolean hasTotalRow() {
        return payload.items().size() > 1;
    }

    public float interpolatedYOffset(float partialTick) {
        float clamped = Math.clamp(partialTick, 0.0F, 1.0F);
        return previousYOffset + ((yOffset - previousYOffset) * clamped);
    }

    public int listTopY(int screenHeight, float partialTick) {
        return Math.round(screenHeight - interpolatedYOffset(partialTick));
    }

    public static String formatGold(long gold) {
        return String.format(Locale.ENGLISH, "%,d", gold);
    }
}
