package harvestfestival.buildings;

import harvestfestival.core.HfCore;
import io.netty.buffer.ByteBuf;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.Rotation;

/** Client-to-server request to authoritatively place a building from a held blueprint item. */
public record PlaceBuildingRequestPayload(
        InteractionHand hand,
        Identifier buildingId,
        BlockPos origin,
        Rotation rotation) implements CustomPacketPayload {
    public static final Type<PlaceBuildingRequestPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "place_building_request"));

    public static final StreamCodec<ByteBuf, PlaceBuildingRequestPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public PlaceBuildingRequestPayload decode(ByteBuf buf) {
            int handOrd = ByteBufCodecs.VAR_INT.decode(buf);
            InteractionHand[] hands = InteractionHand.values();
            InteractionHand hand = (handOrd >= 0 && handOrd < hands.length) ? hands[handOrd] : InteractionHand.MAIN_HAND;
            Identifier buildingId = Identifier.STREAM_CODEC.decode(buf);
            BlockPos origin = BlockPos.STREAM_CODEC.decode(buf);
            int rotOrd = ByteBufCodecs.VAR_INT.decode(buf);
            Rotation[] rotations = Rotation.values();
            Rotation rotation = (rotOrd >= 0 && rotOrd < rotations.length) ? rotations[rotOrd] : Rotation.NONE;
            return new PlaceBuildingRequestPayload(hand, buildingId, origin, rotation);
        }

        @Override
        public void encode(ByteBuf buf, PlaceBuildingRequestPayload value) {
            ByteBufCodecs.VAR_INT.encode(buf, value.hand().ordinal());
            Identifier.STREAM_CODEC.encode(buf, value.buildingId());
            BlockPos.STREAM_CODEC.encode(buf, value.origin());
            ByteBufCodecs.VAR_INT.encode(buf, value.rotation().ordinal());
        }
    };

    public PlaceBuildingRequestPayload {
        Objects.requireNonNull(hand, "hand");
        Objects.requireNonNull(buildingId, "buildingId");
        Objects.requireNonNull(origin, "origin");
        rotation = rotation == null ? Rotation.NONE : rotation;
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
