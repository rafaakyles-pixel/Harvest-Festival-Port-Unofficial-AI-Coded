package harvestfestival.shops.client;

import com.mojang.blaze3d.platform.InputConstants;
import harvestfestival.core.HfCore;
import harvestfestival.npcs.CloseNpcChatPayload;
import harvestfestival.shops.NpcShopModel;
import harvestfestival.shops.NpcShopModel.Availability;
import harvestfestival.shops.NpcShopModel.PurchaseFeedback;
import harvestfestival.shops.NpcShopModel.ScrollbarMetrics;
import harvestfestival.shops.OpenShopPayload;
import harvestfestival.shops.PurchaseShopItemPayload;
import harvestfestival.shops.ShopOfferSnapshot;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/** Polished client screen for buying seasonal and limited-stock items from an NPC shop. */
public class NpcShopScreen extends Screen {
    private static final Identifier ELEMENTS_TEXTURE =
            Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "textures/gui/gui_elements.png");
    private static final int ELEMENTS_SIZE = 256;
    private static final int COIN_U = 244;
    private static final int COIN_V = 0;
    private static final int COIN_SIZE = 12;

    private static final int PANEL_WIDTH = 316;
    private static final int PANEL_HEIGHT = 236;
    private static final int HEADER_HEIGHT = 30;
    private static final int FOOTER_HEIGHT = 36;
    private static final int ROW_HEIGHT = 26;
    private static final int LIST_HEIGHT = NpcShopModel.VISIBLE_ROWS * ROW_HEIGHT;
    private static final int SCROLL_COL_WIDTH = 20;
    private static final int BUY_BUTTON_WIDTH = 52;
    private static final int CLOSE_BUTTON_WIDTH = 60;

    private OpenShopPayload payload;
    private final NpcShopModel model = new NpcShopModel();
    private final List<Button> rowBuyButtons = new ArrayList<>();
    private Button upButton;
    private Button downButton;

    public NpcShopScreen(OpenShopPayload payload) {
        super(Component.translatable(payload.shopNameKey()));
        this.payload = payload;
        this.model.syncOffers(payload.offers().size());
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

    @Override
    protected void init() {
        model.syncOffers(payload.offers().size());
        rowBuyButtons.clear();

        Layout layout = computeLayout();
        upButton = Button.builder(Component.literal("▲"), btn -> scrollBy(-1))
                .bounds(layout.scrollX(), layout.listY(), SCROLL_COL_WIDTH, 18)
                .build();
        upButton.active = model.scrollOffset() > 0;
        this.addRenderableWidget(upButton);

        downButton = Button.builder(Component.literal("▼"), btn -> scrollBy(1))
                .bounds(layout.scrollX(), layout.listY() + LIST_HEIGHT - 18, SCROLL_COL_WIDTH, 18)
                .build();
        downButton.active = model.scrollOffset() < NpcShopModel.maxScrollOffset(payload.offers().size());
        this.addRenderableWidget(downButton);

        List<ShopOfferSnapshot> offers = payload.offers();
        int visibleEnd = Math.min(offers.size(), model.scrollOffset() + NpcShopModel.VISIBLE_ROWS);
        for (int idx = model.scrollOffset(); idx < visibleEnd; idx++) {
            final int offerIndex = idx;
            int row = idx - model.scrollOffset();
            ShopOfferSnapshot offer = offers.get(idx);
            int rowY = layout.listY() + (row * ROW_HEIGHT);
            Button buyBtn = Button.builder(
                            Component.translatable("harvestfestival.shop.button.buy"),
                            btn -> {
                                model.selectIndex(offerIndex, payload.offers().size());
                                purchaseOffer(offer);
                            })
                    .bounds(layout.buyX(), rowY + 4, BUY_BUTTON_WIDTH, 18)
                    .build();
            buyBtn.active = NpcShopModel.canPurchase(offer, payload.playerGold());
            rowBuyButtons.add(buyBtn);
            this.addRenderableWidget(buyBtn);
        }

        this.addRenderableWidget(Button.builder(
                        Component.translatable("harvestfestival.shop.button.close"),
                        btn -> this.onClose())
                .bounds(layout.panelX() + PANEL_WIDTH - CLOSE_BUTTON_WIDTH - 10,
                        layout.panelY() + PANEL_HEIGHT - 28,
                        CLOSE_BUTTON_WIDTH,
                        20)
                .build());
    }

    @Override
    public void tick() {
        super.tick();
        model.tickFeedback();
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

    private void scrollBy(int delta) {
        if (model.scroll(delta, payload.offers().size())) {
            this.rebuildWidgets();
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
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
        if (event.button() == 0) {
            Layout layout = computeLayout();
            double mx = event.x();
            double my = event.y();

            if (mx >= layout.listX() && mx < layout.buyX() - 4
                    && my >= layout.listY() && my < layout.listY() + LIST_HEIGHT) {
                int row = (int) ((my - layout.listY()) / ROW_HEIGHT);
                int idx = model.scrollOffset() + row;
                if (idx >= 0 && idx < payload.offers().size()) {
                    if (model.selectIndex(idx, payload.offers().size())) {
                        this.rebuildWidgets();
                    }
                    return true;
                }
            }

            if (payload.offers().size() > NpcShopModel.VISIBLE_ROWS
                    && mx >= layout.scrollX() && mx < layout.scrollX() + SCROLL_COL_WIDTH
                    && my >= layout.trackY() && my < layout.trackY() + layout.trackHeight()) {
                ScrollbarMetrics metrics = NpcShopModel.computeScrollbar(
                        layout.trackY(), layout.trackHeight(),
                        payload.offers().size(), NpcShopModel.VISIBLE_ROWS, model.scrollOffset());
                int direction = my < metrics.thumbY() ? -1 : (my >= metrics.thumbY() + metrics.thumbHeight() ? 1 : 0);
                if (direction != 0 && model.pageScroll(direction, payload.offers().size())) {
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
        int offerCount = payload.offers().size();
        if (key == InputConstants.KEY_ESCAPE) {
            this.onClose();
            return true;
        }
        if (offerCount > 0) {
            if (key == InputConstants.KEY_W || key == InputConstants.KEY_UP) {
                if (model.moveSelection(-1, offerCount)) {
                    this.rebuildWidgets();
                }
                return true;
            }
            if (key == InputConstants.KEY_S || key == InputConstants.KEY_DOWN) {
                if (model.moveSelection(1, offerCount)) {
                    this.rebuildWidgets();
                }
                return true;
            }
            if (key == InputConstants.KEY_PAGEUP) {
                if (model.pageScroll(-1, offerCount)) {
                    this.rebuildWidgets();
                }
                return true;
            }
            if (key == InputConstants.KEY_PAGEDOWN) {
                if (model.pageScroll(1, offerCount)) {
                    this.rebuildWidgets();
                }
                return true;
            }
            if (key == InputConstants.KEY_HOME) {
                if (model.selectFirst(offerCount)) {
                    this.rebuildWidgets();
                }
                return true;
            }
            if (key == InputConstants.KEY_END) {
                if (model.selectLast(offerCount)) {
                    this.rebuildWidgets();
                }
                return true;
            }
            if (key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER || key == InputConstants.KEY_SPACE) {
                int idx = model.selectedIndex();
                if (idx >= 0 && idx < offerCount) {
                    purchaseOffer(payload.offers().get(idx));
                }
                return true;
            }
        }
        return super.keyPressed(event);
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
        graphics.fill(0, 0, this.width, this.height, 0x88100C08);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        Layout layout = computeLayout();
        boolean shiftDown = Minecraft.getInstance().hasShiftDown();
        List<ShopOfferSnapshot> offers = payload.offers();

        // Warm oak outer frame + inner trim
        graphics.fill(layout.panelX(), layout.panelY(), layout.panelX() + PANEL_WIDTH, layout.panelY() + PANEL_HEIGHT, 0xF0231A13);
        graphics.outline(layout.panelX(), layout.panelY(), PANEL_WIDTH, PANEL_HEIGHT, 0xFFB89262);
        graphics.outline(layout.panelX() + 1, layout.panelY() + 1, PANEL_WIDTH - 2, PANEL_HEIGHT - 2, 0xFF4F3A26);

        // Header divider
        graphics.fill(layout.panelX() + 6, layout.panelY() + HEADER_HEIGHT - 1,
                layout.panelX() + PANEL_WIDTH - 6, layout.panelY() + HEADER_HEIGHT, 0xFF6B5239);

        // Player gold badge (top right)
        String goldFormatted = NpcShopModel.formatGold(payload.playerGold());
        Component goldText = Component.translatable("harvestfestival.shop.gold", goldFormatted);
        int goldTextWidth = this.font.width(goldText);
        int goldBadgeWidth = goldTextWidth + COIN_SIZE + 14;
        int goldBadgeX = layout.panelX() + PANEL_WIDTH - goldBadgeWidth - 10;
        int goldBadgeY = layout.panelY() + 6;
        graphics.fill(goldBadgeX, goldBadgeY, goldBadgeX + goldBadgeWidth, goldBadgeY + 18, 0xCC15100B);
        graphics.outline(goldBadgeX, goldBadgeY, goldBadgeWidth, 18, 0xFF7D633E);
        graphics.blit(RenderPipelines.GUI_TEXTURED, ELEMENTS_TEXTURE,
                goldBadgeX + 5, goldBadgeY + 3,
                COIN_U, COIN_V, COIN_SIZE, COIN_SIZE, ELEMENTS_SIZE, ELEMENTS_SIZE);
        graphics.text(this.font, goldText, goldBadgeX + 5 + COIN_SIZE + 4, goldBadgeY + 5, 0xFFFFDF73, true);

        // Range indicator if scrollable
        int titleMaxRight = goldBadgeX - 8;
        if (offers.size() > NpcShopModel.VISIBLE_ROWS) {
            int startDisplay = model.scrollOffset() + 1;
            int endDisplay = Math.min(offers.size(), model.scrollOffset() + NpcShopModel.VISIBLE_ROWS);
            Component range = Component.translatable("harvestfestival.shop.range", startDisplay, endDisplay, offers.size());
            int rangeW = this.font.width(range);
            int rangeX = goldBadgeX - rangeW - 8;
            graphics.text(this.font, range, rangeX, layout.panelY() + 11, 0xFFD0C0AE, false);
            titleMaxRight = rangeX - 8;
        }

        String clippedTitle = clipToWidth(this.title.getString(), Math.max(48, titleMaxRight - (layout.panelX() + 12)));
        graphics.text(this.font, clippedTitle, layout.panelX() + 12, layout.panelY() + 11, 0xFFFFF5E4, true);

        // List well
        graphics.fill(layout.listX(), layout.listY(), layout.listX() + layout.listWidth(), layout.listY() + LIST_HEIGHT, 0xE0140F0B);
        graphics.outline(layout.listX(), layout.listY(), layout.listWidth(), LIST_HEIGHT, 0xFF5A4430);

        // Scrollbar track
        if (layout.trackHeight() > 4) {
            graphics.fill(layout.scrollX() + 4, layout.trackY(),
                    layout.scrollX() + SCROLL_COL_WIDTH - 4, layout.trackY() + layout.trackHeight(), 0xAA140F0B);
            graphics.outline(layout.scrollX() + 4, layout.trackY(),
                    SCROLL_COL_WIDTH - 8, layout.trackHeight(), 0xFF4F3A26);
            if (offers.size() > NpcShopModel.VISIBLE_ROWS) {
                ScrollbarMetrics metrics = NpcShopModel.computeScrollbar(
                        layout.trackY(), layout.trackHeight(),
                        offers.size(), NpcShopModel.VISIBLE_ROWS, model.scrollOffset());
                graphics.fill(layout.scrollX() + 5, metrics.thumbY(),
                        layout.scrollX() + SCROLL_COL_WIDTH - 5, metrics.thumbY() + metrics.thumbHeight(), 0xFFB89262);
            }
        }

        PurchaseFeedback feedback = model.activeFeedback();
        ItemStack pendingItemTooltip = ItemStack.EMPTY;
        List<Component> pendingButtonTooltip = List.of();

        if (offers.isEmpty()) {
            Component emptyText = Component.translatable("harvestfestival.shop.empty");
            int textX = layout.listX() + (layout.listWidth() - this.font.width(emptyText)) / 2;
            int textY = layout.listY() + (LIST_HEIGHT - this.font.lineHeight) / 2;
            graphics.text(this.font, emptyText, textX, textY, 0xFFD0C3B4, true);
        } else {
            int visibleEnd = Math.min(offers.size(), model.scrollOffset() + NpcShopModel.VISIBLE_ROWS);
            for (int idx = model.scrollOffset(); idx < visibleEnd; idx++) {
                int row = idx - model.scrollOffset();
                ShopOfferSnapshot offer = offers.get(idx);
                int rowY = layout.listY() + (row * ROW_HEIGHT);
                boolean selected = idx == model.selectedIndex();
                boolean hoveredRow = mouseX >= layout.listX() && mouseX < layout.buyX() - 2
                        && mouseY >= rowY && mouseY < rowY + ROW_HEIGHT;
                boolean recentlyBought = feedback != null && feedback.listingId().equals(offer.listingId());

                int rowBg = recentlyBought
                        ? 0x552E5B39
                        : (hoveredRow ? 0x664A3828 : ((row & 1) == 0 ? 0x44241B14 : 0x261B140E));
                graphics.fill(layout.listX() + 1, rowY + 1, layout.listX() + layout.listWidth() - 1, rowY + ROW_HEIGHT - 1, rowBg);
                if (selected) {
                    graphics.outline(layout.listX() + 1, rowY + 1, layout.listWidth() - 2, ROW_HEIGHT - 2, 0xFFE3B857);
                }

                // Item slot well + icon
                int slotX = layout.listX() + 5;
                int slotY = rowY + 4;
                graphics.fill(slotX, slotY, slotX + 18, slotY + 18, 0xCC0D0A07);
                graphics.outline(slotX, slotY, 18, 18, 0xFF4F3A26);

                ItemStack stack = resolveDisplayStack(offer);
                if (!stack.isEmpty()) {
                    graphics.item(stack, slotX + 1, slotY + 1);
                    graphics.itemDecorations(this.font, stack, slotX + 1, slotY + 1);
                    if (hoveredRow) {
                        pendingItemTooltip = stack;
                    }
                }

                Availability availability = NpcShopModel.availability(offer, payload.playerGold());
                int previewQty = NpcShopModel.computePurchaseQuantity(offer, payload.playerGold(), shiftDown);
                boolean showBatchCost = shiftDown && previewQty > 1 && offer.cost() > 0L;
                long displayedCost = showBatchCost ? NpcShopModel.totalCost(offer, previewQty) : offer.cost();

                // Update live buy button text & check button hover tooltip
                if (row < rowBuyButtons.size()) {
                    Button buyBtn = rowBuyButtons.get(row);
                    buyBtn.setMessage(showBatchCost
                            ? Component.translatable("harvestfestival.shop.button.buy_bulk", previewQty)
                            : Component.translatable("harvestfestival.shop.button.buy"));
                    if (buyBtn.isHovered()) {
                        pendingButtonTooltip = buildBuyTooltip(offer, availability, previewQty);
                    }
                }

                Component costText = displayedCost == 0L
                        ? Component.translatable("harvestfestival.shop.free")
                        : Component.translatable("harvestfestival.shop.price", NpcShopModel.formatGold(displayedCost));
                int costWidth = this.font.width(costText);
                int coinReserve = displayedCost == 0L ? 0 : (COIN_SIZE + 3);
                int costRight = layout.buyX() - 6;
                int costX = costRight - costWidth - coinReserve;
                int costColor = switch (availability) {
                    case OUT_OF_STOCK -> 0xFF8C7B6B;
                    case INSUFFICIENT_GOLD -> 0xFFFF7A7A;
                    case AVAILABLE -> showBatchCost ? 0xFFFFC145 : 0xFFFFE066;
                };

                if (displayedCost > 0L) {
                    graphics.blit(RenderPipelines.GUI_TEXTURED, ELEMENTS_TEXTURE,
                            costRight - COIN_SIZE, rowY + 7,
                            COIN_U, COIN_V, COIN_SIZE, COIN_SIZE, ELEMENTS_SIZE, ELEMENTS_SIZE);
                }
                graphics.text(this.font, costText, costX, rowY + 9, costColor, true);

                String rawName = stack.isEmpty() ? offer.itemId().toString() : stack.getHoverName().getString();
                int nameX = slotX + 23;
                int maxNameWidth = Math.max(24, costX - nameX - 6);
                String clippedName = clipToWidth(rawName, maxNameWidth);
                int nameColor = availability == Availability.OUT_OF_STOCK ? 0xFF9E9285 : 0xFFF7EFE4;

                if (offer.remainingStock() >= 0) {
                    graphics.text(this.font, clippedName, nameX, rowY + 4, nameColor, true);
                    Component stockText = offer.remainingStock() == 0
                            ? Component.translatable("harvestfestival.shop.out_of_stock")
                            : Component.translatable("harvestfestival.shop.stock", offer.remainingStock());
                    int stockColor = offer.remainingStock() == 0 ? 0xFFFF7A7A : 0xFFB8C2B0;
                    graphics.text(this.font, stockText, nameX, rowY + 14, stockColor, false);
                } else {
                    graphics.text(this.font, clippedName, nameX, rowY + 9, nameColor, true);
                }
            }
        }

        // Footer divider & hints / purchase confirmation
        int footerTop = layout.panelY() + PANEL_HEIGHT - FOOTER_HEIGHT;
        graphics.fill(layout.panelX() + 6, footerTop,
                layout.panelX() + PANEL_WIDTH - 6, footerTop + 1, 0xFF6B5239);

        int hintX = layout.panelX() + 12;
        int closeX = layout.panelX() + PANEL_WIDTH - CLOSE_BUTTON_WIDTH - 10;
        int maxHintWidth = Math.max(24, closeX - hintX - 8);

        if (feedback != null) {
            ItemStack boughtStack = findDisplayStackForListing(feedback.listingId());
            Component boughtName = boughtStack.isEmpty()
                    ? Component.literal(feedback.listingId())
                    : boughtStack.getHoverName();
            Component banner = Component.translatable("harvestfestival.shop.purchased", feedback.quantity(), boughtName);
            graphics.text(this.font, clipToWidth(banner.getString(), maxHintWidth),
                    hintX, layout.panelY() + PANEL_HEIGHT - 30, 0xFF7FF08E, true);
            String controls = clipToWidth(Component.translatable("harvestfestival.shop.hint.controls").getString(), maxHintWidth);
            graphics.text(this.font, controls, hintX, layout.panelY() + PANEL_HEIGHT - 16, 0xFFB8AA99, false);
        } else {
            String shiftHint = clipToWidth(Component.translatable("harvestfestival.shop.hint.shift").getString(), maxHintWidth);
            String controls = clipToWidth(Component.translatable("harvestfestival.shop.hint.controls").getString(), maxHintWidth);
            graphics.text(this.font, shiftHint, hintX, layout.panelY() + PANEL_HEIGHT - 29, 0xFFD9C5A3, false);
            graphics.text(this.font, controls, hintX, layout.panelY() + PANEL_HEIGHT - 17, 0xFFA69888, false);
        }

        super.extractRenderState(graphics, mouseX, mouseY, partialTick);

        if (!pendingButtonTooltip.isEmpty()) {
            graphics.setComponentTooltipForNextFrame(this.font, pendingButtonTooltip, mouseX, mouseY);
        } else if (!pendingItemTooltip.isEmpty()) {
            graphics.setTooltipForNextFrame(this.font, pendingItemTooltip, mouseX, mouseY);
        }
    }

    private List<Component> buildBuyTooltip(ShopOfferSnapshot offer, Availability availability, int qty) {
        return switch (availability) {
            case OUT_OF_STOCK -> List.of(Component.translatable("harvestfestival.shop.tooltip.out_of_stock")
                    .withStyle(ChatFormatting.RED));
            case INSUFFICIENT_GOLD -> List.of(Component.translatable("harvestfestival.shop.tooltip.insufficient_gold",
                    NpcShopModel.formatGold(offer.cost())).withStyle(ChatFormatting.RED));
            case AVAILABLE -> {
                long total = NpcShopModel.totalCost(offer, qty);
                if (total == 0L) {
                    yield List.of(Component.translatable("harvestfestival.shop.tooltip.buy_free", qty)
                            .withStyle(ChatFormatting.GREEN));
                }
                yield List.of(Component.translatable("harvestfestival.shop.tooltip.buy",
                        qty, NpcShopModel.formatGold(total)).withStyle(ChatFormatting.GOLD));
            }
        };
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
        Item item = BuiltInRegistries.ITEM.getOptional(offer.itemId()).orElse(Items.AIR);
        if (item == Items.AIR) {
            return ItemStack.EMPTY;
        }
        return new ItemStack(item, Math.max(1, offer.count()));
    }

    private Layout computeLayout() {
        int panelX = (this.width - PANEL_WIDTH) / 2;
        int panelY = (this.height - PANEL_HEIGHT) / 2;
        int listX = panelX + 10;
        int listY = panelY + HEADER_HEIGHT + 6;
        int scrollX = panelX + PANEL_WIDTH - SCROLL_COL_WIDTH - 10;
        int listWidth = scrollX - listX - 4;
        int buyX = listX + listWidth - BUY_BUTTON_WIDTH - 5;
        int trackY = listY + 20;
        int trackHeight = LIST_HEIGHT - 40;
        return new Layout(panelX, panelY, listX, listY, listWidth, buyX, scrollX, trackY, trackHeight);
    }

    private record Layout(
            int panelX,
            int panelY,
            int listX,
            int listY,
            int listWidth,
            int buyX,
            int scrollX,
            int trackY,
            int trackHeight
    ) {}
}
