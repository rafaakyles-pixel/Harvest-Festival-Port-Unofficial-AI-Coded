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

    public static void onNewDay(NewDayEvent event) {
        MinecraftServer server = event.getServer();
        Optional<FestivalDefinition> active = get(server)
                .resolveActive(event.getCurrentDate(), FestivalRegistry.INSTANCE);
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
