package harvestfestival.shops;

import harvestfestival.core.SizeableSize;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;

/** Client-bound snapshot of a single shop offer (item, blueprint, or demolition) for the current season and day. */
public record ShopOfferSnapshot(
        String listingId,
        Identifier itemId,
        int count,
        long cost,
        int remainingStock,
        OfferKind kind,
        Optional<Identifier> buildingId,
        String displayNameKey,
        String tooltipKey,
        List<MaterialCost> materials,
        long refund,
        Optional<Integer> dyeColor,
        Optional<SizeableSize> sizeableSize,
        int growthDays
) {
    public enum OfferKind {
        ITEM,
        BLUEPRINT,
        DEMOLISH,
        ENTITY;

        private static final OfferKind[] VALUES = values();

        static OfferKind fromOrdinal(int ordinal) {
            if (ordinal < 0 || ordinal >= VALUES.length) {
                return ITEM;
            }
            return VALUES[ordinal];
        }
    }

    public record MaterialCost(
            Identifier iconItemId,
            String labelKey,
            int requiredCount,
            int ownedCount
    ) {
        public static final StreamCodec<ByteBuf, MaterialCost> STREAM_CODEC = StreamCodec.composite(
                Identifier.STREAM_CODEC, MaterialCost::iconItemId,
                ByteBufCodecs.STRING_UTF8, MaterialCost::labelKey,
                ByteBufCodecs.VAR_INT, MaterialCost::requiredCount,
                ByteBufCodecs.VAR_INT, MaterialCost::ownedCount,
                MaterialCost::new
        );

        public MaterialCost {
            requiredCount = Math.max(0, requiredCount);
            ownedCount = Math.max(0, ownedCount);
            labelKey = labelKey == null ? "" : labelKey;
        }

        public boolean isSatisfied() {
            return isSatisfied(1);
        }

        public boolean isSatisfied(int quantity) {
            if (quantity <= 0 || requiredCount <= 0) {
                return true;
            }
            if (requiredCount > Integer.MAX_VALUE / quantity) {
                return false;
            }
            return ownedCount >= requiredCount * quantity;
        }

        public int maxAffordableQuantity() {
            if (requiredCount <= 0) {
                return Integer.MAX_VALUE;
            }
            return Math.max(0, ownedCount) / requiredCount;
        }
    }

    public ShopOfferSnapshot(
            String listingId,
            Identifier itemId,
            int count,
            long cost,
            int remainingStock) {
        this(listingId, itemId, count, cost, remainingStock,
                OfferKind.ITEM, Optional.empty(), "", "", List.of(), 0L,
                Optional.empty(), Optional.empty(), 0);
    }

    public ShopOfferSnapshot(
            String listingId,
            Identifier itemId,
            int count,
            long cost,
            int remainingStock,
            OfferKind kind,
            Optional<Identifier> buildingId,
            String displayNameKey,
            String tooltipKey,
            List<MaterialCost> materials,
            long refund) {
        this(listingId, itemId, count, cost, remainingStock,
                kind, buildingId, displayNameKey, tooltipKey, materials, refund,
                Optional.empty(), Optional.empty(), 0);
    }

    public ShopOfferSnapshot(
            String listingId,
            Identifier itemId,
            int count,
            long cost,
            int remainingStock,
            OfferKind kind,
            Optional<Identifier> buildingId,
            String displayNameKey,
            String tooltipKey,
            List<MaterialCost> materials,
            long refund,
            Optional<Integer> dyeColor,
            Optional<SizeableSize> sizeableSize) {
        this(listingId, itemId, count, cost, remainingStock,
                kind, buildingId, displayNameKey, tooltipKey, materials, refund,
                dyeColor, sizeableSize, 0);
    }

    public ShopOfferSnapshot {
        kind = kind == null ? OfferKind.ITEM : kind;
        buildingId = buildingId == null ? Optional.empty() : buildingId;
        displayNameKey = displayNameKey == null ? "" : displayNameKey;
        tooltipKey = tooltipKey == null ? "" : tooltipKey;
        materials = materials == null ? List.of() : List.copyOf(materials);
        refund = Math.max(0L, refund);
        dyeColor = dyeColor == null ? Optional.empty() : dyeColor;
        sizeableSize = sizeableSize == null ? Optional.empty() : sizeableSize;
        growthDays = Math.max(0, growthDays);
    }

    public boolean hasGrowthDays() {
        return growthDays > 0;
    }

    public boolean hasMaterials() {
        return !materials.isEmpty();
    }

    public boolean isDemolition() {
        return kind == OfferKind.DEMOLISH;
    }

    public boolean isBlueprint() {
        return kind == OfferKind.BLUEPRINT;
    }

    public boolean isEntity() {
        return kind == OfferKind.ENTITY;
    }

    public static final StreamCodec<ByteBuf, ShopOfferSnapshot> STREAM_CODEC = StreamCodec.of(
            (buf, offer) -> {
                ByteBufCodecs.STRING_UTF8.encode(buf, offer.listingId);
                Identifier.STREAM_CODEC.encode(buf, offer.itemId);
                ByteBufCodecs.VAR_INT.encode(buf, offer.count);
                ByteBufCodecs.VAR_LONG.encode(buf, offer.cost);
                ByteBufCodecs.VAR_INT.encode(buf, offer.remainingStock);
                ByteBufCodecs.VAR_INT.encode(buf, offer.kind.ordinal());
                ByteBufCodecs.BOOL.encode(buf, offer.buildingId.isPresent());
                offer.buildingId.ifPresent(id -> Identifier.STREAM_CODEC.encode(buf, id));
                ByteBufCodecs.STRING_UTF8.encode(buf, offer.displayNameKey);
                ByteBufCodecs.STRING_UTF8.encode(buf, offer.tooltipKey);
                ByteBufCodecs.VAR_INT.encode(buf, offer.materials.size());
                for (MaterialCost mat : offer.materials) {
                    MaterialCost.STREAM_CODEC.encode(buf, mat);
                }
                ByteBufCodecs.VAR_LONG.encode(buf, offer.refund);
                ByteBufCodecs.BOOL.encode(buf, offer.dyeColor.isPresent());
                offer.dyeColor.ifPresent(rgb -> ByteBufCodecs.VAR_INT.encode(buf, rgb));
                ByteBufCodecs.BOOL.encode(buf, offer.sizeableSize.isPresent());
                offer.sizeableSize.ifPresent(size -> SizeableSize.STREAM_CODEC.encode(buf, size));
                ByteBufCodecs.VAR_INT.encode(buf, offer.growthDays);
            },
            buf -> {
                String listingId = ByteBufCodecs.STRING_UTF8.decode(buf);
                Identifier itemId = Identifier.STREAM_CODEC.decode(buf);
                int count = ByteBufCodecs.VAR_INT.decode(buf);
                long cost = ByteBufCodecs.VAR_LONG.decode(buf);
                int remainingStock = ByteBufCodecs.VAR_INT.decode(buf);
                OfferKind kind = OfferKind.fromOrdinal(ByteBufCodecs.VAR_INT.decode(buf));
                Optional<Identifier> buildingId = ByteBufCodecs.BOOL.decode(buf)
                        ? Optional.of(Identifier.STREAM_CODEC.decode(buf))
                        : Optional.empty();
                String displayNameKey = ByteBufCodecs.STRING_UTF8.decode(buf);
                String tooltipKey = ByteBufCodecs.STRING_UTF8.decode(buf);
                int matCount = ByteBufCodecs.VAR_INT.decode(buf);
                List<MaterialCost> materials = new ArrayList<>(matCount);
                for (int i = 0; i < matCount; i++) {
                    materials.add(MaterialCost.STREAM_CODEC.decode(buf));
                }
                long refund = ByteBufCodecs.VAR_LONG.decode(buf);
                Optional<Integer> dyeColor = ByteBufCodecs.BOOL.decode(buf)
                        ? Optional.of(ByteBufCodecs.VAR_INT.decode(buf))
                        : Optional.empty();
                Optional<SizeableSize> sizeableSize = ByteBufCodecs.BOOL.decode(buf)
                        ? Optional.of(SizeableSize.STREAM_CODEC.decode(buf))
                        : Optional.empty();
                int growthDays = ByteBufCodecs.VAR_INT.decode(buf);
                return new ShopOfferSnapshot(
                        listingId, itemId, count, cost, remainingStock,
                        kind, buildingId, displayNameKey, tooltipKey, materials, refund,
                        dyeColor, sizeableSize, growthDays);
            }
    );
}
