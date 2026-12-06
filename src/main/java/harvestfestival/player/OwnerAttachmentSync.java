package harvestfestival.player;

import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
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

public final class OwnerAttachmentSync<T> implements AttachmentSyncHandler<T> {
    private static final List<Supplier<? extends AttachmentType<?>>> EXTRA_ATTACHMENTS = new CopyOnWriteArrayList<>();
    private final StreamCodec<ByteBuf, T> codec;

    public OwnerAttachmentSync(StreamCodec<ByteBuf, T> codec) { this.codec = codec; }

    public static void registerForRefresh(Supplier<? extends AttachmentType<?>> attachment) {
        if (!EXTRA_ATTACHMENTS.contains(attachment)) {
            EXTRA_ATTACHMENTS.add(attachment);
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
        if (!initialSync) codec.encode(buffer, value);
    }

    @Override
    public T read(IAttachmentHolder holder, RegistryFriendlyByteBuf buffer, @Nullable T previousValue) {
        return codec.decode(buffer);
    }

    static void register() {
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent event) -> refresh(event));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerRespawnEvent event) -> refresh(event));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerChangedDimensionEvent event) -> refresh(event));
    }

    private static void refresh(PlayerEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            player.syncData(PlayerGold.GOLD);
            player.syncData(PlayerBirthday.BIRTHDAY);
            player.syncData(PlayerRelationships.RELATIONSHIPS);
            for (Supplier<? extends AttachmentType<?>> extra : EXTRA_ATTACHMENTS) {
                player.syncData(extra.get());
            }
        }
    }

}
