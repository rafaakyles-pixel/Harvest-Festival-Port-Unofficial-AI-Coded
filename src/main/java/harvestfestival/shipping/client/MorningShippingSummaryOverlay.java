package harvestfestival.shipping.client;

import harvestfestival.core.SizeableContract;
import harvestfestival.shipping.MorningShippingSummaryPayload;
import harvestfestival.shipping.MorningShippingSummaryState;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Renders the transient morning summary of shipped items and gold earned on the client HUD. */
public final class MorningShippingSummaryOverlay {
    public static final Identifier LAYER_ID = Identifier.parse("harvestfestival:morning_shipping_summary");

    private static volatile MorningShippingSummaryState activeState;

    private MorningShippingSummaryOverlay() {}

    public static void show(MorningShippingSummaryPayload payload) {
        MorningShippingSummaryState next = MorningShippingSummaryState.start(payload);
        activeState = next.isActive() ? next : null;
    }

    public static void clear() {
        activeState = null;
    }

    public static void tick() {
        MorningShippingSummaryState current = activeState;
        if (current == null) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            clear();
            return;
        }
        if (mc.isPaused()) {
            return;
        }
        MorningShippingSummaryState next = current.tick();
        activeState = next.isActive() ? next : null;
    }

    public static void render(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        MorningShippingSummaryState state = activeState;
        if (state == null || !state.isActive()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.gui.hud.isHidden()) {
            return;
        }
        float partialTick = deltaTracker.getGameTimeDeltaPartialTick(false);
        int baseY = state.listTopY(graphics.guiHeight(), partialTick);
        int baseX = 6;
        int rowIndex = 0;
        Font font = mc.font;

        for (MorningShippingSummaryPayload.Entry entry : state.visibleItems()) {
            int rowY = baseY + (rowIndex * MorningShippingSummaryState.ROW_HEIGHT);
            Item item = BuiltInRegistries.ITEM.getOptional(entry.itemId()).orElse(Items.AIR);
            if (item != Items.AIR) {
                ItemStack iconStack = new ItemStack(item, 1);
                entry.size().ifPresent(size -> SizeableContract.withSize(iconStack, size));
                graphics.item(iconStack, baseX, rowY + 2);
                if (entry.count() > 1) {
                    graphics.itemDecorations(font, iconStack, baseX, rowY + 2, Integer.toString(entry.count()));
                }
            }
            drawCoin(graphics, baseX + 22, rowY + 4);
            graphics.text(
                    font,
                    MorningShippingSummaryState.formatGold(entry.gold()),
                    baseX + 36,
                    rowY + 6,
                    0xFFFFFFFF,
                    true
            );
            rowIndex++;
        }

        if (state.overflowCount() > 0) {
            int rowY = baseY + (rowIndex * MorningShippingSummaryState.ROW_HEIGHT);
            graphics.text(
                    font,
                    Component.translatable("harvestfestival.hud.shipping.more", state.overflowCount()),
                    baseX + 4,
                    rowY + 6,
                    0xFFE0E0E0,
                    true
            );
            rowIndex++;
        }

        if (state.hasTotalRow()) {
            int rowY = baseY + (rowIndex * MorningShippingSummaryState.ROW_HEIGHT);
            Component totalLabel = Component.translatable("harvestfestival.hud.shipping.total");
            graphics.text(font, totalLabel, baseX + 2, rowY + 6, 0xFFFFD54F, true);
            int coinX = baseX + 6 + font.width(totalLabel);
            drawCoin(graphics, coinX, rowY + 4);
            graphics.text(
                    font,
                    MorningShippingSummaryState.formatGold(state.payload().totalGold()),
                    coinX + 14,
                    rowY + 6,
                    0xFFFFD54F,
                    true
            );
        }
    }

    private static void drawCoin(GuiGraphicsExtractor graphics, int x, int y) {
        graphics.blit(
                RenderPipelines.GUI_TEXTURED,
                MorningShippingSummaryState.ELEMENTS_TEXTURE,
                x,
                y,
                MorningShippingSummaryState.COIN_U,
                MorningShippingSummaryState.COIN_V,
                MorningShippingSummaryState.COIN_SIZE,
                MorningShippingSummaryState.COIN_SIZE,
                MorningShippingSummaryState.TEXTURE_ATLAS_SIZE,
                MorningShippingSummaryState.TEXTURE_ATLAS_SIZE
        );
    }
}
