package harvestfestival.buildings;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import harvestfestival.core.HfCore;
import harvestfestival.town.Town;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Synchronizes town centers and placed/queued building records so client preview reflects town rules and overlaps. */
public record SyncTownBuildingsPayload(List<Town> towns) implements CustomPacketPayload {
    public static final Type<SyncTownBuildingsPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "town_buildings_sync"));

    public static final Codec<SyncTownBuildingsPayload> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Town.CODEC.listOf().fieldOf("towns").forGetter(SyncTownBuildingsPayload::towns)
    ).apply(instance, SyncTownBuildingsPayload::new));

    public static final StreamCodec<ByteBuf, SyncTownBuildingsPayload> STREAM_CODEC =
            ByteBufCodecs.fromCodec(CODEC);

    public SyncTownBuildingsPayload {
        towns = towns == null ? List.of() : List.copyOf(towns);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
