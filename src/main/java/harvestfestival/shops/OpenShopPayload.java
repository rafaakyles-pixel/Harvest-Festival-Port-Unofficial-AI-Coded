package harvestfestival.shops;

import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Server-to-client payload opening or refreshing the NPC shop screen with offers, demolitions, and sell entries. */
public record OpenShopPayload(
        int entityId,
        Identifier shopId,
        String shopNameKey,
        long playerGold,
        boolean canSell,
        boolean startInSellMode,
        List<ShopOfferSnapshot> offers,
        List<ShopOfferSnapshot> demolishOffers,
        List<ShopSellEntrySnapshot> sellEntries,
        String npcNameKey,
        List<String> greetingKeys
) implements CustomPacketPayload {
    public static final Type<OpenShopPayload> TYPE =
            new Type<>(Identifier.parse("harvestfestival:open_shop"));

    public OpenShopPayload(
            int entityId,
            Identifier shopId,
            String shopNameKey,
            long playerGold,
            List<ShopOfferSnapshot> offers) {
        this(entityId, shopId, shopNameKey, playerGold, false, false, offers, List.of(), List.of(), "", List.of());
    }

    public OpenShopPayload(
            int entityId,
            Identifier shopId,
            String shopNameKey,
            long playerGold,
            boolean canSell,
            boolean startInSellMode,
            List<ShopOfferSnapshot> offers,
            List<ShopOfferSnapshot> demolishOffers,
            List<ShopSellEntrySnapshot> sellEntries) {
        this(entityId, shopId, shopNameKey, playerGold, canSell, startInSellMode, offers, demolishOffers, sellEntries, "", List.of());
    }

    public OpenShopPayload {
        offers = offers == null ? List.of() : List.copyOf(offers);
        demolishOffers = demolishOffers == null ? List.of() : List.copyOf(demolishOffers);
        sellEntries = sellEntries == null ? List.of() : List.copyOf(sellEntries);
        npcNameKey = npcNameKey == null ? "" : npcNameKey;
        greetingKeys = greetingKeys == null
                ? List.of()
                : greetingKeys.stream().filter(s -> s != null && !s.isBlank()).toList();
    }

    public static final StreamCodec<ByteBuf, OpenShopPayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> {
                ByteBufCodecs.VAR_INT.encode(buf, payload.entityId);
                Identifier.STREAM_CODEC.encode(buf, payload.shopId);
                ByteBufCodecs.STRING_UTF8.encode(buf, payload.shopNameKey);
                ByteBufCodecs.VAR_LONG.encode(buf, payload.playerGold);
                ByteBufCodecs.BOOL.encode(buf, payload.canSell);
                ByteBufCodecs.BOOL.encode(buf, payload.startInSellMode);
                encodeOffers(buf, payload.offers);
                encodeOffers(buf, payload.demolishOffers);
                ByteBufCodecs.VAR_INT.encode(buf, payload.sellEntries.size());
                for (ShopSellEntrySnapshot entry : payload.sellEntries) {
                    ShopSellEntrySnapshot.STREAM_CODEC.encode(buf, entry);
                }
                ByteBufCodecs.STRING_UTF8.encode(buf, payload.npcNameKey);
                ByteBufCodecs.VAR_INT.encode(buf, payload.greetingKeys.size());
                for (String key : payload.greetingKeys) {
                    ByteBufCodecs.STRING_UTF8.encode(buf, key);
                }
            },
            buf -> {
                int entityId = ByteBufCodecs.VAR_INT.decode(buf);
                Identifier shopId = Identifier.STREAM_CODEC.decode(buf);
                String shopNameKey = ByteBufCodecs.STRING_UTF8.decode(buf);
                long playerGold = ByteBufCodecs.VAR_LONG.decode(buf);
                boolean canSell = ByteBufCodecs.BOOL.decode(buf);
                boolean startInSellMode = ByteBufCodecs.BOOL.decode(buf);
                List<ShopOfferSnapshot> offers = decodeOffers(buf);
                List<ShopOfferSnapshot> demolishOffers = decodeOffers(buf);
                int sellCount = ByteBufCodecs.VAR_INT.decode(buf);
                List<ShopSellEntrySnapshot> sellEntries = new ArrayList<>(sellCount);
                for (int i = 0; i < sellCount; i++) {
                    sellEntries.add(ShopSellEntrySnapshot.STREAM_CODEC.decode(buf));
                }
                String npcNameKey = ByteBufCodecs.STRING_UTF8.decode(buf);
                int greetingCount = ByteBufCodecs.VAR_INT.decode(buf);
                List<String> greetingKeys = new ArrayList<>(greetingCount);
                for (int i = 0; i < greetingCount; i++) {
                    greetingKeys.add(ByteBufCodecs.STRING_UTF8.decode(buf));
                }
                return new OpenShopPayload(
                        entityId, shopId, shopNameKey, playerGold,
                        canSell, startInSellMode, offers, demolishOffers, sellEntries,
                        npcNameKey, greetingKeys);
            }
    );

    private static void encodeOffers(ByteBuf buf, List<ShopOfferSnapshot> list) {
        ByteBufCodecs.VAR_INT.encode(buf, list.size());
        for (ShopOfferSnapshot offer : list) {
            ShopOfferSnapshot.STREAM_CODEC.encode(buf, offer);
        }
    }

    private static List<ShopOfferSnapshot> decodeOffers(ByteBuf buf) {
        int count = ByteBufCodecs.VAR_INT.decode(buf);
        List<ShopOfferSnapshot> list = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            list.add(ShopOfferSnapshot.STREAM_CODEC.decode(buf));
        }
        return list;
    }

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
