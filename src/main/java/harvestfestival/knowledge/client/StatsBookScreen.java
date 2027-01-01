package harvestfestival.knowledge.client;

import com.mojang.blaze3d.platform.InputConstants;
import harvestfestival.animals.AnimalContent;
import harvestfestival.animals.AnimalSpecies;
import harvestfestival.animals.AnimalStats;
import harvestfestival.calendar.Season;
import harvestfestival.calendar.WorldCalendar;
import harvestfestival.core.HfCore;
import harvestfestival.knowledge.MarkNoteReadPayload;
import harvestfestival.knowledge.NoteCategory;
import harvestfestival.knowledge.NoteIcon;
import harvestfestival.knowledge.StatsBookLayout;
import harvestfestival.knowledge.StatsBookLayout.RelationCardMetrics;
import harvestfestival.knowledge.StatsBookLayout.SplitListMetrics;
import harvestfestival.knowledge.StatsBookModel;
import harvestfestival.knowledge.StatsBookModel.CollectionSummary;
import harvestfestival.knowledge.StatsBookModel.MainTab;
import harvestfestival.knowledge.StatsBookModel.PageSlice;
import harvestfestival.knowledge.StatsBookModel.QuestSubTab;
import harvestfestival.knowledge.StatsBookModel.RelationsSubTab;
import harvestfestival.knowledge.StatsBookModel.ScrollbarMetrics;
import harvestfestival.knowledge.StatsBookSnapshot;
import harvestfestival.knowledge.StatsBookSnapshot.ActiveQuestEntry;
import harvestfestival.knowledge.StatsBookSnapshot.AnimalRelationEntry;
import harvestfestival.knowledge.StatsBookSnapshot.CollectionCategorySnapshot;
import harvestfestival.knowledge.StatsBookSnapshot.CollectionItemEntry;
import harvestfestival.knowledge.StatsBookSnapshot.NoteEntry;
import harvestfestival.knowledge.StatsBookSnapshot.NpcRelationEntry;
import harvestfestival.player.RelationshipData;
import harvestfestival.tools.ToolContent;
import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BooleanSupplier;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.item.TrackingItemStackRenderState;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.Nullable;

