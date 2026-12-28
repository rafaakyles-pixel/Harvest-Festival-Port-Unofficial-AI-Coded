package harvestfestival.mining;

import java.util.Map;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/** BlockEntity for the bottom half of a manual {@link MineElevatorBlock}, persisting its twin link. */
public class MineElevatorBlockEntity extends BlockEntity {
    public static final String SIGN_TO_KEY = "harvestfestival.elevator.to";
    public static final String SIGN_NONE_KEY = "harvestfestival.elevator.none";

    private @Nullable BlockPos twin;

    public MineElevatorBlockEntity(BlockPos pos, BlockState state) {
        super(MiningContent.MINE_ELEVATOR_BE.get(), pos, state);
    }

    public @Nullable BlockPos getTwin() {
        return twin;
    }

    public void setTwinDirect(@Nullable BlockPos twin) {
        this.twin = twin == null ? null : twin.immutable();
        setChanged();
        syncBlock();
    }

    public Direction getFacing() {
        BlockState state = getBlockState();
        return state.hasProperty(MineElevatorBlock.FACING) ? state.getValue(MineElevatorBlock.FACING) : Direction.NORTH;
    }

    private void syncBlock() {
        Level lvl = this.level;
        if (lvl != null && !lvl.isClientSide()) {
            BlockState state = getBlockState();
            lvl.sendBlockUpdated(this.worldPosition, state, state, Block.UPDATE_CLIENTS);
        }
    }

    /** Updates the oak wall sign at {@code basePos.above(2).relative(facing)}, loading its chunk if needed. */
    public static void updateSign(ServerLevel level, BlockPos basePos, Direction facing, @Nullable Integer targetFloor) {
        BlockPos signPos = basePos.above(2).relative(facing);
        level.getChunk(signPos.getX() >> 4, signPos.getZ() >> 4, ChunkStatus.FULL, true);
        if (level.getBlockEntity(signPos) instanceof SignBlockEntity sign) {
            Component line2 = targetFloor == null
                    ? Component.translatable(SIGN_NONE_KEY)
                    : Component.literal(String.valueOf(targetFloor));
            sign.updateText(text -> text
                    .setMessage(0, Component.empty())
                    .setMessage(1, Component.translatable(SIGN_TO_KEY))
                    .setMessage(2, line2)
                    .setMessage(3, Component.empty()), true);
        }
    }

    private static void unlinkOldTwin(ServerLevel level, BlockPos selfPos, @Nullable BlockPos oldTwin, BlockPos newTwin) {
        if (oldTwin == null || oldTwin.equals(newTwin) || oldTwin.equals(selfPos)) {
            return;
        }
        level.getChunk(oldTwin.getX() >> 4, oldTwin.getZ() >> 4, ChunkStatus.FULL, true);
        if (level.getBlockEntity(oldTwin) instanceof MineElevatorBlockEntity oldBe
                && selfPos.equals(oldBe.getTwin())) {
            oldBe.setTwinDirect(null);
            updateSign(level, oldTwin, oldBe.getFacing(), null);
        }
    }

    /** Links this elevator bidirectionally with {@code otherBasePos}, cleanly unlinking any prior partners. */
    public boolean linkBidirectionally(ServerLevel level, BlockPos otherBasePos) {
        BlockPos selfPos = this.worldPosition.immutable();
        BlockPos targetPos = otherBasePos.immutable();
        if (selfPos.equals(targetPos)) {
            return false;
        }
        level.getChunk(selfPos.getX() >> 4, selfPos.getZ() >> 4, ChunkStatus.FULL, true);
        level.getChunk(targetPos.getX() >> 4, targetPos.getZ() >> 4, ChunkStatus.FULL, true);
        if (!(level.getBlockEntity(targetPos) instanceof MineElevatorBlockEntity other)) {
            return false;
        }

        unlinkOldTwin(level, selfPos, this.twin, targetPos);
        unlinkOldTwin(level, targetPos, other.twin, selfPos);

        this.setTwinDirect(targetPos);
        other.setTwinDirect(selfPos);

        updateSign(level, selfPos, this.getFacing(), MineMath.getFloor(targetPos));
        updateSign(level, targetPos, other.getFacing(), MineMath.getFloor(selfPos));
        return true;
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (this.level instanceof ServerLevel serverLevel && this.twin != null) {
            BlockPos oldTwin = this.twin;
            this.twin = null;
            serverLevel.getChunk(oldTwin.getX() >> 4, oldTwin.getZ() >> 4, ChunkStatus.FULL, true);
            if (serverLevel.getBlockEntity(oldTwin) instanceof MineElevatorBlockEntity twinBe
                    && pos.equals(twinBe.getTwin())) {
                twinBe.setTwinDirect(null);
                updateSign(serverLevel, oldTwin, twinBe.getFacing(), null);
            }
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveCustomOnly(registries);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.storeNullable("twin", BlockPos.CODEC, this.twin);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.twin = input.read("twin", BlockPos.CODEC).orElse(null);
    }

    /** Pure in-memory link graph mirroring {@link #linkBidirectionally} / {@link #preRemoveSideEffects} for unit tests. */
    public static final class LinkNode {
        private @Nullable BlockPos twin;
        private @Nullable Integer signFloor;

        public @Nullable BlockPos twin() {
            return twin;
        }

        public @Nullable Integer signFloor() {
            return signFloor;
        }

        public void setState(@Nullable BlockPos twin, @Nullable Integer signFloor) {
            this.twin = twin;
            this.signFloor = signFloor;
        }
    }

    public static final class LinkGraph {
        private final Map<BlockPos, LinkNode> nodes;

        public LinkGraph(Map<BlockPos, LinkNode> nodes) {
            this.nodes = Objects.requireNonNull(nodes, "nodes");
        }

        public boolean link(BlockPos aPos, BlockPos bPos) {
            if (aPos.equals(bPos)) {
                return false;
            }
            LinkNode a = nodes.get(aPos);
            LinkNode b = nodes.get(bPos);
            if (a == null || b == null) {
                return false;
            }
            unlinkOld(aPos, a.twin(), bPos);
            unlinkOld(bPos, b.twin(), aPos);
            a.setState(bPos.immutable(), MineMath.getFloor(bPos));
            b.setState(aPos.immutable(), MineMath.getFloor(aPos));
            return true;
        }

        public void breakElevator(BlockPos pos) {
            LinkNode node = nodes.remove(pos);
            if (node != null && node.twin() != null) {
                LinkNode twin = nodes.get(node.twin());
                if (twin != null && pos.equals(twin.twin())) {
                    twin.setState(null, null);
                }
            }
        }

        private void unlinkOld(BlockPos selfPos, @Nullable BlockPos oldTwin, BlockPos newTwin) {
            if (oldTwin == null || oldTwin.equals(newTwin) || oldTwin.equals(selfPos)) {
                return;
            }
            LinkNode oldNode = nodes.get(oldTwin);
            if (oldNode != null && selfPos.equals(oldNode.twin())) {
                oldNode.setState(null, null);
            }
        }
    }
}
