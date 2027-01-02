package harvestfestival.knowledge.client;

import com.mojang.blaze3d.platform.InputConstants;
import harvestfestival.animals.AnimalContent;
import harvestfestival.animals.AnimalSpecies;
import harvestfestival.animals.AnimalStats;
import harvestfestival.core.HfCore;
import harvestfestival.knowledge.MarkNoteReadPayload;
import harvestfestival.knowledge.NoteCategory;
import harvestfestival.knowledge.NoteIcon;
import harvestfestival.knowledge.StatsBookLayout;
import harvestfestival.knowledge.StatsBookLayout.BookListMetrics;
import harvestfestival.knowledge.StatsBookLayout.RelationRowMetrics;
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

/** Farm Journal / Book of Statistics screen rendered as a minimalist open book with adaptive layout. */
public class StatsBookScreen extends Screen {
    // Still actively consumed by NoteVisualRenderer.drawArrow (0, 235, 15x10).
    public static final Identifier LEFT_BOOK_TEXTURE =
            Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "textures/gui/book_cooking_left.png");
    // Still actively consumed by NoteIcon.DEFAULT_TEXTURE, trees.json, upgrading.json, and PAPER notes.
    public static final Identifier ICONS_TEXTURE =
            Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "textures/gui/icons.png");

    private static final Identifier TEX_BOOK_BG =
            Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "textures/gui/sprites/journal/book_bg.png");
    private static final Identifier SPRITE_DIVIDER_LINE = sprite("journal/divider_line");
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
    private static final Identifier SPRITE_ICON_TAB_QUILL = sprite("journal/icons/tab_quill");
    private static final Identifier SPRITE_ICON_SUB_FARMING = sprite("journal/icons/sub_farming");
    private static final Identifier SPRITE_ICON_SUB_ACTIVITIES = sprite("journal/icons/sub_activities");
    private static final Identifier SPRITE_ICON_SUB_TOWN = sprite("journal/icons/sub_town");
    private static final Identifier SPRITE_ICON_SUB_OTHER = sprite("journal/icons/sub_other");
    private static final Identifier SPRITE_ICON_SUB_QUESTS_ACTIVE = sprite("journal/icons/sub_quests_active");
    private static final Identifier SPRITE_ICON_SUB_QUESTS_DONE = sprite("journal/icons/sub_quests_done");
    private static final Identifier SPRITE_PORTRAIT_FRAME_MINIMAL = sprite("journal/portrait_frame_minimal");
    private static final Identifier SPRITE_PORTRAIT_UNKNOWN = sprite("journal/portraits/portrait_unknown");
    private static final Identifier SPRITE_TALK_DONE = sprite("journal/status/talk_done");
    private static final Identifier SPRITE_TALK_PENDING = sprite("journal/status/talk_pending");
    private static final Identifier SPRITE_GIFT_DONE = sprite("journal/status/gift_done");
    private static final Identifier SPRITE_GIFT_PENDING = sprite("journal/status/gift_pending");
    private static final Identifier SPRITE_ROW_HOVER = sprite("journal/row_hover");
    private static final Identifier SPRITE_ROW_SELECTED = sprite("journal/row_selected");
    private static final Identifier SPRITE_SCROLLBAR_TRACK = sprite("journal/scrollbar_track");
    private static final Identifier SPRITE_SCROLLBAR_THUMB = sprite("journal/scrollbar_thumb");

    private static final Identifier HEART_CONTAINER_SPRITE =
            Identifier.withDefaultNamespace("hud/heart/container");
    private static final Identifier HEART_FULL_SPRITE =
            Identifier.withDefaultNamespace("hud/heart/full");

    private static final int LEGACY_TEXTURE_SIZE = 256;
    private static final int TITLE_INK = 0xFF4A2E1B;
    private static final int BODY_INK = 0xFF63422B;
    private static final int MUTED_INK = 0xFF9C856B;
    private static final int SECRET_INK = 0xFF005A50;
    private static final int GOLD_INK = 0xFF8C6214;
    private static final int SEARCH_TEXT_COLOR = 0xFF4A2E1B;
    private static final int SEARCH_HINT_COLOR = 0xFF9C856B;
    private static final int SLOT_HOVER_OUTLINE = 0xFFD2A45A;
    private static final int SLOT_SELECTED_OUTLINE = 0xFFB07830;
    private static final int TAB_HOVER_OVERLAY = 0x28FFF6E3;
    private static final int UNREAD_BADGE_BG = 0xEE3E230E;
    private static final int UNREAD_BADGE_COLOR = 0xFFFFE066;
    private static final DecimalFormat NUMBER_FORMAT = new DecimalFormat("#,###");

    private StatsBookSnapshot snapshot;
    private MainTab currentTab = MainTab.COLLECTIONS;
    private int selectedCategoryIndex;
    private NoteCategory selectedNoteCategory = NoteCategory.FARMING;
    private RelationsSubTab selectedRelationsSubTab = RelationsSubTab.NPCS;
    private QuestSubTab selectedQuestSubTab = QuestSubTab.ACTIVE;
    private @Nullable Identifier selectedCollectionItemId;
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
    private boolean suppressSearchCallback;
    private String collectionSearchQuery = "";
    private String notesSearchQuery = "";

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

        // Main left tabs (unselected tabs render behind book_bg, selected tab bridges across cover+edges).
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
                SPRITE_ICON_TAB_QUILL,
                ItemStack.EMPTY,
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
                                    this.selectedCollectionItemId = null;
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
                        case FARMING -> SPRITE_ICON_SUB_FARMING;
                        case ACTIVITIES -> SPRITE_ICON_SUB_ACTIVITIES;
                        case TOWNSHIP -> SPRITE_ICON_SUB_TOWN;
                        case OTHER -> SPRITE_ICON_SUB_OTHER;
                    };
                    addRightTab(new JournalTabButton(
                            layout.rightTabX(),
                            layout.rightTabY(i),
                            false,
                            Component.translatable(category.titleKey()),
                            iconSprite,
                            ItemStack.EMPTY,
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
                        SPRITE_ICON_SUB_QUESTS_ACTIVE,
                        ItemStack.EMPTY,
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

        // Collections paginates on the left page; Relations, Notes, and Quests paginate on the right page.
        boolean leftPaging = this.currentTab == MainTab.COLLECTIONS;
        int prevX = leftPaging ? layout.leftPagePrevX() : layout.rightPagePrevX();
        int nextX = leftPaging ? layout.leftPageNextX() : layout.rightPageNextX();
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

        boolean searchEnabled = isSearchEnabled();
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
        this.suppressSearchCallback = true;
        this.searchBox.setValue(activeSearchQuery());
        this.suppressSearchCallback = false;
        this.searchBox.setResponder(this::onSearchChanged);
        this.searchBox.visible = searchEnabled;
        this.searchBox.active = searchEnabled;
        this.addRenderableWidget(this.searchBox);

        // Added via addWidget so it renders strictly above book contents.
        this.closeButton = new CloseButton(layout.closeX(), layout.closeY(), this::onClose);
        this.addWidget(this.closeButton);

        updatePaginationButtons();
    }

    private boolean isSearchEnabled() {
        return this.currentTab == MainTab.COLLECTIONS || this.currentTab == MainTab.NOTES;
    }

    private String activeSearchQuery() {
        return this.currentTab == MainTab.NOTES ? this.notesSearchQuery : this.collectionSearchQuery;
    }

    private void onSearchChanged(String text) {
        if (this.suppressSearchCallback) {
            return;
        }
        if (this.currentTab == MainTab.NOTES) {
            if (!text.equals(this.notesSearchQuery)) {
                this.notesSearchQuery = text;
                this.notesScrollOffset = 0;
                updatePaginationButtons();
            }
        } else if (this.currentTab == MainTab.COLLECTIONS) {
            if (!text.equals(this.collectionSearchQuery)) {
                this.collectionSearchQuery = text;
                this.collectionPage = 0;
                updatePaginationButtons();
            }
        }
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

    private List<NoteEntry> filteredNotes() {
        return StatsBookModel.filterNotes(
                this.snapshot.notes(),
                this.selectedNoteCategory,
                this.notesSearchQuery,
                entry -> Component.translatable(entry.titleKey()).getString());
    }

    private @Nullable BookListMetrics activeListMetrics(StatsBookLayout layout) {
        return switch (this.currentTab) {
            case NOTES -> layout.noteList();
            case QUESTS -> layout.questList();
            default -> null;
        };
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) {
            return true;
        }
        StatsBookLayout layout = computeLayout();
        if (isSearchEnabled() && this.searchBox != null) {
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

        if (event.button() == 0 && this.currentTab == MainTab.COLLECTIONS) {
            CollectionCategorySnapshot category = currentCategory();
            if (category != null) {
                List<CollectionItemEntry> filtered = StatsBookModel.filterCollection(
                        category.items(), this.collectionSearchQuery, StatsBookScreen::itemDisplayName);
                PageSlice<CollectionItemEntry> slice = StatsBookModel.paginate(
                        filtered, this.collectionPage, layout.collectionPageSize());
                int cols = layout.collectionCols();
                for (int idx = 0; idx < slice.items().size(); idx++) {
                    int slotX = layout.collectionSlotX(idx % cols);
                    int slotY = layout.collectionSlotY(idx / cols);
                    if (isHovered((int) event.x(), (int) event.y(), slotX, slotY, StatsBookLayout.SLOT_SIZE, StatsBookLayout.SLOT_SIZE)) {
                        Identifier clickedId = slice.items().get(idx).itemId();
                        this.selectedCollectionItemId = clickedId.equals(this.selectedCollectionItemId) ? null : clickedId;
                        AbstractWidget.playButtonClickSound(Minecraft.getInstance().getSoundManager());
                        return true;
                    }
                }
            }
        }

        BookListMetrics list = activeListMetrics(layout);
        if (event.button() == 0 && list != null) {
            double mx = event.x();
            double my = event.y();
            int itemCount = this.currentTab == MainTab.NOTES
                    ? filteredNotes().size()
                    : StatsBookModel.selectQuests(this.snapshot, this.selectedQuestSubTab).size();

            if (mx >= list.listX() && mx < list.listX() + list.rowW()
                    && my >= list.listY() && my < list.listY() + list.listHeight()) {
                int relY = (int) (my - list.listY());
                int row = relY / list.rowStride();
                int withinRow = relY % list.rowStride();
                if (withinRow < list.rowH()) {
                    if (this.currentTab == MainTab.NOTES) {
                        List<NoteEntry> filtered = filteredNotes();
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

            if (itemCount > list.visibleRows()
                    && mx >= list.trackX() && mx < list.trackX() + StatsBookLayout.SCROLLBAR_WIDTH
                    && my >= list.trackY() && my < list.trackY() + list.trackH()) {
                int currentOffset = this.currentTab == MainTab.NOTES ? this.notesScrollOffset : this.questsScrollOffset;
                ScrollbarMetrics metrics = StatsBookModel.computeScrollbar(
                        list.trackY(),
                        list.trackH(),
                        itemCount,
                        list.visibleRows(),
                        currentOffset,
                        StatsBookLayout.MIN_SCROLLBAR_THUMB_HEIGHT);
                if (my >= metrics.thumbY() && my < metrics.thumbY() + metrics.thumbHeight()) {
                    this.draggingScrollbar = true;
                    return true;
                }
                int dir = my < metrics.thumbY() ? -1 : 1;
                scrollSplitList(dir * list.visibleRows(), itemCount, list.visibleRows());
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        BookListMetrics list = activeListMetrics(computeLayout());
        if (this.draggingScrollbar && event.button() == 0 && list != null) {
            int itemCount = this.currentTab == MainTab.NOTES
                    ? filteredNotes().size()
                    : StatsBookModel.selectQuests(this.snapshot, this.selectedQuestSubTab).size();
            if (itemCount > list.visibleRows()) {
                int target = StatsBookModel.scrollOffsetForThumbDrag(
                        list.trackY(),
                        list.trackH(),
                        itemCount,
                        list.visibleRows(),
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
        BookListMetrics list = activeListMetrics(layout);
        if (list != null) {
            if (mouseX >= list.detailX()
                    && mouseX < list.detailX() + list.detailW()
                    && mouseY >= layout.bodyTopY()
                    && mouseY < layout.pageBottomY()) {
                changePage(delta);
                return true;
            }
            int itemCount = this.currentTab == MainTab.NOTES
                    ? filteredNotes().size()
                    : StatsBookModel.selectQuests(this.snapshot, this.selectedQuestSubTab).size();
            scrollSplitList(delta, itemCount, list.visibleRows());
            return true;
        }
        changePage(delta);
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        StatsBookLayout layout = computeLayout();
        BookListMetrics list = activeListMetrics(layout);
        if (list != null && !(this.searchBox != null && this.searchBox.isFocused())) {
            if (key == InputConstants.KEY_UP || key == InputConstants.KEY_DOWN) {
                int delta = key == InputConstants.KEY_UP ? -1 : 1;
                if (this.currentTab == MainTab.NOTES) {
                    scrollSplitList(delta, filteredNotes().size(), list.visibleRows());
                } else {
                    moveQuestSelection(delta, list.visibleRows());
                }
                return true;
            }
            if (key == InputConstants.KEY_PAGEUP || key == InputConstants.KEY_PAGEDOWN) {
                int delta = key == InputConstants.KEY_PAGEUP ? -1 : 1;
                if (currentDetailTotalPages(layout) > 1) {
                    changePage(delta);
                } else {
                    int count = this.currentTab == MainTab.NOTES
                            ? filteredNotes().size()
                            : StatsBookModel.selectQuests(this.snapshot, this.selectedQuestSubTab).size();
                    scrollSplitList(delta * list.visibleRows(), count, list.visibleRows());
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

        // 1. Unselected tabs drawn behind the book cover (revealing their 2px outer shadow).
        renderTabs(graphics, mouseX, mouseY, partialTick, false);

        // 2. Open book background (1:1 at 316x196 or spine-preserving cropped halves on narrow viewports).
        renderBookBackground(graphics, layout);

        // 3. Selected left/right tabs bridging seamlessly across cover + layered page edges into cream.
        renderTabs(graphics, mouseX, mouseY, partialTick, true);

        // 4. Left & right page headers and dividers.
        renderHeaders(graphics, layout);

        // 5. Standard renderable widgets (search EditBox, pagination buttons).
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);

        // 6. Active tab content across both book pages.
        switch (this.currentTab) {
            case COLLECTIONS -> renderCollections(graphics, layout, mouseX, mouseY);
            case RELATIONS -> renderRelations(graphics, layout, mouseX, mouseY);
            case NOTES -> renderNotes(graphics, layout, mouseX, mouseY);
            case QUESTS -> renderQuests(graphics, layout, mouseX, mouseY);
        }

        // 7. Advance stratum so close button and tooltips always render above 3D item icons.
        graphics.nextStratum();

        if (this.closeButton != null) {
            this.closeButton.extractRenderState(graphics, mouseX, mouseY, partialTick);
        }

        // 8. Deferred tooltips emitted last.
        if (!this.pendingTooltipLines.isEmpty()) {
            graphics.setComponentTooltipForNextFrame(this.font, this.pendingTooltipLines, mouseX, mouseY);
        } else if (this.pendingTooltip != null) {
            graphics.setTooltipForNextFrame(this.font, this.pendingTooltip, mouseX, mouseY);
        }
    }

    private void renderBookBackground(GuiGraphicsExtractor graphics, StatsBookLayout layout) {
        int bx = layout.bookX();
        int by = layout.bookY();
        int bw = layout.bookW();
        int bh = layout.bookH();
        if (bw == StatsBookLayout.BOOK_FULL_WIDTH) {
            graphics.blit(RenderPipelines.GUI_TEXTURED, TEX_BOOK_BG, bx, by, 0.0F, 0.0F, bw, bh, 316, 196);
            return;
        }
        // Preserve outer cover (9px each side) and central spine shadow on narrow viewports (e.g. 320x240).
        int leftHalfW = bw / 2;
        int rightHalfW = bw - leftHalfW;
        int leftInnerW = leftHalfW - 9;
        int rightInnerW = rightHalfW - 9;
        graphics.blit(RenderPipelines.GUI_TEXTURED, TEX_BOOK_BG, bx, by, 0.0F, 0.0F, 9, bh, 316, 196);
        graphics.blit(RenderPipelines.GUI_TEXTURED, TEX_BOOK_BG, bx + 9, by, 158.0F - leftInnerW, 0.0F, leftInnerW, bh, 316, 196);
        graphics.blit(RenderPipelines.GUI_TEXTURED, TEX_BOOK_BG, bx + leftHalfW, by, 158.0F, 0.0F, rightInnerW, bh, 316, 196);
        graphics.blit(RenderPipelines.GUI_TEXTURED, TEX_BOOK_BG, bx + bw - 9, by, 307.0F, 0.0F, 9, bh, 316, 196);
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

    private void renderHeaders(GuiGraphicsExtractor graphics, StatsBookLayout layout) {
        // Left page header: bold title + right-aligned counter + divider_line.
        String leftTitle = activeLeftTitleText();
        String counter = activeCounterText();
        int counterW = counter.isEmpty() ? 0 : this.font.width(counter);
        int titleMaxW = Math.max(40, layout.pageW() - (counter.isEmpty() ? 0 : counterW + 6));
        Component titleComp = Component.literal(clipStyledToWidth(leftTitle, titleMaxW, true)).withStyle(ChatFormatting.BOLD);
        graphics.text(this.font, titleComp, layout.leftPageX(), layout.pageTopY() + 4, TITLE_INK, false);
        if (!counter.isEmpty()) {
            graphics.text(this.font, counter, layout.leftPageX() + layout.pageW() - counterW, layout.pageTopY() + 4, MUTED_INK, false);
        }
        drawDivider(graphics, layout.leftPageX(), layout.headerDividerY(), layout.pageW());

        // Right page header: search box (Collections/Notes), NPC label (Quests), or clean (Relations) + divider_line.
        if (isSearchEnabled()) {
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
                    layout.searchBoxX() + 3,
                    layout.searchBoxY() + 3,
                    StatsBookLayout.SEARCH_ICON_SIZE,
                    StatsBookLayout.SEARCH_ICON_SIZE);
            if (activeSearchQuery().isEmpty() && (this.searchBox == null || !this.searchBox.isFocused())) {
                // Draw placeholder manually with dropShadow = false (EditBox.setHint forces dropShadow = true in 26.2).
                graphics.text(
                        this.font,
                        clipToWidth(Component.translatable("harvestfestival.stats.search.hint").getString(), layout.searchEditW()),
                        layout.searchEditX(),
                        layout.searchEditY(),
                        SEARCH_HINT_COLOR,
                        false);
            }
        } else if (this.currentTab == MainTab.QUESTS) {
            List<ActiveQuestEntry> questList = StatsBookModel.selectQuests(this.snapshot, this.selectedQuestSubTab);
            ActiveQuestEntry selectedQuest = currentSelectedQuest(questList);
            if (selectedQuest != null) {
                Component npcLine = Component.translatable(
                        "harvestfestival.stats.quests.npc",
                        Component.translatable(selectedQuest.npcNameKey()));
                int maxNpcW = Math.max(40, layout.closeX() - 4 - layout.rightPageX());
                graphics.text(
                        this.font,
                        clipToWidth(npcLine.getString(), maxNpcW),
                        layout.rightPageX(),
                        layout.pageTopY() + 4,
                        MUTED_INK,
                        false);
            }
        }
        drawDivider(graphics, layout.rightPageX(), layout.headerDividerY(), layout.pageW());
    }

    private void drawDivider(GuiGraphicsExtractor graphics, int x, int y, int width) {
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SPRITE_DIVIDER_LINE, x, y, width, 1);
    }

    private String activeLeftTitleText() {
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
                    layout.leftPageCenterX(),
                    layout.bodyTopY() + layout.bodyHeight() / 2 - 4,
                    MUTED_INK);
            return;
        }

        List<CollectionItemEntry> filtered = StatsBookModel.filterCollection(
                category.items(),
                this.collectionSearchQuery,
                StatsBookScreen::itemDisplayName);
        PageSlice<CollectionItemEntry> slice = StatsBookModel.paginate(
                filtered,
                this.collectionPage,
                layout.collectionPageSize());
        this.collectionPage = slice.page();

        CollectionItemEntry hoveredEntry = null;
        CollectionItemEntry pinnedEntry = null;
        if (this.selectedCollectionItemId != null) {
            for (CollectionItemEntry candidate : category.items()) {
                if (candidate.itemId().equals(this.selectedCollectionItemId)) {
                    pinnedEntry = candidate;
                    break;
                }
            }
        }

        if (slice.items().isEmpty()) {
            drawCenteredNoShadow(
                    graphics,
                    Component.translatable("harvestfestival.stats.collection.empty"),
                    layout.leftPageCenterX(),
                    layout.bodyTopY() + layout.bodyHeight() / 2 - 4,
                    MUTED_INK);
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
                    graphics.item(stack, slotX + 2, slotY + 2);
                } else {
                    SilhouetteItemsRenderState.Entry sil = resolveSilhouetteEntry(stack, slotX + 2, slotY + 2);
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

            // Pass 3: Selected / hover outline and deferred tooltip.
            for (int idx = 0; idx < pageItems.size(); idx++) {
                CollectionItemEntry entry = pageItems.get(idx);
                int slotX = layout.collectionSlotX(idx % cols);
                int slotY = layout.collectionSlotY(idx / cols);
                boolean hovered = isHovered(mouseX, mouseY, slotX, slotY, StatsBookLayout.SLOT_SIZE, StatsBookLayout.SLOT_SIZE);
                boolean selected = entry.itemId().equals(this.selectedCollectionItemId);
                if (hovered) {
                    graphics.outline(slotX, slotY, StatsBookLayout.SLOT_SIZE, StatsBookLayout.SLOT_SIZE, SLOT_HOVER_OUTLINE);
                    hoveredEntry = entry;
                    this.pendingTooltipLines = buildCollectionTooltip(entry);
                } else if (selected) {
                    graphics.outline(slotX, slotY, StatsBookLayout.SLOT_SIZE, StatsBookLayout.SLOT_SIZE, SLOT_SELECTED_OUTLINE);
                }
            }
        }

        // Right page: item detail sheet (hover > pinned > category summary).
        CollectionItemEntry detailEntry = hoveredEntry != null ? hoveredEntry : pinnedEntry;
        renderCollectionDetail(graphics, layout, category, detailEntry);

        // Left page footer pagination.
        renderPageFooter(graphics, layout.leftPageCenterX(), layout.footerY(), slice.page(), slice.totalPages());
    }

    private void renderCollectionDetail(
            GuiGraphicsExtractor graphics,
            StatsBookLayout layout,
            CollectionCategorySnapshot category,
            @Nullable CollectionItemEntry entry) {
        int rx = layout.rightPageX();
        int rw = layout.pageW();
        int rCenter = layout.rightPageCenterX();
        int topY = layout.bodyTopY();

        if (entry == null) {
            CollectionSummary summary = StatsBookModel.collectionSummary(category);
            Component catTitle = Component.literal(
                    clipStyledToWidth(Component.translatable(category.titleKey()).getString(), rw - 4, true))
                    .withStyle(ChatFormatting.BOLD);
            int y = topY + 24;
            drawCenteredNoShadow(graphics, catTitle, rCenter, y, TITLE_INK);
            y += 14;
            drawDivider(graphics, rx + 8, y, rw - 16);
            y += 10;
            drawCenteredNoShadow(graphics, Component.literal(summary.obtainedCount() + " / " + summary.totalCount()), rCenter, y, BODY_INK);
            y += 13;
            drawCenteredNoShadow(
                    graphics,
                    Component.translatable("harvestfestival.stats.collection.total_shipped", NUMBER_FORMAT.format(summary.totalShipped())),
                    rCenter,
                    y,
                    BODY_INK);
            y += 20;
            List<FormattedCharSequence> hintLines = this.font.split(
                    Component.translatable("harvestfestival.stats.collection.select_hint"),
                    Math.max(40, rw - 12));
            for (FormattedCharSequence line : hintLines) {
                drawCenteredNoShadow(graphics, line, rCenter, y, MUTED_INK);
                y += 10;
            }
            return;
        }

        int frameSize = 24;
        int frameX = rCenter - frameSize / 2;
        int frameY = topY + 8;
        graphics.blitSprite(
                RenderPipelines.GUI_TEXTURED,
                entry.obtained() ? SPRITE_ITEM_SLOT : SPRITE_ITEM_SLOT_LOCKED,
                frameX,
                frameY,
                frameSize,
                frameSize);
        ItemStack stack = resolveItemStack(entry.itemId());
        if (entry.obtained()) {
            graphics.item(stack, frameX + 4, frameY + 4);
        } else {
            SilhouetteItemsRenderState.Entry sil = resolveSilhouetteEntry(stack, frameX + 4, frameY + 4);
            if (sil != null) {
                submitSilhouettes(graphics, List.of(sil), frameX, frameY, frameX + frameSize, frameY + frameSize);
            }
        }
        graphics.nextStratum();

        int y = frameY + frameSize + 8;
        if (entry.obtained()) {
            Component nameComp = Component.literal(itemDisplayName(entry)).withStyle(ChatFormatting.BOLD);
            List<FormattedCharSequence> nameLines = this.font.split(nameComp, Math.max(40, rw - 8));
            int shownNameLines = Math.min(2, nameLines.size());
            for (int i = 0; i < shownNameLines; i++) {
                drawCenteredNoShadow(graphics, nameLines.get(i), rCenter, y, TITLE_INK);
                y += 10;
            }
            y += 4;
            drawDivider(graphics, rx + 6, y, rw - 12);
            y += 8;

            if (StatsBookModel.isPriceRevealed(entry)) {
                drawCenteredNoShadow(
                        graphics,
                        Component.translatable("harvestfestival.stats.collection.value", NUMBER_FORMAT.format(entry.sellValue())),
                        rCenter,
                        y,
                        GOLD_INK);
                y += 13;
            } else if (entry.sellValue() > 0L) {
                drawCenteredNoShadow(
                        graphics,
                        Component.translatable("harvestfestival.stats.collection.value_hidden"),
                        rCenter,
                        y,
                        MUTED_INK);
                y += 13;
            }

            if (entry.shippedCount() > 0L) {
                drawCenteredNoShadow(
                        graphics,
                        Component.translatable("harvestfestival.stats.collection.shipped", NUMBER_FORMAT.format(entry.shippedCount())),
                        rCenter,
                        y,
                        BODY_INK);
            } else {
                drawCenteredNoShadow(
                        graphics,
                        Component.translatable("harvestfestival.stats.collection.obtained"),
                        rCenter,
                        y,
                        MUTED_INK);
            }
        } else {
            drawCenteredNoShadow(
                    graphics,
                    Component.translatable("harvestfestival.stats.collection.unknown").withStyle(ChatFormatting.BOLD),
                    rCenter,
                    y,
                    MUTED_INK);
            y += 14;
            drawDivider(graphics, rx + 6, y, rw - 12);
            y += 10;
            drawCenteredNoShadow(
                    graphics,
                    Component.translatable("harvestfestival.stats.collection.unobtained"),
                    rCenter,
                    y,
                    MUTED_INK);
        }
    }

    private void renderRelations(
            GuiGraphicsExtractor graphics, StatsBookLayout layout, int mouseX, int mouseY) {
        if (this.selectedRelationsSubTab == RelationsSubTab.ANIMALS) {
            renderAnimalRelations(graphics, layout, mouseX, mouseY);
            return;
        }

        RelationRowMetrics rowsMetrics = layout.relationRows();
        PageSlice<NpcRelationEntry> slice = StatsBookModel.paginate(
                this.snapshot.relations(),
                this.relationsPage,
                layout.relationsPageSize());
        this.relationsPage = slice.page();

        if (slice.items().isEmpty()) {
            drawCenteredNoShadow(
                    graphics,
                    Component.translatable("harvestfestival.stats.relations.empty"),
                    layout.leftPageCenterX(),
                    layout.bodyTopY() + layout.bodyHeight() / 2 - 4,
                    MUTED_INK);
        } else {
            List<NpcRelationEntry> entries = slice.items();
            for (int idx = 0; idx < entries.size(); idx++) {
                NpcRelationEntry entry = entries.get(idx);
                int rowX = rowsMetrics.pageX(idx);
                int rowOnPage = rowsMetrics.rowIndexOnPage(idx);
                int rowY = rowsMetrics.rowY(rowOnPage);
                boolean hovered = isHovered(mouseX, mouseY, rowX, rowY, rowsMetrics.rowW(), rowsMetrics.rowH());

                if (hovered) {
                    graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SPRITE_ROW_HOVER, rowX, rowY, rowsMetrics.rowW(), rowsMetrics.rowH());
                }

                renderPortraitFrame(
                        graphics,
                        rowsMetrics.portraitFrameX(rowX),
                        rowsMetrics.portraitFrameY(rowY),
                        rowsMetrics.portraitFrameSize(),
                        entry.met() ? entry.texture() : null);

                boolean marriedVisible = entry.met() && entry.married();
                String rawName = entry.met()
                        ? Component.translatable(entry.nameKey()).getString()
                        : Component.translatable("harvestfestival.stats.relations.unknown").getString();
                graphics.text(
                        this.font,
                        clipToWidth(rawName, rowsMetrics.npcNameMaxWidth(marriedVisible)),
                        rowsMetrics.infoX(rowX),
                        rowsMetrics.nameY(rowY),
                        entry.met() ? TITLE_INK : MUTED_INK,
                        false);

                if (marriedVisible) {
                    drawStatusBadge(graphics, rowsMetrics.marriedBadgeX(rowX), rowsMetrics.statusIconY(rowY) + 2, "♥", true, 0xFFD81B60);
                }
                boolean talked = entry.met() && entry.talked();
                boolean gifted = entry.met() && entry.gifted();
                graphics.blitSprite(
                        RenderPipelines.GUI_TEXTURED,
                        talked ? SPRITE_TALK_DONE : SPRITE_TALK_PENDING,
                        rowsMetrics.talkIconX(rowX),
                        rowsMetrics.statusIconY(rowY),
                        StatsBookLayout.STATUS_ICON_SIZE,
                        StatsBookLayout.STATUS_ICON_SIZE);
                graphics.blitSprite(
                        RenderPipelines.GUI_TEXTURED,
                        gifted ? SPRITE_GIFT_DONE : SPRITE_GIFT_PENDING,
                        rowsMetrics.giftIconX(rowX),
                        rowsMetrics.statusIconY(rowY),
                        StatsBookLayout.STATUS_ICON_SIZE,
                        StatsBookLayout.STATUS_ICON_SIZE);

                int filledHearts = entry.met() ? entry.hearts() : 0;
                drawHearts(graphics, rowsMetrics.infoX(rowX), rowsMetrics.heartsY(rowY), rowsMetrics.heartStep(), filledHearts, RelationshipData.MAX_HEARTS);

                if (rowOnPage < rowsMetrics.rowsPerPage() - 1 && idx + 1 < entries.size()) {
                    drawDivider(graphics, rowX, rowsMetrics.rowBottom(rowOnPage), rowsMetrics.rowW());
                }

                if (hovered) {
                    this.pendingTooltipLines = buildRelationTooltip(entry);
                }
            }
        }

        renderPageFooter(graphics, layout.rightPageCenterX(), layout.footerY(), slice.page(), slice.totalPages());
    }

    private void renderAnimalRelations(
            GuiGraphicsExtractor graphics, StatsBookLayout layout, int mouseX, int mouseY) {
        RelationRowMetrics rowsMetrics = layout.relationRows();
        PageSlice<AnimalRelationEntry> slice = StatsBookModel.paginate(
                this.snapshot.animals(),
                this.animalRelationsPage,
                layout.relationsPageSize());
        this.animalRelationsPage = slice.page();

        if (slice.items().isEmpty()) {
            List<FormattedCharSequence> emptyLines = this.font.split(
                    Component.translatable("harvestfestival.stats.relations.animals.empty").withStyle(ChatFormatting.BOLD),
                    Math.max(40, layout.pageW() - 8));
            int y = layout.bodyTopY() + 34;
            for (FormattedCharSequence line : emptyLines) {
                drawCenteredNoShadow(graphics, line, layout.leftPageCenterX(), y, TITLE_INK);
                y += 10;
            }
            List<FormattedCharSequence> hintLines = this.font.split(
                    Component.translatable("harvestfestival.stats.relations.animals.empty_hint"),
                    Math.max(40, layout.pageW() - 8));
            y += 4;
            for (FormattedCharSequence line : hintLines) {
                drawCenteredNoShadow(graphics, line, layout.leftPageCenterX(), y, MUTED_INK);
                y += 10;
            }
        } else {
            List<AnimalRelationEntry> entries = slice.items();

            // Pass 1: Row hover highlights, minimal portrait frames, and row dividers.
            for (int idx = 0; idx < entries.size(); idx++) {
                int rowX = rowsMetrics.pageX(idx);
                int rowOnPage = rowsMetrics.rowIndexOnPage(idx);
                int rowY = rowsMetrics.rowY(rowOnPage);
                boolean hovered = isHovered(mouseX, mouseY, rowX, rowY, rowsMetrics.rowW(), rowsMetrics.rowH());
                if (hovered) {
                    graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SPRITE_ROW_HOVER, rowX, rowY, rowsMetrics.rowW(), rowsMetrics.rowH());
                }
                graphics.blitSprite(
                        RenderPipelines.GUI_TEXTURED,
                        SPRITE_PORTRAIT_FRAME_MINIMAL,
                        rowsMetrics.portraitFrameX(rowX),
                        rowsMetrics.portraitFrameY(rowY),
                        rowsMetrics.portraitFrameSize(),
                        rowsMetrics.portraitFrameSize());
                if (rowOnPage < rowsMetrics.rowsPerPage() - 1 && idx + 1 < entries.size()) {
                    drawDivider(graphics, rowX, rowsMetrics.rowBottom(rowOnPage), rowsMetrics.rowW());
                }
            }

            // Pass 2: 3D spawner icons centered inside minimal portrait frames.
            for (int idx = 0; idx < entries.size(); idx++) {
                AnimalRelationEntry entry = entries.get(idx);
                int rowX = rowsMetrics.pageX(idx);
                int rowY = rowsMetrics.rowY(rowsMetrics.rowIndexOnPage(idx));
                graphics.item(animalIconStack(entry.species()), rowsMetrics.animalIconX(rowX), rowsMetrics.animalIconY(rowY));
            }

            graphics.nextStratum();

            // Pass 3: Compact badges, names, vanilla hearts, and tooltips.
            int stride = rowsMetrics.animalBadgeStride();
            for (int idx = 0; idx < entries.size(); idx++) {
                AnimalRelationEntry entry = entries.get(idx);
                int rowX = rowsMetrics.pageX(idx);
                int rowY = rowsMetrics.rowY(rowsMetrics.rowIndexOnPage(idx));
                boolean hovered = isHovered(mouseX, mouseY, rowX, rowY, rowsMetrics.rowW(), rowsMetrics.rowH());

                int cursorX = rowsMetrics.infoRight(rowX) - StatsBookLayout.ANIMAL_BADGE_SIZE;
                int badgeY = rowsMetrics.animalBadgeY(rowY);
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

                int infoX = rowsMetrics.infoX(rowX);
                int nameMaxW = Math.max(20, leftmostBadgeX - 2 - infoX);
                String displayName = StatsBookModel.animalDisplayName(entry, key -> Component.translatable(key).getString());
                graphics.text(
                        this.font,
                        clipToWidth(displayName, nameMaxW),
                        infoX,
                        rowsMetrics.nameY(rowY),
                        TITLE_INK,
                        false);

                drawHearts(graphics, infoX, rowsMetrics.heartsY(rowY), rowsMetrics.heartStep(), entry.hearts(), StatsBookModel.ANIMAL_MAX_HEARTS);

                if (hovered) {
                    this.pendingTooltipLines = buildAnimalTooltip(entry);
                }
            }
        }

        renderPageFooter(graphics, layout.rightPageCenterX(), layout.footerY(), slice.page(), slice.totalPages());
    }

    private void renderPortraitFrame(
            GuiGraphicsExtractor graphics, int frameX, int frameY, int frameSize, @Nullable Identifier texture) {
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SPRITE_PORTRAIT_FRAME_MINIMAL, frameX, frameY, frameSize, frameSize);
        int innerX = frameX + StatsBookLayout.PORTRAIT_FRAME_INSET;
        int innerY = frameY + StatsBookLayout.PORTRAIT_FRAME_INSET;
        int innerSize = frameSize - StatsBookLayout.PORTRAIT_FRAME_INSET * 2;
        if (texture != null && isValidNpcPortraitTexture(texture)) {
            graphics.blit(RenderPipelines.GUI_TEXTURED, texture, innerX, innerY, 8.0F, 8.0F, innerSize, innerSize, 8, 8, 64, 64);
            graphics.blit(RenderPipelines.GUI_TEXTURED, texture, innerX, innerY, 40.0F, 8.0F, innerSize, innerSize, 8, 8, 64, 64);
        } else {
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SPRITE_PORTRAIT_UNKNOWN, innerX, innerY, innerSize, innerSize);
        }
    }

    private void drawHearts(
            GuiGraphicsExtractor graphics, int startX, int y, int step, int filledCount, int maxHearts) {
        for (int h = 0; h < maxHearts; h++) {
            int hx = startX + (h * step);
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, HEART_CONTAINER_SPRITE, hx, y, StatsBookLayout.HEART_SIZE, StatsBookLayout.HEART_SIZE);
            if (h < filledCount) {
                graphics.blitSprite(RenderPipelines.GUI_TEXTURED, HEART_FULL_SPRITE, hx, y, StatsBookLayout.HEART_SIZE, StatsBookLayout.HEART_SIZE);
            }
        }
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

    private @Nullable Identifier findNpcTexture(Identifier npcId) {
        for (NpcRelationEntry rel : this.snapshot.relations()) {
            if (rel.npcId().equals(npcId)) {
                return rel.texture();
            }
        }
        return null;
    }

    private void renderNotes(
            GuiGraphicsExtractor graphics, StatsBookLayout layout, int mouseX, int mouseY) {
        BookListMetrics list = layout.noteList();
        List<NoteEntry> filtered = filteredNotes();
        this.notesScrollOffset = StatsBookModel.clampScrollOffset(
                this.notesScrollOffset, filtered.size(), list.visibleRows());

        renderScrollbar(graphics, list, filtered.size(), this.notesScrollOffset);

        if (filtered.isEmpty()) {
            List<FormattedCharSequence> emptyLines = this.font.split(
                    Component.translatable("harvestfestival.stats.notes.empty"),
                    Math.max(40, list.rowW() - 8));
            int y = list.listY() + 28;
            int centerX = list.listX() + list.rowW() / 2;
            for (FormattedCharSequence line : emptyLines) {
                drawCenteredNoShadow(graphics, line, centerX, y, MUTED_INK);
                y += 10;
            }
        } else {
            int visibleCount = Math.min(list.visibleRows(), filtered.size() - this.notesScrollOffset);

            // Pass 1: Selected / hover backgrounds.
            for (int row = 0; row < visibleCount; row++) {
                NoteEntry entry = filtered.get(this.notesScrollOffset + row);
                int rowY = list.rowY(row);
                boolean selected = entry.learned() && entry.id().equals(this.selectedNoteId);
                boolean hovered = isHovered(mouseX, mouseY, list.listX(), rowY, list.rowW(), list.rowH());
                if (selected) {
                    graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SPRITE_ROW_SELECTED, list.listX(), rowY, list.rowW(), list.rowH());
                } else if (hovered && entry.learned()) {
                    graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SPRITE_ROW_HOVER, list.listX(), rowY, list.rowW(), list.rowH());
                }
            }

            // Pass 2: Note icons (locked ITEM notes batched into pure black silhouettes).
            List<SilhouetteItemsRenderState.Entry> silhouettes = new ArrayList<>();
            for (int row = 0; row < visibleCount; row++) {
                NoteEntry entry = filtered.get(this.notesScrollOffset + row);
                int iconX = list.rowIconX();
                int iconY = list.rowIconY(row);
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
                    list.rowIconX() - 2,
                    list.listY() - 2,
                    list.rowIconX() + 18,
                    list.listY() + list.listHeight() + 2);

            graphics.nextStratum();

            // Pass 3: Titles, unread badges, and tooltips.
            for (int row = 0; row < visibleCount; row++) {
                NoteEntry entry = filtered.get(this.notesScrollOffset + row);
                int rowY = list.rowY(row);

                String rawTitle = entry.learned()
                        ? Component.translatable(entry.titleKey()).getString()
                        : StatsBookModel.LOCKED_NOTE_TITLE;
                int titleColor = !entry.learned()
                        ? MUTED_INK
                        : (entry.secret() ? SECRET_INK : TITLE_INK);
                graphics.text(
                        this.font,
                        clipToWidth(rawTitle, list.rowTextMaxW(entry.isUnread())),
                        list.rowTextX(),
                        rowY + (list.rowH() - 8) / 2,
                        titleColor,
                        false);

                if (entry.isUnread()) {
                    int bx = list.rowUnreadBadgeX();
                    int by = rowY + (list.rowH() - 9) / 2;
                    graphics.fill(bx, by, bx + 8, by + 9, UNREAD_BADGE_BG);
                    graphics.text(this.font, "!", bx + 2, by + 1, UNREAD_BADGE_COLOR, false);
                }

                if (isHovered(mouseX, mouseY, list.listX(), rowY, list.rowW(), list.rowH())) {
                    this.pendingTooltipLines = buildNoteTooltip(entry);
                }
            }
        }

        // Right page: selected note title, divider, paginated text, and NoteVisualRenderer on page 0.
        int detailX = list.detailX();
        int detailY = list.detailY();
        int detailW = list.detailW();
        int detailCenterX = list.detailCenterX();
        NoteEntry selectedNote = currentSelectedNote();
        if (selectedNote == null) {
            List<FormattedCharSequence> promptLines = this.font.split(
                    Component.translatable("harvestfestival.stats.notes.select_prompt"),
                    Math.max(40, detailW - 8));
            int startY = detailY + (list.detailH() - promptLines.size() * 10) / 2;
            for (int i = 0; i < promptLines.size(); i++) {
                drawCenteredNoShadow(graphics, promptLines.get(i), detailCenterX, startY + (i * 10), MUTED_INK);
            }
            return;
        }

        Component noteTitle = Component.literal(
                clipStyledToWidth(Component.translatable(selectedNote.titleKey()).getString(), Math.max(40, detailW - 2), true))
                .withStyle(ChatFormatting.BOLD);
        int titleColor = selectedNote.secret() ? SECRET_INK : TITLE_INK;
        drawCenteredNoShadow(graphics, noteTitle, detailCenterX, detailY, titleColor);
        drawDivider(graphics, detailX, detailY + 10, detailW);

        List<FormattedCharSequence> wrappedBody = wrapNoteBody(selectedNote, Math.max(40, detailW - 2));
        PageSlice<FormattedCharSequence> bodySlice = StatsBookModel.paginate(
                wrappedBody, this.noteTextPage, layout.noteTextLinesPerPage());
        this.noteTextPage = bodySlice.page();
        List<FormattedCharSequence> visibleLines = bodySlice.items();
        int bodyStartY = detailY + 13;
        for (int lineIdx = 0; lineIdx < visibleLines.size(); lineIdx++) {
            graphics.text(this.font, visibleLines.get(lineIdx), detailX + 1, bodyStartY + (lineIdx * 9), BODY_INK, false);
        }
        if (this.noteTextPage == 0) {
            NoteVisualRenderer.render(
                    graphics,
                    this.font,
                    selectedNote.id(),
                    detailX,
                    detailCenterX,
                    bodyStartY + (visibleLines.size() * 9),
                    list.detailBottom(),
                    mouseX,
                    mouseY);
        }
        renderPageFooter(graphics, layout.rightPageCenterX(), layout.footerY(), bodySlice.page(), bodySlice.totalPages());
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
                    Math.max(40, layout.pageW() - 12));
            int startY = layout.bodyTopY() + layout.bodyHeight() / 2 - (emptyLines.size() * 5);
            for (int i = 0; i < emptyLines.size(); i++) {
                drawCenteredNoShadow(graphics, emptyLines.get(i), layout.leftPageCenterX(), startY + (i * 10), TITLE_INK);
            }
            return;
        }

        BookListMetrics list = layout.questList();
        this.questsScrollOffset = StatsBookModel.clampScrollOffset(
                this.questsScrollOffset, questList.size(), list.visibleRows());
        ActiveQuestEntry selectedQuest = currentSelectedQuest(questList);
        int visibleCount = Math.min(list.visibleRows(), questList.size() - this.questsScrollOffset);

        // Pass 1: Selected / hover backgrounds and scrollbar.
        for (int row = 0; row < visibleCount; row++) {
            ActiveQuestEntry entry = questList.get(this.questsScrollOffset + row);
            int rowY = list.rowY(row);
            boolean selected = selectedQuest != null && entry.questId().equals(selectedQuest.questId());
            boolean hovered = isHovered(mouseX, mouseY, list.listX(), rowY, list.rowW(), list.rowH());
            if (selected) {
                graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SPRITE_ROW_SELECTED, list.listX(), rowY, list.rowW(), list.rowH());
            } else if (hovered) {
                graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SPRITE_ROW_HOVER, list.listX(), rowY, list.rowW(), list.rowH());
            }
        }
        renderScrollbar(graphics, list, questList.size(), this.questsScrollOffset);

        // Pass 2: Quest icons in left rows.
        for (int row = 0; row < visibleCount; row++) {
            ActiveQuestEntry entry = questList.get(this.questsScrollOffset + row);
            graphics.item(resolveItemStack(entry.iconItem()), list.rowIconX(), list.rowIconY(row));
        }

        graphics.nextStratum();

        // Pass 3: Left row text/tooltips and right page detail with NPC portrait.
        int rowTextW = list.rowTextMaxW(false);
        for (int row = 0; row < visibleCount; row++) {
            ActiveQuestEntry entry = questList.get(this.questsScrollOffset + row);
            int rowY = list.rowY(row);
            String titleText = Component.translatable(entry.titleKey()).getString();
            String clippedTitle = clipStyledToWidth(titleText, rowTextW, true);
            graphics.text(
                    this.font,
                    Component.literal(clippedTitle).withStyle(ChatFormatting.BOLD),
                    list.rowTextX(),
                    rowY + 3,
                    TITLE_INK,
                    false);
            graphics.text(
                    this.font,
                    clipToWidth(Component.translatable(entry.npcNameKey()).getString(), rowTextW),
                    list.rowTextX(),
                    rowY + 12,
                    MUTED_INK,
                    false);
            if (isHovered(mouseX, mouseY, list.listX(), rowY, list.rowW(), list.rowH())) {
                this.pendingTooltipLines = buildQuestTooltip(entry);
            }
        }

        if (selectedQuest != null) {
            int detailX = list.detailX();
            int detailY = list.detailY();
            int detailW = list.detailW();
            int portraitSize = layout.relationRows().portraitFrameSize();
            renderPortraitFrame(graphics, detailX, detailY, portraitSize, findNpcTexture(selectedQuest.npcId()));

            QuestDetailHeader header = questDetailHeader(list, portraitSize, selectedQuest);
            int titleX = detailX + portraitSize + 5;
            for (int i = 0; i < header.titleLines().size(); i++) {
                graphics.text(this.font, header.titleLines().get(i), titleX, detailY + (i * 9) + 2, TITLE_INK, false);
            }

            drawDivider(graphics, detailX, header.dividerY(), detailW);

            List<FormattedCharSequence> wrappedDesc = wrapPlainText(
                    formatQuestDescription(selectedQuest.descriptionKey()),
                    Math.max(40, detailW - 2));
            PageSlice<FormattedCharSequence> descSlice = StatsBookModel.paginate(
                    wrappedDesc, this.questTextPage, header.linesPerPage());
            this.questTextPage = descSlice.page();
            List<FormattedCharSequence> visibleDesc = descSlice.items();
            for (int lineIdx = 0; lineIdx < visibleDesc.size(); lineIdx++) {
                graphics.text(this.font, visibleDesc.get(lineIdx), detailX + 1, header.bodyStartY() + (lineIdx * 9), BODY_INK, false);
            }
            renderPageFooter(graphics, layout.rightPageCenterX(), layout.footerY(), descSlice.page(), descSlice.totalPages());
        }
    }

    private void renderScrollbar(
            GuiGraphicsExtractor graphics, BookListMetrics list, int itemCount, int scrollOffset) {
        graphics.blitSprite(
                RenderPipelines.GUI_TEXTURED,
                SPRITE_SCROLLBAR_TRACK,
                list.trackX(),
                list.trackY(),
                StatsBookLayout.SCROLLBAR_WIDTH,
                list.trackH());
        if (itemCount > list.visibleRows()) {
            ScrollbarMetrics metrics = StatsBookModel.computeScrollbar(
                    list.trackY(),
                    list.trackH(),
                    itemCount,
                    list.visibleRows(),
                    scrollOffset,
                    StatsBookLayout.MIN_SCROLLBAR_THUMB_HEIGHT);
            graphics.blitSprite(
                    RenderPipelines.GUI_TEXTURED,
                    SPRITE_SCROLLBAR_THUMB,
                    list.trackX(),
                    metrics.thumbY(),
                    StatsBookLayout.SCROLLBAR_WIDTH,
                    metrics.thumbHeight());
        }
    }

    private record QuestDetailHeader(
            List<FormattedCharSequence> titleLines, int dividerY, int bodyStartY, int linesPerPage) {}

    private QuestDetailHeader questDetailHeader(BookListMetrics list, int portraitSize, ActiveQuestEntry quest) {
        Component boldTitle = Component.translatable(quest.titleKey()).withStyle(ChatFormatting.BOLD);
        int textW = Math.max(36, list.detailW() - portraitSize - 5);
        List<FormattedCharSequence> allTitleLines = this.font.split(boldTitle, textW);
        List<FormattedCharSequence> titleLines = allTitleLines.size() > 3
                ? allTitleLines.subList(0, 3)
                : allTitleLines;
        int titleBottomY = list.detailY() + (titleLines.size() * 9) + 2;
        int dividerY = Math.max(list.detailY() + portraitSize + 4, titleBottomY + 3);
        int bodyStartY = dividerY + 5;
        int headerReservedPx = bodyStartY - list.detailY();
        int linesPerPage = list.detailTextLinesPerPage(headerReservedPx);
        return new QuestDetailHeader(titleLines, dividerY, bodyStartY, linesPerPage);
    }

    private void renderPageFooter(
            GuiGraphicsExtractor graphics, int centerX, int footerY, int page, int totalPages) {
        if (totalPages > 1) {
            Component label = Component.translatable("harvestfestival.stats.page", page + 1, totalPages);
            drawCenteredNoShadow(graphics, label, centerX, footerY + 3, MUTED_INK);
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
                        category.items(), this.collectionSearchQuery, StatsBookScreen::itemDisplayName);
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
                        selectedNote, Math.max(40, layout.noteList().detailW() - 2));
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
                BookListMetrics list = layout.questList();
                QuestDetailHeader header = questDetailHeader(list, layout.relationRows().portraitFrameSize(), selectedQuest);
                List<FormattedCharSequence> wrapped = wrapPlainText(
                        formatQuestDescription(selectedQuest.descriptionKey()),
                        Math.max(40, list.detailW() - 2));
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
        if (this.currentTab == MainTab.NOTES) {
            NoteEntry selectedNote = currentSelectedNote();
            if (selectedNote == null) {
                return 1;
            }
            List<FormattedCharSequence> wrapped = wrapNoteBody(
                    selectedNote, Math.max(40, layout.noteList().detailW() - 2));
            return StatsBookModel.paginate(wrapped, 0, layout.noteTextLinesPerPage()).totalPages();
        }
        if (this.currentTab == MainTab.QUESTS) {
            List<ActiveQuestEntry> questList = StatsBookModel.selectQuests(this.snapshot, this.selectedQuestSubTab);
            ActiveQuestEntry selectedQuest = currentSelectedQuest(questList);
            if (selectedQuest == null) {
                return 1;
            }
            BookListMetrics list = layout.questList();
            QuestDetailHeader header = questDetailHeader(list, layout.relationRows().portraitFrameSize(), selectedQuest);
            List<FormattedCharSequence> wrapped = wrapPlainText(
                    formatQuestDescription(selectedQuest.descriptionKey()),
                    Math.max(40, list.detailW() - 2));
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
                        this.collectionSearchQuery,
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
                        wrapNoteBody(selectedNote, Math.max(40, layout.noteList().detailW() - 2)),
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
                BookListMetrics list = layout.questList();
                QuestDetailHeader header = questDetailHeader(list, layout.relationRows().portraitFrameSize(), selectedQuest);
                PageSlice<FormattedCharSequence> descSlice = StatsBookModel.paginate(
                        wrapPlainText(
                                formatQuestDescription(selectedQuest.descriptionKey()),
                                Math.max(40, list.detailW() - 2)),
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
                    SilhouetteItemsRenderState.LOCKED_SILHOUETTE_COLOR,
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
                // 45-degree mitered join sampled directly from the selected tab texture so F3+T edits apply live.
                int by = this.getY();
                if (this.leftSide) {
                    int bridgeX = this.getX() + StatsBookLayout.TAB_SIZE;
                    graphics.blit(RenderPipelines.GUI_TEXTURED, TEX_TAB_LEFT_SELECTED, bridgeX, by + 1, 25.0F, 1.0F, 1, 1, 26, 26);
                    graphics.blit(RenderPipelines.GUI_TEXTURED, TEX_TAB_LEFT_SELECTED, bridgeX, by + 2, 24.0F, 2.0F, 2, 1, 26, 26);
                    graphics.blit(RenderPipelines.GUI_TEXTURED, TEX_TAB_LEFT_SELECTED, bridgeX, by + 3, 23.0F, 3.0F, 3, 1, 26, 26);
                    graphics.blit(RenderPipelines.GUI_TEXTURED, TEX_TAB_LEFT_SELECTED, bridgeX, by + 4, 21.0F, 4.0F, 5, 1, 26, 26);
                    graphics.blit(RenderPipelines.GUI_TEXTURED, TEX_TAB_LEFT_SELECTED, bridgeX, by + 5, 17.0F, 5.0F, 9, 16, 26, 26);
                    graphics.blit(RenderPipelines.GUI_TEXTURED, TEX_TAB_LEFT_SELECTED, bridgeX, by + 21, 21.0F, 21.0F, 5, 1, 26, 26);
                    graphics.blit(RenderPipelines.GUI_TEXTURED, TEX_TAB_LEFT_SELECTED, bridgeX, by + 22, 23.0F, 22.0F, 3, 1, 26, 26);
                    graphics.blit(RenderPipelines.GUI_TEXTURED, TEX_TAB_LEFT_SELECTED, bridgeX, by + 23, 24.0F, 23.0F, 2, 1, 26, 26);
                    graphics.blit(RenderPipelines.GUI_TEXTURED, TEX_TAB_LEFT_SELECTED, bridgeX, by + 24, 25.0F, 24.0F, 1, 1, 26, 26);
                } else {
                    int edgeX = this.getX();
                    graphics.blit(RenderPipelines.GUI_TEXTURED, TEX_TAB_RIGHT_SELECTED, edgeX - 1, by + 1, 0.0F, 1.0F, 1, 1, 26, 26);
                    graphics.blit(RenderPipelines.GUI_TEXTURED, TEX_TAB_RIGHT_SELECTED, edgeX - 2, by + 2, 0.0F, 2.0F, 2, 1, 26, 26);
                    graphics.blit(RenderPipelines.GUI_TEXTURED, TEX_TAB_RIGHT_SELECTED, edgeX - 3, by + 3, 0.0F, 3.0F, 3, 1, 26, 26);
                    graphics.blit(RenderPipelines.GUI_TEXTURED, TEX_TAB_RIGHT_SELECTED, edgeX - 5, by + 4, 0.0F, 4.0F, 5, 1, 26, 26);
                    graphics.blit(RenderPipelines.GUI_TEXTURED, TEX_TAB_RIGHT_SELECTED, edgeX - 9, by + 5, 0.0F, 5.0F, 9, 16, 26, 26);
                    graphics.blit(RenderPipelines.GUI_TEXTURED, TEX_TAB_RIGHT_SELECTED, edgeX - 5, by + 21, 0.0F, 21.0F, 5, 1, 26, 26);
                    graphics.blit(RenderPipelines.GUI_TEXTURED, TEX_TAB_RIGHT_SELECTED, edgeX - 3, by + 22, 0.0F, 22.0F, 3, 1, 26, 26);
                    graphics.blit(RenderPipelines.GUI_TEXTURED, TEX_TAB_RIGHT_SELECTED, edgeX - 2, by + 23, 0.0F, 23.0F, 2, 1, 26, 26);
                    graphics.blit(RenderPipelines.GUI_TEXTURED, TEX_TAB_RIGHT_SELECTED, edgeX - 1, by + 24, 0.0F, 24.0F, 1, 1, 26, 26);
                }
            } else if (this.isHovered()) {
                int hx = StatsBookLayout.tabHoverX(this.getX(), this.leftSide);
                int hy = StatsBookLayout.tabHoverY(this.getY());
                graphics.fill(hx, hy, hx + StatsBookLayout.tabHoverW(), hy + StatsBookLayout.tabHoverH(), TAB_HOVER_OVERLAY);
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
                graphics.fill(bx, by, bx + StatsBookLayout.TAB_UNREAD_SIZE, by + StatsBookLayout.TAB_UNREAD_SIZE, UNREAD_BADGE_BG);
                graphics.fill(bx + 1, by + 1, bx + StatsBookLayout.TAB_UNREAD_SIZE - 1, by + StatsBookLayout.TAB_UNREAD_SIZE - 1, UNREAD_BADGE_COLOR);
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
