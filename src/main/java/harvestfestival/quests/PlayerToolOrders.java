package harvestfestival.quests;

import harvestfestival.core.HfCore;
import harvestfestival.core.OwnerAttachmentSync;
import harvestfestival.quests.ToolServiceOrdersData.PendingOrder;
import java.util.function.Supplier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Persistent per-player attachment storing pending tool repair/upgrade/blessing orders. */
public final class PlayerToolOrders {
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, HfCore.MOD_ID);

    public static final Supplier<AttachmentType<ToolServiceOrdersData>> ORDERS = ATTACHMENTS.register(
            "tool_service_orders",
            () -> AttachmentType.builder(() -> ToolServiceOrdersData.EMPTY)
                    .serialize(ToolServiceOrdersData.MAP_CODEC)
                    .copyOnDeath()
                    .sync(new OwnerAttachmentSync<>(ToolServiceOrdersData.STREAM_CODEC))
                    .build()
    );

    private PlayerToolOrders() {}

    public static void register(IEventBus modBus) {
        ATTACHMENTS.register(modBus);
        OwnerAttachmentSync.registerForRefresh(ORDERS);
    }

    /** On the client, reads the owner's server-synchronized pending tool orders. */
    public static ToolServiceOrdersData get(Player player) {
        return player.getData(ORDERS);
    }

    public static void setBlacksmithOrder(ServerPlayer player, PendingOrder order) {
        setBlacksmithOrderOn(player, order);
    }

    public static boolean clearBlacksmithOrder(ServerPlayer player) {
        return clearBlacksmithOrderOn(player);
    }

    public static void setBlessingOrder(ServerPlayer player, PendingOrder order) {
        setBlessingOrderOn(player, order);
    }

    public static boolean clearBlessingOrder(ServerPlayer player) {
        return clearBlessingOrderOn(player);
    }

    public static void setBlacksmithOrderOn(IAttachmentHolder holder, PendingOrder order) {
        ToolServiceOrdersData current = holder.getData(ORDERS);
        ToolServiceOrdersData updated = current.withBlacksmithOrder(order);
        if (!updated.equals(current)) {
            holder.setData(ORDERS, updated);
        }
    }

    public static boolean clearBlacksmithOrderOn(IAttachmentHolder holder) {
        ToolServiceOrdersData current = holder.getData(ORDERS);
        ToolServiceOrdersData updated = current.clearBlacksmithOrder();
        if (!updated.equals(current)) {
            holder.setData(ORDERS, updated);
            return true;
        }
        return false;
    }

    public static void setBlessingOrderOn(IAttachmentHolder holder, PendingOrder order) {
        ToolServiceOrdersData current = holder.getData(ORDERS);
        ToolServiceOrdersData updated = current.withBlessingOrder(order);
        if (!updated.equals(current)) {
            holder.setData(ORDERS, updated);
        }
    }

    public static boolean clearBlessingOrderOn(IAttachmentHolder holder) {
        ToolServiceOrdersData current = holder.getData(ORDERS);
        ToolServiceOrdersData updated = current.clearBlessingOrder();
        if (!updated.equals(current)) {
            holder.setData(ORDERS, updated);
            return true;
        }
        return false;
    }
}
