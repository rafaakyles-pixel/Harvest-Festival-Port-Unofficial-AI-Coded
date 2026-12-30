package harvestfestival.quests;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

/** Immutable per-player attachment data for pending blacksmith (Daniel) and blessing (Thomas) tool orders. */
public record ToolServiceOrdersData(
        Optional<PendingOrder> blacksmithOrder,
        Optional<PendingOrder> blessingOrder
) {
    public static final int MAX_REQUIRED_DAYS = 30;
    public static final ToolServiceOrdersData EMPTY = new ToolServiceOrdersData(Optional.empty(), Optional.empty());

    public record PendingOrder(ItemStack resultTool, long submittedDay, int requiredDays) {
        public static final Codec<PendingOrder> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                ItemStack.CODEC.fieldOf("tool").forGetter(PendingOrder::resultTool),
                Codec.LONG.fieldOf("submitted_day").forGetter(PendingOrder::submittedDay),
                Codec.intRange(1, MAX_REQUIRED_DAYS).fieldOf("required_days").forGetter(PendingOrder::requiredDays)
        ).apply(instance, PendingOrder::new));

        public static final StreamCodec<RegistryFriendlyByteBuf, PendingOrder> STREAM_CODEC = StreamCodec.composite(
                ItemStack.STREAM_CODEC,
                PendingOrder::resultTool,
                ByteBufCodecs.VAR_LONG,
                PendingOrder::submittedDay,
                ByteBufCodecs.VAR_INT,
                PendingOrder::requiredDays,
                PendingOrder::new
        );

        public PendingOrder {
            Objects.requireNonNull(resultTool, "resultTool");
            if (resultTool.isEmpty()) {
                throw new IllegalArgumentException("Pending order resultTool cannot be empty");
            }
            resultTool = resultTool.copyWithCount(1);
            submittedDay = Math.max(0L, submittedDay);
            if (requiredDays < 1 || requiredDays > MAX_REQUIRED_DAYS) {
                throw new IllegalArgumentException("Pending order requiredDays out of range: " + requiredDays);
            }
        }

        public long elapsedDays(long currentElapsedDay) {
            return Math.max(0L, currentElapsedDay - submittedDay);
        }

        public long remainingDays(long currentElapsedDay) {
            return Math.max(0L, requiredDays - elapsedDays(currentElapsedDay));
        }

        public boolean isReady(long currentElapsedDay) {
            return elapsedDays(currentElapsedDay) >= requiredDays;
        }

        @Override
        public boolean equals(Object obj) {
            if (this == obj) {
                return true;
            }
            if (!(obj instanceof PendingOrder other)) {
                return false;
            }
            return submittedDay == other.submittedDay
                    && requiredDays == other.requiredDays
                    && ItemStack.matches(this.resultTool, other.resultTool);
        }

        @Override
        public int hashCode() {
            int result = ItemStack.hashItemAndComponents(resultTool);
            result = 31 * result + Long.hashCode(submittedDay);
            result = 31 * result + Integer.hashCode(requiredDays);
            return result;
        }
    }

    public static final MapCodec<ToolServiceOrdersData> MAP_CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            PendingOrder.CODEC.optionalFieldOf("blacksmith").forGetter(ToolServiceOrdersData::blacksmithOrder),
            PendingOrder.CODEC.optionalFieldOf("blessing").forGetter(ToolServiceOrdersData::blessingOrder)
    ).apply(instance, ToolServiceOrdersData::new));

    public static final Codec<ToolServiceOrdersData> CODEC = MAP_CODEC.codec();

    public static final StreamCodec<RegistryFriendlyByteBuf, ToolServiceOrdersData> STREAM_CODEC = StreamCodec.composite(
            PendingOrder.STREAM_CODEC.apply(ByteBufCodecs::optional),
            ToolServiceOrdersData::blacksmithOrder,
            PendingOrder.STREAM_CODEC.apply(ByteBufCodecs::optional),
            ToolServiceOrdersData::blessingOrder,
            ToolServiceOrdersData::new
    );

    public ToolServiceOrdersData {
        blacksmithOrder = blacksmithOrder == null ? Optional.empty() : blacksmithOrder;
        blessingOrder = blessingOrder == null ? Optional.empty() : blessingOrder;
    }

    public ToolServiceOrdersData withBlacksmithOrder(PendingOrder order) {
        return new ToolServiceOrdersData(Optional.of(Objects.requireNonNull(order, "order")), blessingOrder);
    }

    public ToolServiceOrdersData clearBlacksmithOrder() {
        return blacksmithOrder.isEmpty() ? this : new ToolServiceOrdersData(Optional.empty(), blessingOrder);
    }

    public ToolServiceOrdersData withBlessingOrder(PendingOrder order) {
        return new ToolServiceOrdersData(blacksmithOrder, Optional.of(Objects.requireNonNull(order, "order")));
    }

    public ToolServiceOrdersData clearBlessingOrder() {
        return blessingOrder.isEmpty() ? this : new ToolServiceOrdersData(blacksmithOrder, Optional.empty());
    }
}
