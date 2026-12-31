package harvestfestival.shops.client;

import com.mojang.blaze3d.platform.InputConstants;
import harvestfestival.buildings.BlueprintItem;
import harvestfestival.core.HfCore;
import harvestfestival.core.SizeableContract;
import harvestfestival.npcs.CloseNpcChatPayload;
import harvestfestival.shops.NpcShopModel;
import harvestfestival.shops.NpcShopModel.Availability;
import harvestfestival.shops.NpcShopModel.FeedbackKind;
import harvestfestival.shops.NpcShopModel.Mode;
import harvestfestival.shops.NpcShopModel.PurchaseFeedback;
import harvestfestival.shops.NpcShopModel.ScrollbarMetrics;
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
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/** Rustic oak-themed shop screen matching {@code NpcChatScreen}, supporting tags, blueprints, demolition, and selling. */
public class NpcShopScreen extends Screen {
    private static final Identifier ELEMENTS_TEXTURE =
            Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "textures/gui/gui_elements.png");
    private static final Identifier SPRITE_PANEL =
            Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "npc_chat/dialogue_box");
    private static final Identifier SPRITE_NAME_TAG =
            Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "npc_chat/name_tag");
    private static final Identifier SPRITE_FOOTER_BAR =
            Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "npc_chat/footer_bar");
    private static final Identifier SPRITE_BUTTON_NORMAL =
            Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "npc_chat/option_normal");
    private static final Identifier SPRITE_BUTTON_HOVER =
            Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "npc_chat/option_hover");
    private static final Identifier SPRITE_BUTTON_DISABLED =
            Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "npc_chat/option_disabled");
    private static final Identifier SPRITE_ARROW =
            Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "npc_chat/option_arrow");

    private static final int ELEMENTS_SIZE = 256;
    private static final int COIN_U = 244;
    private static final int COIN_V = 0;
    private static final int COIN_SIZE = 12;

    private static final int PANEL_WIDTH = 376;
    private static final int PANEL_HEIGHT = 250;
    private static final int NAME_TAG_HEIGHT = 20;
    private static final int TOP_BAR_HEIGHT = 28;
    private static final int FOOTER_HEIGHT = 34;
    private static final int ROW_HEIGHT = 28;
    private static final int LIST_HEIGHT = NpcShopModel.VISIBLE_ROWS * ROW_HEIGHT;
    private static final int SCROLL_COL_WIDTH = 18;
    private static final int ACTION_BUTTON_WIDTH = 60;
    private static final int CLOSE_BUTTON_WIDTH = 62;
    private static final int TAB_BUTTON_WIDTH = 74;

    private OpenShopPayload payload;
    private final NpcShopModel model = new NpcShopModel();
    private final List<WoodenButton> rowActionButtons = new ArrayList<>();
    private WoodenButton buyTabButton;
    private WoodenButton sellTabButton;
    private WoodenButton upButton;
    private WoodenButton downButton;
    private WoodenButton closeButton;
    private WoodenButton confirmDemolishButton;
    private WoodenButton cancelDemolishButton;

    public NpcShopScreen(OpenShopPayload payload) {
        super(Component.translatable(payload.shopNameKey()));
        this.payload = payload;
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
        this.model.onSnapshotRefreshed(previous, updated);
        this.rebuildWidgets();
    }

    private int activeRowCount() {
        return model.mode() == Mode.SELL ? NpcShopModel.sellRowCount(payload) : payload.offers().size();
    }

    @Override
    protected void init() {
        int count = activeRowCount();
        model.syncOffers(count);
        rowActionButtons.clear();
        buyTabButton = null;
        sellTabButton = null;
        confirmDemolishButton = null;
        cancelDemolishButton = null;

        Layout layout = computeLayout();
        boolean modalOpen = model.hasPendingDemolition();

        if (payload.canSell()) {
            buyTabButton = new WoodenButton(
                    layout.panelX() + 12,
                    layout.panelY() + 12,
                    TAB_BUTTON_WIDTH,
                    18,
                    Component.translatable("harvestfestival.shop.tab.buy"),
                    model.mode() == Mode.BUY ? ButtonStyle.TAB_SELECTED : ButtonStyle.TAB_UNSELECTED,
                    () -> switchMode(Mode.BUY));
            buyTabButton.active = !modalOpen;
            this.addRenderableWidget(buyTabButton);

            sellTabButton = new WoodenButton(
                    layout.panelX() + 12 + TAB_BUTTON_WIDTH + 4,
                    layout.panelY() + 12,
                    TAB_BUTTON_WIDTH,
                    18,
                    Component.translatable("harvestfestival.shop.tab.sell"),
                    model.mode() == Mode.SELL ? ButtonStyle.TAB_SELECTED : ButtonStyle.TAB_UNSELECTED,
                    () -> switchMode(Mode.SELL));
            sellTabButton.active = !modalOpen;
            this.addRenderableWidget(sellTabButton);
        }

        upButton = new WoodenButton(
                layout.scrollX(),
                layout.listY(),
                SCROLL_COL_WIDTH,
                16,
                Component.literal("▲"),
                ButtonStyle.OAK,
                () -> scrollBy(-1));
        upButton.active = !modalOpen && model.scrollOffset() > 0;
        this.addRenderableWidget(upButton);

        downButton = new WoodenButton(
                layout.scrollX(),
                layout.listY() + LIST_HEIGHT - 16,
                SCROLL_COL_WIDTH,
                16,
                Component.literal("▼"),
                ButtonStyle.OAK,
                () -> scrollBy(1));
        downButton.active = !modalOpen && model.scrollOffset() < NpcShopModel.maxScrollOffset(count);
        this.addRenderableWidget(downButton);

        int visibleEnd = Math.min(count, model.scrollOffset() + NpcShopModel.VISIBLE_ROWS);
        for (int idx = model.scrollOffset(); idx < visibleEnd; idx++) {
            final int rowIndex = idx;
            int row = idx - model.scrollOffset();
            int rowY = layout.listY() + (row * ROW_HEIGHT);
            if (model.mode() == Mode.BUY) {
                ShopOfferSnapshot offer = payload.offers().get(idx);
                WoodenButton btn = new WoodenButton(
                        layout.actionX(),
                        rowY + 5,
                        ACTION_BUTTON_WIDTH,
                        18,
                        Component.translatable("harvestfestival.shop.button.buy"),
                        ButtonStyle.OAK,
                        () -> {
                            model.selectIndex(rowIndex, activeRowCount());
                            purchaseOffer(offer);
                        });
                btn.active = !modalOpen && NpcShopModel.canPurchase(offer, payload.playerGold());
                rowActionButtons.add(btn);
                this.addRenderableWidget(btn);
            } else {
                int demoCount = payload.demolishOffers().size();
                if (idx < demoCount) {
                    ShopOfferSnapshot demo = payload.demolishOffers().get(idx);
                    WoodenButton btn = new WoodenButton(
                            layout.actionX(),
                            rowY + 5,
                            ACTION_BUTTON_WIDTH,
                            18,
                            Component.translatable("harvestfestival.shop.button.demolish"),
                            ButtonStyle.DANGER,
                            () -> {
                                model.selectIndex(rowIndex, activeRowCount());
                                model.requestDemolitionConfirmation(demo);
                                this.rebuildWidgets();
                            });
                    btn.active = !modalOpen;
                    rowActionButtons.add(btn);
                    this.addRenderableWidget(btn);
                } else {
                    ShopSellEntrySnapshot entry = payload.sellEntries().get(idx - demoCount);
                    WoodenButton btn = new WoodenButton(
                            layout.actionX(),
                            rowY + 5,
                            ACTION_BUTTON_WIDTH,
                            18,
                            Component.translatable("harvestfestival.shop.button.sell"),
                            ButtonStyle.OAK,
                            () -> {
                                model.selectIndex(rowIndex, activeRowCount());
                                sellEntry(entry);
                            });
                    btn.active = !modalOpen && NpcShopModel.canSell(entry);
                    rowActionButtons.add(btn);
                    this.addRenderableWidget(btn);
                }
            }
        }

        closeButton = new WoodenButton(
                layout.panelX() + PANEL_WIDTH - CLOSE_BUTTON_WIDTH - 12,
                layout.panelY() + PANEL_HEIGHT - 27,
                CLOSE_BUTTON_WIDTH,
                19,
                Component.translatable("harvestfestival.shop.button.close"),
                ButtonStyle.OAK,
                this::onClose);
        closeButton.active = !modalOpen;
        this.addRenderableWidget(closeButton);

        if (modalOpen) {
            int modalW = 278;
            int modalH = 132;
            int modalX = (this.width - modalW) / 2;
            int modalY = (this.height - modalH) / 2;
            cancelDemolishButton = new WoodenButton(
                    modalX + 14,
                    modalY + modalH - 30,
                    92,
                    20,
                    Component.translatable("harvestfestival.shop.demolish.cancel"),
                    ButtonStyle.OAK,
                    () -> {
                        model.cancelDemolitionConfirmation();
                        this.rebuildWidgets();
                    });
            confirmDemolishButton = new WoodenButton(
                    modalX + modalW - 122,
                    modalY + modalH - 30,
                    108,
                    20,
                    Component.translatable("harvestfestival.shop.demolish.confirm"),
                    ButtonStyle.DANGER,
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
        if (model.setMode(target, nextSize)) {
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
        if (model.scroll(delta, activeRowCount())) {
            this.rebuildWidgets();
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
            Layout layout = computeLayout();
            double mx = event.x();
            double my = event.y();
            int count = activeRowCount();

            if (mx >= layout.listX() && mx < layout.actionX() - 4
                    && my >= layout.listY() && my < layout.listY() + LIST_HEIGHT) {
                int row = (int) ((my - layout.listY()) / ROW_HEIGHT);
                int idx = model.scrollOffset() + row;
                if (idx >= 0 && idx < count) {
                    if (model.selectIndex(idx, count)) {
                        this.rebuildWidgets();
                    }
                    return true;
                }
            }

            if (count > NpcShopModel.VISIBLE_ROWS
                    && mx >= layout.scrollX() && mx < layout.scrollX() + SCROLL_COL_WIDTH
                    && my >= layout.trackY() && my < layout.trackY() + layout.trackHeight()) {
                ScrollbarMetrics metrics = NpcShopModel.computeScrollbar(
                        layout.trackY(), layout.trackHeight(),
                        count, NpcShopModel.VISIBLE_ROWS, model.scrollOffset());
                int direction = my < metrics.thumbY() ? -1 : (my >= metrics.thumbY() + metrics.thumbHeight() ? 1 : 0);
                if (direction != 0 && model.pageScroll(direction, count)) {
                    this.rebuildWidgets();
                }
                return true;
            }
        }
        return false;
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
        if (key == InputConstants.KEY_ESCAPE) {
            this.onClose();
            return true;
        }
        if (key == InputConstants.KEY_TAB && payload.canSell()) {
            if (model.toggleMode(true, payload.offers().size(), NpcShopModel.sellRowCount(payload))) {
                this.rebuildWidgets();
            }
            return true;
        }
        if (count > 0) {
            if (key == InputConstants.KEY_W || key == InputConstants.KEY_UP) {
                if (model.moveSelection(-1, count)) {
                    this.rebuildWidgets();
                }
                return true;
            }
            if (key == InputConstants.KEY_S || key == InputConstants.KEY_DOWN) {
                if (model.moveSelection(1, count)) {
                    this.rebuildWidgets();
                }
                return true;
            }
            if (key == InputConstants.KEY_PAGEUP) {
                if (model.pageScroll(-1, count)) {
                    this.rebuildWidgets();
                }
                return true;
            }
            if (key == InputConstants.KEY_PAGEDOWN) {
                if (model.pageScroll(1, count)) {
                    this.rebuildWidgets();
                }
                return true;
            }
            if (key == InputConstants.KEY_HOME) {
                if (model.selectFirst(count)) {
                    this.rebuildWidgets();
                }
                return true;
            }
            if (key == InputConstants.KEY_END) {
                if (model.selectLast(count)) {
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
        ClientPacketDistributor.sendToServer(new CloseNpcChatPayload(payload.entityId()));
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, this.width, this.height, 0x66120B06);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        Layout layout = computeLayout();
        boolean shiftDown = Minecraft.getInstance().hasShiftDown();
        int count = activeRowCount();
        boolean modalOpen = model.hasPendingDemolition();

        // 1. Main rustic oak panel + subtle walnut backdrop
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SPRITE_PANEL,
                layout.panelX(), layout.panelY(), PANEL_WIDTH, PANEL_HEIGHT);
        graphics.fill(layout.panelX() + 7, layout.panelY() + 7,
                layout.panelX() + PANEL_WIDTH - 7, layout.panelY() + PANEL_HEIGHT - 7, 0x9916100B);

        // 2. Floating wooden title plaque matching NpcChatScreen
        String shopTitle = this.title.getString();
        int plaqueWidth = Math.clamp(this.font.width(shopTitle) + 28, 92, PANEL_WIDTH - 140);
        int plaqueX = layout.panelX() + 12;
        int plaqueY = layout.panelY() - 12;
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SPRITE_NAME_TAG,
                plaqueX, plaqueY, plaqueWidth, NAME_TAG_HEIGHT);
        graphics.text(this.font, clipToWidth(shopTitle, plaqueWidth - 18),
                plaqueX + 10, plaqueY + 6, 0xFFFFF6E3, true);

        // 3. Gold balance plaque (top right inside panel)
        String goldFormatted = NpcShopModel.formatGold(payload.playerGold());
        Component goldText = Component.translatable("harvestfestival.shop.gold", goldFormatted);
        int goldTextWidth = this.font.width(goldText);
        int goldBadgeWidth = goldTextWidth + COIN_SIZE + 18;
        int goldBadgeX = layout.panelX() + PANEL_WIDTH - goldBadgeWidth - 12;
        int goldBadgeY = layout.panelY() + 12;
        graphics.fill(goldBadgeX, goldBadgeY, goldBadgeX + goldBadgeWidth, goldBadgeY + 18, 0xE6140D08);
        graphics.outline(goldBadgeX, goldBadgeY, goldBadgeWidth, 18, 0xFFB08446);
        graphics.outline(goldBadgeX + 1, goldBadgeY + 1, goldBadgeWidth - 2, 16, 0xFF4F3721);
        graphics.blit(RenderPipelines.GUI_TEXTURED, ELEMENTS_TEXTURE,
                goldBadgeX + 6, goldBadgeY + 3,
                COIN_U, COIN_V, COIN_SIZE, COIN_SIZE, ELEMENTS_SIZE, ELEMENTS_SIZE);
        graphics.text(this.font, goldText, goldBadgeX + 6 + COIN_SIZE + 4, goldBadgeY + 5, 0xFFFFE27A, true);

        // Range indicator when list scrolls
        if (count > NpcShopModel.VISIBLE_ROWS) {
            int startDisplay = model.scrollOffset() + 1;
            int endDisplay = Math.min(count, model.scrollOffset() + NpcShopModel.VISIBLE_ROWS);
            Component range = Component.translatable("harvestfestival.shop.range", startDisplay, endDisplay, count);
            int rangeW = this.font.width(range);
            int rangeX = goldBadgeX - rangeW - 10;
            graphics.text(this.font, range, rangeX, layout.panelY() + 17, 0xFFD9C6AE, true);
        }

        // Subtle separator under top bar
        graphics.fill(layout.panelX() + 12, layout.listY() - 5,
                layout.panelX() + PANEL_WIDTH - 12, layout.listY() - 4, 0xFF6B4E34);

        // 4. List well
        graphics.fill(layout.listX(), layout.listY(), layout.listX() + layout.listWidth(), layout.listY() + LIST_HEIGHT, 0xC8140E0A);
        graphics.outline(layout.listX(), layout.listY(), layout.listWidth(), LIST_HEIGHT, 0xFF6E5035);

        // 5. Rustic scrollbar track & bronze thumb
        if (layout.trackHeight() > 4) {
            int trackX = layout.scrollX() + 3;
            int trackW = SCROLL_COL_WIDTH - 6;
            graphics.fill(trackX, layout.trackY(), trackX + trackW, layout.trackY() + layout.trackHeight(), 0xCC120C08);
            graphics.outline(trackX, layout.trackY(), trackW, layout.trackHeight(), 0xFF5D432B);
            if (count > NpcShopModel.VISIBLE_ROWS) {
                ScrollbarMetrics metrics = NpcShopModel.computeScrollbar(
                        layout.trackY(), layout.trackHeight(),
                        count, NpcShopModel.VISIBLE_ROWS, model.scrollOffset());
                graphics.fill(trackX + 2, metrics.thumbY() + 1,
                        trackX + trackW - 2, metrics.thumbY() + metrics.thumbHeight() - 1, 0xFFC59655);
                graphics.fill(trackX + 2, metrics.thumbY() + 1,
                        trackX + trackW - 2, metrics.thumbY() + 2, 0xFFF0CB88);
            }
        }

        PurchaseFeedback feedback = model.activeFeedback();
        ItemStack pendingItemTooltip = ItemStack.EMPTY;
        List<Component> pendingCustomTooltip = List.of();

        if (count == 0) {
            Component emptyText = Component.translatable(model.mode() == Mode.SELL
                    ? "harvestfestival.shop.sell_empty"
                    : "harvestfestival.shop.empty");
            int textX = layout.listX() + (layout.listWidth() - this.font.width(emptyText)) / 2;
            int textY = layout.listY() + (LIST_HEIGHT - this.font.lineHeight) / 2;
            graphics.text(this.font, emptyText, textX, textY, 0xFFD0C1AE, true);
        } else {
            int visibleEnd = Math.min(count, model.scrollOffset() + NpcShopModel.VISIBLE_ROWS);
            for (int idx = model.scrollOffset(); idx < visibleEnd; idx++) {
                int row = idx - model.scrollOffset();
                int rowY = layout.listY() + (row * ROW_HEIGHT);
                boolean selected = idx == model.selectedIndex();
                boolean hoveredRow = !modalOpen
                        && mouseX >= layout.listX() && mouseX < layout.actionX() - 2
                        && mouseY >= rowY && mouseY < rowY + ROW_HEIGHT;

                if (model.mode() == Mode.BUY) {
                    ShopOfferSnapshot offer = payload.offers().get(idx);
                    boolean recentlyActed = feedback != null && feedback.kind() == FeedbackKind.BUY
                            && feedback.listingId().equals(offer.listingId());
                    int rowBg = recentlyActed
                            ? 0x77295933
                            : (selected ? 0x66402E1E : (hoveredRow ? 0x553B2B1D : ((row & 1) == 0 ? 0x44221811 : 0x261A120C)));
                    graphics.fill(layout.listX() + 1, rowY + 1, layout.listX() + layout.listWidth() - 1, rowY + ROW_HEIGHT - 1, rowBg);
                    if (selected) {
                        graphics.outline(layout.listX() + 1, rowY + 1, layout.listWidth() - 2, ROW_HEIGHT - 2, 0xFFE6BE5C);
                        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SPRITE_ARROW,
                                layout.listX() + 3, rowY + 10, 6, 8);
                    }

                    ItemStack stack = resolveDisplayStack(offer);
                    int slotX = layout.listX() + 11;
                    int slotY = rowY + 4;
                    drawItemSlot(graphics, slotX, slotY, 0xFF5A412A);
                    if (!stack.isEmpty()) {
                        graphics.item(stack, slotX + 2, slotY + 2);
                        graphics.itemDecorations(this.font, stack, slotX + 2, slotY + 2);
                    }

                    Availability availability = NpcShopModel.availability(offer, payload.playerGold());
                    int previewQty = NpcShopModel.computePurchaseQuantity(offer, payload.playerGold(), shiftDown);
                    int displayedMultiplier = Math.max(1, previewQty);
                    boolean showBatch = shiftDown && previewQty > 1 && offer.kind() == OfferKind.ITEM;
                    long displayedCost = showBatch ? NpcShopModel.totalCost(offer, previewQty) : offer.cost();
                    boolean showFreeLabel = NpcShopModel.shouldDisplayFreeLabel(offer);
                    boolean showGoldPrice = displayedCost > 0L || showFreeLabel;

                    if (row < rowActionButtons.size()) {
                        WoodenButton buyBtn = rowActionButtons.get(row);
                        buyBtn.setMessage(showBatch
                                ? Component.translatable("harvestfestival.shop.button.buy_bulk", previewQty)
                                : Component.translatable("harvestfestival.shop.button.buy"));
                        buyBtn.setStyle(showBatch ? ButtonStyle.BULK : ButtonStyle.OAK);
                        if (!modalOpen && buyBtn.isHovered()) {
                            pendingCustomTooltip = buildBuyTooltip(offer, availability, previewQty);
                        }
                    }

                    int rightCursor = layout.actionX() - 6;
                    if (showGoldPrice) {
                        Component costText = showFreeLabel
                                ? Component.translatable("harvestfestival.shop.free")
                                : Component.translatable("harvestfestival.shop.price", NpcShopModel.formatGold(displayedCost));
                        int costWidth = this.font.width(costText);
                        int coinReserve = showFreeLabel ? 0 : (COIN_SIZE + 3);
                        int costX = rightCursor - costWidth - coinReserve;
                        int costColor = switch (availability) {
                            case OUT_OF_STOCK -> 0xFF8C7B6B;
                            case INSUFFICIENT_GOLD -> 0xFFFF7A7A;
                            case INSUFFICIENT_MATERIALS -> 0xFFD9C5A3;
                            case AVAILABLE -> showBatch ? 0xFFFFC84D : 0xFFFFE27A;
                            case INSUFFICIENT_ITEMS -> 0xFFFF7A7A;
                        };
                        if (!showFreeLabel) {
                            graphics.blit(RenderPipelines.GUI_TEXTURED, ELEMENTS_TEXTURE,
                                    rightCursor - COIN_SIZE, rowY + 8,
                                    COIN_U, COIN_V, COIN_SIZE, COIN_SIZE, ELEMENTS_SIZE, ELEMENTS_SIZE);
                        }
                        graphics.text(this.font, costText, costX, rowY + 10, costColor, true);
                        rightCursor = costX - 6;
                    }

                    // Material cost pills rendered right-to-left
                    if (offer.hasMaterials()) {
                        for (int m = offer.materials().size() - 1; m >= 0; m--) {
                            MaterialCost mat = offer.materials().get(m);
                            int requiredTotal = mat.requiredCount() * displayedMultiplier;
                            String qtyStr = String.valueOf(requiredTotal);
                            int qtyW = this.font.width(qtyStr);
                            int pillW = 16 + 2 + qtyW + 6;
                            int pillX = rightCursor - pillW;
                            int pillY = rowY + 4;
                            boolean ok = mat.ownedCount() >= requiredTotal;
                            int borderColor = ok ? 0xFF3E7A4D : 0xFF8C3636;
                            int qtyColor = ok ? 0xFF88F296 : 0xFFFF8282;

                            graphics.fill(pillX, pillY, pillX + pillW, pillY + 20, 0xCC120D09);
                            graphics.outline(pillX, pillY, pillW, 20, borderColor);
                            ItemStack matStack = resolveItemStack(mat.iconItemId(), 1);
                            if (!matStack.isEmpty()) {
                                graphics.item(matStack, pillX + 2, pillY + 2);
                            }
                            graphics.text(this.font, qtyStr, pillX + 19, pillY + 6, qtyColor, true);
                            rightCursor = pillX - 4;
                        }
                    }

                    String rawName = resolveOfferName(offer, stack);
                    int nameX = slotX + 25;
                    int maxNameWidth = Math.max(24, rightCursor - nameX - 4);
                    String clippedName = clipToWidth(rawName, maxNameWidth);
                    int nameColor = availability == Availability.OUT_OF_STOCK ? 0xFF9E9285
                            : (offer.isBlueprint() ? 0xFFFFDF8A : 0xFFF7EFE4);

                    if (offer.remainingStock() >= 0) {
                        graphics.text(this.font, clippedName, nameX, rowY + 5, nameColor, true);
                        Component stockText = offer.remainingStock() == 0
                                ? Component.translatable("harvestfestival.shop.out_of_stock")
                                : Component.translatable("harvestfestival.shop.stock", offer.remainingStock());
                        int stockColor = offer.remainingStock() == 0 ? 0xFFFF7A7A : 0xFFB8C2B0;
                        graphics.text(this.font, stockText, nameX, rowY + 15, stockColor, false);
                    } else {
                        graphics.text(this.font, clippedName, nameX, rowY + 10, nameColor, true);
                    }

                    if (hoveredRow) {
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
                        int rowBg = recentlyDemo
                                ? 0x77295933
                                : (hoveredRow ? 0x665B2424 : 0x443B1B1B);
                        graphics.fill(layout.listX() + 1, rowY + 1, layout.listX() + layout.listWidth() - 1, rowY + ROW_HEIGHT - 1, rowBg);
                        graphics.outline(layout.listX() + 1, rowY + 1, layout.listWidth() - 2, ROW_HEIGHT - 2,
                                selected ? 0xFFE6BE5C : 0xFF8C3B3B);
                        if (selected) {
                            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SPRITE_ARROW,
                                    layout.listX() + 3, rowY + 10, 6, 8);
                        }

                        ItemStack stack = resolveDisplayStack(demo);
                        int slotX = layout.listX() + 11;
                        int slotY = rowY + 4;
                        drawItemSlot(graphics, slotX, slotY, 0xFF7D3434);
                        if (!stack.isEmpty()) {
                            graphics.item(stack, slotX + 2, slotY + 2);
                        }

                        int refundRight = layout.actionX() - 6;
                        int refundX = refundRight;
                        if (demo.refund() > 0L) {
                            Component refundText = Component.literal("+" + NpcShopModel.formatGold(demo.refund()) + "G");
                            int refundW = this.font.width(refundText);
                            refundX = refundRight - refundW - COIN_SIZE - 3;
                            graphics.blit(RenderPipelines.GUI_TEXTURED, ELEMENTS_TEXTURE,
                                    refundRight - COIN_SIZE, rowY + 8,
                                    COIN_U, COIN_V, COIN_SIZE, COIN_SIZE, ELEMENTS_SIZE, ELEMENTS_SIZE);
                            graphics.text(this.font, refundText, refundX, rowY + 10, 0xFF88F296, true);
                        }

                        Component buildingName = Component.translatable(demo.displayNameKey());
                        String demoTitle = Component.translatable("harvestfestival.structures.demolish", buildingName).getString();
                        int nameX = slotX + 25;
                        int maxNameWidth = Math.max(24, refundX - nameX - 6);
                        graphics.text(this.font, clipToWidth(demoTitle, maxNameWidth), nameX, rowY + 10, 0xFFFF9A9A, true);

                        if (hoveredRow || (!modalOpen && row < rowActionButtons.size() && rowActionButtons.get(row).isHovered())) {
                            pendingCustomTooltip = buildDemolitionTooltip(demo);
                        }
                    } else {
                        ShopSellEntrySnapshot entry = payload.sellEntries().get(idx - demoCount);
                        boolean recentlySold = feedback != null && feedback.kind() == FeedbackKind.SELL
                                && feedback.listingId().equals(entry.entryId());
                        int rowBg = recentlySold
                                ? 0x77295933
                                : (selected ? 0x66402E1E : (hoveredRow ? 0x553B2B1D : ((row & 1) == 0 ? 0x44221811 : 0x261A120C)));
                        graphics.fill(layout.listX() + 1, rowY + 1, layout.listX() + layout.listWidth() - 1, rowY + ROW_HEIGHT - 1, rowBg);
                        if (selected) {
                            graphics.outline(layout.listX() + 1, rowY + 1, layout.listWidth() - 2, ROW_HEIGHT - 2, 0xFFE6BE5C);
                            graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SPRITE_ARROW,
                                    layout.listX() + 3, rowY + 10, 6, 8);
                        }

                        ItemStack iconStack = resolveItemStack(entry.iconItemId(), 1);
                        int slotX = layout.listX() + 11;
                        int slotY = rowY + 4;
                        drawItemSlot(graphics, slotX, slotY, 0xFF5A412A);
                        if (!iconStack.isEmpty()) {
                            graphics.item(iconStack, slotX + 2, slotY + 2);
                        }

                        Availability availability = NpcShopModel.sellAvailability(entry);
                        int previewQty = NpcShopModel.computeSellQuantity(entry, shiftDown);
                        boolean showBatch = shiftDown && previewQty > 1;
                        long displayedGain = showBatch ? NpcShopModel.totalSellGain(entry, previewQty) : entry.unitPrice();

                        if (row < rowActionButtons.size()) {
                            WoodenButton sellBtn = rowActionButtons.get(row);
                            sellBtn.setMessage(showBatch
                                    ? Component.translatable("harvestfestival.shop.button.sell_bulk", previewQty)
                                    : Component.translatable("harvestfestival.shop.button.sell"));
                            sellBtn.setStyle(showBatch ? ButtonStyle.BULK : ButtonStyle.OAK);
                            if (!modalOpen && sellBtn.isHovered()) {
                                pendingCustomTooltip = buildSellTooltip(entry, availability, previewQty);
                            }
                        }

                        Component priceText = Component.literal("+" + NpcShopModel.formatGold(displayedGain) + "G");
                        int priceW = this.font.width(priceText);
                        int priceRight = layout.actionX() - 6;
                        int priceX = priceRight - priceW - COIN_SIZE - 3;
                        int priceColor = availability == Availability.AVAILABLE
                                ? (showBatch ? 0xFFFFC84D : 0xFF88F296)
                                : 0xFF8C7B6B;
                        graphics.blit(RenderPipelines.GUI_TEXTURED, ELEMENTS_TEXTURE,
                                priceRight - COIN_SIZE, rowY + 8,
                                COIN_U, COIN_V, COIN_SIZE, COIN_SIZE, ELEMENTS_SIZE, ELEMENTS_SIZE);
                        graphics.text(this.font, priceText, priceX, rowY + 10, priceColor, true);

                        String rawName = Component.translatable(entry.labelKey()).getString();
                        int nameX = slotX + 25;
                        int maxNameWidth = Math.max(24, priceX - nameX - 6);
                        int nameColor = availability == Availability.AVAILABLE ? 0xFFF7EFE4 : 0xFF9E9285;
                        graphics.text(this.font, clipToWidth(rawName, maxNameWidth), nameX, rowY + 5, nameColor, true);

                        Component subText = entry.hasStockLimit()
                                ? (entry.remainingStock() == 0
                                        ? Component.translatable("harvestfestival.shop.out_of_stock")
                                        : Component.translatable("harvestfestival.shop.owned_stock", entry.ownedCount(), entry.remainingStock()))
                                : Component.translatable("harvestfestival.shop.owned", entry.ownedCount());
                        int subColor = entry.remainingStock() == 0
                                ? 0xFFFF7A7A
                                : (entry.ownedCount() > 0 ? 0xFFB8C2B0 : 0xFFA69888);
                        graphics.text(this.font, subText, nameX, rowY + 15, subColor, false);

                        if (hoveredRow && !iconStack.isEmpty()) {
                            pendingItemTooltip = iconStack;
                        }
                    }
                }
            }
        }

        // 6. Rustic footer bar with concise non-truncated hints / action feedback
        int footerBarX = layout.panelX() + 10;
        int footerBarY = layout.panelY() + PANEL_HEIGHT - FOOTER_HEIGHT;
        int footerBarW = PANEL_WIDTH - CLOSE_BUTTON_WIDTH - 28;
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SPRITE_FOOTER_BAR,
                footerBarX, footerBarY + 2, footerBarW, 26);

        int hintX = footerBarX + 8;
        int maxHintWidth = Math.max(24, footerBarW - 16);
        if (feedback != null) {
            Component banner = buildFeedbackBanner(feedback);
            graphics.text(this.font, clipToWidth(banner.getString(), maxHintWidth),
                    hintX, footerBarY + 6, 0xFF88F296, true);
            String controls = clipToWidth(Component.translatable(model.mode() == Mode.SELL
                    ? "harvestfestival.shop.hint.controls_sell"
                    : "harvestfestival.shop.hint.controls").getString(), maxHintWidth);
            graphics.text(this.font, controls, hintX, footerBarY + 16, 0xFFEBDCC9, false);
        } else {
            String shiftHint = clipToWidth(Component.translatable(model.mode() == Mode.SELL
                    ? "harvestfestival.shop.hint.shift_sell"
                    : "harvestfestival.shop.hint.shift").getString(), maxHintWidth);
            String controls = clipToWidth(Component.translatable(model.mode() == Mode.SELL
                    ? "harvestfestival.shop.hint.controls_sell"
                    : "harvestfestival.shop.hint.controls").getString(), maxHintWidth);
            graphics.text(this.font, shiftHint, hintX, footerBarY + 6, 0xFFFFE7B0, true);
            graphics.text(this.font, controls, hintX, footerBarY + 16, 0xFFE0CCB4, false);
        }

        super.extractRenderState(graphics, mouseX, mouseY, partialTick);

        if (modalOpen) {
            renderDemolitionModal(graphics, model.pendingDemolitionOffer().orElseThrow(), mouseX, mouseY, partialTick);
            return;
        }

        if (!pendingCustomTooltip.isEmpty()) {
            graphics.setComponentTooltipForNextFrame(this.font, pendingCustomTooltip, mouseX, mouseY);
        } else if (!pendingItemTooltip.isEmpty()) {
            graphics.setTooltipForNextFrame(this.font, pendingItemTooltip, mouseX, mouseY);
        }
    }

    private static void drawItemSlot(GuiGraphicsExtractor graphics, int x, int y, int borderColor) {
        graphics.fill(x, y, x + 20, y + 20, 0xDD0D0805);
        graphics.outline(x, y, 20, 20, borderColor);
        graphics.fill(x + 1, y + 1, x + 19, y + 2, 0x66000000);
    }

    private void renderDemolitionModal(
            GuiGraphicsExtractor graphics, ShopOfferSnapshot demo, int mouseX, int mouseY, float partialTick) {
        graphics.fill(0, 0, this.width, this.height, 0xB8090404);
        int modalW = 278;
        int modalH = 132;
        int modalX = (this.width - modalW) / 2;
        int modalY = (this.height - modalH) / 2;

        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SPRITE_PANEL, modalX, modalY, modalW, modalH);
        graphics.fill(modalX + 8, modalY + 8, modalX + modalW - 8, modalY + modalH - 8, 0xEE241010);
        graphics.outline(modalX + 8, modalY + 8, modalW - 16, modalH - 16, 0xFFD96464);

        Component buildingName = Component.translatable(demo.displayNameKey());
        String titleStr = clipToWidth(
                Component.translatable("harvestfestival.shop.demolish.confirm_title", buildingName).getString(),
                modalW - 28);
        graphics.text(this.font, titleStr, modalX + 14, modalY + 15, 0xFFFFC0C0, true);

        graphics.fill(modalX + 14, modalY + 28, modalX + modalW - 14, modalY + 29, 0xFF8C3B3B);
        graphics.text(this.font, clipToWidth(Component.translatable("harvestfestival.structures.warning1").getString(), modalW - 28),
                modalX + 14, modalY + 36, 0xFFFF6E6E, true);
        graphics.text(this.font, clipToWidth(Component.translatable("harvestfestival.structures.warning2").getString(), modalW - 28),
                modalX + 14, modalY + 49, 0xFFFF6E6E, true);
        graphics.text(this.font, clipToWidth(Component.translatable("harvestfestival.structures.warning3").getString(), modalW - 28),
                modalX + 14, modalY + 62, 0xFFFF6E6E, true);

        if (demo.refund() > 0L) {
            graphics.blit(RenderPipelines.GUI_TEXTURED, ELEMENTS_TEXTURE,
                    modalX + 14, modalY + 80,
                    COIN_U, COIN_V, COIN_SIZE, COIN_SIZE, ELEMENTS_SIZE, ELEMENTS_SIZE);
            String refundLine = Component.translatable("harvestfestival.shop.demolish.refund",
                    NpcShopModel.formatGold(demo.refund())).getString();
            graphics.text(this.font, clipToWidth(refundLine, modalW - 44),
                    modalX + 30, modalY + 82, 0xFF88F296, true);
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

    private Layout computeLayout() {
        int panelX = (this.width - PANEL_WIDTH) / 2;
        int panelY = Math.max(18, (this.height - PANEL_HEIGHT) / 2 + 4);
        int topOffset = TOP_BAR_HEIGHT + 12;
        int listX = panelX + 12;
        int listY = panelY + topOffset;
        int scrollX = panelX + PANEL_WIDTH - SCROLL_COL_WIDTH - 12;
        int listWidth = scrollX - listX - 5;
        int actionX = listX + listWidth - ACTION_BUTTON_WIDTH - 5;
        int trackY = listY + 18;
        int trackHeight = LIST_HEIGHT - 36;
        return new Layout(panelX, panelY, listX, listY, listWidth, actionX, scrollX, trackY, trackHeight);
    }

    private enum ButtonStyle {
        OAK,
        BULK,
        TAB_SELECTED,
        TAB_UNSELECTED,
        DANGER
    }

    private final class WoodenButton extends AbstractButton {
        private ButtonStyle style;
        private final Runnable onPressAction;

        WoodenButton(
                int x, int y, int width, int height, Component message, ButtonStyle style, Runnable onPressAction) {
            super(x, y, width, height, message);
            this.style = style;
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
            boolean hovered = this.active && this.isHoveredOrFocused();

            int textColor;
            if (!this.active && style != ButtonStyle.TAB_SELECTED) {
                graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SPRITE_BUTTON_DISABLED, x, y, w, h);
                textColor = 0xFF7D7267;
            } else if (style == ButtonStyle.DANGER) {
                int bg = hovered ? 0xFF872929 : 0xEE5C1E1E;
                int border = hovered ? 0xFFFF8888 : 0xFFD96464;
                graphics.fill(x, y, x + w, y + h, bg);
                graphics.outline(x, y, w, h, border);
                textColor = hovered ? 0xFFFFFFFF : 0xFFFFE4E4;
            } else if (style == ButtonStyle.TAB_SELECTED) {
                graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SPRITE_BUTTON_HOVER, x, y, w, h);
                textColor = 0xFFFFF4D2;
            } else if (style == ButtonStyle.BULK) {
                graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SPRITE_BUTTON_HOVER, x, y, w, h);
                textColor = hovered ? 0xFFFFFFFF : 0xFFFFF5C2;
            } else if (style == ButtonStyle.TAB_UNSELECTED) {
                graphics.blitSprite(RenderPipelines.GUI_TEXTURED,
                        hovered ? SPRITE_BUTTON_HOVER : SPRITE_BUTTON_NORMAL, x, y, w, h);
                textColor = hovered ? 0xFFFFF4D2 : 0xFFD5C4B0;
            } else {
                graphics.blitSprite(RenderPipelines.GUI_TEXTURED,
                        hovered ? SPRITE_BUTTON_HOVER : SPRITE_BUTTON_NORMAL, x, y, w, h);
                textColor = hovered ? 0xFFFFFFFF : 0xFFFFF0D4;
            }

            String text = clipToWidth(this.getMessage().getString(), Math.max(8, w - 6));
            int textX = x + (w - NpcShopScreen.this.font.width(text)) / 2;
            int textY = y + (h - NpcShopScreen.this.font.lineHeight) / 2;
            graphics.text(NpcShopScreen.this.font, text, textX, textY, textColor, true);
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

    private record Layout(
            int panelX,
            int panelY,
            int listX,
            int listY,
            int listWidth,
            int actionX,
            int scrollX,
            int trackY,
            int trackHeight
    ) {}
}
