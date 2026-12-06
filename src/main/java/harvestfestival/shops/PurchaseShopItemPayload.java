package harvestfestival.shops;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Client-to-server request to purchase a quantity of a specific shop listing. */
public record PurchaseShopItemPayload(
        int entityId,
        Identifier shopId,
        String listingId,
        int quantity
) implements CustomPacketPayload {
    public static final Type<PurchaseShopItemPayload> TYPE =
            new Type<>(Identifier.parse("harvestfestival:purchase_shop_item"));

    public static final StreamCodec<ByteBuf, PurchaseShopItemPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, PurchaseShopItemPayload::entityId,
            Identifier.STREAM_CODEC, PurchaseShopItemPayload::shopId,
            ByteBufCodecs.STRING_UTF8, PurchaseShopItemPayload::listingId,
            ByteBufCodecs.VAR_INT, PurchaseShopItemPayload::quantity,
            PurchaseShopItemPayload::new
    );

    @Override
    public Type<PurchaseShopItemPayload> type() {
        return TYPE;
    }
}
