package harvestfestival.npcs;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import harvestfestival.calendar.CalendarDate;
import harvestfestival.calendar.Season;
import harvestfestival.town.Town;
import java.time.DayOfWeek;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import net.minecraft.resources.Identifier;

/** Data-driven daily schedule resolving an NPC's target town anchor by festival, season, weekday and time of day. */
public final class NpcSchedule {
    public static final Codec<DayOfWeek> WEEKDAY_CODEC = Codec.STRING.comapFlatMap(
            raw -> switch (raw.trim().toLowerCase(Locale.ROOT)) {
                case "sunday" -> DataResult.success(DayOfWeek.SUNDAY);
                case "monday" -> DataResult.success(DayOfWeek.MONDAY);
                case "tuesday" -> DataResult.success(DayOfWeek.TUESDAY);
                case "wednesday" -> DataResult.success(DayOfWeek.WEDNESDAY);
                case "thursday" -> DataResult.success(DayOfWeek.THURSDAY);
                case "friday" -> DataResult.success(DayOfWeek.FRIDAY);
                case "saturday" -> DataResult.success(DayOfWeek.SATURDAY);
                default -> DataResult.error(() -> "Invalid weekday: " + raw);
            },
            day -> day.name().toLowerCase(Locale.ROOT)
    );

    public static final Codec<NpcSchedule> CODEC = RecordCodecBuilder.<RawSchedule>create(i -> i.group(
            Codec.STRING.optionalFieldOf("default_location").forGetter(RawSchedule::defaultLocation),
            Codec.doubleRange(0.25D, 256.0D).optionalFieldOf("default_distance", Target.DEFAULT_DISTANCE)
                    .forGetter(RawSchedule::defaultDistance),
            Codec.intRange(1, 1000).optionalFieldOf("default_updates_before_teleport", Target.DEFAULT_UPDATES_BEFORE_TELEPORT)
                    .forGetter(RawSchedule::defaultUpdatesBeforeTeleport),
            Entry.CODEC.listOf().optionalFieldOf("entries", List.of()).forGetter(RawSchedule::entries),
            HolidayEntry.CODEC.listOf().optionalFieldOf("holiday_entries", List.of()).forGetter(RawSchedule::holidayEntries)
    ).apply(i, RawSchedule::new)).flatXmap(NpcSchedule::fromRaw, schedule -> DataResult.success(schedule.toRaw()));

    private final Optional<Target> defaultTarget;
    private final List<Entry> entries;
    private final List<HolidayEntry> holidayEntries;
    private final TreeMap<Season, TreeMap<DayOfWeek, TreeMap<Long, Target>>> seasonalMap;
    private final Map<Identifier, TreeMap<Long, Target>> holidayMap;

    public NpcSchedule(Optional<Target> defaultTarget, List<Entry> entries) {
        this(defaultTarget, entries, List.of());
    }

    public NpcSchedule(Optional<Target> defaultTarget, List<Entry> entries, List<HolidayEntry> holidayEntries) {
        this.defaultTarget = defaultTarget;
        this.entries = List.copyOf(entries);
        this.holidayEntries = List.copyOf(holidayEntries);
        this.seasonalMap = buildIndex(this.entries);
        this.holidayMap = buildHolidayIndex(this.holidayEntries);
    }

    private static DataResult<NpcSchedule> fromRaw(RawSchedule raw) {
        if (raw.defaultLocation().isPresent()) {
            var targetResult = Target.parse(
                    raw.defaultLocation().get(),
                    raw.defaultDistance(),
                    raw.defaultUpdatesBeforeTeleport());
            if (targetResult.isError()) {
                return DataResult.error(() -> targetResult.error().orElseThrow().message());
            }
            return DataResult.success(new NpcSchedule(
                    Optional.of(targetResult.getOrThrow()),
                    raw.entries(),
                    raw.holidayEntries()));
        }
        return DataResult.success(new NpcSchedule(Optional.empty(), raw.entries(), raw.holidayEntries()));
    }

    private RawSchedule toRaw() {
        return new RawSchedule(
                defaultTarget.map(Target::location),
                defaultTarget.map(Target::distance).orElse(Target.DEFAULT_DISTANCE),
                defaultTarget.map(Target::updatesBeforeTeleport).orElse(Target.DEFAULT_UPDATES_BEFORE_TELEPORT),
                entries,
                holidayEntries);
    }

