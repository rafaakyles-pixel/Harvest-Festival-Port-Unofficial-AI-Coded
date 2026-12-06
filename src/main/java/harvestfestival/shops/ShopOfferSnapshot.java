package harvestfestival.shops;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;

/** Client-bound snapshot of a single shop offer for the current season and day. */
public record ShopOfferSnapshot(
        String listingId,
        Identifier itemId,
        int count,
        long cost,
        int remainingStock
) {
    public static final StreamCodec<ByteBuf, ShopOfferSnapshot> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, ShopOfferSnapshot::listingId,
            Identifier.STREAM_CODEC, ShopOfferSnapshot::itemId,
            ByteBufCodecs.VAR_INT, ShopOfferSnapshot::count,
            ByteBufCodecs.VAR_LONG, ShopOfferSnapshot::cost,
            ByteBufCodecs.VAR_INT, ShopOfferSnapshot::remainingStock,
            ShopOfferSnapshot::new
    );
}
