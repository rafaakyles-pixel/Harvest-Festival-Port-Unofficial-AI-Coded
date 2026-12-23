package harvestfestival.shops;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Client-to-server request to sell a quantity of an item or buyback rule entry to a shop. */
public record SellShopItemPayload(
        int entityId,
        Identifier shopId,
        String entryId,
        int quantity
) implements CustomPacketPayload {
    public static final Type<SellShopItemPayload> TYPE =
            new Type<>(Identifier.parse("harvestfestival:sell_shop_item"));

    public static final StreamCodec<ByteBuf, SellShopItemPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SellShopItemPayload::entityId,
            Identifier.STREAM_CODEC, SellShopItemPayload::shopId,
            ByteBufCodecs.STRING_UTF8, SellShopItemPayload::entryId,
            ByteBufCodecs.VAR_INT, SellShopItemPayload::quantity,
            SellShopItemPayload::new
    );

    @Override
    public Type<SellShopItemPayload> type() {
        return TYPE;
    }
}
