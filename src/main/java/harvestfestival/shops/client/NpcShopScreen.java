package harvestfestival.shops.client;

import com.mojang.blaze3d.platform.InputConstants;
import harvestfestival.buildings.BlueprintItem;
import harvestfestival.calendar.Season;
import harvestfestival.calendar.WorldCalendar;
import harvestfestival.core.HfCore;
import harvestfestival.core.SizeableContract;
import harvestfestival.npcs.CloseNpcChatPayload;
import harvestfestival.shops.NpcShopLayout;
import harvestfestival.shops.NpcShopModel;
import harvestfestival.shops.NpcShopModel.Availability;
import harvestfestival.shops.NpcShopModel.FeedbackKind;
import harvestfestival.shops.NpcShopModel.Mode;
import harvestfestival.shops.NpcShopModel.OfferSubtitle;
import harvestfestival.shops.NpcShopModel.PurchaseFeedback;
import harvestfestival.shops.NpcShopModel.ScrollbarMetrics;
import harvestfestival.shops.NpcShopModel.ShopTheme;
import harvestfestival.shops.OpenShopPayload;
import harvestfestival.shops.PurchaseShopItemPayload;
import harvestfestival.shops.SellShopItemPayload;
import harvestfestival.shops.ShopOfferSnapshot;
import harvestfestival.shops.ShopOfferSnapshot.MaterialCost;
import harvestfestival.shops.ShopOfferSnapshot.OfferKind;
import harvestfestival.shops.ShopSellEntrySnapshot;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/** Dedicated themed shop screen using modular {@code shop/*} sprites, 3D shopkeeper portrait, and per-shop corners. */
public class NpcShopScreen extends Screen {
    private static final Identifier SPRITE_PANEL_WOOD = sprite("shop/panel_frame_wood");
    private static final Identifier SPRITE_PANEL_IRON = sprite("shop/panel_frame_iron");
    private static final Identifier SPRITE_TITLE_WOOD = sprite("shop/title_plaque_wood");
    private static final Identifier SPRITE_TITLE_IRON = sprite("shop/title_plaque_iron");
    private static final Identifier SPRITE_PORTRAIT_WOOD = sprite("shop/portrait_frame_wood");
    private static final Identifier SPRITE_PORTRAIT_IRON = sprite("shop/portrait_frame_iron");
    private static final Identifier SPRITE_DIALOGUE_BOX = sprite("shop/dialogue_box");
    private static final Identifier SPRITE_DIALOGUE_TAIL = sprite("shop/dialogue_tail");
    private static final Identifier SPRITE_COIN_SQUIRCLE = sprite("shop/coin_squircle");
    private static final Identifier SPRITE_COIN_ICON = sprite("shop/coin_icon");
    private static final Identifier SPRITE_LIST_CONTAINER = sprite("shop/shop_list_container");
    private static final Identifier SPRITE_ITEM_ROW = sprite("shop/item_row");
    private static final Identifier SPRITE_ITEM_ROW_HOVER = sprite("shop/item_row_hover");
    private static final Identifier SPRITE_ITEM_ROW_DISABLED = sprite("shop/item_row_disabled");
    private static final Identifier SPRITE_SCROLLBAR_TRACK = sprite("shop/scrollbar_track");
    private static final Identifier SPRITE_SCROLLBAR_THUMB = sprite("shop/scrollbar_thumb");
    private static final Identifier SPRITE_BTN_CLOSE = sprite("shop/btn_close");
    private static final Identifier SPRITE_BTN_CLOSE_HIGHLIGHT = sprite("shop/btn_close_highlighted");

    private static final int INK_PRIMARY = 0xFF3B2012;
    private static final int INK_BLUEPRINT = 0xFF6E420A;
    private static final int INK_DEMOLISH = 0xFF8C1D1D;
    private static final int INK_MUTED = 0xFF6B4E34;
    private static final int INK_DISABLED = 0xFF857566;
    private static final int INK_PRICE = 0xFF6E450B;
    private static final int INK_PRICE_BULK = 0xFF9C5400;
    private static final int INK_ERROR = 0xFFA82424;
    private static final int INK_POSITIVE = 0xFF1E6B2E;
    private static final int LIGHT_PLAQUE_TEXT = 0xFFFFF6E3;

    private OpenShopPayload payload;
    private final NpcShopModel model = new NpcShopModel();
    private final List<ShopButton> rowActionButtons = new ArrayList<>();
    private ShopButton buyTabButton;
    private ShopButton sellTabButton;
    private CloseButton closeButton;
    private ShopButton confirmDemolishButton;
    private ShopButton cancelDemolishButton;
    private boolean draggingScrollbar;

    public NpcShopScreen(OpenShopPayload payload) {
        super(Component.translatable(payload.shopNameKey()));
        this.payload = payload;
        this.model.initGreeting(payload.greetingKeys(), ThreadLocalRandom.current().nextInt());
        if (payload.canSell() && payload.startInSellMode()) {
            this.model.setMode(Mode.SELL, NpcShopModel.sellRowCount(payload));
        } else {
            this.model.syncOffers(payload.offers().size());
        }
    }

    public boolean isSameShop(int entityId, Identifier shopId) {
        return payload.entityId() == entityId && payload.shopId().equals(shopId);
    }

    public void updatePayload(OpenShopPayload updated) {
        OpenShopPayload previous = this.payload;
        this.payload = updated;
        this.model.onSnapshotRefreshed(previous, updated, activeVisibleRows());
        this.rebuildWidgets();
    }

    private int activeRowCount() {
        return model.mode() == Mode.SELL ? NpcShopModel.sellRowCount(payload) : payload.offers().size();
    }

    private int activeVisibleRows() {
        return this.height > 0
                ? NpcShopLayout.visibleRowsFor(this.height, payload.canSell())
                : NpcShopModel.VISIBLE_ROWS;
    }

    private ShopTheme activeTheme() {
        return NpcShopModel.themeForShop(payload.shopId());
    }

    @Override
    protected void setInitialFocus() {
        // Keep keyboard focus detached on init/rebuild so inactive tabs and buttons never show false hover.
    }

