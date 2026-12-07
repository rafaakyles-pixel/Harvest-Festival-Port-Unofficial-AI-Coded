package harvestfestival.shops.client;

import harvestfestival.npcs.CloseNpcChatPayload;
import harvestfestival.shops.OpenShopPayload;
import harvestfestival.shops.PurchaseShopItemPayload;
import harvestfestival.shops.ShopOfferSnapshot;
import java.text.DecimalFormat;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/** Paginated/scrollable client screen for buying seasonal and limited-stock items from an NPC shop. */
public class NpcShopScreen extends Screen {
    private static final int PANEL_WIDTH = 276;
    private static final int PANEL_HEIGHT = 214;
    private static final int VISIBLE_ROWS = 6;
    private static final int ROW_HEIGHT = 24;
    private static final int BUY_BUTTON_WIDTH = 46;
    private static final int BULK_BUY_MAX = 10;
    private static final DecimalFormat GOLD_FORMAT = new DecimalFormat("#,###");

    private OpenShopPayload payload;
    private int scrollOffset;

    public NpcShopScreen(OpenShopPayload payload) {
        super(Component.translatable(payload.shopNameKey()));
        this.payload = payload;
    }

    public boolean isSameShop(int entityId, Identifier shopId) {
        return payload.entityId() == entityId && payload.shopId().equals(shopId);
    }

    public void updatePayload(OpenShopPayload updated) {
        this.payload = updated;
        clampScrollOffset();
        this.rebuildWidgets();
    }

    @Override
    protected void init() {
        clampScrollOffset();
        int panelX = (this.width - PANEL_WIDTH) / 2;
        int panelY = (this.height - PANEL_HEIGHT) / 2;
        int listX = panelX + 10;
        int listY = panelY + 28;
        int listWidth = PANEL_WIDTH - 38;
        int listHeight = VISIBLE_ROWS * ROW_HEIGHT;
        int scrollX = panelX + PANEL_WIDTH - 24;

        Button upBtn = Button.builder(Component.literal("▲"), btn -> scroll(-1))
                .bounds(scrollX, listY, 18, 20)
                .build();
        upBtn.active = scrollOffset > 0;
        this.addRenderableWidget(upBtn);

        Button downBtn = Button.builder(Component.literal("▼"), btn -> scroll(1))
                .bounds(scrollX, listY + listHeight - 20, 18, 20)
                .build();
        downBtn.active = scrollOffset < maxScrollOffset();
        this.addRenderableWidget(downBtn);

        List<ShopOfferSnapshot> offers = payload.offers();
        int visibleEnd = Math.min(offers.size(), scrollOffset + VISIBLE_ROWS);
        for (int idx = scrollOffset; idx < visibleEnd; idx++) {
            int row = idx - scrollOffset;
            ShopOfferSnapshot offer = offers.get(idx);
            int rowY = listY + (row * ROW_HEIGHT);
            int buyX = listX + listWidth - BUY_BUTTON_WIDTH - 4;
            Button buyBtn = Button.builder(
                            Component.translatable("harvestfestival.shop.button.buy"),
                            btn -> {
                                int quantity = Minecraft.getInstance().hasShiftDown()
                                        ? computeBulkQuantity(offer, payload.playerGold())
                                        : 1;
                                ClientPacketDistributor.sendToServer(new PurchaseShopItemPayload(
                                        payload.entityId(),
                                        payload.shopId(),
                                        offer.listingId(),
                                        quantity));
                            })
                    .bounds(buyX, rowY + 3, BUY_BUTTON_WIDTH, 18)
                    .build();
            buyBtn.active = canAffordAndInStock(offer, payload.playerGold());
            this.addRenderableWidget(buyBtn);
        }

        this.addRenderableWidget(Button.builder(
                        Component.translatable("harvestfestival.shop.button.close"),
                        btn -> this.onClose())
                .bounds(panelX + PANEL_WIDTH - 68, panelY + PANEL_HEIGHT - 28, 58, 20)
                .build());
    }

    static int computeBulkQuantity(ShopOfferSnapshot offer, long playerGold) {
        int qty = BULK_BUY_MAX;
        if (offer.remainingStock() >= 0) {
            qty = Math.min(qty, offer.remainingStock());
        }
        if (offer.cost() > 0L) {
            long maxAffordable = Math.max(0L, playerGold) / offer.cost();
            qty = (int) Math.min(qty, maxAffordable);
        }
        return Math.max(1, qty);
    }

    private static boolean canAffordAndInStock(ShopOfferSnapshot offer, long playerGold) {
        boolean inStock = offer.remainingStock() != 0;
        boolean affordable = playerGold >= offer.cost();
        return inStock && affordable;
    }

    private void scroll(int delta) {
        int next = Math.max(0, Math.min(maxScrollOffset(), scrollOffset + delta));
        if (next != scrollOffset) {
            scrollOffset = next;
            this.rebuildWidgets();
        }
    }

    private int maxScrollOffset() {
        return Math.max(0, payload.offers().size() - VISIBLE_ROWS);
    }

