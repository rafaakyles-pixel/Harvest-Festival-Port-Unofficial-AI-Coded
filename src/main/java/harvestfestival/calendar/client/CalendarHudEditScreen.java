package harvestfestival.calendar.client;

import com.mojang.blaze3d.platform.InputConstants;
import harvestfestival.calendar.CalendarHudConfig;
import harvestfestival.calendar.CalendarHudState;
import harvestfestival.calendar.HudEditTarget;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

/** Lightweight transparent screen opened by {@code /hf edit <date|gold>} to reposition or toggle HUD textures. */
public class CalendarHudEditScreen extends Screen {
    private static final int PANEL_WIDTH = 310;

    private final HudEditTarget target;

    public CalendarHudEditScreen(HudEditTarget target) {
        super(Component.translatable("harvestfestival.hud.edit.title." + target.serializedName()));
        this.target = target;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        // Keep the live HUD clearly visible behind the editor controls.
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        if (key == InputConstants.KEY_W || key == InputConstants.KEY_UP) {
            applyMove(0, -1);
            return true;
        }
        if (key == InputConstants.KEY_S || key == InputConstants.KEY_DOWN) {
            applyMove(0, 1);
            return true;
        }
        if (key == InputConstants.KEY_A || key == InputConstants.KEY_LEFT) {
            applyMove(-1, 0);
            return true;
        }
        if (key == InputConstants.KEY_D || key == InputConstants.KEY_RIGHT) {
            applyMove(1, 0);
            return true;
        }
        if (key == InputConstants.KEY_H) {
            CalendarHudConfig.apply(CalendarHudConfig.current().toggleHideTexture(target));
            return true;
        }
        if (key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER || key == InputConstants.KEY_ESCAPE) {
            CalendarHudConfig.save();
            this.onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    private void applyMove(int deltaX, int deltaY) {
        CalendarHudConfig.apply(CalendarHudConfig.current().move(target, deltaX, deltaY));
    }

    @Override
    public void removed() {
        super.removed();
        CalendarHudConfig.save();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        CalendarHudState state = CalendarHudConfig.current();
        boolean disabled = !state.isEnabled(target);
        int panelHeight = disabled ? 58 : 46;
        int panelX = (this.width - PANEL_WIDTH) / 2;
        int panelY = this.height - panelHeight - 40;

        graphics.fill(panelX, panelY, panelX + PANEL_WIDTH, panelY + panelHeight, 0xCC16120E);
        graphics.outline(panelX, panelY, PANEL_WIDTH, panelHeight, 0xFF8C735B);

        int centerX = this.width / 2;
        drawCentered(graphics, this.title, centerX, panelY + 6, 0xFFFFD54F);

        Component textureLabel = Component.translatable(state.isTextureHidden(target)
                ? "harvestfestival.hud.edit.texture.hidden"
                : "harvestfestival.hud.edit.texture.shown");
        Component status = Component.translatable(
                "harvestfestival.hud.edit.status",
                state.xFor(target),
                state.yFor(target),
                textureLabel
        );
        drawCentered(graphics, status, centerX, panelY + 18, 0xFFFFFFFF);
        drawCentered(graphics, Component.translatable("harvestfestival.hud.edit.controls"), centerX, panelY + 30, 0xFFCCCCCC);

        if (disabled) {
            drawCentered(graphics, Component.translatable("harvestfestival.hud.edit.disabled_warning"), centerX, panelY + 42, 0xFFFF8A80);
        }

        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    private void drawCentered(GuiGraphicsExtractor graphics, Component text, int centerX, int y, int color) {
        int textWidth = this.font.width(text);
        graphics.text(this.font, text, centerX - (textWidth / 2), y, color, true);
    }
}
