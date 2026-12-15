package harvestfestival.calendar;

import java.util.Optional;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;

/** Replaceable Level 2 service bridge for season queries (e.g. Serene Seasons adapter). */
public interface SeasonService {
    Season getSeason(MinecraftServer server);

    Season getSeason(Level level);

    default Optional<Season> getAgriculturalSeason(ResourceKey<Level> dimension, Season baseSeason) {
        if (Level.NETHER.equals(dimension) || Level.END.equals(dimension)) {
            return Optional.empty();
        }
        return Optional.ofNullable(baseSeason);
    }

    default Optional<Season> getAgriculturalSeason(Level level) {
        return getAgriculturalSeason(level.dimension(), getSeason(level));
    }

    static SeasonService get() {
        return SeasonServiceHolder.get();
    }

    static SeasonService defaultService() {
        return SeasonServiceHolder.DEFAULT;
    }

    static void register(SeasonService service) {
        SeasonServiceHolder.set(service);
    }

    static void reset() {
        SeasonServiceHolder.reset();
    }
}