/** Farm Journal / Book of Statistics screen with modular nine-slice sprites, adaptive layout, and revamped Collections, Relations, Notes, and Quests tabs. */
public class StatsBookScreen extends Screen {
    // Still actively consumed by NoteVisualRenderer.drawArrow (0, 235, 15x10).
    public static final Identifier LEFT_BOOK_TEXTURE =
            Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "textures/gui/book_cooking_left.png");
    // Still actively consumed by NoteIcon.DEFAULT_TEXTURE, trees.json, upgrading.json, and PAPER notes.
    public static final Identifier ICONS_TEXTURE =
            Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "textures/gui/icons.png");

    private static final Identifier SPRITE_PANEL_FRAME = sprite("journal/panel_frame");
    private static final Identifier SPRITE_TITLE_PLAQUE = sprite("journal/title_plaque");
    private static final Identifier SPRITE_COUNTER_PILL = sprite("journal/counter_pill");
    private static final Identifier SPRITE_INNER_CONTAINER = sprite("journal/inner_container");
    private static final Identifier SPRITE_SEARCH_BOX = sprite("journal/search_box");
    private static final Identifier SPRITE_SEARCH_ICON = sprite("journal/status/search_icon");
    private static final Identifier SPRITE_ITEM_SLOT = sprite("journal/item_slot");
    private static final Identifier SPRITE_ITEM_SLOT_LOCKED = sprite("journal/item_slot_locked");
    private static final Identifier SPRITE_BTN_CLOSE = sprite("journal/btn_close");
    private static final Identifier SPRITE_BTN_CLOSE_HIGHLIGHT = sprite("journal/btn_close_highlighted");
    private static final Identifier SPRITE_PAGE_PREV = sprite("journal/page_prev");
    private static final Identifier SPRITE_PAGE_PREV_HIGHLIGHT = sprite("journal/page_prev_highlighted");
    private static final Identifier SPRITE_PAGE_PREV_DISABLED = sprite("journal/page_prev_disabled");
    private static final Identifier SPRITE_PAGE_NEXT = sprite("journal/page_next");
    private static final Identifier SPRITE_PAGE_NEXT_HIGHLIGHT = sprite("journal/page_next_highlighted");
    private static final Identifier SPRITE_PAGE_NEXT_DISABLED = sprite("journal/page_next_disabled");
    private static final Identifier SPRITE_TAB_LEFT = sprite("journal/tabs/tab_left");
    private static final Identifier SPRITE_TAB_LEFT_SELECTED = sprite("journal/tabs/tab_left_selected");
    private static final Identifier SPRITE_TAB_RIGHT = sprite("journal/tabs/tab_right");
    private static final Identifier SPRITE_TAB_RIGHT_SELECTED = sprite("journal/tabs/tab_right_selected");
    private static final Identifier TEX_TAB_LEFT_SELECTED =
            Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "textures/gui/sprites/journal/tabs/tab_left_selected.png");
    private static final Identifier TEX_TAB_RIGHT_SELECTED =
            Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "textures/gui/sprites/journal/tabs/tab_right_selected.png");
    private static final Identifier SPRITE_ICON_TAB_TROPHY = sprite("journal/icons/tab_trophy");
    private static final Identifier SPRITE_ICON_TAB_HEART = sprite("journal/icons/tab_heart");
    private static final Identifier SPRITE_ICON_TAB_NOTES = sprite("journal/icons/tab_notes");
    private static final Identifier SPRITE_ICON_SUB_ACTIVITIES = sprite("journal/icons/sub_activities");
    private static final Identifier SPRITE_ICON_SUB_TOWN = sprite("journal/icons/sub_town");
    private static final Identifier SPRITE_ICON_SUB_OTHER = sprite("journal/icons/sub_other");
    private static final Identifier SPRITE_ICON_SUB_QUESTS_DONE = sprite("journal/icons/sub_quests_done");
    private static final Identifier SPRITE_NPC_CARD = sprite("journal/npc_card");
    private static final Identifier SPRITE_NPC_CARD_UNKNOWN = sprite("journal/npc_card_unknown");
    private static final Identifier SPRITE_PORTRAIT_FRAME = sprite("journal/portrait_frame");
    private static final Identifier SPRITE_PORTRAIT_UNKNOWN = sprite("journal/portraits/portrait_unknown");
    private static final Identifier SPRITE_TALK_DONE = sprite("journal/status/talk_done");
    private static final Identifier SPRITE_TALK_PENDING = sprite("journal/status/talk_pending");
    private static final Identifier SPRITE_GIFT_DONE = sprite("journal/status/gift_done");
    private static final Identifier SPRITE_GIFT_PENDING = sprite("journal/status/gift_pending");
    private static final Identifier SPRITE_LIST_ROW = sprite("journal/list_row");
    private static final Identifier SPRITE_LIST_ROW_SELECTED = sprite("journal/list_row_selected");
    private static final Identifier SPRITE_DETAIL_CARD = sprite("journal/detail_card");
    private static final Identifier SPRITE_SCROLLBAR_TRACK = sprite("journal/scrollbar_track");
    private static final Identifier SPRITE_SCROLLBAR_THUMB = sprite("journal/scrollbar_thumb");

    private static final Identifier HEART_CONTAINER_SPRITE =
            Identifier.withDefaultNamespace("hud/heart/container");
    private static final Identifier HEART_FULL_SPRITE =
            Identifier.withDefaultNamespace("hud/heart/full");

    private static final int LEGACY_TEXTURE_SIZE = 256;
    private static final int INK_COLOR = 0xFF3B2012;
    private static final int MUTED_INK_COLOR = 0xFF6B4E34;
    private static final int DIVIDER_COLOR = 0xFFCBB18A;
    private static final int LIGHT_PLAQUE_TEXT = 0xFFFFF6E3;
    private static final int SEARCH_TEXT_COLOR = 0xFF2B180A;
    private static final int SEARCH_HINT_COLOR = 0xFF7A5638;
    private static final int PANEL_CREAM_COLOR = 0xFFF5E7CE;
    private static final int TAB_JOIN_BLEND_COLOR = 0xFFF6EAD0;
    private static final int SLOT_HOVER_OUTLINE = 0xFFE8C87A;
    private static final int CARD_HOVER_OVERLAY = 0x1EFFF6E3;
    private static final int TAB_HOVER_OVERLAY = 0x28FFF6E3;
    private static final int SECRET_INK_COLOR = 0xFF005A50;
    private static final int UNREAD_BADGE_BG = 0xEE3E230E;
    private static final int UNREAD_BADGE_COLOR = 0xFFFFE066;
    private static final DecimalFormat NUMBER_FORMAT = new DecimalFormat("#,###");

    private StatsBookSnapshot snapshot;
    private MainTab currentTab = MainTab.COLLECTIONS;
    private int selectedCategoryIndex;
    private NoteCategory selectedNoteCategory = NoteCategory.FARMING;
    private RelationsSubTab selectedRelationsSubTab = RelationsSubTab.NPCS;
    private QuestSubTab selectedQuestSubTab = QuestSubTab.ACTIVE;
    private @Nullable Identifier selectedNoteId;
    private @Nullable Identifier selectedQuestId;
    private int collectionPage;
    private int relationsPage;
    private int animalRelationsPage;
    private int notesScrollOffset;
    private int noteTextPage;
    private int questsScrollOffset;
    private int questTextPage;
    private boolean draggingScrollbar;
    private String searchQuery = "";

    private final List<JournalTabButton> leftTabButtons = new ArrayList<>();
    private final List<JournalTabButton> rightTabButtons = new ArrayList<>();
    private final Map<Identifier, Boolean> validPortraitTextureCache = new HashMap<>();
    private @Nullable EditBox searchBox;
    private @Nullable PageNavButton previousButton;
    private @Nullable PageNavButton nextButton;
    private @Nullable CloseButton closeButton;

    private List<Component> pendingTooltipLines = List.of();
    private @Nullable Component pendingTooltip;

    public StatsBookScreen(StatsBookSnapshot snapshot) {
        super(Component.translatable("item.harvestfestival.stats_book"));
        this.snapshot = snapshot;
    }

    public void updateSnapshot(StatsBookSnapshot updated) {
        this.snapshot = updated;
        clampState();
        this.rebuildWidgets();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    protected void setInitialFocus() {
        // Keep focus detached on open/rebuild so tabs and buttons never show false hover.
    }

    @Override
    protected void init() {
        clampState();
        this.leftTabButtons.clear();
        this.rightTabButtons.clear();
        this.validPortraitTextureCache.clear();
        this.draggingScrollbar = false;
        StatsBookLayout layout = computeLayout();

        // Main left tabs (added via addWidget so unselected tabs render behind panel_frame).
        addLeftTab(new JournalTabButton(
                layout.leftTabX(),
                layout.leftTabY(0),
                true,
                Component.translatable("harvestfestival.stats.tab.collections"),
                SPRITE_ICON_TAB_TROPHY,
                ItemStack.EMPTY,
                () -> this.currentTab == MainTab.COLLECTIONS,
                () -> false,
                () -> List.of(Component.translatable("harvestfestival.stats.tab.collections")),
                () -> switchMainTab(MainTab.COLLECTIONS)));
        addLeftTab(new JournalTabButton(
                layout.leftTabX(),
                layout.leftTabY(1),
                true,
                Component.translatable("harvestfestival.stats.tab.relations"),
                SPRITE_ICON_TAB_HEART,
                ItemStack.EMPTY,
                () -> this.currentTab == MainTab.RELATIONS,
                () -> false,
                () -> List.of(Component.translatable("harvestfestival.stats.tab.relations")),
                () -> switchMainTab(MainTab.RELATIONS)));
        addLeftTab(new JournalTabButton(
                layout.leftTabX(),
                layout.leftTabY(2),
                true,
                Component.translatable("harvestfestival.stats.tab.notes"),
                SPRITE_ICON_TAB_NOTES,
                ItemStack.EMPTY,
                () -> this.currentTab == MainTab.NOTES,
                () -> StatsBookModel.unreadNoteCount(this.snapshot.notes()) > 0,
                () -> {
                    int unread = StatsBookModel.unreadNoteCount(this.snapshot.notes());
                    List<Component> lines = new ArrayList<>();
                    lines.add(Component.translatable("harvestfestival.stats.tab.notes"));
                    if (unread > 0) {
                        lines.add(Component.translatable("harvestfestival.stats.notes.unread_count", unread)
                                .withStyle(ChatFormatting.YELLOW));
                    }
                    return lines;
                },
                () -> switchMainTab(MainTab.NOTES)));
        addLeftTab(new JournalTabButton(
                layout.leftTabX(),
                layout.leftTabY(3),
                true,
                Component.translatable("harvestfestival.stats.tab.quests"),
                null,
                new ItemStack(Items.FEATHER),
                () -> this.currentTab == MainTab.QUESTS,
                () -> false,
                () -> List.of(Component.translatable("harvestfestival.stats.tab.quests")),
                () -> switchMainTab(MainTab.QUESTS)));

        // Dynamic right sub-tabs per active main tab.
        switch (this.currentTab) {
            case COLLECTIONS -> {
                List<CollectionCategorySnapshot> categories = this.snapshot.categories();
                int maxTabs = Math.min(categories.size(), StatsBookLayout.MAX_RIGHT_TABS);
                for (int i = 0; i < maxTabs; i++) {
                    CollectionCategorySnapshot category = categories.get(i);
                    int idx = i;
                    addRightTab(new JournalTabButton(
                            layout.rightTabX(),
                            layout.rightTabY(i),
                            false,
                            Component.translatable(category.titleKey()),
                            null,
                            resolveItemStack(category.iconItem()),
                            () -> this.selectedCategoryIndex == idx,
                            () -> false,
                            () -> List.of(Component.translatable(category.titleKey())),
                            () -> {
                                if (this.selectedCategoryIndex != idx) {
                                    this.selectedCategoryIndex = idx;
                                    this.collectionPage = 0;
                                    updatePaginationButtons();
                                }
                            }));
                }
            }
            case RELATIONS -> {
                addRightTab(new JournalTabButton(
                        layout.rightTabX(),
                        layout.rightTabY(0),
                        false,
                        Component.translatable("harvestfestival.stats.relations.tab.npcs"),
                        SPRITE_ICON_TAB_HEART,
                        ItemStack.EMPTY,
                        () -> this.selectedRelationsSubTab == RelationsSubTab.NPCS,
                        () -> false,
                        () -> List.of(Component.translatable("harvestfestival.stats.relations.tab.npcs")
                                .append(" (" + this.snapshot.relations().size() + ")")),
                        () -> {
                            if (this.selectedRelationsSubTab != RelationsSubTab.NPCS) {
                                this.selectedRelationsSubTab = RelationsSubTab.NPCS;
                                updatePaginationButtons();
                            }
                        }));
                addRightTab(new JournalTabButton(
                        layout.rightTabX(),
                        layout.rightTabY(1),
                        false,
                        Component.translatable("harvestfestival.stats.relations.tab.animals"),
                        null,
                        new ItemStack(AnimalContent.COW_SPAWNER.get()),
                        () -> this.selectedRelationsSubTab == RelationsSubTab.ANIMALS,
                        () -> false,
                        () -> List.of(Component.translatable("harvestfestival.stats.relations.tab.animals")
                                .append(" (" + this.snapshot.animals().size() + ")")),
                        () -> {
                            if (this.selectedRelationsSubTab != RelationsSubTab.ANIMALS) {
                                this.selectedRelationsSubTab = RelationsSubTab.ANIMALS;
                                updatePaginationButtons();
                            }
                        }));
            }
            case NOTES -> {
                List<NoteCategory> noteCategories = StatsBookModel.noteCategories();
                for (int i = 0; i < noteCategories.size(); i++) {
                    NoteCategory category = noteCategories.get(i);
                    Identifier iconSprite = switch (category) {
                        case FARMING -> null;
                        case ACTIVITIES -> SPRITE_ICON_SUB_ACTIVITIES;
                        case TOWNSHIP -> SPRITE_ICON_SUB_TOWN;
                        case OTHER -> SPRITE_ICON_SUB_OTHER;
                    };
                    ItemStack iconStack = category == NoteCategory.FARMING
                            ? new ItemStack(ToolContent.HOE.get())
                            : ItemStack.EMPTY;
                    addRightTab(new JournalTabButton(
                            layout.rightTabX(),
                            layout.rightTabY(i),
                            false,
                            Component.translatable(category.titleKey()),
                            iconSprite,
                            iconStack,
                            () -> this.selectedNoteCategory == category,
                            () -> StatsBookModel.unreadNoteCount(this.snapshot.notes(), category) > 0,
                            () -> {
                                int unread = StatsBookModel.unreadNoteCount(this.snapshot.notes(), category);
                                List<Component> lines = new ArrayList<>();
                                lines.add(Component.translatable(category.titleKey()));
                                if (unread > 0) {
                                    lines.add(Component.translatable("harvestfestival.stats.notes.unread_count", unread)
                                            .withStyle(ChatFormatting.YELLOW));
                                }
                                return lines;
                            },
                            () -> {
                                if (this.selectedNoteCategory != category) {
                                    this.selectedNoteCategory = category;
                                    this.notesScrollOffset = 0;
                                    updatePaginationButtons();
                                }
                            }));
                }
            }
            case QUESTS -> {
                addRightTab(new JournalTabButton(
                        layout.rightTabX(),
                        layout.rightTabY(0),
                        false,
                        Component.translatable("harvestfestival.stats.quests.tab.active"),
                        null,
                        new ItemStack(Items.FEATHER),
                        () -> this.selectedQuestSubTab == QuestSubTab.ACTIVE,
                        () -> false,
                        () -> List.of(Component.translatable("harvestfestival.stats.quests.tab.active")
                                .append(" (" + StatsBookModel.selectQuests(this.snapshot, QuestSubTab.ACTIVE).size() + ")")),
                        () -> {
                            if (this.selectedQuestSubTab != QuestSubTab.ACTIVE) {
                                this.selectedQuestSubTab = QuestSubTab.ACTIVE;
                                this.questsScrollOffset = 0;
                                this.questTextPage = 0;
                                this.selectedQuestId = null;
                                clampState();
                                updatePaginationButtons();
                            }
                        }));
                addRightTab(new JournalTabButton(
                        layout.rightTabX(),
                        layout.rightTabY(1),
                        false,
                        Component.translatable("harvestfestival.stats.quests.tab.completed"),
                        SPRITE_ICON_SUB_QUESTS_DONE,
                        ItemStack.EMPTY,
                        () -> this.selectedQuestSubTab == QuestSubTab.COMPLETED,
                        () -> false,
                        () -> List.of(Component.translatable("harvestfestival.stats.quests.tab.completed")
                                .append(" (" + StatsBookModel.selectQuests(this.snapshot, QuestSubTab.COMPLETED).size() + ")")),
                        () -> {
                            if (this.selectedQuestSubTab != QuestSubTab.COMPLETED) {
                                this.selectedQuestSubTab = QuestSubTab.COMPLETED;
                                this.questsScrollOffset = 0;
                                this.questTextPage = 0;
                                this.selectedQuestId = null;
                                clampState();
                                updatePaginationButtons();
                            }
                        }));
            }
        }

        boolean detailPaging = this.currentTab == MainTab.NOTES || this.currentTab == MainTab.QUESTS;
        int prevX = detailPaging ? layout.splitList().detailPrevX() : layout.pagePrevX();
        int nextX = detailPaging ? layout.splitList().detailNextX() : layout.pageNextX();
        this.previousButton = this.addRenderableWidget(new PageNavButton(
                prevX,
                layout.footerY(),
                true,
                Component.translatable("harvestfestival.stats.previous"),
                () -> changePage(-1)));
        this.nextButton = this.addRenderableWidget(new PageNavButton(
                nextX,
                layout.footerY(),
                false,
                Component.translatable("harvestfestival.stats.next"),
                () -> changePage(1)));

        this.searchBox = new EditBox(
                this.font,
                layout.searchEditX(),
                layout.searchEditY(),
                layout.searchEditW(),
                10,
                this.searchBox,
                Component.translatable("harvestfestival.stats.search.hint"));
        this.searchBox.setMaxLength(20);
        this.searchBox.setBordered(false);
        this.searchBox.setTextColor(SEARCH_TEXT_COLOR);
        this.searchBox.setTextShadow(false);
        this.searchBox.setValue(this.searchQuery);
        this.searchBox.setResponder(text -> {
            if (!text.equals(this.searchQuery)) {
                this.searchQuery = text;
                this.collectionPage = 0;
                updatePaginationButtons();
            }
        });
        this.searchBox.visible = this.currentTab == MainTab.COLLECTIONS;
        this.searchBox.active = this.currentTab == MainTab.COLLECTIONS;
        this.addRenderableWidget(this.searchBox);

        // Added via addWidget so it renders strictly above seasonal corners and title plaque.
        this.closeButton = new CloseButton(layout.closeX(), layout.closeY(), this::onClose);
        this.addWidget(this.closeButton);

        updatePaginationButtons();
    }

    private void addLeftTab(JournalTabButton button) {
        this.leftTabButtons.add(button);
        this.addWidget(button);
    }

    private void addRightTab(JournalTabButton button) {
        this.rightTabButtons.add(button);
        this.addWidget(button);
    }

    private void switchMainTab(MainTab tab) {
        if (this.currentTab != tab) {
            this.currentTab = tab;
            this.rebuildWidgets();
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) {
            return true;
        }
        StatsBookLayout layout = computeLayout();
        if (this.currentTab == MainTab.COLLECTIONS && this.searchBox != null) {
            boolean insideSearch = isHovered(
                    (int) event.x(),
                    (int) event.y(),
                    layout.searchBoxX(),
                    layout.searchBoxY(),
                    layout.searchBoxW(),
                    StatsBookLayout.SEARCH_BOX_HEIGHT);
            if (insideSearch) {
                this.setFocused(this.searchBox);
                this.searchBox.setFocused(true);
                return true;
            } else if (this.searchBox.isFocused()) {
                this.searchBox.setFocused(false);
                this.clearFocus();
            }
        }
        if (event.button() == 0 && (this.currentTab == MainTab.NOTES || this.currentTab == MainTab.QUESTS)) {
            SplitListMetrics split = layout.splitList();
            double mx = event.x();
            double my = event.y();
            int itemCount = this.currentTab == MainTab.NOTES
                    ? StatsBookModel.filterNotesByCategory(this.snapshot.notes(), this.selectedNoteCategory).size()
                    : StatsBookModel.selectQuests(this.snapshot, this.selectedQuestSubTab).size();

            if (mx >= split.listX() && mx < split.listX() + split.rowW()
                    && my >= split.listY() && my < split.listY() + split.listHeight()) {
                int relY = (int) (my - split.listY());
                int row = relY / StatsBookLayout.LIST_ROW_STRIDE;
                int withinRow = relY % StatsBookLayout.LIST_ROW_STRIDE;
                if (withinRow < StatsBookLayout.LIST_ROW_HEIGHT) {
                    if (this.currentTab == MainTab.NOTES) {
                        List<NoteEntry> filtered = StatsBookModel.filterNotesByCategory(
                                this.snapshot.notes(), this.selectedNoteCategory);
                        int idx = this.notesScrollOffset + row;
                        if (idx >= 0 && idx < filtered.size()) {
                            NoteEntry entry = filtered.get(idx);
                            if (entry.learned()) {
                                selectNote(entry);
                                AbstractWidget.playButtonClickSound(Minecraft.getInstance().getSoundManager());
                            }
                            return true;
                        }
                    } else {
                        List<ActiveQuestEntry> questList = StatsBookModel.selectQuests(
                                this.snapshot, this.selectedQuestSubTab);
                        int idx = this.questsScrollOffset + row;
                        if (idx >= 0 && idx < questList.size()) {
                            this.selectedQuestId = questList.get(idx).questId();
                            this.questTextPage = 0;
                            AbstractWidget.playButtonClickSound(Minecraft.getInstance().getSoundManager());
                            updatePaginationButtons();
                            return true;
                        }
                    }
                }
            }

            if (itemCount > split.visibleRows()
                    && mx >= split.trackX() && mx < split.trackX() + StatsBookLayout.SCROLLBAR_WIDTH
                    && my >= split.trackY() && my < split.trackY() + split.trackH()) {
                int currentOffset = this.currentTab == MainTab.NOTES ? this.notesScrollOffset : this.questsScrollOffset;
                ScrollbarMetrics metrics = StatsBookModel.computeScrollbar(
                        split.trackY(),
                        split.trackH(),
                        itemCount,
                        split.visibleRows(),
                        currentOffset,
                        StatsBookLayout.MIN_SCROLLBAR_THUMB_HEIGHT);
                if (my >= metrics.thumbY() && my < metrics.thumbY() + metrics.thumbHeight()) {
                    this.draggingScrollbar = true;
                    return true;
                }
                int dir = my < metrics.thumbY() ? -1 : 1;
                scrollSplitList(dir * split.visibleRows(), itemCount, split.visibleRows());
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (this.draggingScrollbar && event.button() == 0
                && (this.currentTab == MainTab.NOTES || this.currentTab == MainTab.QUESTS)) {
            SplitListMetrics split = computeLayout().splitList();
            int itemCount = this.currentTab == MainTab.NOTES
                    ? StatsBookModel.filterNotesByCategory(this.snapshot.notes(), this.selectedNoteCategory).size()
                    : StatsBookModel.selectQuests(this.snapshot, this.selectedQuestSubTab).size();
            if (itemCount > split.visibleRows()) {
                int target = StatsBookModel.scrollOffsetForThumbDrag(
                        split.trackY(),
                        split.trackH(),
                        itemCount,
                        split.visibleRows(),
                        StatsBookLayout.MIN_SCROLLBAR_THUMB_HEIGHT,
                        event.y());
                if (this.currentTab == MainTab.NOTES) {
                    this.notesScrollOffset = target;
                } else {
                    this.questsScrollOffset = target;
                }
            }
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (this.draggingScrollbar && event.button() == 0) {
            this.draggingScrollbar = false;
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY == 0.0D) {
            return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        }
        int delta = scrollY > 0.0D ? -1 : 1;
        StatsBookLayout layout = computeLayout();
        if (this.currentTab == MainTab.NOTES || this.currentTab == MainTab.QUESTS) {
            SplitListMetrics split = layout.splitList();
            if (mouseX >= split.detailX()
                    && mouseX < split.detailX() + split.detailW()
                    && mouseY >= layout.innerY()
                    && mouseY < layout.innerY() + layout.innerH()) {
                changePage(delta);
                return true;
            }
            int itemCount = this.currentTab == MainTab.NOTES
                    ? StatsBookModel.filterNotesByCategory(this.snapshot.notes(), this.selectedNoteCategory).size()
                    : StatsBookModel.selectQuests(this.snapshot, this.selectedQuestSubTab).size();
            scrollSplitList(delta, itemCount, split.visibleRows());
            return true;
        }
        changePage(delta);
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        if (this.currentTab == MainTab.NOTES || this.currentTab == MainTab.QUESTS) {
            SplitListMetrics split = computeLayout().splitList();
            if (key == InputConstants.KEY_UP || key == InputConstants.KEY_DOWN) {
                int delta = key == InputConstants.KEY_UP ? -1 : 1;
                if (this.currentTab == MainTab.NOTES) {
                    int count = StatsBookModel.filterNotesByCategory(
                            this.snapshot.notes(), this.selectedNoteCategory).size();
                    scrollSplitList(delta, count, split.visibleRows());
                } else {
                    moveQuestSelection(delta, split.visibleRows());
                }
                return true;
            }
            if (key == InputConstants.KEY_PAGEUP || key == InputConstants.KEY_PAGEDOWN) {
                int delta = key == InputConstants.KEY_PAGEUP ? -1 : 1;
                if (currentDetailTotalPages(computeLayout()) > 1) {
                    changePage(delta);
                } else {
                    int count = this.currentTab == MainTab.NOTES
                            ? StatsBookModel.filterNotesByCategory(this.snapshot.notes(), this.selectedNoteCategory).size()
                            : StatsBookModel.selectQuests(this.snapshot, this.selectedQuestSubTab).size();
                    scrollSplitList(delta * split.visibleRows(), count, split.visibleRows());
                }
                return true;
            }
        }
        if (key == InputConstants.KEY_PAGEUP) {
            changePage(-1);
            return true;
        }
        if (key == InputConstants.KEY_PAGEDOWN) {
            changePage(1);
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, this.width, this.height, 0x55120B06);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        this.pendingTooltipLines = List.of();
        this.pendingTooltip = null;
        StatsBookLayout layout = computeLayout();

        // 1. Unselected tabs drawn behind the panel frame.
        renderTabs(graphics, mouseX, mouseY, partialTick, false);

        // 2. Main wooden nine-slice panel frame.
        graphics.blitSprite(
                RenderPipelines.GUI_TEXTURED,
                SPRITE_PANEL_FRAME,
                layout.panelX(),
                layout.panelY(),
                layout.panelW(),
                layout.panelH());

        // 3. Selected left/right tabs overlapping the frame edge.
        renderTabs(graphics, mouseX, mouseY, partialTick, true);

        // 4. Header: counter pill on left, search box + magnifying glass on right (Collections).
        renderHeader(graphics, layout);

        // 5. Recessed inner container framing the active tab content.
        graphics.blitSprite(
                RenderPipelines.GUI_TEXTURED,
                SPRITE_INNER_CONTAINER,
                layout.innerX(),
                layout.innerY(),
                layout.innerW(),
                layout.innerH());

        // 6. Standard renderable widgets (search EditBox, pagination buttons, invisible NoteSlotButtons).
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);

        // 7. Active tab contents inside inner container + footer label.
        switch (this.currentTab) {
            case COLLECTIONS -> renderCollections(graphics, layout, mouseX, mouseY);
            case RELATIONS -> renderRelations(graphics, layout, mouseX, mouseY);
            case NOTES -> renderNotes(graphics, layout, mouseX, mouseY);
            case QUESTS -> renderQuests(graphics, layout, mouseX, mouseY);
        }

        // 8. Advance stratum so corners, title plaque, and close button always render above 3D item icons.
        graphics.nextStratum();

        // 9. Seasonal corners reused from calendar sprites.
        renderSeasonalCorners(graphics, layout);

        // 10. Title plaque rendered above upper seasonal corner tips.
        String titleText = activeTitleText();
        int plaqueW = layout.titlePlaqueWidth(this.font.width(titleText));
        int plaqueX = layout.titlePlaqueX(plaqueW);
        int plaqueY = layout.titlePlaqueY();
        graphics.blitSprite(
                RenderPipelines.GUI_TEXTURED,
                SPRITE_TITLE_PLAQUE,
                plaqueX,
                plaqueY,
                plaqueW,
                StatsBookLayout.TITLE_PLAQUE_HEIGHT);
        graphics.centeredText(
                this.font,
                clipToWidth(titleText, plaqueW - 18),
                plaqueX + plaqueW / 2,
                plaqueY + 7,
                LIGHT_PLAQUE_TEXT);

        // 11. Close button strictly above corners and title plaque.
        if (this.closeButton != null) {
            this.closeButton.extractRenderState(graphics, mouseX, mouseY, partialTick);
        }

        // 12. Deferred tooltips always emitted last.
        if (!this.pendingTooltipLines.isEmpty()) {
            graphics.setComponentTooltipForNextFrame(this.font, this.pendingTooltipLines, mouseX, mouseY);
        } else if (this.pendingTooltip != null) {
            graphics.setTooltipForNextFrame(this.font, this.pendingTooltip, mouseX, mouseY);
        }
    }

    private void renderTabs(
            GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick, boolean drawSelected) {
        for (JournalTabButton tab : this.leftTabButtons) {
            if (tab.isSelected() == drawSelected) {
                tab.extractRenderState(graphics, mouseX, mouseY, partialTick);
            }
        }
        for (JournalTabButton tab : this.rightTabButtons) {
            if (tab.isSelected() == drawSelected) {
                tab.extractRenderState(graphics, mouseX, mouseY, partialTick);
            }
        }
    }

    private void renderHeader(GuiGraphicsExtractor graphics, StatsBookLayout layout) {
        String counterText = activeCounterText();
        if (!counterText.isEmpty()) {
            int pillW = layout.counterPillWidth(this.font.width(counterText));
            graphics.blitSprite(
                    RenderPipelines.GUI_TEXTURED,
                    SPRITE_COUNTER_PILL,
                    layout.counterPillX(),
                    layout.counterPillY(),
                    pillW,
                    StatsBookLayout.COUNTER_PILL_HEIGHT);
            String clippedCounter = clipToWidth(counterText, Math.max(20, pillW - 10));
            drawCenteredNoShadow(
                    graphics,
                    Component.literal(clippedCounter),
                    layout.counterPillX() + pillW / 2,
                    layout.counterPillY() + 4,
                    INK_COLOR);
        }

        if (this.currentTab == MainTab.COLLECTIONS) {
            graphics.blitSprite(
                    RenderPipelines.GUI_TEXTURED,
                    SPRITE_SEARCH_BOX,
                    layout.searchBoxX(),
                    layout.searchBoxY(),
                    layout.searchBoxW(),
                    StatsBookLayout.SEARCH_BOX_HEIGHT);
            graphics.blitSprite(
                    RenderPipelines.GUI_TEXTURED,
                    SPRITE_SEARCH_ICON,
                    layout.searchBoxX() + 4,
                    layout.searchBoxY() + 4,
                    StatsBookLayout.SEARCH_ICON_SIZE,
                    StatsBookLayout.SEARCH_ICON_SIZE);
            if (this.searchQuery.isEmpty() && (this.searchBox == null || !this.searchBox.isFocused())) {
                // Draw placeholder manually with dropShadow = false (EditBox.setHint forces dropShadow = true in 26.2).
                graphics.text(
                        this.font,
                        clipToWidth(Component.translatable("harvestfestival.stats.search.hint").getString(), layout.searchEditW()),
                        layout.searchEditX(),
                        layout.searchEditY(),
                        SEARCH_HINT_COLOR,
                        false);
            }
        }
    }

    private void renderSeasonalCorners(GuiGraphicsExtractor graphics, StatsBookLayout layout) {
        Minecraft mc = Minecraft.getInstance();
        Season season = mc.level != null ? WorldCalendar.get(mc.level).season() : Season.SPRING;
        graphics.blitSprite(
                RenderPipelines.GUI_TEXTURED,
                sprite(StatsBookLayout.seasonalCornerSpritePath("corner_tl", season)),
                layout.panelX() - 10,
                layout.panelY() - 12,
                64,
                48);
        graphics.blitSprite(
                RenderPipelines.GUI_TEXTURED,
                sprite(StatsBookLayout.seasonalCornerSpritePath("corner_tr", season)),
                layout.panelX() + layout.panelW() - 54,
                layout.panelY() - 12,
                64,
                48);
        graphics.blitSprite(
                RenderPipelines.GUI_TEXTURED,
                sprite(StatsBookLayout.seasonalCornerSpritePath("corner_bl", season)),
                layout.panelX() - 10,
                layout.panelY() + layout.panelH() - 34,
                64,
                44);
        graphics.blitSprite(
                RenderPipelines.GUI_TEXTURED,
                sprite(StatsBookLayout.seasonalCornerSpritePath("corner_br", season)),
                layout.panelX() + layout.panelW() - 62,
                layout.panelY() + layout.panelH() - 38,
                72,
                48);
    }

    private String activeTitleText() {
        return switch (this.currentTab) {
            case COLLECTIONS -> {
                CollectionCategorySnapshot category = currentCategory();
                yield category == null
                        ? Component.translatable("harvestfestival.stats.tab.collections").getString()
                        : Component.translatable(category.titleKey()).getString();
            }
            case RELATIONS -> Component.translatable(
                    this.selectedRelationsSubTab == RelationsSubTab.ANIMALS
                            ? "harvestfestival.stats.relations.tab.animals"
                            : "harvestfestival.stats.relations.tab.npcs").getString();
            case NOTES -> Component.translatable(this.selectedNoteCategory.titleKey()).getString();
            case QUESTS -> Component.translatable(
                    this.selectedQuestSubTab == QuestSubTab.COMPLETED
                            ? "harvestfestival.stats.quests.tab.completed"
                            : "harvestfestival.stats.quests.tab.active").getString();
        };
    }

    private String activeCounterText() {
        return switch (this.currentTab) {
            case COLLECTIONS -> {
                CollectionCategorySnapshot category = currentCategory();
                if (category == null) {
                    yield "";
                }
                CollectionSummary summary = StatsBookModel.collectionSummary(category);
                yield summary.obtainedCount() + " / " + summary.totalCount();
            }
            case RELATIONS -> {
                if (this.selectedRelationsSubTab == RelationsSubTab.ANIMALS) {
                    yield Integer.toString(this.snapshot.animals().size());
                }
                long metCount = this.snapshot.relations().stream().filter(NpcRelationEntry::met).count();
                yield metCount + " / " + this.snapshot.relations().size();
            }
            case NOTES -> {
                List<NoteEntry> categoryNotes = StatsBookModel.filterNotesByCategory(
                        this.snapshot.notes(), this.selectedNoteCategory);
                long learnedCount = categoryNotes.stream().filter(NoteEntry::learned).count();
                yield learnedCount + " / " + categoryNotes.size();
            }
            case QUESTS -> Integer.toString(
                    StatsBookModel.selectQuests(this.snapshot, this.selectedQuestSubTab).size());
        };
    }

    private void renderCollections(
            GuiGraphicsExtractor graphics, StatsBookLayout layout, int mouseX, int mouseY) {
        CollectionCategorySnapshot category = currentCategory();
        if (category == null) {
            drawCenteredNoShadow(
                    graphics,
                    Component.translatable("harvestfestival.stats.collection.empty"),
                    layout.pageCenterX(),
                    layout.innerY() + layout.innerH() / 2 - 4,
                    MUTED_INK_COLOR);
            return;
        }

        List<CollectionItemEntry> filtered = StatsBookModel.filterCollection(
                category.items(),
                this.searchQuery,
                StatsBookScreen::itemDisplayName);
        PageSlice<CollectionItemEntry> slice = StatsBookModel.paginate(
                filtered,
                this.collectionPage,
                layout.collectionPageSize());
        this.collectionPage = slice.page();

        if (slice.items().isEmpty()) {
            drawCenteredNoShadow(
                    graphics,
                    Component.translatable("harvestfestival.stats.collection.empty"),
                    layout.pageCenterX(),
                    layout.innerY() + layout.innerH() / 2 - 4,
                    MUTED_INK_COLOR);
        } else {
            List<CollectionItemEntry> pageItems = slice.items();
            int cols = layout.collectionCols();

            // Pass 1: Slot backgrounds (item_slot vs item_slot_locked).
            for (int idx = 0; idx < pageItems.size(); idx++) {
                CollectionItemEntry entry = pageItems.get(idx);
                int slotX = layout.collectionSlotX(idx % cols);
                int slotY = layout.collectionSlotY(idx / cols);
                graphics.blitSprite(
                        RenderPipelines.GUI_TEXTURED,
                        entry.obtained() ? SPRITE_ITEM_SLOT : SPRITE_ITEM_SLOT_LOCKED,
                        slotX,
                        slotY,
                        StatsBookLayout.SLOT_SIZE,
                        StatsBookLayout.SLOT_SIZE);
            }

            // Pass 2: Obtained item icons normally; locked items batched into a pure black silhouette quad.
            List<SilhouetteItemsRenderState.Entry> silhouettes = new ArrayList<>();
            for (int idx = 0; idx < pageItems.size(); idx++) {
                CollectionItemEntry entry = pageItems.get(idx);
                int slotX = layout.collectionSlotX(idx % cols);
                int slotY = layout.collectionSlotY(idx / cols);
                ItemStack stack = resolveItemStack(entry.itemId());
                if (entry.obtained()) {
                    graphics.item(stack, slotX + 3, slotY + 3);
                } else {
                    SilhouetteItemsRenderState.Entry sil = resolveSilhouetteEntry(stack, slotX + 3, slotY + 3);
                    if (sil != null) {
                        silhouettes.add(sil);
                    }
                }
            }
            submitSilhouettes(
                    graphics,
                    silhouettes,
                    layout.collectionGridX() - 2,
                    layout.collectionGridY() - 2,
                    layout.collectionGridX() + layout.collectionGridW() + 2,
                    layout.collectionGridY() + layout.collectionGridH() + 2);

            graphics.nextStratum();

            // Pass 3: Hover outline and deferred tooltip (no rectangular overlay over locked slots).
            for (int idx = 0; idx < pageItems.size(); idx++) {
                CollectionItemEntry entry = pageItems.get(idx);
                int slotX = layout.collectionSlotX(idx % cols);
                int slotY = layout.collectionSlotY(idx / cols);
                if (isHovered(mouseX, mouseY, slotX, slotY, StatsBookLayout.SLOT_SIZE, StatsBookLayout.SLOT_SIZE)) {
                    graphics.outline(slotX, slotY, StatsBookLayout.SLOT_SIZE, StatsBookLayout.SLOT_SIZE, SLOT_HOVER_OUTLINE);
                    this.pendingTooltipLines = buildCollectionTooltip(entry);
                }
            }
        }

        renderPageFooter(graphics, layout, slice.page(), slice.totalPages());
    }

    private void renderRelations(
            GuiGraphicsExtractor graphics, StatsBookLayout layout, int mouseX, int mouseY) {
        if (this.selectedRelationsSubTab == RelationsSubTab.ANIMALS) {
            renderAnimalRelations(graphics, layout, mouseX, mouseY);
            return;
        }

        RelationCardMetrics cards = layout.relationCards();
        PageSlice<NpcRelationEntry> slice = StatsBookModel.paginate(
                this.snapshot.relations(),
                this.relationsPage,
                layout.relationsPageSize());
        this.relationsPage = slice.page();

        if (slice.items().isEmpty()) {
            drawCenteredNoShadow(
                    graphics,
                    Component.translatable("harvestfestival.stats.relations.empty"),
                    layout.pageCenterX(),
                    layout.innerY() + layout.innerH() / 2 - 4,
                    MUTED_INK_COLOR);
        } else {
            List<NpcRelationEntry> rows = slice.items();
            for (int idx = 0; idx < rows.size(); idx++) {
                NpcRelationEntry entry = rows.get(idx);
                int col = idx % cards.cols();
                int row = idx / cards.cols();
                int cardX = cards.cardX(col);
                int cardY = cards.cardY(row);
                boolean hovered = isHovered(mouseX, mouseY, cardX, cardY, cards.cardW(), cards.cardH());

                graphics.blitSprite(
                        RenderPipelines.GUI_TEXTURED,
                        entry.met() ? SPRITE_NPC_CARD : SPRITE_NPC_CARD_UNKNOWN,
                        cardX,
                        cardY,
                        cards.cardW(),
                        cards.cardH());
                if (hovered) {
                    graphics.fill(cardX + 2, cardY + 2, cardX + cards.cardW() - 2, cardY + cards.cardH() - 2, CARD_HOVER_OVERLAY);
                }

                graphics.blitSprite(
                        RenderPipelines.GUI_TEXTURED,
                        SPRITE_PORTRAIT_FRAME,
                        cards.portraitFrameX(cardX),
                        cards.portraitFrameY(cardY),
                        cards.portraitFrameSize(),
                        cards.portraitFrameSize());

                int innerX = cards.portraitInnerX(cardX);
                int innerY = cards.portraitInnerY(cardY);
                int innerSize = cards.portraitInnerSize();
                if (entry.met() && isValidNpcPortraitTexture(entry.texture())) {
                    graphics.blit(RenderPipelines.GUI_TEXTURED, entry.texture(), innerX, innerY, 8.0F, 8.0F, innerSize, innerSize, 8, 8, 64, 64);
                    graphics.blit(RenderPipelines.GUI_TEXTURED, entry.texture(), innerX, innerY, 40.0F, 8.0F, innerSize, innerSize, 8, 8, 64, 64);
                } else {
                    graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SPRITE_PORTRAIT_UNKNOWN, innerX, innerY, innerSize, innerSize);
                }

                boolean marriedVisible = entry.met() && entry.married();
                String rawName = entry.met()
                        ? Component.translatable(entry.nameKey()).getString()
                        : Component.translatable("harvestfestival.stats.relations.unknown").getString();
                graphics.text(
                        this.font,
                        clipToWidth(rawName, cards.npcNameMaxWidth(marriedVisible)),
                        cards.infoX(cardX),
                        cards.nameY(cardY),
                        entry.met() ? INK_COLOR : MUTED_INK_COLOR,
                        false);

                if (marriedVisible) {
                    drawStatusBadge(graphics, cards.marriedBadgeX(cardX), cards.statusIconY(cardY) + 2, "♥", true, 0xFFD81B60);
                }
                boolean talked = entry.met() && entry.talked();
                boolean gifted = entry.met() && entry.gifted();
                graphics.blitSprite(
                        RenderPipelines.GUI_TEXTURED,
                        talked ? SPRITE_TALK_DONE : SPRITE_TALK_PENDING,
                        cards.talkIconX(cardX),
                        cards.statusIconY(cardY),
                        StatsBookLayout.STATUS_ICON_SIZE,
                        StatsBookLayout.STATUS_ICON_SIZE);
                graphics.blitSprite(
                        RenderPipelines.GUI_TEXTURED,
                        gifted ? SPRITE_GIFT_DONE : SPRITE_GIFT_PENDING,
                        cards.giftIconX(cardX),
                        cards.statusIconY(cardY),
                        StatsBookLayout.STATUS_ICON_SIZE,
                        StatsBookLayout.STATUS_ICON_SIZE);

                int filledHearts = entry.met() ? entry.hearts() : 0;
                int heartsStartX = cards.infoX(cardX);
                int heartsY = cards.heartsY(cardY);
                for (int h = 0; h < RelationshipData.MAX_HEARTS; h++) {
                    int hx = heartsStartX + (h * cards.heartStep());
                    graphics.blitSprite(
                            RenderPipelines.GUI_TEXTURED,
                            HEART_CONTAINER_SPRITE,
                            hx,
                            heartsY,
                            StatsBookLayout.HEART_SIZE,
                            StatsBookLayout.HEART_SIZE);
                    if (h < filledHearts) {
                        graphics.blitSprite(
                                RenderPipelines.GUI_TEXTURED,
                                HEART_FULL_SPRITE,
                                hx,
                                heartsY,
                                StatsBookLayout.HEART_SIZE,
                                StatsBookLayout.HEART_SIZE);
                    }
                }

                if (hovered) {
                    graphics.outline(cardX, cardY, cards.cardW(), cards.cardH(), SLOT_HOVER_OUTLINE);
                    this.pendingTooltipLines = buildRelationTooltip(entry);
                }
            }
        }

        renderPageFooter(graphics, layout, slice.page(), slice.totalPages());
    }

    private void renderAnimalRelations(
            GuiGraphicsExtractor graphics, StatsBookLayout layout, int mouseX, int mouseY) {
        RelationCardMetrics cards = layout.relationCards();
        PageSlice<AnimalRelationEntry> slice = StatsBookModel.paginate(
                this.snapshot.animals(),
                this.animalRelationsPage,
                layout.relationsPageSize());
        this.animalRelationsPage = slice.page();

        if (slice.items().isEmpty()) {
            List<FormattedCharSequence> emptyLines = this.font.split(
                    Component.translatable("harvestfestival.stats.relations.animals.empty")
                            .withStyle(ChatFormatting.BOLD),
                    Math.min(200, layout.contentW() - 16));
            int y = layout.innerY() + 36;
            for (FormattedCharSequence line : emptyLines) {
                drawCenteredNoShadow(graphics, line, layout.pageCenterX(), y, INK_COLOR);
                y += 10;
            }
            List<FormattedCharSequence> hintLines = this.font.split(
                    Component.translatable("harvestfestival.stats.relations.animals.empty_hint"),
                    Math.min(220, layout.contentW() - 16));
            y += 4;
            for (FormattedCharSequence line : hintLines) {
                drawCenteredNoShadow(graphics, line, layout.pageCenterX(), y, MUTED_INK_COLOR);
                y += 10;
            }
        } else {
            List<AnimalRelationEntry> rows = slice.items();

            // Pass 1: Card backgrounds, subtle hover wash, and portrait frames.
            for (int idx = 0; idx < rows.size(); idx++) {
                int col = idx % cards.cols();
                int row = idx / cards.cols();
                int cardX = cards.cardX(col);
                int cardY = cards.cardY(row);
                boolean hovered = isHovered(mouseX, mouseY, cardX, cardY, cards.cardW(), cards.cardH());

                graphics.blitSprite(
                        RenderPipelines.GUI_TEXTURED,
                        SPRITE_NPC_CARD,
                        cardX,
                        cardY,
                        cards.cardW(),
                        cards.cardH());
                if (hovered) {
                    graphics.fill(cardX + 2, cardY + 2, cardX + cards.cardW() - 2, cardY + cards.cardH() - 2, CARD_HOVER_OVERLAY);
                }
                graphics.blitSprite(
                        RenderPipelines.GUI_TEXTURED,
                        SPRITE_PORTRAIT_FRAME,
                        cards.portraitFrameX(cardX),
                        cards.portraitFrameY(cardY),
                        cards.portraitFrameSize(),
                        cards.portraitFrameSize());
            }

            // Pass 2: 3D spawner item icons centered inside portrait frames.
            for (int idx = 0; idx < rows.size(); idx++) {
                AnimalRelationEntry entry = rows.get(idx);
                int col = idx % cards.cols();
                int row = idx / cards.cols();
                int cardX = cards.cardX(col);
                int cardY = cards.cardY(row);
                graphics.item(animalIconStack(entry.species()), cards.animalIconX(cardX), cards.animalIconY(cardY));
            }

            // Advance stratum so names, badges, hearts, hover outlines, and overlays always render above 3D items.
            graphics.nextStratum();

            // Pass 3: Compact badges, clipped names, vanilla hearts, hover outline, and tooltip.
            int stride = cards.animalBadgeStride();
            for (int idx = 0; idx < rows.size(); idx++) {
                AnimalRelationEntry entry = rows.get(idx);
                int col = idx % cards.cols();
                int row = idx / cards.cols();
                int cardX = cards.cardX(col);
                int cardY = cards.cardY(row);
                boolean hovered = isHovered(mouseX, mouseY, cardX, cardY, cards.cardW(), cards.cardH());

                int cursorX = cards.infoRight(cardX) - StatsBookLayout.ANIMAL_BADGE_SIZE;
                int badgeY = cards.animalBadgeY(cardY);
                int leftmostBadgeX = cursorX;
                drawStatusBadge(graphics, cursorX, badgeY, "F", entry.hasEaten(), 0xFF388E3C);
                leftmostBadgeX = cursorX;
                cursorX -= stride;
                drawStatusBadge(graphics, cursorX, badgeY, "♥", entry.beenLoved(), 0xFFD81B60);
                leftmostBadgeX = cursorX;
                cursorX -= stride;
                drawStatusBadge(graphics, cursorX, badgeY, "T", entry.treated(), 0xFFD98200);
                leftmostBadgeX = cursorX;
                cursorX -= stride;
                if (entry.needsCleaning()) {
                    drawStatusBadge(graphics, cursorX, badgeY, "C", entry.isClean(), 0xFF1976D2);
                    leftmostBadgeX = cursorX;
                    cursorX -= stride;
                }
                if (entry.isSick()) {
                    drawStatusBadge(graphics, cursorX, badgeY, "!", true, 0xFFC62828);
                    leftmostBadgeX = cursorX;
                    cursorX -= stride;
                }
                if (entry.pregnant()) {
                    drawStatusBadge(graphics, cursorX, badgeY, "★", true, 0xFF7B1FA2);
                    leftmostBadgeX = cursorX;
                }

                int infoX = cards.infoX(cardX);
                int nameMaxW = Math.max(20, leftmostBadgeX - 3 - infoX);
                String displayName = StatsBookModel.animalDisplayName(
                        entry, key -> Component.translatable(key).getString());
                graphics.text(
                        this.font,
                        clipToWidth(displayName, nameMaxW),
                        infoX,
                        cards.nameY(cardY),
                        INK_COLOR,
                        false);

                int heartsY = cards.heartsY(cardY);
                for (int h = 0; h < StatsBookModel.ANIMAL_MAX_HEARTS; h++) {
                    int hx = infoX + (h * cards.heartStep());
                    graphics.blitSprite(
                            RenderPipelines.GUI_TEXTURED,
                            HEART_CONTAINER_SPRITE,
                            hx,
                            heartsY,
                            StatsBookLayout.HEART_SIZE,
                            StatsBookLayout.HEART_SIZE);
                    if (h < entry.hearts()) {
                        graphics.blitSprite(
                                RenderPipelines.GUI_TEXTURED,
                                HEART_FULL_SPRITE,
                                hx,
                                heartsY,
                                StatsBookLayout.HEART_SIZE,
                                StatsBookLayout.HEART_SIZE);
                    }
                }

                if (hovered) {
                    graphics.outline(cardX, cardY, cards.cardW(), cards.cardH(), SLOT_HOVER_OUTLINE);
                    this.pendingTooltipLines = buildAnimalTooltip(entry);
                }
            }
        }

        renderPageFooter(graphics, layout, slice.page(), slice.totalPages());
    }

    private boolean isValidNpcPortraitTexture(@Nullable Identifier texture) {
        if (texture == null
                || texture.equals(NpcRelationEntry.DEFAULT_TEXTURE)
                || texture.getPath().isEmpty()
                || !texture.getPath().endsWith(".png")) {
            return false;
        }
        return this.validPortraitTextureCache.computeIfAbsent(
                texture,
                id -> Minecraft.getInstance().getResourceManager().getResource(id).isPresent());
    }

    private void renderNotes(
            GuiGraphicsExtractor graphics, StatsBookLayout layout, int mouseX, int mouseY) {
        SplitListMetrics split = layout.splitList();
        List<NoteEntry> filtered = StatsBookModel.filterNotesByCategory(
                this.snapshot.notes(), this.selectedNoteCategory);
        this.notesScrollOffset = StatsBookModel.clampScrollOffset(
                this.notesScrollOffset, filtered.size(), split.visibleRows());

        graphics.blitSprite(
                RenderPipelines.GUI_TEXTURED,
                SPRITE_DETAIL_CARD,
                split.detailX(),
                split.detailY(),
                split.detailW(),
                split.detailH());

        renderScrollbar(graphics, split, filtered.size(), this.notesScrollOffset);

        if (filtered.isEmpty()) {
            List<FormattedCharSequence> emptyLines = this.font.split(
                    Component.translatable("harvestfestival.stats.notes.empty"),
                    Math.max(40, split.rowW() - 8));
            int y = split.listY() + 28;
            int centerX = split.listX() + split.rowW() / 2;
            for (FormattedCharSequence line : emptyLines) {
                drawCenteredNoShadow(graphics, line, centerX, y, MUTED_INK_COLOR);
                y += 10;
            }
        } else {
            int visibleCount = Math.min(split.visibleRows(), filtered.size() - this.notesScrollOffset);

            // Pass 1: Row backgrounds and subtle hover overlay.
            for (int row = 0; row < visibleCount; row++) {
                NoteEntry entry = filtered.get(this.notesScrollOffset + row);
                int rowY = split.rowY(row);
                boolean selected = entry.learned() && entry.id().equals(this.selectedNoteId);
                boolean hovered = isHovered(
                        mouseX, mouseY, split.listX(), rowY, split.rowW(), StatsBookLayout.LIST_ROW_HEIGHT);
                graphics.blitSprite(
                        RenderPipelines.GUI_TEXTURED,
                        selected ? SPRITE_LIST_ROW_SELECTED : SPRITE_LIST_ROW,
                        split.listX(),
                        rowY,
                        split.rowW(),
                        StatsBookLayout.LIST_ROW_HEIGHT);
                if (hovered && entry.learned()) {
                    graphics.fill(
                            split.listX() + 2,
                            rowY + 2,
                            split.listX() + split.rowW() - 2,
                            rowY + StatsBookLayout.LIST_ROW_HEIGHT - 2,
                            CARD_HOVER_OVERLAY);
                }
            }

            // Pass 2: Note icons (locked ITEM notes batched into pure black silhouettes).
            List<SilhouetteItemsRenderState.Entry> silhouettes = new ArrayList<>();
            for (int row = 0; row < visibleCount; row++) {
                NoteEntry entry = filtered.get(this.notesScrollOffset + row);
                int iconX = split.rowIconX();
                int iconY = split.rowIconY(row);
                if (!entry.learned() && entry.icon().kind() == NoteIcon.Kind.ITEM) {
                    SilhouetteItemsRenderState.Entry sil =
                            resolveSilhouetteEntry(resolveItemStack(entry.icon().itemId()), iconX, iconY);
                    if (sil != null) {
                        silhouettes.add(sil);
                    }
                } else {
                    drawNoteIcon(graphics, entry, iconX, iconY);
                }
            }
            submitSilhouettes(
                    graphics,
                    silhouettes,
                    split.rowIconX() - 2,
                    split.listY() - 2,
                    split.rowIconX() + 18,
                    split.listY() + split.listHeight() + 2);

            // Advance stratum so titles, badges, and tooltips always sit above 3D item icons.
            graphics.nextStratum();

            // Pass 3: Titles, unread badges, hover outline, and tooltips.
            for (int row = 0; row < visibleCount; row++) {
                NoteEntry entry = filtered.get(this.notesScrollOffset + row);
                int rowY = split.rowY(row);

                String rawTitle = entry.learned()
                        ? Component.translatable(entry.titleKey()).getString()
                        : StatsBookModel.LOCKED_NOTE_TITLE;
                int titleColor = !entry.learned()
                        ? MUTED_INK_COLOR
                        : (entry.secret() ? SECRET_INK_COLOR : INK_COLOR);
                graphics.text(
                        this.font,
                        clipToWidth(rawTitle, split.rowTextMaxW(entry.isUnread())),
                        split.rowTextX(),
                        rowY + 7,
                        titleColor,
                        false);

                if (entry.isUnread()) {
                    int bx = split.rowUnreadBadgeX();
                    int by = rowY + 6;
                    graphics.fill(bx, by, bx + 8, by + 9, UNREAD_BADGE_BG);
                    graphics.text(this.font, "!", bx + 2, by + 1, UNREAD_BADGE_COLOR, false);
                }

                if (isHovered(mouseX, mouseY, split.listX(), rowY, split.rowW(), StatsBookLayout.LIST_ROW_HEIGHT)) {
                    if (entry.learned()) {
                        graphics.outline(
                                split.listX(),
                                rowY,
                                split.rowW(),
                                StatsBookLayout.LIST_ROW_HEIGHT,
                                SLOT_HOVER_OUTLINE);
                    }
                    this.pendingTooltipLines = buildNoteTooltip(entry);
                }
            }
        }

        int detailInnerX = split.detailInnerX();
        int detailInnerY = split.detailInnerY();
        int detailInnerW = split.detailInnerW();
        int detailCenterX = split.detailInnerCenterX();
        NoteEntry selectedNote = currentSelectedNote();
        if (selectedNote == null) {
            List<FormattedCharSequence> promptLines = this.font.split(
                    Component.translatable("harvestfestival.stats.notes.select_prompt"),
                    Math.max(40, detailInnerW - 8));
            int startY = detailInnerY + (split.detailInnerH() - promptLines.size() * 10) / 2;
            for (int i = 0; i < promptLines.size(); i++) {
                drawCenteredNoShadow(
                        graphics,
                        promptLines.get(i),
                        detailCenterX,
                        startY + (i * 10),
                        MUTED_INK_COLOR);
            }
            return;
        }

        Component noteTitle = Component.literal(
                clipStyledToWidth(Component.translatable(selectedNote.titleKey()).getString(), Math.max(40, detailInnerW - 2), true))
                .withStyle(ChatFormatting.BOLD);
        int titleColor = selectedNote.secret() ? SECRET_INK_COLOR : INK_COLOR;
        drawCenteredNoShadow(graphics, noteTitle, detailCenterX, detailInnerY, titleColor);
        graphics.fill(detailInnerX, detailInnerY + 10, detailInnerX + detailInnerW, detailInnerY + 11, DIVIDER_COLOR);

        List<FormattedCharSequence> wrappedBody = wrapNoteBody(selectedNote, Math.max(40, detailInnerW - 2));
        PageSlice<FormattedCharSequence> bodySlice = StatsBookModel.paginate(
                wrappedBody, this.noteTextPage, layout.noteTextLinesPerPage());
        this.noteTextPage = bodySlice.page();
        List<FormattedCharSequence> visibleLines = bodySlice.items();
        int bodyStartY = detailInnerY + 13;
        for (int lineIdx = 0; lineIdx < visibleLines.size(); lineIdx++) {
            graphics.text(
                    this.font,
                    visibleLines.get(lineIdx),
                    detailInnerX + 1,
                    bodyStartY + (lineIdx * 9),
                    INK_COLOR,
                    false);
        }
        if (this.noteTextPage == 0) {
            NoteVisualRenderer.render(
                    graphics,
                    this.font,
                    selectedNote.id(),
                    detailInnerX,
                    detailCenterX,
                    bodyStartY + (visibleLines.size() * 9),
                    split.detailInnerBottom(),
                    mouseX,
                    mouseY);
        }
        if (bodySlice.totalPages() > 1) {
            Component textPageLabel = Component.translatable(
                    "harvestfestival.stats.page", bodySlice.page() + 1, bodySlice.totalPages());
            drawCenteredNoShadow(graphics, textPageLabel, detailCenterX, layout.footerY() + 3, MUTED_INK_COLOR);
        }
    }

    private void renderQuests(
            GuiGraphicsExtractor graphics, StatsBookLayout layout, int mouseX, int mouseY) {
        List<ActiveQuestEntry> questList = StatsBookModel.selectQuests(this.snapshot, this.selectedQuestSubTab);
        if (questList.isEmpty()) {
            String emptyKey = this.selectedQuestSubTab == QuestSubTab.COMPLETED
                    ? "harvestfestival.stats.quests.completed_empty"
                    : "harvestfestival.stats.quests.empty";
            List<FormattedCharSequence> emptyLines = this.font.split(
                    Component.translatable(emptyKey).withStyle(ChatFormatting.BOLD),
                    Math.min(200, layout.contentW() - 16));
            int startY = layout.innerY() + layout.innerH() / 2 - (emptyLines.size() * 5);
            for (int i = 0; i < emptyLines.size(); i++) {
                drawCenteredNoShadow(
                        graphics,
                        emptyLines.get(i),
                        layout.pageCenterX(),
                        startY + (i * 10),
                        INK_COLOR);
            }
            return;
        }

        SplitListMetrics split = layout.splitList();
        this.questsScrollOffset = StatsBookModel.clampScrollOffset(
                this.questsScrollOffset, questList.size(), split.visibleRows());
        ActiveQuestEntry selectedQuest = currentSelectedQuest(questList);
        int visibleCount = Math.min(split.visibleRows(), questList.size() - this.questsScrollOffset);

        // Pass 1: Row backgrounds, scrollbar, and right detail card.
        for (int row = 0; row < visibleCount; row++) {
            ActiveQuestEntry entry = questList.get(this.questsScrollOffset + row);
            int rowY = split.rowY(row);
            boolean selected = selectedQuest != null && entry.questId().equals(selectedQuest.questId());
            boolean hovered = isHovered(
                    mouseX, mouseY, split.listX(), rowY, split.rowW(), StatsBookLayout.LIST_ROW_HEIGHT);
            graphics.blitSprite(
                    RenderPipelines.GUI_TEXTURED,
                    selected ? SPRITE_LIST_ROW_SELECTED : SPRITE_LIST_ROW,
                    split.listX(),
                    rowY,
                    split.rowW(),
                    StatsBookLayout.LIST_ROW_HEIGHT);
            if (hovered) {
                graphics.fill(
                        split.listX() + 2,
                        rowY + 2,
                        split.listX() + split.rowW() - 2,
                        rowY + StatsBookLayout.LIST_ROW_HEIGHT - 2,
                        CARD_HOVER_OVERLAY);
            }
        }
        renderScrollbar(graphics, split, questList.size(), this.questsScrollOffset);
        graphics.blitSprite(
                RenderPipelines.GUI_TEXTURED,
                SPRITE_DETAIL_CARD,
                split.detailX(),
                split.detailY(),
                split.detailW(),
                split.detailH());

        // Pass 2: Quest icons in left rows and selected detail card header.
        for (int row = 0; row < visibleCount; row++) {
            ActiveQuestEntry entry = questList.get(this.questsScrollOffset + row);
            graphics.item(resolveItemStack(entry.iconItem()), split.rowIconX(), split.rowIconY(row));
        }
        if (selectedQuest != null) {
            graphics.item(
                    resolveItemStack(selectedQuest.iconItem()),
                    split.detailInnerX(),
                    split.detailInnerY());
        }

        // Advance stratum so text, dividers, hover outlines, and tooltips render above 3D item icons.
        graphics.nextStratum();

        // Pass 3: Left row text/hover and right detail card text/paging.
        int rowTextW = split.rowTextMaxW(false);
        for (int row = 0; row < visibleCount; row++) {
            ActiveQuestEntry entry = questList.get(this.questsScrollOffset + row);
            int rowY = split.rowY(row);
            String titleText = Component.translatable(entry.titleKey()).getString();
            String clippedTitle = clipStyledToWidth(titleText, rowTextW, true);
            graphics.text(
                    this.font,
                    Component.literal(clippedTitle).withStyle(ChatFormatting.BOLD),
                    split.rowTextX(),
                    rowY + 3,
                    INK_COLOR,
                    false);
            graphics.text(
                    this.font,
                    clipToWidth(Component.translatable(entry.npcNameKey()).getString(), rowTextW),
                    split.rowTextX(),
                    rowY + 12,
                    MUTED_INK_COLOR,
                    false);
            if (isHovered(mouseX, mouseY, split.listX(), rowY, split.rowW(), StatsBookLayout.LIST_ROW_HEIGHT)) {
                graphics.outline(
                        split.listX(),
                        rowY,
                        split.rowW(),
                        StatsBookLayout.LIST_ROW_HEIGHT,
                        SLOT_HOVER_OUTLINE);
                this.pendingTooltipLines = buildQuestTooltip(entry);
            }
        }

        if (selectedQuest != null) {
            int detailInnerX = split.detailInnerX();
            int detailInnerY = split.detailInnerY();
            int detailInnerW = split.detailInnerW();
            int detailCenterX = split.detailInnerCenterX();
            QuestDetailHeader header = questDetailHeader(split, selectedQuest);

            for (int i = 0; i < header.titleLines().size(); i++) {
                graphics.text(
                        this.font,
                        header.titleLines().get(i),
                        detailInnerX + 20,
                        detailInnerY + (i * 9),
                        INK_COLOR,
                        false);
            }

            Component npcLine = Component.translatable(
                    "harvestfestival.stats.quests.npc",
                    Component.translatable(selectedQuest.npcNameKey()));
            graphics.text(
                    this.font,
                    clipToWidth(npcLine.getString(), Math.max(40, detailInnerW - 2)),
                    detailInnerX + 1,
                    header.npcY(),
                    MUTED_INK_COLOR,
                    false);
            graphics.fill(detailInnerX, header.npcY() + 10, detailInnerX + detailInnerW, header.npcY() + 11, DIVIDER_COLOR);

            List<FormattedCharSequence> wrappedDesc = wrapPlainText(
                    formatQuestDescription(selectedQuest.descriptionKey()),
                    Math.max(40, detailInnerW - 2));
            PageSlice<FormattedCharSequence> descSlice = StatsBookModel.paginate(
                    wrappedDesc, this.questTextPage, header.linesPerPage());
            this.questTextPage = descSlice.page();
            List<FormattedCharSequence> visibleDesc = descSlice.items();
            for (int lineIdx = 0; lineIdx < visibleDesc.size(); lineIdx++) {
                graphics.text(
                        this.font,
                        visibleDesc.get(lineIdx),
                        detailInnerX + 1,
                        header.bodyStartY() + (lineIdx * 9),
                        INK_COLOR,
                        false);
            }
            if (descSlice.totalPages() > 1) {
                Component pageLabel = Component.translatable(
                        "harvestfestival.stats.page", descSlice.page() + 1, descSlice.totalPages());
                drawCenteredNoShadow(graphics, pageLabel, detailCenterX, layout.footerY() + 3, MUTED_INK_COLOR);
            }
        }
    }

    private void renderScrollbar(
            GuiGraphicsExtractor graphics, SplitListMetrics split, int itemCount, int scrollOffset) {
        graphics.blitSprite(
                RenderPipelines.GUI_TEXTURED,
                SPRITE_SCROLLBAR_TRACK,
                split.trackX(),
                split.trackY(),
                StatsBookLayout.SCROLLBAR_WIDTH,
                split.trackH());
        if (itemCount > split.visibleRows()) {
            ScrollbarMetrics metrics = StatsBookModel.computeScrollbar(
                    split.trackY(),
                    split.trackH(),
                    itemCount,
                    split.visibleRows(),
                    scrollOffset,
                    StatsBookLayout.MIN_SCROLLBAR_THUMB_HEIGHT);
            graphics.blitSprite(
                    RenderPipelines.GUI_TEXTURED,
                    SPRITE_SCROLLBAR_THUMB,
                    split.trackX(),
                    metrics.thumbY(),
                    StatsBookLayout.SCROLLBAR_WIDTH,
                    metrics.thumbHeight());
        }
    }

    private record QuestDetailHeader(
            List<FormattedCharSequence> titleLines, int npcY, int bodyStartY, int linesPerPage) {}

    private QuestDetailHeader questDetailHeader(SplitListMetrics split, ActiveQuestEntry quest) {
        Component boldTitle = Component.translatable(quest.titleKey()).withStyle(ChatFormatting.BOLD);
        List<FormattedCharSequence> allTitleLines = this.font.split(
                boldTitle, Math.max(36, split.detailInnerW() - 20));
        List<FormattedCharSequence> titleLines = allTitleLines.size() > 2
                ? allTitleLines.subList(0, 2)
                : allTitleLines;
        int titleBottomY = split.detailInnerY() + (titleLines.size() * 9);
        int npcY = Math.max(split.detailInnerY() + 18, titleBottomY + 2);
        int bodyStartY = npcY + 13;
        int headerReservedPx = bodyStartY - split.detailInnerY();
        int linesPerPage = split.detailTextLinesPerPage(headerReservedPx);
        return new QuestDetailHeader(titleLines, npcY, bodyStartY, linesPerPage);
    }

    private void renderPageFooter(
            GuiGraphicsExtractor graphics, StatsBookLayout layout, int page, int totalPages) {
        if (totalPages > 1) {
            Component label = Component.translatable("harvestfestival.stats.page", page + 1, totalPages);
            drawCenteredNoShadow(graphics, label, layout.pageCenterX(), layout.footerY() + 3, MUTED_INK_COLOR);
        }
    }

    private void drawNoteIcon(GuiGraphicsExtractor graphics, NoteEntry entry, int x, int y) {
        NoteIcon icon = entry.icon();
        switch (icon.kind()) {
            case PAPER -> {
                int u = !entry.learned() ? 32 : (entry.secret() ? 16 : 0);
                graphics.blit(
                        RenderPipelines.GUI_TEXTURED,
                        ICONS_TEXTURE,
                        x,
                        y,
                        u,
                        32.0F,
                        16,
                        16,
                        LEGACY_TEXTURE_SIZE,
                        LEGACY_TEXTURE_SIZE);
            }
            case GUI -> {
                int u = entry.learned() ? icon.u() : icon.u() + 16;
                graphics.blit(
                        RenderPipelines.GUI_TEXTURED,
                        icon.texture(),
                        x,
                        y,
                        u,
                        icon.v(),
                        16,
                        16,
                        LEGACY_TEXTURE_SIZE,
                        LEGACY_TEXTURE_SIZE);
            }
            case ITEM -> graphics.item(resolveItemStack(icon.itemId()), x, y);
        }
    }

    private List<FormattedCharSequence> wrapNoteBody(NoteEntry entry, int maxWidth) {
        return wrapPlainText(Component.translatable(entry.textKey()).getString(), maxWidth);
    }

    private List<FormattedCharSequence> wrapPlainText(String raw, int maxWidth) {
        String[] paragraphs = raw.split("\n", -1);
        List<FormattedCharSequence> lines = new ArrayList<>();
        for (String paragraph : paragraphs) {
            if (paragraph.isEmpty()) {
                lines.add(FormattedCharSequence.EMPTY);
            } else {
                lines.addAll(this.font.split(Component.literal(paragraph), maxWidth));
            }
        }
        return lines;
    }

    private List<Component> buildCollectionTooltip(CollectionItemEntry entry) {
        List<Component> lines = new ArrayList<>();
        if (entry.obtained()) {
            lines.add(Component.literal(itemDisplayName(entry)).withStyle(ChatFormatting.GREEN));
            if (StatsBookModel.isPriceRevealed(entry)) {
                lines.add(Component.translatable(
                                "harvestfestival.stats.collection.value",
                                NUMBER_FORMAT.format(entry.sellValue()))
                        .withStyle(ChatFormatting.GOLD));
            } else if (entry.sellValue() > 0L) {
                lines.add(Component.translatable("harvestfestival.stats.collection.value_hidden")
                        .withStyle(ChatFormatting.GRAY));
            }
            if (entry.shippedCount() > 0L) {
                lines.add(Component.translatable(
                                "harvestfestival.stats.collection.shipped",
                                NUMBER_FORMAT.format(entry.shippedCount()))
                        .withStyle(ChatFormatting.AQUA));
            } else {
                lines.add(Component.translatable("harvestfestival.stats.collection.obtained")
                        .withStyle(ChatFormatting.GRAY));
            }
        } else {
            lines.add(Component.translatable("harvestfestival.stats.collection.unknown")
                    .withStyle(ChatFormatting.DARK_GRAY));
            lines.add(Component.translatable("harvestfestival.stats.collection.unobtained")
                    .withStyle(ChatFormatting.DARK_GRAY));
        }
        return lines;
    }

    private List<Component> buildRelationTooltip(NpcRelationEntry entry) {
        List<Component> lines = new ArrayList<>();
        if (entry.met()) {
            lines.add(Component.translatable(entry.nameKey()).withStyle(ChatFormatting.GOLD));
            lines.add(Component.translatable(
                            "harvestfestival.stats.relations.hearts",
                            entry.hearts(),
                            RelationshipData.MAX_HEARTS)
                    .append(" (" + entry.points() + " RP)")
                    .withStyle(ChatFormatting.RED));
            if (entry.talked()) {
                lines.add(Component.translatable("harvestfestival.stats.relations.status.talked")
                        .withStyle(ChatFormatting.GREEN));
            }
            if (entry.gifted()) {
                lines.add(Component.translatable("harvestfestival.stats.relations.status.gifted")
                        .withStyle(ChatFormatting.YELLOW));
            }
            if (entry.married()) {
                lines.add(Component.translatable("harvestfestival.stats.relations.status.married")
                        .withStyle(ChatFormatting.LIGHT_PURPLE));
            }
        } else {
            lines.add(Component.translatable("harvestfestival.stats.relations.unknown")
                    .withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable("harvestfestival.stats.relations.status.unmet")
                    .withStyle(ChatFormatting.DARK_GRAY));
        }
        return lines;
    }

    private List<Component> buildAnimalTooltip(AnimalRelationEntry entry) {
        List<Component> lines = new ArrayList<>();
        String name = StatsBookModel.animalDisplayName(entry, key -> Component.translatable(key).getString());
        Component title = Component.literal(name).withStyle(ChatFormatting.GOLD);
        if (entry.baby()) {
            title = title.copy().append(" ")
                    .append(Component.translatable("harvestfestival.stats.relations.animals.baby")
                            .withStyle(ChatFormatting.AQUA));
        }
        lines.add(title);
        if (entry.vanillaDomesticated()) {
            lines.add(Component.translatable("harvestfestival.stats.relations.animals.ranch_tag")
                    .withStyle(ChatFormatting.GRAY));
        }
        lines.add(Component.translatable(
                        "harvestfestival.stats.relations.animals.happiness",
                        entry.hearts(),
                        StatsBookModel.ANIMAL_MAX_HEARTS,
                        NUMBER_FORMAT.format(entry.happiness()))
                .withStyle(ChatFormatting.RED));
        lines.add(Component.translatable(
                        "harvestfestival.stats.relations.animals.max_size",
                        Component.translatable("harvestfestival.sizeable." + entry.highestUnlockedSize().getSerializedName()))
                .withStyle(ChatFormatting.YELLOW));

        Component yes = Component.translatable("harvestfestival.stats.relations.animals.yes");
        Component no = Component.translatable("harvestfestival.stats.relations.animals.no");
        lines.add(Component.translatable(
                        "harvestfestival.stats.relations.animals.fed", entry.hasEaten() ? yes : no)
                .withStyle(entry.hasEaten() ? ChatFormatting.GREEN : ChatFormatting.GRAY));
        lines.add(Component.translatable(
                        "harvestfestival.stats.relations.animals.loved", entry.beenLoved() ? yes : no)
                .withStyle(entry.beenLoved() ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.GRAY));
        if (entry.needsCleaning()) {
            lines.add(Component.translatable(
                            "harvestfestival.stats.relations.animals.cleaned", entry.isClean() ? yes : no)
                    .withStyle(entry.isClean() ? ChatFormatting.AQUA : ChatFormatting.GRAY));
        }
        lines.add(Component.translatable(
                        "harvestfestival.stats.relations.animals.treated", entry.treated() ? yes : no)
                .withStyle(entry.treated() ? ChatFormatting.GOLD : ChatFormatting.GRAY));
        if (entry.productsPerDay() < AnimalStats.MAX_PRODUCTS_PER_DAY) {
            lines.add(Component.translatable(
                            "harvestfestival.stats.relations.animals.treat_progress",
                            entry.genericTreats(),
                            entry.species().genericTreatCount(),
                            entry.typeTreats(),
                            entry.species().typeTreatCount())
                    .withStyle(ChatFormatting.DARK_AQUA));
        }
        if (entry.baby()) {
            lines.add(Component.translatable("harvestfestival.stats.relations.animals.products_baby")
                    .withStyle(ChatFormatting.GRAY));
        } else if (entry.isSick()) {
            lines.add(Component.translatable("harvestfestival.stats.relations.animals.products_sick")
                    .withStyle(ChatFormatting.RED));
        } else {
            lines.add(Component.translatable(
                            "harvestfestival.stats.relations.animals.products",
                            entry.producedProducts(),
                            entry.productsPerDay())
                    .withStyle(entry.hasCollectedAllProducts() ? ChatFormatting.GREEN : ChatFormatting.WHITE));
        }
        if (entry.isSick()) {
            lines.add(Component.translatable("harvestfestival.stats.relations.animals.sick_warning")
                    .withStyle(ChatFormatting.RED));
        }
        if (entry.pregnant()) {
            lines.add(Component.translatable(
                            "harvestfestival.stats.relations.animals.pregnant",
                            entry.daysPregnant(),
                            AnimalStats.DEFAULT_PREGNANCY_DAYS)
                    .withStyle(ChatFormatting.LIGHT_PURPLE));
        }
        return lines;
    }

    private List<Component> buildNoteTooltip(NoteEntry entry) {
        List<Component> lines = new ArrayList<>();
        if (entry.learned()) {
            lines.add(Component.translatable(entry.titleKey())
                    .withStyle(entry.secret() ? ChatFormatting.AQUA : ChatFormatting.GOLD));
            if (entry.isUnread()) {
                lines.add(Component.translatable("harvestfestival.stats.notes.unread")
                        .withStyle(ChatFormatting.YELLOW));
            }
        } else {
            lines.add(Component.translatable("harvestfestival.stats.notes.locked")
                    .withStyle(ChatFormatting.DARK_GRAY));
        }
        return lines;
    }

    private List<Component> buildQuestTooltip(ActiveQuestEntry entry) {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable(entry.titleKey()).withStyle(ChatFormatting.GOLD));
        lines.add(Component.translatable(
                        "harvestfestival.stats.quests.npc",
                        Component.translatable(entry.npcNameKey()))
                .withStyle(ChatFormatting.AQUA));
        lines.add(Component.literal(formatQuestDescription(entry.descriptionKey())).withStyle(ChatFormatting.WHITE));
        return lines;
    }

    private @Nullable NoteEntry currentSelectedNote() {
        if (this.selectedNoteId == null) {
            return null;
        }
        for (NoteEntry entry : this.snapshot.notes()) {
            if (entry.id().equals(this.selectedNoteId) && entry.learned()) {
                return entry;
            }
        }
        return null;
    }

    private @Nullable CollectionCategorySnapshot currentCategory() {
        List<CollectionCategorySnapshot> categories = this.snapshot.categories();
        if (categories.isEmpty()) {
            return null;
        }
        int idx = Math.max(0, Math.min(this.selectedCategoryIndex, categories.size() - 1));
        return categories.get(idx);
    }

    private void changePage(int delta) {
        StatsBookLayout layout = computeLayout();
        switch (this.currentTab) {
            case COLLECTIONS -> {
                CollectionCategorySnapshot category = currentCategory();
                if (category == null) {
                    return;
                }
                List<CollectionItemEntry> filtered = StatsBookModel.filterCollection(
                        category.items(), this.searchQuery, StatsBookScreen::itemDisplayName);
                int totalPages = StatsBookModel.paginate(filtered, 0, layout.collectionPageSize()).totalPages();
                this.collectionPage = Math.clamp(this.collectionPage + delta, 0, Math.max(0, totalPages - 1));
                updatePaginationButtons();
            }
            case RELATIONS -> {
                int pageSize = layout.relationsPageSize();
                if (this.selectedRelationsSubTab == RelationsSubTab.ANIMALS) {
                    int totalPages = StatsBookModel.paginate(this.snapshot.animals(), 0, pageSize).totalPages();
                    this.animalRelationsPage = Math.clamp(this.animalRelationsPage + delta, 0, Math.max(0, totalPages - 1));
                } else {
                    int totalPages = StatsBookModel.paginate(this.snapshot.relations(), 0, pageSize).totalPages();
                    this.relationsPage = Math.clamp(this.relationsPage + delta, 0, Math.max(0, totalPages - 1));
                }
                updatePaginationButtons();
            }
            case NOTES -> {
                NoteEntry selectedNote = currentSelectedNote();
                if (selectedNote == null) {
                    return;
                }
                List<FormattedCharSequence> wrapped = wrapNoteBody(
                        selectedNote, Math.max(40, layout.splitList().detailInnerW() - 2));
                int totalPages = StatsBookModel.paginate(wrapped, 0, layout.noteTextLinesPerPage()).totalPages();
                this.noteTextPage = Math.clamp(this.noteTextPage + delta, 0, Math.max(0, totalPages - 1));
                updatePaginationButtons();
            }
            case QUESTS -> {
                List<ActiveQuestEntry> questList = StatsBookModel.selectQuests(this.snapshot, this.selectedQuestSubTab);
                ActiveQuestEntry selectedQuest = currentSelectedQuest(questList);
                if (selectedQuest == null) {
                    return;
                }
                SplitListMetrics split = layout.splitList();
                QuestDetailHeader header = questDetailHeader(split, selectedQuest);
                List<FormattedCharSequence> wrapped = wrapPlainText(
                        formatQuestDescription(selectedQuest.descriptionKey()),
                        Math.max(40, split.detailInnerW() - 2));
                int totalPages = StatsBookModel.paginate(wrapped, 0, header.linesPerPage()).totalPages();
                this.questTextPage = Math.clamp(this.questTextPage + delta, 0, Math.max(0, totalPages - 1));
                updatePaginationButtons();
            }
        }
    }

    private void selectNote(NoteEntry entry) {
        this.selectedNoteId = entry.id();
        this.noteTextPage = 0;
        if (entry.isUnread()) {
            this.snapshot = this.snapshot.withNoteMarkedRead(entry.id());
            ClientPacketDistributor.sendToServer(new MarkNoteReadPayload(entry.id()));
        }
        updatePaginationButtons();
    }

    private void scrollSplitList(int delta, int itemCount, int visibleRows) {
        if (this.currentTab == MainTab.NOTES) {
            this.notesScrollOffset = StatsBookModel.clampScrollOffset(
                    this.notesScrollOffset + delta, itemCount, visibleRows);
        } else if (this.currentTab == MainTab.QUESTS) {
            this.questsScrollOffset = StatsBookModel.clampScrollOffset(
                    this.questsScrollOffset + delta, itemCount, visibleRows);
        }
    }

    private void moveQuestSelection(int delta, int visibleRows) {
        List<ActiveQuestEntry> questList = StatsBookModel.selectQuests(this.snapshot, this.selectedQuestSubTab);
        if (questList.isEmpty()) {
            return;
        }
        int currentIndex = 0;
        if (this.selectedQuestId != null) {
            for (int i = 0; i < questList.size(); i++) {
                if (questList.get(i).questId().equals(this.selectedQuestId)) {
                    currentIndex = i;
                    break;
                }
            }
        }
        int nextIndex = Math.clamp(currentIndex + delta, 0, questList.size() - 1);
        if (nextIndex != currentIndex) {
            this.selectedQuestId = questList.get(nextIndex).questId();
            this.questTextPage = 0;
            if (nextIndex < this.questsScrollOffset) {
                this.questsScrollOffset = nextIndex;
            } else if (nextIndex >= this.questsScrollOffset + visibleRows) {
                this.questsScrollOffset = nextIndex - visibleRows + 1;
            }
            this.questsScrollOffset = StatsBookModel.clampScrollOffset(
                    this.questsScrollOffset, questList.size(), visibleRows);
            updatePaginationButtons();
        }
    }

    private @Nullable ActiveQuestEntry currentSelectedQuest(List<ActiveQuestEntry> questList) {
        if (questList.isEmpty()) {
            return null;
        }
        if (this.selectedQuestId != null) {
            for (ActiveQuestEntry entry : questList) {
                if (entry.questId().equals(this.selectedQuestId)) {
                    return entry;
                }
            }
        }
        return questList.getFirst();
    }

    private int currentDetailTotalPages(StatsBookLayout layout) {
        SplitListMetrics split = layout.splitList();
        if (this.currentTab == MainTab.NOTES) {
            NoteEntry selectedNote = currentSelectedNote();
            if (selectedNote == null) {
                return 1;
            }
            List<FormattedCharSequence> wrapped = wrapNoteBody(
                    selectedNote, Math.max(40, split.detailInnerW() - 2));
            return StatsBookModel.paginate(wrapped, 0, layout.noteTextLinesPerPage()).totalPages();
        }
        if (this.currentTab == MainTab.QUESTS) {
            List<ActiveQuestEntry> questList = StatsBookModel.selectQuests(this.snapshot, this.selectedQuestSubTab);
            ActiveQuestEntry selectedQuest = currentSelectedQuest(questList);
            if (selectedQuest == null) {
                return 1;
            }
            QuestDetailHeader header = questDetailHeader(split, selectedQuest);
            List<FormattedCharSequence> wrapped = wrapPlainText(
                    formatQuestDescription(selectedQuest.descriptionKey()),
                    Math.max(40, split.detailInnerW() - 2));
            return StatsBookModel.paginate(wrapped, 0, header.linesPerPage()).totalPages();
        }
        return 1;
    }

    private void clampState() {
        List<CollectionCategorySnapshot> categories = this.snapshot.categories();
        if (categories.isEmpty()) {
            this.selectedCategoryIndex = 0;
        } else {
            this.selectedCategoryIndex = Math.max(0, Math.min(this.selectedCategoryIndex, categories.size() - 1));
        }
        if (this.selectedNoteId != null && currentSelectedNote() == null) {
            this.selectedNoteId = null;
            this.noteTextPage = 0;
        }
        List<ActiveQuestEntry> questList = StatsBookModel.selectQuests(this.snapshot, this.selectedQuestSubTab);
        if (questList.isEmpty()) {
            this.selectedQuestId = null;
            this.questTextPage = 0;
        } else {
            boolean found = this.selectedQuestId != null
                    && questList.stream().anyMatch(q -> q.questId().equals(this.selectedQuestId));
            if (!found) {
                this.selectedQuestId = questList.getFirst().questId();
                this.questTextPage = 0;
            }
        }
    }

    private void updatePaginationButtons() {
        if (this.previousButton == null || this.nextButton == null) {
            return;
        }
        StatsBookLayout layout = computeLayout();
        PageSlice<?> slice = switch (this.currentTab) {
            case COLLECTIONS -> {
                CollectionCategorySnapshot category = currentCategory();
                if (category == null) {
                    yield new PageSlice<>(List.of(), 0, 1);
                }
                List<CollectionItemEntry> filtered = StatsBookModel.filterCollection(
                        category.items(),
                        this.searchQuery,
                        StatsBookScreen::itemDisplayName);
                PageSlice<CollectionItemEntry> paged = StatsBookModel.paginate(
                        filtered,
                        this.collectionPage,
                        layout.collectionPageSize());
                this.collectionPage = paged.page();
                yield paged;
            }
            case RELATIONS -> {
                int pageSize = layout.relationsPageSize();
                if (this.selectedRelationsSubTab == RelationsSubTab.ANIMALS) {
                    PageSlice<AnimalRelationEntry> paged = StatsBookModel.paginate(
                            this.snapshot.animals(),
                            this.animalRelationsPage,
                            pageSize);
                    this.animalRelationsPage = paged.page();
                    yield paged;
                }
                PageSlice<NpcRelationEntry> paged = StatsBookModel.paginate(
                        this.snapshot.relations(),
                        this.relationsPage,
                        pageSize);
                this.relationsPage = paged.page();
                yield paged;
            }
            case NOTES -> {
                NoteEntry selectedNote = currentSelectedNote();
                if (selectedNote == null) {
                    yield new PageSlice<>(List.of(), 0, 1);
                }
                PageSlice<FormattedCharSequence> textSlice = StatsBookModel.paginate(
                        wrapNoteBody(selectedNote, Math.max(40, layout.splitList().detailInnerW() - 2)),
                        this.noteTextPage,
                        layout.noteTextLinesPerPage());
                this.noteTextPage = textSlice.page();
                yield textSlice;
            }
            case QUESTS -> {
                List<ActiveQuestEntry> questList = StatsBookModel.selectQuests(this.snapshot, this.selectedQuestSubTab);
                ActiveQuestEntry selectedQuest = currentSelectedQuest(questList);
                if (selectedQuest == null) {
                    yield new PageSlice<>(List.of(), 0, 1);
                }
                SplitListMetrics split = layout.splitList();
                QuestDetailHeader header = questDetailHeader(split, selectedQuest);
                PageSlice<FormattedCharSequence> descSlice = StatsBookModel.paginate(
                        wrapPlainText(
                                formatQuestDescription(selectedQuest.descriptionKey()),
                                Math.max(40, split.detailInnerW() - 2)),
                        this.questTextPage,
                        header.linesPerPage());
                this.questTextPage = descSlice.page();
                yield descSlice;
            }
        };

        boolean showMainPaging = slice.totalPages() > 1;
        this.previousButton.visible = showMainPaging;
        this.previousButton.active = slice.hasPrevious();
        this.nextButton.visible = showMainPaging;
        this.nextButton.active = slice.hasNext();
    }

    private StatsBookLayout computeLayout() {
        return StatsBookLayout.compute(this.width, this.height);
    }

    private void drawCenteredNoShadow(GuiGraphicsExtractor graphics, Component text, int centerX, int y, int color) {
        int width = this.font.width(text);
        graphics.text(this.font, text, centerX - (width / 2), y, color, false);
    }

    private void drawCenteredNoShadow(
            GuiGraphicsExtractor graphics, FormattedCharSequence seq, int centerX, int y, int color) {
        int width = this.font.width(seq);
        graphics.text(this.font, seq, centerX - (width / 2), y, color, false);
    }

    private void drawStatusBadge(
            GuiGraphicsExtractor graphics,
            int x,
            int y,
            String symbol,
            boolean active,
            int activeColor) {
        int bg = active ? activeColor : 0x66857754;
        int textColor = active ? 0xFFFFFFFF : 0xAA3B2012;
        graphics.fill(x, y, x + 9, y + 9, bg);
        graphics.text(this.font, symbol, x + 2, y + 1, textColor, false);
    }

    private static String formatQuestDescription(String key) {
        if (key == null || key.isEmpty()) {
            return "";
        }
        int sep = key.indexOf('|');
        if (sep <= 0 || sep >= key.length() - 1) {
            return Component.translatable(key).getString();
        }
        String[] parts = key.split("\\|", -1);
        net.minecraft.locale.Language lang = net.minecraft.locale.Language.getInstance();
        String template = lang.getOrDefault(parts[0]);
        Object[] args = new Object[parts.length - 1];
        for (int i = 1; i < parts.length; i++) {
            args[i - 1] = lang.has(parts[i])
                    ? lang.getOrDefault(parts[i])
                    : parts[i];
        }
        try {
            return String.format(Locale.ROOT, template, args);
        } catch (java.util.IllegalFormatException ex) {
            return template;
        }
    }

    private static ItemStack animalIconStack(AnimalSpecies species) {
        return switch (species) {
            case COW -> new ItemStack(AnimalContent.COW_SPAWNER.get());
            case SHEEP -> new ItemStack(AnimalContent.SHEEP_SPAWNER.get());
            case CHICKEN -> new ItemStack(AnimalContent.CHICKEN_SPAWNER.get());
        };
    }

    private static ItemStack resolveItemStack(Identifier itemId) {
        Item item = BuiltInRegistries.ITEM.getOptional(itemId).orElse(Items.BARRIER);
        return item == Items.AIR ? new ItemStack(Items.BARRIER) : new ItemStack(item);
    }

    private static String itemDisplayName(CollectionItemEntry entry) {
        return BuiltInRegistries.ITEM.getOptional(entry.itemId())
                .filter(item -> item != Items.AIR)
                .map(item -> new ItemStack(item).getHoverName().getString())
                .orElseGet(() -> entry.itemId().toString());
    }

    private String clipToWidth(String text, int maxWidth) {
        return clipStyledToWidth(text, maxWidth, false);
    }

    private String clipStyledToWidth(String text, int maxWidth, boolean bold) {
        Component full = bold ? Component.literal(text).withStyle(ChatFormatting.BOLD) : Component.literal(text);
        if (this.font.width(full) <= maxWidth) {
            return text;
        }
        String ellipsis = "...";
        int ellipsisWidth = this.font.width(
                bold ? Component.literal(ellipsis).withStyle(ChatFormatting.BOLD) : Component.literal(ellipsis));
        int available = Math.max(0, maxWidth - ellipsisWidth);
        String trimmed = this.font.plainSubstrByWidth(text, available);
        while (!trimmed.isEmpty()) {
            Component candidate = bold
                    ? Component.literal(trimmed + ellipsis).withStyle(ChatFormatting.BOLD)
                    : Component.literal(trimmed + ellipsis);
            if (this.font.width(candidate) <= maxWidth) {
                break;
            }
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        return trimmed + ellipsis;
    }

    private static boolean isHovered(int mouseX, int mouseY, int x, int y, int width, int height) {
        return mouseX >= x && mouseY >= y && mouseX < x + width && mouseY < y + height;
    }

    private SilhouetteItemsRenderState.@Nullable Entry resolveSilhouetteEntry(ItemStack stack, int x, int y) {
        if (stack.isEmpty()) {
            return null;
        }
        Minecraft mc = Minecraft.getInstance();
        TrackingItemStackRenderState itemState = new TrackingItemStackRenderState();
        mc.getItemModelResolver().updateForTopItem(
                itemState, stack, ItemDisplayContext.GUI, mc.level, mc.player, 0);
        return itemState.isEmpty() ? null : new SilhouetteItemsRenderState.Entry(x, y, itemState);
    }

    private void submitSilhouettes(
            GuiGraphicsExtractor graphics,
            List<SilhouetteItemsRenderState.Entry> silhouettes,
            int rawX0,
            int rawY0,
            int rawX1,
            int rawY1) {
        if (silhouettes.isEmpty()) {
            return;
        }
        int x0 = Math.max(0, rawX0);
        int y0 = Math.max(0, rawY0);
        int x1 = Math.min(this.width, rawX1);
        int y1 = Math.min(this.height, rawY1);
        if (x1 > x0 && y1 > y0) {
            graphics.submitPictureInPictureRenderState(SilhouetteItemsRenderState.create(
                    x0,
                    y0,
                    x1,
                    y1,
                    SilhouetteItemsRenderState.BLACK_SILHOUETTE_COLOR,
                    silhouettes,
                    null));
        }
    }

    private static Identifier sprite(String path) {
        return Identifier.fromNamespaceAndPath(HfCore.MOD_ID, path);
    }

    private final class JournalTabButton extends AbstractButton {
        private final boolean leftSide;
        private final @Nullable Identifier iconSprite;
        private final ItemStack iconStack;
        private final BooleanSupplier selectedSupplier;
        private final BooleanSupplier unreadSupplier;
        private final java.util.function.Supplier<List<Component>> tooltipSupplier;
        private final Runnable onPressAction;

        JournalTabButton(
                int x,
                int y,
                boolean leftSide,
                Component narration,
                @Nullable Identifier iconSprite,
                ItemStack iconStack,
                BooleanSupplier selectedSupplier,
                BooleanSupplier unreadSupplier,
                java.util.function.Supplier<List<Component>> tooltipSupplier,
                Runnable onPressAction) {
            super(x, y, StatsBookLayout.TAB_SIZE, StatsBookLayout.TAB_SIZE, narration);
            this.leftSide = leftSide;
            this.iconSprite = iconSprite;
            this.iconStack = iconStack;
            this.selectedSupplier = selectedSupplier;
            this.unreadSupplier = unreadSupplier;
            this.tooltipSupplier = tooltipSupplier;
            this.onPressAction = onPressAction;
        }

        boolean isSelected() {
            return this.selectedSupplier.getAsBoolean();
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            boolean selected = isSelected();
            Identifier bgSprite = this.leftSide
                    ? (selected ? SPRITE_TAB_LEFT_SELECTED : SPRITE_TAB_LEFT)
                    : (selected ? SPRITE_TAB_RIGHT_SELECTED : SPRITE_TAB_RIGHT);
            graphics.blitSprite(
                    RenderPipelines.GUI_TEXTURED,
                    bgSprite,
                    this.getX(),
                    this.getY(),
                    this.getWidth(),
                    this.getHeight());
            if (selected) {
                // Bridge seamlessly across the 6px panel_frame border into the cream page interior.
                if (this.leftSide) {
                    int bridgeX = this.getX() + StatsBookLayout.TAB_SIZE;
                    graphics.blit(
                            RenderPipelines.GUI_TEXTURED,
                            TEX_TAB_LEFT_SELECTED,
                            bridgeX,
                            this.getY(),
                            20.0F,
                            0.0F,
                            StatsBookLayout.TAB_SELECTED_BRIDGE_WIDTH,
                            StatsBookLayout.TAB_SIZE,
                            StatsBookLayout.TAB_SIZE,
                            StatsBookLayout.TAB_SIZE);
                    graphics.fill(bridgeX + 5, this.getY() + 5, bridgeX + 6, this.getY() + 21, TAB_JOIN_BLEND_COLOR);
                    graphics.fill(bridgeX + 6, this.getY() + 5, bridgeX + 7, this.getY() + 21, PANEL_CREAM_COLOR);
                } else {
                    int bridgeX = this.getX() - StatsBookLayout.TAB_SELECTED_BRIDGE_WIDTH;
                    graphics.blit(
                            RenderPipelines.GUI_TEXTURED,
                            TEX_TAB_RIGHT_SELECTED,
                            bridgeX,
                            this.getY(),
                            0.0F,
                            0.0F,
                            StatsBookLayout.TAB_SELECTED_BRIDGE_WIDTH,
                            StatsBookLayout.TAB_SIZE,
                            StatsBookLayout.TAB_SIZE,
                            StatsBookLayout.TAB_SIZE);
                    graphics.fill(bridgeX, this.getY() + 5, bridgeX + 1, this.getY() + 21, TAB_JOIN_BLEND_COLOR);
                    graphics.fill(bridgeX - 1, this.getY() + 5, bridgeX, this.getY() + 21, PANEL_CREAM_COLOR);
                }
            } else if (this.isHovered()) {
                int hx = StatsBookLayout.tabHoverX(this.getX(), this.leftSide);
                int hy = StatsBookLayout.tabHoverY(this.getY());
                graphics.fill(
                        hx,
                        hy,
                        hx + StatsBookLayout.tabHoverW(),
                        hy + StatsBookLayout.tabHoverH(),
                        TAB_HOVER_OVERLAY);
            }

            int iconX = StatsBookLayout.tabIconX(this.getX(), this.leftSide);
            int iconY = StatsBookLayout.tabIconY(this.getY());
            if (!this.iconStack.isEmpty()) {
                graphics.item(this.iconStack, iconX, iconY);
            } else if (this.iconSprite != null) {
                graphics.blitSprite(
                        RenderPipelines.GUI_TEXTURED,
                        this.iconSprite,
                        iconX,
                        iconY,
                        StatsBookLayout.TAB_ICON_SIZE,
                        StatsBookLayout.TAB_ICON_SIZE);
            }

            if (this.unreadSupplier.getAsBoolean()) {
                int bx = StatsBookLayout.tabUnreadX(this.getX(), this.leftSide);
                int by = StatsBookLayout.tabUnreadY(this.getY());
                graphics.fill(
                        bx,
                        by,
                        bx + StatsBookLayout.TAB_UNREAD_SIZE,
                        by + StatsBookLayout.TAB_UNREAD_SIZE,
                        UNREAD_BADGE_BG);
                graphics.fill(
                        bx + 1,
                        by + 1,
                        bx + StatsBookLayout.TAB_UNREAD_SIZE - 1,
                        by + StatsBookLayout.TAB_UNREAD_SIZE - 1,
                        UNREAD_BADGE_COLOR);
            }

            if (this.isHovered()) {
                StatsBookScreen.this.pendingTooltipLines = this.tooltipSupplier.get();
            }
        }

        @Override
        public void onPress(InputWithModifiers input) {
            this.onPressAction.run();
            StatsBookScreen.this.clearFocus();
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            this.defaultButtonNarrationText(output);
        }
    }

    private final class PageNavButton extends AbstractButton {
        private final boolean previous;
        private final Component tooltip;
        private final Runnable onPressAction;

        PageNavButton(int x, int y, boolean previous, Component tooltip, Runnable onPressAction) {
            super(x, y, StatsBookLayout.PAGE_BUTTON_SIZE, StatsBookLayout.PAGE_BUTTON_SIZE, tooltip);
            this.previous = previous;
            this.tooltip = tooltip;
            this.onPressAction = onPressAction;
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            Identifier sprite;
            if (!this.active) {
                sprite = this.previous ? SPRITE_PAGE_PREV_DISABLED : SPRITE_PAGE_NEXT_DISABLED;
            } else if (this.isHovered()) {
                sprite = this.previous ? SPRITE_PAGE_PREV_HIGHLIGHT : SPRITE_PAGE_NEXT_HIGHLIGHT;
            } else {
                sprite = this.previous ? SPRITE_PAGE_PREV : SPRITE_PAGE_NEXT;
            }
            graphics.blitSprite(
                    RenderPipelines.GUI_TEXTURED,
                    sprite,
                    this.getX(),
                    this.getY(),
                    StatsBookLayout.PAGE_BUTTON_SIZE,
                    StatsBookLayout.PAGE_BUTTON_SIZE);
            if (this.active && this.isHovered()) {
                StatsBookScreen.this.pendingTooltip = this.tooltip;
            }
        }

        @Override
        public void onPress(InputWithModifiers input) {
            if (this.active) {
                this.onPressAction.run();
                StatsBookScreen.this.clearFocus();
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
            super(x, y, StatsBookLayout.CLOSE_BUTTON_SIZE, StatsBookLayout.CLOSE_BUTTON_SIZE,
                    Component.translatable("harvestfestival.stats.close"));
            this.onPressAction = onPressAction;
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            Identifier sprite = this.active && this.isHovered()
                    ? SPRITE_BTN_CLOSE_HIGHLIGHT
                    : SPRITE_BTN_CLOSE;
            graphics.blitSprite(
                    RenderPipelines.GUI_TEXTURED,
                    sprite,
                    this.getX(),
                    this.getY(),
                    StatsBookLayout.CLOSE_BUTTON_SIZE,
                    StatsBookLayout.CLOSE_BUTTON_SIZE);
        }

        @Override
        public void onPress(InputWithModifiers input) {
            if (this.active && this.onPressAction != null) {
                this.onPressAction.run();
            }
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            this.defaultButtonNarrationText(output);
        }
    }
}
