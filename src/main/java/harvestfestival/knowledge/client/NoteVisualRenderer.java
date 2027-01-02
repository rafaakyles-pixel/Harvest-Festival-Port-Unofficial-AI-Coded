package harvestfestival.knowledge.client;

import harvestfestival.core.HfCore;
import harvestfestival.knowledge.NoteVisualModel;
import harvestfestival.knowledge.NoteVisualModel.RepairRow;
import harvestfestival.knowledge.NoteVisualModel.UpgradeRow;
import harvestfestival.knowledge.NoteVisualModel.VisualKind;
import harvestfestival.tools.ToolServiceOps.ToolFamily;
import java.text.DecimalFormat;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Renders visual diagrams for upgrading, repairing, and secret cursed tool notes inside StatsBookScreen. */
final class NoteVisualRenderer {
    private static final Identifier GUI_ELEMENTS_TEXTURE =
            Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "textures/gui/gui_elements.png");
    private static final int TEXTURE_SIZE = 256;
    private static final int PRICE_COLOR = 0xFF4A311C;
    private static final float PRICE_SCALE = 0.75F;
    private static final long CYCLE_MILLIS = 2000L;
    private static final DecimalFormat NUMBER_FORMAT = new DecimalFormat("#,###");

    private NoteVisualRenderer() {}

    static void render(
            GuiGraphicsExtractor graphics,
            Font font,
            Identifier noteId,
            int rightPageX,
            int rightPageCenter,
            int textBottomY,
            int contentBottomY,
            int mouseX,
            int mouseY) {
        VisualKind kind = NoteVisualModel.visualKindFor(noteId);
        if (kind == VisualKind.NONE) {
            return;
        }
        ToolFamily family = NoteVisualModel.familyForStep(System.currentTimeMillis() / CYCLE_MILLIS);
        switch (kind) {
            case UPGRADING -> renderUpgrading(graphics, font, family, rightPageX, rightPageCenter, textBottomY, contentBottomY, mouseX, mouseY);
            case REPAIRING -> renderRepairing(graphics, font, family, rightPageX, rightPageCenter, textBottomY, contentBottomY, mouseX, mouseY);
            case CURSED_TOOLS -> renderCursedTools(graphics, font, rightPageCenter, textBottomY, contentBottomY, mouseX, mouseY);
            case NONE -> {}
        }
    }

    private static void renderUpgrading(
            GuiGraphicsExtractor graphics,
            Font font,
            ToolFamily family,
            int rightPageX,
            int rightPageCenter,
            int textBottomY,
            int contentBottomY,
            int mouseX,
            int mouseY) {
        List<UpgradeRow> rows = NoteVisualModel.upgradeRows(family);
        int startY = textBottomY + 4;
        int available = Math.max(68, contentBottomY - startY);
        int rowStep = Math.min(18, Math.max(14, available / rows.size()));
        int baseX = Math.max(rightPageX, rightPageCenter - 59);
        for (int i = 0; i < rows.size(); i++) {
            UpgradeRow row = rows.get(i);
            int y = startY + (i * rowStep);
            ItemStack matStack = resolveItemStack(row.materialId(), row.materialCount());
            ItemStack fromStack = new ItemStack(row.fromTool());
            ItemStack toStack = new ItemStack(row.toTool());

            graphics.item(matStack, baseX, y);
            if (row.materialCount() > 1) {
                graphics.itemDecorations(font, matStack, baseX, y);
            }
            drawCoinAndPrice(graphics, font, baseX + 17, y, row.goldCost());
            graphics.item(fromStack, baseX + 68, y);
            drawArrow(graphics, baseX + 85, y + 3);
            graphics.item(toStack, baseX + 101, y);

            checkItemTooltip(graphics, font, matStack, baseX, y, mouseX, mouseY);
            checkItemTooltip(graphics, font, fromStack, baseX + 68, y, mouseX, mouseY);
            checkItemTooltip(graphics, font, toStack, baseX + 101, y, mouseX, mouseY);
        }
    }

    private static void renderRepairing(
            GuiGraphicsExtractor graphics,
            Font font,
            ToolFamily family,
            int rightPageX,
            int rightPageCenter,
            int textBottomY,
            int contentBottomY,
            int mouseX,
            int mouseY) {
        List<RepairRow> rows = NoteVisualModel.repairRows(family);
        int startY = textBottomY + 4;
        int available = Math.max(78, contentBottomY - startY);
        int rowStep = Math.min(17, Math.max(13, available / rows.size()));
        int baseX = Math.max(rightPageX, rightPageCenter - 59);
        for (int i = 0; i < rows.size(); i++) {
            RepairRow row = rows.get(i);
            int y = startY + (i * rowStep);
            ItemStack matStack = resolveItemStack(row.materialId(), 1);
            ItemStack toolStack = new ItemStack(row.tool());

            graphics.item(matStack, baseX, y);
            drawCoinAndPrice(graphics, font, baseX + 17, y, row.goldCost());
            graphics.item(toolStack, baseX + 68, y);
            drawArrow(graphics, baseX + 85, y + 3);
            graphics.item(toolStack, baseX + 101, y);

            checkItemTooltip(graphics, font, matStack, baseX, y, mouseX, mouseY);
            checkItemTooltip(graphics, font, toolStack, baseX + 68, y, mouseX, mouseY);
            checkItemTooltip(graphics, font, toolStack, baseX + 101, y, mouseX, mouseY);
        }
    }

    private static void renderCursedTools(
            GuiGraphicsExtractor graphics,
            Font font,
            int rightPageCenter,
            int textBottomY,
            int contentBottomY,
            int mouseX,
            int mouseY) {
        List<Item> tools = NoteVisualModel.cursedToolRow();
        int startX = rightPageCenter - 52;
        int y = Math.min(contentBottomY - 17, textBottomY + 6);
        for (int i = 0; i < tools.size(); i++) {
            int x = startX + (i * 22);
            ItemStack stack = new ItemStack(tools.get(i));
            graphics.item(stack, x, y);
            checkItemTooltip(graphics, font, stack, x, y, mouseX, mouseY);
        }
    }

    private static void drawCoinAndPrice(
            GuiGraphicsExtractor graphics, Font font, int x, int y, long goldCost) {
        graphics.blit(
                RenderPipelines.GUI_TEXTURED,
                GUI_ELEMENTS_TEXTURE,
                x,
                y + 2,
                244.0F,
                0.0F,
                12,
                12,
                TEXTURE_SIZE,
                TEXTURE_SIZE);
        String priceText = formatGold(goldCost);
        graphics.pose().pushMatrix();
        graphics.pose().translate(x + 13.0F, y + 5.0F);
        graphics.pose().scale(PRICE_SCALE, PRICE_SCALE);
        graphics.text(font, priceText, 0, 0, PRICE_COLOR, false);
        graphics.pose().popMatrix();
    }

    private static void drawArrow(GuiGraphicsExtractor graphics, int x, int y) {
        graphics.blit(
                RenderPipelines.GUI_TEXTURED,
                StatsBookScreen.LEFT_BOOK_TEXTURE,
                x,
                y,
                0.0F,
                235.0F,
                15,
                10,
                TEXTURE_SIZE,
                TEXTURE_SIZE);
    }

    private static void checkItemTooltip(
            GuiGraphicsExtractor graphics,
            Font font,
            ItemStack stack,
            int x,
            int y,
            int mouseX,
            int mouseY) {
        if (!stack.isEmpty() && mouseX >= x && mouseY >= y && mouseX < x + 16 && mouseY < y + 16) {
            graphics.setTooltipForNextFrame(font, stack.getHoverName(), mouseX, mouseY);
        }
    }

    private static ItemStack resolveItemStack(Identifier itemId, int count) {
        Item item = BuiltInRegistries.ITEM.getOptional(itemId).orElse(Items.BARRIER);
        return item == Items.AIR ? new ItemStack(Items.BARRIER, count) : new ItemStack(item, count);
    }

    private static String formatGold(long amount) {
        return String.format(Locale.ROOT, "%s", NUMBER_FORMAT.format(amount));
    }
}
