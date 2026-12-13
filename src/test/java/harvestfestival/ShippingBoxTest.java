package harvestfestival;

import harvestfestival.player.MorningShippingSummaryPayload;
import harvestfestival.player.PlayerGold;
import harvestfestival.player.PlayerShipping;
import harvestfestival.player.PlayerTracking;
import harvestfestival.player.ShippingPrices;
import harvestfestival.player.TrackingData;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.attachment.AttachmentHolder;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ShippingBoxTest {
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
    void blockEntityPersistsOptionalOwnerAndExposesCapabilityAndReducedShape() {
        AABB bounds = ShippingBoxBlock.SHAPE.bounds();
        assertEquals(new AABB(0.0, 0.0, 0.0, 1.0, 0.6, 1.0), bounds);

        var registry = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        var state = ShippingContent.SHIPPING_BOX.get().defaultBlockState();
        var entity = new ShippingBoxBlockEntity(BlockPos.ZERO, state);
        assertNull(entity.owner());

        // Registered capability returns the same item handler on all 6 faces and null.
        var faces = new ArrayList<Direction>(List.of(Direction.values()));
        faces.add(null);
        for (Direction face : faces) {
            assertSame(entity.itemHandler(), Capabilities.Item.BLOCK.getCapability(
                    null, BlockPos.ZERO, state, entity, face));
        }

        // Null owner is omitted from ValueOutput and clears previous owner on reload.
        var emptyOut = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registry);
        entity.saveAdditional(emptyOut);
        CompoundTag emptyTag = emptyOut.buildResult();
        assertFalse(emptyTag.contains(ShippingBoxBlockEntity.OWNER_KEY));

        UUID ownerId = UUID.fromString("12345678-1234-4321-8765-123456789abc");
        entity.setOwner(ownerId);
        assertEquals(ownerId, entity.owner());

        var out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registry);
        entity.saveAdditional(out);
        CompoundTag savedTag = out.buildResult();
        assertTrue(savedTag.contains(ShippingBoxBlockEntity.OWNER_KEY));

        var viaValueInput = new ShippingBoxBlockEntity(BlockPos.ZERO, state);
        viaValueInput.loadAdditional(TagValueInput.create(ProblemReporter.DISCARDING, registry, savedTag));
        assertEquals(ownerId, viaValueInput.owner());

        // Loading an empty input clears any previously assigned owner.
        viaValueInput.loadAdditional(TagValueInput.create(ProblemReporter.DISCARDING, registry, emptyTag));
        assertNull(viaValueInput.owner());

        // Full BlockEntity saveWithFullMetadata + loadStatic round-trip.
        var fullTag = entity.saveWithFullMetadata(registry);
        var restored = (ShippingBoxBlockEntity) BlockEntity.loadStatic(BlockPos.ZERO, state, fullTag, registry);
        assertNotNull(restored);
        assertEquals(ownerId, restored.owner());
    }

    @Test
    void dropResolutionPrioritizesOnlineThrowerOverBoxOwnerAndRejectsOfflineOrUnpriced() {
        UUID throwerId = UUID.randomUUID();
        UUID ownerId = UUID.randomUUID();
        var throwerHolder = new HolderFixture();
        var ownerHolder = new HolderFixture();
        Map<UUID, IAttachmentHolder> online = Map.of(throwerId, throwerHolder, ownerId, ownerHolder);

        // Thrower online + owner online -> thrower wins.
        assertSame(throwerHolder, ShippingBoxBlock.resolveDropRecipient(throwerId, ownerId, online::get));
        // Thrower absent or offline -> falls back to online box owner.
        assertSame(ownerHolder, ShippingBoxBlock.resolveDropRecipient(null, ownerId, online::get));
        UUID offlineId = UUID.randomUUID();
        assertSame(ownerHolder, ShippingBoxBlock.resolveDropRecipient(offlineId, ownerId, online::get));
        // Box has no owner, thrower online -> thrower wins.
        assertSame(throwerHolder, ShippingBoxBlock.resolveDropRecipient(throwerId, null, online::get));
        // Both offline or absent -> null.
        assertNull(ShippingBoxBlock.resolveDropRecipient(offlineId, null, online::get));
        assertNull(ShippingBoxBlock.resolveDropRecipient(null, offlineId, online::get));

        // Rejects empty, unpriced, zero, and negative without consuming.
        for (ItemStack invalid : List.of(
                ItemStack.EMPTY,
                new ItemStack(Items.STICK, 2),
                pricedStack(Items.STICK, 2, 0L),
                pricedStack(Items.STICK, 2, -5L))) {
            int before = invalid.getCount();
            assertFalse(ShippingBoxBlock.collectDroppedUnit(
                    throwerId, ownerId, online::get, invalid, ShippingPrices.INSTANCE));
            assertEquals(before, invalid.getCount());
        }

        // Rejects when resolved recipient is offline without consuming.
        ItemStack priced = pricedStack(Items.STICK, 2, 35L);
        assertFalse(ShippingBoxBlock.collectDroppedUnit(
                offlineId, offlineId, online::get, priced, ShippingPrices.INSTANCE));
        assertEquals(2, priced.getCount());

        // Consumes 1 unit per collision into thrower queue, leaving owner untouched.
        assertTrue(ShippingBoxBlock.collectDroppedUnit(
                throwerId, ownerId, online::get, priced, ShippingPrices.INSTANCE));
        assertEquals(1, priced.getCount());
        assertEquals(35L, throwerHolder.getData(PlayerShipping.QUEUE).total());
        assertTrue(ownerHolder.getData(PlayerShipping.QUEUE).entries().isEmpty());

        assertTrue(ShippingBoxBlock.collectDroppedUnit(
                throwerId, ownerId, online::get, priced, ShippingPrices.INSTANCE));
        assertTrue(priced.isEmpty());
        assertEquals(70L, throwerHolder.getData(PlayerShipping.QUEUE).total());
    }

    @Test
    void hopperHandlerEnforcesTransactionsOwnershipPricingAndExtractZero() {
        var onlineOwner = new AtomicReference<IAttachmentHolder>(null);
        var handler = new ShippingItemHandler(onlineOwner::get, ShippingPrices.INSTANCE);

        ItemResource pricedStick = ItemResource.of(pricedStack(Items.STICK, 1, 25L));
        ItemResource unpricedStick = ItemResource.of(new ItemStack(Items.STICK, 1));
        ItemResource zeroStick = ItemResource.of(pricedStack(Items.STICK, 1, 0L));
        ItemResource negativeStick = ItemResource.of(pricedStack(Items.STICK, 1, -10L));

        // Absent/offline owner rejects everything and reports full/invalid so hoppers skip cleanly.
        assertEquals(1, handler.size());
        assertEquals(ItemResource.EMPTY, handler.getResource(0));
        assertEquals(0L, handler.getAmountAsLong(0));
        assertFalse(handler.isValid(0, pricedStick));
        assertEquals(0L, handler.getCapacityAsLong(0, ItemResource.EMPTY));
        assertEquals(0L, handler.getCapacityAsLong(0, pricedStick));
        assertTrue(ResourceHandlerUtil.isFull(handler));
        try (Transaction tx = Transaction.openRoot()) {
            assertEquals(0, handler.insert(0, pricedStick, 1, tx));
            tx.commit();
        }

        // Connect owner: now capacity > 0 and valid items are accepted.
        var holder = new HolderFixture();
        onlineOwner.set(holder);
        assertFalse(ResourceHandlerUtil.isFull(handler));
        assertEquals(64L, handler.getCapacityAsLong(0, ItemResource.EMPTY));
        assertTrue(handler.isValid(0, pricedStick));
        assertFalse(handler.isValid(0, unpricedStick));
        assertFalse(handler.isValid(0, zeroStick));
        assertFalse(handler.isValid(0, negativeStick));

        // Rejects unpriced/zero/negative/0-amount even with online owner.
        try (Transaction tx = Transaction.openRoot()) {
            assertEquals(0, handler.insert(0, unpricedStick, 5, tx));
            assertEquals(0, handler.insert(0, zeroStick, 5, tx));
            assertEquals(0, handler.insert(0, negativeStick, 5, tx));
            assertEquals(0, handler.insert(0, pricedStick, 0, tx));
            assertEquals(0, handler.extract(0, pricedStick, 5, tx));
            tx.commit();
        }
        assertTrue(holder.getData(PlayerShipping.QUEUE).entries().isEmpty());

        // Simulation (close without commit) leaves queue untouched.
        try (Transaction tx = Transaction.openRoot()) {
            assertEquals(1, handler.insert(0, pricedStick, 1, tx));
        }
        assertTrue(holder.getData(PlayerShipping.QUEUE).entries().isEmpty());

        // Nested aborted branch reverts only the aborted inner transaction.
        try (Transaction outer = Transaction.openRoot()) {
            assertEquals(1, handler.insert(0, pricedStick, 1, outer));
            try (Transaction inner = Transaction.open(outer)) {
                assertEquals(5, handler.insert(0, pricedStick, 5, inner));
                // inner aborted (not committed)
            }
            outer.commit();
        }
        assertEquals(1, holder.getData(PlayerShipping.QUEUE).entries().size());
        assertEquals(25L, holder.getData(PlayerShipping.QUEUE).total());

        // Outer aborted transaction reverts committed inner branch.
        try (Transaction outer = Transaction.openRoot()) {
            try (Transaction inner = Transaction.open(outer)) {
                assertEquals(3, handler.insert(0, pricedStick, 3, inner));
                inner.commit();
            }
            // outer aborted
        }
        assertEquals(1, holder.getData(PlayerShipping.QUEUE).entries().size());

        // Batch insertion and clamping at maxStackSize (100 -> 64).
        try (Transaction tx = Transaction.openRoot()) {
            assertEquals(64, handler.insert(0, pricedStick, 100, tx));
            tx.commit();
        }
        assertEquals(65, holder.getData(PlayerShipping.QUEUE).entries().size());
        assertEquals(65L * 25L, holder.getData(PlayerShipping.QUEUE).total());

        // Partial move from a source ItemStacksResourceHandler leaves remainder intact.
        var source = new ItemStacksResourceHandler(1);
        source.set(0, pricedStick, 10);
        try (Transaction tx = Transaction.openRoot()) {
            int moved = ResourceHandlerUtil.move(source, handler, r -> true, 4, tx);
            assertEquals(4, moved);
            tx.commit();
        }
        assertEquals(6L, source.getAmountAsLong(0));
        assertEquals(69, holder.getData(PlayerShipping.QUEUE).entries().size());

        // Handler always stays non-extractable and reports empty contents.
        assertEquals(ItemResource.EMPTY, handler.getResource(0));
        assertEquals(0L, handler.getAmountAsLong(0));
        try (Transaction tx = Transaction.openRoot()) {
            assertEquals(0, handler.extract(0, pricedStick, 64, tx));
        }

        // Disconnect owner again -> refuses insertion immediately without altering existing queue.
        onlineOwner.set(null);
        assertTrue(ResourceHandlerUtil.isFull(handler));
        try (Transaction tx = Transaction.openRoot()) {
            assertEquals(0, handler.insert(0, pricedStick, 1, tx));
            tx.commit();
        }
        assertEquals(69, holder.getData(PlayerShipping.QUEUE).entries().size());
    }

    @Test
    void hopperAndDropDepositsIntegrateWithPayTrackingAndSummary() {
        UUID ownerId = UUID.randomUUID();
        var holder = new HolderFixture();
        Map<UUID, IAttachmentHolder> online = Map.of(ownerId, holder);
        var handler = new ShippingItemHandler(() -> holder, ShippingPrices.INSTANCE);

        // 3 sticks at 25G each via hopper handler + 2 apples at 100G each via drop helper = 275G.
        ItemResource stickResource = ItemResource.of(pricedStack(Items.STICK, 1, 25L));
        try (Transaction tx = Transaction.openRoot()) {
            assertEquals(3, handler.insert(0, stickResource, 3, tx));
            tx.commit();
        }
        ItemStack droppedApples = pricedStack(Items.APPLE, 2, 100L);
        assertTrue(ShippingBoxBlock.collectDroppedUnit(null, ownerId, online::get, droppedApples, ShippingPrices.INSTANCE));
        assertTrue(ShippingBoxBlock.collectDroppedUnit(null, ownerId, online::get, droppedApples, ShippingPrices.INSTANCE));
        assertTrue(droppedApples.isEmpty());

        Optional<MorningShippingSummaryPayload> summary = PlayerShipping.pay(holder);
        assertTrue(summary.isPresent());
        assertEquals(
                new MorningShippingSummaryPayload(
                        List.of(
                                new MorningShippingSummaryPayload.Entry(STICK_ID, 3, 75L),
                                new MorningShippingSummaryPayload.Entry(APPLE_ID, 2, 200L)
                        ),
                        275L
                ),
                summary.get()
        );
        assertEquals(275L, holder.getData(PlayerGold.GOLD));
        assertTrue(holder.getData(PlayerShipping.QUEUE).entries().isEmpty());

        TrackingData tracking = holder.getData(PlayerTracking.TRACKING);
        assertTrue(tracking.hasObtained(STICK_ID));
        assertTrue(tracking.hasObtained(APPLE_ID));
        assertEquals(3L, tracking.shippedCount(STICK_ID));
        assertEquals(2L, tracking.shippedCount(APPLE_ID));

        // Idempotent on subsequent pay().
        assertEquals(Optional.empty(), PlayerShipping.pay(holder));
        assertEquals(275L, holder.getData(PlayerGold.GOLD));
    }

    private static ItemStack pricedStack(Item item, int count, long price) {
        var stack = new ItemStack(item, count);
        var tag = new CompoundTag();
        tag.putLong("SellValue", price);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        return stack;
    }

    private static final class HolderFixture extends AttachmentHolder {}
}
