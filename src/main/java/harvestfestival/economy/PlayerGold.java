package harvestfestival.economy;

import com.mojang.serialization.Codec;
import harvestfestival.core.EventTrigger;
import harvestfestival.core.HfCore;
import harvestfestival.core.OwnerAttachmentSync;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.jspecify.annotations.Nullable;

public final class PlayerGold {
    public static final long MILLIONAIRE_THRESHOLD = 1_000_000L;

    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, HfCore.MOD_ID);
    public static final Supplier<AttachmentType<Long>> GOLD = ATTACHMENTS.register("gold",
            () -> AttachmentType.builder(() -> 0L)
                    .serialize(Codec.LONG.fieldOf("gold"))
                    .copyOnDeath()
                    .sync(new OwnerAttachmentSync<>(ByteBufCodecs.LONG))
                    .build());

    private PlayerGold() {}

    public static void register(IEventBus modBus) {
        ATTACHMENTS.register(modBus);
        OwnerAttachmentSync.registerForRefresh(GOLD);
    }

    public static boolean isMillionaire(long gold) {
        return gold >= MILLIONAIRE_THRESHOLD;
    }

    // On the client, this reads the owner's server-synchronized balance.
    public static long get(Player player) {
        return player.getData(GOLD);
    }

    public static void set(ServerPlayer player, long amount) {
        setOn(player, amount, event -> EventTrigger.trigger(player, event));
    }

    public static void setOn(IAttachmentHolder holder, long amount, @Nullable Consumer<String> eventSink) {
        holder.setData(GOLD, amount);
        if (eventSink != null && isMillionaire(amount)) {
            eventSink.accept(EventTrigger.MILLIONAIRE);
        }
    }

    public static void add(ServerPlayer player, long amount) {
        addTo(player, amount, event -> EventTrigger.trigger(player, event));
    }

    public static void addTo(IAttachmentHolder holder, long amount) {
        addTo(holder, amount, event -> {
            if (holder instanceof ServerPlayer serverPlayer) {
                EventTrigger.trigger(serverPlayer, event);
            }
        });
    }

    public static void addTo(IAttachmentHolder holder, long amount, @Nullable Consumer<String> eventSink) {
        // Preserve the original signed-long arithmetic, including negative values and overflow.
        long updated = holder.getData(GOLD) + amount;
        holder.setData(GOLD, updated);
        if (eventSink != null && isMillionaire(updated)) {
            eventSink.accept(EventTrigger.MILLIONAIRE);
        }
    }
}
