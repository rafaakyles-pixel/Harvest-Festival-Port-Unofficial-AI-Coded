package harvestfestival.calendar;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.neoforged.neoforge.common.NeoForge;

/** Overworld saved state storing an optional administrative festival override, plus per-town active resolution hook. */
public final class FestivalData extends SavedData {
    @FunctionalInterface
    public interface TownFestivalResolver {
        Optional<Identifier> resolveActiveFestivalId(ServerLevel level, BlockPos pos);
    }

    private static final TownFestivalResolver DEFAULT_TOWN_RESOLVER = (level, pos) -> Optional.empty();
    private static final AtomicReference<TownFestivalResolver> TOWN_RESOLVER =
            new AtomicReference<>(DEFAULT_TOWN_RESOLVER);

    public static final Codec<FestivalData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Identifier.CODEC.optionalFieldOf("override").forGetter(FestivalData::overrideFestival)
    ).apply(instance, FestivalData::new));

    public static final SavedDataType<FestivalData> TYPE = new SavedDataType<>(
            Identifier.parse("harvestfestival:festivals"),
            () -> new FestivalData(Optional.empty()),
            CODEC);

    private Optional<Identifier> overrideFestival;

    public FestivalData(Optional<Identifier> overrideFestival) {
        this.overrideFestival = Objects.requireNonNull(overrideFestival, "overrideFestival");
    }

    public static void setTownResolver(TownFestivalResolver resolver) {
        TOWN_RESOLVER.set(Objects.requireNonNull(resolver, "resolver"));
    }

    public static void resetTownResolver() {
        TOWN_RESOLVER.set(DEFAULT_TOWN_RESOLVER);
    }

    public Optional<Identifier> overrideFestival() {
        return overrideFestival;
    }

    public void setOverride(Identifier id) {
        Objects.requireNonNull(id, "id");
        if (!Optional.of(id).equals(overrideFestival)) {
            this.overrideFestival = Optional.of(id);
            setDirty();
        }
    }

    public boolean clearOverride() {
        if (overrideFestival.isEmpty()) {
            return false;
        }
        this.overrideFestival = Optional.empty();
        setDirty();
        return true;
    }

    public Optional<FestivalDefinition> resolveActive(CalendarDate date, FestivalRegistry registry) {
        if (overrideFestival.isPresent()) {
            Optional<FestivalDefinition> overridden = registry.get(overrideFestival.get());
            if (overridden.isPresent()) {
                return overridden;
            }
        }
        return registry.findByDate(date);
    }

    public static FestivalData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    /** Returns the active administrative festival override, if any. */
    public static Optional<FestivalDefinition> getOverride(MinecraftServer server) {
        if (server == null) {
            return Optional.empty();
        }
        return get(server).overrideFestival().flatMap(FestivalRegistry.INSTANCE::get);
    }

    public static Optional<FestivalDefinition> getActive(MinecraftServer server) {
        if (server == null) {
            return Optional.empty();
        }
        return get(server).resolveActive(WorldCalendar.get(server), FestivalRegistry.INSTANCE);
    }

    /**
     * Resolves the active festival at a world position: administrative override first,
     * then the per-town active festival resolved via {@link TownFestivalResolver}.
     */
    public static Optional<FestivalDefinition> getActiveAt(ServerLevel level, BlockPos pos) {
        if (level == null || level.getServer() == null) {
            return Optional.empty();
        }
        Optional<FestivalDefinition> override = getOverride(level.getServer());
        if (override.isPresent()) {
            return override;
        }
        if (pos == null) {
            return Optional.empty();
        }
        return TOWN_RESOLVER.get().resolveActiveFestivalId(level, pos)
                .flatMap(FestivalRegistry.INSTANCE::get);
    }

    public static Optional<Component> festivalAnnouncement(Optional<FestivalDefinition> festival) {
        return festival.map(def -> Component.translatable(
                "harvestfestival.festival.today",
                Component.translatable(def.nameKey())));
    }

    public static void setOverride(MinecraftServer server, Identifier id) {
        Optional<FestivalDefinition> previous = getOverride(server);
        get(server).setOverride(id);
        Optional<FestivalDefinition> current = getOverride(server);
        notifyFestivalChanged(server, previous, current);
    }

    public static boolean clearOverride(MinecraftServer server) {
        Optional<FestivalDefinition> previous = getOverride(server);
        boolean cleared = get(server).clearOverride();
        if (cleared) {
            Optional<FestivalDefinition> current = getOverride(server);
            notifyFestivalChanged(server, previous, current);
        }
        return cleared;
    }

    static void notifyFestivalChanged(
            MinecraftServer server,
            Optional<FestivalDefinition> previous,
            Optional<FestivalDefinition> current) {
        if (server == null) {
            return;
        }
        Optional<Identifier> prevId = previous.map(FestivalDefinition::id);
        Optional<Identifier> currId = current.map(FestivalDefinition::id);
        if (!prevId.equals(currId)) {
            NeoForge.EVENT_BUS.post(new FestivalChangedEvent(server, previous, current));
        }
    }

    /** Kept as a no-op compatibility hook; per-town festival transitions run in FestivalLifecycleManager. */
    public static void onNewDay(NewDayEvent event) {}
}
