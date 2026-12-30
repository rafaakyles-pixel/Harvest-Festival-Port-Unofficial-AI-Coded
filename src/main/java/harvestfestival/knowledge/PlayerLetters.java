package harvestfestival.knowledge;

import harvestfestival.calendar.CalendarDate;
import harvestfestival.core.HfCore;
import harvestfestival.core.OwnerAttachmentSync;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Persistent owner-only per-player attachment storing unread personal mailbox letters. */
public final class PlayerLetters {
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, HfCore.MOD_ID);

    public static final Supplier<AttachmentType<LetterData>> LETTERS = ATTACHMENTS.register(
            "letters",
            () -> AttachmentType.builder(() -> LetterData.EMPTY)
                    .serialize(LetterData.MAP_CODEC)
                    .copyOnDeath()
                    .sync(new OwnerAttachmentSync<>(LetterData.STREAM_CODEC))
                    .build());

    private PlayerLetters() {}

    public static void register(IEventBus modBus) {
        ATTACHMENTS.register(modBus);
        OwnerAttachmentSync.registerForRefresh(LETTERS);
    }

    /** On the client, reads the owner's server-synchronized personal letters. */
    public static LetterData get(Player player) {
        return player.getData(LETTERS);
    }

    public static void add(ServerPlayer player, Identifier letterId) {
        addOn(player, letterId);
    }

    public static void addOn(IAttachmentHolder holder, Identifier letterId) {
        LetterData current = holder.getData(LETTERS);
        LetterData updated = current.withAdded(letterId);
        if (!updated.equals(current)) {
            holder.setData(LETTERS, updated);
        }
    }

    public static boolean remove(ServerPlayer player, Identifier letterId) {
        return removeOn(player, letterId);
    }

    public static boolean removeOn(IAttachmentHolder holder, Identifier letterId) {
        LetterData current = holder.getData(LETTERS);
        LetterData updated = current.withRemoved(letterId);
        if (!updated.equals(current)) {
            holder.setData(LETTERS, updated);
            return true;
        }
        return false;
    }

    public static int clear(ServerPlayer player) {
        return clearOn(player);
    }

    public static int clearOn(IAttachmentHolder holder) {
        LetterData current = holder.getData(LETTERS);
        int count = current.letters().size();
        if (count > 0) {
            holder.setData(LETTERS, LetterData.EMPTY);
        }
        return count;
    }

    public static boolean advanceDay(
            ServerPlayer player,
            CalendarDate today,
            Function<Identifier, Optional<LetterDefinition>> lookup) {
        return advanceDayOn(player, today, lookup);
    }

    public static boolean advanceDayOn(
            IAttachmentHolder holder,
            CalendarDate today,
            Function<Identifier, Optional<LetterDefinition>> lookup) {
        LetterData current = holder.getData(LETTERS);
        LetterData updated = current.advanceDay(today, lookup);
        if (!updated.equals(current)) {
            holder.setData(LETTERS, updated);
            return true;
        }
        return false;
    }
}
