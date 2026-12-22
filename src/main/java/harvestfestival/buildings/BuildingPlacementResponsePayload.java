package harvestfestival.buildings;

import harvestfestival.core.HfCore;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Server-to-client response confirming or rejecting a blueprint placement request. */
public record BuildingPlacementResponsePayload(
        boolean success,
        Identifier buildingId,
        List<BuildingPlacementError> errors) implements CustomPacketPayload {
    public static final Type<BuildingPlacementResponsePayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "building_placement_response"));

    public static final StreamCodec<ByteBuf, BuildingPlacementResponsePayload> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public BuildingPlacementResponsePayload decode(ByteBuf buf) {
            boolean success = ByteBufCodecs.BOOL.decode(buf);
            Identifier buildingId = Identifier.STREAM_CODEC.decode(buf);
            int errorCount = ByteBufCodecs.VAR_INT.decode(buf);
            BuildingPlacementError[] values = BuildingPlacementError.values();
            List<BuildingPlacementError> errors = new ArrayList<>(errorCount);
            for (int i = 0; i < errorCount; i++) {
                int ord = ByteBufCodecs.VAR_INT.decode(buf);
                if (ord >= 0 && ord < values.length) {
                    errors.add(values[ord]);
                }
            }
            return new BuildingPlacementResponsePayload(success, buildingId, errors);
        }

        @Override
        public void encode(ByteBuf buf, BuildingPlacementResponsePayload value) {
            ByteBufCodecs.BOOL.encode(buf, value.success());
            Identifier.STREAM_CODEC.encode(buf, value.buildingId());
            ByteBufCodecs.VAR_INT.encode(buf, value.errors().size());
            for (BuildingPlacementError error : value.errors()) {
                ByteBufCodecs.VAR_INT.encode(buf, error.ordinal());
            }
        }
    };

    public BuildingPlacementResponsePayload {
        Objects.requireNonNull(buildingId, "buildingId");
        errors = errors == null ? List.of() : List.copyOf(errors);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
