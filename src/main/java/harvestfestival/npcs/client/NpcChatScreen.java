package harvestfestival.npcs.client;

import com.mojang.blaze3d.platform.InputConstants;
import harvestfestival.npcs.CloseNpcChatPayload;
import harvestfestival.npcs.GiveNpcGiftPayload;
import harvestfestival.npcs.NpcChatHooks;
import harvestfestival.npcs.NpcChatModel;
import harvestfestival.npcs.NpcChatModel.AdvanceResult;
import harvestfestival.npcs.NpcChatModel.Mode;
import harvestfestival.npcs.NpcDialogueText;
import harvestfestival.npcs.NpcSelectionOption;
import harvestfestival.npcs.OpenNpcChatPayload;
import harvestfestival.npcs.SelectNpcOptionPayload;
import harvestfestival.player.RelationshipData;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/** Polished paginated NPC dialogue and GuiNPCSelect-style selection screen. */
public class NpcChatScreen extends Screen {
    private static final Identifier CHATBOX_TEXTURE =
            Identifier.parse("harvestfestival:textures/gui/chatbox.png");
    private static final Identifier GUI_ELEMENTS_TEXTURE =
            Identifier.parse("harvestfestival:textures/gui/gui_elements.png");
    private static final Identifier HEART_CONTAINER_SPRITE =
            Identifier.withDefaultNamespace("hud/heart/container");
    private static final Identifier HEART_FULL_SPRITE =
            Identifier.withDefaultNamespace("hud/heart/full");

    private static final int BOX_WIDTH = 256;
    private static final int BOX_HEIGHT = 51;
    private static final int BOX_BOTTOM_MARGIN = 26;
    private static final int BOX_VISUAL_LEFT_OFFSET = 14;
    private static final int BOX_VISUAL_RIGHT_OFFSET = 242;
    private static final int TEXT_LEFT_OFFSET = 22;
    private static final int TEXT_TOP_OFFSET = 6;
    private static final int LINE_HEIGHT = 10;
    private static final int TEXT_WRAP_WIDTH = 194;
    private static final int OPTION_ROW_START_Y = 16;
    private static final int OPTION_ROW_HEIGHT = 10;
    private static final int HEART_SIZE = 9;
    private static final int HEART_SPACING = 9;

    private final OpenNpcChatPayload payload;
    private final NpcChatModel model;
    private String lastDialogueSource;
    private boolean showingInfoDialogue;
    private boolean showingShopClosedDialogue;
    private boolean previewingQuestOffer;
    private boolean suppressCloseNotify;
    private boolean optionSubmitted;
    private int animationTicks;

    public NpcChatScreen(OpenNpcChatPayload payload) {
        super(Component.translatable(payload.npcNameKey()));
        this.payload = payload;
        if (payload.isSelectionMenu()) {
            this.model = NpcChatModel.selection(payload.selectionPromptKey(), payload.selectionOptions());
        } else {
            this.model = new NpcChatModel(List.of(List.of()));
        }
    }

    int entityId() {
        return payload.entityId();
    }

    void suppressCloseNotify() {
        this.suppressCloseNotify = true;
    }

    @Override
    protected void init() {
        if (model.mode() == Mode.SELECTION) {
            return;
        }
        String formatted = resolveActiveDialogueText();
        List<List<String>> builtPages = splitPages(formatted);
        if (lastDialogueSource == null || !lastDialogueSource.equals(formatted)) {
            model.setDialoguePages(builtPages);
            lastDialogueSource = formatted;
        } else {
            model.setDialoguePagesKeepingProgress(builtPages);
        }

        int boxX = (this.width - BOX_WIDTH) / 2;
        int boxY = boxTop();
        List<ActionButtonSpec> specs = collectDialogueActionButtons();
        if (specs.isEmpty()) {
            return;
        }
        int maxButtonWidth = 0;
        for (ActionButtonSpec spec : specs) {
            maxButtonWidth = Math.max(maxButtonWidth, spec.width());
        }
        int headerRight = computeHeaderRight(boxX);
        int nextButtonY = NpcChatModel.computeActionButtonsBaseY(
                boxY, boxX + BOX_VISUAL_RIGHT_OFFSET, headerRight, maxButtonWidth);
        for (ActionButtonSpec spec : specs) {
            Button.Builder builder = Button.builder(spec.label(), spec.action())
                    .bounds(boxX + BOX_VISUAL_RIGHT_OFFSET - spec.width(), nextButtonY, spec.width(), 20);
            if (spec.tooltip() != null) {
                builder.tooltip(spec.tooltip());
            }
            this.addRenderableWidget(builder.build());
            nextButtonY -= 22;
        }
    }

