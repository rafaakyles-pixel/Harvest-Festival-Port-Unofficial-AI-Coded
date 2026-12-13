package harvestfestival.calendar;

import java.util.Locale;

/** Target HUD panel selectable via {@code /hf edit <date|gold>}. */
public enum HudEditTarget {
    DATE("date"),
    GOLD("gold");

    private final String serializedName;

    HudEditTarget(String serializedName) {
        this.serializedName = serializedName;
    }

    public String serializedName() {
        return serializedName;
    }

    @Override
    public String toString() {
        return serializedName.toLowerCase(Locale.ROOT);
    }
}
