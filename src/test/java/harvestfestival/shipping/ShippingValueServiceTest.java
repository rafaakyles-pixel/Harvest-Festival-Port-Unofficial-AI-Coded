package harvestfestival.shipping;

import harvestfestival.economy.PlayerGold;
import harvestfestival.player.PlayerTracking;
import harvestfestival.player.TrackingData;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.attachment.AttachmentHolder;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ShippingValueServiceTest {
    private static final Identifier STICK_ID = Identifier.withDefaultNamespace("stick");
    private static final Identifier APPLE_ID = Identifier.withDefaultNamespace("apple");

    @BeforeAll
    static void bindItemComponents() {
        for (Item item : List.of(Items.STICK, Items.APPLE)) {
            item.builtInRegistryHolder().bindComponents(
                    DataComponentMap.builder().set(DataComponents.MAX_STACK_SIZE, 64).build());
        }
    }

    @Test
    void registerOverrideAndResetAffectDepositDropAndHopper() {
        ShippingValueService.reset();
        assertSame(ShippingValueService.defaultService(), ShippingValueService.get());
        assertThrows(NullPointerException.class, () -> ShippingValueService.register(null));

        var holder = new HolderFixture();
        UUID ownerId = UUID.randomUUID();
        Map<UUID, IAttachmentHolder> online = Map.of(ownerId, holder);
        var boxEntity = new ShippingBoxBlockEntity(BlockPos.ZERO, ShippingContent.SHIPPING_BOX.get().defaultBlockState());
        var handler = boxEntity.createItemHandler(() -> holder);

        try {
            // Unpriced stick is rejected by default service across all three paths.
            ItemStack unpriced = new ItemStack(Items.STICK, 2);
            assertFalse(PlayerShipping.depositInto(holder, unpriced));
            assertFalse(ShippingBoxBlock.collectDroppedUnit(
                    null, ownerId, online::get, unpriced, ShippingValueService.get()));
            assertFalse(handler.isValid(0, ItemResource.of(unpriced)));

            // Register custom override -> deposit, drop, and box handler all use it.
            ShippingValueService.register(stack -> stack.is(Items.STICK) ? 75L : 0L);
            assertTrue(PlayerShipping.depositInto(holder, unpriced));
            assertEquals(1, unpriced.getCount());
            assertTrue(ShippingBoxBlock.collectDroppedUnit(
                    null, ownerId, online::get, unpriced, ShippingValueService.get()));
            assertTrue(unpriced.isEmpty());

            ItemResource stickResource = ItemResource.of(new ItemStack(Items.STICK, 1));
            assertTrue(handler.isValid(0, stickResource));
            try (Transaction tx = Transaction.openRoot()) {
                assertEquals(2, handler.insert(0, stickResource, 2, tx));
                tx.commit();
            }
            assertEquals(4, holder.getData(PlayerShipping.QUEUE).entries().size());
            assertEquals(300L, holder.getData(PlayerShipping.QUEUE).total());
        } finally {
            ShippingValueService.reset();
        }

        assertSame(ShippingValueService.defaultService(), ShippingValueService.get());
        ItemStack afterReset = new ItemStack(Items.STICK, 1);
        assertFalse(PlayerShipping.depositInto(holder, afterReset));
        assertFalse(handler.isValid(0, ItemResource.of(afterReset)));
    }

    @Test
    void shippedBatchListenerReceivesAggregatedCountsWithoutDisplacingDefaultTracking() {
        record ObservedBatch(Map<Identifier, Long> counts, long totalGold) {}
        var observed = new ArrayList<ObservedBatch>();
        PlayerShipping.ShippedBatchListener listener = (h, counts, totalGold) -> {
            observed.add(new ObservedBatch(counts, totalGold));
            assertThrows(UnsupportedOperationException.class, () -> counts.put(APPLE_ID, 99L));
        };

        var holder = new HolderFixture();
        ShippingValueService.register(stack -> {
            if (stack.is(Items.STICK)) return 25L;
            if (stack.is(Items.APPLE)) return 100L;
            return 0L;
        });

        try {
            PlayerShipping.addShippedListener(listener);
            // Duplicate registration should be idempotent.
            PlayerShipping.addShippedListener(listener);

            assertTrue(PlayerShipping.depositInto(holder, new ItemStack(Items.STICK, 2)));
            assertTrue(PlayerShipping.depositInto(holder, new ItemStack(Items.STICK, 1)));
            assertTrue(PlayerShipping.depositInto(holder, new ItemStack(Items.APPLE, 1)));

            Optional<MorningShippingSummaryPayload> summary = PlayerShipping.pay(holder);
            assertTrue(summary.isPresent());
            assertEquals(150L, holder.getData(PlayerGold.GOLD));

            // Temporary listener observed exactly once with immutable aggregated counts.
            assertEquals(1, observed.size());
            assertEquals(Map.of(STICK_ID, 2L, APPLE_ID, 1L), observed.getFirst().counts());
            assertEquals(150L, observed.getFirst().totalGold());

            // Default tracking listener registered in HarvestFestival remains active.
            TrackingData tracking = holder.getData(PlayerTracking.TRACKING);
            assertTrue(tracking.hasObtained(STICK_ID));
            assertTrue(tracking.hasObtained(APPLE_ID));
            assertEquals(2L, tracking.shippedCount(STICK_ID));
            assertEquals(1L, tracking.shippedCount(APPLE_ID));
        } finally {
            PlayerShipping.removeShippedListener(listener);
            ShippingValueService.reset();
        }

        // Removed listener is no longer notified, while default tracking continues working.
        ShippingValueService.register(stack -> stack.is(Items.APPLE) ? 50L : 0L);
        try {
            assertTrue(PlayerShipping.depositInto(holder, new ItemStack(Items.APPLE, 1)));
            assertTrue(PlayerShipping.pay(holder).isPresent());
            assertEquals(1, observed.size());
            assertEquals(200L, holder.getData(PlayerGold.GOLD));
            assertEquals(2L, holder.getData(PlayerTracking.TRACKING).shippedCount(APPLE_ID));
        } finally {
            ShippingValueService.reset();
        }
    }

    private static final class HolderFixture extends AttachmentHolder {}
}
