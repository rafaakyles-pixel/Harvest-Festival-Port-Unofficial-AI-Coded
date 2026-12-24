package harvestfestival.quests;

import harvestfestival.core.HfCore;
import harvestfestival.core.OwnerAttachmentSync;
import java.util.function.Supplier;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Persistent per-player attachment storing active and completed quests. */
public final class PlayerQuests {
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, HfCore.MOD_ID);

    public static final Supplier<AttachmentType<QuestProgressData>> QUESTS = ATTACHMENTS.register(
            "quests",
            () -> AttachmentType.builder(() -> QuestProgressData.EMPTY)
                    .serialize(QuestProgressData.MAP_CODEC)
                    .copyOnDeath()
                    .sync(new OwnerAttachmentSync<>(QuestProgressData.STREAM_CODEC))
                    .build()
    );

    private PlayerQuests() {}

    public static void register(IEventBus modBus) {
        ATTACHMENTS.register(modBus);
        OwnerAttachmentSync.registerForRefresh(QUESTS);
    }

    /** On the client, reads the owner's server-synchronized quest progress. */
    public static QuestProgressData get(Player player) {
        return player.getData(QUESTS);
    }

    public static boolean isActive(Player player, Identifier questId) {
        return get(player).isActive(questId);
    }

    public static boolean isCompleted(Player player, Identifier questId) {
        return get(player).isCompleted(questId);
    }

    public static boolean start(ServerPlayer player, Identifier questId) {
        return startOn(player, questId);
    }

    public static boolean complete(ServerPlayer player, Identifier questId) {
        return completeOn(player, questId);
    }

    public static boolean revoke(ServerPlayer player, Identifier questId) {
        return revokeOn(player, questId);
    }

    public static boolean recordTradeUse(
            ServerPlayer player, Identifier questId, QuestDefinition.TradeLimit limit, long currentDay) {
        return recordTradeUseOn(player, questId, limit, currentDay);
    }

    public static boolean purge(ServerPlayer player) {
        return purgeOn(player);
    }

    static boolean recordTradeUseOn(
            IAttachmentHolder holder, Identifier questId, QuestDefinition.TradeLimit limit, long currentDay) {
        QuestProgressData current = holder.getData(QUESTS);
        QuestProgressData updated = current.recordTradeUse(questId, limit, currentDay);
        if (!updated.equals(current)) {
            holder.setData(QUESTS, updated);
            return true;
        }
        return false;
    }

    static boolean startOn(IAttachmentHolder holder, Identifier questId) {
        QuestProgressData current = holder.getData(QUESTS);
        QuestProgressData updated = current.start(questId);
        if (!updated.equals(current)) {
            holder.setData(QUESTS, updated);
            return true;
        }
        return false;
    }

    static boolean completeOn(IAttachmentHolder holder, Identifier questId) {
        QuestProgressData current = holder.getData(QUESTS);
        QuestProgressData updated = current.complete(questId);
        if (!updated.equals(current)) {
            holder.setData(QUESTS, updated);
            return true;
        }
        return false;
    }

    static boolean revokeOn(IAttachmentHolder holder, Identifier questId) {
        QuestProgressData current = holder.getData(QUESTS);
        QuestProgressData updated = current.revoke(questId);
        if (!updated.equals(current)) {
            holder.setData(QUESTS, updated);
            return true;
        }
        return false;
    }

    static boolean purgeOn(IAttachmentHolder holder) {
        QuestProgressData current = holder.getData(QUESTS);
        QuestProgressData updated = current.purge();
        if (!updated.equals(current)) {
            holder.setData(QUESTS, updated);
            return true;
        }
        return false;
    }
}
