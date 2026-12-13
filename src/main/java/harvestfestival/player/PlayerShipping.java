package harvestfestival.player;

import harvestfestival.HarvestFestival;
import harvestfestival.calendar.NewDayEvent;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class PlayerShipping {
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, HarvestFestival.MOD_ID);
    public static final Supplier<AttachmentType<ShippingQueue>> QUEUE = ATTACHMENTS.register("shipping_queue",
            () -> AttachmentType.builder(() -> ShippingQueue.EMPTY)
                    .serialize(ShippingQueue.CODEC.fieldOf("queue")).copyOnDeath().build());

    private PlayerShipping() {}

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

    static boolean depositInto(IAttachmentHolder holder, ItemStack held) {
        return depositInto(holder, held, ShippingPrices.INSTANCE);
    }

    public static boolean depositInto(IAttachmentHolder holder, ItemStack held, ShippingPrices prices) {
        long price = prices.price(held);
        if (price <= 0) return false;
        holder.setData(QUEUE, holder.getData(QUEUE).append(held, price));
        held.shrink(1);
        return true;
    }

    public static void depositCommitted(IAttachmentHolder holder, ItemStack stack, long price, int count) {
        if (stack.isEmpty() || price <= 0 || count <= 0) {
            throw new IllegalArgumentException("Invalid committed shipment");
        }
        holder.setData(QUEUE, holder.getData(QUEUE).append(stack, price, count));
    }

    public static void newDay(NewDayEvent event) {
        for (var player : event.getServer().getPlayerList().getPlayers()) {
            pay(player).ifPresent(summary -> PacketDistributor.sendToPlayer(player, summary));
        }
    }

    public static Optional<MorningShippingSummaryPayload> pay(IAttachmentHolder holder) {
        var queue = holder.getData(QUEUE);
        if (queue.entries().isEmpty()) {
            return Optional.empty();
        }
        Map<Identifier, long[]> aggregated = new LinkedHashMap<>();
        for (var entry : queue.entries()) {
            PlayerTracking.itemIdOf(entry.stack()).ifPresent(itemId -> {
                long[] acc = aggregated.computeIfAbsent(itemId, ignored -> new long[2]);
                acc[0] += 1L;
                acc[1] += entry.value();
            });
        }
        long totalGold = queue.total();
        // Both attachments are saved in the same player NBT. Run on the server thread,
        // without an intervening save; removing the queue makes repeated events harmless.
        holder.setData(QUEUE, ShippingQueue.EMPTY);
        PlayerGold.addTo(holder, totalGold);
        if (aggregated.isEmpty()) {
            return Optional.empty();
        }
        Map<Identifier, Long> shippedCounts = new LinkedHashMap<>(aggregated.size());
        List<MorningShippingSummaryPayload.Entry> summaryEntries = new ArrayList<>(aggregated.size());
        for (var entry : aggregated.entrySet()) {
            long count = entry.getValue()[0];
            long gold = entry.getValue()[1];
            shippedCounts.put(entry.getKey(), count);
            summaryEntries.add(new MorningShippingSummaryPayload.Entry(
                    entry.getKey(),
                    (int) Math.min(Integer.MAX_VALUE, count),
                    gold
            ));
        }
        PlayerTracking.recordShippedBatchOn(holder, shippedCounts);
        return Optional.of(new MorningShippingSummaryPayload(summaryEntries, totalGold));
    }
}
