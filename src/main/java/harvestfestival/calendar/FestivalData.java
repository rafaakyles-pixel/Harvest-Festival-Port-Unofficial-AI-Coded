package harvestfestival.calendar;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.neoforged.neoforge.common.NeoForge;

/** Overworld saved state storing an optional administrative festival override. */
public final class FestivalData extends SavedData {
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

    public static Optional<FestivalDefinition> getActive(MinecraftServer server) {
        if (server == null) {
            return Optional.empty();
        }
        return get(server).resolveActive(WorldCalendar.get(server), FestivalRegistry.INSTANCE);
    }

    public static Optional<Component> festivalAnnouncement(Optional<FestivalDefinition> festival) {
        return festival.map(def -> Component.translatable(
                "harvestfestival.festival.today",
                Component.translatable(def.nameKey())));
    }

    public static void setOverride(MinecraftServer server, Identifier id) {
        Optional<FestivalDefinition> previous = getActive(server);
        get(server).setOverride(id);
        Optional<FestivalDefinition> current = getActive(server);
        notifyFestivalChanged(server, previous, current);
    }

    public static boolean clearOverride(MinecraftServer server) {
        Optional<FestivalDefinition> previous = getActive(server);
        boolean cleared = get(server).clearOverride();
        if (cleared) {
            Optional<FestivalDefinition> current = getActive(server);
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

    public static void onNewDay(NewDayEvent event) {
        MinecraftServer server = event.getServer();
        FestivalData data = get(server);
        Optional<FestivalDefinition> previous = data
                .resolveActive(event.getPreviousDate(), FestivalRegistry.INSTANCE);
        Optional<FestivalDefinition> active = data
                .resolveActive(event.getCurrentDate(), FestivalRegistry.INSTANCE);
        notifyFestivalChanged(server, previous, active);
        Optional<Component> announcement = festivalAnnouncement(active);
        if (announcement.isEmpty()) {
            return;
        }
        Component message = announcement.get();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            player.sendSystemMessage(message);
        }
    }
}
