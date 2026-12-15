package harvestfestival.economy;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/** Replaceable Level 2 service bridge for player currency access and mutations. */
public interface EconomyService {
    long getGold(Player player);

    void setGold(ServerPlayer player, long amount);

    void addGold(ServerPlayer player, long delta);

    static EconomyService get() {
        return EconomyServiceHolder.get();
    }

    static EconomyService defaultService() {
        return EconomyServiceHolder.DEFAULT;
    }

    static void registerDefault(EconomyService service) {
        EconomyServiceHolder.registerDefault(service);
    }

    static void register(EconomyService service) {
        EconomyServiceHolder.register(service);
    }

    static void reset() {
        EconomyServiceHolder.reset();
    }
}
