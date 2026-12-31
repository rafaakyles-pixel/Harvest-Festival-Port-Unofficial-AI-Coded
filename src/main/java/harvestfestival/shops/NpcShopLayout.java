package harvestfestival.shops;

/** Pure, client-agnostic adaptive geometry calculator for {@code NpcShopScreen} in native MC logical pixels. */
public record NpcShopLayout(
        boolean compact,
        boolean hasTabs,
        int visibleRows,
        int panelX,
        int panelY,
        int panelW,
        int panelH,
        int titlePlaqueY,
        int titlePlaqueMaxW,
        int portraitX,
        int portraitY,
        int portraitW,
        int portraitH,
        int goldPillY,
        int goldPillRight,
        int goldPillMaxW,
        int dialogueX,
        int dialogueY,
        int dialogueW,
        int dialogueH,
        int dialogueTailX,
        int dialogueTailY,
        int dialogueLine1Y,
        int dialogueLine2Y,
        int listBoxX,
        int listBoxY,
        int listBoxW,
        int listBoxH,
        int listInnerHeight,
        int rowsX,
        int rowsY,
        int rowWidth,
        int actionX,
        int scrollX,
        int trackY,
        int trackHeight,
        int tabsX,
        int tabsY,
        int closeX,
        int closeY) {
    public static final int COMPACT_HEIGHT_THRESHOLD = 248;
    public static final int MAX_PANEL_WIDTH = 384;
    public static final int MIN_PANEL_WIDTH = 316;
    public static final int TITLE_PLAQUE_HEIGHT = 22;
    public static final int TITLE_PLAQUE_OVERHANG = 8;
    public static final int TITLE_PLAQUE_MIN_WIDTH = 128;
    public static final int GOLD_PILL_HEIGHT = 18;
    public static final int GOLD_PILL_MIN_WIDTH = 64;
    public static final int COIN_ICON_SIZE = 12;
    public static final int ROW_HEIGHT = 22;
    public static final int ROW_GAP = 2;
    public static final int ROW_STRIDE = ROW_HEIGHT + ROW_GAP;
    public static final int SCROLLBAR_WIDTH = 8;
    public static final int ACTION_BUTTON_WIDTH = 52;
    public static final int ACTION_BUTTON_HEIGHT = 16;
    public static final int TAB_BUTTON_WIDTH = 64;
    public static final int TAB_BUTTON_HEIGHT = 18;
    public static final int TAB_BUTTON_GAP = 4;
    public static final int CLOSE_BUTTON_SIZE = 16;
    public static final int DIALOGUE_TAIL_WIDTH = 8;
    public static final int DIALOGUE_TAIL_HEIGHT = 9;
    public static final int NPC_LABEL_HEIGHT = 16;
    public static final int NPC_LABEL_MIN_WIDTH = 36;
    public static final int NPC_LABEL_MIN_RENDER_WIDTH = 18;
    public static final int NPC_LABEL_PADDING_X = 7;
    public static final int NPC_LABEL_GAP = 4;

    public record PortraitFraming(int size, float offsetY) {}

    public static int visibleRowsFor(int screenHeight, boolean hasTabs) {
        boolean compact = Math.max(220, screenHeight) <= COMPACT_HEIGHT_THRESHOLD;
        if (hasTabs) {
            return compact ? 4 : 5;
        }
        return compact ? 5 : 6;
    }

    public static NpcShopLayout compute(int screenWidth, int screenHeight, boolean hasTabs) {
        int safeW = Math.max(240, screenWidth);
        int safeH = Math.max(220, screenHeight);
        boolean compact = safeH <= COMPACT_HEIGHT_THRESHOLD;
        int visibleRows = visibleRowsFor(safeH, hasTabs);

        int panelW = Math.min(MAX_PANEL_WIDTH, Math.max(240, safeW - 16));
        int panelX = (safeW - panelW) / 2;

        int headerTopOffset = compact ? 15 : 16;
        int portraitW = compact ? 48 : 54;
        int portraitH = compact ? 50 : 52;
        int dialogueH = compact ? 30 : 32;
        int dialogueTopOffset = headerTopOffset + GOLD_PILL_HEIGHT + 2;
        int headerBottomOffset = Math.max(headerTopOffset + portraitH, dialogueTopOffset + dialogueH);

        int listBoxTopOffset = headerBottomOffset + 4;
        int listInnerHeight = visibleRows * ROW_HEIGHT + (visibleRows - 1) * ROW_GAP;
        int listBoxH = listInnerHeight + 8;

        int footerBottomPadding = compact ? 11 : 12;
        int tabsTopOffset = listBoxTopOffset + listBoxH + 4;
        int panelH = hasTabs
                ? tabsTopOffset + TAB_BUTTON_HEIGHT + footerBottomPadding
                : listBoxTopOffset + listBoxH + footerBottomPadding;

        int totalVisualH = TITLE_PLAQUE_OVERHANG + panelH;
        int visualTop = (safeH - totalVisualH) / 2;
        int panelY = Math.max(TITLE_PLAQUE_OVERHANG, visualTop + TITLE_PLAQUE_OVERHANG);
        int titlePlaqueY = panelY - TITLE_PLAQUE_OVERHANG;
        int titlePlaqueMaxW = Math.max(TITLE_PLAQUE_MIN_WIDTH, panelW - 140);

        int portraitX = panelX + 12;
        int portraitY = panelY + headerTopOffset;

        int closeX = panelX + panelW - 20;
        int closeY = panelY + 2;

        int goldPillY = panelY + headerTopOffset;
        int goldPillRight = closeX - 4;

        int dialogueX = portraitX + portraitW + 8;
        int dialogueY = panelY + dialogueTopOffset;
        int dialogueW = (panelX + panelW - 12) - dialogueX;
        int dialogueTailX = dialogueX - 6;
        int dialogueTailY = dialogueY + (dialogueH - DIALOGUE_TAIL_HEIGHT) / 2;
        int dialogueLine1Y = dialogueY + (compact ? 5 : 6);
        int dialogueLine2Y = dialogueY + (compact ? 16 : 18);

        int goldPillMaxW = Math.max(GOLD_PILL_MIN_WIDTH, goldPillRight - dialogueX);

        int listBoxX = panelX + 12;
        int listBoxY = panelY + listBoxTopOffset;
        int listBoxW = panelW - 24;

        int rowsX = listBoxX + 4;
        int rowsY = listBoxY + 4;
        int scrollX = listBoxX + listBoxW - 4 - SCROLLBAR_WIDTH;
        int rowWidth = scrollX - rowsX - 4;
        int actionX = rowsX + rowWidth - ACTION_BUTTON_WIDTH - 4;
        int trackY = rowsY;
        int trackHeight = listInnerHeight;

        int totalTabsW = TAB_BUTTON_WIDTH * 2 + TAB_BUTTON_GAP;
        int tabsX = panelX + (panelW - totalTabsW) / 2;
        int tabsY = panelY + tabsTopOffset;

        return new NpcShopLayout(
                compact,
                hasTabs,
                visibleRows,
                panelX,
                panelY,
                panelW,
                panelH,
                titlePlaqueY,
                titlePlaqueMaxW,
                portraitX,
                portraitY,
                portraitW,
                portraitH,
                goldPillY,
                goldPillRight,
                goldPillMaxW,
                dialogueX,
                dialogueY,
                dialogueW,
                dialogueH,
                dialogueTailX,
                dialogueTailY,
                dialogueLine1Y,
                dialogueLine2Y,
                listBoxX,
                listBoxY,
                listBoxW,
                listBoxH,
                listInnerHeight,
                rowsX,
                rowsY,
                rowWidth,
                actionX,
                scrollX,
                trackY,
                trackHeight,
                tabsX,
                tabsY,
                closeX,
                closeY);
    }

    public int titlePlaqueWidth(int textWidth) {
        return Math.clamp(textWidth + 28, TITLE_PLAQUE_MIN_WIDTH, titlePlaqueMaxW);
    }

    public int titlePlaqueX(int plaqueWidth) {
        return panelX + (panelW - plaqueWidth) / 2;
    }

    public int goldPillWidth(int goldTextWidth) {
        return Math.clamp(5 + COIN_ICON_SIZE + 4 + goldTextWidth + 7, GOLD_PILL_MIN_WIDTH, goldPillMaxW);
    }

    public int goldPillX(int pillWidth) {
        return goldPillRight - pillWidth;
    }

    public int npcLabelX() {
        return dialogueX;
    }

    public int npcLabelY() {
        return goldPillY + 2;
    }

    public int npcLabelMaxWidth(int goldPillWidth) {
        return Math.max(0, goldPillX(goldPillWidth) - npcLabelX() - NPC_LABEL_GAP);
    }

    public int npcLabelWidth(int textWidth, int goldPillWidth) {
        int maxW = npcLabelMaxWidth(goldPillWidth);
        if (maxW <= 0) {
            return 0;
        }
        int desired = Math.max(NPC_LABEL_MIN_WIDTH, textWidth + NPC_LABEL_PADDING_X * 2);
        return Math.min(desired, maxW);
    }

    public PortraitFraming portraitFraming(boolean baby) {
        if (baby) {
            return compact ? new PortraitFraming(56, 0.28F) : new PortraitFraming(62, 0.28F);
        }
        return compact ? new PortraitFraming(50, 0.67F) : new PortraitFraming(56, 0.67F);
    }

    public int sellTabX() {
        return tabsX + TAB_BUTTON_WIDTH + TAB_BUTTON_GAP;
    }

    public int panelBottom() {
        return panelY + panelH;
    }

    public int titlePlaqueBottom() {
        return titlePlaqueY + TITLE_PLAQUE_HEIGHT;
    }
}
