package harvestfestival.calendar;

import java.util.Objects;

/** Immutable snapshot of client HUD visibility, clock format, and clamped percentage offsets. */
public record CalendarHudState(
        boolean enableDateHud,
        boolean enableGoldHud,
        boolean clock24h,
        int dateX,
        int dateY,
        boolean hideDateTexture,
        int goldX,
        int goldY,
        boolean hideGoldTexture
) {
    public static final int DATE_X_MIN = -6;
    public static final int DATE_X_MAX = 80;
    public static final int DATE_Y_MIN = -2;
    public static final int DATE_Y_MAX = 90;
    public static final int GOLD_X_MIN = -90;
    public static final int GOLD_X_MAX = 0;
    public static final int GOLD_Y_MIN = 0;
    public static final int GOLD_Y_MAX = 95;

    public static final CalendarHudState DEFAULT = new CalendarHudState(
            true, true, true,
            0, 0, false,
            0, 0, false
    );

    public CalendarHudState {
        dateX = clampDateX(dateX);
        dateY = clampDateY(dateY);
        goldX = clampGoldX(goldX);
        goldY = clampGoldY(goldY);
    }

    public static int clampDateX(int value) {
        return Math.clamp(value, DATE_X_MIN, DATE_X_MAX);
    }

    public static int clampDateY(int value) {
        return Math.clamp(value, DATE_Y_MIN, DATE_Y_MAX);
    }

    public static int clampGoldX(int value) {
        return Math.clamp(value, GOLD_X_MIN, GOLD_X_MAX);
    }

    public static int clampGoldY(int value) {
        return Math.clamp(value, GOLD_Y_MIN, GOLD_Y_MAX);
    }

    public CalendarHudState move(HudEditTarget target, int deltaX, int deltaY) {
        Objects.requireNonNull(target);
        return switch (target) {
            case DATE -> new CalendarHudState(
                    enableDateHud, enableGoldHud, clock24h,
                    clampDateX(dateX + deltaX), clampDateY(dateY + deltaY), hideDateTexture,
                    goldX, goldY, hideGoldTexture
            );
            case GOLD -> new CalendarHudState(
                    enableDateHud, enableGoldHud, clock24h,
                    dateX, dateY, hideDateTexture,
                    clampGoldX(goldX + deltaX), clampGoldY(goldY + deltaY), hideGoldTexture
            );
        };
    }

    public CalendarHudState toggleHideTexture(HudEditTarget target) {
        Objects.requireNonNull(target);
        return switch (target) {
            case DATE -> new CalendarHudState(
                    enableDateHud, enableGoldHud, clock24h,
                    dateX, dateY, !hideDateTexture,
                    goldX, goldY, hideGoldTexture
            );
            case GOLD -> new CalendarHudState(
                    enableDateHud, enableGoldHud, clock24h,
                    dateX, dateY, hideDateTexture,
                    goldX, goldY, !hideGoldTexture
            );
        };
    }

    public int xFor(HudEditTarget target) {
        Objects.requireNonNull(target);
        return target == HudEditTarget.DATE ? dateX : goldX;
    }

    public int yFor(HudEditTarget target) {
        Objects.requireNonNull(target);
        return target == HudEditTarget.DATE ? dateY : goldY;
    }

    public boolean isTextureHidden(HudEditTarget target) {
        Objects.requireNonNull(target);
        return target == HudEditTarget.DATE ? hideDateTexture : hideGoldTexture;
    }

    public boolean isEnabled(HudEditTarget target) {
        Objects.requireNonNull(target);
        return target == HudEditTarget.DATE ? enableDateHud : enableGoldHud;
    }
}
