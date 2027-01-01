package harvestfestival.knowledge;

import harvestfestival.calendar.Season;
import org.jspecify.annotations.Nullable;

/** Pure, client-agnostic adaptive geometry calculator for {@code StatsBookScreen} in native MC logical pixels. */
public record StatsBookLayout(
        boolean compact,
        int panelX,
        int panelY,
        int panelW,
        int panelH,
        int titlePlaqueY,
        int titlePlaqueMaxW,
        int closeX,
        int closeY,
        int leftTabX,
        int rightTabX,
        int tabsStartY,
        int headerY,
        int counterPillX,
        int counterPillY,
        int counterPillMaxW,
        int searchBoxX,
        int searchBoxY,
        int searchBoxW,
        int innerX,
        int innerY,
        int innerW,
        int innerH,
        int contentX,
        int contentY,
        int contentW,
        int contentH,
        int collectionCols,
        int collectionRows,
        int collectionGridX,
        int collectionGridY,
        int collectionGridW,
        int collectionGridH,
        int footerY,
        int pagePrevX,
        int pageNextX,
        int pageCenterX,
        int columnGap,
        int columnWidth,
        int leftColumnX,
        int rightColumnX,
        int dividerX,
        int noteGridPrevX,
        int noteGridNextX,
        int noteTextPrevX,
        int noteTextNextX,
        RelationCardMetrics relationCards,
        SplitListMetrics splitList) {
    public static final int COMPACT_HEIGHT_THRESHOLD = 248;
    public static final int MAX_PANEL_WIDTH = 336;
    public static final int MIN_PANEL_WIDTH = 266;
    public static final int NORMAL_PANEL_HEIGHT = 232;
    public static final int COMPACT_PANEL_HEIGHT = 224;
    public static final int TITLE_PLAQUE_HEIGHT = 22;
    public static final int TITLE_PLAQUE_OVERHANG = 8;
    public static final int TITLE_PLAQUE_MIN_WIDTH = 128;
    public static final int CLOSE_BUTTON_SIZE = 16;
    public static final int TAB_SIZE = 26;
    public static final int TAB_OVERLAP = 0;
    public static final int TAB_PROTRUSION = TAB_SIZE;
    public static final int TAB_GAP = 4;
    public static final int TAB_STRIDE = TAB_SIZE + TAB_GAP;
    public static final int TAB_BORDER_THICKNESS = 5;
    public static final int TAB_SHADOW_WIDTH = 2;
    public static final int TAB_SELECTED_BRIDGE_WIDTH = 6;
    public static final int TAB_ICON_SIZE = 16;
    public static final int TAB_UNREAD_SIZE = 5;
    public static final int MAX_RIGHT_TABS = 5;
    public static final int COUNTER_PILL_HEIGHT = 16;
    public static final int COUNTER_PILL_MIN_WIDTH = 52;
    public static final int COUNTER_PILL_MAX_WIDTH = 116;
    public static final int SEARCH_BOX_HEIGHT = 18;
    public static final int SEARCH_ICON_SIZE = 10;
    public static final int PAGE_BUTTON_SIZE = 14;
    public static final int SLOT_SIZE = 22;
    public static final int SLOT_GAP = 2;
    public static final int SLOT_STRIDE = SLOT_SIZE + SLOT_GAP;
    public static final int PANEL_PADDING_X = 12;
    public static final int INNER_PADDING_X = 6;
    public static final int INNER_PADDING_Y = 5;
    public static final int RELATIONS_COLS = 2;
    public static final int RELATIONS_ROWS = 4;
    public static final int PORTRAIT_FRAME_INSET = 2;
    public static final int STATUS_ICON_SIZE = 12;
    public static final int HEART_SIZE = 9;
    public static final int ANIMAL_BADGE_SIZE = 9;
    public static final int LIST_ROW_HEIGHT = 22;
    public static final int LIST_ROW_GAP = 2;
    public static final int LIST_ROW_STRIDE = LIST_ROW_HEIGHT + LIST_ROW_GAP;
    public static final int SCROLLBAR_WIDTH = 8;
    public static final int SCROLLBAR_GAP = 2;
    public static final int MIN_SCROLLBAR_THUMB_HEIGHT = 18;

    /** Adaptive master-detail geometry shared by Notes and Quests (scrollable list + scrollbar + detail card). */
    public record SplitListMetrics(
            int listX,
            int listY,
            int rowW,
            int visibleRows,
            int trackX,
            int trackY,
            int trackH,
            int detailX,
            int detailY,
            int detailW,
            int detailH,
            int detailPadX,
            int detailPadY) {
        public int listHeight() {
            return visibleRows * LIST_ROW_STRIDE - LIST_ROW_GAP;
        }

        public int leftPaneWidth() {
            return rowW + SCROLLBAR_GAP + SCROLLBAR_WIDTH;
        }

        public int rowY(int visibleRow) {
            return listY + visibleRow * LIST_ROW_STRIDE;
        }

        public int rowIconX() {
            return listX + 4;
        }

        public int rowIconY(int visibleRow) {
            return rowY(visibleRow) + 3;
        }

        public int rowTextX() {
            return listX + 23;
        }

        public int rowTextMaxW(boolean hasBadge) {
            return Math.max(24, rowW - 23 - (hasBadge ? 15 : 4));
        }

        public int rowUnreadBadgeX() {
            return listX + rowW - 12;
        }

        public int detailInnerX() {
            return detailX + detailPadX;
        }

        public int detailInnerY() {
            return detailY + detailPadY;
        }

        public int detailInnerW() {
            return detailW - detailPadX * 2;
        }

        public int detailInnerH() {
            return detailH - detailPadY * 2;
        }

        public int detailInnerCenterX() {
            return detailX + detailW / 2;
        }

        public int detailInnerBottom() {
            return detailY + detailH - detailPadY;
        }

        public int detailPrevX() {
            return detailX;
        }

        public int detailNextX() {
            return detailX + detailW - PAGE_BUTTON_SIZE;
        }

        public int detailTextLinesPerPage(int headerReservedPx) {
            return Math.max(8, (detailInnerH() - headerReservedPx) / 9);
        }
    }

    /** Adaptive geometry for the 2-column card grid used in Relations (NPCs and Animals). */
    public record RelationCardMetrics(
            int cols,
            int rows,
            int gridX,
            int gridY,
            int gridW,
            int gridH,
            int cardW,
            int cardH,
            int gapX,
            int gapY,
            int cardPadX,
            int portraitFrameSize,
            int portraitGap,
            int statusIconGap,
            int heartStep,
            int animalBadgeStride) {
        public int pageSize() {
            return cols * rows;
        }

        public int cardX(int col) {
            return gridX + col * (cardW + gapX);
        }

        public int cardY(int row) {
            return gridY + row * (cardH + gapY);
        }

        public int portraitFrameX(int cardX) {
            return cardX + cardPadX;
        }

        public int portraitFrameY(int cardY) {
            return cardY + (cardH - portraitFrameSize) / 2;
        }

        public int portraitInnerSize() {
            return portraitFrameSize - PORTRAIT_FRAME_INSET * 2;
        }

        public int portraitInnerX(int cardX) {
            return portraitFrameX(cardX) + PORTRAIT_FRAME_INSET;
        }

        public int portraitInnerY(int cardY) {
            return portraitFrameY(cardY) + PORTRAIT_FRAME_INSET;
        }

        public int animalIconX(int cardX) {
            return portraitFrameX(cardX) + (portraitFrameSize - 16) / 2;
        }

        public int animalIconY(int cardY) {
            return portraitFrameY(cardY) + (portraitFrameSize - 16) / 2;
        }

        public int infoX(int cardX) {
            return portraitFrameX(cardX) + portraitFrameSize + portraitGap;
        }

        public int infoRight(int cardX) {
            return cardX + cardW - cardPadX;
        }

        public int infoWidth() {
            return cardW - (cardPadX * 2) - portraitFrameSize - portraitGap;
        }

        public int nameY(int cardY) {
            return cardY + 7;
        }

        public int statusIconY(int cardY) {
            return cardY + 5;
        }

        public int animalBadgeY(int cardY) {
            return cardY + 6;
        }

        public int heartsY(int cardY) {
            return cardY + cardH - 14;
        }

        public int heartsTotalWidth(int maxHearts) {
            return maxHearts <= 0 ? 0 : (maxHearts - 1) * heartStep + HEART_SIZE;
        }

        public int giftIconX(int cardX) {
            return infoRight(cardX) - STATUS_ICON_SIZE;
        }

        public int talkIconX(int cardX) {
            return giftIconX(cardX) - statusIconGap - STATUS_ICON_SIZE;
        }

        public int marriedBadgeX(int cardX) {
            return talkIconX(cardX) - statusIconGap - ANIMAL_BADGE_SIZE;
        }

        public int npcNameMaxWidth(boolean married) {
            return Math.max(24, (married ? marriedBadgeX(0) : talkIconX(0)) - 3 - infoX(0));
        }
    }

    public static StatsBookLayout compute(int screenWidth, int screenHeight) {
        int safeW = Math.max(320, screenWidth);
        int safeH = Math.max(240, screenHeight);
        boolean compact = safeH <= COMPACT_HEIGHT_THRESHOLD;

        int maxAvailablePanelW = Math.max(MIN_PANEL_WIDTH, safeW - 2 * (TAB_PROTRUSION + 1));
        int panelW = Math.min(MAX_PANEL_WIDTH, maxAvailablePanelW);
        int panelX = (safeW - panelW) / 2;

        int panelH = compact ? COMPACT_PANEL_HEIGHT : NORMAL_PANEL_HEIGHT;
        int totalVisualH = TITLE_PLAQUE_OVERHANG + panelH;
        int visualTop = (safeH - totalVisualH) / 2;
        int panelY = Math.max(TITLE_PLAQUE_OVERHANG, visualTop + TITLE_PLAQUE_OVERHANG);

        int titlePlaqueY = panelY - TITLE_PLAQUE_OVERHANG;
        int titlePlaqueMaxW = Math.max(TITLE_PLAQUE_MIN_WIDTH, panelW - 112);

        int closeX = panelX + panelW - 20;
        int closeY = panelY + 2;

        int leftTabX = panelX - TAB_PROTRUSION;
        int rightTabX = panelX + panelW;
        int tabsStartY = panelY + 40;

        int headerY = panelY + (compact ? 18 : 19);

        int innerX = panelX + PANEL_PADDING_X;
        int innerW = panelW - PANEL_PADDING_X * 2;

        int counterPillX = innerX;
        int counterPillY = headerY + 1;

        int searchBoxW = Math.min(132, Math.max(92, innerW / 2 - 12));
        int searchBoxX = innerX + innerW - searchBoxW;
        int searchBoxY = headerY;
        int counterPillMaxW = Math.min(
                COUNTER_PILL_MAX_WIDTH,
                Math.max(COUNTER_PILL_MIN_WIDTH, searchBoxX - counterPillX - 8));

        int innerY = headerY + SEARCH_BOX_HEIGHT + (compact ? 3 : 4);
        int footerY = panelY + panelH - 10 - PAGE_BUTTON_SIZE;
        int innerH = footerY - 3 - innerY;

        int contentX = innerX + INNER_PADDING_X;
        int contentY = innerY + INNER_PADDING_Y;
        int contentW = innerW - INNER_PADDING_X * 2;
        int contentH = innerH - INNER_PADDING_Y * 2;

        int collectionCols = Math.max(1, (contentW + SLOT_GAP) / SLOT_STRIDE);
        int collectionRows = Math.max(1, (contentH + SLOT_GAP) / SLOT_STRIDE);
        int collectionGridW = collectionCols * SLOT_STRIDE - SLOT_GAP;
        int collectionGridH = collectionRows * SLOT_STRIDE - SLOT_GAP;
        int collectionGridX = innerX + (innerW - collectionGridW) / 2;
        int collectionGridY = innerY + (innerH - collectionGridH) / 2;

        int pagePrevX = innerX + 2;
        int pageNextX = innerX + innerW - 2 - PAGE_BUTTON_SIZE;
        int pageCenterX = innerX + innerW / 2;

        int columnGap = contentW >= 260 ? 12 : 8;
        int columnWidth = (contentW - columnGap) / 2;
        int leftColumnX = contentX;
        int rightColumnX = contentX + columnWidth + columnGap;
        int dividerX = contentX + columnWidth + columnGap / 2;

        int noteGridPrevX = innerX + 2;
        int noteGridNextX = dividerX - 4 - PAGE_BUTTON_SIZE;
        int noteTextPrevX = dividerX + 4;
        int noteTextNextX = innerX + innerW - 2 - PAGE_BUTTON_SIZE;

        int relCols = RELATIONS_COLS;
        int relRows = RELATIONS_ROWS;
        int relGapX = contentW >= 260 ? 6 : 4;
        int relGapY = 3;
        int relCardW = (contentW - (relCols - 1) * relGapX) / relCols;
        int relCardH = Math.min(36, (contentH - (relRows - 1) * relGapY) / relRows);
        int relGridW = relCols * relCardW + (relCols - 1) * relGapX;
        int relGridH = relRows * relCardH + (relRows - 1) * relGapY;
        int relGridX = innerX + (innerW - relGridW) / 2;
        int relGridY = innerY + (innerH - relGridH) / 2;
        int relCardPadX = relCardW >= 130 ? 5 : 4;
        int portraitFrameSize = relCardW >= 130 ? 28 : 20;
        int portraitGap = relCardW >= 130 ? 4 : 3;
        int statusIconGap = relCardW >= 130 ? 3 : 2;
        int relInfoW = relCardW - (relCardPadX * 2) - portraitFrameSize - portraitGap;
        int heartStep = relInfoW >= 90 ? 9 : 8;
        int animalBadgeStride = relInfoW >= 95 ? 10 : 9;
        RelationCardMetrics relationCards = new RelationCardMetrics(
                relCols,
                relRows,
                relGridX,
                relGridY,
                relGridW,
                relGridH,
                relCardW,
                relCardH,
                relGapX,
                relGapY,
                relCardPadX,
                portraitFrameSize,
                portraitGap,
                statusIconGap,
                heartStep,
                animalBadgeStride);

        int splitGap = contentW >= 260 ? 6 : 4;
        int detailW = contentW >= 260 ? 156 : 128;
        int detailPadX = detailW >= 140 ? 6 : 4;
        int detailPadY = 5;
        int leftTotalW = contentW - splitGap - detailW;
        int rowW = leftTotalW - SCROLLBAR_GAP - SCROLLBAR_WIDTH;
        int visibleRows = Math.max(4, (contentH + LIST_ROW_GAP) / LIST_ROW_STRIDE);
        int listH = visibleRows * LIST_ROW_STRIDE - LIST_ROW_GAP;
        SplitListMetrics splitList = new SplitListMetrics(
                contentX,
                contentY,
                rowW,
                visibleRows,
                contentX + rowW + SCROLLBAR_GAP,
                contentY,
                listH,
                contentX + leftTotalW + splitGap,
                contentY,
                detailW,
                contentH,
                detailPadX,
                detailPadY);

        return new StatsBookLayout(
                compact,
                panelX,
                panelY,
                panelW,
                panelH,
                titlePlaqueY,
                titlePlaqueMaxW,
                closeX,
                closeY,
                leftTabX,
                rightTabX,
                tabsStartY,
                headerY,
                counterPillX,
                counterPillY,
                counterPillMaxW,
                searchBoxX,
                searchBoxY,
                searchBoxW,
                innerX,
                innerY,
                innerW,
                innerH,
                contentX,
                contentY,
                contentW,
                contentH,
                collectionCols,
                collectionRows,
                collectionGridX,
                collectionGridY,
                collectionGridW,
                collectionGridH,
                footerY,
                pagePrevX,
                pageNextX,
                pageCenterX,
                columnGap,
                columnWidth,
                leftColumnX,
                rightColumnX,
                dividerX,
                noteGridPrevX,
                noteGridNextX,
                noteTextPrevX,
                noteTextNextX,
                relationCards,
                splitList);
    }

    public int collectionPageSize() {
        return collectionCols * collectionRows;
    }

    public int collectionSlotX(int col) {
        return collectionGridX + col * SLOT_STRIDE;
    }

    public int collectionSlotY(int row) {
        return collectionGridY + row * SLOT_STRIDE;
    }

    public int leftTabY(int index) {
        return tabsStartY + index * TAB_STRIDE;
    }

    public int rightTabY(int index) {
        return tabsStartY + index * TAB_STRIDE;
    }

    public int panelBottom() {
        return panelY + panelH;
    }

    public int contentBottom() {
        return contentY + contentH;
    }

    public int titlePlaqueBottom() {
        return titlePlaqueY + TITLE_PLAQUE_HEIGHT;
    }

    public int titlePlaqueWidth(int textWidth) {
        return Math.clamp(textWidth + 28, TITLE_PLAQUE_MIN_WIDTH, titlePlaqueMaxW);
    }

    public int titlePlaqueX(int plaqueWidth) {
        return panelX + (panelW - plaqueWidth) / 2;
    }

    public int counterPillWidth(int textWidth) {
        return Math.clamp(textWidth + 16, COUNTER_PILL_MIN_WIDTH, counterPillMaxW);
    }

    public int searchEditX() {
        return searchBoxX + 16;
    }

    public int searchEditY() {
        return searchBoxY + 5;
    }

    public int searchEditW() {
        return Math.max(24, searchBoxW - 20);
    }

    public int relationsRowsPerColumn() {
        return relationCards.rows();
    }

    public int relationsPageSize() {
        return relationCards.pageSize();
    }

    public int questsRowsPerColumn() {
        return Math.max(4, Math.min(6, contentH / 24));
    }

    public int notesGridSlotStride() {
        return columnWidth >= 126 ? 18 : 16;
    }

    public int notesGridRows() {
        return Math.max(6, Math.min(8, (contentH + 2) / notesGridSlotStride()));
    }

    public int noteTextLinesPerPage() {
        return Math.min(StatsBookModel.NOTE_TEXT_LINES_PER_PAGE, splitList.detailTextLinesPerPage(14));
    }

    public static int tabIconX(int tabX, boolean leftSide) {
        return leftSide ? tabX + 7 : tabX + 3;
    }

    public static int tabIconY(int tabY) {
        return tabY + TAB_BORDER_THICKNESS;
    }

    public static int tabHoverX(int tabX, boolean leftSide) {
        return leftSide ? tabX + TAB_BORDER_THICKNESS : tabX + TAB_SHADOW_WIDTH;
    }

    public static int tabHoverY(int tabY) {
        return tabY + TAB_BORDER_THICKNESS;
    }

    public static int tabHoverW() {
        return TAB_SIZE - TAB_BORDER_THICKNESS - TAB_SHADOW_WIDTH;
    }

    public static int tabHoverH() {
        return TAB_SIZE - (TAB_BORDER_THICKNESS * 2);
    }

    public static int tabUnreadX(int tabX, boolean leftSide) {
        return leftSide ? tabX + 18 : tabX + 15;
    }

    public static int tabUnreadY(int tabY) {
        return tabY + TAB_BORDER_THICKNESS;
    }

    public static String seasonalCornerSpritePath(String cornerName, @Nullable Season season) {
        Season effective = season == null ? Season.SPRING : season;
        return "calendar/seasons/" + effective.serializedName() + "/" + cornerName;
    }
}
