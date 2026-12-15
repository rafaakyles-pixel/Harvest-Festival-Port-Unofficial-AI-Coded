package harvestfestival.calendar.mixin;

import harvestfestival.calendar.ClockRules;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.clock.ServerClockManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerClockManager.class)
abstract class EmptyServerClockMixin {
    @Shadow private MinecraftServer server;

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void harvestfestival$emptyServerClock(CallbackInfo callback) {
        if (ClockRules.blocked(server)) callback.cancel();
    }
}
