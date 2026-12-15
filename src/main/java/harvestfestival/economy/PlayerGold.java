package harvestfestival.economy;

import com.mojang.serialization.Codec;
import harvestfestival.core.HfCore;
import harvestfestival.core.OwnerAttachmentSync;
import java.util.function.Supplier;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class PlayerGold {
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

    // On the client, this reads the owner's server-synchronized balance.
    public static long get(Player player) {
        return player.getData(GOLD);
    }

    public static void set(ServerPlayer player, long amount) {
        player.setData(GOLD, amount);
    }

    public static void add(ServerPlayer player, long amount) {
        addTo(player, amount);
    }

    public static void addTo(IAttachmentHolder holder, long amount) {
        // Preserve the original signed-long arithmetic, including negative values and overflow.
        holder.setData(GOLD, holder.getData(GOLD) + amount);
    }
}
