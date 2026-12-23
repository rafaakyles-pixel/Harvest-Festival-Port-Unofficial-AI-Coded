package harvestfestival.shops;

import harvestfestival.shops.ShopOfferSnapshot.MaterialCost;
import harvestfestival.shops.ShopOfferSnapshot.OfferKind;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

/** Pure, client-agnostic state and math model for {@code NpcShopScreen}. */
public final class NpcShopModel {
    public static final int VISIBLE_ROWS = 6;
    public static final int BULK_BUY_MAX = 10;
    public static final int BULK_SELL_MAX = 10;
    public static final int FEEDBACK_DURATION_TICKS = 45;
    private static final int MIN_THUMB_HEIGHT = 14;
    private static final DecimalFormat GOLD_FORMAT =
            new DecimalFormat("#,###", DecimalFormatSymbols.getInstance(Locale.ENGLISH));

    public enum Mode {
        BUY,
        SELL
    }

    public enum Availability {
        AVAILABLE,
        OUT_OF_STOCK,
        INSUFFICIENT_GOLD,
        INSUFFICIENT_MATERIALS,
        INSUFFICIENT_ITEMS
    }

    public enum FeedbackKind {
        BUY,
        SELL,
        DEMOLISH
    }

    public record ScrollbarMetrics(int thumbY, int thumbHeight) {}

    public record PurchaseFeedback(String listingId, int quantity, int remainingTicks, FeedbackKind kind, long goldDelta) {
        public PurchaseFeedback(String listingId, int quantity, int remainingTicks) {
            this(listingId, quantity, remainingTicks, FeedbackKind.BUY, 0L);
        }
    }

    private Mode mode = Mode.BUY;
    private int scrollOffset;
    private int selectedIndex;
    private String pendingListingId;
    private int pendingQuantity;
    private FeedbackKind pendingKind;
    private long pendingGoldDelta;
    private ShopOfferSnapshot pendingDemolition;
    private PurchaseFeedback feedback;

    public Mode mode() {
        return mode;
    }

    public int scrollOffset() {
        return scrollOffset;
    }

    public int selectedIndex() {
        return selectedIndex;
    }

    public PurchaseFeedback activeFeedback() {
        return feedback;
    }

    public Optional<ShopOfferSnapshot> pendingDemolitionOffer() {
        return Optional.ofNullable(pendingDemolition);
    }

    public boolean hasPendingDemolition() {
        return pendingDemolition != null;
    }

    public void requestDemolitionConfirmation(ShopOfferSnapshot offer) {
        if (offer == null || !offer.isDemolition()) {
            return;
        }
        this.pendingDemolition = offer;
    }

    public void cancelDemolitionConfirmation() {
        this.pendingDemolition = null;
    }

    public Optional<ShopOfferSnapshot> consumeDemolitionConfirmation() {
        Optional<ShopOfferSnapshot> confirmed = Optional.ofNullable(pendingDemolition);
        this.pendingDemolition = null;
        return confirmed;
    }

    public boolean setMode(Mode nextMode, int nextListSize) {
        Objects.requireNonNull(nextMode, "nextMode");
        if (this.mode == nextMode) {
            return false;
        }
        this.mode = nextMode;
        this.scrollOffset = 0;
        this.selectedIndex = 0;
        this.pendingDemolition = null;
        clearPendingAttempt();
        syncOffers(nextListSize);
        return true;
    }

    public boolean toggleMode(boolean canSell, int buyCount, int sellRowCount) {
        if (!canSell) {
            return false;
        }
        if (mode == Mode.BUY) {
            return setMode(Mode.SELL, sellRowCount);
        }
        return setMode(Mode.BUY, buyCount);
    }

    public static int sellRowCount(OpenShopPayload payload) {
        if (payload == null) {
            return 0;
        }
        return payload.demolishOffers().size() + payload.sellEntries().size();
    }

    public void clearPendingAttempt() {
        this.pendingListingId = null;
        this.pendingQuantity = 0;
        this.pendingKind = null;
        this.pendingGoldDelta = 0L;
    }

    public static int maxScrollOffset(int offerCount) {
        return Math.max(0, offerCount - VISIBLE_ROWS);
    }

