package harvestfestival.player;

import harvestfestival.core.HfCore;
import harvestfestival.core.OwnerAttachmentSync;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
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

/** Persistent per-player attachment tracking obtained items, shipped counts, and learned/read notes. */
public final class PlayerTracking {
    @FunctionalInterface
    public interface NoteLearnedListener {
        void onNoteLearned(ServerPlayer player, Identifier noteId);
    }

    private static final NoteLearnedListener NO_OP_NOTE_LISTENER = (player, noteId) -> {};
    private static final AtomicReference<NoteLearnedListener> NOTE_LEARNED_LISTENER =
            new AtomicReference<>(NO_OP_NOTE_LISTENER);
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

    public static boolean markObtainedOn(IAttachmentHolder holder, Identifier itemId) {
        Objects.requireNonNull(itemId, "itemId");
        TrackingData current = holder.getData(TRACKING);
        TrackingData updated = current.markObtained(itemId);
        if (!updated.equals(current)) {
            holder.setData(TRACKING, updated);
            return true;
        }
        return false;
    }

    public static boolean markObtainedOn(IAttachmentHolder holder, ItemStack stack) {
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

    public static void setNoteLearnedListener(NoteLearnedListener listener) {
        NOTE_LEARNED_LISTENER.set(listener != null ? listener : NO_OP_NOTE_LISTENER);
    }

    public static void resetNoteLearnedListener() {
        NOTE_LEARNED_LISTENER.set(NO_OP_NOTE_LISTENER);
    }

    public static boolean hasLearnedNote(Player player, Identifier noteId) {
        return get(player).hasLearnedNote(noteId);
    }

    public static boolean hasReadNote(Player player, Identifier noteId) {
        return get(player).hasReadNote(noteId);
    }

    public static boolean isNoteUnread(Player player, Identifier noteId) {
        return get(player).isNoteUnread(noteId);
    }

    public static boolean learnNote(ServerPlayer player, Identifier noteId) {
        Objects.requireNonNull(player, "player");
        if (learnNoteOn(player, noteId)) {
            NOTE_LEARNED_LISTENER.get().onNoteLearned(player, noteId);
            return true;
        }
        return false;
    }

    public static boolean learnNotes(ServerPlayer player, Collection<Identifier> noteIds) {
        Objects.requireNonNull(player, "player");
        List<Identifier> newlyLearned = learnNotesCollectOn(player, noteIds);
        if (newlyLearned.isEmpty()) {
            return false;
        }
        NoteLearnedListener listener = NOTE_LEARNED_LISTENER.get();
        for (Identifier noteId : newlyLearned) {
            listener.onNoteLearned(player, noteId);
        }
        return true;
    }

    public static boolean markNoteRead(ServerPlayer player, Identifier noteId) {
        Objects.requireNonNull(player, "player");
        return markNoteReadOn(player, noteId);
    }

    public static boolean learnNoteOn(IAttachmentHolder holder, Identifier noteId) {
        Objects.requireNonNull(holder, "holder");
        Objects.requireNonNull(noteId, "noteId");
        TrackingData current = holder.getData(TRACKING);
        TrackingData updated = current.learnNote(noteId);
        if (!updated.equals(current)) {
            holder.setData(TRACKING, updated);
            return true;
        }
        return false;
    }

    public static boolean learnNotesOn(IAttachmentHolder holder, Collection<Identifier> noteIds) {
        return !learnNotesCollectOn(holder, noteIds).isEmpty();
    }

    private static List<Identifier> learnNotesCollectOn(IAttachmentHolder holder, Collection<Identifier> noteIds) {
        Objects.requireNonNull(holder, "holder");
        Objects.requireNonNull(noteIds, "noteIds");
        if (noteIds.isEmpty()) {
            return List.of();
        }
        TrackingData current = holder.getData(TRACKING);
        List<Identifier> newlyLearned = new ArrayList<>();
        for (Identifier noteId : noteIds) {
            if (noteId != null && !current.hasLearnedNote(noteId) && !newlyLearned.contains(noteId)) {
                newlyLearned.add(noteId);
            }
        }
        if (newlyLearned.isEmpty()) {
            return List.of();
        }
        TrackingData updated = current.learnNotes(newlyLearned);
        holder.setData(TRACKING, updated);
        return List.copyOf(newlyLearned);
    }

    public static boolean markNoteReadOn(IAttachmentHolder holder, Identifier noteId) {
        Objects.requireNonNull(holder, "holder");
        Objects.requireNonNull(noteId, "noteId");
        TrackingData current = holder.getData(TRACKING);
        TrackingData updated = current.markNoteRead(noteId);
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