    private List<ActionButtonSpec> collectDialogueActionButtons() {
        List<ActionButtonSpec> specs = new ArrayList<>();
        if (payload.hasQuestButton()) {
            Identifier questId = Identifier.tryParse(payload.questId());
            if (questId != null) {
                boolean showPreviewFirst = payload.hasQuestPreview() && !previewingQuestOffer;
                Component questLabel = showPreviewFirst
                        ? Component.translatable(payload.questButtonLabelKey())
                        : payload.hasQuestPreview()
                                ? Component.translatable("harvestfestival.npc.tooltip.quest.accept")
                                : Component.translatable(payload.questButtonLabelKey());
                Tooltip tooltip = payload.hasQuestTitle()
                        ? Tooltip.create(Component.translatable(payload.questTitleKey()))
                        : null;
                specs.add(new ActionButtonSpec(
                        questLabel,
                        buttonWidth(questLabel),
                        tooltip,
                        btn -> {
                            if (showPreviewFirst) {
                                this.previewingQuestOffer = true;
                                this.showingInfoDialogue = false;
                                this.showingShopClosedDialogue = false;
                                enterDialogueMode();
                            } else {
                                btn.active = false;
                                NpcChatHooks.createQuestActionPayload(payload.entityId(), questId)
                                        .ifPresent(ClientPacketDistributor::sendToServer);
                            }
                        }));
            }
        }
        if (payload.shopOpen()) {
            Component shopLabel = Component.translatable("harvestfestival.npc.tooltip.shop");
            specs.add(new ActionButtonSpec(
                    shopLabel,
                    buttonWidth(shopLabel),
                    null,
                    btn -> {
                        btn.active = false;
                        this.suppressCloseNotify = true;
                        NpcChatHooks.createOpenShopPayload(payload.entityId())
                                .ifPresent(ClientPacketDistributor::sendToServer);
                    }));
        } else if (payload.hasShopClosedDialogue()) {
            Component shopLabel = Component.translatable("harvestfestival.npc.tooltip.shop");
            specs.add(new ActionButtonSpec(
                    shopLabel,
                    buttonWidth(shopLabel),
                    null,
                    btn -> {
                        this.showingShopClosedDialogue = true;
                        this.showingInfoDialogue = false;
                        this.previewingQuestOffer = false;
                        enterDialogueMode();
                    }));
        }
        if (payload.hasInfoButton()) {
            Component label = Component.translatable(payload.infoButtonLabelKey());
            specs.add(new ActionButtonSpec(
                    label,
                    buttonWidth(label),
                    null,
                    btn -> {
                        this.showingInfoDialogue = true;
                        this.showingShopClosedDialogue = false;
                        this.previewingQuestOffer = false;
                        enterDialogueMode();
                    }));
        }
        var player = Minecraft.getInstance().player;
        if (payload.giftable() && player != null && !player.getMainHandItem().isEmpty()) {
            Component giftLabel = Component.translatable("harvestfestival.npc.tooltip.gift");
            specs.add(new ActionButtonSpec(
                    giftLabel,
                    buttonWidth(giftLabel),
                    null,
                    btn -> {
                        btn.active = false;
                        ClientPacketDistributor.sendToServer(new GiveNpcGiftPayload(payload.entityId()));
                    }));
        }
        return specs;
    }

    private int buttonWidth(Component label) {
        return Math.min(130, Math.max(72, this.font.width(label) + 12));
    }