    public void syncOffers(int offerCount) {
        if (offerCount <= 0) {
            scrollOffset = 0;
            selectedIndex = 0;
            return;
        }
        selectedIndex = Math.clamp(selectedIndex, 0, offerCount - 1);
        scrollOffset = Math.clamp(scrollOffset, 0, maxScrollOffset(offerCount));
        ensureSelectionVisible(offerCount);
    }

    public boolean moveSelection(int delta, int offerCount) {
        if (offerCount <= 0 || delta == 0) {
            return false;
        }
        int next = Math.clamp(selectedIndex + delta, 0, offerCount - 1);
        if (next == selectedIndex) {
            return false;
        }
        selectedIndex = next;
        ensureSelectionVisible(offerCount);
        return true;
    }

    public boolean selectIndex(int index, int offerCount) {
        if (offerCount <= 0) {
            return false;
        }
        int clamped = Math.clamp(index, 0, offerCount - 1);
        if (clamped == selectedIndex) {
            return false;
        }
        selectedIndex = clamped;
        ensureSelectionVisible(offerCount);
        return true;
    }

    public boolean selectFirst(int offerCount) {
        return selectIndex(0, offerCount);
    }

    public boolean selectLast(int offerCount) {
        return offerCount > 0 && selectIndex(offerCount - 1, offerCount);
    }

    public boolean scroll(int delta, int offerCount) {
        if (offerCount <= 0 || delta == 0) {
            return false;
        }
        int maxScroll = maxScrollOffset(offerCount);
        int nextScroll = Math.clamp(scrollOffset + delta, 0, maxScroll);
        if (nextScroll == scrollOffset) {
            return false;
        }
        scrollOffset = nextScroll;
        int visibleEnd = Math.min(offerCount - 1, scrollOffset + VISIBLE_ROWS - 1);
        selectedIndex = Math.clamp(selectedIndex, scrollOffset, visibleEnd);
        return true;
    }

    public boolean pageScroll(int direction, int offerCount) {
        if (direction == 0) {
            return false;
        }
        return scroll(direction > 0 ? VISIBLE_ROWS : -VISIBLE_ROWS, offerCount);
    }

    private void ensureSelectionVisible(int offerCount) {
        int maxScroll = maxScrollOffset(offerCount);
        if (selectedIndex < scrollOffset) {
            scrollOffset = selectedIndex;
        } else if (selectedIndex >= scrollOffset + VISIBLE_ROWS) {
            scrollOffset = selectedIndex - VISIBLE_ROWS + 1;
        }
        scrollOffset = Math.clamp(scrollOffset, 0, maxScroll);
    }

    public static boolean canPurchase(ShopOfferSnapshot offer, long playerGold) {
        return availability(offer, playerGold) == Availability.AVAILABLE;
    }

    /** Returns true only when an offer genuinely costs nothing (no gold and no materials). */
    public static boolean shouldDisplayFreeLabel(ShopOfferSnapshot offer) {
        return offer != null && !offer.isDemolition() && offer.cost() == 0L && !offer.hasMaterials();
    }

    public static Availability availability(ShopOfferSnapshot offer, long playerGold) {
        Objects.requireNonNull(offer, "offer");
        if (offer.isDemolition()) {
            return Availability.AVAILABLE;
        }
        if (offer.remainingStock() == 0) {
            return Availability.OUT_OF_STOCK;
        }
        if (playerGold < offer.cost()) {
            return Availability.INSUFFICIENT_GOLD;
        }
        for (MaterialCost mat : offer.materials()) {
            if (!mat.isSatisfied(1)) {
                return Availability.INSUFFICIENT_MATERIALS;
            }
        }
        return Availability.AVAILABLE;
    }

    public static int computePurchaseQuantity(ShopOfferSnapshot offer, long playerGold, boolean shiftDown) {
        if (!canPurchase(offer, playerGold)) {
            return 0;
        }
        if (offer.kind() != OfferKind.ITEM) {
            return 1;
        }
        if (!shiftDown) {
            return 1;
        }
        int qty = BULK_BUY_MAX;
        if (offer.remainingStock() >= 0) {
            qty = Math.min(qty, offer.remainingStock());
        }
        if (offer.cost() > 0L) {
            long maxAffordable = Math.max(0L, playerGold) / offer.cost();
            qty = (int) Math.min(qty, maxAffordable);
        }
        for (MaterialCost mat : offer.materials()) {
            qty = Math.min(qty, mat.maxAffordableQuantity());
        }
        return Math.max(1, qty);
    }

