package harvestfestival.buildings.client;

import harvestfestival.buildings.BuildingPlacementError;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;

/** Pure view model turning a {@link BuildingPreviewModel.PreviewSnapshot} into localized HUD warning lines. */
public final class BuildingPreviewHudModel {
    public static final int COLOR_BORDER_VALID = 0xFF3CE66E;
    public static final int COLOR_BORDER_LOCKED = 0xFFFFC845;
    public static final int COLOR_BORDER_INVALID = 0xFFFF4D4D;
    public static final int COLOR_TITLE = 0xFFFFFFFF;
    public static final int COLOR_VALID = 0xFF7BFF9E;
    public static final int COLOR_INVALID = 0xFFFF7A7A;
    public static final int COLOR_INFO = 0xFF8FD3FF;
    public static final int COLOR_HINT = 0xFFE6DEC8;

    public record HudLine(Component text, int argbColor) {}

    public record HudCard(List<HudLine> lines, int borderColor) {
        public HudCard {
            lines = List.copyOf(lines);
        }
    }

    private BuildingPreviewHudModel() {}

    public static HudCard build(BuildingPreviewModel.PreviewSnapshot snapshot) {
        List<HudLine> lines = new ArrayList<>();
        boolean valid = snapshot.isValid();
        boolean locked = snapshot.isLocked();

        String modeKey = locked
                ? "harvestfestival.building.preview.mode.locked"
                : "harvestfestival.building.preview.mode.hovering";
        int degrees = BuildingPreviewModel.rotationDegrees(snapshot.target().rotation());
        Component buildingName = Component.translatable(snapshot.definition().nameKey());
        lines.add(new HudLine(
                Component.translatable(
                        "harvestfestival.building.preview.header",
                        buildingName,
                        Component.translatable(modeKey),
                        degrees),
                COLOR_TITLE));

        if (valid) {
            lines.add(new HudLine(
                    Component.translatable("harvestfestival.building.preview.status.valid"),
                    COLOR_VALID));
            int foundationCount = snapshot.foundation().positions().size();
            if (foundationCount > 0) {
                lines.add(new HudLine(
                        Component.translatable(
                                "harvestfestival.building.preview.foundation_info",
                                foundationCount,
                                snapshot.foundation().maxDepthUsed()),
                        COLOR_INFO));
            }
        } else {
            lines.add(new HudLine(
                    Component.translatable("harvestfestival.building.preview.status.invalid"),
                    COLOR_INVALID));
            for (BuildingPlacementError error : snapshot.validation().errors()) {
                lines.add(new HudLine(
                        Component.literal("- ").append(Component.translatable(error.translationKey())),
                        COLOR_INVALID));
            }
        }

        String hintKey;
        if (!locked) {
            hintKey = "harvestfestival.building.preview.hint.lock";
        } else if (valid) {
            hintKey = "harvestfestival.building.preview.hint.locked_valid";
        } else {
            hintKey = "harvestfestival.building.preview.hint.locked_invalid";
        }
        lines.add(new HudLine(Component.translatable(hintKey), COLOR_HINT));

        int borderColor;
        if (!valid) {
            borderColor = COLOR_BORDER_INVALID;
        } else if (locked) {
            borderColor = COLOR_BORDER_LOCKED;
        } else {
            borderColor = COLOR_BORDER_VALID;
        }
        return new HudCard(lines, borderColor);
    }
}