    private void enterDialogueMode() {
        this.lastDialogueSource = null;
        this.model.setDialoguePages(List.of(List.of()));
        this.rebuildWidgets();
    }

    private String resolveActiveDialogueText() {
        if (showingInfoDialogue) {
            return formatInfoDialogue();
        }
        if (showingShopClosedDialogue && payload.hasShopClosedDialogue()) {
            return formatText(payload.shopClosedDialogueKey());
        }
        if (previewingQuestOffer && payload.hasQuestPreview()) {
            return formatText(payload.questPreviewDialogueKey());
        }
        return formatText(payload.dialogueKey());
    }

    private List<List<String>> splitPages(String formatted) {
        List<FormattedText> wrapped = this.font.getSplitter().splitLines(formatted, TEXT_WRAP_WIDTH, Style.EMPTY);
        List<List<String>> built = new ArrayList<>();
        for (int i = 0; i < wrapped.size(); i += NpcChatModel.MAX_LINES_PER_PAGE) {
            int end = Math.min(i + NpcChatModel.MAX_LINES_PER_PAGE, wrapped.size());
            List<String> page = new ArrayList<>(end - i);
            for (int j = i; j < end; j++) {
                page.add(wrapped.get(j).getString());
            }
            built.add(List.copyOf(page));
        }
        if (built.isEmpty()) {
            built.add(List.of());
        }
        return List.copyOf(built);
    }

    private String formatInfoDialogue() {
        if (payload.infoDialogueNumberArg() >= 0) {
            String raw = Language.getInstance().getOrDefault(payload.infoDialogueKey());
            return NpcDialogueText.formatSingleArg(raw, payload.infoDialogueNumberArg());
        }
        return formatText(payload.infoDialogueKey());
    }

    private String formatText(String key) {
        Language lang = Language.getInstance();
        String raw = lang.getOrDefault(key);
        String noLover = lang.getOrDefault("harvestfestival.nolover");
        String playerLover = payload.hasPlayerSpouse() ? lang.getOrDefault(payload.playerSpouseNameKey()) : noLover;
        String npcLover = payload.marriedToNpc() ? payload.playerName() : noLover;
        String npcName = lang.getOrDefault(payload.npcNameKey());
        return NpcDialogueText.format(raw, payload.playerGold(), playerLover, npcLover, payload.playerName(), npcName);
    }

    private int boxTop() {
        return this.height - BOX_HEIGHT - BOX_BOTTOM_MARGIN;
    }

    private int computeHeaderRight(int boxX) {
        int headerX = boxX + BOX_VISUAL_LEFT_OFFSET;
        int titleWidth = this.font.width(this.title);
        int spouseWidth = payload.marriedToNpc()
                ? 6 + this.font.width(Component.translatable("harvestfestival.npc.spouse_badge"))
                : 0;
        int contentWidth = Math.max(RelationshipData.MAX_HEARTS * HEART_SPACING, titleWidth + spouseWidth);
        return headerX + contentWidth + 8;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        animationTicks++;
        model.tick();
    }

