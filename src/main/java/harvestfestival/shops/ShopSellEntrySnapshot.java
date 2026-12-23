package harvestfestival.shops;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;

/** Client-bound snapshot of a single sellable entry (explicit buyback rule or shipping-valued inventory item). */
public record ShopSellEntrySnapshot(
        String entryId,
        Identifier iconItemId,
        String labelKey,
        long unitPrice,
        int ownedCount,
        int remainingStock
) {
    public ShopSellEntrySnapshot {
        entryId = entryId == null ? "" : entryId;
        labelKey = labelKey == null ? "" : labelKey;
        unitPrice = Math.max(0L, unitPrice);
        ownedCount = Math.max(0, ownedCount);
    }

    public boolean hasStockLimit() {
        return remainingStock >= 0;
    }

    public static final StreamCodec<ByteBuf, ShopSellEntrySnapshot> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, ShopSellEntrySnapshot::entryId,
            Identifier.STREAM_CODEC, ShopSellEntrySnapshot::iconItemId,
            ByteBufCodecs.STRING_UTF8, ShopSellEntrySnapshot::labelKey,
            ByteBufCodecs.VAR_LONG, ShopSellEntrySnapshot::unitPrice,
            ByteBufCodecs.VAR_INT, ShopSellEntrySnapshot::ownedCount,
            ByteBufCodecs.VAR_INT, ShopSellEntrySnapshot::remainingStock,
            ShopSellEntrySnapshot::new
    );
}
