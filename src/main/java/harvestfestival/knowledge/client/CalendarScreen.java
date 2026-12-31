package harvestfestival.knowledge.client;

import com.mojang.blaze3d.platform.InputConstants;
import harvestfestival.calendar.BirthdayDate;
import harvestfestival.calendar.CalendarDate;
import harvestfestival.core.HfCore;
import harvestfestival.knowledge.CalendarGridModel;
import harvestfestival.knowledge.CalendarGridModel.CalendarMarker;
import harvestfestival.knowledge.CalendarGridModel.DayCell;
import harvestfestival.knowledge.CalendarGridModel.GridPage;
import harvestfestival.knowledge.CalendarGridModel.SeasonEvent;
import harvestfestival.knowledge.CalendarGridModel.SeasonView;
import harvestfestival.knowledge.CalendarSnapshot;
import harvestfestival.knowledge.ChooseBirthdayPayload;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.Nullable;

/** Monthly seasonal calendar screen with modular nine-slice sprites, connected season borders, and scrolling events sidebar. */
public class CalendarScreen extends Screen {
    private static final Identifier SPRITE_PANEL_FRAME = sprite("calendar/panel_frame");
    private static final Identifier SPRITE_TITLE_PLAQUE = sprite("calendar/title_plaque");
    private static final Identifier SPRITE_SEASON_PILL = sprite("calendar/season_pill");
    private static final Identifier SPRITE_CALENDAR_BOX = sprite("calendar/calendar_box");
    private static final Identifier SPRITE_SIDEBAR_CARD = sprite("calendar/sidebar_card");
    private static final Identifier SPRITE_SIDEBAR_HEADER = sprite("calendar/sidebar_header");
    private static final Identifier SPRITE_ARROW_LEFT = sprite("calendar/arrow_left");
    private static final Identifier SPRITE_ARROW_LEFT_HIGHLIGHT = sprite("calendar/arrow_left_highlighted");
    private static final Identifier SPRITE_ARROW_LEFT_DISABLED = sprite("calendar/arrow_left_disabled");
    private static final Identifier SPRITE_ARROW_RIGHT = sprite("calendar/arrow_right");
    private static final Identifier SPRITE_ARROW_RIGHT_HIGHLIGHT = sprite("calendar/arrow_right_highlighted");
    private static final Identifier SPRITE_ARROW_RIGHT_DISABLED = sprite("calendar/arrow_right_disabled");
    private static final Identifier SPRITE_BTN_CLOSE = sprite("calendar/btn_close");
    private static final Identifier SPRITE_BTN_CLOSE_HIGHLIGHT = sprite("calendar/btn_close_highlighted");
    private static final Identifier SPRITE_BTN_WOOD = sprite("calendar/btn_wood");
    private static final Identifier SPRITE_BTN_WOOD_HOVER = sprite("calendar/btn_wood_hover");
    private static final Identifier SPRITE_BTN_WOOD_DISABLED = sprite("calendar/btn_wood_disabled");

    private static final Identifier SPRITE_DAY_SLOT = sprite("calendar/slots/day_slot");
    private static final Identifier SPRITE_DAY_SLOT_EMPTY = sprite("calendar/slots/day_slot_empty");
    private static final Identifier SPRITE_DAY_SLOT_HOVER = sprite("calendar/slots/day_slot_hover");
    private static final Identifier SPRITE_DAY_SLOT_TODAY = sprite("calendar/slots/day_slot_today");
    private static final Identifier SPRITE_TODAY_STAR = sprite("calendar/badges/today_star");

    private static final int PANEL_WIDTH = 348;
    private static final int BASE_PANEL_HEIGHT = 204;
    private static final int TITLE_PLAQUE_WIDTH = 116;
    private static final int SEASON_PILL_WIDTH = 114;
    private static final int CELL_SIZE = 24;
    private static final int CELL_STRIDE_X = 26;
    private static final int CELL_STRIDE_Y = 26;
    private static final int TODAY_STAR_SIZE = 8;
    private static final int EVENT_BADGE_SIZE = 7;
    private static final int ICON_SIZE = 16;
    private static final int SIDEBAR_ROW_HEIGHT = 29;
    private static final int SIDEBAR_ROW_GAP = 2;
    private static final int SIDEBAR_ROW_STRIDE = SIDEBAR_ROW_HEIGHT + SIDEBAR_ROW_GAP;
    private static final int PAGE_BAR_HEIGHT = 18;

    private static final int INK_PRIMARY = 0xFF3B2012;
    private static final int INK_MUTED = 0xFF7A5638;
    private static final int DIVIDER_COLOR = 0xFFCBB18A;
    private static final int LIGHT_WOOD_TEXT = 0xFFFFF6E3;

    private CalendarSnapshot snapshot;
    private SeasonView currentView;
    private int currentPage;
    private @Nullable GridPage currentGridPage;
    private List<DayCell> currentCells = List.of();
    private List<SeasonEvent> seasonEvents = List.of();
    private @Nullable BirthdayDate pendingSelection;
    private boolean awaitingBirthdayResponse;
    private int sidebarScrollOffset;
    private int hoveredSidebarDay = -1;
    private int hoveredSidebarIndex = -1;
    private int highlightedEventDay = -1;
    private int hoveredRowTicks;
    private @Nullable CloseButton closeButton;

