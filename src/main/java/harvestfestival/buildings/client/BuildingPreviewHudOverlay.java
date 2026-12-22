package harvestfestival.buildings.client;

import harvestfestival.core.HfClientConfig;
import harvestfestival.core.HfCore;
import java.util.Optional;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

/** HUD warning card displayed while a building blueprint preview is active. */
final class BuildingPreviewHudOverlay {
    static final Identifier LAYER_ID = Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "building_preview_hud");
    private static final int BACKGROUND_COLOR = 0xCC1B1612;
    private static final int PADDING_X = 8;
    private static final int PADDING_Y = 6;
    private static final int LINE_HEIGHT = 11;
    private static final int TOP_MARGIN = 10;

    private BuildingPreviewHudOverlay() {}

    static void render(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        if (!HfClientConfig.showBuildingPreview()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.gui.hud.isHidden() || mc.gui.screen() != null) {
            return;
        }
        Optional<BuildingPreviewModel.PreviewSnapshot> snapshotOpt = BuildingPreviewController.snapshot();
        if (snapshotOpt.isEmpty()) {
            return;
        }

        BuildingPreviewHudModel.HudCard card = BuildingPreviewHudModel.build(snapshotOpt.get());
        Font font = mc.font;
        int maxTextWidth = 0;
        for (BuildingPreviewHudModel.HudLine line : card.lines()) {
            maxTextWidth = Math.max(maxTextWidth, font.width(line.text()));
        }

        int boxWidth = maxTextWidth + PADDING_X * 2;
        int boxHeight = card.lines().size() * LINE_HEIGHT + PADDING_Y * 2 - 2;
        int left = (graphics.guiWidth() - boxWidth) / 2;
        int top = TOP_MARGIN;
        int right = left + boxWidth;
        int bottom = top + boxHeight;

        graphics.fill(left, top, right, bottom, BACKGROUND_COLOR);
        // 1px colored border
        graphics.fill(left, top, right, top + 1, card.borderColor());
        graphics.fill(left, bottom - 1, right, bottom, card.borderColor());
        graphics.fill(left, top, left + 1, bottom, card.borderColor());
        graphics.fill(right - 1, top, right, bottom, card.borderColor());

        int y = top + PADDING_Y;
        for (BuildingPreviewHudModel.HudLine line : card.lines()) {
            graphics.text(font, line.text(), left + PADDING_X, y, line.argbColor(), true);
            y += LINE_HEIGHT;
        }
    }
}