    @Override
    public void removed() {
        super.removed();
        if (!suppressCloseNotify) {
            ClientPacketDistributor.sendToServer(new CloseNpcChatPayload(payload.entityId()));
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int boxX = (this.width - BOX_WIDTH) / 2;
        int boxY = boxTop();

        renderChatboxFrame(graphics, boxX, boxY);
        renderHeader(graphics, boxX, boxY);

        if (model.mode() == Mode.SELECTION) {
            renderSelectionMode(graphics, boxX, boxY, mouseX, mouseY);
        } else {
            renderDialogueMode(graphics, boxX, boxY, partialTick);
        }

        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    private void renderChatboxFrame(GuiGraphicsExtractor graphics, int boxX, int boxY) {
        graphics.blit(RenderPipelines.GUI_TEXTURED, CHATBOX_TEXTURE,
                boxX, boxY, 0.0F, 150.0F, BOX_WIDTH, BOX_HEIGHT, 256, 256, 0xEEFFFFFF);
        graphics.blit(RenderPipelines.GUI_TEXTURED, CHATBOX_TEXTURE,
                boxX, boxY, 0.0F, 100.0F, BOX_WIDTH, BOX_HEIGHT, 256, 256, 0xFFF2D29B);
        graphics.blit(RenderPipelines.GUI_TEXTURED, CHATBOX_TEXTURE,
                boxX, boxY, 0.0F, 50.0F, BOX_WIDTH, BOX_HEIGHT, 256, 256, 0xFF9C7240);
    }

    private void renderHeader(GuiGraphicsExtractor graphics, int boxX, int boxY) {
        int headerX = boxX + BOX_VISUAL_LEFT_OFFSET;
        int headerRight = computeHeaderRight(boxX);
        int headerTop = boxY - 26;
        int headerWidth = headerRight - headerX;
        graphics.fill(headerX, headerTop, headerRight, boxY - 2, 0xA8120D0A);
        graphics.outline(headerX, headerTop, headerWidth, 24, 0xCC9C7240);

        int filledHearts = RelationshipData.heartsFor(payload.relationshipPoints());
        int heartsX = headerX + 4;
        int heartsY = boxY - 23;
        for (int i = 0; i < RelationshipData.MAX_HEARTS; i++) {
            int x = heartsX + (i * HEART_SPACING);
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, HEART_CONTAINER_SPRITE, x, heartsY, HEART_SIZE, HEART_SIZE);
            if (i < filledHearts) {
                graphics.blitSprite(RenderPipelines.GUI_TEXTURED, HEART_FULL_SPRITE, x, heartsY, HEART_SIZE, HEART_SIZE);
            }
        }

        int nameY = boxY - 12;
        graphics.text(this.font, this.title, heartsX, nameY, 0xFFFFFFFF, true);
        if (payload.marriedToNpc()) {
            Component spouseBadge = Component.translatable("harvestfestival.npc.spouse_badge");
            graphics.text(this.font, spouseBadge, heartsX + this.font.width(this.title) + 6, nameY, 0xFFFF80AB, true);
        }
    }

    private void renderSelectionMode(GuiGraphicsExtractor graphics, int boxX, int boxY, int mouseX, int mouseY) {
        String promptText = clipToWidth(Language.getInstance().getOrDefault(model.promptKey()), 210);
        graphics.text(this.font, promptText, boxX + TEXT_LEFT_OFFSET, boxY + 5, 0xFFFFE082, true);

        List<NpcSelectionOption> visible = model.visibleOptions();
        boolean hasScroll = model.canScrollUp() || model.canScrollDown();
        int maxOptionWidth = hasScroll ? 182 : 194;
        int rowLeft = boxX + 18;
        int rowRight = boxX + BOX_VISUAL_RIGHT_OFFSET - 14;

        for (int row = 0; row < visible.size(); row++) {
            int rowY = boxY + OPTION_ROW_START_Y + (row * OPTION_ROW_HEIGHT);
            if (mouseX >= rowLeft && mouseX <= rowRight && mouseY >= rowY - 1 && mouseY < rowY + OPTION_ROW_HEIGHT - 1) {
                model.hoverVisibleRow(row);
            }
            int globalIndex = model.scrollOffset() + row;
            boolean selected = globalIndex == model.selectedIndex();
            NpcSelectionOption option = visible.get(row);
            if (selected) {
                graphics.fill(rowLeft, rowY - 1, rowRight, rowY + OPTION_ROW_HEIGHT - 1, 0x44FFE082);
                graphics.blit(RenderPipelines.GUI_TEXTURED, GUI_ELEMENTS_TEXTURE,
                        boxX + 20, rowY, 0.0F, 32.0F, 17, 8, 256, 256);
            }
            String cleanLabel = NpcChatModel.stripSelectionPrefix(Language.getInstance().getOrDefault(option.labelKey()));
            String line = clipToWidth("[" + (globalIndex + 1) + "] " + cleanLabel, maxOptionWidth);
            int color = selected ? 0xFFFFF3C4 : 0xFFD8D0C5;
            graphics.text(this.font, line, boxX + 40, rowY, color, true);

            if (option.hasTooltip()
                    && mouseX >= rowLeft
                    && mouseX <= rowRight
                    && mouseY >= rowY - 1
                    && mouseY < rowY + OPTION_ROW_HEIGHT - 1) {
                graphics.setTooltipForNextFrame(this.font, Component.translatable(option.tooltipKey()), mouseX, mouseY);
            }
        }

        if (model.canScrollUp()) {
            graphics.text(this.font, "▲", boxX + 228, boxY + OPTION_ROW_START_Y, 0xFFFFE082, true);
        }
        if (model.canScrollDown()) {
            graphics.text(this.font, "▼", boxX + 228, boxY + OPTION_ROW_START_Y + 20, 0xFFFFE082, true);
        }

        Component hint = Component.translatable("harvestfestival.npc.menu.hint");
        int hintWidth = this.font.width(hint);
        graphics.text(this.font, hint, (this.width - hintWidth) / 2, boxY + BOX_HEIGHT + 4, 0xFFD8D0C5, true);
    }

    private void renderDialogueMode(GuiGraphicsExtractor graphics, int boxX, int boxY, float partialTick) {
        int visibleChars = model.visibleCharCount(partialTick);
        int lineCount = model.currentPageLines().size();
        for (int i = 0; i < lineCount; i++) {
            String visibleLine = model.visibleLineText(i, visibleChars);
            if (!visibleLine.isEmpty()) {
                graphics.text(this.font, visibleLine,
                        boxX + TEXT_LEFT_OFFSET, boxY + TEXT_TOP_OFFSET + (i * LINE_HEIGHT), 0xFFFFFFFF, true);
            }
        }

        if (model.isCurrentPageRevealed()) {
            if (model.hasNextPage()) {
                int bob = (animationTicks / 8) % 2;
                graphics.text(this.font, "▼", boxX + 226, boxY + 37 + bob, 0xFFFFE082, true);
            } else {
                graphics.text(this.font, "▸", boxX + 226, boxY + 37, 0xFFD8D0C5, true);
            }
        }

        String hintKey = !model.isCurrentPageRevealed()
                ? "harvestfestival.npc.chat.hint.reveal"
                : model.hasNextPage()
                        ? "harvestfestival.npc.chat.hint.next"
                        : "harvestfestival.npc.chat.hint.close";
        graphics.text(this.font, Component.translatable(hintKey),
                boxX + BOX_VISUAL_LEFT_OFFSET + 2, boxY + BOX_HEIGHT + 4, 0xFFD8D0C5, true);

        if (model.pageCount() > 1) {
            String pageLabel = (model.pageIndex() + 1) + "/" + model.pageCount();
            int labelWidth = this.font.width(pageLabel);
            graphics.text(this.font, pageLabel,
                    boxX + BOX_VISUAL_RIGHT_OFFSET - labelWidth - 2, boxY + BOX_HEIGHT + 4, 0xFFD8D0C5, true);
        }
    }

    private String clipToWidth(String text, int maxWidth) {
        if (this.font.width(text) <= maxWidth) {
            return text;
        }
        String ellipsis = "...";
        int ellipsisWidth = this.font.width(ellipsis);
        String trimmed = this.font.plainSubstrByWidth(text, Math.max(0, maxWidth - ellipsisWidth));
        return trimmed + ellipsis;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) {
            return true;
        }
        if (model.mode() == Mode.SELECTION) {
            if (event.button() == 0) {
                int boxX = (this.width - BOX_WIDTH) / 2;
                int boxY = boxTop();
                int rowLeft = boxX + 18;
                int rowRight = boxX + BOX_VISUAL_RIGHT_OFFSET - 14;
                double mouseX = event.x();
                double mouseY = event.y();
                List<NpcSelectionOption> visible = model.visibleOptions();
                for (int row = 0; row < visible.size(); row++) {
                    int rowY = boxY + OPTION_ROW_START_Y + (row * OPTION_ROW_HEIGHT);
                    if (mouseX >= rowLeft && mouseX <= rowRight
                            && mouseY >= rowY - 1 && mouseY < rowY + OPTION_ROW_HEIGHT - 1) {
                        model.selectIndex(model.scrollOffset() + row).ifPresent(this::executeSelectionOption);
                        return true;
                    }
                }
            }
            return false;
        }

        if (event.button() == 0) {
            handleDialogueAdvance();
            return true;
        }
        if (event.button() == 1) {
            model.previousPage();
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (model.mode() == Mode.SELECTION && scrollY != 0.0D) {
            model.moveSelection(scrollY > 0.0D ? -1 : 1);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        if (model.mode() == Mode.SELECTION) {
            if (key == InputConstants.KEY_W || key == InputConstants.KEY_UP) {
                model.moveSelection(-1);
                return true;
            }
            if (key == InputConstants.KEY_S || key == InputConstants.KEY_DOWN) {
                model.moveSelection(1);
                return true;
            }
            if (key == InputConstants.KEY_RETURN
                    || key == InputConstants.KEY_NUMPADENTER
                    || key == InputConstants.KEY_SPACE) {
                model.confirmSelected().ifPresent(this::executeSelectionOption);
                return true;
            }
            if (key >= InputConstants.KEY_1 && key <= InputConstants.KEY_9) {
                model.selectNumberShortcut(key - InputConstants.KEY_1 + 1)
                        .ifPresent(this::executeSelectionOption);
                return true;
            }
            if (key >= InputConstants.KEY_NUMPAD1 && key <= InputConstants.KEY_NUMPAD9) {
                model.selectNumberShortcut(key - InputConstants.KEY_NUMPAD1 + 1)
                        .ifPresent(this::executeSelectionOption);
                return true;
            }
            return super.keyPressed(event);
        }

        if (key == InputConstants.KEY_RETURN
                || key == InputConstants.KEY_NUMPADENTER
                || key == InputConstants.KEY_SPACE) {
            handleDialogueAdvance();
            return true;
        }
        return super.keyPressed(event);
    }

    private void handleDialogueAdvance() {
        if (model.advance() == AdvanceResult.CLOSED) {
            this.onClose();
        }
    }

    private void executeSelectionOption(NpcSelectionOption option) {
        if (optionSubmitted) {
            return;
        }
        switch (option.kind()) {
            case OPEN_SHOP -> {
                NpcChatHooks.createOpenShopPayload(payload.entityId()).ifPresent(packet -> {
                    this.optionSubmitted = true;
                    this.suppressCloseNotify = true;
                    ClientPacketDistributor.sendToServer(packet);
                });
            }
            case SHOP_CLOSED -> {
                this.showingShopClosedDialogue = true;
                this.showingInfoDialogue = false;
                this.previewingQuestOffer = false;
                enterDialogueMode();
            }
            case INFO -> {
                this.showingInfoDialogue = true;
                this.showingShopClosedDialogue = false;
                this.previewingQuestOffer = false;
                enterDialogueMode();
            }
            case GIFT -> {
                this.optionSubmitted = true;
                ClientPacketDistributor.sendToServer(new GiveNpcGiftPayload(payload.entityId()));
            }
            case QUEST -> {
                Identifier questId = Identifier.tryParse(payload.questId());
                if (questId == null) {
                    return;
                }
                if (payload.hasQuestPreview()) {
                    this.previewingQuestOffer = true;
                    this.showingInfoDialogue = false;
                    this.showingShopClosedDialogue = false;
                    enterDialogueMode();
                } else {
                    NpcChatHooks.createQuestActionPayload(payload.entityId(), questId).ifPresent(packet -> {
                        this.optionSubmitted = true;
                        ClientPacketDistributor.sendToServer(packet);
                    });
                }
            }
            case CHAT, SERVER_ACTION -> {
                this.optionSubmitted = true;
                ClientPacketDistributor.sendToServer(new SelectNpcOptionPayload(payload.entityId(), option.id()));
            }
        }
    }

    private record ActionButtonSpec(
            Component label,
            int width,
            Tooltip tooltip,
            Button.OnPress action
    ) {}
}
