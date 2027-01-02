package harvestfestival.knowledge;

import harvestfestival.calendar.Season;
import org.jspecify.annotations.Nullable;

/** Pure, client-agnostic adaptive open-book geometry calculator for {@code StatsBookScreen} in native MC logical pixels. */
public record StatsBookLayout(
        boolean compact,
        int bookX,
        int bookY,
        int bookW,
        int bookH,
        int closeX,
        int closeY,
        int leftTabX,
        int rightTabX,
        int tabsStartY,
        int leftPageX,
        int rightPageX,
        int pageW,
        int pageTopY,
        int pageBottomY,
        int headerDividerY,
        int bodyTopY,
        int footerY,
        int leftPagePrevX,
        int leftPageNextX,
        int leftPageCenterX,
        int rightPagePrevX,
        int rightPageNextX,
        int rightPageCenterX,
        int searchBoxX,
        int searchBoxY,
        int searchBoxW,
        int collectionCols,
        int collectionRows,
        int collectionGridX,
        int collectionGridY,
        int collectionGridW,
        int collectionGridH,
        RelationRowMetrics relationRows,
        BookListMetrics noteList,
        BookListMetrics questList) {
    public static final int BOOK_FULL_WIDTH = 316;
    public static final int BOOK_MIN_WIDTH = 266;
    public static final int BOOK_HEIGHT = 196;
    public static final int CLOSE_BUTTON_SIZE = 16;
    public static final int TAB_SIZE = 26;
    public static final int TAB_OVERLAP = 0;
    public static final int TAB_PROTRUSION = TAB_SIZE;
    public static final int TAB_GAP = 3;
    public static final int TAB_STRIDE = TAB_SIZE + TAB_GAP;
    public static final int TAB_BORDER_THICKNESS = 5;
    public static final int TAB_SHADOW_WIDTH = 2;
    public static final int TAB_BOOK_BRIDGE_WIDTH = 9;
    public static final int TAB_ICON_SIZE = 16;
    public static final int TAB_UNREAD_SIZE = 5;
    public static final int MAX_RIGHT_TABS = 5;
    public static final int SEARCH_BOX_HEIGHT = 16;
    public static final int SEARCH_ICON_SIZE = 10;
    public static final int PAGE_BUTTON_SIZE = 14;
    public static final int SLOT_SIZE = 20;
    public static final int SLOT_GAP = 2;
    public static final int SLOT_STRIDE = SLOT_SIZE + SLOT_GAP;
    public static final int RELATIONS_ROWS_PER_PAGE = 4;
    public static final int RELATIONS_SPREAD_SIZE = RELATIONS_ROWS_PER_PAGE * 2;
    public static final int PORTRAIT_FRAME_INSET = 4;
    public static final int STATUS_ICON_SIZE = 12;
    public static final int HEART_SIZE = 9;
    public static final int ANIMAL_BADGE_SIZE = 9;
    public static final int NOTE_ROW_HEIGHT = 20;
    public static final int NOTE_ROW_STRIDE = 21;
    public static final int QUEST_ROW_HEIGHT = 22;
    public static final int QUEST_ROW_STRIDE = 24;
    public static final int SCROLLBAR_WIDTH = 6;
    public static final int SCROLLBAR_GAP = 2;
    public static final int MIN_SCROLLBAR_THUMB_HEIGHT = 18;

    /** Adaptive geometry for the open-book scrollable list on the left page and detail area on the right page. */
    public record BookListMetrics(
            int listX,
            int listY,
            int rowW,
            int rowH,
            int rowStride,
            int visibleRows,
            int trackX,
            int trackY,
            int trackH,
            int detailX,
            int detailY,
            int detailW,
            int detailH) {
        public int listHeight() {
            return visibleRows * rowStride - (rowStride - rowH);
        }

        public int rowY(int visibleRow) {
            return listY + visibleRow * rowStride;
        }

        public int rowIconX() {
            return listX + 3;
        }

        public int rowIconY(int visibleRow) {
            return rowY(visibleRow) + (rowH - 16) / 2;
        }

        public int rowTextX() {
            return listX + 21;
        }

        public int rowTextMaxW(boolean hasBadge) {
            return Math.max(24, rowW - 21 - (hasBadge ? 13 : 3));
        }

        public int rowUnreadBadgeX() {
            return listX + rowW - 10;
        }

        public int detailCenterX() {
            return detailX + detailW / 2;
        }

        public int detailBottom() {
            return detailY + detailH;
        }

        public int detailTextLinesPerPage(int headerReservedPx) {
            return Math.max(6, (detailH - headerReservedPx) / 9);
        }
    }

    /** Adaptive geometry for the 4+4 Relations rows rendered across the left and right book pages. */
    public record RelationRowMetrics(
            int rowsPerPage,
            int leftX,
            int rightX,
            int startY,
            int rowW,
            int rowH,
            int rowStride,
            int portraitFrameSize,
            int portraitGap,
            int statusIconGap,
            int heartStep,
            int animalBadgeStride) {
        public int spreadSize() {
            return rowsPerPage * 2;
        }

        public int pageX(int indexOnSpread) {
            return indexOnSpread < rowsPerPage ? leftX : rightX;
        }

        public int rowY(int rowOnPage) {
            return startY + rowOnPage * rowStride;
        }

        public int rowIndexOnPage(int indexOnSpread) {
            return indexOnSpread < rowsPerPage ? indexOnSpread : indexOnSpread - rowsPerPage;
        }

        public int rowBottom(int rowOnPage) {
            return rowY(rowOnPage) + rowH;
        }

        public int portraitFrameX(int rowX) {
            return rowX;
        }

        public int portraitFrameY(int rowY) {
            return rowY + (rowH - portraitFrameSize) / 2;
        }

        public int portraitInnerSize() {
            return portraitFrameSize - PORTRAIT_FRAME_INSET * 2;
        }

        public int portraitInnerX(int rowX) {
            return portraitFrameX(rowX) + PORTRAIT_FRAME_INSET;
        }

        public int portraitInnerY(int rowY) {
            return portraitFrameY(rowY) + PORTRAIT_FRAME_INSET;
        }

        public int animalIconX(int rowX) {
            return portraitFrameX(rowX) + (portraitFrameSize - 16) / 2;
        }

        public int animalIconY(int rowY) {
            return portraitFrameY(rowY) + (portraitFrameSize - 16) / 2;
        }

        public int infoX(int rowX) {
            return portraitFrameX(rowX) + portraitFrameSize + portraitGap;
        }

        public int infoRight(int rowX) {
            return rowX + rowW;
        }

        public int infoWidth() {
            return rowW - portraitFrameSize - portraitGap;
        }

        public int nameY(int rowY) {
            return rowY + 6;
        }

        public int statusIconY(int rowY) {
            return rowY + 4;
        }

        public int animalBadgeY(int rowY) {
            return rowY + 5;
        }

        public int heartsY(int rowY) {
            return rowY + rowH - 12;
        }

        public int heartsTotalWidth(int maxHearts) {
            return maxHearts <= 0 ? 0 : (maxHearts - 1) * heartStep + HEART_SIZE;
        }

        public int giftIconX(int rowX) {
            return infoRight(rowX) - STATUS_ICON_SIZE;
        }

        public int talkIconX(int rowX) {
            return giftIconX(rowX) - statusIconGap - STATUS_ICON_SIZE;
        }

        public int marriedBadgeX(int rowX) {
            return talkIconX(rowX) - statusIconGap - ANIMAL_BADGE_SIZE;
        }

        public int npcNameMaxWidth(boolean married) {
            return Math.max(20, (married ? marriedBadgeX(0) : talkIconX(0)) - 2 - infoX(0));
        }
    }

    public static StatsBookLayout compute(int screenWidth, int screenHeight) {
        int safeW = Math.max(320, screenWidth);
        int safeH = Math.max(240, screenHeight);

        int maxAvailableW = Math.max(BOOK_MIN_WIDTH, safeW - 2 * (TAB_PROTRUSION + 1));
        int bookW = Math.min(BOOK_FULL_WIDTH, maxAvailableW);
        int bookH = BOOK_HEIGHT;
        int bookX = (safeW - bookW) / 2;
        int bookY = Math.max(0, (safeH - bookH) / 2);
        boolean fullScale = bookW == BOOK_FULL_WIDTH;
        boolean compact = !fullScale;

        int closeX = bookX + bookW - 28;
        int closeY = bookY + 10;

        int leftTabX = bookX - TAB_PROTRUSION;
        int rightTabX = bookX + bookW;
        int tabsStartY = bookY + 18;

        int leftPageX = fullScale ? bookX + 14 : bookX + 11;
        int pageW = fullScale ? 136 : (bookW / 2) - 11 - 6;
        int rightPageX = fullScale ? bookX + 166 : bookX + (bookW / 2) + 6;
        int pageTopY = bookY + 10;
        int pageBottomY = bookY + 184;
        int headerDividerY = bookY + 28;
        int bodyTopY = bookY + 31;
        int footerY = bookY + 170;

        int leftPagePrevX = leftPageX;
        int leftPageNextX = leftPageX + pageW - PAGE_BUTTON_SIZE;
        int leftPageCenterX = leftPageX + pageW / 2;
        int rightPagePrevX = rightPageX;
        int rightPageNextX = rightPageX + pageW - PAGE_BUTTON_SIZE;
        int rightPageCenterX = rightPageX + pageW / 2;

        int searchBoxX = rightPageX;
        int searchBoxY = pageTopY;
        int searchBoxW = Math.max(48, closeX - 4 - rightPageX);

        int bodyH = footerY - 3 - bodyTopY;
        int collectionCols = Math.max(1, (pageW + SLOT_GAP) / SLOT_STRIDE);
        int collectionRows = Math.max(1, (bodyH + SLOT_GAP) / SLOT_STRIDE);
        int collectionGridW = collectionCols * SLOT_STRIDE - SLOT_GAP;
        int collectionGridH = collectionRows * SLOT_STRIDE - SLOT_GAP;
        int collectionGridX = leftPageX + (pageW - collectionGridW) / 2;
        int collectionGridY = bodyTopY + (bodyH - collectionGridH) / 2;

        int portraitFrameSize = pageW >= 124 ? 32 : 24;
        int portraitGap = pageW >= 124 ? 4 : 3;
        int statusIconGap = pageW >= 124 ? 3 : 2;
        int relInfoW = pageW - portraitFrameSize - portraitGap;
        int heartStep = relInfoW >= 92 ? 9 : 8;
        int animalBadgeStride = relInfoW >= 100 ? 10 : 9;
        RelationRowMetrics relationRows = new RelationRowMetrics(
                RELATIONS_ROWS_PER_PAGE,
                leftPageX,
                rightPageX,
                bodyTopY,
                pageW,
                32,
                34,
                portraitFrameSize,
                portraitGap,
                statusIconGap,
                heartStep,
                animalBadgeStride);

        int listAvailableH = pageBottomY - 2 - bodyTopY;
        int listRowW = pageW - SCROLLBAR_GAP - SCROLLBAR_WIDTH;
        int trackX = leftPageX + pageW - SCROLLBAR_WIDTH;

        int noteVisibleRows = Math.max(5, Math.min(7, (listAvailableH + (NOTE_ROW_STRIDE - NOTE_ROW_HEIGHT)) / NOTE_ROW_STRIDE));
        int noteListH = noteVisibleRows * NOTE_ROW_STRIDE - (NOTE_ROW_STRIDE - NOTE_ROW_HEIGHT);
        BookListMetrics noteList = new BookListMetrics(
                leftPageX,
                bodyTopY,
                listRowW,
                NOTE_ROW_HEIGHT,
                NOTE_ROW_STRIDE,
                noteVisibleRows,
                trackX,
                bodyTopY,
                noteListH,
                rightPageX,
                bodyTopY,
                pageW,
                bodyH);

        int questVisibleRows = Math.max(4, Math.min(6, (listAvailableH + (QUEST_ROW_STRIDE - QUEST_ROW_HEIGHT)) / QUEST_ROW_STRIDE));
        int questListH = questVisibleRows * QUEST_ROW_STRIDE - (QUEST_ROW_STRIDE - QUEST_ROW_HEIGHT);
        BookListMetrics questList = new BookListMetrics(
                leftPageX,
                bodyTopY,
                listRowW,
                QUEST_ROW_HEIGHT,
                QUEST_ROW_STRIDE,
                questVisibleRows,
                trackX,
                bodyTopY,
                questListH,
                rightPageX,
                bodyTopY,
                pageW,
                bodyH);

        return new StatsBookLayout(
                compact,
                bookX,
                bookY,
                bookW,
                bookH,
                closeX,
                closeY,
                leftTabX,
                rightTabX,
                tabsStartY,
                leftPageX,
                rightPageX,
                pageW,
                pageTopY,
                pageBottomY,
                headerDividerY,
                bodyTopY,
                footerY,
                leftPagePrevX,
                leftPageNextX,
                leftPageCenterX,
                rightPagePrevX,
                rightPageNextX,
                rightPageCenterX,
                searchBoxX,
                searchBoxY,
                searchBoxW,
                collectionCols,
                collectionRows,
                collectionGridX,
                collectionGridY,
                collectionGridW,
                collectionGridH,
                relationRows,
                noteList,
                questList);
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

    public int bookBottom() {
        return bookY + bookH;
    }

    public int bodyHeight() {
        return footerY - 3 - bodyTopY;
    }

    public int bodyBottom() {
        return footerY - 3;
    }

    public int searchEditX() {
        return searchBoxX + 15;
    }

    public int searchEditY() {
        return searchBoxY + 4;
    }

    public int searchEditW() {
        return Math.max(24, searchBoxW - 19);
    }

    public int relationsPageSize() {
        return relationRows.spreadSize();
    }

    public int noteTextLinesPerPage() {
        return Math.min(StatsBookModel.NOTE_TEXT_LINES_PER_PAGE, noteList.detailTextLinesPerPage(14));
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
