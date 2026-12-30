package harvestfestival.core;

import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.attachment.AttachmentSyncHandler;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import org.jspecify.annotations.Nullable;

/** Syncs owner-only player attachments while suppressing NeoForge's unfiltered initial tracking packet. */
public final class OwnerAttachmentSync<T> implements AttachmentSyncHandler<T> {
    private static final CopyOnWriteArrayList<Supplier<? extends AttachmentType<?>>> REFRESH_ATTACHMENTS =
            new CopyOnWriteArrayList<>();
    private static final AtomicBoolean EVENTS_REGISTERED = new AtomicBoolean(false);
    private final StreamCodec<? super RegistryFriendlyByteBuf, T> codec;

    public OwnerAttachmentSync(StreamCodec<? super RegistryFriendlyByteBuf, T> codec) {
        this.codec = Objects.requireNonNull(codec, "codec");
    }

    public static void registerForRefresh(Supplier<? extends AttachmentType<?>> attachment) {
        Objects.requireNonNull(attachment, "attachment");
        REFRESH_ATTACHMENTS.addIfAbsent(attachment);
    }

    public static boolean isRegisteredForRefresh(Supplier<? extends AttachmentType<?>> attachment) {
        Objects.requireNonNull(attachment, "attachment");
        return REFRESH_ATTACHMENTS.contains(attachment);
    }

    public static void syncAll(Consumer<Supplier<? extends AttachmentType<?>>> sink) {
        Objects.requireNonNull(sink, "sink");
        for (Supplier<? extends AttachmentType<?>> attachment : REFRESH_ATTACHMENTS) {
            sink.accept(attachment);
        }
    }

    @Override
    public boolean sendToPlayer(IAttachmentHolder holder, ServerPlayer recipient) {
        return holder == recipient;
    }

    @Override
    public void write(RegistryFriendlyByteBuf buffer, T value, boolean initialSync) {
        // NeoForge 26.2.0.93 ignores sendToPlayer in its initial tracking path.
        // Suppress that path; lifecycle events below resend through filtered updates.
        if (!initialSync) {
            codec.encode(buffer, value);
        }
    }

    @Override
    public T read(IAttachmentHolder holder, RegistryFriendlyByteBuf buffer, @Nullable T previousValue) {
        return codec.decode(buffer);
    }

    public static void register() {
        if (EVENTS_REGISTERED.compareAndSet(false, true)) {
            NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent event) -> refresh(event));
            NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerRespawnEvent event) -> refresh(event));
            NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerChangedDimensionEvent event) -> refresh(event));
        }
    }

    private static void refresh(PlayerEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            syncAll(attachment -> player.syncData(attachment.get()));
        }
    }
}
