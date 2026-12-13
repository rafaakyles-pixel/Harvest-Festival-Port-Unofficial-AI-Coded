package harvestfestival;

import harvestfestival.player.PlayerShipping;
import harvestfestival.player.ShippingPrices;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.TransferPreconditions;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;
import org.jspecify.annotations.Nullable;

/**
 * Insert-only, transaction-aware item handler that routes priced items into an online owner's
 * {@link PlayerShipping} queue on root commit.
 */
public final class ShippingItemHandler extends SnapshotJournal<Integer> implements ResourceHandler<ItemResource> {
    private final Supplier<@Nullable IAttachmentHolder> targetSupplier;
    private final ShippingPrices prices;
    private final List<PendingShipment> pending = new ArrayList<>();

    public ShippingItemHandler(Supplier<@Nullable IAttachmentHolder> targetSupplier, ShippingPrices prices) {
        this.targetSupplier = Objects.requireNonNull(targetSupplier, "targetSupplier");
        this.prices = Objects.requireNonNull(prices, "prices");
    }

    @Override
    public int size() {
        return 1;
    }

    @Override
    public ItemResource getResource(int index) {
        Objects.checkIndex(index, 1);
        return ItemResource.EMPTY;
    }

    @Override
    public long getAmountAsLong(int index) {
        Objects.checkIndex(index, 1);
        return 0L;
    }

    @Override
    public boolean isValid(int index, ItemResource resource) {
        Objects.checkIndex(index, 1);
        TransferPreconditions.checkNonEmpty(resource);
        return targetSupplier.get() != null && prices.price(resource.toStack()) > 0;
    }

    @Override
    public long getCapacityAsLong(int index, ItemResource resource) {
        Objects.checkIndex(index, 1);
        if (resource.isEmpty()) {
            return targetSupplier.get() != null ? Item.DEFAULT_MAX_STACK_SIZE : 0L;
        }
        return isValid(index, resource) ? Math.max(1, resource.getMaxStackSize()) : 0L;
    }

    @Override
    public int insert(int index, ItemResource resource, int amount, TransactionContext transaction) {
        Objects.checkIndex(index, 1);
        TransferPreconditions.checkNonEmptyNonNegative(resource, amount);
        if (amount == 0) {
            return 0;
        }
        IAttachmentHolder target = targetSupplier.get();
        if (target == null) {
            return 0;
        }
        ItemStack single = resource.toStack();
        long price = prices.price(single);
        if (price <= 0) {
            return 0;
        }
        int accepted = Math.min(amount, Math.max(1, resource.getMaxStackSize()));
        updateSnapshots(transaction);
        pending.add(new PendingShipment(target, single, price, accepted));
        return accepted;
    }

    @Override
    public int extract(int index, ItemResource resource, int amount, TransactionContext transaction) {
        Objects.checkIndex(index, 1);
        TransferPreconditions.checkNonEmptyNonNegative(resource, amount);
        return 0;
    }

    @Override
    protected Integer createSnapshot() {
        return pending.size();
    }

    @Override
    protected void revertToSnapshot(Integer snapshot) {
        while (pending.size() > snapshot) {
            pending.removeLast();
        }
    }

    @Override
    protected void onRootCommit(Integer originalState) {
        if (pending.isEmpty()) {
            return;
        }
        List<PendingShipment> committed = List.copyOf(pending);
        pending.clear();
        for (PendingShipment shipment : committed) {
            PlayerShipping.depositCommitted(
                    shipment.target(),
                    shipment.singleStack(),
                    shipment.price(),
                    shipment.count()
            );
        }
    }

    private record PendingShipment(IAttachmentHolder target, ItemStack singleStack, long price, int count) {}
}
