package harvestfestival.core;

import java.util.Objects;
import net.neoforged.neoforge.common.ModConfigSpec;

/** Consolidated NeoForge client configuration spec (harvestfestival-client.toml). */
public final class HfClientConfig {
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

    public static final ModConfigSpec.BooleanValue SHOW_TOOL_WIREFRAME;

    public static final ModConfigSpec.BooleanValue SHOW_BUILDING_PREVIEW;

    public static final ModConfigSpec.BooleanValue ENABLE_DIALOGUE_CAMERA;
    public static final ModConfigSpec.BooleanValue HIDE_HUD_DURING_DIALOGUE;

    public static final ModConfigSpec.BooleanValue SHOW_SEED_TOOLTIPS;
    public static final ModConfigSpec.BooleanValue SHOW_TOOL_TOOLTIPS;
    public static final ModConfigSpec.BooleanValue SHOW_SHIPPING_VALUE_TOOLTIPS;

    private static volatile HfClientSettings fallbackState = HfClientSettings.DEFAULT;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();

        builder.translation("harvestfestival.configuration.hud").push("hud");
        ENABLE_DATE_HUD = builder
                .comment("Show the seasonal date and clock HUD panel.")
                .translation("harvestfestival.configuration.hud.enableDateHud")
                .define("enableDateHud", true);
        ENABLE_GOLD_HUD = builder
                .comment("Show the player gold balance HUD panel.")
                .translation("harvestfestival.configuration.hud.enableGoldHud")
                .define("enableGoldHud", true);
        CLOCK_24H = builder
                .comment("Use 24-hour clock format (HH:MM) instead of 12-hour AM/PM.")
                .translation("harvestfestival.configuration.hud.clock24h")
                .define("clock24h", true);
        HIDE_DATE_TEXTURE = builder
                .comment("Hide the seasonal background illustration behind the date HUD.")
                .translation("harvestfestival.configuration.hud.hideDateTexture")
                .define("hideDateTexture", false);
        DATE_X = builder
                .comment("Horizontal percentage offset of the date HUD (-6 to 80).")
                .translation("harvestfestival.configuration.hud.dateX")
                .defineInRange("dateX", 0, HfClientSettings.DATE_X_MIN, HfClientSettings.DATE_X_MAX);
        DATE_Y = builder
                .comment("Vertical percentage offset of the date HUD (-2 to 90).")
                .translation("harvestfestival.configuration.hud.dateY")
                .defineInRange("dateY", 0, HfClientSettings.DATE_Y_MIN, HfClientSettings.DATE_Y_MAX);
        HIDE_GOLD_TEXTURE = builder
                .comment("Hide the coin icon beside the gold HUD.")
                .translation("harvestfestival.configuration.hud.hideGoldTexture")
                .define("hideGoldTexture", false);
        GOLD_X = builder
                .comment("Horizontal percentage offset of the gold HUD (-90 to 0).")
                .translation("harvestfestival.configuration.hud.goldX")
                .defineInRange("goldX", 0, HfClientSettings.GOLD_X_MIN, HfClientSettings.GOLD_X_MAX);
        GOLD_Y = builder
                .comment("Vertical percentage offset of the gold HUD (0 to 95).")
                .translation("harvestfestival.configuration.hud.goldY")
                .defineInRange("goldY", 0, HfClientSettings.GOLD_Y_MIN, HfClientSettings.GOLD_Y_MAX);
        builder.pop();

        builder.translation("harvestfestival.configuration.tools").push("tools");
        SHOW_TOOL_WIREFRAME = builder
                .comment("Show target block wireframes when holding or charging tools.")
                .translation("harvestfestival.configuration.tools.showToolWireframe")
                .define("showToolWireframe", true);
        builder.pop();

        builder.translation("harvestfestival.configuration.buildings").push("buildings");
        SHOW_BUILDING_PREVIEW = builder
                .comment("Show the 3D ghost preview, foundation plan, and HUD warnings when holding a blueprint.")
                .translation("harvestfestival.configuration.buildings.showBuildingPreview")
                .define("showBuildingPreview", true);
        builder.pop();

        builder.translation("harvestfestival.configuration.dialogue").push("dialogue");
        ENABLE_DIALOGUE_CAMERA = builder
                .comment("Smoothly frame the NPC and zoom FOV while talking.")
                .translation("harvestfestival.configuration.dialogue.enableDialogueCamera")
                .define("enableDialogueCamera", true);
        HIDE_HUD_DURING_DIALOGUE = builder
                .comment("Hide crosshair and bottom HUD bars while the NPC dialogue screen is open.")
                .translation("harvestfestival.configuration.dialogue.hideHudDuringDialogue")
                .define("hideHudDuringDialogue", true);
        builder.pop();

