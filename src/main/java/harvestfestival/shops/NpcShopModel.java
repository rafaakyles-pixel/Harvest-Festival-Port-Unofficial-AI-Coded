package harvestfestival.shops;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/** Pure, client-agnostic state and math model for {@code NpcShopScreen}. */
public final class NpcShopModel {
    public static final int VISIBLE_ROWS = 6;
    public static final int BULK_BUY_MAX = 10;
    public static final int FEEDBACK_DURATION_TICKS = 45;
    private static final int MIN_THUMB_HEIGHT = 14;
    private static final DecimalFormat GOLD_FORMAT =
            new DecimalFormat("#,###", DecimalFormatSymbols.getInstance(Locale.ENGLISH));

    public enum Availability {
        AVAILABLE,
        OUT_OF_STOCK,
        INSUFFICIENT_GOLD
    }

    public record ScrollbarMetrics(int thumbY, int thumbHeight) {}

    public record PurchaseFeedback(String listingId, int quantity, int remainingTicks) {}

    private int scrollOffset;
    private int selectedIndex;
    private String pendingListingId;
    private int pendingQuantity;
    private PurchaseFeedback feedback;

    public int scrollOffset() {
        return scrollOffset;
    }

    public int selectedIndex() {
        return selectedIndex;
    }

    public PurchaseFeedback activeFeedback() {
        return feedback;
    }

    public void clearPendingAttempt() {
        this.pendingListingId = null;
        this.pendingQuantity = 0;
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

    public static Availability availability(ShopOfferSnapshot offer, long playerGold) {
        Objects.requireNonNull(offer, "offer");
        if (offer.remainingStock() == 0) {
            return Availability.OUT_OF_STOCK;
        }
        if (playerGold < offer.cost()) {
            return Availability.INSUFFICIENT_GOLD;
        }
        return Availability.AVAILABLE;
    }

    public static int computePurchaseQuantity(ShopOfferSnapshot offer, long playerGold, boolean shiftDown) {
        if (!canPurchase(offer, playerGold)) {
            return 0;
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
    }

    public boolean onSnapshotRefreshed(OpenShopPayload previous, OpenShopPayload next) {
        Objects.requireNonNull(next, "next");
        syncOffers(next.offers().size());
        if (pendingListingId == null || pendingQuantity <= 0 || previous == null) {
            clearPendingAttempt();
            return false;
        }
        String listingId = pendingListingId;
        int attemptedQty = pendingQuantity;
        clearPendingAttempt();

        ShopOfferSnapshot prevOffer = findOffer(previous.offers(), listingId);
        ShopOfferSnapshot nextOffer = findOffer(next.offers(), listingId);
        boolean confirmed = false;
        if (prevOffer != null) {
            if (prevOffer.cost() > 0L) {
                confirmed = next.playerGold() < previous.playerGold();
            } else if (prevOffer.remainingStock() >= 0) {
                confirmed = nextOffer == null || nextOffer.remainingStock() < prevOffer.remainingStock();
            } else {
                confirmed = true;
            }
        }
        if (confirmed) {
            this.feedback = new PurchaseFeedback(listingId, attemptedQty, FEEDBACK_DURATION_TICKS);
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
            feedback = new PurchaseFeedback(feedback.listingId(), feedback.quantity(), feedback.remainingTicks() - 1);
        }
    }

    private static ShopOfferSnapshot findOffer(List<ShopOfferSnapshot> offers, String listingId) {
        for (ShopOfferSnapshot offer : offers) {
            if (offer.listingId().equals(listingId)) {
                return offer;
            }
        }
        return null;
    }
}
