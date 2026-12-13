package harvestfestival.knowledge;

import harvestfestival.HarvestFestival;
import harvestfestival.calendar.BirthdayDate;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Client-to-server payload requesting a one-time birthday assignment for the sending player. */
public record ChooseBirthdayPayload(int seasonOrdinal, int day) implements CustomPacketPayload {
    public static final Type<ChooseBirthdayPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(HarvestFestival.MOD_ID, "choose_birthday"));

    public static final StreamCodec<ByteBuf, ChooseBirthdayPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT,
            ChooseBirthdayPayload::seasonOrdinal,
            ByteBufCodecs.VAR_INT,
            ChooseBirthdayPayload::day,
            ChooseBirthdayPayload::new);

    public ChooseBirthdayPayload(BirthdayDate date) {
        this(date.season().ordinal(), date.day());
    }

    @Override
    public Type<ChooseBirthdayPayload> type() {
        return TYPE;
    }
}
