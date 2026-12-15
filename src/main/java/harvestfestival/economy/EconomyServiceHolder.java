package harvestfestival.economy;

import java.util.Objects;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

final class EconomyServiceHolder {
    static final EconomyService DEFAULT = new EconomyService() {
        @Override
        public long getGold(Player player) {
            return PlayerGold.get(player);
        }

        @Override
        public void setGold(ServerPlayer player, long amount) {
            PlayerGold.set(player, amount);
        }

        @Override
        public void addGold(ServerPlayer player, long delta) {
            PlayerGold.add(player, delta);
        }
    };

    private static volatile EconomyService defaultService = DEFAULT;
    private static volatile EconomyService active = DEFAULT;
    private static boolean overridden = false;

    private EconomyServiceHolder() {}

    static EconomyService get() {
        return active;
    }

    static synchronized void registerDefault(EconomyService service) {
        defaultService = Objects.requireNonNull(service, "service");
        if (!overridden) {
            active = defaultService;
        }
    }

    static synchronized void register(EconomyService service) {
        active = Objects.requireNonNull(service, "service");
        overridden = true;
    }

    static synchronized void reset() {
        overridden = false;
        active = defaultService;
    }
}
