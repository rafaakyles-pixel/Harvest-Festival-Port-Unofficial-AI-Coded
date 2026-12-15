package harvestfestival.player;

import harvestfestival.economy.PlayerGold;
import harvestfestival.shipping.MorningShippingSummaryPayload;
import harvestfestival.shipping.PlayerShipping;
import io.netty.buffer.Unpooled;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Stream;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.neoforged.neoforge.attachment.AttachmentHolder;
import net.neoforged.neoforge.attachment.AttachmentInternals;
import net.neoforged.neoforge.attachment.AttachmentType;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class PlayerTrackingTest {
    private static final Identifier STICK_ID = Identifier.parse("minecraft:stick");
    private static final Identifier APPLE_ID = Identifier.parse("minecraft:apple");
    private static final Identifier TURNIP_ID = Identifier.parse("harvestfestival:turnip");

    @TempDir Path directory;

    @BeforeAll
    static void bindItemComponents() {
        DataComponentMap defaults = DataComponentMap.builder()
                .set(DataComponents.MAX_STACK_SIZE, 64)
                .build();
        Items.AIR.builtInRegistryHolder().bindComponents(DataComponentMap.EMPTY);
        Items.STICK.builtInRegistryHolder().bindComponents(defaults);
        Items.APPLE.builtInRegistryHolder().bindComponents(defaults);
    }

    @Test
    void trackingDataDefaultsNormalizationAndAccumulation() {
        assertEquals(TrackingData.EMPTY, new TrackingData(Set.of(), Map.of()));
        assertFalse(TrackingData.EMPTY.hasObtained(TURNIP_ID));
        assertEquals(0L, TrackingData.EMPTY.shippedCount(TURNIP_ID));
        assertEquals(0, TrackingData.EMPTY.obtainedCount());
        assertEquals(0L, TrackingData.EMPTY.totalShippedCount());

        TrackingData obtainedOnce = TrackingData.EMPTY.markObtained(TURNIP_ID);
        assertSame(obtainedOnce, obtainedOnce.markObtained(TURNIP_ID));
        assertTrue(obtainedOnce.hasObtained(TURNIP_ID));
        assertEquals(1, obtainedOnce.obtainedCount());

        assertSame(obtainedOnce, obtainedOnce.recordShipped(STICK_ID, 0L));
        assertSame(obtainedOnce, obtainedOnce.recordShipped(STICK_ID, -5L));

        TrackingData shipped = obtainedOnce
                .recordShipped(STICK_ID, 3L)
                .recordShipped(STICK_ID, 7L)
                .recordShipped(APPLE_ID, Long.MAX_VALUE - 2L)
                .recordShipped(APPLE_ID, 10L);
        assertTrue(shipped.hasObtained(STICK_ID));
        assertTrue(shipped.hasObtained(APPLE_ID));
        assertEquals(10L, shipped.shippedCount(STICK_ID));
        assertEquals(Long.MAX_VALUE, shipped.shippedCount(APPLE_ID));
        assertEquals(3, shipped.obtainedCount());
        assertEquals(Long.MAX_VALUE, shipped.totalShippedCount());

        TrackingData batched = TrackingData.EMPTY.recordShippedBatch(Map.of(
                TURNIP_ID, 4L,
                APPLE_ID, 2L,
                STICK_ID, 0L
        ));
        assertTrue(batched.hasObtained(TURNIP_ID));
        assertTrue(batched.hasObtained(APPLE_ID));
        assertFalse(batched.hasObtained(STICK_ID));
        assertEquals(4L, batched.shippedCount(TURNIP_ID));
        assertEquals(2L, batched.shippedCount(APPLE_ID));
        assertEquals(6L, batched.totalShippedCount());

        TrackingData normalized = new TrackingData(Set.of(TURNIP_ID), Map.of(STICK_ID, 0L, APPLE_ID, -1L, TURNIP_ID, 5L));
        assertEquals(Map.of(TURNIP_ID, 5L), normalized.shipped());
    }

    @Test
    void trackingDataCodecCompressedNbtAndStreamCodecRoundTrip() throws Exception {
        var emptyHolder = new SavedHolder();
        assertEquals(TrackingData.EMPTY, emptyHolder.getData(PlayerTracking.TRACKING));
        emptyHolder.load(new CompoundTag());
        assertEquals(TrackingData.EMPTY, emptyHolder.getData(PlayerTracking.TRACKING));

        var holder = new SavedHolder();
        assertTrue(PlayerTracking.markObtainedOn(holder, TURNIP_ID));
        assertFalse(PlayerTracking.markObtainedOn(holder, TURNIP_ID));
        assertTrue(PlayerTracking.recordShippedOn(holder, STICK_ID, 12L));
        assertTrue(PlayerTracking.recordShippedOn(holder, STICK_ID, 8L));

        SavedHolder reopened = reopen(holder, "tracking");
        TrackingData reloaded = reopened.getData(PlayerTracking.TRACKING);
        assertEquals(holder.getData(PlayerTracking.TRACKING), reloaded);
        assertTrue(reloaded.hasObtained(TURNIP_ID));
        assertTrue(reloaded.hasObtained(STICK_ID));
        assertEquals(20L, reloaded.shippedCount(STICK_ID));
        assertEquals(0L, reloaded.shippedCount(TURNIP_ID));

        var buffer = Unpooled.buffer();
        try {
            for (TrackingData value : List.of(TrackingData.EMPTY, reloaded)) {
                TrackingData.STREAM_CODEC.encode(buffer, value);
                assertEquals(value, TrackingData.STREAM_CODEC.decode(buffer));
                assertFalse(buffer.isReadable());
            }
        } finally {
            buffer.release();
        }
    }

    @Test
    void playerTrackingAttachmentIsolationAndCopyOnDeath() throws Exception {
        var first = new SavedHolder();
        var second = new SavedHolder();

        assertFalse(PlayerTracking.markObtainedOn(first, ItemStack.EMPTY));
        assertFalse(PlayerTracking.markObtainedOn(first, new ItemStack(Items.AIR)));
        assertTrue(PlayerTracking.markObtainedOn(first, new ItemStack(Items.APPLE, 3)));
        assertTrue(first.getData(PlayerTracking.TRACKING).hasObtained(APPLE_ID));
        assertFalse(second.getData(PlayerTracking.TRACKING).hasObtained(APPLE_ID));

        var flag = AttachmentType.class.getDeclaredField("copyOnDeath");
        flag.setAccessible(true);
        assertTrue(flag.getBoolean(PlayerTracking.TRACKING.get()));
        var method = AttachmentInternals.class.getDeclaredMethod(
                "copyAttachments",
                HolderLookup.Provider.class,
                AttachmentHolder.class,
                AttachmentHolder.class,
                Predicate.class
        );
        method.setAccessible(true);
        Predicate<AttachmentType<?>> deathFilter = type -> {
            try {
                return flag.getBoolean(type);
            } catch (IllegalAccessException ex) {
                throw new AssertionError(ex);
            }
        };

        PlayerTracking.recordShippedOn(first, STICK_ID, 5L);
        var replacement = new SavedHolder();
        method.invoke(null, HolderLookup.Provider.create(Stream.empty()), first, replacement, deathFilter);
        assertEquals(first.getData(PlayerTracking.TRACKING), replacement.getData(PlayerTracking.TRACKING));
    }

    @Test
    void playerShippingLiquidationUpdatesTrackingAndBuildsSummary() {
        var holder = new SavedHolder();
        assertEquals(Optional.empty(), PlayerShipping.pay(holder));

        ItemStack sticks = pricedStack(Items.STICK, 2, 25L);
        ItemStack apples = pricedStack(Items.APPLE, 1, 100L);
        assertTrue(PlayerShipping.depositInto(holder, sticks));
        assertTrue(PlayerShipping.depositInto(holder, apples));
        assertTrue(PlayerShipping.depositInto(holder, sticks));

        Optional<MorningShippingSummaryPayload> summary = PlayerShipping.pay(holder);
        assertTrue(summary.isPresent());
        assertEquals(
                new MorningShippingSummaryPayload(
                        List.of(
                                new MorningShippingSummaryPayload.Entry(STICK_ID, 2, 50L),
                                new MorningShippingSummaryPayload.Entry(APPLE_ID, 1, 100L)
                        ),
                        150L
                ),
                summary.get()
        );
        assertEquals(150L, holder.getData(PlayerGold.GOLD));
        assertTrue(holder.getData(PlayerShipping.QUEUE).entries().isEmpty());

        TrackingData tracking = holder.getData(PlayerTracking.TRACKING);
        assertTrue(tracking.hasObtained(STICK_ID));
        assertTrue(tracking.hasObtained(APPLE_ID));
        assertEquals(2L, tracking.shippedCount(STICK_ID));
        assertEquals(1L, tracking.shippedCount(APPLE_ID));

        assertEquals(Optional.empty(), PlayerShipping.pay(holder));
        assertEquals(tracking, holder.getData(PlayerTracking.TRACKING));
    }

    private SavedHolder reopen(SavedHolder original, String name) throws Exception {
        var file = directory.resolve(name + ".dat");
        NbtIo.writeCompressed(original.save(), file);
        var reloaded = new SavedHolder();
        reloaded.load(NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap()));
        return reloaded;
    }

    private static ItemStack pricedStack(net.minecraft.world.item.Item item, int count, long price) {
        var stack = new ItemStack(item, count);
        var tag = new CompoundTag();
        tag.putLong("SellValue", price);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        return stack;
    }

    private static final class SavedHolder extends AttachmentHolder {
        CompoundTag save() {
            var output = TagValueOutput.createWithContext(
                    ProblemReporter.DISCARDING,
                    RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY)
            );
            serializeAttachments(output);
            return output.buildResult();
        }

        void load(CompoundTag tag) {
            deserializeAttachments(TagValueInput.create(
                    ProblemReporter.DISCARDING,
                    RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY),
                    tag
            ));
        }
    }
}
