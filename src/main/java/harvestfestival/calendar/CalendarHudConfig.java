package harvestfestival.calendar;

import harvestfestival.core.HfClientConfig;
import harvestfestival.core.HfClientSettings;
import net.neoforged.neoforge.common.ModConfigSpec;

/** Calendar HUD facade delegating persistence to the consolidated {@link HfClientConfig}. */
public final class CalendarHudConfig {
    public static final ModConfigSpec SPEC = HfClientConfig.SPEC;

    public static final ModConfigSpec.BooleanValue ENABLE_DATE_HUD = HfClientConfig.ENABLE_DATE_HUD;
    public static final ModConfigSpec.BooleanValue ENABLE_GOLD_HUD = HfClientConfig.ENABLE_GOLD_HUD;
    public static final ModConfigSpec.BooleanValue CLOCK_24H = HfClientConfig.CLOCK_24H;
    public static final ModConfigSpec.BooleanValue HIDE_DATE_TEXTURE = HfClientConfig.HIDE_DATE_TEXTURE;
    public static final ModConfigSpec.IntValue DATE_X = HfClientConfig.DATE_X;
    public static final ModConfigSpec.IntValue DATE_Y = HfClientConfig.DATE_Y;
    public static final ModConfigSpec.BooleanValue HIDE_GOLD_TEXTURE = HfClientConfig.HIDE_GOLD_TEXTURE;
    public static final ModConfigSpec.IntValue GOLD_X = HfClientConfig.GOLD_X;
    public static final ModConfigSpec.IntValue GOLD_Y = HfClientConfig.GOLD_Y;

    private CalendarHudConfig() {}

    public static CalendarHudState current() {
        HfClientSettings s = HfClientConfig.current();
        return new CalendarHudState(
                s.enableDateHud(),
                s.enableGoldHud(),
                s.clock24h(),
                s.dateX(),
                s.dateY(),
                s.hideDateTexture(),
                s.goldX(),
                s.goldY(),
                s.hideGoldTexture()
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
        HfClientSettings base = HfClientConfig.current();
        HfClientConfig.apply(new HfClientSettings(
                normalized.enableDateHud(),
                normalized.enableGoldHud(),
                normalized.clock24h(),
                normalized.dateX(),
                normalized.dateY(),
                normalized.hideDateTexture(),
                normalized.goldX(),
                normalized.goldY(),
                normalized.hideGoldTexture(),
                base.showToolWireframe(),
                base.enableDialogueCamera(),
                base.hideHudDuringDialogue(),
                base.showSeedTooltips(),
                base.showToolTooltips(),
                base.showShippingValueTooltips()
        ));
        return normalized;
    }

    public static void save() {
        HfClientConfig.save();
    }

    static void resetFallbackForTests() {
        HfClientConfig.resetFallbackForTests();
    }
}
