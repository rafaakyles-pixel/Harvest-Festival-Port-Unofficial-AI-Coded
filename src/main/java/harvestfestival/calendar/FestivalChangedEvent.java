package harvestfestival.calendar;

import java.util.Objects;
import java.util.Optional;
import net.minecraft.server.MinecraftServer;
import net.neoforged.bus.api.Event;

/** Fired on the logical server whenever the active festival changes (new day or admin command). */
public final class FestivalChangedEvent extends Event {
    private final MinecraftServer server;
    private final Optional<FestivalDefinition> previousFestival;
    private final Optional<FestivalDefinition> currentFestival;

    public FestivalChangedEvent(
            MinecraftServer server,
            Optional<FestivalDefinition> previousFestival,
            Optional<FestivalDefinition> currentFestival) {
        this.server = server;
        this.previousFestival = Objects.requireNonNull(previousFestival, "previousFestival");
        this.currentFestival = Objects.requireNonNull(currentFestival, "currentFestival");
    }

    public MinecraftServer getServer() {
        return server;
    }

    public Optional<FestivalDefinition> getPreviousFestival() {
        return previousFestival;
    }

    public Optional<FestivalDefinition> getCurrentFestival() {
        return currentFestival;
    }
}