    private void clampScrollOffset() {
        scrollOffset = Math.max(0, Math.min(maxScrollOffset(), scrollOffset));
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY > 0.0D) {
            scroll(-1);
            return true;
        }
        if (scrollY < 0.0D) {
            scroll(1);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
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
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int panelX = (this.width - PANEL_WIDTH) / 2;
        int panelY = (this.height - PANEL_HEIGHT) / 2;
        int listX = panelX + 10;
        int listY = panelY + 28;
        int listWidth = PANEL_WIDTH - 38;
        int listHeight = VISIBLE_ROWS * ROW_HEIGHT;

        graphics.fill(panelX, panelY, panelX + PANEL_WIDTH, panelY + PANEL_HEIGHT, 0xE6221C18);
        graphics.outline(panelX, panelY, PANEL_WIDTH, PANEL_HEIGHT, 0xFF8C735B);

        graphics.text(this.font, this.title, panelX + 12, panelY + 11, 0xFFFFFFFF, true);

        Component goldText = Component.translatable(
                "harvestfestival.shop.gold",
                GOLD_FORMAT.format(payload.playerGold()));
        int goldX = panelX + PANEL_WIDTH - 12 - this.font.width(goldText);
        graphics.text(this.font, goldText, goldX, panelY + 11, 0xFFFFD54F, true);

        graphics.fill(listX, listY, listX + listWidth, listY + listHeight, 0xCC14110E);
        graphics.outline(listX, listY, listWidth, listHeight, 0xFF5A4A3A);

        List<ShopOfferSnapshot> offers = payload.offers();
        if (offers.isEmpty()) {
            Component emptyText = Component.translatable("harvestfestival.shop.empty");
            int textX = listX + (listWidth - this.font.width(emptyText)) / 2;
            int textY = listY + (listHeight - this.font.lineHeight) / 2;
            graphics.text(this.font, emptyText, textX, textY, 0xFFBBBBBB, true);
        } else {
            int visibleEnd = Math.min(offers.size(), scrollOffset + VISIBLE_ROWS);
            for (int idx = scrollOffset; idx < visibleEnd; idx++) {
                int row = idx - scrollOffset;
                ShopOfferSnapshot offer = offers.get(idx);
                int rowY = listY + (row * ROW_HEIGHT);
                boolean hoveredRow = mouseX >= listX && mouseX < listX + listWidth - BUY_BUTTON_WIDTH - 6
                        && mouseY >= rowY && mouseY < rowY + ROW_HEIGHT;
                int rowBg = hoveredRow ? 0x553B3026 : ((row & 1) == 0 ? 0x33241D17 : 0x221A1511);
                graphics.fill(listX + 1, rowY + 1, listX + listWidth - 1, rowY + ROW_HEIGHT - 1, rowBg);

                ItemStack stack = resolveDisplayStack(offer);
                if (!stack.isEmpty()) {
                    graphics.item(stack, listX + 4, rowY + 4);
                    graphics.itemDecorations(this.font, stack, listX + 4, rowY + 4);
                    if (hoveredRow) {
                        graphics.setTooltipForNextFrame(this.font, stack, mouseX, mouseY);
                    }
                }

                Component costText = offer.cost() == 0L
                        ? Component.translatable("harvestfestival.shop.free")
                        : Component.translatable("harvestfestival.shop.price", GOLD_FORMAT.format(offer.cost()));
                int costWidth = this.font.width(costText);
                int buyX = listX + listWidth - BUY_BUTTON_WIDTH - 4;
                int costX = buyX - 6 - costWidth;
                int costColor = payload.playerGold() >= offer.cost() ? 0xFFFFD54F : 0xFFFF6E6E;
                graphics.text(this.font, costText, costX, rowY + 8, costColor, true);

                String rawName = stack.isEmpty() ? offer.itemId().toString() : stack.getHoverName().getString();
                int nameX = listX + 24;
                int maxNameWidth = Math.max(24, costX - nameX - 6);
                String clippedName = clipToWidth(rawName, maxNameWidth);

                if (offer.remainingStock() >= 0) {
                    graphics.text(this.font, clippedName, nameX, rowY + 4, 0xFFFFFFFF, true);
                    Component stockText = offer.remainingStock() == 0
                            ? Component.translatable("harvestfestival.shop.out_of_stock")
                            : Component.translatable("harvestfestival.shop.stock", offer.remainingStock());
                    int stockColor = offer.remainingStock() == 0 ? 0xFFFF6E6E : 0xFFAAAAAA;
                    graphics.text(this.font, stockText, nameX, rowY + 13, stockColor, false);
                } else {
                    graphics.text(this.font, clippedName, nameX, rowY + 8, 0xFFFFFFFF, true);
                }
            }
        }

        if (offers.size() > VISIBLE_ROWS) {
            String rangeLabel = (scrollOffset + 1) + "-" + Math.min(offers.size(), scrollOffset + VISIBLE_ROWS)
                    + "/" + offers.size();
            int rangeWidth = this.font.width(rangeLabel);
            int scrollCenterX = panelX + PANEL_WIDTH - 15;
            graphics.text(this.font, rangeLabel, scrollCenterX - (rangeWidth / 2), listY + (listHeight / 2) - 4,
                    0xFFCCCCCC, false);
        }

        int hintX = panelX + 12;
        int closeX = panelX + PANEL_WIDTH - 68;
        int maxHintWidth = Math.max(24, closeX - hintX - 6);
        String clippedHint = clipToWidth(Component.translatable("harvestfestival.shop.hint.shift").getString(), maxHintWidth);
        graphics.text(this.font, clippedHint, hintX, panelY + PANEL_HEIGHT - 22, 0xFFAAAAAA, false);

        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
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
}