        builder.translation("harvestfestival.configuration.tooltips").push("tooltips");
        SHOW_SEED_TOOLTIPS = builder
                .comment("Show season, growth days, and regrowth details on crop and tree seeds.")
                .translation("harvestfestival.configuration.tooltips.showSeedTooltips")
                .define("showSeedTooltips", true);
        SHOW_TOOL_TOOLTIPS = builder
                .comment("Show tier, level, area, and water capacity on Harvest Festival tools.")
                .translation("harvestfestival.configuration.tooltips.showToolTooltips")
                .define("showToolTooltips", true);
        SHOW_SHIPPING_VALUE_TOOLTIPS = builder
                .comment("Show shipping sell value (or ??? before first shipment) on item tooltips.")
                .translation("harvestfestival.configuration.tooltips.showShippingValueTooltips")
                .define("showShippingValueTooltips", true);
        builder.pop();

        SPEC = builder.build();
    }

    private HfClientConfig() {}

    public static HfClientSettings current() {
        if (!SPEC.isLoaded()) {
            return fallbackState;
        }
        return new HfClientSettings(
                ENABLE_DATE_HUD.get(),
                ENABLE_GOLD_HUD.get(),
                CLOCK_24H.get(),
                DATE_X.get(),
                DATE_Y.get(),
                HIDE_DATE_TEXTURE.get(),
                GOLD_X.get(),
                GOLD_Y.get(),
                HIDE_GOLD_TEXTURE.get(),
                SHOW_TOOL_WIREFRAME.get(),
                ENABLE_DIALOGUE_CAMERA.get(),
                HIDE_HUD_DURING_DIALOGUE.get(),
                SHOW_SEED_TOOLTIPS.get(),
                SHOW_TOOL_TOOLTIPS.get(),
                SHOW_SHIPPING_VALUE_TOOLTIPS.get(),
                SHOW_BUILDING_PREVIEW.get()
        );
    }

    public static HfClientSettings apply(HfClientSettings next) {
        Objects.requireNonNull(next, "next");
        HfClientSettings normalized = new HfClientSettings(
                next.enableDateHud(),
                next.enableGoldHud(),
                next.clock24h(),
                next.dateX(),
                next.dateY(),
                next.hideDateTexture(),
                next.goldX(),
                next.goldY(),
                next.hideGoldTexture(),
                next.showToolWireframe(),
                next.enableDialogueCamera(),
                next.hideHudDuringDialogue(),
                next.showSeedTooltips(),
                next.showToolTooltips(),
                next.showShippingValueTooltips(),
                next.showBuildingPreview()
        );
        fallbackState = normalized;
        if (SPEC.isLoaded()) {
            ENABLE_DATE_HUD.set(normalized.enableDateHud());
            ENABLE_GOLD_HUD.set(normalized.enableGoldHud());
            CLOCK_24H.set(normalized.clock24h());
            DATE_X.set(normalized.dateX());
            DATE_Y.set(normalized.dateY());
            HIDE_DATE_TEXTURE.set(normalized.hideDateTexture());
            GOLD_X.set(normalized.goldX());
            GOLD_Y.set(normalized.goldY());
            HIDE_GOLD_TEXTURE.set(normalized.hideGoldTexture());
            SHOW_TOOL_WIREFRAME.set(normalized.showToolWireframe());
            SHOW_BUILDING_PREVIEW.set(normalized.showBuildingPreview());
            ENABLE_DIALOGUE_CAMERA.set(normalized.enableDialogueCamera());
            HIDE_HUD_DURING_DIALOGUE.set(normalized.hideHudDuringDialogue());
            SHOW_SEED_TOOLTIPS.set(normalized.showSeedTooltips());
            SHOW_TOOL_TOOLTIPS.set(normalized.showToolTooltips());
            SHOW_SHIPPING_VALUE_TOOLTIPS.set(normalized.showShippingValueTooltips());
        }
        return normalized;
    }

    public static boolean showToolWireframe() {
        return current().showToolWireframe();
    }

    public static boolean showBuildingPreview() {
        return current().showBuildingPreview();
    }

    public static boolean enableDialogueCamera() {
        return current().enableDialogueCamera();
    }

    public static boolean hideHudDuringDialogue() {
        return current().hideHudDuringDialogue();
    }

    public static boolean showSeedTooltips() {
        return current().showSeedTooltips();
    }

    public static boolean showToolTooltips() {
        return current().showToolTooltips();
    }

    public static boolean showShippingValueTooltips() {
        return current().showShippingValueTooltips();
    }

    public static void save() {
        if (SPEC.isLoaded()) {
            SPEC.save();
        }
    }

    public static void resetFallbackForTests() {
        fallbackState = HfClientSettings.DEFAULT;
    }
}
