package harvestfestival.shipping;

import harvestfestival.calendar.NewDayEvent;
import harvestfestival.core.EventTrigger;
import harvestfestival.core.HfCore;
import harvestfestival.core.SizeableContract;
import harvestfestival.core.SizeableSize;
import harvestfestival.economy.EconomyService;
import harvestfestival.economy.PlayerGold;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.jspecify.annotations.Nullable;

public final class PlayerShipping {
    private static final Identifier AIR_ID = Identifier.withDefaultNamespace("air");

    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, HfCore.MOD_ID);
    public static final Supplier<AttachmentType<ShippingQueue>> QUEUE = ATTACHMENTS.register("shipping_queue",
            () -> AttachmentType.builder(() -> ShippingQueue.EMPTY)
                    .serialize(ShippingQueue.CODEC.fieldOf("queue")).copyOnDeath().build());

    private static final CopyOnWriteArrayList<ShippedBatchListener> SHIPPED_LISTENERS =
            new CopyOnWriteArrayList<>();
    private static final CopyOnWriteArrayList<DepositListener> DEPOSIT_LISTENERS =
            new CopyOnWriteArrayList<>();

    private PlayerShipping() {}

    @FunctionalInterface
    public interface ShippedBatchListener {
        void onShipped(IAttachmentHolder holder, Map<Identifier, Long> shippedCounts, long totalGold);
    }

    @FunctionalInterface
    public interface DepositListener {
        void onDeposited(IAttachmentHolder holder, ItemStack stack, int count);
    }

    public static void addShippedListener(ShippedBatchListener listener) {
        SHIPPED_LISTENERS.addIfAbsent(Objects.requireNonNull(listener, "listener"));
    }

    public static void removeShippedListener(ShippedBatchListener listener) {
        SHIPPED_LISTENERS.remove(listener);
    }

    public static void addDepositListener(DepositListener listener) {
        DEPOSIT_LISTENERS.addIfAbsent(Objects.requireNonNull(listener, "listener"));
    }

    public static void removeDepositListener(DepositListener listener) {
        DEPOSIT_LISTENERS.remove(listener);
    }

    public static void register(IEventBus modBus) {
        ATTACHMENTS.register(modBus);
    }

    // Legacy per-stack SellValue, used when no datapack rule matches.
    public static long testPrice(ItemStack stack) {
        return stack.isEmpty() ? 0 : stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY)
                .copyTag().getLongOr("SellValue", 0L);
    }

    public static boolean deposit(ServerPlayer player, ItemStack held) {
        return depositInto(player, held);
    }

    public static boolean depositInto(IAttachmentHolder holder, ItemStack held) {
        return depositInto(holder, held, ShippingValueService.get());
    }

    public static boolean depositInto(IAttachmentHolder holder, ItemStack held, ShippingValueService prices) {
        long price = prices.getSellValue(held);
        if (price <= 0) return false;
        ItemStack snapshot = held.copyWithCount(1);
        holder.setData(QUEUE, holder.getData(QUEUE).append(held, price));
        held.shrink(1);
        notifyDeposited(holder, snapshot, 1);
        return true;
    }

    public static void depositCommitted(IAttachmentHolder holder, ItemStack stack, long price, int count) {
        if (stack.isEmpty() || price <= 0 || count <= 0) {
            throw new IllegalArgumentException("Invalid committed shipment");
        }
        holder.setData(QUEUE, holder.getData(QUEUE).append(stack, price, count));
        notifyDeposited(holder, stack, count);
    }

    private static void notifyDeposited(IAttachmentHolder holder, ItemStack stack, int count) {
        for (DepositListener listener : DEPOSIT_LISTENERS) {
            listener.onDeposited(holder, stack, count);
        }
    }

    public static void newDay(NewDayEvent event) {
        for (var player : event.getServer().getPlayerList().getPlayers()) {
            pay(player).ifPresent(summary -> PacketDistributor.sendToPlayer(player, summary));
        }
    }

    public static Optional<MorningShippingSummaryPayload> pay(IAttachmentHolder holder) {
        return pay(holder, event -> {
            if (holder instanceof ServerPlayer serverPlayer) {
                EventTrigger.trigger(serverPlayer, event);
            }
        });
    }

    public static Optional<MorningShippingSummaryPayload> pay(
            IAttachmentHolder holder, @Nullable Consumer<String> eventSink) {
        var queue = holder.getData(QUEUE);
        if (queue.entries().isEmpty()) {
            return Optional.empty();
        }
        Map<Identifier, Long> trackedAggregated = new LinkedHashMap<>();
        Map<SummaryKey, long[]> summaryAggregated = new LinkedHashMap<>();
        for (var entry : queue.entries()) {
            itemIdOf(entry.stack()).ifPresent(itemId -> {
                trackedAggregated.merge(itemId, 1L, Long::sum);
                Optional<SizeableSize> size = SizeableContract.getOptionalSize(entry.stack());
                long[] acc = summaryAggregated.computeIfAbsent(new SummaryKey(itemId, size), ignored -> new long[2]);
                acc[0] += 1L;
                acc[1] += entry.value();
            });
        }
        long totalGold = queue.total();
        // Both attachments are saved in the same player NBT. Run on the server thread,
        // without an intervening save; removing the queue makes repeated events harmless.
        holder.setData(QUEUE, ShippingQueue.EMPTY);
        if (holder instanceof ServerPlayer serverPlayer) {
            EconomyService.get().addGold(serverPlayer, totalGold);
        } else {
            PlayerGold.addTo(holder, totalGold);
        }
        if (totalGold > 0L && eventSink != null) {
            eventSink.accept(EventTrigger.FIRST_SHIPPING);
        }
        if (summaryAggregated.isEmpty()) {
            return Optional.empty();
        }
        List<MorningShippingSummaryPayload.Entry> summaryEntries = new ArrayList<>(summaryAggregated.size());
        for (var entry : summaryAggregated.entrySet()) {
            long count = entry.getValue()[0];
            long gold = entry.getValue()[1];
            summaryEntries.add(new MorningShippingSummaryPayload.Entry(
                    entry.getKey().itemId(),
                    entry.getKey().size(),
                    (int) Math.min(Integer.MAX_VALUE, count),
                    gold
            ));
        }
        Map<Identifier, Long> immutableCounts = Collections.unmodifiableMap(trackedAggregated);
        for (ShippedBatchListener listener : SHIPPED_LISTENERS) {
            listener.onShipped(holder, immutableCounts, totalGold);
        }
        return Optional.of(new MorningShippingSummaryPayload(summaryEntries, totalGold));
    }

    private record SummaryKey(Identifier itemId, Optional<SizeableSize> size) {}

    private static Optional<Identifier> itemIdOf(ItemStack stack) {
        if (stack == null || stack.isEmpty() || stack.is(Items.AIR)) {
            return Optional.empty();
        }
        Identifier key = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (key == null || AIR_ID.equals(key)) {
            return Optional.empty();
        }
        return Optional.of(key);
    }
}
