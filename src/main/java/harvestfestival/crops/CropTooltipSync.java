package harvestfestival.crops;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import harvestfestival.core.HfCore;
import java.util.List;
import java.util.Objects;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Synchronizes crop tooltip metadata from server datapacks to client for tag-based seed tooltips. */
public final class CropTooltipSync {
    public record Snapshot(List<CropTooltipInfo> crops) implements CustomPacketPayload {
        public static final Type<Snapshot> TYPE =
                new Type<>(Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "crop_tooltips"));

        public static final Codec<Snapshot> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                CropTooltipInfo.CODEC.listOf().fieldOf("crops").forGetter(Snapshot::crops)
        ).apply(instance, Snapshot::new));

        public Snapshot {
            crops = crops == null ? List.of() : List.copyOf(crops);
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    private static volatile List<CropTooltipInfo> clientCrops = List.of();

    private CropTooltipSync() {}

    public static void register(IEventBus modBus) {
        modBus.addListener(CropTooltipSync::registerPayloads);
        NeoForge.EVENT_BUS.addListener(CropTooltipSync::onDatapackSync);
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(
                Snapshot.TYPE,
                ByteBufCodecs.fromCodec(Snapshot.CODEC),
                (message, context) -> context.enqueueWork(() -> clientCrops = message.crops())
        );
    }

    private static void onDatapackSync(OnDatapackSyncEvent event) {
        Snapshot snapshot = buildServerSnapshot();
        event.getRelevantPlayers().forEach(player -> PacketDistributor.sendToPlayer(player, snapshot));
    }

    public static Snapshot buildServerSnapshot() {
        List<CropTooltipInfo> list = CropDefinitions.INSTANCE.all().stream()
                .map(CropTooltipInfo::fromDefinition)
                .toList();
        return new Snapshot(list);
    }

    public static CropTooltipInfo clientMatch(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return null;
        }
        List<CropTooltipInfo> active = clientCrops;
        if (!active.isEmpty()) {
            for (CropTooltipInfo info : active) {
                if (stack.is(TagKey.create(Registries.ITEM, info.seedTagId()))) {
                    return info;
                }
            }
            return null;
        }
        // Fallback for integrated singleplayer before sync or in-memory unit tests.
        CropDefinition local = CropDefinitions.INSTANCE.forSeed(stack);
        return local != null ? CropTooltipInfo.fromDefinition(local) : null;
    }

    public static CropTooltipInfo clientById(Identifier cropId) {
        if (cropId == null) {
            return null;
        }
        List<CropTooltipInfo> active = clientCrops;
        if (!active.isEmpty()) {
            for (CropTooltipInfo info : active) {
                if (cropId.equals(info.id())) {
                    return info;
                }
            }
            return null;
        }
        CropDefinition local = CropDefinitions.INSTANCE.get(cropId);
        return local != null ? CropTooltipInfo.fromDefinition(local) : null;
    }

    public static void setClientForTests(List<CropTooltipInfo> crops) {
        clientCrops = crops == null ? List.of() : List.copyOf(crops);
    }

    public static void clearClient() {
        clientCrops = List.of();
    }
}
