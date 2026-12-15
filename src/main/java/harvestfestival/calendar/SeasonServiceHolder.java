package harvestfestival.calendar;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;

final class SeasonServiceHolder {
    static final SeasonService DEFAULT = new SeasonService() {
        @Override
        public Season getSeason(MinecraftServer server) {
            return WorldCalendar.get(server).season();
        }

        @Override
        public Season getSeason(Level level) {
            return WorldCalendar.get(level).season();
        }
    };

    private static final AtomicReference<SeasonService> ACTIVE = new AtomicReference<>(DEFAULT);

    private SeasonServiceHolder() {}

    static SeasonService get() {
        return ACTIVE.get();
    }

    static void set(SeasonService service) {
        ACTIVE.set(Objects.requireNonNull(service, "service"));
    }

    static void reset() {
        ACTIVE.set(DEFAULT);
    }
}
