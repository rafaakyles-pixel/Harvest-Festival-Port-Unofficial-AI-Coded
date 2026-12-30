package harvestfestival.knowledge.client;

import harvestfestival.animals.AnimalContent;
import harvestfestival.animals.AnimalSpecies;
import harvestfestival.animals.AnimalStats;
import harvestfestival.core.HfCore;
import harvestfestival.knowledge.MarkNoteReadPayload;
import harvestfestival.knowledge.NoteCategory;
import harvestfestival.knowledge.NoteIcon;
import harvestfestival.knowledge.StatsBookModel;
import harvestfestival.knowledge.StatsBookModel.CollectionSummary;
import harvestfestival.knowledge.StatsBookModel.MainTab;
import harvestfestival.knowledge.StatsBookModel.PageSlice;
import harvestfestival.knowledge.StatsBookModel.QuestSubTab;
import harvestfestival.knowledge.StatsBookModel.RelationsSubTab;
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
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jspecify.annotations.Nullable;

/** Two-page Book of Statistics screen displaying tag-extensible collections, NPC relations, and active quests. */
public class StatsBookScreen extends Screen {
    public static final Identifier LEFT_BOOK_TEXTURE =
            Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "textures/gui/book_cooking_left.png");
    public static final Identifier RIGHT_BOOK_TEXTURE =
            Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "textures/gui/book_cooking_right.png");
    public static final Identifier ICONS_TEXTURE =
            Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "textures/gui/icons.png");

    private static final Identifier HEART_CONTAINER_SPRITE =
            Identifier.withDefaultNamespace("hud/heart/container");
    private static final Identifier HEART_FULL_SPRITE =
            Identifier.withDefaultNamespace("hud/heart/full");

    private static final int PAGE_WIDTH = 154;
    private static final int BOOK_WIDTH = PAGE_WIDTH * 2;
    private static final int BOOK_HEIGHT = 202;
    private static final int TEXTURE_SIZE = 256;
    private static final int LEFT_PAGE_X = 20;
    private static final int LEFT_PAGE_CENTER = 81;
    private static final int RIGHT_PAGE_X = 164;
    private static final int RIGHT_PAGE_CENTER = 226;
    private static final int HEADER_Y = 14;
    private static final int CONTENT_Y = 26;
    private static final int FOOTER_Y = 173;
    private static final int INK_COLOR = 0xFF2B180A;
    private static final int MUTED_INK_COLOR = 0xFF4A311C;
    private static final int LINE_COLOR = 0xFF7A6343;
    private static final int SEARCH_TEXT_COLOR = 0xFF1F1108;
    private static final int SEARCH_HINT_COLOR = 0xFF5A4230;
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
    private int collectionPage;
    private int relationsPage;
    private int animalRelationsPage;
    private int notesGridPage;
    private int noteTextPage;
    private int questsPage;
    private String searchQuery = "";

    private int guiLeft;
    private int guiTop;
    private @Nullable EditBox searchBox;
    private @Nullable NavButton previousButton;
    private @Nullable NavButton nextButton;
    private @Nullable NavButton notePreviousButton;
    private @Nullable NavButton noteNextButton;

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
    protected void init() {
        clampState();
        this.guiLeft = (this.width - BOOK_WIDTH) / 2;
        this.guiTop = Math.max(10, (this.height - (BOOK_HEIGHT + 28)) / 2);

        this.addRenderableWidget(new LeftTabButton(
                this.guiLeft - 26,
                this.guiTop + 32,
                Component.translatable("harvestfestival.stats.tab.collections"),
                MainTab.COLLECTIONS,
                0,
                16,
                ItemStack.EMPTY,
                () -> false));
        this.addRenderableWidget(new LeftTabButton(
                this.guiLeft - 26,
                this.guiTop + 66,
                Component.translatable("harvestfestival.stats.tab.relations"),
                MainTab.RELATIONS,
                16,
                16,
                ItemStack.EMPTY,
                () -> false));
        this.addRenderableWidget(new LeftTabButton(
                this.guiLeft - 26,
                this.guiTop + 100,
                Component.translatable("harvestfestival.stats.tab.notes"),
                MainTab.NOTES,
                0,
                32,
                ItemStack.EMPTY,
                () -> StatsBookModel.unreadNoteCount(this.snapshot.notes()) > 0));
        this.addRenderableWidget(new LeftTabButton(
                this.guiLeft - 26,
                this.guiTop + 134,
                Component.translatable("harvestfestival.stats.tab.quests"),
                MainTab.QUESTS,
                -1,
                -1,
                new ItemStack(Items.FEATHER),
                () -> false));

        if (this.currentTab == MainTab.COLLECTIONS) {
            List<CollectionCategorySnapshot> categories = this.snapshot.categories();
            int maxTabs = Math.min(categories.size(), 4);
            for (int i = 0; i < maxTabs; i++) {
                CollectionCategorySnapshot category = categories.get(i);
                int idx = i;
                this.addRenderableWidget(new CategoryTabButton(
                        this.guiLeft + BOOK_WIDTH,
                        this.guiTop + 32 + (i * 34),
                        Component.translatable(category.titleKey()),
                        idx,
                        resolveItemStack(category.iconItem())));
            }
        } else if (this.currentTab == MainTab.NOTES) {
            List<NoteCategory> noteCategories = StatsBookModel.noteCategories();
            for (int i = 0; i < noteCategories.size(); i++) {
                NoteCategory category = noteCategories.get(i);
                this.addRenderableWidget(new NoteCategoryTabButton(
                        this.guiLeft + BOOK_WIDTH,
                        this.guiTop + 32 + (i * 34),
                        category));
            }
            List<NoteEntry> categoryNotes = StatsBookModel.filterNotesByCategory(
                    this.snapshot.notes(), this.selectedNoteCategory);
            PageSlice<NoteEntry> slice = StatsBookModel.paginate(
                    categoryNotes, this.notesGridPage, StatsBookModel.NOTES_GRID_PAGE_SIZE);
            this.notesGridPage = slice.page();
            List<NoteEntry> pageNotes = slice.items();
            for (int idx = 0; idx < pageNotes.size(); idx++) {
                NoteEntry entry = pageNotes.get(idx);
                int col = idx % 7;
                int row = idx / 7;
                int slotX = this.guiLeft + LEFT_PAGE_X + (col * 18);
                int slotY = this.guiTop + CONTENT_Y + (row * 18);
                this.addRenderableWidget(new NoteSlotButton(slotX, slotY, entry));
            }
        } else if (this.currentTab == MainTab.RELATIONS) {
            this.addRenderableWidget(new RelationsSubTabButton(
                    this.guiLeft + BOOK_WIDTH,
                    this.guiTop + 32,
                    RelationsSubTab.NPCS,
                    16,
                    16,
                    ItemStack.EMPTY));
            this.addRenderableWidget(new RelationsSubTabButton(
                    this.guiLeft + BOOK_WIDTH,
                    this.guiTop + 66,
                    RelationsSubTab.ANIMALS,
                    -1,
                    -1,
                    new ItemStack(AnimalContent.COW_SPAWNER.get())));
        } else if (this.currentTab == MainTab.QUESTS) {
            this.addRenderableWidget(new QuestSubTabButton(
                    this.guiLeft + BOOK_WIDTH,
                    this.guiTop + 32,
                    QuestSubTab.ACTIVE,
                    new ItemStack(Items.FEATHER)));
            this.addRenderableWidget(new QuestSubTabButton(
                    this.guiLeft + BOOK_WIDTH,
                    this.guiTop + 66,
                    QuestSubTab.COMPLETED,
                    new ItemStack(Items.BOOK)));
        }

        int nextBtnX = this.currentTab == MainTab.NOTES ? this.guiLeft + 128 : this.guiLeft + 273;
        this.previousButton = this.addRenderableWidget(new NavButton(
                this.guiLeft + 20,
                this.guiTop + 172,
                16,
                Component.translatable("harvestfestival.stats.previous"),
                () -> changePage(-1)));
        this.nextButton = this.addRenderableWidget(new NavButton(
                nextBtnX,
                this.guiTop + 172,
                0,
                Component.translatable("harvestfestival.stats.next"),
                () -> changePage(1)));

        this.notePreviousButton = this.addRenderableWidget(new NavButton(
                this.guiLeft + 173,
                this.guiTop + 172,
                16,
                Component.translatable("harvestfestival.stats.previous"),
                () -> changeNoteTextPage(-1)));
        this.noteNextButton = this.addRenderableWidget(new NavButton(
                this.guiLeft + 273,
                this.guiTop + 172,
                0,
                Component.translatable("harvestfestival.stats.next"),
                () -> changeNoteTextPage(1)));

        this.searchBox = new EditBox(
                this.font,
                this.guiLeft + 194,
                this.guiTop + 209,
                64,
                10,
                this.searchBox,
                Component.translatable("harvestfestival.stats.search.hint"));
        this.searchBox.setMaxLength(20);
        this.searchBox.setBordered(false);
        this.searchBox.setTextColor(SEARCH_TEXT_COLOR);
        this.searchBox.setTextShadow(false);
        this.searchBox.setHint(Component.translatable("harvestfestival.stats.search.hint").withColor(SEARCH_HINT_COLOR));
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

        updatePaginationButtons();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        graphics.blit(
                RenderPipelines.GUI_TEXTURED,
                RIGHT_BOOK_TEXTURE,
                this.guiLeft + PAGE_WIDTH,
                this.guiTop,
                0.0F,
                0.0F,
                PAGE_WIDTH,
                BOOK_HEIGHT,
                TEXTURE_SIZE,
                TEXTURE_SIZE);
        graphics.blit(
                RenderPipelines.GUI_TEXTURED,
                LEFT_BOOK_TEXTURE,
                this.guiLeft,
                this.guiTop,
                102.0F,
                0.0F,
                PAGE_WIDTH,
                BOOK_HEIGHT,
                TEXTURE_SIZE,
                TEXTURE_SIZE);

        if (this.currentTab == MainTab.COLLECTIONS) {
            graphics.blit(
                    RenderPipelines.GUI_TEXTURED,
                    LEFT_BOOK_TEXTURE,
                    this.guiLeft + 186,
                    this.guiTop + 201,
                    0.0F,
                    169.0F,
                    80,
                    24,
                    TEXTURE_SIZE,
                    TEXTURE_SIZE);
        }

        super.extractRenderState(graphics, mouseX, mouseY, partialTick);

        switch (this.currentTab) {
            case COLLECTIONS -> renderCollections(graphics, mouseX, mouseY);
            case RELATIONS -> renderRelations(graphics, mouseX, mouseY);
            case NOTES -> renderNotes(graphics, mouseX, mouseY);
            case QUESTS -> renderQuests(graphics, mouseX, mouseY);
        }
    }

    private void renderCollections(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        CollectionCategorySnapshot category = currentCategory();
        if (category == null) {
            graphics.centeredText(
                    this.font,
                    Component.translatable("harvestfestival.stats.collection.empty"),
                    this.guiLeft + PAGE_WIDTH / 2,
                    this.guiTop + 32,
                    INK_COLOR);
            return;
        }

        Component title = Component.literal(
                clipStyledToWidth(Component.translatable(category.titleKey()).getString(), 110, false))
                .withStyle(ChatFormatting.UNDERLINE);
        drawCenteredNoShadow(graphics, title, this.guiLeft + LEFT_PAGE_CENTER, this.guiTop + HEADER_Y, INK_COLOR);

        CollectionSummary summary = StatsBookModel.collectionSummary(category);
        Component countLabel = Component.literal(summary.obtainedCount() + " / " + summary.totalCount());
        drawCenteredNoShadow(graphics, countLabel, this.guiLeft + RIGHT_PAGE_CENTER, this.guiTop + HEADER_Y, MUTED_INK_COLOR);

        List<CollectionItemEntry> filtered = StatsBookModel.filterCollection(
                category.items(),
                this.searchQuery,
                StatsBookScreen::itemDisplayName);
        PageSlice<CollectionItemEntry> slice = StatsBookModel.paginate(
                filtered,
                this.collectionPage,
                StatsBookModel.COLLECTION_PAGE_SIZE);
        this.collectionPage = slice.page();

        if (slice.items().isEmpty()) {
            drawCenteredNoShadow(
                    graphics,
                    Component.translatable("harvestfestival.stats.collection.empty"),
                    this.guiLeft + LEFT_PAGE_CENTER,
                    this.guiTop + 44,
                    MUTED_INK_COLOR);
        } else {
            List<CollectionItemEntry> pageItems = slice.items();
            for (int idx = 0; idx < pageItems.size(); idx++) {
                CollectionItemEntry entry = pageItems.get(idx);
                int side = idx / 56;
                int within = idx % 56;
                int col = within % 7;
                int row = within / 7;
                int slotX = this.guiLeft + LEFT_PAGE_X + (side * 144) + (col * 18);
                int slotY = this.guiTop + CONTENT_Y + (row * 18);
                ItemStack stack = resolveItemStack(entry.itemId());
                graphics.item(stack, slotX, slotY);
            }

            graphics.nextStratum();

            for (int idx = 0; idx < pageItems.size(); idx++) {
                CollectionItemEntry entry = pageItems.get(idx);
                int side = idx / 56;
                int within = idx % 56;
                int col = within % 7;
                int row = within / 7;
                int slotX = this.guiLeft + LEFT_PAGE_X + (side * 144) + (col * 18);
                int slotY = this.guiTop + CONTENT_Y + (row * 18);
                if (!entry.obtained()) {
                    graphics.fill(slotX, slotY, slotX + 16, slotY + 16, 0xA83A2F28);
                }
                if (isHovered(mouseX, mouseY, slotX, slotY, 16, 16)) {
                    graphics.outline(slotX - 1, slotY - 1, 18, 18, 0xCCFFFFFF);
                    graphics.setComponentTooltipForNextFrame(
                            this.font,
                            buildCollectionTooltip(entry),
                            mouseX,
                            mouseY);
                }
            }
        }

        renderPageFooter(graphics, slice.page(), slice.totalPages());
    }

    private void renderRelations(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        if (this.selectedRelationsSubTab == RelationsSubTab.ANIMALS) {
            renderAnimalRelations(graphics, mouseX, mouseY);
            return;
        }
        Component header = Component.translatable("harvestfestival.stats.tab.relations").withStyle(ChatFormatting.UNDERLINE);
        drawCenteredNoShadow(graphics, header, this.guiLeft + LEFT_PAGE_CENTER, this.guiTop + HEADER_Y, INK_COLOR);
        long metCount = this.snapshot.relations().stream().filter(NpcRelationEntry::met).count();
        Component countLabel = Component.literal(metCount + " / " + this.snapshot.relations().size());
        drawCenteredNoShadow(graphics, countLabel, this.guiLeft + RIGHT_PAGE_CENTER, this.guiTop + HEADER_Y, MUTED_INK_COLOR);

        PageSlice<NpcRelationEntry> slice = StatsBookModel.paginate(
                this.snapshot.relations(),
                this.relationsPage,
                StatsBookModel.RELATIONS_PAGE_SIZE);
        this.relationsPage = slice.page();

        if (slice.items().isEmpty()) {
            drawCenteredNoShadow(
                    graphics,
                    Component.translatable("harvestfestival.stats.relations.empty"),
                    this.guiLeft + LEFT_PAGE_CENTER,
                    this.guiTop + 44,
                    MUTED_INK_COLOR);
        } else {
            List<NpcRelationEntry> rows = slice.items();
            for (int idx = 0; idx < rows.size(); idx++) {
                NpcRelationEntry entry = rows.get(idx);
                int col = idx / 7;
                int row = idx % 7;
                int rowX = this.guiLeft + LEFT_PAGE_X + (col * 144);
                int rowY = this.guiTop + CONTENT_Y + (row * 21);

                // NPC portrait badge on left of row
                int badgeBg = entry.met() ? 0xFFE6D4B8 : 0xFF9C8E7A;
                graphics.fill(rowX, rowY, rowX + 14, rowY + 14, badgeBg);
                graphics.outline(rowX, rowY, 14, 14, LINE_COLOR);
                String initial = entry.met()
                        ? firstLetter(Component.translatable(entry.nameKey()).getString())
                        : "?";
                drawCenteredNoShadow(
                        graphics,
                        Component.literal(initial),
                        rowX + 7,
                        rowY + 3,
                        entry.met() ? INK_COLOR : 0xFF33281E);

                Component name = entry.met()
                        ? Component.translatable(entry.nameKey())
                        : Component.translatable("harvestfestival.stats.relations.unknown");
                String clippedName = clipToWidth(name.getString(), 72);
                graphics.text(this.font, clippedName, rowX + 17, rowY - 1, INK_COLOR, false);

                // Status badges (Talked, Gifted, Married)
                drawStatusBadge(graphics, rowX + 93, rowY - 1, "T", entry.talked(), 0xFF388E3C);
                drawStatusBadge(graphics, rowX + 103, rowY - 1, "G", entry.gifted(), 0xFFD98200);
                if (entry.married()) {
                    drawStatusBadge(graphics, rowX + 113, rowY - 1, "♥", true, 0xFFD81B60);
                }

                // 10 Hearts
                for (int h = 0; h < RelationshipData.MAX_HEARTS; h++) {
                    int hx = rowX + 17 + (h * 10);
                    int hy = rowY + 8;
                    graphics.blitSprite(RenderPipelines.GUI_TEXTURED, HEART_CONTAINER_SPRITE, hx, hy, 9, 9);
                    if (h < entry.hearts()) {
                        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, HEART_FULL_SPRITE, hx, hy, 9, 9);
                    }
                }

                graphics.fill(rowX + 2, rowY + 18, rowX + 120, rowY + 19, LINE_COLOR);

                if (isHovered(mouseX, mouseY, rowX, rowY - 1, 122, 19)) {
                    graphics.setComponentTooltipForNextFrame(
                            this.font,
                            buildRelationTooltip(entry),
                            mouseX,
                            mouseY);
                }
            }
        }

        renderPageFooter(graphics, slice.page(), slice.totalPages());
    }

    private void renderAnimalRelations(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        Component header = Component.translatable("harvestfestival.stats.relations.tab.animals")
                .withStyle(ChatFormatting.UNDERLINE);
        drawCenteredNoShadow(graphics, header, this.guiLeft + LEFT_PAGE_CENTER, this.guiTop + HEADER_Y, INK_COLOR);
        drawCenteredNoShadow(
                graphics,
                Component.literal(Integer.toString(this.snapshot.animals().size())),
                this.guiLeft + RIGHT_PAGE_CENTER,
                this.guiTop + HEADER_Y,
                MUTED_INK_COLOR);

        PageSlice<AnimalRelationEntry> slice = StatsBookModel.paginate(
                this.snapshot.animals(),
                this.animalRelationsPage,
                StatsBookModel.RELATIONS_PAGE_SIZE);
        this.animalRelationsPage = slice.page();

        if (slice.items().isEmpty()) {
            List<FormattedCharSequence> emptyLines = this.font.split(
                    Component.translatable("harvestfestival.stats.relations.animals.empty")
                            .withStyle(ChatFormatting.BOLD),
                    112);
            int y = this.guiTop + 44;
            for (FormattedCharSequence line : emptyLines) {
                drawCenteredNoShadow(graphics, line, this.guiLeft + LEFT_PAGE_CENTER, y, INK_COLOR);
                y += 10;
            }
            List<FormattedCharSequence> hintLines = this.font.split(
                    Component.translatable("harvestfestival.stats.relations.animals.empty_hint"),
                    112);
            y += 4;
            for (FormattedCharSequence line : hintLines) {
                drawCenteredNoShadow(graphics, line, this.guiLeft + LEFT_PAGE_CENTER, y, MUTED_INK_COLOR);
                y += 10;
            }
        } else {
            List<AnimalRelationEntry> rows = slice.items();
            for (int idx = 0; idx < rows.size(); idx++) {
                AnimalRelationEntry entry = rows.get(idx);
                int col = idx / 7;
                int row = idx % 7;
                int rowX = this.guiLeft + LEFT_PAGE_X + (col * 144);
                int rowY = this.guiTop + CONTENT_Y + (row * 21);
                graphics.item(animalIconStack(entry.species()), rowX, rowY + 1);
            }

            graphics.nextStratum();

            for (int idx = 0; idx < rows.size(); idx++) {
                AnimalRelationEntry entry = rows.get(idx);
                int col = idx / 7;
                int row = idx % 7;
                int rowX = this.guiLeft + LEFT_PAGE_X + (col * 144);
                int rowY = this.guiTop + CONTENT_Y + (row * 21);

                String displayName = StatsBookModel.animalDisplayName(
                        entry, key -> Component.translatable(key).getString());
                String clippedName = clipToWidth(displayName, 44);
                graphics.text(this.font, clippedName, rowX + 18, rowY - 1, INK_COLOR, false);

                // Compact daily status badges right-to-left: F (fed), ♥ (loved), T (treat), C (cleaned), ! (sick), ★ (pregnant)
                int badgeX = rowX + 113;
                drawStatusBadge(graphics, badgeX, rowY - 1, "F", entry.hasEaten(), 0xFF388E3C);
                badgeX -= 10;
                drawStatusBadge(graphics, badgeX, rowY - 1, "♥", entry.beenLoved(), 0xFFD81B60);
                badgeX -= 10;
                drawStatusBadge(graphics, badgeX, rowY - 1, "T", entry.treated(), 0xFFD98200);
                badgeX -= 10;
                if (entry.needsCleaning()) {
                    drawStatusBadge(graphics, badgeX, rowY - 1, "C", entry.isClean(), 0xFF1976D2);
                    badgeX -= 10;
                }
                if (entry.isSick()) {
                    drawStatusBadge(graphics, badgeX, rowY - 1, "!", true, 0xFFC62828);
                    badgeX -= 10;
                }
                if (entry.pregnant()) {
                    drawStatusBadge(graphics, badgeX, rowY - 1, "★", true, 0xFF7B1FA2);
                }

                // 10 Hearts
                for (int h = 0; h < StatsBookModel.ANIMAL_MAX_HEARTS; h++) {
                    int hx = rowX + 18 + (h * 10);
                    int hy = rowY + 8;
                    graphics.blitSprite(RenderPipelines.GUI_TEXTURED, HEART_CONTAINER_SPRITE, hx, hy, 9, 9);
                    if (h < entry.hearts()) {
                        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, HEART_FULL_SPRITE, hx, hy, 9, 9);
                    }
                }

                graphics.fill(rowX + 2, rowY + 18, rowX + 120, rowY + 19, LINE_COLOR);

                if (isHovered(mouseX, mouseY, rowX, rowY - 1, 122, 19)) {
                    graphics.setComponentTooltipForNextFrame(
                            this.font,
                            buildAnimalTooltip(entry),
                            mouseX,
                            mouseY);
                }
            }
        }

        renderPageFooter(graphics, slice.page(), slice.totalPages());
    }

    private static ItemStack animalIconStack(AnimalSpecies species) {
        return switch (species) {
            case COW -> new ItemStack(AnimalContent.COW_SPAWNER.get());
            case SHEEP -> new ItemStack(AnimalContent.SHEEP_SPAWNER.get());
            case CHICKEN -> new ItemStack(AnimalContent.CHICKEN_SPAWNER.get());
        };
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

    private void renderNotes(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        Component categoryHeader = Component.literal(
                clipStyledToWidth(Component.translatable(this.selectedNoteCategory.titleKey()).getString(), 110, false))
                .withStyle(ChatFormatting.UNDERLINE);
        drawCenteredNoShadow(graphics, categoryHeader, this.guiLeft + LEFT_PAGE_CENTER, this.guiTop + HEADER_Y, INK_COLOR);

        List<NoteEntry> filtered = StatsBookModel.filterNotesByCategory(
                this.snapshot.notes(), this.selectedNoteCategory);
        PageSlice<NoteEntry> gridSlice = StatsBookModel.paginate(
                filtered, this.notesGridPage, StatsBookModel.NOTES_GRID_PAGE_SIZE);
        this.notesGridPage = gridSlice.page();

        if (gridSlice.items().isEmpty()) {
            drawCenteredNoShadow(
                    graphics,
                    Component.translatable("harvestfestival.stats.notes.empty"),
                    this.guiLeft + LEFT_PAGE_CENTER,
                    this.guiTop + 44,
                    MUTED_INK_COLOR);
        } else {
            List<NoteEntry> pageNotes = gridSlice.items();
            for (int idx = 0; idx < pageNotes.size(); idx++) {
                NoteEntry entry = pageNotes.get(idx);
                int col = idx % 7;
                int row = idx / 7;
                int slotX = this.guiLeft + LEFT_PAGE_X + (col * 18);
                int slotY = this.guiTop + CONTENT_Y + (row * 18);
                boolean selected = entry.learned() && entry.id().equals(this.selectedNoteId);
                boolean hovered = isHovered(mouseX, mouseY, slotX, slotY, 16, 16);
                int slotBg = selected
                        ? 0x889C8C63
                        : (hovered && entry.learned()) ? 0x66C4B9A2 : 0x55B0A483;
                graphics.fill(slotX, slotY, slotX + 16, slotY + 16, slotBg);
                drawNoteIcon(graphics, entry, slotX, slotY);
            }

            graphics.nextStratum();

            for (int idx = 0; idx < pageNotes.size(); idx++) {
                NoteEntry entry = pageNotes.get(idx);
                int col = idx % 7;
                int row = idx / 7;
                int slotX = this.guiLeft + LEFT_PAGE_X + (col * 18);
                int slotY = this.guiTop + CONTENT_Y + (row * 18);
                if (!entry.learned() && entry.icon().kind() == NoteIcon.Kind.ITEM) {
                    graphics.fill(slotX, slotY, slotX + 16, slotY + 16, 0xA83A2F28);
                }
                if (entry.isUnread()) {
                    graphics.outline(slotX, slotY, 16, 16, UNREAD_BADGE_COLOR);
                    graphics.fill(slotX + 9, slotY, slotX + 16, slotY + 9, UNREAD_BADGE_BG);
                    graphics.text(this.font, "!", slotX + 11, slotY + 1, UNREAD_BADGE_COLOR, false);
                }
                if (isHovered(mouseX, mouseY, slotX, slotY, 16, 16)) {
                    graphics.outline(slotX - 1, slotY - 1, 18, 18, 0xCCFFFFFF);
                    graphics.setComponentTooltipForNextFrame(
                            this.font,
                            buildNoteTooltip(entry),
                            mouseX,
                            mouseY);
                }
            }
        }

        if (gridSlice.totalPages() > 1) {
            Component gridPageLabel = Component.translatable(
                    "harvestfestival.stats.page", gridSlice.page() + 1, gridSlice.totalPages());
            drawCenteredNoShadow(graphics, gridPageLabel, this.guiLeft + LEFT_PAGE_CENTER, this.guiTop + FOOTER_Y, MUTED_INK_COLOR);
        }

        NoteEntry selectedNote = currentSelectedNote();
        if (selectedNote == null) {
            List<FormattedCharSequence> promptLines = this.font.split(
                    Component.translatable("harvestfestival.stats.notes.select_prompt"), 116);
            int startY = this.guiTop + 68;
            for (int i = 0; i < promptLines.size(); i++) {
                drawCenteredNoShadow(
                        graphics,
                        promptLines.get(i),
                        this.guiLeft + RIGHT_PAGE_CENTER,
                        startY + (i * 10),
                        MUTED_INK_COLOR);
            }
            return;
        }

        Component noteTitle = Component.literal(
                clipStyledToWidth(Component.translatable(selectedNote.titleKey()).getString(), 112, true))
                .withStyle(ChatFormatting.BOLD);
        int titleColor = selectedNote.secret() ? SECRET_INK_COLOR : INK_COLOR;
        drawCenteredNoShadow(graphics, noteTitle, this.guiLeft + RIGHT_PAGE_CENTER, this.guiTop + HEADER_Y, titleColor);
        graphics.fill(this.guiLeft + RIGHT_PAGE_X, this.guiTop + 24, this.guiLeft + RIGHT_PAGE_X + 120, this.guiTop + 25, LINE_COLOR);

        List<FormattedCharSequence> wrappedBody = wrapNoteBody(selectedNote);
        PageSlice<FormattedCharSequence> bodySlice = StatsBookModel.paginateNoteLines(
                wrappedBody, this.noteTextPage);
        this.noteTextPage = bodySlice.page();
        List<FormattedCharSequence> visibleLines = bodySlice.items();
        for (int lineIdx = 0; lineIdx < visibleLines.size(); lineIdx++) {
            graphics.text(
                    this.font,
                    visibleLines.get(lineIdx),
                    this.guiLeft + RIGHT_PAGE_X + 1,
                    this.guiTop + 28 + (lineIdx * 9),
                    INK_COLOR,
                    false);
        }
        if (this.noteTextPage == 0) {
            NoteVisualRenderer.render(
                    graphics,
                    this.font,
                    selectedNote.id(),
                    this.guiLeft + RIGHT_PAGE_X,
                    this.guiLeft + RIGHT_PAGE_CENTER,
                    this.guiTop + 28 + (visibleLines.size() * 9),
                    this.guiTop,
                    mouseX,
                    mouseY);
        }
        renderPageFooter(graphics, bodySlice.page(), bodySlice.totalPages());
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
                        TEXTURE_SIZE,
                        TEXTURE_SIZE);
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
                        TEXTURE_SIZE,
                        TEXTURE_SIZE);
            }
            case ITEM -> graphics.item(resolveItemStack(icon.itemId()), x, y);
        }
    }

    private List<FormattedCharSequence> wrapNoteBody(NoteEntry entry) {
        String raw = Component.translatable(entry.textKey()).getString();
        String[] paragraphs = raw.split("\n", -1);
        List<FormattedCharSequence> lines = new ArrayList<>();
        for (String paragraph : paragraphs) {
            if (paragraph.isEmpty()) {
                lines.add(FormattedCharSequence.EMPTY);
            } else {
                lines.addAll(this.font.split(Component.literal(paragraph), 118));
            }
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

    private void renderQuests(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        String headerKey = this.selectedQuestSubTab == QuestSubTab.COMPLETED
                ? "harvestfestival.stats.quests.tab.completed"
                : "harvestfestival.stats.quests.tab.active";
        Component header = Component.literal(
                clipStyledToWidth(Component.translatable(headerKey).getString(), 110, false))
                .withStyle(ChatFormatting.UNDERLINE);
        drawCenteredNoShadow(graphics, header, this.guiLeft + LEFT_PAGE_CENTER, this.guiTop + HEADER_Y, INK_COLOR);

        List<ActiveQuestEntry> questList = StatsBookModel.selectQuests(this.snapshot, this.selectedQuestSubTab);
        drawCenteredNoShadow(
                graphics,
                Component.literal(Integer.toString(questList.size())),
                this.guiLeft + RIGHT_PAGE_CENTER,
                this.guiTop + HEADER_Y,
                MUTED_INK_COLOR);

        PageSlice<ActiveQuestEntry> slice = StatsBookModel.paginate(
                questList,
                this.questsPage,
                StatsBookModel.QUESTS_PAGE_SIZE);
        this.questsPage = slice.page();

        if (slice.items().isEmpty()) {
            String emptyKey = this.selectedQuestSubTab == QuestSubTab.COMPLETED
                    ? "harvestfestival.stats.quests.completed_empty"
                    : "harvestfestival.stats.quests.empty";
            List<FormattedCharSequence> emptyLines = this.font.split(
                    Component.translatable(emptyKey).withStyle(ChatFormatting.BOLD), 112);
            for (int i = 0; i < emptyLines.size(); i++) {
                drawCenteredNoShadow(
                        graphics,
                        emptyLines.get(i),
                        this.guiLeft + LEFT_PAGE_CENTER,
                        this.guiTop + 44 + (i * 10),
                        INK_COLOR);
            }
        } else {
            List<ActiveQuestEntry> entries = slice.items();
            for (int idx = 0; idx < entries.size(); idx++) {
                ActiveQuestEntry entry = entries.get(idx);
                int col = idx / 6;
                int row = idx % 6;
                int rowX = this.guiLeft + LEFT_PAGE_X + (col * 144);
                int rowY = this.guiTop + CONTENT_Y + (row * 24);

                graphics.item(resolveItemStack(entry.iconItem()), rowX, rowY + 3);

                String titleText = Component.translatable(entry.titleKey()).getString();
                String clippedTitle = clipStyledToWidth(titleText, 101, true);
                graphics.text(
                        this.font,
                        Component.literal(clippedTitle).withStyle(ChatFormatting.BOLD),
                        rowX + 19,
                        rowY + 1,
                        INK_COLOR,
                        false);

                String descText = formatQuestDescription(entry.descriptionKey());
                String clippedDesc = clipToWidth(descText, 101);
                graphics.text(
                        this.font,
                        clippedDesc,
                        rowX + 19,
                        rowY + 11,
                        MUTED_INK_COLOR,
                        false);

                graphics.fill(rowX + 2, rowY + 21, rowX + 120, rowY + 22, LINE_COLOR);

                if (isHovered(mouseX, mouseY, rowX, rowY, 122, 23)) {
                    graphics.setComponentTooltipForNextFrame(
                            this.font,
                            buildQuestTooltip(entry),
                            mouseX,
                            mouseY);
                }
            }
        }

        renderPageFooter(graphics, slice.page(), slice.totalPages());
    }

    private void renderPageFooter(GuiGraphicsExtractor graphics, int page, int totalPages) {
        if (totalPages > 1) {
            Component label = Component.translatable("harvestfestival.stats.page", page + 1, totalPages);
            drawCenteredNoShadow(graphics, label, this.guiLeft + RIGHT_PAGE_CENTER, this.guiTop + FOOTER_Y, MUTED_INK_COLOR);
        }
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
        int textColor = active ? 0xFFFFFFFF : 0xAA2B180A;
        graphics.fill(x, y, x + 9, y + 9, bg);
        graphics.text(this.font, symbol, x + 2, y + 1, textColor, false);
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
            return String.format(java.util.Locale.ROOT, template, args);
        } catch (java.util.IllegalFormatException ex) {
            return template;
        }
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
        switch (this.currentTab) {
            case COLLECTIONS -> {
                this.collectionPage = Math.max(0, this.collectionPage + delta);
                updatePaginationButtons();
            }
            case RELATIONS -> {
                if (this.selectedRelationsSubTab == RelationsSubTab.ANIMALS) {
                    this.animalRelationsPage = Math.max(0, this.animalRelationsPage + delta);
                } else {
                    this.relationsPage = Math.max(0, this.relationsPage + delta);
                }
                updatePaginationButtons();
            }
            case NOTES -> {
                this.notesGridPage = Math.max(0, this.notesGridPage + delta);
                this.rebuildWidgets();
            }
            case QUESTS -> {
                this.questsPage = Math.max(0, this.questsPage + delta);
                updatePaginationButtons();
            }
        }
    }

    private void changeNoteTextPage(int delta) {
        this.noteTextPage = Math.max(0, this.noteTextPage + delta);
        updatePaginationButtons();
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
    }

    private void updatePaginationButtons() {
        if (this.previousButton == null || this.nextButton == null) {
            return;
        }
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
                        StatsBookModel.COLLECTION_PAGE_SIZE);
                this.collectionPage = paged.page();
                yield paged;
            }
            case RELATIONS -> {
                if (this.selectedRelationsSubTab == RelationsSubTab.ANIMALS) {
                    PageSlice<AnimalRelationEntry> paged = StatsBookModel.paginate(
                            this.snapshot.animals(),
                            this.animalRelationsPage,
                            StatsBookModel.RELATIONS_PAGE_SIZE);
                    this.animalRelationsPage = paged.page();
                    yield paged;
                }
                PageSlice<NpcRelationEntry> paged = StatsBookModel.paginate(
                        this.snapshot.relations(),
                        this.relationsPage,
                        StatsBookModel.RELATIONS_PAGE_SIZE);
                this.relationsPage = paged.page();
                yield paged;
            }
            case NOTES -> {
                List<NoteEntry> filtered = StatsBookModel.filterNotesByCategory(
                        this.snapshot.notes(), this.selectedNoteCategory);
                PageSlice<NoteEntry> paged = StatsBookModel.paginate(
                        filtered,
                        this.notesGridPage,
                        StatsBookModel.NOTES_GRID_PAGE_SIZE);
                this.notesGridPage = paged.page();
                yield paged;
            }
            case QUESTS -> {
                PageSlice<ActiveQuestEntry> paged = StatsBookModel.paginate(
                        StatsBookModel.selectQuests(this.snapshot, this.selectedQuestSubTab),
                        this.questsPage,
                        StatsBookModel.QUESTS_PAGE_SIZE);
                this.questsPage = paged.page();
                yield paged;
            }
        };
        this.previousButton.visible = slice.hasPrevious();
        this.previousButton.active = slice.hasPrevious();
        this.nextButton.visible = slice.hasNext();
        this.nextButton.active = slice.hasNext();

        if (this.notePreviousButton != null && this.noteNextButton != null) {
            NoteEntry selectedNote = this.currentTab == MainTab.NOTES ? currentSelectedNote() : null;
            if (selectedNote == null) {
                this.notePreviousButton.visible = false;
                this.notePreviousButton.active = false;
                this.noteNextButton.visible = false;
                this.noteNextButton.active = false;
            } else {
                PageSlice<FormattedCharSequence> textSlice = StatsBookModel.paginateNoteLines(
                        wrapNoteBody(selectedNote), this.noteTextPage);
                this.noteTextPage = textSlice.page();
                this.notePreviousButton.visible = textSlice.hasPrevious();
                this.notePreviousButton.active = textSlice.hasPrevious();
                this.noteNextButton.visible = textSlice.hasNext();
                this.noteNextButton.active = textSlice.hasNext();
            }
        }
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

    private static String firstLetter(String value) {
        if (value == null || value.isBlank()) {
            return "?";
        }
        return value.trim().substring(0, 1).toUpperCase(Locale.ROOT);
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

    private final class LeftTabButton extends AbstractButton {
        private final Component tooltip;
        private final MainTab tab;
        private final int iconU;
        private final int iconV;
        private final ItemStack iconStack;
        private final java.util.function.BooleanSupplier unreadSupplier;

        LeftTabButton(
                int x,
                int y,
                Component tooltip,
                MainTab tab,
                int iconU,
                int iconV,
                ItemStack iconStack,
                java.util.function.BooleanSupplier unreadSupplier) {
            super(x, y, 26, 32, tooltip);
            this.tooltip = tooltip;
            this.tab = tab;
            this.iconU = iconU;
            this.iconV = iconV;
            this.iconStack = iconStack;
            this.unreadSupplier = unreadSupplier;
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            boolean selected = StatsBookScreen.this.currentTab == this.tab;
            int state = (selected || this.isHoveredOrFocused()) ? 2 : 1;
            graphics.blit(
                    RenderPipelines.GUI_TEXTURED,
                    LEFT_BOOK_TEXTURE,
                    this.getX(),
                    this.getY(),
                    26.0F,
                    state * 32.0F,
                    this.getWidth(),
                    this.getHeight(),
                    TEXTURE_SIZE,
                    TEXTURE_SIZE);
            if (!this.iconStack.isEmpty()) {
                graphics.item(this.iconStack, this.getX() + 10, this.getY() + 8);
            } else if (this.iconU >= 0 && this.iconV >= 0) {
                graphics.blit(
                        RenderPipelines.GUI_TEXTURED,
                        ICONS_TEXTURE,
                        this.getX() + 10,
                        this.getY() + 8,
                        this.iconU,
                        this.iconV,
                        16,
                        16,
                        TEXTURE_SIZE,
                        TEXTURE_SIZE);
            }
            if (this.unreadSupplier.getAsBoolean()) {
                graphics.fill(this.getX() + 20, this.getY() + 5, this.getX() + 25, this.getY() + 10, UNREAD_BADGE_COLOR);
            }
            if (this.isHovered()) {
                graphics.setTooltipForNextFrame(StatsBookScreen.this.font, this.tooltip, mouseX, mouseY);
            }
        }

        @Override
        public void onPress(InputWithModifiers input) {
            if (StatsBookScreen.this.currentTab != this.tab) {
                StatsBookScreen.this.currentTab = this.tab;
                StatsBookScreen.this.rebuildWidgets();
            }
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            this.defaultButtonNarrationText(output);
        }
    }

    private final class NoteCategoryTabButton extends AbstractButton {
        private final NoteCategory category;

        NoteCategoryTabButton(int x, int y, NoteCategory category) {
            super(x, y, 26, 32, Component.translatable(category.titleKey()));
            this.category = category;
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            boolean selected = StatsBookScreen.this.selectedNoteCategory == this.category;
            int state = (selected || this.isHoveredOrFocused()) ? 2 : 1;
            graphics.blit(
                    RenderPipelines.GUI_TEXTURED,
                    LEFT_BOOK_TEXTURE,
                    this.getX(),
                    this.getY(),
                    0.0F,
                    state * 32.0F,
                    this.getWidth(),
                    this.getHeight(),
                    TEXTURE_SIZE,
                    TEXTURE_SIZE);
            graphics.blit(
                    RenderPipelines.GUI_TEXTURED,
                    ICONS_TEXTURE,
                    this.getX(),
                    this.getY() + 8,
                    this.category.iconU(),
                    this.category.iconV(),
                    16,
                    16,
                    TEXTURE_SIZE,
                    TEXTURE_SIZE);
            int unread = StatsBookModel.unreadNoteCount(StatsBookScreen.this.snapshot.notes(), this.category);
            if (unread > 0) {
                graphics.fill(this.getX() + 14, this.getY() + 5, this.getX() + 19, this.getY() + 10, UNREAD_BADGE_COLOR);
            }
            if (this.isHovered()) {
                List<Component> lines = new ArrayList<>();
                lines.add(Component.translatable(this.category.titleKey()));
                if (unread > 0) {
                    lines.add(Component.translatable("harvestfestival.stats.notes.unread_count", unread)
                            .withStyle(ChatFormatting.YELLOW));
                }
                graphics.setComponentTooltipForNextFrame(StatsBookScreen.this.font, lines, mouseX, mouseY);
            }
        }

        @Override
        public void onPress(InputWithModifiers input) {
            if (StatsBookScreen.this.selectedNoteCategory != this.category) {
                StatsBookScreen.this.selectedNoteCategory = this.category;
                StatsBookScreen.this.notesGridPage = 0;
                StatsBookScreen.this.rebuildWidgets();
            }
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            this.defaultButtonNarrationText(output);
        }
    }

    private final class NoteSlotButton extends AbstractButton {
        private final NoteEntry entry;

        NoteSlotButton(int x, int y, NoteEntry entry) {
            super(x, y, 16, 16, entry.learned()
                    ? Component.translatable(entry.titleKey())
                    : Component.translatable("harvestfestival.stats.notes.locked"));
            this.entry = entry;
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            // Rendered in batched strata inside renderNotes so item layers and unread badges stay ordered.
        }

        @Override
        public void playDownSound(SoundManager soundManager) {
            if (this.entry.learned()) {
                super.playDownSound(soundManager);
            }
        }

        @Override
        public void onPress(InputWithModifiers input) {
            if (!this.entry.learned()) {
                return;
            }
            StatsBookScreen.this.selectedNoteId = this.entry.id();
            StatsBookScreen.this.noteTextPage = 0;
            if (this.entry.isUnread()) {
                StatsBookScreen.this.snapshot = StatsBookScreen.this.snapshot.withNoteMarkedRead(this.entry.id());
                ClientPacketDistributor.sendToServer(new MarkNoteReadPayload(this.entry.id()));
            }
            StatsBookScreen.this.updatePaginationButtons();
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            this.defaultButtonNarrationText(output);
        }
    }

    private final class RelationsSubTabButton extends AbstractButton {
        private final RelationsSubTab subTab;
        private final int iconU;
        private final int iconV;
        private final ItemStack iconStack;

        RelationsSubTabButton(int x, int y, RelationsSubTab subTab, int iconU, int iconV, ItemStack iconStack) {
            super(x, y, 26, 32, Component.translatable(subTab == RelationsSubTab.ANIMALS
                    ? "harvestfestival.stats.relations.tab.animals"
                    : "harvestfestival.stats.relations.tab.npcs"));
            this.subTab = subTab;
            this.iconU = iconU;
            this.iconV = iconV;
            this.iconStack = iconStack;
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            boolean selected = StatsBookScreen.this.selectedRelationsSubTab == this.subTab;
            int state = (selected || this.isHoveredOrFocused()) ? 2 : 1;
            graphics.blit(
                    RenderPipelines.GUI_TEXTURED,
                    LEFT_BOOK_TEXTURE,
                    this.getX(),
                    this.getY(),
                    0.0F,
                    state * 32.0F,
                    this.getWidth(),
                    this.getHeight(),
                    TEXTURE_SIZE,
                    TEXTURE_SIZE);
            if (!this.iconStack.isEmpty()) {
                graphics.item(this.iconStack, this.getX(), this.getY() + 8);
            } else if (this.iconU >= 0 && this.iconV >= 0) {
                graphics.blit(
                        RenderPipelines.GUI_TEXTURED,
                        ICONS_TEXTURE,
                        this.getX(),
                        this.getY() + 8,
                        this.iconU,
                        this.iconV,
                        16,
                        16,
                        TEXTURE_SIZE,
                        TEXTURE_SIZE);
            }
            if (this.isHovered()) {
                int count = this.subTab == RelationsSubTab.ANIMALS
                        ? StatsBookScreen.this.snapshot.animals().size()
                        : StatsBookScreen.this.snapshot.relations().size();
                Component label = Component.translatable(this.subTab == RelationsSubTab.ANIMALS
                        ? "harvestfestival.stats.relations.tab.animals"
                        : "harvestfestival.stats.relations.tab.npcs");
                graphics.setTooltipForNextFrame(
                        StatsBookScreen.this.font,
                        label.copy().append(" (" + count + ")"),
                        mouseX,
                        mouseY);
            }
        }

        @Override
        public void onPress(InputWithModifiers input) {
            if (StatsBookScreen.this.selectedRelationsSubTab != this.subTab) {
                StatsBookScreen.this.selectedRelationsSubTab = this.subTab;
                StatsBookScreen.this.updatePaginationButtons();
            }
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            this.defaultButtonNarrationText(output);
        }
    }

    private final class QuestSubTabButton extends AbstractButton {
        private final QuestSubTab subTab;
        private final ItemStack iconStack;

        QuestSubTabButton(int x, int y, QuestSubTab subTab, ItemStack iconStack) {
            super(x, y, 26, 32, Component.translatable(subTab == QuestSubTab.COMPLETED
                    ? "harvestfestival.stats.quests.tab.completed"
                    : "harvestfestival.stats.quests.tab.active"));
            this.subTab = subTab;
            this.iconStack = iconStack;
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            boolean selected = StatsBookScreen.this.selectedQuestSubTab == this.subTab;
            int state = (selected || this.isHoveredOrFocused()) ? 2 : 1;
            graphics.blit(
                    RenderPipelines.GUI_TEXTURED,
                    LEFT_BOOK_TEXTURE,
                    this.getX(),
                    this.getY(),
                    0.0F,
                    state * 32.0F,
                    this.getWidth(),
                    this.getHeight(),
                    TEXTURE_SIZE,
                    TEXTURE_SIZE);
            graphics.item(this.iconStack, this.getX(), this.getY() + 8);
            if (this.isHovered()) {
                int count = StatsBookModel.selectQuests(StatsBookScreen.this.snapshot, this.subTab).size();
                Component label = Component.translatable(this.subTab == QuestSubTab.COMPLETED
                        ? "harvestfestival.stats.quests.tab.completed"
                        : "harvestfestival.stats.quests.tab.active");
                graphics.setTooltipForNextFrame(
                        StatsBookScreen.this.font,
                        label.copy().append(" (" + count + ")"),
                        mouseX,
                        mouseY);
            }
        }

        @Override
        public void onPress(InputWithModifiers input) {
            if (StatsBookScreen.this.selectedQuestSubTab != this.subTab) {
                StatsBookScreen.this.selectedQuestSubTab = this.subTab;
                StatsBookScreen.this.questsPage = 0;
                StatsBookScreen.this.updatePaginationButtons();
            }
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            this.defaultButtonNarrationText(output);
        }
    }

    private final class CategoryTabButton extends AbstractButton {
        private final Component tooltip;
        private final int categoryIndex;
        private final ItemStack iconStack;

        CategoryTabButton(int x, int y, Component tooltip, int categoryIndex, ItemStack iconStack) {
            super(x, y, 26, 32, tooltip);
            this.tooltip = tooltip;
            this.categoryIndex = categoryIndex;
            this.iconStack = iconStack;
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            boolean selected = StatsBookScreen.this.selectedCategoryIndex == this.categoryIndex;
            int state = (selected || this.isHoveredOrFocused()) ? 2 : 1;
            graphics.blit(
                    RenderPipelines.GUI_TEXTURED,
                    LEFT_BOOK_TEXTURE,
                    this.getX(),
                    this.getY(),
                    0.0F,
                    state * 32.0F,
                    this.getWidth(),
                    this.getHeight(),
                    TEXTURE_SIZE,
                    TEXTURE_SIZE);
            graphics.item(this.iconStack, this.getX(), this.getY() + 8);
            if (this.isHovered()) {
                graphics.setTooltipForNextFrame(StatsBookScreen.this.font, this.tooltip, mouseX, mouseY);
            }
        }

        @Override
        public void onPress(InputWithModifiers input) {
            if (StatsBookScreen.this.selectedCategoryIndex != this.categoryIndex) {
                StatsBookScreen.this.selectedCategoryIndex = this.categoryIndex;
                StatsBookScreen.this.collectionPage = 0;
                StatsBookScreen.this.updatePaginationButtons();
            }
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            this.defaultButtonNarrationText(output);
        }
    }

    private final class NavButton extends AbstractButton {
        private final int textureU;
        private final Component tooltip;
        private final Runnable onPressAction;

        NavButton(int x, int y, int textureU, Component tooltip, Runnable onPressAction) {
            super(x, y, 15, 10, tooltip);
            this.textureU = textureU;
            this.tooltip = tooltip;
            this.onPressAction = onPressAction;
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            int state = this.isHoveredOrFocused() ? 2 : 1;
            graphics.blit(
                    RenderPipelines.GUI_TEXTURED,
                    LEFT_BOOK_TEXTURE,
                    this.getX(),
                    this.getY(),
                    this.textureU,
                    224.0F + state * 11.0F,
                    this.getWidth(),
                    this.getHeight(),
                    TEXTURE_SIZE,
                    TEXTURE_SIZE);
            if (this.isHovered()) {
                graphics.setTooltipForNextFrame(StatsBookScreen.this.font, this.tooltip, mouseX, mouseY);
            }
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
}
