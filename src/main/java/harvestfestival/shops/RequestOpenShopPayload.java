package harvestfestival.shops;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Client-to-server request to open the shop screen for a specific NPC entity in buy or sell mode. */
public record RequestOpenShopPayload(int entityId, boolean sellMode) implements CustomPacketPayload {
    public RequestOpenShopPayload(int entityId) {
        this(entityId, false);
    }

    public static final Type<RequestOpenShopPayload> TYPE =
            new Type<>(Identifier.parse("harvestfestival:request_open_shop"));

    public static final StreamCodec<ByteBuf, RequestOpenShopPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, RequestOpenShopPayload::entityId,
            ByteBufCodecs.BOOL, RequestOpenShopPayload::sellMode,
            RequestOpenShopPayload::new
    );

    @Override
    public Type<RequestOpenShopPayload> type() {
        return TYPE;
    }
}
