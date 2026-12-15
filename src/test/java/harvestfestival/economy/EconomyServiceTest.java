package harvestfestival.economy;

import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.attachment.AttachmentHolder;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class EconomyServiceTest {
    @Test
    void defaultServiceDelegatesDirectlyToPlayerGoldWithoutBootstrapWrapper() {
        EconomyService.reset();
        assertSame(EconomyService.defaultService(), EconomyService.get());

        var holder = new AttachmentHolder() {};
        holder.setData(PlayerGold.GOLD, Long.MAX_VALUE);
        PlayerGold.addTo(holder, 1L);
        assertEquals(Long.MIN_VALUE, holder.getData(PlayerGold.GOLD));
    }

    @Test
    void registerDefaultOverrideAndResetFollowPrecedenceRules() {
        AtomicLong defaultBalance = new AtomicLong(100L);
        AtomicLong overrideBalance = new AtomicLong(500L);
        EconomyService initialDefault = new EconomyService() {
            @Override public long getGold(Player player) { return defaultBalance.get(); }
            @Override public void setGold(ServerPlayer player, long amount) { defaultBalance.set(amount); }
            @Override public void addGold(ServerPlayer player, long delta) { defaultBalance.addAndGet(delta); }
        };
        EconomyService nextDefault = new EconomyService() {
            @Override public long getGold(Player player) { return 250L; }
            @Override public void setGold(ServerPlayer player, long amount) {}
            @Override public void addGold(ServerPlayer player, long delta) {}
        };
        EconomyService override = new EconomyService() {
            @Override public long getGold(Player player) { return overrideBalance.get(); }
            @Override public void setGold(ServerPlayer player, long amount) { overrideBalance.set(amount); }
            @Override public void addGold(ServerPlayer player, long delta) { overrideBalance.addAndGet(delta); }
        };

        EconomyService previousDefault = EconomyService.get();

        try {
            assertNotNull(previousDefault);

            EconomyService.registerDefault(initialDefault);
            assertSame(initialDefault, EconomyService.get());
            assertEquals(100L, EconomyService.get().getGold(null));
            EconomyService.get().addGold(null, 50L);
            assertEquals(150L, EconomyService.get().getGold(null));

            EconomyService.register(override);
            assertSame(override, EconomyService.get());
            assertEquals(500L, EconomyService.get().getGold(null));

            // Updating the default provider must not displace an active external override.
            EconomyService.registerDefault(nextDefault);
            assertSame(override, EconomyService.get());

            EconomyService.reset();
            assertSame(nextDefault, EconomyService.get());
            assertEquals(250L, EconomyService.get().getGold(null));

            assertThrows(NullPointerException.class, () -> EconomyService.registerDefault(null));
            assertThrows(NullPointerException.class, () -> EconomyService.register(null));
        } finally {
            EconomyService.registerDefault(previousDefault);
            EconomyService.reset();
        }
    }
}
