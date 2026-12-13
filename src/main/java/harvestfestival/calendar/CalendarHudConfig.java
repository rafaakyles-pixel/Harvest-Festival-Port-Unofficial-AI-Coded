package harvestfestival.calendar;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Client-side NeoForge configuration storing HUD visibility, 24h/12h clock format, and positions. */
public final class CalendarHudConfig {
    public static final ModConfigSpec SPEC;

    public static final ModConfigSpec.BooleanValue ENABLE_DATE_HUD;
    public static final ModConfigSpec.BooleanValue ENABLE_GOLD_HUD;
    public static final ModConfigSpec.BooleanValue CLOCK_24H;
    public static final ModConfigSpec.BooleanValue HIDE_DATE_TEXTURE;
    public static final ModConfigSpec.IntValue DATE_X;
    public static final ModConfigSpec.IntValue DATE_Y;
    public static final ModConfigSpec.BooleanValue HIDE_GOLD_TEXTURE;
    public static final ModConfigSpec.IntValue GOLD_X;
    public static final ModConfigSpec.IntValue GOLD_Y;

    private static volatile CalendarHudState fallbackState = CalendarHudState.DEFAULT;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        builder.push("hud");
        ENABLE_DATE_HUD = builder
                .comment("Show the seasonal date and clock HUD panel.")
                .define("enableDateHud", true);
        ENABLE_GOLD_HUD = builder
                .comment("Show the player gold balance HUD panel.")
                .define("enableGoldHud", true);
        CLOCK_24H = builder
                .comment("Use 24-hour clock format (HH:MM) instead of 12-hour AM/PM.")
                .define("clock24h", true);
        HIDE_DATE_TEXTURE = builder
                .comment("Hide the seasonal background illustration behind the date HUD.")
                .define("hideDateTexture", false);
        DATE_X = builder
                .comment("Horizontal percentage offset of the date HUD (-6 to 80).")
                .defineInRange("dateX", 0, CalendarHudState.DATE_X_MIN, CalendarHudState.DATE_X_MAX);
        DATE_Y = builder
                .comment("Vertical percentage offset of the date HUD (-2 to 90).")
                .defineInRange("dateY", 0, CalendarHudState.DATE_Y_MIN, CalendarHudState.DATE_Y_MAX);
        HIDE_GOLD_TEXTURE = builder
                .comment("Hide the coin icon beside the gold HUD.")
                .define("hideGoldTexture", false);
        GOLD_X = builder
                .comment("Horizontal percentage offset of the gold HUD (-90 to 0).")
                .defineInRange("goldX", 0, CalendarHudState.GOLD_X_MIN, CalendarHudState.GOLD_X_MAX);
        GOLD_Y = builder
                .comment("Vertical percentage offset of the gold HUD (0 to 95).")
                .defineInRange("goldY", 0, CalendarHudState.GOLD_Y_MIN, CalendarHudState.GOLD_Y_MAX);
        builder.pop();
        SPEC = builder.build();
    }

    private CalendarHudConfig() {}

    public static CalendarHudState current() {
        if (!SPEC.isLoaded()) {
            return fallbackState;
        }
        return new CalendarHudState(
                ENABLE_DATE_HUD.get(),
                ENABLE_GOLD_HUD.get(),
                CLOCK_24H.get(),
                DATE_X.get(),
                DATE_Y.get(),
                HIDE_DATE_TEXTURE.get(),
                GOLD_X.get(),
                GOLD_Y.get(),
                HIDE_GOLD_TEXTURE.get()
        );
    }

    public static CalendarHudState apply(CalendarHudState next) {
        CalendarHudState normalized = new CalendarHudState(
                next.enableDateHud(),
                next.enableGoldHud(),
                next.clock24h(),
                next.dateX(),
                next.dateY(),
                next.hideDateTexture(),
                next.goldX(),
                next.goldY(),
                next.hideGoldTexture()
        );
        fallbackState = normalized;
        if (SPEC.isLoaded()) {
            DATE_X.set(normalized.dateX());
            DATE_Y.set(normalized.dateY());
            HIDE_DATE_TEXTURE.set(normalized.hideDateTexture());
            GOLD_X.set(normalized.goldX());
            GOLD_Y.set(normalized.goldY());
            HIDE_GOLD_TEXTURE.set(normalized.hideGoldTexture());
        }
        return normalized;
    }

    public static void save() {
        if (SPEC.isLoaded()) {
            SPEC.save();
        }
    }

    static void resetFallbackForTests() {
        fallbackState = CalendarHudState.DEFAULT;
    }
}
