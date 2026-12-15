package harvestfestival.player;

import harvestfestival.core.HfCore;
import harvestfestival.core.OwnerAttachmentSync;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Persistent per-player attachment tracking obtained items and shipped item counts. */
public final class PlayerTracking {
    private static final Identifier AIR_ID = Identifier.withDefaultNamespace("air");

    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, HfCore.MOD_ID);

    public static final Supplier<AttachmentType<TrackingData>> TRACKING = ATTACHMENTS.register(
            "tracking",
            () -> AttachmentType.builder(() -> TrackingData.EMPTY)
                    .serialize(TrackingData.MAP_CODEC)
                    .copyOnDeath()
                    .sync(new OwnerAttachmentSync<>(TrackingData.STREAM_CODEC))
                    .build()
    );

    private PlayerTracking() {}

    public static void register(IEventBus modBus) {
        ATTACHMENTS.register(modBus);
        OwnerAttachmentSync.registerForRefresh(TRACKING);
    }

    public static void registerEvents() {
        NeoForge.EVENT_BUS.addListener((ItemEntityPickupEvent.Post event) -> {
            if (event.getPlayer() instanceof ServerPlayer player) {
                ItemStack original = event.getOriginalStack();
                ItemStack current = event.getCurrentStack();
                if (!original.isEmpty() && current.getCount() < original.getCount()) {
                    markObtained(player, original);
                }
            }
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.ItemCraftedEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                markObtained(player, event.getCrafting());
            }
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.ItemSmeltedEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                markObtained(player, event.getSmelting());
            }
        });
    }

    /** On the client, reads the owner's server-synchronized tracking data. */
    public static TrackingData get(Player player) {
        return player.getData(TRACKING);
    }

    public static boolean hasObtained(Player player, Identifier itemId) {
        return get(player).hasObtained(itemId);
    }

    public static boolean hasObtained(Player player, Item item) {
        Objects.requireNonNull(item, "item");
        return item != Items.AIR && hasObtained(player, BuiltInRegistries.ITEM.getKey(item));
    }

    public static boolean hasObtained(Player player, ItemStack stack) {
        return itemIdOf(stack).map(id -> hasObtained(player, id)).orElse(false);
    }

    public static long getShippedCount(Player player, Identifier itemId) {
        return get(player).shippedCount(itemId);
    }

    public static long getShippedCount(Player player, Item item) {
        Objects.requireNonNull(item, "item");
        return item == Items.AIR ? 0L : getShippedCount(player, BuiltInRegistries.ITEM.getKey(item));
    }

    public static boolean markObtained(ServerPlayer player, Identifier itemId) {
        return markObtainedOn(player, itemId);
    }

    public static boolean markObtained(ServerPlayer player, ItemStack stack) {
        return markObtainedOn(player, stack);
    }

    public static boolean recordShipped(ServerPlayer player, Identifier itemId, long count) {
        return recordShippedOn(player, itemId, count);
    }

    static Optional<Identifier> itemIdOf(ItemStack stack) {
        if (stack == null || stack.isEmpty() || stack.is(Items.AIR)) {
            return Optional.empty();
        }
        Identifier key = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (key == null || AIR_ID.equals(key)) {
            return Optional.empty();
        }
        return Optional.of(key);
    }

    static boolean markObtainedOn(IAttachmentHolder holder, Identifier itemId) {
        Objects.requireNonNull(itemId, "itemId");
        TrackingData current = holder.getData(TRACKING);
        TrackingData updated = current.markObtained(itemId);
        if (!updated.equals(current)) {
            holder.setData(TRACKING, updated);
            return true;
        }
        return false;
    }

    static boolean markObtainedOn(IAttachmentHolder holder, ItemStack stack) {
        Optional<Identifier> itemId = itemIdOf(stack);
        return itemId.isPresent() && markObtainedOn(holder, itemId.get());
    }

    static boolean recordShippedOn(IAttachmentHolder holder, Identifier itemId, long count) {
        Objects.requireNonNull(itemId, "itemId");
        TrackingData current = holder.getData(TRACKING);
        TrackingData updated = current.recordShipped(itemId, count);
        if (!updated.equals(current)) {
            holder.setData(TRACKING, updated);
            return true;
        }
        return false;
    }

    public static boolean recordShippedBatchOn(IAttachmentHolder holder, Map<Identifier, Long> shippedCounts) {
        Objects.requireNonNull(shippedCounts, "shippedCounts");
        TrackingData current = holder.getData(TRACKING);
        TrackingData updated = current.recordShippedBatch(shippedCounts);
        if (!updated.equals(current)) {
            holder.setData(TRACKING, updated);
            return true;
        }
        return false;
    }
}