    @Override
    protected void init() {
        int count = activeRowCount();
        NpcShopLayout layout = computeLayout();
        model.syncOffers(count, layout.visibleRows());
        rowActionButtons.clear();
        buyTabButton = null;
        sellTabButton = null;
        confirmDemolishButton = null;
        cancelDemolishButton = null;
        draggingScrollbar = false;

        ShopTheme theme = activeTheme();
        boolean modalOpen = model.hasPendingDemolition();

        if (payload.canSell()) {
            buyTabButton = new ShopButton(
                    layout.tabsX(),
                    layout.tabsY(),
                    NpcShopLayout.TAB_BUTTON_WIDTH,
                    NpcShopLayout.TAB_BUTTON_HEIGHT,
                    Component.translatable("harvestfestival.shop.tab.buy"),
                    model.mode() == Mode.BUY ? ButtonStyle.TAB_SELECTED : ButtonStyle.TAB_UNSELECTED,
                    theme,
                    () -> switchMode(Mode.BUY));
            buyTabButton.active = !modalOpen;
            this.addRenderableWidget(buyTabButton);

            sellTabButton = new ShopButton(
                    layout.sellTabX(),
                    layout.tabsY(),
                    NpcShopLayout.TAB_BUTTON_WIDTH,
                    NpcShopLayout.TAB_BUTTON_HEIGHT,
                    Component.translatable("harvestfestival.shop.tab.sell"),
                    model.mode() == Mode.SELL ? ButtonStyle.TAB_SELECTED : ButtonStyle.TAB_UNSELECTED,
                    theme,
                    () -> switchMode(Mode.SELL));
            sellTabButton.active = !modalOpen;
            this.addRenderableWidget(sellTabButton);
        }

        int visibleEnd = Math.min(count, model.scrollOffset() + layout.visibleRows());
        for (int idx = model.scrollOffset(); idx < visibleEnd; idx++) {
            final int rowIndex = idx;
            int row = idx - model.scrollOffset();
            int rowY = layout.rowsY() + (row * NpcShopLayout.ROW_STRIDE);
            if (model.mode() == Mode.BUY) {
                ShopOfferSnapshot offer = payload.offers().get(idx);
                ShopButton btn = new ShopButton(
                        layout.actionX(),
                        rowY + 3,
                        NpcShopLayout.ACTION_BUTTON_WIDTH,
                        NpcShopLayout.ACTION_BUTTON_HEIGHT,
                        Component.translatable("harvestfestival.shop.button.buy"),
                        ButtonStyle.PRIMARY,
                        theme,
                        () -> {
                            if (model.hasSelection()) {
                                model.selectIndex(rowIndex, activeRowCount(), activeVisibleRows());
                            }
                            purchaseOffer(offer);
                        });
                btn.active = !modalOpen && NpcShopModel.canPurchase(offer, payload.playerGold());
                rowActionButtons.add(btn);
                this.addRenderableWidget(btn);
            } else {
                int demoCount = payload.demolishOffers().size();
                if (idx < demoCount) {
                    ShopOfferSnapshot demo = payload.demolishOffers().get(idx);
                    ShopButton btn = new ShopButton(
                            layout.actionX(),
                            rowY + 3,
                            NpcShopLayout.ACTION_BUTTON_WIDTH,
                            NpcShopLayout.ACTION_BUTTON_HEIGHT,
                            Component.translatable("harvestfestival.shop.button.demolish"),
                            ButtonStyle.DANGER,
                            theme,
                            () -> {
                                if (model.hasSelection()) {
                                    model.selectIndex(rowIndex, activeRowCount(), activeVisibleRows());
                                }
                                model.requestDemolitionConfirmation(demo);
                                this.rebuildWidgets();
                            });
                    btn.active = !modalOpen;
                    rowActionButtons.add(btn);
                    this.addRenderableWidget(btn);
                } else {
                    ShopSellEntrySnapshot entry = payload.sellEntries().get(idx - demoCount);
                    ShopButton btn = new ShopButton(
                            layout.actionX(),
                            rowY + 3,
                            NpcShopLayout.ACTION_BUTTON_WIDTH,
                            NpcShopLayout.ACTION_BUTTON_HEIGHT,
                            Component.translatable("harvestfestival.shop.button.sell"),
                            ButtonStyle.PRIMARY,
                            theme,
                            () -> {
                                if (model.hasSelection()) {
                                    model.selectIndex(rowIndex, activeRowCount(), activeVisibleRows());
                                }
                                sellEntry(entry);
                            });
                    btn.active = !modalOpen && NpcShopModel.canSell(entry);
                    rowActionButtons.add(btn);
                    this.addRenderableWidget(btn);
                }
            }
        }

        // Added via addWidget so it renders strictly above corner decorations and the title plaque.
        closeButton = new CloseButton(layout.closeX(), layout.closeY(), this::onClose);
        closeButton.active = !modalOpen;
        this.addWidget(closeButton);

        if (modalOpen) {
            int modalW = 278;
            int modalH = 132;
            int modalX = (this.width - modalW) / 2;
            int modalY = (this.height - modalH) / 2;
            cancelDemolishButton = new ShopButton(
                    modalX + 14,
                    modalY + modalH - 30,
                    92,
                    20,
                    Component.translatable("harvestfestival.shop.demolish.cancel"),
                    ButtonStyle.PRIMARY,
                    theme,
                    () -> {
                        model.cancelDemolitionConfirmation();
                        this.rebuildWidgets();
                    });
            confirmDemolishButton = new ShopButton(
                    modalX + modalW - 122,
                    modalY + modalH - 30,
                    108,
                    20,
                    Component.translatable("harvestfestival.shop.demolish.confirm"),
                    ButtonStyle.DANGER,
                    theme,
                    this::confirmDemolition);
            this.addWidget(cancelDemolishButton);
            this.addWidget(confirmDemolishButton);
        }
    }

