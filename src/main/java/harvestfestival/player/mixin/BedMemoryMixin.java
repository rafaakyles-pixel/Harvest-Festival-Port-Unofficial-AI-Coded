package harvestfestival.player.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import harvestfestival.player.PlayerBedMemory;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The spawn event has neither a bed origin nor a post-assignment notification. */
@Mixin(ServerPlayer.class)
abstract class BedMemoryMixin {
    @WrapOperation(method = "lambda$startSleepInBed$0", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerPlayer;setRespawnPosition(Lnet/minecraft/server/level/ServerPlayer$RespawnConfig;Z)V"))
    private void harvestfestival$rememberBed(ServerPlayer player, ServerPlayer.RespawnConfig config,
            boolean showMessage, Operation<Void> original) {
        var pos = config.respawnData().pos();
        boolean bed = player.level().hasChunkAt(pos) && player.level().getBlockState(pos).is(BlockTags.BEDS);
        // The call site constructs a fresh config. Identity proves that the cancellable setter accepted it.
        PlayerBedMemory.capture(player, config, bed,
                () -> original.call(player, config, showMessage), player::getRespawnConfig);
    }
}
