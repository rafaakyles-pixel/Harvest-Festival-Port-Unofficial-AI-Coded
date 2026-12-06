package harvestfestival.shops;

import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Server-to-client payload opening or refreshing the NPC shop screen with live offers and gold. */
public record OpenShopPayload(
        int entityId,
        Identifier shopId,
        String shopNameKey,
        long playerGold,
        List<ShopOfferSnapshot> offers
) implements CustomPacketPayload {
    public static final Type<OpenShopPayload> TYPE =
            new Type<>(Identifier.parse("harvestfestival:open_shop"));

    public static final StreamCodec<ByteBuf, OpenShopPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, OpenShopPayload::entityId,
            Identifier.STREAM_CODEC, OpenShopPayload::shopId,
            ByteBufCodecs.STRING_UTF8, OpenShopPayload::shopNameKey,
            ByteBufCodecs.VAR_LONG, OpenShopPayload::playerGold,
            ShopOfferSnapshot.STREAM_CODEC.apply(ByteBufCodecs.list()), OpenShopPayload::offers,
            OpenShopPayload::new
    );

    private static volatile Consumer<OpenShopPayload> clientHandler = payload -> {};

    public static void setClientHandler(Consumer<OpenShopPayload> handler) {
        clientHandler = handler != null ? handler : payload -> {};
    }

    static void dispatchClient(OpenShopPayload payload) {
        clientHandler.accept(payload);
    }

    @Override
    public Type<OpenShopPayload> type() {
        return TYPE;
    }
}