    public static Availability sellAvailability(ShopSellEntrySnapshot entry) {
        Objects.requireNonNull(entry, "entry");
        if (entry.remainingStock() == 0) {
            return Availability.OUT_OF_STOCK;
        }
        if (entry.ownedCount() <= 0) {
            return Availability.INSUFFICIENT_ITEMS;
        }
        return Availability.AVAILABLE;
    }

    public static boolean canSell(ShopSellEntrySnapshot entry) {
        return sellAvailability(entry) == Availability.AVAILABLE;
    }

    public static int computeSellQuantity(ShopSellEntrySnapshot entry, boolean shiftDown) {
        if (!canSell(entry)) {
            return 0;
        }
        if (!shiftDown) {
            return 1;
        }
        int qty = Math.min(BULK_SELL_MAX, entry.ownedCount());
        if (entry.remainingStock() >= 0) {
            qty = Math.min(qty, entry.remainingStock());
        }
        return Math.max(1, qty);
    }

    public static long totalCost(ShopOfferSnapshot offer, int quantity) {
        Objects.requireNonNull(offer, "offer");
        if (quantity <= 0 || offer.cost() <= 0L) {
            return 0L;
        }
        long cost = offer.cost();
        if (cost > Long.MAX_VALUE / quantity) {
            return Long.MAX_VALUE;
        }
        return cost * quantity;
    }

    public static long totalSellGain(ShopSellEntrySnapshot entry, int quantity) {
        Objects.requireNonNull(entry, "entry");
        if (quantity <= 0 || entry.unitPrice() <= 0L) {
            return 0L;
        }
        long price = entry.unitPrice();
        if (price > Long.MAX_VALUE / quantity) {
            return Long.MAX_VALUE;
        }
        return price * quantity;
    }

    public static String formatGold(long amount) {
        return GOLD_FORMAT.format(amount);
    }

    public static ScrollbarMetrics computeScrollbar(
            int trackY, int trackHeight, int offerCount, int visibleRows, int scrollOffset) {
        if (trackHeight <= 0 || offerCount <= visibleRows || visibleRows <= 0) {
            return new ScrollbarMetrics(trackY, Math.max(0, trackHeight));
        }
        int minThumb = Math.min(MIN_THUMB_HEIGHT, trackHeight);
        int rawThumbHeight = (int) Math.round((double) visibleRows * trackHeight / offerCount);
        int thumbHeight = Math.clamp(rawThumbHeight, minThumb, trackHeight);
        int maxScroll = offerCount - visibleRows;
        int clampedOffset = Math.clamp(scrollOffset, 0, maxScroll);
        int travel = Math.max(0, trackHeight - thumbHeight);
        int thumbY = trackY + (maxScroll == 0 ? 0 : (int) Math.round((double) clampedOffset * travel / maxScroll));
        return new ScrollbarMetrics(thumbY, thumbHeight);
    }

    public void recordPurchaseAttempt(String listingId, int quantity) {
        if (listingId == null || listingId.isEmpty() || quantity <= 0) {
            clearPendingAttempt();
            return;
        }
        this.pendingListingId = listingId;
        this.pendingQuantity = quantity;
        this.pendingKind = FeedbackKind.BUY;
        this.pendingGoldDelta = 0L;
    }

    public void recordSaleAttempt(String entryId, int quantity, long expectedGain) {
        if (entryId == null || entryId.isEmpty() || quantity <= 0) {
            clearPendingAttempt();
            return;
        }
        this.pendingListingId = entryId;
        this.pendingQuantity = quantity;
        this.pendingKind = FeedbackKind.SELL;
        this.pendingGoldDelta = Math.max(0L, expectedGain);
    }

    public void recordDemolitionAttempt(String listingId, long expectedRefund) {
        if (listingId == null || listingId.isEmpty()) {
            clearPendingAttempt();
            return;
        }
        this.pendingListingId = listingId;
        this.pendingQuantity = 1;
        this.pendingKind = FeedbackKind.DEMOLISH;
        this.pendingGoldDelta = Math.max(0L, expectedRefund);
    }

