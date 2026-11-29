package harvestfestival.player;

import com.mojang.serialization.Codec;
import harvestfestival.HarvestFestival;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Server-only bed coordinates for fainting; never replaces vanilla's respawn configuration. */
public final class PlayerBedMemory {
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, HarvestFestival.MOD_ID);
    public static final Supplier<AttachmentType<Map<ResourceKey<Level>, BlockPos>>> BEDS =
            ATTACHMENTS.register("bed_memory", () -> AttachmentType.<Map<ResourceKey<Level>, BlockPos>>builder(Map::of)
                    .serialize(Codec.unboundedMap(Level.RESOURCE_KEY_CODEC, BlockPos.CODEC)
                            .xmap(Map::copyOf, Map::copyOf).fieldOf("points"))
                    .copyOnDeath().build());

    private PlayerBedMemory() {}

    public static void register(IEventBus modBus) {
        ATTACHMENTS.register(modBus);
    }

    /** Runs the actual setter first; a canceled call must not replace the remembered bed. */
    public static void capture(IAttachmentHolder holder, ServerPlayer.RespawnConfig requested, boolean bed,
            Runnable define, Supplier<ServerPlayer.RespawnConfig> actual) {
        define.run();
        if (bed && actual.get() == requested) {
            rememberOn(holder, requested.respawnData().dimension(), requested.respawnData().pos());
        }
    }

    static void rememberOn(IAttachmentHolder holder, ResourceKey<Level> dimension, BlockPos pos) {
        var points = new HashMap<>(holder.getData(BEDS));
        points.put(dimension, pos.immutable());
        holder.setData(BEDS, Map.copyOf(points));
    }

    /** No block lookup, dimension lookup or migration from an unproven RespawnConfig. */
    public static BlockPos destination(IAttachmentHolder holder, ResourceKey<Level> dimension, Supplier<BlockPos> fallback) {
        BlockPos pos = holder.getData(BEDS).get(dimension);
        return pos != null ? pos : fallback.get();
    }
}
