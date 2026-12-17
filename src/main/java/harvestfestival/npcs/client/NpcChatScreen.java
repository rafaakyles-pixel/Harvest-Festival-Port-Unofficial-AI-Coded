package harvestfestival.npcs.client;

import com.mojang.blaze3d.platform.InputConstants;
import harvestfestival.core.HfCore;
import harvestfestival.npcs.CloseNpcChatPayload;
import harvestfestival.npcs.GiveNpcGiftPayload;
import harvestfestival.npcs.HfNpcEntity;
import harvestfestival.npcs.NpcChatHooks;
import harvestfestival.npcs.NpcChatModel;
import harvestfestival.npcs.NpcChatModel.AdvanceResult;
import harvestfestival.npcs.NpcDialogueText;
import harvestfestival.npcs.NpcSelectionOption;
import harvestfestival.npcs.NpcSelectionOption.ActionKind;
import harvestfestival.npcs.OpenNpcChatPayload;
import harvestfestival.npcs.SelectNpcOptionPayload;
import harvestfestival.player.RelationshipData;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Polished NPC dialogue screen with 3D bust portrait, fused name tag, 9-slice sprites, and right-aligned option cards. */
public class NpcChatScreen extends Screen {
    public static final Identifier SPRITE_DIALOGUE_BOX =
            Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "npc_chat/dialogue_box");
    public static final Identifier SPRITE_PORTRAIT_FRAME =
            Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "npc_chat/portrait_frame");
    public static final Identifier SPRITE_NAME_TAG =
            Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "npc_chat/name_tag");
    public static final Identifier SPRITE_OPTION_NORMAL =
            Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "npc_chat/option_normal");
    public static final Identifier SPRITE_OPTION_HOVER =
            Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "npc_chat/option_hover");
    public static final Identifier SPRITE_OPTION_DISABLED =
            Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "npc_chat/option_disabled");

    private static final Identifier HEART_CONTAINER_SPRITE =
            Identifier.withDefaultNamespace("hud/heart/container");
    private static final Identifier HEART_FULL_SPRITE =
            Identifier.withDefaultNamespace("hud/heart/full");

    private static final int LINE_HEIGHT = 10;
    private static final int HEART_SIZE = 9;
    private static final int HEART_SPACING = 9;
    private static final int OPTION_ROW_HEIGHT = 20;
    private static final int OPTION_ROW_GAP = 2;

    private final OpenNpcChatPayload payload;
    private final NpcChatModel model;
    private String lastDialogueSource;
    private boolean showingInfoDialogue;
    private boolean showingShopClosedDialogue;
    private boolean showingQuestReminder;
    private boolean previewingQuestOffer;
    private boolean suppressCloseNotify;
    private boolean optionSubmitted;
    private int animationTicks;

    public NpcChatScreen(OpenNpcChatPayload payload) {
        super(Component.translatable(payload.npcNameKey()));
        this.payload = payload;
        this.model = new NpcChatModel(List.of(List.of()));
        this.model.setOptions(payload.selectionOptions());
    }

    int entityId() {
        return payload.entityId();
    }

    void suppressCloseNotify() {
        this.suppressCloseNotify = true;
    }

    @Override
    protected void init() {
        LayoutMetrics layout = computeLayout();
        String formatted = resolveActiveDialogueText();
        List<List<String>> builtPages = splitPages(formatted, layout.textWrapWidth());
        if (lastDialogueSource == null || !lastDialogueSource.equals(formatted)) {
            model.setDialoguePages(builtPages);
            lastDialogueSource = formatted;
        } else {
            model.setDialoguePagesKeepingProgress(builtPages);
        }
    }

    private LayoutMetrics computeLayout() {
        int portraitSize = this.width < 290 ? 46 : 58;
        int gap = 3;
        int maxTotalWidth = Math.max(200, this.width - 16);
        int dialogueWidth = Math.min(256, Math.max(140, maxTotalWidth - portraitSize - gap));
        int dialogueHeight = portraitSize;
        int totalWidth = portraitSize + gap + dialogueWidth;
        int groupLeft = (this.width - totalWidth) / 2;
        int portraitX = groupLeft;
        int boxX = groupLeft + portraitSize + gap;
        int boxY = Math.max(36, this.height - dialogueHeight - 20);
        int textWrapWidth = Math.max(96, dialogueWidth - 26);

        Component spouseBadge = payload.marriedToNpc()
                ? Component.translatable("harvestfestival.npc.spouse_badge")
                : Component.empty();
        int nameTextWidth = this.font.width(this.title)
                + (payload.marriedToNpc() ? 6 + this.font.width(spouseBadge) : 0);
        int nameTagWidth = Math.min(dialogueWidth - 16, Math.max(54, nameTextWidth + 16));
        int nameTagX = boxX + 8;
        int nameTagY = boxY - 13;

        return new LayoutMetrics(
                portraitX,
                portraitSize,
                boxX,
                boxY,
                dialogueWidth,
                dialogueHeight,
                textWrapWidth,
                nameTagX,
                nameTagY,
                nameTagWidth);
    }

    private OptionsLayout computeOptionsLayout(LayoutMetrics layout) {
        List<NpcSelectionOption> visible = model.visibleOptions();
        if (visible.isEmpty()) {
            return new OptionsLayout(0, 0, 0, 0, List.of());
        }
        int maxNatural = 0;
        for (int row = 0; row < visible.size(); row++) {
            NpcSelectionOption opt = visible.get(row);
            int globalIndex = model.scrollOffset() + row;
            String label = "[" + (globalIndex + 1) + "] " + resolvedOptionLabel(opt);
            int width = 14 + this.font.width(label);
            if (opt.hasItemRequirement()) {
                String countText = String.valueOf(opt.requiredCount());
                width += 6 + 16 + 3 + this.font.width(countText);
            }
            maxNatural = Math.max(maxNatural, width);
        }
        int columnWidth = Math.clamp(maxNatural, 98, Math.min(188, layout.dialogueWidth() - 4));
        int optionX = layout.boxX() + layout.dialogueWidth() - columnWidth;
        boolean overlapsHeader = optionX < layout.nameTagX() + layout.nameTagWidth() + 6;
        int stackBottomY = overlapsHeader ? layout.nameTagY() - 14 : layout.boxY() - 4;
        int totalHeight = visible.size() * OPTION_ROW_HEIGHT
                + Math.max(0, visible.size() - 1) * OPTION_ROW_GAP;
        int topY = stackBottomY - totalHeight;
        return new OptionsLayout(optionX, topY, columnWidth, stackBottomY, visible);
    }

    private String resolvedOptionLabel(NpcSelectionOption opt) {
        if (opt.kind() == ActionKind.QUEST && payload.hasQuestPreview() && previewingQuestOffer) {
            return Language.getInstance().getOrDefault("harvestfestival.npc.tooltip.quest.accept");
        }
        return NpcChatModel.stripSelectionPrefix(Language.getInstance().getOrDefault(opt.labelKey()));
    }

    private void refreshDialogueText() {
        this.lastDialogueSource = null;
        LayoutMetrics layout = computeLayout();
        String formatted = resolveActiveDialogueText();
        model.setDialoguePages(splitPages(formatted, layout.textWrapWidth()));
        this.lastDialogueSource = formatted;
    }

    private String resolveActiveDialogueText() {
        if (showingInfoDialogue && payload.hasInfoButton()) {
            return formatInfoDialogue();
        }
        if (showingShopClosedDialogue && payload.hasShopClosedDialogue()) {
            return formatText(payload.shopClosedDialogueKey());
        }
        if (showingQuestReminder && payload.hasQuestReminder()) {
            return formatText(payload.questReminderDialogueKey());
        }
        if (previewingQuestOffer && payload.hasQuestPreview()) {
            return formatText(payload.questPreviewDialogueKey());
        }
        if (!payload.dialogueKey().isEmpty()) {
            return formatText(payload.dialogueKey());
        }
        if (!payload.selectionPromptKey().isEmpty()) {
            return formatText(payload.selectionPromptKey());
        }
        return "";
    }

    private List<List<String>> splitPages(String formatted, int wrapWidth) {
        List<FormattedText> wrapped = this.font.getSplitter().splitLines(formatted, wrapWidth, Style.EMPTY);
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

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        // Keep the live world and NPC crisp without background blur during dialogue.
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
        LayoutMetrics layout = computeLayout();

        // 1. Portrait frame + 3D NPC bust on the left
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SPRITE_PORTRAIT_FRAME,
                layout.portraitX(), layout.boxY(), layout.portraitSize(), layout.portraitSize());
        renderNpcPortrait(graphics, layout, mouseX, mouseY, partialTick);

        // 2. Dialogue box + fused name tag + hearts
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SPRITE_DIALOGUE_BOX,
                layout.boxX(), layout.boxY(), layout.dialogueWidth(), layout.dialogueHeight());
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SPRITE_NAME_TAG,
                layout.nameTagX(), layout.nameTagY(), layout.nameTagWidth(), 16);

        renderNameAndHearts(graphics, layout);
        renderDialogueText(graphics, layout, partialTick);

        // 3. Right-aligned compact options panel above the dialogue box
        OptionsLayout optionsLayout = computeOptionsLayout(layout);
        if (!optionsLayout.visible().isEmpty()) {
            renderOptionsColumn(graphics, optionsLayout, mouseX, mouseY);
        }

        renderFooterHints(graphics, layout, optionsLayout);

        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    private void renderNpcPortrait(
            GuiGraphicsExtractor graphics, LayoutMetrics layout, int mouseX, int mouseY, float partialTick) {
        int pad = 5;
        int x0 = layout.portraitX() + pad;
        int y0 = layout.boxY() + pad;
        int x1 = layout.portraitX() + layout.portraitSize() - pad;
        int y1 = layout.boxY() + layout.portraitSize() - pad;
        int innerSize = Math.max(16, x1 - x0);

        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null && mc.level.getEntity(payload.entityId()) instanceof HfNpcEntity npc) {
            float centerX = (x0 + x1) / 2.0F;
            float centerY = (y0 + y1) / 2.0F;
            float lookX = (float) Math.atan((centerX - mouseX) / 80.0F);
            float lookY = (float) Math.atan((centerY - mouseY) / 80.0F);

            Quaternionf rotation = new Quaternionf().rotateZ((float) Math.PI);
            Quaternionf xRotation = new Quaternionf().rotateX(lookY * 12.0F * (float) (Math.PI / 180.0));
            rotation.mul(xRotation);

            EntityRenderDispatcher dispatcher = mc.getEntityRenderDispatcher();
            EntityRenderer<? super LivingEntity, ?> renderer = dispatcher.getRenderer(npc);
            EntityRenderState renderState = renderer.createRenderState(npc, partialTick);
            renderState.shadowPieces.clear();
            renderState.outlineColor = 0;

            boolean isBaby = npc.isBaby();
            if (renderState instanceof HfNpcRenderState npcState) {
                npcState.heightScale = 1.0F;
                npcState.renderOffset = 0.0F;
                npcState.headShakeYawOffset = 0.0F;
                npcState.walkAnimationSpeed = 0.0F;
                npcState.bodyRot = 195.0F + lookX * 10.0F;
                npcState.yRot = 15.0F + lookX * 12.0F;
                npcState.xRot = -lookY * 10.0F;
                isBaby = npcState.isBaby;
            }
            float bustCenterY = isBaby ? 0.78F : 1.56F;
            float scale = innerSize * 1.28F;
            Vector3f translation = new Vector3f(0.0F, bustCenterY, 0.0F);

            graphics.enableScissor(x0, y0, x1, y1);
            graphics.entity(renderState, scale, translation, rotation, xRotation, x0, y0, x1, y1);
            graphics.disableScissor();
            return;
        }

        // 2D skin face fallback when entity is not tracked locally
        Identifier skin = Identifier.tryParse(payload.texture());
        if (skin != null) {
            graphics.blit(RenderPipelines.GUI_TEXTURED, skin, x0, y0, 8.0F, 8.0F, innerSize, innerSize, 8, 8, 64, 64);
            graphics.blit(RenderPipelines.GUI_TEXTURED, skin, x0, y0, 40.0F, 8.0F, innerSize, innerSize, 8, 8, 64, 64);
        }
    }

    private void renderNameAndHearts(GuiGraphicsExtractor graphics, LayoutMetrics layout) {
        int filledHearts = RelationshipData.heartsFor(payload.relationshipPoints());
        int heartsX = layout.nameTagX() + 2;
        int heartsY = layout.nameTagY() - 11;
        for (int i = 0; i < RelationshipData.MAX_HEARTS; i++) {
            int x = heartsX + (i * HEART_SPACING);
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, HEART_CONTAINER_SPRITE, x, heartsY, HEART_SIZE, HEART_SIZE);
            if (i < filledHearts) {
                graphics.blitSprite(RenderPipelines.GUI_TEXTURED, HEART_FULL_SPRITE, x, heartsY, HEART_SIZE, HEART_SIZE);
            }
        }

        int textX = layout.nameTagX() + 8;
        int textY = layout.nameTagY() + 4;
        int availableNameWidth = layout.nameTagWidth() - 16;
        if (payload.marriedToNpc()) {
            Component badge = Component.translatable("harvestfestival.npc.spouse_badge");
            int badgeWidth = this.font.width(badge);
            String clippedName = clipToWidth(this.title.getString(), Math.max(16, availableNameWidth - badgeWidth - 6));
            graphics.text(this.font, clippedName, textX, textY, 0xFFFFF3D6, true);
            graphics.text(this.font, badge, textX + this.font.width(clippedName) + 6, textY, 0xFFFF80AB, true);
        } else {
            String clippedName = clipToWidth(this.title.getString(), Math.max(16, availableNameWidth));
            graphics.text(this.font, clippedName, textX, textY, 0xFFFFF3D6, true);
        }
    }

    private void renderDialogueText(GuiGraphicsExtractor graphics, LayoutMetrics layout, float partialTick) {
        int visibleChars = model.visibleCharCount(partialTick);
        int lineCount = model.currentPageLines().size();
        int textX = layout.boxX() + 10;
        int textY = layout.boxY() + 8;
        for (int i = 0; i < lineCount; i++) {
            String visibleLine = model.visibleLineText(i, visibleChars);
            if (!visibleLine.isEmpty()) {
                graphics.text(this.font, visibleLine, textX, textY + (i * LINE_HEIGHT), 0xFFF7F2EA, true);
            }
        }

        if (model.isCurrentPageRevealed()) {
            int indicatorX = layout.boxX() + layout.dialogueWidth() - 14;
            int indicatorY = layout.boxY() + layout.dialogueHeight() - 14;
            if (model.hasNextPage()) {
                int bob = (animationTicks / 8) % 2;
                graphics.text(this.font, "▼", indicatorX, indicatorY + bob, 0xFFFFE082, true);
            } else {
                graphics.text(this.font, "▸", indicatorX, indicatorY, 0xFFD8D0C5, true);
            }
        }
    }

    private void renderOptionsColumn(
            GuiGraphicsExtractor graphics, OptionsLayout optionsLayout, int mouseX, int mouseY) {
        List<NpcSelectionOption> visible = optionsLayout.visible();
        int x = optionsLayout.x();
        int width = optionsLayout.width();
        int topY = optionsLayout.topY();

        if (model.canScrollUp()) {
            graphics.text(this.font, "▲", x + width - 10, topY - 10, 0xFFFFE082, true);
        }
        if (model.canScrollDown()) {
            graphics.text(this.font, "▼", x + width - 10, optionsLayout.bottomY() + 1, 0xFFFFE082, true);
        }

        for (int row = 0; row < visible.size(); row++) {
            int rowY = topY + row * (OPTION_ROW_HEIGHT + OPTION_ROW_GAP);
            boolean hovered = mouseX >= x && mouseX < x + width
                    && mouseY >= rowY && mouseY < rowY + OPTION_ROW_HEIGHT;
            if (hovered) {
                model.hoverVisibleRow(row);
            }
            int globalIndex = model.scrollOffset() + row;
            boolean selected = globalIndex == model.selectedIndex();
            NpcSelectionOption option = visible.get(row);

            Identifier cardSprite = !option.enabled()
                    ? SPRITE_OPTION_DISABLED
                    : (hovered || selected ? SPRITE_OPTION_HOVER : SPRITE_OPTION_NORMAL);
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, cardSprite, x, rowY, width, OPTION_ROW_HEIGHT);

            ItemStack reqStack = resolveRequirementStack(option);
            int rightReserve = 7;
            if (option.hasItemRequirement()) {
                String countText = String.valueOf(option.requiredCount());
                int countWidth = this.font.width(countText);
                int countX = x + width - 6 - countWidth;
                int countColor = option.isRequirementMet() ? 0xFF80FF80 : 0xFFFF7A7A;
                graphics.text(this.font, countText, countX, rowY + 6, countColor, true);

                int iconX = countX - 18;
                if (!reqStack.isEmpty()) {
                    graphics.item(reqStack, iconX, rowY + 2);
                }
                rightReserve = (x + width - iconX) + 4;
            }

            String text = clipToWidth(
                    "[" + (globalIndex + 1) + "] " + resolvedOptionLabel(option),
                    Math.max(24, width - 7 - rightReserve));
            int textColor = !option.enabled()
                    ? 0xFF8C8278
                    : (hovered || selected ? 0xFFFFF3C4 : 0xFFE6DDD0);
            graphics.text(this.font, text, x + 7, rowY + 6, textColor, true);

            if (hovered) {
                List<Component> tooltipLines = buildOptionTooltip(option, reqStack);
                if (!tooltipLines.isEmpty()) {
                    graphics.setComponentTooltipForNextFrame(this.font, tooltipLines, mouseX, mouseY);
                }
            }
        }
    }

    private static ItemStack resolveRequirementStack(NpcSelectionOption option) {
        if (!option.hasItemRequirement()) {
            return ItemStack.EMPTY;
        }
        Identifier itemId = Identifier.tryParse(option.requiredItemId());
        if (itemId == null) {
            return ItemStack.EMPTY;
        }
        Item item = BuiltInRegistries.ITEM.getOptional(itemId).orElse(Items.AIR);
        return item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item);
    }

    private static List<Component> buildOptionTooltip(NpcSelectionOption option, ItemStack reqStack) {
        List<Component> lines = new ArrayList<>();
        if (option.hasTooltip()) {
            lines.add(Component.translatable(option.tooltipKey()).withStyle(ChatFormatting.GOLD));
        }
        if (option.hasItemRequirement()) {
            Component itemName = reqStack.isEmpty()
                    ? Component.literal(option.requiredItemId())
                    : reqStack.getHoverName();
            String reqKey = option.isRequirementMet()
                    ? "harvestfestival.npc.option.requirement.met"
                    : "harvestfestival.npc.option.requirement.missing";
            ChatFormatting color = option.isRequirementMet() ? ChatFormatting.GREEN : ChatFormatting.RED;
            lines.add(Component.translatable(reqKey, option.ownedCount(), option.requiredCount(), itemName)
                    .withStyle(color));
        }
        return lines;
    }

    private void renderFooterHints(GuiGraphicsExtractor graphics, LayoutMetrics layout, OptionsLayout optionsLayout) {
        String hintKey = !model.isCurrentPageRevealed()
                ? "harvestfestival.npc.chat.hint.reveal"
                : model.hasNextPage()
                        ? "harvestfestival.npc.chat.hint.next"
                        : optionsLayout.visible().isEmpty()
                                ? "harvestfestival.npc.chat.hint.close"
                                : "harvestfestival.npc.menu.hint";
        int hintY = layout.boxY() + layout.dialogueHeight() + 4;
        String pageLabel = model.pageCount() > 1 ? (model.pageIndex() + 1) + "/" + model.pageCount() : "";
        int rightReserve = pageLabel.isEmpty() ? 0 : this.font.width(pageLabel) + 8;
        String hint = clipToWidth(
                Language.getInstance().getOrDefault(hintKey),
                Math.max(40, layout.dialogueWidth() - rightReserve));
        graphics.text(this.font, hint, layout.boxX() + 2, hintY, 0xFFD8D0C5, true);

        if (!pageLabel.isEmpty()) {
            int labelWidth = this.font.width(pageLabel);
            graphics.text(this.font, pageLabel,
                    layout.boxX() + layout.dialogueWidth() - labelWidth - 2, hintY, 0xFFD8D0C5, true);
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
        LayoutMetrics layout = computeLayout();
        OptionsLayout optionsLayout = computeOptionsLayout(layout);

        if (event.button() == 0 && !optionsLayout.visible().isEmpty()) {
            double mouseX = event.x();
            double mouseY = event.y();
            int x = optionsLayout.x();
            int width = optionsLayout.width();
            int topY = optionsLayout.topY();
            for (int row = 0; row < optionsLayout.visible().size(); row++) {
                int rowY = topY + row * (OPTION_ROW_HEIGHT + OPTION_ROW_GAP);
                if (mouseX >= x && mouseX < x + width && mouseY >= rowY && mouseY < rowY + OPTION_ROW_HEIGHT) {
                    model.selectIndex(model.scrollOffset() + row).ifPresent(this::executeSelectionOption);
                    return true;
                }
            }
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
        if (model.hasOptions() && scrollY != 0.0D) {
            model.moveSelection(scrollY > 0.0D ? -1 : 1);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        if (model.hasOptions()) {
            if (key == InputConstants.KEY_W || key == InputConstants.KEY_UP) {
                model.moveSelection(-1);
                return true;
            }
            if (key == InputConstants.KEY_S || key == InputConstants.KEY_DOWN) {
                model.moveSelection(1);
                return true;
            }
            if (key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER) {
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
        }

        if (key == InputConstants.KEY_SPACE
                || (!model.hasOptions() && (key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER))) {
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
        if (optionSubmitted || !option.enabled()) {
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
                this.showingQuestReminder = false;
                this.previewingQuestOffer = false;
                refreshDialogueText();
            }
            case INFO -> {
                this.showingInfoDialogue = true;
                this.showingShopClosedDialogue = false;
                this.showingQuestReminder = false;
                this.previewingQuestOffer = false;
                refreshDialogueText();
            }
            case QUEST_REMINDER -> {
                this.showingQuestReminder = true;
                this.showingInfoDialogue = false;
                this.showingShopClosedDialogue = false;
                this.previewingQuestOffer = false;
                refreshDialogueText();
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
                if (payload.hasQuestPreview() && !previewingQuestOffer) {
                    this.previewingQuestOffer = true;
                    this.showingInfoDialogue = false;
                    this.showingShopClosedDialogue = false;
                    this.showingQuestReminder = false;
                    refreshDialogueText();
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

    private record LayoutMetrics(
            int portraitX,
            int portraitSize,
            int boxX,
            int boxY,
            int dialogueWidth,
            int dialogueHeight,
            int textWrapWidth,
            int nameTagX,
            int nameTagY,
            int nameTagWidth
    ) {}

    private record OptionsLayout(
            int x,
            int topY,
            int width,
            int bottomY,
            List<NpcSelectionOption> visible
    ) {}
}
