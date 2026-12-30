package harvestfestival.core;

import java.util.Objects;
import net.neoforged.neoforge.common.ModConfigSpec;

/** Shared NeoForge common configuration spec (harvestfestival-common.toml). */
public final class HfCommonConfig {
    public enum SmashDropLocation {
        /** Drop smashed items at the block clicked to trigger the jump-smash. */
        ANCHOR,
        /** Drop smashed items at the player's feet. */
        PLAYER,
        /** Drop each smashed item at its own broken block position. */
        BLOCK
    }

    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.EnumValue<SmashDropLocation> SMASH_DROP_LOCATION;

    private static volatile SmashDropLocation fallback = SmashDropLocation.ANCHOR;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        builder.translation("harvestfestival.configuration.tools").push("tools");
        SMASH_DROP_LOCATION = builder
                .comment(
                        "Where items dropped by Axe/Hammer jump-smash spawn.",
                        "ANCHOR = at the smashed center block (default).",
                        "PLAYER = at the player's feet.",
                        "BLOCK = at each broken block's own position.")
                .translation("harvestfestival.configuration.tools.smashDropLocation")
                .defineEnum("smashDropLocation", SmashDropLocation.ANCHOR);
        builder.pop();
        SPEC = builder.build();
    }

    private HfCommonConfig() {}

    public static SmashDropLocation smashDropLocation() {
        return SPEC.isLoaded() ? SMASH_DROP_LOCATION.get() : fallback;
    }

    public static void setSmashDropLocationForTest(SmashDropLocation value) {
        fallback = Objects.requireNonNull(value, "value");
        if (SPEC.isLoaded()) {
            SMASH_DROP_LOCATION.set(fallback);
        }
    }

    public static void resetForTest() {
        fallback = SmashDropLocation.ANCHOR;
        if (SPEC.isLoaded()) {
            SMASH_DROP_LOCATION.set(fallback);
        }
    }
}