    private static TreeMap<Season, TreeMap<DayOfWeek, TreeMap<Long, Target>>> buildIndex(List<Entry> entries) {
        TreeMap<Season, TreeMap<DayOfWeek, TreeMap<Long, Target>>> map = new TreeMap<>();
        Comparator<DayOfWeek> weekdayOrder = Comparator.comparingInt(NpcSchedule::sundayFirstOrder);
        for (Entry entry : entries) {
            TreeMap<DayOfWeek, TreeMap<Long, Target>> weekdayMap =
                    map.computeIfAbsent(entry.season(), s -> new TreeMap<>(weekdayOrder));
            TreeMap<Long, Target> hourlyMap =
                    weekdayMap.computeIfAbsent(entry.weekday(), d -> new TreeMap<>());
            hourlyMap.put(entry.time(), entry.target());
        }
        return map;
    }

    private static Map<Identifier, TreeMap<Long, Target>> buildHolidayIndex(List<HolidayEntry> holidayEntries) {
        Map<Identifier, TreeMap<Long, Target>> map = new HashMap<>();
        for (HolidayEntry entry : holidayEntries) {
            map.computeIfAbsent(entry.festival(), f -> new TreeMap<>())
                    .put(entry.time(), entry.target());
        }
        return Map.copyOf(map);
    }

    /** Preserves the original Weekday enum order (SUNDAY=0 .. SATURDAY=6) for inheritance lookup. */
    static int sundayFirstOrder(DayOfWeek day) {
        return day == DayOfWeek.SUNDAY ? 0 : day.getValue();
    }

    public Optional<Target> defaultTarget() {
        return defaultTarget;
    }

    public List<Entry> entries() {
        return entries;
    }

    public List<HolidayEntry> holidayEntries() {
        return holidayEntries;
    }

    public Optional<Target> resolve(Season season, DayOfWeek weekday, long timeOfDay) {
        return resolve(season, weekday, timeOfDay, Optional.empty());
    }

    public Optional<Target> resolve(
            Season season,
            DayOfWeek weekday,
            long timeOfDay,
            Optional<Identifier> activeFestival) {
        if (defaultTarget.isEmpty() && entries.isEmpty() && holidayEntries.isEmpty()) {
            return Optional.empty();
        }
        long normalizedTime = Math.floorMod(timeOfDay, CalendarDate.TICKS_PER_DAY);
        if (activeFestival != null && activeFestival.isPresent()) {
            TreeMap<Long, Target> festivalHourly = holidayMap.get(activeFestival.get());
            if (festivalHourly != null) {
                Long timeKey = festivalHourly.floorKey(normalizedTime);
                if (timeKey != null) {
                    return Optional.of(festivalHourly.get(timeKey));
                }
            }
        }
        Season seasonalKey = seasonalMap.floorKey(season);
        if (seasonalKey != null) {
            TreeMap<DayOfWeek, TreeMap<Long, Target>> weekdayMap = seasonalMap.get(seasonalKey);
            DayOfWeek weekdayKey = weekdayMap.floorKey(weekday);
            if (weekdayKey != null) {
                TreeMap<Long, Target> hourlyMap = weekdayMap.get(weekdayKey);
                Long timeKey = hourlyMap.floorKey(normalizedTime);
                if (timeKey != null) {
                    return Optional.of(hourlyMap.get(timeKey));
                }
            }
        }
        return defaultTarget;
    }

    public record Target(String location, double distance, int updatesBeforeTeleport) {
        public static final double DEFAULT_DISTANCE = 5.0D;
        public static final int DEFAULT_UPDATES_BEFORE_TELEPORT = 10;

        public Target {
            location = Town.normalizeLocation(location);
            if (distance < 0.25D) {
                throw new IllegalArgumentException("Schedule distance must be >= 0.25: " + distance);
            }
            if (updatesBeforeTeleport < 1) {
                throw new IllegalArgumentException("Schedule updatesBeforeTeleport must be >= 1: " + updatesBeforeTeleport);
            }
        }