    @Override
    public void tick() {
        super.tick();
        model.tickFeedback();
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) {
            Entity entity = mc.level.getEntity(payload.entityId());
            if (entity == null || !entity.isAlive()) {
                this.onClose();
            }
        }
    }

    private void switchMode(Mode target) {
        int nextSize = target == Mode.SELL ? NpcShopModel.sellRowCount(payload) : payload.offers().size();
        if (model.setMode(target, nextSize, activeVisibleRows())) {
            this.rebuildWidgets();
        }
    }

    private void purchaseOffer(ShopOfferSnapshot offer) {
        boolean shiftDown = Minecraft.getInstance().hasShiftDown();
        int quantity = NpcShopModel.computePurchaseQuantity(offer, payload.playerGold(), shiftDown);
        if (quantity <= 0) {
            return;
        }
        model.recordPurchaseAttempt(offer.listingId(), quantity);
        ClientPacketDistributor.sendToServer(new PurchaseShopItemPayload(
                payload.entityId(),
                payload.shopId(),
                offer.listingId(),
                quantity));
    }

    private void sellEntry(ShopSellEntrySnapshot entry) {
        boolean shiftDown = Minecraft.getInstance().hasShiftDown();
        int quantity = NpcShopModel.computeSellQuantity(entry, shiftDown);
        if (quantity <= 0) {
            return;
        }
        long expectedGain = NpcShopModel.totalSellGain(entry, quantity);
        model.recordSaleAttempt(entry.entryId(), quantity, expectedGain);
        ClientPacketDistributor.sendToServer(new SellShopItemPayload(
                payload.entityId(),
                payload.shopId(),
                entry.entryId(),
                quantity));
    }

    private void confirmDemolition() {
        Optional<ShopOfferSnapshot> opt = model.consumeDemolitionConfirmation();
        if (opt.isEmpty()) {
            this.rebuildWidgets();
            return;
        }
        ShopOfferSnapshot offer = opt.get();
        model.recordDemolitionAttempt(offer.listingId(), offer.refund());
        ClientPacketDistributor.sendToServer(new PurchaseShopItemPayload(
                payload.entityId(),
                payload.shopId(),
                offer.listingId(),
                1));
        this.rebuildWidgets();
    }

    private void scrollBy(int delta) {
        if (model.scroll(delta, activeRowCount(), activeVisibleRows())) {
            this.rebuildWidgets();
        }
    }

    private void scrollToOffset(int targetOffset) {
        int delta = targetOffset - model.scrollOffset();
        if (delta != 0) {
            scrollBy(delta);
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (model.hasPendingDemolition()) {
            return true;
        }
        if (scrollY > 0.0D) {
            scrollBy(-1);
            return true;
        }
        if (scrollY < 0.0D) {
            scrollBy(1);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) {
            return true;
        }
        if (model.hasPendingDemolition()) {
            return true;
        }
        if (event.button() == 0) {
            NpcShopLayout layout = computeLayout();
            double mx = event.x();
            double my = event.y();
            int count = activeRowCount();

            if (mx >= layout.rowsX() && mx < layout.actionX() - 2
                    && my >= layout.rowsY() && my < layout.rowsY() + layout.listInnerHeight()) {
                int relY = (int) (my - layout.rowsY());
                int row = relY / NpcShopLayout.ROW_STRIDE;
                int withinRow = relY % NpcShopLayout.ROW_STRIDE;
                int idx = model.scrollOffset() + row;
                if (withinRow < NpcShopLayout.ROW_HEIGHT && idx >= 0 && idx < count) {
                    if (model.selectIndex(idx, count, layout.visibleRows())) {
                        this.rebuildWidgets();
                    }
                    return true;
                }
            }

            if (count > layout.visibleRows()
                    && mx >= layout.scrollX() && mx < layout.scrollX() + NpcShopLayout.SCROLLBAR_WIDTH
                    && my >= layout.trackY() && my < layout.trackY() + layout.trackHeight()) {
                ScrollbarMetrics metrics = NpcShopModel.computeScrollbar(
                        layout.trackY(), layout.trackHeight(),
                        count, layout.visibleRows(), model.scrollOffset());
                if (my >= metrics.thumbY() && my < metrics.thumbY() + metrics.thumbHeight()) {
                    draggingScrollbar = true;
                    return true;
                }
                int direction = my < metrics.thumbY() ? -1 : 1;
                if (model.pageScroll(direction, count, layout.visibleRows())) {
                    this.rebuildWidgets();
                }
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (draggingScrollbar && event.button() == 0 && !model.hasPendingDemolition()) {
            NpcShopLayout layout = computeLayout();
            int count = activeRowCount();
            if (count > layout.visibleRows()) {
                int target = NpcShopModel.scrollOffsetForThumbDrag(
                        layout.trackY(), layout.trackHeight(), count, layout.visibleRows(), event.y());
                scrollToOffset(target);
            }
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (draggingScrollbar && event.button() == 0) {
            draggingScrollbar = false;
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        if (model.hasPendingDemolition()) {
            if (key == InputConstants.KEY_ESCAPE) {
                model.cancelDemolitionConfirmation();
                this.rebuildWidgets();
                return true;
            }
            if (key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER) {
                confirmDemolition();
                return true;
            }
            return true;
        }

        int count = activeRowCount();
        int visibleRows = activeVisibleRows();
        if (key == InputConstants.KEY_ESCAPE) {
            this.onClose();
            return true;
        }
        if (key == InputConstants.KEY_TAB) {
            if (payload.canSell()
                    && model.toggleMode(true, payload.offers().size(), NpcShopModel.sellRowCount(payload), visibleRows)) {
                this.rebuildWidgets();
            }
            return true;
        }
        if (count > 0) {
            if (key == InputConstants.KEY_W || key == InputConstants.KEY_UP) {
                if (model.moveSelection(-1, count, visibleRows)) {
                    this.rebuildWidgets();
                }
                return true;
            }
            if (key == InputConstants.KEY_S || key == InputConstants.KEY_DOWN) {
                if (model.moveSelection(1, count, visibleRows)) {
                    this.rebuildWidgets();
                }
                return true;
            }
            if (key == InputConstants.KEY_PAGEUP) {
                if (model.pageScroll(-1, count, visibleRows)) {
                    this.rebuildWidgets();
                }
                return true;
            }
            if (key == InputConstants.KEY_PAGEDOWN) {
                if (model.pageScroll(1, count, visibleRows)) {
                    this.rebuildWidgets();
                }
                return true;
            }
            if (key == InputConstants.KEY_HOME) {
                if (model.selectFirst(count, visibleRows)) {
                    this.rebuildWidgets();
                }
                return true;
            }
            if (key == InputConstants.KEY_END) {
                if (model.selectLast(count, visibleRows)) {
                    this.rebuildWidgets();
                }
                return true;
            }
            if (key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER || key == InputConstants.KEY_SPACE) {
                int idx = model.selectedIndex();
                if (idx >= 0 && idx < count) {
                    activateRow(idx);
                }
                return true;
            }
        }
        return super.keyPressed(event);
    }

    private void activateRow(int idx) {
        if (model.mode() == Mode.BUY) {
            purchaseOffer(payload.offers().get(idx));
            return;
        }
        int demoCount = payload.demolishOffers().size();
        if (idx < demoCount) {
            model.requestDemolitionConfirmation(payload.demolishOffers().get(idx));
            this.rebuildWidgets();
        } else {
            sellEntry(payload.sellEntries().get(idx - demoCount));
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void removed() {
        super.removed();
        draggingScrollbar = false;
        ClientPacketDistributor.sendToServer(new CloseNpcChatPayload(payload.entityId()));
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, this.width, this.height, 0x55120B06);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        NpcShopLayout layout = computeLayout();
        ShopTheme theme = activeTheme();
        boolean shiftDown = Minecraft.getInstance().hasShiftDown();
        int count = activeRowCount();
        boolean modalOpen = model.hasPendingDemolition();
        PurchaseFeedback feedback = model.activeFeedback();

        // 1. Main themed frame (wood or iron)
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, panelFrameSprite(theme),
                layout.panelX(), layout.panelY(), layout.panelW(), layout.panelH());

        // 2. Shopkeeper 3D portrait inside themed portrait frame
        renderShopkeeperPortrait(graphics, layout, theme, mouseX, mouseY);

        // 3. Speech bubble + tail pointing to the shopkeeper portrait (greeting / feedback + Shift hint)
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SPRITE_DIALOGUE_BOX,
                layout.dialogueX(), layout.dialogueY(), layout.dialogueW(), layout.dialogueH());
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SPRITE_DIALOGUE_TAIL,
                layout.dialogueTailX(), layout.dialogueTailY(),
                NpcShopLayout.DIALOGUE_TAIL_WIDTH, NpcShopLayout.DIALOGUE_TAIL_HEIGHT);

        int bubbleTextX = layout.dialogueX() + 8;
        int bubbleRight = layout.dialogueX() + layout.dialogueW() - 8;
        int bubbleMaxW = Math.max(24, layout.dialogueW() - 16);
        if (feedback != null) {
            Component banner = buildFeedbackBanner(feedback);
            graphics.text(this.font, clipToWidth(banner.getString(), bubbleMaxW),
                    bubbleTextX, layout.dialogueLine1Y(), INK_POSITIVE, false);
        } else {
            String greeting = Component.translatable(model.activeGreetingKey()).getString();
            graphics.text(this.font, clipToWidth(greeting, bubbleMaxW),
                    bubbleTextX, layout.dialogueLine1Y(), INK_PRIMARY, false);
        }
        String shiftHint = Component.translatable(model.mode() == Mode.SELL
                ? "harvestfestival.shop.hint.shift_sell"
                : "harvestfestival.shop.hint.shift").getString();
        String clippedShift = clipToWidth(shiftHint, bubbleMaxW);
        int shiftX = bubbleRight - this.font.width(clippedShift);
        graphics.text(this.font, clippedShift,
                shiftX, layout.dialogueLine2Y(), shiftDown ? INK_PRICE_BULK : INK_MUTED, false);

        // 4. Gold balance squircle pill + coin icon (top right, left of X button)
        Component goldText = Component.translatable("harvestfestival.shop.price",
                NpcShopModel.formatGold(payload.playerGold()));
        int coinW = layout.goldPillWidth(this.font.width(goldText));
        int coinX = layout.goldPillX(coinW);
        int coinY = layout.goldPillY();
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SPRITE_COIN_SQUIRCLE,
                coinX, coinY, coinW, NpcShopLayout.GOLD_PILL_HEIGHT);
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SPRITE_COIN_ICON,
                coinX + 5, coinY + 3, NpcShopLayout.COIN_ICON_SIZE, NpcShopLayout.COIN_ICON_SIZE);
        int coinTextMaxW = Math.max(12, coinW - (5 + NpcShopLayout.COIN_ICON_SIZE + 4 + 7));
        graphics.text(this.font, clipToWidth(goldText.getString(), coinTextMaxW),
                coinX + 5 + NpcShopLayout.COIN_ICON_SIZE + 4, coinY + 5, 0xFFFFE27A, true);

        // 4b. Shopkeeper name label above the speech bubble (clipped against the gold pill)
        String npcName = resolveNpcName();
        if (!npcName.isEmpty()) {
            int labelW = layout.npcLabelWidth(this.font.width(npcName), coinW);
            if (labelW >= NpcShopLayout.NPC_LABEL_MIN_RENDER_WIDTH) {
                int labelX = layout.npcLabelX();
                int labelY = layout.npcLabelY();
                graphics.blitSprite(RenderPipelines.GUI_TEXTURED, titlePlaqueSprite(theme),
                        labelX, labelY, labelW, NpcShopLayout.NPC_LABEL_HEIGHT);
                String clippedNpcName = clipToWidth(npcName, Math.max(4, labelW - NpcShopLayout.NPC_LABEL_PADDING_X * 2));
                graphics.centeredText(this.font, clippedNpcName,
                        labelX + labelW / 2, labelY + (NpcShopLayout.NPC_LABEL_HEIGHT - this.font.lineHeight) / 2,
                        LIGHT_PLAQUE_TEXT);
            }
        }

        // 5. Recessed list container + themed scrollbar track/thumb
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SPRITE_LIST_CONTAINER,
                layout.listBoxX(), layout.listBoxY(), layout.listBoxW(), layout.listBoxH());

        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SPRITE_SCROLLBAR_TRACK,
                layout.scrollX(), layout.trackY(), NpcShopLayout.SCROLLBAR_WIDTH, layout.trackHeight());
        if (count > layout.visibleRows()) {
            ScrollbarMetrics metrics = NpcShopModel.computeScrollbar(
                    layout.trackY(), layout.trackHeight(),
                    count, layout.visibleRows(), model.scrollOffset());
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SPRITE_SCROLLBAR_THUMB,
                    layout.scrollX(), metrics.thumbY(), NpcShopLayout.SCROLLBAR_WIDTH, metrics.thumbHeight());
        }

        ItemStack pendingItemTooltip = ItemStack.EMPTY;
        List<Component> pendingCustomTooltip = List.of();

        if (count == 0) {
            Component emptyText = Component.translatable(model.mode() == Mode.SELL
                    ? "harvestfestival.shop.sell_empty"
                    : "harvestfestival.shop.empty");
            int textX = layout.rowsX() + (layout.rowWidth() - this.font.width(emptyText)) / 2;
            int textY = layout.rowsY() + (layout.listInnerHeight() - this.font.lineHeight) / 2;
            graphics.text(this.font, emptyText, textX, textY, INK_MUTED, false);
        } else {
            int visibleEnd = Math.min(count, model.scrollOffset() + layout.visibleRows());
            for (int idx = model.scrollOffset(); idx < visibleEnd; idx++) {
                int row = idx - model.scrollOffset();
                int rowY = layout.rowsY() + (row * NpcShopLayout.ROW_STRIDE);
                boolean selected = idx == model.selectedIndex();
                boolean hoveredRow = !modalOpen
                        && mouseX >= layout.rowsX() && mouseX < layout.rowsX() + layout.rowWidth()
                        && mouseY >= rowY && mouseY < rowY + NpcShopLayout.ROW_HEIGHT;
                boolean hoveredRowBody = hoveredRow && mouseX < layout.actionX() - 2;

                if (model.mode() == Mode.BUY) {
                    ShopOfferSnapshot offer = payload.offers().get(idx);
                    Availability availability = NpcShopModel.availability(offer, payload.playerGold());
                    boolean recentlyActed = feedback != null && feedback.kind() == FeedbackKind.BUY
                            && feedback.listingId().equals(offer.listingId());

                    renderRowBackground(graphics, layout, theme, rowY,
                            availability == Availability.AVAILABLE, false, selected, hoveredRow, recentlyActed);

                    ItemStack stack = resolveDisplayStack(offer);
                    int iconX = layout.rowsX() + 6;
                    int iconY = rowY + 3;
                    if (!stack.isEmpty()) {
                        graphics.item(stack, iconX, iconY);
                        graphics.itemDecorations(this.font, stack, iconX, iconY);
                    }

                    int previewQty = NpcShopModel.computePurchaseQuantity(offer, payload.playerGold(), shiftDown);
                    int displayedMultiplier = Math.max(1, previewQty);
                    boolean showBatch = shiftDown && previewQty > 1 && offer.kind() == OfferKind.ITEM;
                    long displayedCost = showBatch ? NpcShopModel.totalCost(offer, previewQty) : offer.cost();
                    boolean showFreeLabel = NpcShopModel.shouldDisplayFreeLabel(offer);
                    boolean showGoldPrice = displayedCost > 0L || showFreeLabel;

                    if (row < rowActionButtons.size()) {
                        ShopButton buyBtn = rowActionButtons.get(row);
                        buyBtn.setMessage(showBatch
                                ? Component.translatable("harvestfestival.shop.button.buy_bulk", previewQty)
                                : Component.translatable("harvestfestival.shop.button.buy"));
                        buyBtn.setStyle(showBatch ? ButtonStyle.BULK : ButtonStyle.PRIMARY);
                        if (!modalOpen && isPointInside(buyBtn, mouseX, mouseY)) {
                            pendingCustomTooltip = buildBuyTooltip(offer, availability, previewQty);
                        }
                    }

                    int rightCursor = layout.actionX() - 5;
                    if (showGoldPrice) {
                        Component costText = showFreeLabel
                                ? Component.translatable("harvestfestival.shop.free")
                                : Component.translatable("harvestfestival.shop.price", NpcShopModel.formatGold(displayedCost));
                        int costWidth = this.font.width(costText);
                        int coinReserve = showFreeLabel ? 0 : (NpcShopLayout.COIN_ICON_SIZE + 2);
                        int costX = rightCursor - costWidth - coinReserve;
                        int costColor = switch (availability) {
                            case OUT_OF_STOCK -> INK_DISABLED;
                            case INSUFFICIENT_GOLD -> INK_ERROR;
                            case INSUFFICIENT_MATERIALS -> INK_MUTED;
                            case AVAILABLE -> showFreeLabel
                                    ? INK_POSITIVE
                                    : (showBatch ? INK_PRICE_BULK : INK_PRICE);
                            case INSUFFICIENT_ITEMS -> INK_ERROR;
                        };
                        if (!showFreeLabel) {
                            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SPRITE_COIN_ICON,
                                    rightCursor - NpcShopLayout.COIN_ICON_SIZE, rowY + 5,
                                    NpcShopLayout.COIN_ICON_SIZE, NpcShopLayout.COIN_ICON_SIZE);
                        }
                        graphics.text(this.font, costText, costX, rowY + 7, costColor, false);
                        rightCursor = costX - 5;
                    }

                    if (offer.hasMaterials()) {
                        rightCursor = renderMaterialChips(graphics, offer.materials(), displayedMultiplier, rightCursor, rowY);
                    }

                    String rawName = resolveOfferName(offer, stack);
                    int nameX = iconX + 19;
                    int maxNameWidth = Math.max(24, rightCursor - nameX - 3);
                    String clippedName = clipToWidth(rawName, maxNameWidth);
                    int nameColor = availability == Availability.OUT_OF_STOCK ? INK_DISABLED
                            : (offer.isBlueprint() ? INK_BLUEPRINT : INK_PRIMARY);

                    OfferSubtitle subtitle = NpcShopModel.resolveOfferSubtitle(offer);
                    if (subtitle.isPresent()) {
                        graphics.text(this.font, clippedName, nameX, rowY + 3, nameColor, false);
                        String subText = formatOfferSubtitle(subtitle, maxNameWidth);
                        int subColor = subtitle.isError() ? INK_ERROR : INK_MUTED;
                        graphics.text(this.font, clipToWidth(subText, maxNameWidth),
                                nameX, rowY + 12, subColor, false);
                    } else {
                        graphics.text(this.font, clippedName, nameX, rowY + 7, nameColor, false);
                    }

                    if (hoveredRowBody) {
                        if (offer.hasMaterials() || offer.isBlueprint() || offer.isEntity() || !offer.tooltipKey().isEmpty()) {
                            pendingCustomTooltip = buildOfferRowTooltip(offer, stack, displayedMultiplier);
                        } else if (!stack.isEmpty()) {
                            pendingItemTooltip = stack;
                        }
                    }
                } else {
                    int demoCount = payload.demolishOffers().size();
                    if (idx < demoCount) {
                        ShopOfferSnapshot demo = payload.demolishOffers().get(idx);
                        boolean recentlyDemo = feedback != null && feedback.kind() == FeedbackKind.DEMOLISH
                                && feedback.listingId().equals(demo.listingId());

                        renderRowBackground(graphics, layout, theme, rowY,
                                true, true, selected, hoveredRow, recentlyDemo);

                        ItemStack stack = resolveDisplayStack(demo);
                        int iconX = layout.rowsX() + 6;
                        int iconY = rowY + 3;
                        if (!stack.isEmpty()) {
                            graphics.item(stack, iconX, iconY);
                        }

                        int refundRight = layout.actionX() - 5;
                        int refundX = refundRight;
                        if (demo.refund() > 0L) {
                            Component refundText = Component.literal("+" + NpcShopModel.formatGold(demo.refund()) + "G");
                            int refundW = this.font.width(refundText);
                            refundX = refundRight - refundW - NpcShopLayout.COIN_ICON_SIZE - 2;
                            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SPRITE_COIN_ICON,
                                    refundRight - NpcShopLayout.COIN_ICON_SIZE, rowY + 5,
                                    NpcShopLayout.COIN_ICON_SIZE, NpcShopLayout.COIN_ICON_SIZE);
                            graphics.text(this.font, refundText, refundX, rowY + 7, INK_POSITIVE, false);
                        }

                        Component buildingName = Component.translatable(demo.displayNameKey());
                        String demoTitle = Component.translatable("harvestfestival.structures.demolish", buildingName).getString();
                        int nameX = iconX + 19;
                        int maxNameWidth = Math.max(24, refundX - nameX - 4);
                        graphics.text(this.font, clipToWidth(demoTitle, maxNameWidth), nameX, rowY + 7, INK_DEMOLISH, false);

                        if (hoveredRow) {
                            pendingCustomTooltip = buildDemolitionTooltip(demo);
                        }
                    } else {
                        ShopSellEntrySnapshot entry = payload.sellEntries().get(idx - demoCount);
                        Availability availability = NpcShopModel.sellAvailability(entry);
                        boolean recentlySold = feedback != null && feedback.kind() == FeedbackKind.SELL
                                && feedback.listingId().equals(entry.entryId());

                        renderRowBackground(graphics, layout, theme, rowY,
                                availability == Availability.AVAILABLE, false, selected, hoveredRow, recentlySold);

                        ItemStack iconStack = resolveItemStack(entry.iconItemId(), 1);
                        int iconX = layout.rowsX() + 6;
                        int iconY = rowY + 3;
                        if (!iconStack.isEmpty()) {
                            graphics.item(iconStack, iconX, iconY);
                        }

                        int previewQty = NpcShopModel.computeSellQuantity(entry, shiftDown);
                        boolean showBatch = shiftDown && previewQty > 1;
                        long displayedGain = showBatch ? NpcShopModel.totalSellGain(entry, previewQty) : entry.unitPrice();

                        if (row < rowActionButtons.size()) {
                            ShopButton sellBtn = rowActionButtons.get(row);
                            sellBtn.setMessage(showBatch
                                    ? Component.translatable("harvestfestival.shop.button.sell_bulk", previewQty)
                                    : Component.translatable("harvestfestival.shop.button.sell"));
                            sellBtn.setStyle(showBatch ? ButtonStyle.BULK : ButtonStyle.PRIMARY);
                            if (!modalOpen && isPointInside(sellBtn, mouseX, mouseY)) {
                                pendingCustomTooltip = buildSellTooltip(entry, availability, previewQty);
                            }
                        }

                        Component priceText = Component.literal("+" + NpcShopModel.formatGold(displayedGain) + "G");
                        int priceW = this.font.width(priceText);
                        int priceRight = layout.actionX() - 5;
                        int priceX = priceRight - priceW - NpcShopLayout.COIN_ICON_SIZE - 2;
                        int priceColor = availability == Availability.AVAILABLE
                                ? (showBatch ? INK_PRICE_BULK : INK_POSITIVE)
                                : INK_DISABLED;
                        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SPRITE_COIN_ICON,
                                priceRight - NpcShopLayout.COIN_ICON_SIZE, rowY + 5,
                                NpcShopLayout.COIN_ICON_SIZE, NpcShopLayout.COIN_ICON_SIZE);
                        graphics.text(this.font, priceText, priceX, rowY + 7, priceColor, false);

                        String rawName = Component.translatable(entry.labelKey()).getString();
                        int nameX = iconX + 19;
                        int maxNameWidth = Math.max(24, priceX - nameX - 4);
                        int nameColor = availability == Availability.AVAILABLE ? INK_PRIMARY : INK_DISABLED;
                        graphics.text(this.font, clipToWidth(rawName, maxNameWidth), nameX, rowY + 3, nameColor, false);

                        Component subText = entry.hasStockLimit()
                                ? (entry.remainingStock() == 0
                                        ? Component.translatable("harvestfestival.shop.out_of_stock")
                                        : Component.translatable("harvestfestival.shop.owned_stock", entry.ownedCount(), entry.remainingStock()))
                                : Component.translatable("harvestfestival.shop.owned", entry.ownedCount());
                        int subColor = entry.remainingStock() == 0 ? INK_ERROR : INK_MUTED;
                        graphics.text(this.font, clipToWidth(subText.getString(), maxNameWidth),
                                nameX, rowY + 12, subColor, false);

                        if (hoveredRowBody && !iconStack.isEmpty()) {
                            pendingItemTooltip = iconStack;
                        }
                    }
                }
            }
        }

        // 6. Tabs and row action buttons
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);

        // 7. Per-shop or seasonal corner overlays
        renderCornerDecorations(graphics, layout, theme);

        // 8. Title plaque rendered above upper corner overlays
        String shopTitle = this.title.getString();
        int plaqueW = layout.titlePlaqueWidth(this.font.width(shopTitle));
        int plaqueX = layout.titlePlaqueX(plaqueW);
        int plaqueY = layout.titlePlaqueY();
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, titlePlaqueSprite(theme),
                plaqueX, plaqueY, plaqueW, NpcShopLayout.TITLE_PLAQUE_HEIGHT);
        graphics.centeredText(this.font, clipToWidth(shopTitle, plaqueW - 18),
                plaqueX + plaqueW / 2, plaqueY + 7, LIGHT_PLAQUE_TEXT);

        // 9. Close X button rendered strictly above corner decorations and plaque
        if (closeButton != null) {
            closeButton.extractRenderState(graphics, mouseX, mouseY, partialTick);
        }

        // 10. Demolition confirmation modal
        if (modalOpen) {
            renderDemolitionModal(graphics, model.pendingDemolitionOffer().orElseThrow(), theme, mouseX, mouseY, partialTick);
            return;
        }

        // 11. Tooltips
        if (!pendingCustomTooltip.isEmpty()) {
            graphics.setComponentTooltipForNextFrame(this.font, pendingCustomTooltip, mouseX, mouseY);
        } else if (!pendingItemTooltip.isEmpty()) {
            graphics.setTooltipForNextFrame(this.font, pendingItemTooltip, mouseX, mouseY);
        }
    }

    private void renderRowBackground(
            GuiGraphicsExtractor graphics, NpcShopLayout layout, ShopTheme theme, int rowY,
            boolean available, boolean demolition, boolean selected, boolean hovered, boolean recentlyActed) {
        int rx = layout.rowsX();
        int rw = layout.rowWidth();
        int rh = NpcShopLayout.ROW_HEIGHT;

        Identifier rowSprite = !available
                ? SPRITE_ITEM_ROW_DISABLED
                : (hovered ? SPRITE_ITEM_ROW_HOVER : SPRITE_ITEM_ROW);
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, rowSprite, rx, rowY, rw, rh);

        if (demolition) {
            if (recentlyActed) {
                graphics.fill(rx + 2, rowY + 2, rx + rw - 2, rowY + rh - 2, 0x3038A850);
            } else {
                graphics.fill(rx + 2, rowY + 2, rx + rw - 2, rowY + rh - 2, hovered ? 0x2AC83A3A : 0x20C43838);
            }
            if (!selected) {
                graphics.outline(rx + 1, rowY + 1, rw - 2, rh - 2, hovered ? 0xFFC83E3E : 0xFF9E3232);
            }
        } else if (recentlyActed) {
            graphics.fill(rx + 2, rowY + 2, rx + rw - 2, rowY + rh - 2, 0x3038A850);
        }

        if (selected) {
            boolean iron = theme.usesIronFrame();
            if (!demolition && available && !recentlyActed) {
                int overlay = iron
                        ? (hovered ? 0x183B5C82 : 0x223B5C82)
                        : (hovered ? 0x168A4B10 : 0x208A4B10);
                graphics.fill(rx + 2, rowY + 2, rx + rw - 2, rowY + rh - 2, overlay);
            }
            int borderColor = demolition ? 0xFFD49222 : (iron ? 0xFF3E6A96 : 0xFF9E5914);
            int barColor = demolition ? 0xFFD98E1A : (iron ? 0xFF3A6EA5 : 0xFFC97B16);
            int shineColor = demolition ? 0xFFFFD86B : (iron ? 0xFF7CB4E8 : 0xFFF5C954);
            graphics.outline(rx + 1, rowY + 1, rw - 2, rh - 2, borderColor);
            graphics.fill(rx + 1, rowY + 2, rx + 4, rowY + rh - 2, barColor);
            graphics.fill(rx + 2, rowY + 3, rx + 3, rowY + rh - 3, shineColor);
        }
    }

    private static boolean isPointInside(AbstractButton button, int mouseX, int mouseY) {
        return mouseX >= button.getX() && mouseX < button.getX() + button.getWidth()
                && mouseY >= button.getY() && mouseY < button.getY() + button.getHeight();
    }

    private static void drawBeveledButton(
            GuiGraphicsExtractor graphics, int x, int y, int w, int h,
            int outerBorder, int fill, int topBevel, int bottomBevel) {
        graphics.fill(x + 1, y + 1, x + w - 1, y + h - 1, fill);
        graphics.fill(x + 1, y + 1, x + w - 1, y + 2, topBevel);
        graphics.fill(x + 1, y + 2, x + 2, y + h - 1, topBevel);
        graphics.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, bottomBevel);
        graphics.fill(x + w - 2, y + 2, x + w - 1, y + h - 2, bottomBevel);
        graphics.outline(x, y, w, h, outerBorder);
    }

    private void renderShopkeeperPortrait(
            GuiGraphicsExtractor graphics, NpcShopLayout layout, ShopTheme theme, int mouseX, int mouseY) {
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, portraitFrameSprite(theme),
                layout.portraitX(), layout.portraitY(), layout.portraitW(), layout.portraitH());

        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null && mc.level.getEntity(payload.entityId()) instanceof LivingEntity living) {
            int x0 = layout.portraitX() + 4;
            int y0 = layout.portraitY() + 4;
            int x1 = layout.portraitX() + layout.portraitW() - 4;
            int y1 = layout.portraitY() + layout.portraitH() - 6;
            NpcShopLayout.PortraitFraming framing = layout.portraitFraming(living.isBaby());
            graphics.enableScissor(x0, y0, x1, y1);
            try {
                InventoryScreen.extractEntityInInventoryFollowsMouse(
                        graphics, x0, y0, x1, y1, framing.size(), framing.offsetY(), (float) mouseX, (float) mouseY, living);
            } finally {
                graphics.disableScissor();
            }
        }
    }

    private String resolveNpcName() {
        if (!payload.npcNameKey().isBlank()) {
            return Component.translatable(payload.npcNameKey()).getString();
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) {
            Entity entity = mc.level.getEntity(payload.entityId());
            if (entity != null) {
                return entity.getDisplayName().getString();
            }
        }
        return "";
    }

    private int renderMaterialChips(
            GuiGraphicsExtractor graphics, List<MaterialCost> materials, int multiplier, int rightCursor, int rowY) {
        int pillW = 20;
        int pillY = rowY + 2;
        int gap = 2;
        float scale = 0.75F;
        for (int m = materials.size() - 1; m >= 0; m--) {
            MaterialCost mat = materials.get(m);
            int requiredTotal = mat.requiredCount() * multiplier;
            String qtyStr = String.valueOf(requiredTotal);
            boolean ok = mat.ownedCount() >= requiredTotal;
            int bgColor = ok ? 0xFFE1F2DF : 0xFFF7DFDE;
            int borderColor = ok ? 0xFF3E8A4D : 0xFFB83E3E;
            ItemStack matStack = resolveItemStack(mat.iconItemId(), 1);

            int pillX = rightCursor - pillW;
            graphics.fill(pillX, pillY, pillX + pillW, pillY + 18, bgColor);
            graphics.outline(pillX, pillY, pillW, 18, borderColor);
            if (!matStack.isEmpty()) {
                graphics.item(matStack, pillX + 2, pillY + 1);
            }
            float textW = this.font.width(qtyStr) * scale;
            float textX = pillX + pillW - textW - 1.0F;
            float textY = pillY + 18 - (this.font.lineHeight * scale) - 0.5F;
            graphics.pose().pushMatrix();
            graphics.pose().translate(textX, textY);
            graphics.pose().scale(scale, scale);
            graphics.text(this.font, qtyStr, 0, 0, ok ? 0xFF88FF88 : 0xFFFF7A7A, true);
            graphics.pose().popMatrix();
            rightCursor = pillX - gap;
        }
        return rightCursor;
    }

    private void renderCornerDecorations(GuiGraphicsExtractor graphics, NpcShopLayout layout, ShopTheme theme) {
        if (theme.usesSeasonalCorners()) {
            Minecraft mc = Minecraft.getInstance();
            Season season = mc.level != null ? WorldCalendar.get(mc.level).season() : Season.SPRING;
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED,
                    sprite(theme.cornerSpritePath("corner_tl", season)),
                    layout.panelX() - 10, layout.panelY() - 12, 64, 48);
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED,
                    sprite(theme.cornerSpritePath("corner_tr", season)),
                    layout.panelX() + layout.panelW() - 54, layout.panelY() - 12, 64, 48);
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED,
                    sprite(theme.cornerSpritePath("corner_bl", season)),
                    layout.panelX() - 10, layout.panelY() + layout.panelH() - 34, 64, 44);
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED,
                    sprite(theme.cornerSpritePath("corner_br", season)),
                    layout.panelX() + layout.panelW() - 62, layout.panelY() + layout.panelH() - 38, 72, 48);
            return;
        }

        int tlH = switch (theme) {
            case BLACKSMITH -> 10;
            case CARPENTER -> 9;
            default -> 6;
        };
        int brH = switch (theme) {
            case BLACKSMITH -> 11;
            default -> 9;
        };
        int blH = switch (theme) {
            case BLACKSMITH -> 11;
            case CARPENTER -> 9;
            default -> 6;
        };
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED,
                sprite(theme.cornerSpritePath("corner_tl", null)),
                layout.panelX() - 2, layout.panelY() - 2, 16, tlH);
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED,
                sprite(theme.cornerSpritePath("corner_tr", null)),
                layout.panelX() + layout.panelW() - 14, layout.panelY() - 2, 16, tlH);
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED,
                sprite(theme.cornerSpritePath("corner_bl", null)),
                layout.panelX() - 2, layout.panelY() + layout.panelH() - blH + 2, 16, blH);
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED,
                sprite(theme.cornerSpritePath("corner_br", null)),
                layout.panelX() + layout.panelW() - 14, layout.panelY() + layout.panelH() - brH + 2, 16, brH);
    }

    private void renderDemolitionModal(
            GuiGraphicsExtractor graphics, ShopOfferSnapshot demo, ShopTheme theme,
            int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, this.width, this.height, 0xA8090404);
        int modalW = 278;
        int modalH = 132;
        int modalX = (this.width - modalW) / 2;
        int modalY = (this.height - modalH) / 2;

        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, panelFrameSprite(theme), modalX, modalY, modalW, modalH);
        graphics.fill(modalX + 8, modalY + 8, modalX + modalW - 8, modalY + modalH - 8, 0xFFF5DFDC);
        graphics.outline(modalX + 8, modalY + 8, modalW - 16, modalH - 16, 0xFFB53B3B);

        Component buildingName = Component.translatable(demo.displayNameKey());
        String titleStr = clipToWidth(
                Component.translatable("harvestfestival.shop.demolish.confirm_title", buildingName).getString(),
                modalW - 28);
        graphics.text(this.font, titleStr, modalX + 14, modalY + 15, INK_DEMOLISH, false);

        graphics.fill(modalX + 14, modalY + 28, modalX + modalW - 14, modalY + 29, 0xFFB53B3B);
        graphics.text(this.font, clipToWidth(Component.translatable("harvestfestival.structures.warning1").getString(), modalW - 28),
                modalX + 14, modalY + 36, INK_DEMOLISH, false);
        graphics.text(this.font, clipToWidth(Component.translatable("harvestfestival.structures.warning2").getString(), modalW - 28),
                modalX + 14, modalY + 49, INK_DEMOLISH, false);
        graphics.text(this.font, clipToWidth(Component.translatable("harvestfestival.structures.warning3").getString(), modalW - 28),
                modalX + 14, modalY + 62, INK_DEMOLISH, false);

        if (demo.refund() > 0L) {
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SPRITE_COIN_ICON,
                    modalX + 14, modalY + 80, NpcShopLayout.COIN_ICON_SIZE, NpcShopLayout.COIN_ICON_SIZE);
            String refundLine = Component.translatable("harvestfestival.shop.demolish.refund",
                    NpcShopModel.formatGold(demo.refund())).getString();
            graphics.text(this.font, clipToWidth(refundLine, modalW - 44),
                    modalX + 30, modalY + 82, INK_POSITIVE, false);
        }

        if (cancelDemolishButton != null) {
            cancelDemolishButton.extractRenderState(graphics, mouseX, mouseY, partialTick);
        }
        if (confirmDemolishButton != null) {
            confirmDemolishButton.extractRenderState(graphics, mouseX, mouseY, partialTick);
        }
    }

    private Component buildFeedbackBanner(PurchaseFeedback feedback) {
        return switch (feedback.kind()) {
            case BUY -> {
                ShopOfferSnapshot boughtOffer = findOfferByListingId(feedback.listingId());
                Component boughtName;
                if (boughtOffer != null) {
                    boughtName = Component.literal(resolveOfferName(boughtOffer, resolveDisplayStack(boughtOffer)));
                } else {
                    ItemStack boughtStack = findDisplayStackForListing(feedback.listingId());
                    boughtName = boughtStack.isEmpty()
                            ? Component.literal(feedback.listingId())
                            : boughtStack.getHoverName();
                }
                yield Component.translatable("harvestfestival.shop.purchased", feedback.quantity(), boughtName);
            }
            case SELL -> Component.translatable("harvestfestival.shop.sold",
                    feedback.quantity(), NpcShopModel.formatGold(feedback.goldDelta()));
            case DEMOLISH -> Component.translatable("harvestfestival.shop.demolished",
                    NpcShopModel.formatGold(feedback.goldDelta()));
        };
    }

    private List<Component> buildOfferRowTooltip(ShopOfferSnapshot offer, ItemStack stack, int multiplier) {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.literal(resolveOfferName(offer, stack))
                .withStyle(offer.isBlueprint() ? ChatFormatting.GOLD : ChatFormatting.WHITE));
        if (!offer.tooltipKey().isEmpty()) {
            lines.add(Component.translatable(offer.tooltipKey()).withStyle(ChatFormatting.GRAY));
        }
        if (offer.hasMaterials()) {
            lines.add(Component.translatable("harvestfestival.shop.tooltip.materials").withStyle(ChatFormatting.YELLOW));
            for (MaterialCost mat : offer.materials()) {
                int required = mat.requiredCount() * multiplier;
                boolean ok = mat.ownedCount() >= required;
                lines.add(Component.translatable("harvestfestival.shop.tooltip.material_line",
                                Component.translatable(mat.labelKey()),
                                mat.ownedCount(),
                                required)
                        .withStyle(ok ? ChatFormatting.GREEN : ChatFormatting.RED));
            }
        }
        return lines;
    }

    private List<Component> buildDemolitionTooltip(ShopOfferSnapshot demo) {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable("harvestfestival.structures.demolish",
                Component.translatable(demo.displayNameKey())).withStyle(ChatFormatting.RED));
        lines.add(Component.translatable("harvestfestival.structures.warning1").withStyle(ChatFormatting.RED));
        lines.add(Component.translatable("harvestfestival.structures.warning2").withStyle(ChatFormatting.RED));
        lines.add(Component.translatable("harvestfestival.structures.warning3").withStyle(ChatFormatting.RED));
        if (demo.refund() > 0L) {
            lines.add(Component.translatable("harvestfestival.shop.demolish.refund",
                    NpcShopModel.formatGold(demo.refund())).withStyle(ChatFormatting.GREEN));
        }
        return lines;
    }

    private List<Component> buildBuyTooltip(ShopOfferSnapshot offer, Availability availability, int qty) {
        return switch (availability) {
            case OUT_OF_STOCK -> List.of(Component.translatable("harvestfestival.shop.tooltip.out_of_stock")
                    .withStyle(ChatFormatting.RED));
            case INSUFFICIENT_GOLD -> List.of(Component.translatable("harvestfestival.shop.tooltip.insufficient_gold",
                    NpcShopModel.formatGold(offer.cost())).withStyle(ChatFormatting.RED));
            case INSUFFICIENT_MATERIALS -> {
                List<Component> lines = new ArrayList<>();
                lines.add(Component.translatable("harvestfestival.shop.tooltip.insufficient_materials")
                        .withStyle(ChatFormatting.RED));
                for (MaterialCost mat : offer.materials()) {
                    if (!mat.isSatisfied(1)) {
                        lines.add(Component.translatable("harvestfestival.shop.tooltip.material_line",
                                        Component.translatable(mat.labelKey()),
                                        mat.ownedCount(),
                                        mat.requiredCount())
                                .withStyle(ChatFormatting.RED));
                    }
                }
                yield lines;
            }
            case INSUFFICIENT_ITEMS -> List.of(Component.translatable("harvestfestival.shop.tooltip.insufficient_items")
                    .withStyle(ChatFormatting.RED));
            case AVAILABLE -> {
                long total = NpcShopModel.totalCost(offer, qty);
                if (total == 0L) {
                    if (offer.hasMaterials()) {
                        yield List.of(Component.translatable("harvestfestival.shop.tooltip.buy_materials", qty)
                                .withStyle(ChatFormatting.GREEN));
                    }
                    yield List.of(Component.translatable("harvestfestival.shop.tooltip.buy_free", qty)
                            .withStyle(ChatFormatting.GREEN));
                }
                yield List.of(Component.translatable("harvestfestival.shop.tooltip.buy",
                        qty, NpcShopModel.formatGold(total)).withStyle(ChatFormatting.GOLD));
            }
        };
    }

    private List<Component> buildSellTooltip(ShopSellEntrySnapshot entry, Availability availability, int qty) {
        return switch (availability) {
            case OUT_OF_STOCK -> List.of(Component.translatable("harvestfestival.shop.tooltip.out_of_stock")
                    .withStyle(ChatFormatting.RED));
            case INSUFFICIENT_ITEMS -> List.of(Component.translatable("harvestfestival.shop.tooltip.insufficient_items")
                    .withStyle(ChatFormatting.RED));
            default -> List.of(Component.translatable("harvestfestival.shop.tooltip.sell",
                    qty, NpcShopModel.formatGold(NpcShopModel.totalSellGain(entry, qty))).withStyle(ChatFormatting.GREEN));
        };
    }

    private String resolveOfferName(ShopOfferSnapshot offer, ItemStack stack) {
        if (!offer.displayNameKey().isEmpty()) {
            if (offer.isBlueprint()) {
                return Component.translatable("harvestfestival.structures.blueprint",
                        Component.translatable(offer.displayNameKey())).getString();
            }
            return Component.translatable(offer.displayNameKey()).getString();
        }
        return stack.isEmpty() ? offer.itemId().toString() : stack.getHoverName().getString();
    }

    private ShopOfferSnapshot findOfferByListingId(String listingId) {
        for (ShopOfferSnapshot offer : payload.offers()) {
            if (offer.listingId().equals(listingId)) {
                return offer;
            }
        }
        return null;
    }

    private ItemStack findDisplayStackForListing(String listingId) {
        for (ShopOfferSnapshot offer : payload.offers()) {
            if (offer.listingId().equals(listingId)) {
                return resolveDisplayStack(offer);
            }
        }
        return ItemStack.EMPTY;
    }

    private String formatOfferSubtitle(OfferSubtitle subtitle, int maxNameWidth) {
        return switch (subtitle.kind()) {
            case NONE -> "";
            case OUT_OF_STOCK -> Component.translatable("harvestfestival.shop.out_of_stock").getString();
            case STOCK_ONLY -> Component.translatable("harvestfestival.shop.stock", subtitle.remainingStock()).getString();
            case GROWTH_ONLY -> formatGrowthSubtitle(subtitle);
            case GROWTH_AND_STOCK -> {
                String stockText = Component.translatable("harvestfestival.shop.stock", subtitle.remainingStock()).getString();
                String combined = formatGrowthSubtitle(subtitle) + " • " + stockText;
                yield this.font.width(combined) <= maxNameWidth ? combined : stockText;
            }
        };
    }

    private static String formatGrowthSubtitle(OfferSubtitle subtitle) {
        return subtitle.growthDays() == 1
                ? Component.translatable("harvestfestival.shop.growth_day").getString()
                : Component.translatable("harvestfestival.shop.growth_days", subtitle.growthDays()).getString();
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

    private static ItemStack resolveDisplayStack(ShopOfferSnapshot offer) {
        if (offer.buildingId().isPresent() && (offer.isBlueprint() || offer.isDemolition())) {
            return BlueprintItem.createStack(offer.buildingId().get());
        }
        ItemStack stack = resolveItemStack(offer.itemId(), Math.max(1, offer.count()));
        if (!stack.isEmpty()) {
            offer.dyeColor().ifPresent(rgb -> stack.set(DataComponents.DYED_COLOR, new DyedItemColor(rgb)));
            offer.sizeableSize().ifPresent(size -> SizeableContract.withSize(stack, size));
        }
        return stack;
    }

    private static ItemStack resolveItemStack(Identifier itemId, int count) {
        Item item = BuiltInRegistries.ITEM.getOptional(itemId).orElse(Items.AIR);
        if (item == Items.AIR) {
            return ItemStack.EMPTY;
        }
        return new ItemStack(item, Math.max(1, count));
    }

    private static Identifier panelFrameSprite(ShopTheme theme) {
        return theme.usesIronFrame() ? SPRITE_PANEL_IRON : SPRITE_PANEL_WOOD;
    }

    private static Identifier titlePlaqueSprite(ShopTheme theme) {
        return theme.usesIronFrame() ? SPRITE_TITLE_IRON : SPRITE_TITLE_WOOD;
    }

    private static Identifier portraitFrameSprite(ShopTheme theme) {
        return theme.usesIronFrame() ? SPRITE_PORTRAIT_IRON : SPRITE_PORTRAIT_WOOD;
    }

    private static Identifier sprite(String path) {
        return Identifier.fromNamespaceAndPath(HfCore.MOD_ID, path);
    }

    private NpcShopLayout computeLayout() {
        return NpcShopLayout.compute(this.width, this.height, payload.canSell());
    }

    private enum ButtonStyle {
        PRIMARY,
        BULK,
        TAB_SELECTED,
        TAB_UNSELECTED,
        DANGER
    }

    private final class ShopButton extends AbstractButton {
        private ButtonStyle style;
        private final ShopTheme theme;
        private final Runnable onPressAction;

        ShopButton(
                int x, int y, int width, int height,
                Component message, ButtonStyle style, ShopTheme theme, Runnable onPressAction) {
            super(x, y, width, height, message);
            this.style = style;
            this.theme = theme;
            this.onPressAction = onPressAction;
        }

        void setStyle(ButtonStyle style) {
            this.style = style;
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            int x = this.getX();
            int y = this.getY();
            int w = this.getWidth();
            int h = this.getHeight();
            boolean hovered = this.active && this.isHovered();

            int textColor;
            boolean shadow;
            if (!this.active && style != ButtonStyle.TAB_SELECTED) {
                if (theme.usesIronFrame()) {
                    drawBeveledButton(graphics, x, y, w, h, 0xFF757B84, 0xFFB6BCC4, 0xFFC8CDD4, 0xFF9EA4AD);
                    textColor = 0xFF5F6670;
                } else {
                    drawBeveledButton(graphics, x, y, w, h, 0xFF9E9284, 0xFFCFC6B8, 0xFFDDD5C8, 0xFFB8AEA0);
                    textColor = 0xFF7D7165;
                }
                shadow = false;
            } else if (style == ButtonStyle.DANGER) {
                if (hovered) {
                    drawBeveledButton(graphics, x, y, w, h, 0xFF521616, 0xFFC23838, 0xFFF28282, 0xFF8A2222);
                    textColor = 0xFFFFFFFF;
                } else {
                    drawBeveledButton(graphics, x, y, w, h, 0xFF421212, 0xFF9E2B2B, 0xFFD45B5B, 0xFF6E1A1A);
                    textColor = 0xFFFFF3F3;
                }
                shadow = true;
            } else if (style == ButtonStyle.TAB_SELECTED) {
                graphics.blitSprite(RenderPipelines.GUI_TEXTURED, titlePlaqueSprite(theme), x, y, w, h);
                textColor = LIGHT_PLAQUE_TEXT;
                shadow = true;
            } else if (style == ButtonStyle.TAB_UNSELECTED) {
                graphics.blitSprite(RenderPipelines.GUI_TEXTURED,
                        hovered ? SPRITE_ITEM_ROW_HOVER : SPRITE_ITEM_ROW, x, y, w, h);
                textColor = hovered ? INK_PRIMARY : 0xFF5A3921;
                shadow = false;
            } else if (style == ButtonStyle.BULK) {
                if (hovered) {
                    drawBeveledButton(graphics, x, y, w, h, 0xFF6E4308, 0xFFE09E22, 0xFFFFE082, 0xFFA86D0E);
                    textColor = 0xFFFFFFFF;
                } else {
                    drawBeveledButton(graphics, x, y, w, h, 0xFF5C3606, 0xFFC98718, 0xFFF5C856, 0xFF945E0B);
                    textColor = 0xFFFFFBE6;
                }
                shadow = true;
            } else {
                if (theme.usesIronFrame()) {
                    if (hovered) {
                        drawBeveledButton(graphics, x, y, w, h, 0xFF2A3647, 0xFF687B96, 0xFF9EB3D0, 0xFF455469);
                        textColor = 0xFFFFFFFF;
                    } else {
                        drawBeveledButton(graphics, x, y, w, h, 0xFF232933, 0xFF4E5B6E, 0xFF7989A1, 0xFF353E4D);
                        textColor = 0xFFF2F6FC;
                    }
                } else {
                    if (hovered) {
                        drawBeveledButton(graphics, x, y, w, h, 0xFF5C3312, 0xFFC27A38, 0xFFE8AD66, 0xFF8C5120);
                        textColor = 0xFFFFFFFF;
                    } else {
                        drawBeveledButton(graphics, x, y, w, h, 0xFF4A2810, 0xFF9C5E2D, 0xFFC4864D, 0xFF703E1A);
                        textColor = 0xFFFFF8EA;
                    }
                }
                shadow = true;
            }

            String text = clipToWidth(this.getMessage().getString(), Math.max(8, w - 6));
            int textX = x + (w - NpcShopScreen.this.font.width(text)) / 2;
            int textY = y + (h - NpcShopScreen.this.font.lineHeight) / 2;
            graphics.text(NpcShopScreen.this.font, text, textX, textY, textColor, shadow);
        }

        @Override
        public void onPress(InputWithModifiers input) {
            if (this.active && this.onPressAction != null) {
                this.onPressAction.run();
                NpcShopScreen.this.clearFocus();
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
            super(x, y, NpcShopLayout.CLOSE_BUTTON_SIZE, NpcShopLayout.CLOSE_BUTTON_SIZE,
                    Component.translatable("harvestfestival.shop.button.close"));
            this.onPressAction = onPressAction;
        }

        @Override
        protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            Identifier sprite = this.active && this.isHovered()
                    ? SPRITE_BTN_CLOSE_HIGHLIGHT
                    : SPRITE_BTN_CLOSE;
            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, sprite, this.getX(), this.getY(),
                    NpcShopLayout.CLOSE_BUTTON_SIZE, NpcShopLayout.CLOSE_BUTTON_SIZE);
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
