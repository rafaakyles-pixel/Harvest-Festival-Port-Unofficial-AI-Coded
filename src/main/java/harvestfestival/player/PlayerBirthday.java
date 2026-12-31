package harvestfestival.player;

import harvestfestival.core.EventTrigger;
import harvestfestival.core.HfCore;
import harvestfestival.core.OwnerAttachmentSync;
import harvestfestival.calendar.BirthdayDate;
import harvestfestival.calendar.CalendarDate;
import harvestfestival.calendar.NewDayEvent;
import harvestfestival.calendar.Season;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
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

    public static List<String> dailyAdvancementEvents(Optional<BirthdayDate> birthday, CalendarDate today) {
        if (today == null) {
            return List.of();
        }
        List<String> events = new ArrayList<>();
        if (RelationshipData.isChristmas(today)) {
            events.add(EventTrigger.FIRST_CHRISTMAS);
        }
        if (isBirthdayNotificationDue(birthday, today)) {
            events.add(EventTrigger.BIRTHDAY);
        }
        Season season = today.season();
        if (today.year() >= 2L) {
            if (season == Season.SPRING) {
                events.add(EventTrigger.CUCUMBER);
            } else if (season == Season.SUMMER) {
                events.add(EventTrigger.TOMATO);
            } else if (season == Season.AUTUMN) {
                events.add(EventTrigger.EGGPLANT);
            }
        }
        if (today.year() >= 3L) {
            if (season == Season.SPRING) {
                events.add(EventTrigger.STRAWBERRY);
            } else if (season == Season.SUMMER) {
                events.add(EventTrigger.CORN);
            } else if (season == Season.AUTUMN) {
                events.add(EventTrigger.GREEN_PEPPER);
            }
        }
        return List.copyOf(events);
    }

    public static void onNewDay(NewDayEvent event) {
        CalendarDate today = event.getCurrentDate();
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            Optional<BirthdayDate> birthday = get(player);
            birthdayAnnouncement(birthday, today).ifPresent(player::sendSystemMessage);
            for (String advEvent : dailyAdvancementEvents(birthday, today)) {
                EventTrigger.trigger(player, advEvent);
            }
        }
    }

    static void setOn(IAttachmentHolder holder, BirthdayDate date) {
        holder.setData(BIRTHDAY, Optional.of(date));
    }

    public static void clearOn(IAttachmentHolder holder) {
        holder.setData(BIRTHDAY, Optional.empty());
    }
}