        static DataResult<Target> parse(String rawLocation, double distance, int updatesBeforeTeleport) {
            try {
                return DataResult.success(new Target(rawLocation, distance, updatesBeforeTeleport));
            } catch (IllegalArgumentException ex) {
                return DataResult.error(ex::getMessage);
            }
        }
    }

    public record Entry(Season season, DayOfWeek weekday, long time, Target target) {
        public static final Codec<Entry> CODEC = RecordCodecBuilder.<RawEntry>create(i -> i.group(
                Season.CODEC.fieldOf("season").forGetter(RawEntry::season),
                WEEKDAY_CODEC.fieldOf("weekday").forGetter(RawEntry::weekday),
                Codec.LONG.validate(v -> v >= 0L && v <= CalendarDate.TICKS_PER_DAY
                        ? DataResult.success(v)
                        : DataResult.error(() -> "Schedule time out of range [0.." + CalendarDate.TICKS_PER_DAY + "]: " + v))
                        .fieldOf("time").forGetter(RawEntry::time),
                Codec.STRING.fieldOf("location").forGetter(RawEntry::location),
                Codec.doubleRange(0.25D, 256.0D).optionalFieldOf("distance", Target.DEFAULT_DISTANCE)
                        .forGetter(RawEntry::distance),
                Codec.intRange(1, 1000).optionalFieldOf("updates_before_teleport", Target.DEFAULT_UPDATES_BEFORE_TELEPORT)
                        .forGetter(RawEntry::updatesBeforeTeleport)
        ).apply(i, RawEntry::new)).flatXmap(
                raw -> Target.parse(raw.location(), raw.distance(), raw.updatesBeforeTeleport())
                        .map(target -> new Entry(raw.season(), raw.weekday(), raw.time(), target)),
                entry -> DataResult.success(new RawEntry(
                        entry.season(),
                        entry.weekday(),
                        entry.time(),
                        entry.target().location(),
                        entry.target().distance(),
                        entry.target().updatesBeforeTeleport()))
        );
    }

    public record HolidayEntry(Identifier festival, long time, Target target) {
        public static final Codec<HolidayEntry> CODEC = RecordCodecBuilder.<RawHolidayEntry>create(i -> i.group(
                Identifier.CODEC.fieldOf("festival").forGetter(RawHolidayEntry::festival),
                Codec.LONG.validate(v -> v >= 0L && v <= CalendarDate.TICKS_PER_DAY
                        ? DataResult.success(v)
                        : DataResult.error(() -> "Holiday schedule time out of range [0.." + CalendarDate.TICKS_PER_DAY + "]: " + v))
                        .fieldOf("time").forGetter(RawHolidayEntry::time),
                Codec.STRING.fieldOf("location").forGetter(RawHolidayEntry::location),
                Codec.doubleRange(0.25D, 256.0D).optionalFieldOf("distance", Target.DEFAULT_DISTANCE)
                        .forGetter(RawHolidayEntry::distance),
                Codec.intRange(1, 1000).optionalFieldOf("updates_before_teleport", Target.DEFAULT_UPDATES_BEFORE_TELEPORT)
                        .forGetter(RawHolidayEntry::updatesBeforeTeleport)
        ).apply(i, RawHolidayEntry::new)).flatXmap(
                raw -> Target.parse(raw.location(), raw.distance(), raw.updatesBeforeTeleport())
                        .map(target -> new HolidayEntry(raw.festival(), raw.time(), target)),
                entry -> DataResult.success(new RawHolidayEntry(
                        entry.festival(),
                        entry.time(),
                        entry.target().location(),
                        entry.target().distance(),
                        entry.target().updatesBeforeTeleport()))
        );
    }

    private record RawSchedule(
            Optional<String> defaultLocation,
            double defaultDistance,
            int defaultUpdatesBeforeTeleport,
            List<Entry> entries,
            List<HolidayEntry> holidayEntries
    ) {}

    private record RawEntry(
            Season season,
            DayOfWeek weekday,
            long time,
            String location,
            double distance,
            int updatesBeforeTeleport
    ) {}

    private record RawHolidayEntry(
            Identifier festival,
            long time,
            String location,
            double distance,
            int updatesBeforeTeleport
    ) {}
}
