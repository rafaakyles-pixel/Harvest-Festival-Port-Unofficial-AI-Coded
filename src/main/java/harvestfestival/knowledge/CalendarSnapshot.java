package harvestfestival.knowledge;

import harvestfestival.calendar.BirthdayDate;
import harvestfestival.calendar.CalendarDate;
import harvestfestival.calendar.FestivalDefinition;
import harvestfestival.calendar.FestivalRegistry;
import harvestfestival.calendar.NpcBirthdays;
import harvestfestival.calendar.Season;
import harvestfestival.calendar.WorldCalendar;
import harvestfestival.player.PlayerBirthday;
import harvestfestival.player.PlayerRelationships;
import harvestfestival.player.RelationStatus;
import io.netty.buffer.ByteBuf;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

/** Authoritative server snapshot sent to open or refresh the client calendar screen. */
public record CalendarSnapshot(
        CalendarDate currentDate,
        Optional<BirthdayDate> playerBirthday,
        List<FestivalEntry> festivals,
        List<NpcBirthdayEntry> npcBirthdays
) {
    private static final Season[] SEASONS = Season.values();

    private static final StreamCodec<ByteBuf, CalendarDate> DATE_STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_LONG,
            CalendarDate::elapsedDays,
            ByteBufCodecs.VAR_INT,
            CalendarDate::daysPerSeason,
            CalendarDate::new);

    public static final StreamCodec<ByteBuf, CalendarSnapshot> STREAM_CODEC = StreamCodec.composite(
            DATE_STREAM_CODEC,
            CalendarSnapshot::currentDate,
            PlayerBirthday.STREAM_CODEC,
            CalendarSnapshot::playerBirthday,
            FestivalEntry.STREAM_CODEC.apply(ByteBufCodecs.list()),
            CalendarSnapshot::festivals,
            NpcBirthdayEntry.STREAM_CODEC.apply(ByteBufCodecs.list()),
            CalendarSnapshot::npcBirthdays,
            CalendarSnapshot::new);

    public CalendarSnapshot {
        Objects.requireNonNull(currentDate, "currentDate");
        Objects.requireNonNull(playerBirthday, "playerBirthday");
        festivals = List.copyOf(Objects.requireNonNull(festivals, "festivals"));
        npcBirthdays = List.copyOf(Objects.requireNonNull(npcBirthdays, "npcBirthdays"));
    }

    public boolean canChooseBirthday() {
        return playerBirthday.isEmpty();
    }

    public static CalendarSnapshot capture(ServerPlayer player) {
        Objects.requireNonNull(player, "player");
        CalendarDate today = WorldCalendar.get(player.level().getServer());
        return build(
                today,
                PlayerBirthday.get(player),
                FestivalRegistry.INSTANCE.all(),
                NpcBirthdays.INSTANCE.all(),
                npcId -> PlayerRelationships.hasStatus(player, npcId, RelationStatus.MET));
    }

    public static CalendarSnapshot build(
            CalendarDate currentDate,
            Optional<BirthdayDate> playerBirthday,
            Collection<FestivalDefinition> festivals,
            Map<Identifier, BirthdayDate> npcBirthdays,
            Predicate<Identifier> isMetNpc) {
        Objects.requireNonNull(currentDate, "currentDate");
        Objects.requireNonNull(playerBirthday, "playerBirthday");
        Objects.requireNonNull(festivals, "festivals");
        Objects.requireNonNull(npcBirthdays, "npcBirthdays");
        Objects.requireNonNull(isMetNpc, "isMetNpc");

        List<FestivalEntry> festivalEntries = festivals.stream()
                .sorted(Comparator.comparing(def -> def.id().toString()))
                .map(def -> new FestivalEntry(def.id(), def.season(), def.day(), def.nameKey()))
                .toList();

        List<NpcBirthdayEntry> birthdayEntries = npcBirthdays.entrySet().stream()
                .filter(entry -> isMetNpc.test(entry.getKey()))
                .sorted(Comparator.comparing(entry -> entry.getKey().toString()))
                .map(entry -> new NpcBirthdayEntry(
                        entry.getKey(),
                        entry.getValue(),
                        npcNameKey(entry.getKey())))
                .toList();

        return new CalendarSnapshot(currentDate, playerBirthday, festivalEntries, birthdayEntries);
    }

    public static String npcNameKey(Identifier npcId) {
        Objects.requireNonNull(npcId, "npcId");
        return npcId.getNamespace() + ".npc." + npcId.getPath() + ".name";
    }

    public record FestivalEntry(Identifier id, Season season, int day, String nameKey) {
        public static final StreamCodec<ByteBuf, FestivalEntry> STREAM_CODEC = StreamCodec.composite(
                Identifier.STREAM_CODEC,
                FestivalEntry::id,
                ByteBufCodecs.idMapper(index -> {
                    if (index < 0 || index >= SEASONS.length) {
                        throw new IllegalArgumentException("Unknown season ordinal: " + index);
                    }
                    return SEASONS[index];
                }, Season::ordinal),
                FestivalEntry::season,
                ByteBufCodecs.VAR_INT,
                FestivalEntry::day,
                ByteBufCodecs.STRING_UTF8,
                FestivalEntry::nameKey,
                FestivalEntry::new);

        public FestivalEntry {
            Objects.requireNonNull(id, "id");
            CalendarDate.of(day, season, 1L);
            if (nameKey == null || nameKey.isBlank()) {
                throw new IllegalArgumentException("nameKey must not be blank");
            }
        }
    }

    public record NpcBirthdayEntry(Identifier npcId, BirthdayDate date, String nameKey) {
        public static final StreamCodec<ByteBuf, NpcBirthdayEntry> STREAM_CODEC = StreamCodec.composite(
                Identifier.STREAM_CODEC,
                NpcBirthdayEntry::npcId,
                BirthdayDate.STREAM_CODEC,
                NpcBirthdayEntry::date,
                ByteBufCodecs.STRING_UTF8,
                NpcBirthdayEntry::nameKey,
                NpcBirthdayEntry::new);

        public NpcBirthdayEntry {
            Objects.requireNonNull(npcId, "npcId");
            Objects.requireNonNull(date, "date");
            if (nameKey == null || nameKey.isBlank()) {
                throw new IllegalArgumentException("nameKey must not be blank");
            }
        }
    }
}