    private int leftPos;
    private int topPos;
    private int rows;
    private int panelHeight;
    private int extraRowHeight;
    private int calendarBoxX;
    private int calendarBoxY;
    private int calendarBoxW;
    private int calendarBoxH;
    private int gridStartX;
    private int gridStartY;
    private int pageBarY;
    private int seasonPillX;
    private int sidebarX;
    private int sidebarY;
    private int sidebarW;
    private int sidebarH;
    private int sidebarHeaderX;
    private int sidebarHeaderY;
    private int sidebarHeaderW;
    private int sidebarHeaderH;
    private int sidebarListX;
    private int sidebarListY;
    private int sidebarListW;
    private int sidebarListH;

    public CalendarScreen(CalendarSnapshot snapshot) {
        super(Component.translatable("block.harvestfestival.calendar"));
        this.snapshot = snapshot;
        this.currentView = SeasonView.ofDate(snapshot.currentDate());
        this.currentPage = CalendarGridModel.initialPage(this.currentView, snapshot.currentDate());
    }

    public void updateSnapshot(CalendarSnapshot updated) {
        this.snapshot = updated;
        this.awaitingBirthdayResponse = false;
        if (!updated.canChooseBirthday()) {
            this.pendingSelection = null;
        }
        this.rebuildWidgets();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.hoveredSidebarIndex >= 0) {
            this.hoveredRowTicks++;
        } else {
            this.hoveredRowTicks = 0;
        }
    }

    @Override
    protected void init() {
        int daysPerSeason = this.snapshot.currentDate().daysPerSeason();
        List<DayCell> monthCells = CalendarGridModel.buildMonth(this.currentView, this.snapshot);
        int totalRows = CalendarGridModel.rowCount(this.currentView.season(), this.currentView.year(), daysPerSeason);
        GridPage page = CalendarGridModel.slicePage(monthCells, totalRows, this.currentPage);
        this.currentGridPage = page;
        this.currentPage = page.pageIndex();
        this.currentCells = page.cells();
        this.seasonEvents = CalendarGridModel.collectSeasonEvents(monthCells);

        this.rows = page.visibleRows();
        this.extraRowHeight = Math.max(0, this.rows - 5) * CELL_STRIDE_Y;
        int extraPageBarHeight = page.isPaginated() ? PAGE_BAR_HEIGHT : 0;
        this.panelHeight = BASE_PANEL_HEIGHT + this.extraRowHeight + extraPageBarHeight;
        int footerReserve = this.snapshot.canChooseBirthday() ? 24 : 12;
        this.leftPos = (this.width - PANEL_WIDTH) / 2;
        boolean compactTop = page.isPaginated() && (this.panelHeight + footerReserve + 20 > this.height);
        this.topPos = Math.max(compactTop ? 8 : 16,
                (this.height - (this.panelHeight + footerReserve)) / 2 + (compactTop ? 0 : 4));

        this.calendarBoxX = this.leftPos + 11;
        this.calendarBoxY = this.topPos + 37;
        this.calendarBoxW = 192;
        this.calendarBoxH = 154 + this.extraRowHeight + extraPageBarHeight;
        this.gridStartX = this.calendarBoxX + 6;
        this.gridStartY = this.calendarBoxY + 19;
        this.pageBarY = this.calendarBoxY + 177;
        this.seasonPillX = this.calendarBoxX + (this.calendarBoxW - SEASON_PILL_WIDTH) / 2;

        this.sidebarX = this.leftPos + 209;
        this.sidebarY = this.topPos + 34;
        this.sidebarW = 128;
        this.sidebarH = 157 + this.extraRowHeight + extraPageBarHeight;
        this.sidebarHeaderX = this.leftPos + 212;
        this.sidebarHeaderY = this.topPos + 37;
        this.sidebarHeaderW = 122;
        this.sidebarHeaderH = 16;
        this.sidebarListX = this.sidebarX + 5;
        this.sidebarListY = this.sidebarHeaderY + 19;
        this.sidebarListW = this.sidebarW - 10;
        this.sidebarListH = this.sidebarH - 27;

        clampSidebarScroll();

        NavArrowButton prevButton = new NavArrowButton(
                this.seasonPillX - 20,
                this.topPos + 17,
                true,
                Component.translatable("harvestfestival.calendar.previous"),
                () -> changeSeason(this.currentView.previous()));
        prevButton.active = this.currentView.canGoPrevious();
        this.addRenderableWidget(prevButton);

        NavArrowButton nextButton = new NavArrowButton(
                this.seasonPillX + SEASON_PILL_WIDTH + 4,
                this.topPos + 17,
                false,
                Component.translatable("harvestfestival.calendar.next"),
                () -> changeSeason(this.currentView.next()));
        this.addRenderableWidget(nextButton);

        for (DayCell cell : this.currentCells) {
            int cellX = this.gridStartX + cell.column() * CELL_STRIDE_X;
            int cellY = this.gridStartY + cell.row() * CELL_STRIDE_Y;
            this.addRenderableWidget(new DayCellButton(cellX, cellY, cell));
        }

        if (page.isPaginated()) {
            NavArrowButton prevPageButton = new NavArrowButton(
                    this.calendarBoxX + 6,
                    this.pageBarY,
                    true,
                    Component.translatable("harvestfestival.calendar.page.previous"),
                    () -> changePage(this.currentPage - 1));
            prevPageButton.active = page.hasPrevious();
            this.addRenderableWidget(prevPageButton);

            NavArrowButton nextPageButton = new NavArrowButton(
                    this.calendarBoxX + this.calendarBoxW - 22,
                    this.pageBarY,
                    false,
                    Component.translatable("harvestfestival.calendar.page.next"),
                    () -> changePage(this.currentPage + 1));
            nextPageButton.active = page.hasNext();
            this.addRenderableWidget(nextPageButton);
        }

        if (this.snapshot.canChooseBirthday()) {
            Component buttonLabel = this.pendingSelection == null
                    ? Component.translatable("harvestfestival.calendar.birthday.select_prompt")
                    : Component.translatable(
                            "harvestfestival.calendar.birthday.confirm",
                            seasonComponent(this.pendingSelection.season().serializedName()),
                            this.pendingSelection.dayFor(daysPerSeason));
            int btnWidth = 224;
            WoodenButton confirmButton = new WoodenButton(
                    this.leftPos + (PANEL_WIDTH - btnWidth) / 2,
                    this.topPos + this.panelHeight + 4,
                    btnWidth,
                    20,
                    buttonLabel,
                    () -> {
                        if (this.pendingSelection != null && !this.awaitingBirthdayResponse) {
                            this.awaitingBirthdayResponse = true;
                            ClientPacketDistributor.sendToServer(new ChooseBirthdayPayload(this.pendingSelection));
                            this.rebuildWidgets();
                        }
                    });
            confirmButton.active = this.pendingSelection != null && !this.awaitingBirthdayResponse;
            this.addRenderableWidget(confirmButton);
        }

        // Added via addWidget (not addRenderableWidget) so it renders above the seasonal corner overlays.
        this.closeButton = new CloseButton(
                this.leftPos + PANEL_WIDTH - 20,
                this.topPos + 2,
                this::onClose);
        this.addWidget(this.closeButton);
    }

    private void changeSeason(SeasonView nextView) {
        if (nextView.equals(this.currentView)) {
            return;
        }
        this.currentView = nextView;
        this.currentPage = CalendarGridModel.initialPage(nextView, this.snapshot.currentDate());
        this.sidebarScrollOffset = 0;
        this.hoveredSidebarDay = -1;
        this.hoveredSidebarIndex = -1;
        this.highlightedEventDay = -1;
        this.hoveredRowTicks = 0;
        this.rebuildWidgets();
    }

    private void changePage(int nextPage) {
        if (this.currentGridPage == null || !this.currentGridPage.isPaginated()) {
            return;
        }
        int clamped = Math.clamp(nextPage, 0, this.currentGridPage.pageCount() - 1);
        if (clamped == this.currentPage) {
            return;
        }
        this.currentPage = clamped;
        this.highlightedEventDay = -1;
        this.rebuildWidgets();
    }

    private int maxSidebarScroll() {
        int contentHeight = this.seasonEvents.size() * SIDEBAR_ROW_STRIDE - SIDEBAR_ROW_GAP;
        return Math.max(0, contentHeight - this.sidebarListH);
    }

    private void clampSidebarScroll() {
        this.sidebarScrollOffset = Math.clamp(this.sidebarScrollOffset, 0, maxSidebarScroll());
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) {
            return true;
        }
        if (event.button() == 0) {
            int idx = sidebarEventIndexAt(event.x(), event.y());
            if (idx >= 0) {
                int targetDay = this.seasonEvents.get(idx).day();
                int daysPerSeason = this.snapshot.currentDate().daysPerSeason();
                int targetPage = CalendarGridModel.pageForDay(
                        this.currentView.season(), this.currentView.year(), daysPerSeason, targetDay);
                this.highlightedEventDay = targetDay;
                if (targetPage != this.currentPage) {
                    this.currentPage = targetPage;
                    this.rebuildWidgets();
                }
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (mouseX >= this.sidebarX && mouseX < this.sidebarX + this.sidebarW
                && mouseY >= this.sidebarY && mouseY < this.sidebarY + this.sidebarH) {
            int max = maxSidebarScroll();
            if (max > 0) {
                int step = 18;
                this.sidebarScrollOffset = Math.clamp(
                        this.sidebarScrollOffset - (int) Math.signum(scrollY) * step, 0, max);
            }
            return true;
        }
        if (this.currentGridPage != null && this.currentGridPage.isPaginated()
                && mouseX >= this.calendarBoxX && mouseX < this.calendarBoxX + this.calendarBoxW
                && mouseY >= this.calendarBoxY && mouseY < this.calendarBoxY + this.calendarBoxH) {
            if (scrollY > 0.0 && this.currentGridPage.hasPrevious()) {
                changePage(this.currentPage - 1);
                return true;
            }
            if (scrollY < 0.0 && this.currentGridPage.hasNext()) {
                changePage(this.currentPage + 1);
                return true;
            }
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        if (key == InputConstants.KEY_LEFT || key == InputConstants.KEY_A) {
            if (this.currentView.canGoPrevious()) {
                changeSeason(this.currentView.previous());
                return true;
            }
        } else if (key == InputConstants.KEY_RIGHT || key == InputConstants.KEY_D) {
            changeSeason(this.currentView.next());
            return true;
        } else if (key == InputConstants.KEY_PAGEUP) {
            if (this.currentGridPage != null && this.currentGridPage.isPaginated()
                    && this.currentGridPage.hasPrevious()) {
                changePage(this.currentPage - 1);
                return true;
            }
        } else if (key == InputConstants.KEY_PAGEDOWN) {
            if (this.currentGridPage != null && this.currentGridPage.isPaginated()
                    && this.currentGridPage.hasNext()) {
                changePage(this.currentPage + 1);
                return true;
            }
        }
        return super.keyPressed(event);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, this.width, this.height, 0x55120B06);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        updateHoveredSidebarDay(mouseX, mouseY);

        // 1. Main wood/parchment panel frame
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SPRITE_PANEL_FRAME,
                this.leftPos, this.topPos, PANEL_WIDTH, this.panelHeight);

        // 2. Calendar grid box + crisp weekdays header (NO drop shadow) + empty grid slots
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SPRITE_CALENDAR_BOX,
                this.calendarBoxX, this.calendarBoxY, this.calendarBoxW, this.calendarBoxH);
        for (int col = 0; col < 7; col++) {
            Component weekday = Component.translatable(CalendarGridModel.weekdayShortKey(col));
            int cx = this.gridStartX + col * CELL_STRIDE_X + CELL_SIZE / 2;
            int w = this.font.width(weekday);
            graphics.text(this.font, weekday, cx - w / 2, this.calendarBoxY + 6, INK_PRIMARY, false);
        }
        graphics.fill(this.calendarBoxX + 5, this.calendarBoxY + 16,
                this.calendarBoxX + this.calendarBoxW - 5, this.calendarBoxY + 17, DIVIDER_COLOR);

        renderEmptyGridSlots(graphics);

        if (this.currentGridPage != null && this.currentGridPage.isPaginated()) {
            graphics.fill(this.calendarBoxX + 5, this.calendarBoxY + 175,
                    this.calendarBoxX + this.calendarBoxW - 5, this.calendarBoxY + 176, DIVIDER_COLOR);
            Component pageLabel = this.currentGridPage.firstDay() == this.currentGridPage.lastDay()
                    ? Component.translatable(
                            "harvestfestival.calendar.page_indicator_single",
                            this.currentGridPage.firstDay(),
                            this.currentGridPage.pageIndex() + 1,
                            this.currentGridPage.pageCount())
                    : Component.translatable(
                            "harvestfestival.calendar.page_indicator",
                            this.currentGridPage.firstDay(),
                            this.currentGridPage.lastDay(),
                            this.currentGridPage.pageIndex() + 1,
                            this.currentGridPage.pageCount());
            String clippedPage = clipToWidth(pageLabel.getString(), this.calendarBoxW - 50);
            int pageLabelX = this.calendarBoxX + (this.calendarBoxW - this.font.width(clippedPage)) / 2;
            graphics.text(this.font, clippedPage, pageLabelX, this.pageBarY + 4, INK_PRIMARY, false);
        }

        // 3. Season pill + header text
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SPRITE_SEASON_PILL,
                this.seasonPillX, this.topPos + 16, SEASON_PILL_WIDTH, 18);
        Component seasonHeader = Component.translatable(
                "harvestfestival.calendar.season_header",
                seasonComponent(this.currentView.season().serializedName()),
                this.currentView.year());
        String clippedHeader = clipToWidth(seasonHeader.getString(), SEASON_PILL_WIDTH - 20);
        int headerX = this.seasonPillX + (SEASON_PILL_WIDTH - this.font.width(clippedHeader)) / 2;
        graphics.text(this.font, clippedHeader, headerX, this.topPos + 21, INK_PRIMARY, false);

        // 4. Monthly Events sidebar (marquee scrolling only on the hovered event row)
        renderSidebar(graphics, partialTick);

        // 5. Grid buttons, nav arrows, and optional birthday confirm button
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);

        // 6. Connected seasonal border decorations (edges first, then corners on top)
        String seasonId = this.currentView.season().serializedName();
        renderSeasonalBorders(graphics, seasonId);

        // 7. Title plaque rendered above upper vine tips
        int plaqueX = this.leftPos + (PANEL_WIDTH - TITLE_PLAQUE_WIDTH) / 2;
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SPRITE_TITLE_PLAQUE,
                plaqueX, this.topPos - 8, TITLE_PLAQUE_WIDTH, 22);
        graphics.centeredText(this.font, this.title, plaqueX + TITLE_PLAQUE_WIDTH / 2, this.topPos - 1, LIGHT_WOOD_TEXT);

        // 8. Close button rendered above top-right corner decoration
        if (this.closeButton != null) {
            this.closeButton.extractRenderState(graphics, mouseX, mouseY, partialTick);
        }

        // 9. Existing player birthday caption below the panel
        this.snapshot.playerBirthday().ifPresent(birthday -> {
            Component label = Component.translatable(
                    "harvestfestival.calendar.birthday.current",
                    seasonComponent(birthday.season().serializedName()),
                    birthday.dayFor(this.snapshot.currentDate().daysPerSeason()));
            graphics.centeredText(
                    this.font,
                    label,
                    this.leftPos + PANEL_WIDTH / 2,
                    this.topPos + this.panelHeight + 4,
                    0xFFEADBC2);
        });
    }

    private void renderSeasonalBorders(GuiGraphicsExtractor graphics, String seasonId) {
        String base = "calendar/seasons/" + seasonId + "/";
        Identifier edgeTop = sprite(base + "edge_top");

        // Top garland bridging corner_tl (leftPos + 54) -> title_plaque -> corner_tr (leftPos + 294) at native 1:1
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, edgeTop,
                this.leftPos + 54, this.topPos - 11, 64, 22);
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, edgeTop,
                this.leftPos + PANEL_WIDTH - 118, this.topPos - 11, 64, 22);

        // Corners drawn above the top garland to cleanly cap every corner
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, sprite(base + "corner_tl"),
                this.leftPos - 10, this.topPos - 12, 64, 48);
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, sprite(base + "corner_tr"),
                this.leftPos + PANEL_WIDTH - 54, this.topPos - 12, 64, 48);
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, sprite(base + "corner_bl"),
                this.leftPos - 10, this.topPos + this.panelHeight - 34, 64, 44);
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, sprite(base + "corner_br"),
                this.leftPos + PANEL_WIDTH - 62, this.topPos + this.panelHeight - 38, 72, 48);

        // Season pill accents (leaves underneath, mini blossom on top)
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, sprite(base + "pill_accent_left"),
                this.seasonPillX - 7, this.topPos + 15, 18, 20);
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, sprite(base + "pill_accent_right"),
                this.seasonPillX + SEASON_PILL_WIDTH - 11, this.topPos + 15, 18, 20);
    }

    private void renderEmptyGridSlots(GuiGraphicsExtractor graphics) {
        boolean[][] occupied = new boolean[this.rows][7];
        for (DayCell cell : this.currentCells) {
            if (cell.row() >= 0 && cell.row() < this.rows && cell.column() >= 0 && cell.column() < 7) {
                occupied[cell.row()][cell.column()] = true;
            }
        }
        for (int row = 0; row < this.rows; row++) {
            for (int col = 0; col < 7; col++) {
                if (!occupied[row][col]) {
                    int x = this.gridStartX + col * CELL_STRIDE_X;
                    int y = this.gridStartY + row * CELL_STRIDE_Y;
                    graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SPRITE_DAY_SLOT_EMPTY,
                            x, y, CELL_SIZE, CELL_SIZE);
                }
            }
        }
    }

    private int sidebarEventIndexAt(double mouseX, double mouseY) {
        if (this.seasonEvents.isEmpty()
                || mouseX < this.sidebarListX || mouseX >= this.sidebarListX + this.sidebarListW
                || mouseY < this.sidebarListY || mouseY >= this.sidebarListY + this.sidebarListH) {
            return -1;
        }
        int relativeY = (int) (mouseY - this.sidebarListY) + this.sidebarScrollOffset;
        int index = relativeY / SIDEBAR_ROW_STRIDE;
        int withinRow = relativeY % SIDEBAR_ROW_STRIDE;
        if (index >= 0 && index < this.seasonEvents.size() && withinRow < SIDEBAR_ROW_HEIGHT) {
            return index;
        }
        return -1;
    }

    private void updateHoveredSidebarDay(int mouseX, int mouseY) {
        int nextIndex = sidebarEventIndexAt(mouseX, mouseY);
        int nextDay = nextIndex >= 0 ? this.seasonEvents.get(nextIndex).day() : -1;
        if (nextIndex != this.hoveredSidebarIndex) {
            this.hoveredSidebarIndex = nextIndex;
            this.hoveredRowTicks = 0;
        }
        this.hoveredSidebarDay = nextDay;
    }

    private void renderSidebar(GuiGraphicsExtractor graphics, float partialTick) {
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SPRITE_SIDEBAR_CARD,
                this.sidebarX, this.sidebarY, this.sidebarW, this.sidebarH);
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SPRITE_SIDEBAR_HEADER,
                this.sidebarHeaderX, this.sidebarHeaderY, this.sidebarHeaderW, this.sidebarHeaderH);

        Component sidebarTitle = Component.translatable("harvestfestival.calendar.sidebar_title");
        String clippedTitle = clipToWidth(sidebarTitle.getString(), this.sidebarHeaderW - 8);
        int titleX = this.sidebarHeaderX + (this.sidebarHeaderW - this.font.width(clippedTitle)) / 2;
        graphics.text(this.font, clippedTitle, titleX, this.sidebarHeaderY + 4, INK_PRIMARY, false);

        if (this.seasonEvents.isEmpty()) {
            Component emptyText = Component.translatable("harvestfestival.calendar.sidebar_empty");
            String clipped = clipToWidth(emptyText.getString(), this.sidebarListW - 4);
            int emptyX = this.sidebarListX + (this.sidebarListW - this.font.width(clipped)) / 2;
            int emptyY = this.sidebarListY + (this.sidebarListH - this.font.lineHeight) / 2;
            graphics.text(this.font, clipped, emptyX, emptyY, INK_MUTED, false);
            return;
        }

        int maxScroll = maxSidebarScroll();
        int rowContentWidth = maxScroll > 0 ? this.sidebarListW - 5 : this.sidebarListW;

        graphics.enableScissor(
                this.sidebarListX,
                this.sidebarListY,
                this.sidebarListX + this.sidebarListW,
                this.sidebarListY + this.sidebarListH);
        try {
            for (int i = 0; i < this.seasonEvents.size(); i++) {
                SeasonEvent event = this.seasonEvents.get(i);
                int rowY = this.sidebarListY + i * SIDEBAR_ROW_STRIDE - this.sidebarScrollOffset;
                if (rowY + SIDEBAR_ROW_HEIGHT < this.sidebarListY || rowY > this.sidebarListY + this.sidebarListH) {
                    continue;
                }
                int rowX = this.sidebarListX;
                boolean hoveredRow = i == this.hoveredSidebarIndex;
                boolean highlighted = event.day() == this.hoveredSidebarDay
                        || event.day() == this.highlightedEventDay;
                if (highlighted) {
                    graphics.fill(rowX, rowY, rowX + rowContentWidth, rowY + SIDEBAR_ROW_HEIGHT, 0x38D4A24C);
                    graphics.outline(rowX, rowY, rowContentWidth, SIDEBAR_ROW_HEIGHT, 0x88B8843B);
                }

                graphics.blitSprite(RenderPipelines.GUI_TEXTURED,
                        sprite(event.iconSpritePath()),
                        rowX + 2, rowY + 6, ICON_SIZE, ICON_SIZE);

                String nameText = markerDisplayName(event.marker());
                int textX = rowX + 21;
                int maxTextW = Math.max(16, rowContentWidth - 23);
                int nameWidth = this.font.width(nameText);
                if (nameWidth <= maxTextW) {
                    graphics.text(this.font, nameText, textX, rowY + 5, INK_PRIMARY, false);
                } else if (hoveredRow) {
                    int clipTop = Math.max(this.sidebarListY, rowY + 3);
                    int clipBottom = Math.min(this.sidebarListY + this.sidebarListH, rowY + 16);
                    if (clipBottom > clipTop) {
                        double hoverSeconds = (this.hoveredRowTicks + partialTick) / 20.0;
                        int offset = CalendarGridModel.marqueeOffset(nameWidth, maxTextW, hoverSeconds + 1.05);
                        graphics.enableScissor(textX, clipTop, textX + maxTextW, clipBottom);
                        try {
                            graphics.text(this.font, nameText, textX - offset, rowY + 5, INK_PRIMARY, false);
                        } finally {
                            graphics.disableScissor();
                        }
                    }
                } else {
                    graphics.text(this.font, clipToWidth(nameText, maxTextW), textX, rowY + 5, INK_PRIMARY, false);
                }

                Component dayLabel = Component.translatable("harvestfestival.calendar.event_day", event.day());
                graphics.text(this.font, clipToWidth(dayLabel.getString(), maxTextW), textX, rowY + 16, INK_MUTED, false);

                if (i < this.seasonEvents.size() - 1) {
                    graphics.fill(rowX + 2, rowY + SIDEBAR_ROW_HEIGHT + 1,
                            rowX + rowContentWidth - 2, rowY + SIDEBAR_ROW_HEIGHT + 2, DIVIDER_COLOR);
                }
            }
        } finally {
            graphics.disableScissor();
        }

        if (maxScroll > 0) {
            int trackX = this.sidebarListX + this.sidebarListW - 2;
            int trackY = this.sidebarListY;
            int trackH = this.sidebarListH;
            graphics.fill(trackX, trackY, trackX + 2, trackY + trackH, 0x66B89A70);
            int totalH = this.seasonEvents.size() * SIDEBAR_ROW_STRIDE - SIDEBAR_ROW_GAP;
            int thumbH = Math.max(14, (trackH * trackH) / Math.max(1, totalH));
            int thumbTravel = Math.max(0, trackH - thumbH);
            int thumbY = trackY + Math.round((float) this.sidebarScrollOffset * thumbTravel / maxScroll);
            graphics.fill(trackX, thumbY, trackX + 2, thumbY + thumbH, 0xFF8C5A32);
        }
    }

    private static Identifier sprite(String path) {
        return Identifier.fromNamespaceAndPath(HfCore.MOD_ID, path);
    }

    private static Component seasonComponent(String seasonKey) {
        return Component.translatable("harvestfestival.season." + seasonKey);
    }

    private static String markerDisplayName(CalendarMarker marker) {
        return switch (marker.kind()) {
            case PLAYER_BIRTHDAY, FESTIVAL -> Component.translatable(marker.labelKey()).getString();
            case NPC_BIRTHDAY -> Component.translatable(
                    "harvestfestival.npc.tooltip.birthday",
                    Component.translatable(marker.labelKey())).getString();
        };
    }

    private String clipToWidth(String text, int maxWidth) {
        if (this.font.width(text) <= maxWidth) {
            return text;
        }
        String ellipsis = "...";
        int ellipsisW = this.font.width(ellipsis);
        return this.font.plainSubstrByWidth(text, Math.max(0, maxWidth - ellipsisW)) + ellipsis;
    }

    private final class NavArrowButton extends AbstractButton {
        private final boolean left;
        private final Component tooltip;
        private final Runnable onPressAction;

        NavArrowButton(int x, int y, boolean left, Component tooltip, Runnable onPressAction) {
            super(x, y, 16, 16, tooltip);
            this.left = left;
            this.tooltip = tooltip;
            this.onPressAction = onPressAction;
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            Identifier sprite;
            if (!this.active) {
                sprite = this.left ? SPRITE_ARROW_LEFT_DISABLED : SPRITE_ARROW_RIGHT_DISABLED;
            } else if (this.isHoveredOrFocused()) {
                sprite = this.left ? SPRITE_ARROW_LEFT_HIGHLIGHT : SPRITE_ARROW_RIGHT_HIGHLIGHT;
            } else {
                sprite = this.left ? SPRITE_ARROW_LEFT : SPRITE_ARROW_RIGHT;
            }
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, sprite,
                    this.getX(), this.getY(), this.getWidth(), this.getHeight());
            if (this.active && this.isHovered()) {
                graphics.setTooltipForNextFrame(CalendarScreen.this.font, this.tooltip, mouseX, mouseY);
            }
        }

        @Override
        public void onPress(InputWithModifiers input) {
            if (this.active) {
                this.onPressAction.run();
            }
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            this.defaultButtonNarrationText(output);
        }
    }

    private final class CloseButton extends AbstractButton {
        private final Runnable onPressAction;

        CloseButton(int x, int y, Runnable onPressAction) {
            super(x, y, 16, 16, Component.translatable("harvestfestival.calendar.close"));
            this.onPressAction = onPressAction;
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            Identifier sprite = this.isHoveredOrFocused() ? SPRITE_BTN_CLOSE_HIGHLIGHT : SPRITE_BTN_CLOSE;
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, sprite,
                    this.getX(), this.getY(), this.getWidth(), this.getHeight());
        }

        @Override
        public void onPress(InputWithModifiers input) {
            this.onPressAction.run();
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            this.defaultButtonNarrationText(output);
        }
    }

    private final class WoodenButton extends AbstractButton {
        private final Runnable onPressAction;

        WoodenButton(int x, int y, int width, int height, Component message, Runnable onPressAction) {
            super(x, y, width, height, message);
            this.onPressAction = onPressAction;
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            Identifier sprite;
            int textColor;
            if (!this.active) {
                sprite = SPRITE_BTN_WOOD_DISABLED;
                textColor = 0xFFD9CFC2;
            } else if (this.isHoveredOrFocused()) {
                sprite = SPRITE_BTN_WOOD_HOVER;
                textColor = 0xFFFFFFFF;
            } else {
                sprite = SPRITE_BTN_WOOD;
                textColor = LIGHT_WOOD_TEXT;
            }
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, sprite,
                    this.getX(), this.getY(), this.getWidth(), this.getHeight());
            String text = clipToWidth(this.getMessage().getString(), Math.max(8, this.getWidth() - 12));
            int tx = this.getX() + (this.getWidth() - CalendarScreen.this.font.width(text)) / 2;
            int ty = this.getY() + (this.getHeight() - CalendarScreen.this.font.lineHeight) / 2;
            graphics.text(CalendarScreen.this.font, text, tx, ty, textColor, true);
        }

        @Override
        public void onPress(InputWithModifiers input) {
            if (this.active) {
                this.onPressAction.run();
            }
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            this.defaultButtonNarrationText(output);
        }
    }

    private final class DayCellButton extends AbstractButton {
        private final DayCell cell;

        DayCellButton(int x, int y, DayCell cell) {
            super(x, y, CELL_SIZE, CELL_SIZE, Component.literal(Integer.toString(cell.day())));
            this.cell = cell;
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            boolean clickedEventHighlight = CalendarScreen.this.highlightedEventDay == this.cell.day();
            boolean highlighted = this.isHoveredOrFocused()
                    || CalendarScreen.this.hoveredSidebarDay == this.cell.day()
                    || clickedEventHighlight;
            Optional<CalendarMarker> primary = CalendarGridModel.primaryMarker(this.cell);

            Identifier slotSprite;
            if (primary.isPresent() && highlighted) {
                slotSprite = sprite(CalendarGridModel.slotStyleFor(primary.get()).spritePath());
            } else if (this.cell.isToday()) {
                slotSprite = SPRITE_DAY_SLOT_TODAY;
            } else if (highlighted) {
                slotSprite = SPRITE_DAY_SLOT_HOVER;
            } else {
                slotSprite = SPRITE_DAY_SLOT;
            }

            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, slotSprite,
                    this.getX(), this.getY(), CELL_SIZE, CELL_SIZE);

            int daysPerSeason = CalendarScreen.this.snapshot.currentDate().daysPerSeason();
            boolean birthdaySelected = CalendarScreen.this.snapshot.canChooseBirthday()
                    && CalendarScreen.this.pendingSelection != null
                    && CalendarScreen.this.pendingSelection.season() == CalendarScreen.this.currentView.season()
                    && CalendarScreen.this.pendingSelection.dayFor(daysPerSeason) == this.cell.day();
            if (birthdaySelected) {
                graphics.fill(this.getX() + 1, this.getY() + 1,
                        this.getX() + CELL_SIZE - 1, this.getY() + CELL_SIZE - 1, 0x334CAF50);
                graphics.outline(this.getX(), this.getY(), CELL_SIZE, CELL_SIZE, 0xFF4CAF50);
            } else if (clickedEventHighlight) {
                graphics.outline(this.getX(), this.getY(), CELL_SIZE, CELL_SIZE, 0xFFD99B26);
            }

            // Badges rendered in top-right (and bottom-right if overlapping today's star), clear of centered day digits.
            if (this.cell.isToday()) {
                graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SPRITE_TODAY_STAR,
                        this.getX() + CELL_SIZE - 9, this.getY() + 1, TODAY_STAR_SIZE, TODAY_STAR_SIZE);
            }
            if (primary.isPresent()) {
                int badgeY = this.cell.isToday()
                        ? this.getY() + CELL_SIZE - 8
                        : this.getY() + 1;
                graphics.blitSprite(RenderPipelines.GUI_TEXTURED,
                        sprite("calendar/badges/" + CalendarGridModel.badgeNameFor(primary.get())),
                        this.getX() + CELL_SIZE - 8, badgeY, EVENT_BADGE_SIZE, EVENT_BADGE_SIZE);
            }

            String dayString = Integer.toString(this.cell.day());
            int textW = CalendarScreen.this.font.width(dayString);
            if (textW <= CELL_SIZE - 4) {
                int textX = this.getX() + (CELL_SIZE - textW) / 2;
                int textY = this.getY() + 8;
                graphics.text(CalendarScreen.this.font, dayString, textX, textY, INK_PRIMARY, false);
            } else {
                float scale = (CELL_SIZE - 6) / (float) textW;
                float cx = this.getX() + (CELL_SIZE - textW * scale) / 2.0F;
                float cy = this.getY() + (CELL_SIZE - CalendarScreen.this.font.lineHeight * scale) / 2.0F + 0.5F;
                graphics.pose().pushMatrix();
                graphics.pose().translate(cx, cy);
                graphics.pose().scale(scale, scale);
                graphics.text(CalendarScreen.this.font, dayString, 0, 0, INK_PRIMARY, false);
                graphics.pose().popMatrix();
            }

            // Strictly show tooltip ONLY on days with events; empty days show hover sprite and no tooltip.
            if (this.isHovered() && CalendarGridModel.hasTooltip(this.cell)) {
                graphics.setComponentTooltipForNextFrame(
                        CalendarScreen.this.font, buildTooltipLines(), mouseX, mouseY);
            }
        }

        private List<Component> buildTooltipLines() {
            List<Component> lines = new ArrayList<>();
            List<CalendarMarker> markers = this.cell.markers();
            CalendarMarker first = CalendarGridModel.primaryMarker(this.cell).orElse(markers.getFirst());

            MutableComponent header = Component.translatable(
                    "harvestfestival.calendar.tooltip.event_header",
                    this.cell.day(),
                    markerDisplayName(first)).withStyle(colorFor(first.kind()));
            if (this.cell.isToday()) {
                header.append(Component.literal(" — ").withStyle(ChatFormatting.GRAY))
                        .append(Component.translatable("harvestfestival.calendar.tooltip.today")
                                .withStyle(ChatFormatting.YELLOW));
            }
            lines.add(header);

            for (CalendarMarker marker : markers) {
                if (marker.equals(first)) {
                    continue;
                }
                lines.add(Component.literal("• ")
                        .append(markerDisplayName(marker))
                        .withStyle(colorFor(marker.kind())));
            }
            return lines;
        }

        private static ChatFormatting colorFor(CalendarGridModel.MarkerKind kind) {
            return switch (kind) {
                case FESTIVAL -> ChatFormatting.GOLD;
                case PLAYER_BIRTHDAY -> ChatFormatting.GREEN;
                case NPC_BIRTHDAY -> ChatFormatting.LIGHT_PURPLE;
            };
        }

        @Override
        public void onPress(InputWithModifiers input) {
            CalendarScreen.this.highlightedEventDay = -1;
            if (CalendarScreen.this.snapshot.canChooseBirthday() && !CalendarScreen.this.awaitingBirthdayResponse) {
                int daysPerSeason = CalendarScreen.this.snapshot.currentDate().daysPerSeason();
                int baseDay = CalendarDate.unscaleDay(this.cell.day(), daysPerSeason);
                CalendarScreen.this.pendingSelection =
                        new BirthdayDate(CalendarScreen.this.currentView.season(), baseDay);
                CalendarScreen.this.rebuildWidgets();
            }
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            this.defaultButtonNarrationText(output);
        }
    }
}
