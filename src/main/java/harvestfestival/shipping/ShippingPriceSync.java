package harvestfestival.shipping;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import harvestfestival.core.HfCore;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Synchronizes resolved item shipping prices (including tag rules and world overrides) to clients for tooltips. */
public final class ShippingPriceSync {
    public record Snapshot(Map<Identifier, Long> prices) implements CustomPacketPayload {
        public static final Type<Snapshot> TYPE =
                new Type<>(Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "shipping_prices_sync"));

        public static final Codec<Snapshot> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.unboundedMap(Identifier.CODEC, Codec.LONG).fieldOf("prices").forGetter(Snapshot::prices)
        ).apply(instance, Snapshot::new));

        public Snapshot {
            Map<Identifier, Long> clean = new HashMap<>();
            if (prices != null) {
                for (var entry : prices.entrySet()) {
                    if (entry.getKey() != null && entry.getValue() != null && entry.getValue() > 0L) {
                        clean.put(entry.getKey(), entry.getValue());
                    }
                }
            }
            prices = Map.copyOf(clean);
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    private static volatile Map<Identifier, Long> clientPrices = Map.of();

    private ShippingPriceSync() {}

    static void registerEvents() {
        NeoForge.EVENT_BUS.addListener(ShippingPriceSync::onDatapackSync);
    }

    static void applyClientSnapshot(Snapshot snapshot) {
        clientPrices = snapshot == null ? Map.of() : snapshot.prices();
    }

    private static void onDatapackSync(OnDatapackSyncEvent event) {
        Snapshot snapshot = buildServerSnapshot();
        event.getRelevantPlayers().forEach(player -> PacketDistributor.sendToPlayer(player, snapshot));
    }

    public static void broadcast(MinecraftServer server) {
        if (server == null) {
            return;
        }
        Snapshot snapshot = buildServerSnapshot();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            PacketDistributor.sendToPlayer(player, snapshot);
        }
    }

    public static Snapshot buildServerSnapshot() {
        Map<Identifier, Long> resolved = new HashMap<>();
        for (Item item : BuiltInRegistries.ITEM) {
            if (item == Items.AIR) {
                continue;
            }
            long price = ShippingPrices.INSTANCE.price(new ItemStack(item));
            if (price > 0L) {
                resolved.put(BuiltInRegistries.ITEM.getKey(item), price);
            }
        }
        return new Snapshot(resolved);
    }

    public static long clientPrice(ItemStack stack) {
        if (stack == null || stack.isEmpty() || stack.is(Items.AIR)) {
            return 0L;
        }
        Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return id == null ? 0L : clientPrices.getOrDefault(id, 0L);
    }

    public static void setClientForTests(Map<Identifier, Long> prices) {
        clientPrices = prices == null ? Map.of() : Map.copyOf(prices);
    }

    public static void clearClient() {
        clientPrices = Map.of();
    }
}
