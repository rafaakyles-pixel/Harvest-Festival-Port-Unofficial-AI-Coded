package harvestfestival.player;

import harvestfestival.core.HfCore;
import harvestfestival.core.OwnerAttachmentSync;
import harvestfestival.calendar.BirthdayDate;
import harvestfestival.calendar.CalendarDate;
import harvestfestival.calendar.NewDayEvent;
import io.netty.buffer.ByteBuf;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class PlayerBirthday {
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, HfCore.MOD_ID);
    public static final StreamCodec<ByteBuf, Optional<BirthdayDate>> STREAM_CODEC =
            ByteBufCodecs.optional(BirthdayDate.STREAM_CODEC);
    public static final Supplier<AttachmentType<Optional<BirthdayDate>>> BIRTHDAY = ATTACHMENTS.register("birthday",
            () -> AttachmentType.builder(() -> Optional.<BirthdayDate>empty())
                    .serialize(BirthdayDate.CODEC.optionalFieldOf("date"))
                    .copyOnDeath()
                    .sync(new OwnerAttachmentSync<>(STREAM_CODEC))
                    .build());

    private PlayerBirthday() {}

    public static void register(IEventBus modBus) {
        ATTACHMENTS.register(modBus);
        OwnerAttachmentSync.registerForRefresh(BIRTHDAY);
    }

    public static Optional<BirthdayDate> get(Player player) { return player.getData(BIRTHDAY); }

    public static Optional<BirthdayDate> getFrom(IAttachmentHolder holder) {
        return Objects.requireNonNull(holder, "holder").getData(BIRTHDAY);
    }

    public static void set(ServerPlayer player, BirthdayDate date) { setOn(player, date); }

    public static boolean trySetOnce(ServerPlayer player, BirthdayDate date) {
        return trySetOnceOn(player, date);
    }

    public static boolean trySetOnceOn(IAttachmentHolder holder, BirthdayDate date) {
        Objects.requireNonNull(holder, "holder");
        Objects.requireNonNull(date, "date");
        if (holder.getData(BIRTHDAY).isPresent()) {
            return false;
        }
        setOn(holder, date);
        return true;
    }

    public static void clear(ServerPlayer player) { clearOn(player); }

    public static boolean isBirthdayNotificationDue(Optional<BirthdayDate> birthday, CalendarDate today) {
        return today != null && today.year() > 1L && birthday.isPresent() && birthday.get().matches(today);
    }

    public static Optional<Component> birthdayAnnouncement(Optional<BirthdayDate> birthday, CalendarDate today) {
        if (!isBirthdayNotificationDue(birthday, today)) {
            return Optional.empty();
        }
        return Optional.of(Component.translatable("harvestfestival.player.birthday.today"));
    }

    public static void onNewDay(NewDayEvent event) {
        CalendarDate today = event.getCurrentDate();
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            birthdayAnnouncement(get(player), today).ifPresent(player::sendSystemMessage);
        }
    }

    static void setOn(IAttachmentHolder holder, BirthdayDate date) {
        holder.setData(BIRTHDAY, Optional.of(date));
    }

    public static void clearOn(IAttachmentHolder holder) {
        holder.setData(BIRTHDAY, Optional.empty());
    }
}