    public boolean onSnapshotRefreshed(OpenShopPayload previous, OpenShopPayload next) {
        Objects.requireNonNull(next, "next");
        if (!next.canSell() && mode == Mode.SELL) {
            mode = Mode.BUY;
            scrollOffset = 0;
            selectedIndex = 0;
        }
        if (pendingDemolition != null && findOffer(next.demolishOffers(), pendingDemolition.listingId()) == null) {
            pendingDemolition = null;
        }
        int activeCount = mode == Mode.SELL ? sellRowCount(next) : next.offers().size();
        syncOffers(activeCount);

        if (pendingListingId == null || pendingQuantity <= 0 || previous == null) {
            clearPendingAttempt();
            return false;
        }
        String listingId = pendingListingId;
        int attemptedQty = pendingQuantity;
        FeedbackKind kind = pendingKind == null ? FeedbackKind.BUY : pendingKind;
        long goldDelta = pendingGoldDelta;
        clearPendingAttempt();

        boolean confirmed = false;
        if (kind == FeedbackKind.BUY) {
            ShopOfferSnapshot prevOffer = findOffer(previous.offers(), listingId);
            ShopOfferSnapshot nextOffer = findOffer(next.offers(), listingId);
            if (prevOffer != null) {
                if (prevOffer.cost() > 0L) {
                    confirmed = next.playerGold() < previous.playerGold();
                } else if (prevOffer.remainingStock() >= 0) {
                    confirmed = nextOffer == null || nextOffer.remainingStock() < prevOffer.remainingStock();
                } else if (prevOffer.hasMaterials()) {
                    confirmed = nextOffer == null || materialsDecreased(prevOffer, nextOffer);
                } else {
                    confirmed = true;
                }
            }
        } else if (kind == FeedbackKind.SELL) {
            ShopSellEntrySnapshot prevEntry = findSellEntry(previous.sellEntries(), listingId);
            ShopSellEntrySnapshot nextEntry = findSellEntry(next.sellEntries(), listingId);
            if (prevEntry != null) {
                confirmed = next.playerGold() > previous.playerGold()
                        || nextEntry == null
                        || nextEntry.ownedCount() < prevEntry.ownedCount();
            }
        } else if (kind == FeedbackKind.DEMOLISH) {
            ShopOfferSnapshot prevDemo = findOffer(previous.demolishOffers(), listingId);
            ShopOfferSnapshot nextDemo = findOffer(next.demolishOffers(), listingId);
            confirmed = prevDemo != null && (nextDemo == null || next.playerGold() > previous.playerGold());
        }

        if (confirmed) {
            this.feedback = new PurchaseFeedback(listingId, attemptedQty, FEEDBACK_DURATION_TICKS, kind, goldDelta);
        }
        return confirmed;
    }

    public void tickFeedback() {
        if (feedback == null) {
            return;
        }
        if (feedback.remainingTicks() <= 1) {
            feedback = null;
        } else {
            feedback = new PurchaseFeedback(
                    feedback.listingId(),
                    feedback.quantity(),
                    feedback.remainingTicks() - 1,
                    feedback.kind(),
                    feedback.goldDelta());
        }
    }

    private static boolean materialsDecreased(ShopOfferSnapshot prev, ShopOfferSnapshot next) {
        int count = Math.min(prev.materials().size(), next.materials().size());
        for (int i = 0; i < count; i++) {
            if (next.materials().get(i).ownedCount() < prev.materials().get(i).ownedCount()) {
                return true;
            }
        }
        return false;
    }

    private static ShopOfferSnapshot findOffer(List<ShopOfferSnapshot> offers, String listingId) {
        for (ShopOfferSnapshot offer : offers) {
            if (offer.listingId().equals(listingId)) {
                return offer;
            }
        }
        return null;
    }

    private static ShopSellEntrySnapshot findSellEntry(List<ShopSellEntrySnapshot> entries, String entryId) {
        for (ShopSellEntrySnapshot entry : entries) {
            if (entry.entryId().equals(entryId)) {
                return entry;
            }
        }
        return null;
    }
}
