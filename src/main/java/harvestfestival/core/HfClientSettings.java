package harvestfestival.core;

/** Immutable snapshot of all client-side configuration options (HUD, tools wireframe, buildings preview, dialogue, tooltips). */
public record HfClientSettings(
        boolean enableDateHud,
        boolean enableGoldHud,
        boolean clock24h,
        int dateX,
        int dateY,
        boolean hideDateTexture,
        int goldX,
        int goldY,
        boolean hideGoldTexture,
        boolean showToolWireframe,
        boolean enableDialogueCamera,
        boolean hideHudDuringDialogue,
        boolean showSeedTooltips,
        boolean showToolTooltips,
        boolean showShippingValueTooltips,
        boolean showBuildingPreview
) {
    public static final int DATE_X_MIN = -6;
    public static final int DATE_X_MAX = 80;
    public static final int DATE_Y_MIN = -2;
    public static final int DATE_Y_MAX = 90;
    public static final int GOLD_X_MIN = -90;
    public static final int GOLD_X_MAX = 0;
    public static final int GOLD_Y_MIN = 0;
    public static final int GOLD_Y_MAX = 95;

    public static final HfClientSettings DEFAULT = new HfClientSettings(
            true, true, true,
            0, 0, false,
            0, 0, false,
            true,
            true, true,
            true, true, true,
            true
    );

    public HfClientSettings(
            boolean enableDateHud,
            boolean enableGoldHud,
            boolean clock24h,
            int dateX,
            int dateY,
            boolean hideDateTexture,
            int goldX,
            int goldY,
            boolean hideGoldTexture,
            boolean showToolWireframe,
            boolean enableDialogueCamera,
            boolean hideHudDuringDialogue,
            boolean showSeedTooltips,
            boolean showToolTooltips,
            boolean showShippingValueTooltips) {
        this(
                enableDateHud,
                enableGoldHud,
                clock24h,
                dateX,
                dateY,
                hideDateTexture,
                goldX,
                goldY,
                hideGoldTexture,
                showToolWireframe,
                enableDialogueCamera,
                hideHudDuringDialogue,
                showSeedTooltips,
                showToolTooltips,
                showShippingValueTooltips,
                true
        );
    }

    public HfClientSettings {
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
}
