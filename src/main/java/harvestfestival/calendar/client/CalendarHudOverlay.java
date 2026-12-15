package harvestfestival.calendar.client;

import harvestfestival.calendar.CalendarDate;
import harvestfestival.calendar.CalendarHudConfig;
import harvestfestival.calendar.CalendarHudFormat;
import harvestfestival.calendar.CalendarHudState;
import harvestfestival.calendar.WorldCalendar;
import harvestfestival.economy.EconomyService;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

/** Renders the seasonal date/clock panel and the player's synchronized gold HUD layer. */
public final class CalendarHudOverlay {
    public static final Identifier LAYER_ID = Identifier.parse("harvestfestival:calendar_hud");

    private CalendarHudOverlay() {}

    public static void render(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.gui.hud.isHidden()) {
            return;
        }
        CalendarHudState state = CalendarHudConfig.current();
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        Font font = mc.font;

        if (state.enableDateHud() && CalendarHudFormat.isDateHudVisible(mc.level.dimension())) {
            CalendarDate date = WorldCalendar.get(mc.level);
            long timeOfDay = WorldCalendar.timeOfDay(mc.level);
            float adjustedX = CalendarHudFormat.offsetPixels(state.dateX(), width);
            float adjustedY = CalendarHudFormat.offsetPixels(state.dateY(), height);

            if (!state.hideDateTexture()) {
                graphics.blit(
                        RenderPipelines.GUI_TEXTURED,
                        CalendarHudFormat.seasonTexture(date.season()),
                        Math.round(adjustedX) - 44,
                        Math.round(adjustedY) - 35,
                        0.0F,
                        0.0F,
                        CalendarHudFormat.DATE_TEXTURE_WIDTH,
                        CalendarHudFormat.DATE_TEXTURE_HEIGHT,
                        CalendarHudFormat.TEXTURE_ATLAS_SIZE,
                        CalendarHudFormat.TEXTURE_ATLAS_SIZE
                );
            }

            graphics.pose().pushMatrix();
            graphics.pose().scale(1.4F, 1.4F);
            graphics.text(
                    font,
                    CalendarHudFormat.dateHeader(date),
                    Math.round((adjustedX / 1.4F) + 30.0F),
                    Math.round((adjustedY / 1.4F) + 7.0F),
                    0xFFFFFFFF,
                    true
            );
            graphics.pose().popMatrix();

            graphics.text(
                    font,
                    CalendarHudFormat.timeLine(date, timeOfDay, state.clock24h()),
                    Math.round(adjustedX + 42.0F),
                    Math.round(adjustedY + 23.0F),
                    0xFFFFFFFF,
                    true
            );
            graphics.text(
                    font,
                    CalendarHudFormat.yearLine(date),
                    Math.round(adjustedX + 42.0F),
                    Math.round(adjustedY + 33.0F),
                    0xFFE0E0E0,
                    true
            );
        }

        if (state.enableGoldHud()) {
            String goldText = CalendarHudFormat.formatGold(EconomyService.get().getGold(mc.player));
            int textWidth = font.width(goldText);
            float adjustedX = CalendarHudFormat.offsetPixels(state.goldX(), width);
            float adjustedY = CalendarHudFormat.offsetPixels(state.goldY(), height);
            int offsetX = Math.round(adjustedX);
            int offsetY = Math.round(adjustedY);

            if (!state.hideGoldTexture()) {
                graphics.blit(
                        RenderPipelines.GUI_TEXTURED,
                        CalendarHudFormat.ELEMENTS_TEXTURE,
                        width - textWidth - 20 + offsetX,
                        2 + offsetY,
                        CalendarHudFormat.COIN_U,
                        CalendarHudFormat.COIN_V,
                        CalendarHudFormat.COIN_SIZE,
                        CalendarHudFormat.COIN_SIZE,
                        CalendarHudFormat.TEXTURE_ATLAS_SIZE,
                        CalendarHudFormat.TEXTURE_ATLAS_SIZE
                );
            }

            graphics.text(font, goldText, width - textWidth - 5 + offsetX, 5 + offsetY, 0xFFFFFFFF, true);
        }
    }
}
