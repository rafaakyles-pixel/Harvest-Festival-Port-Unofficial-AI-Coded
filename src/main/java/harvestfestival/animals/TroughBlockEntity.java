package harvestfestival.animals;

import harvestfestival.core.HfTags;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;

/** Connected livestock trough BlockEntity (up to 3 blocks, straight or L-shaped, 40 capacity each, +5 per grass/wheat). */
public class TroughBlockEntity extends BlockEntity {
    public static final int MAX_WIDTH = 3;
    public static final int CAPACITY_PER_BLOCK = 40;
    public static final int FILL_PER_ITEM = 5;

    private int offsetX;
    private int offsetZ;
    private int connectedSize = 1;
    private int fillAmount;
    private long lastProcessedCycle;
    private boolean removing;

    public TroughBlockEntity(BlockPos pos, BlockState state) {
        super(AnimalContent.TROUGH_ENTITY.get(), pos, state);
    }

    public int offsetX() {
        return this.offsetX;
    }

    public int offsetZ() {
        return this.offsetZ;
    }

    public int connectedSize() {
        return this.connectedSize;
    }

    public int fillAmount() {
        return this.fillAmount;
    }

    public int maxFill() {
        return Math.max(1, this.connectedSize) * CAPACITY_PER_BLOCK;
    }

    public static int computeFillLevel(int fill, int maxFill) {
        if (fill <= 0 || maxFill <= 0) {
            return 0;
        }
        double ratio = (double) fill / maxFill;
        if (ratio <= 1.0D / 3.0D) {
            return 1;
        }
        if (ratio <= 2.0D / 3.0D) {
            return 2;
        }
        return 3;
    }

    /** Partitions positions into horizontal 4-neighbor connected components via BFS. */
    static List<List<BlockPos>> splitConnectedComponents(List<BlockPos> positions) {
        List<List<BlockPos>> components = new ArrayList<>();
        Set<BlockPos> remaining = new HashSet<>(positions);
        for (BlockPos start : positions) {
            if (!remaining.remove(start)) {
                continue;
            }
            List<BlockPos> comp = new ArrayList<>();
            ArrayDeque<BlockPos> queue = new ArrayDeque<>();
            queue.add(start);
            while (!queue.isEmpty()) {
                BlockPos current = queue.poll();
                comp.add(current);
                for (Direction dir : new Direction[]{Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST}) {
                    BlockPos neighbor = current.relative(dir);
                    if (remaining.remove(neighbor)) {
                        queue.add(neighbor);
                    }
                }
            }
            components.add(comp);
        }
        return components;
    }

    /**
     * Picks which distinct adjacent trough groups merge with a newly placed single trough
     * without exceeding {@code maxWidth} (bridges two size-1 troughs into a 3-block line or L).
     */
    static List<Integer> selectGroupsToMerge(List<Integer> adjacentGroupSizes, int maxWidth) {
        if (adjacentGroupSizes == null || adjacentGroupSizes.isEmpty() || maxWidth <= 1) {
            return List.of();
        }
        List<Integer> sizeOne = new ArrayList<>();
        int sizeTwo = -1;
        for (int i = 0; i < adjacentGroupSizes.size(); i++) {
            int size = adjacentGroupSizes.get(i);
            if (size == 1) {
                sizeOne.add(i);
            } else if (size == 2 && sizeTwo == -1 && 1 + size <= maxWidth) {
                sizeTwo = i;
            }
        }
        if (sizeOne.size() >= 2 && 1 + 1 + 1 <= maxWidth) {
            return List.of(sizeOne.get(0), sizeOne.get(1));
        }
        if (sizeTwo != -1) {
            return List.of(sizeTwo);
        }
        if (!sizeOne.isEmpty() && 1 + 1 <= maxWidth) {
            return List.of(sizeOne.get(0));
        }
        return List.of();
    }

    static int[] splitFillOnMiddleBreak(int preservedFill) {
        int clamped = Math.max(0, preservedFill);
        int first = Math.min(CAPACITY_PER_BLOCK, (clamped + 1) / 2);
        int second = Math.min(CAPACITY_PER_BLOCK, clamped / 2);
        return new int[]{first, second};
    }

    public TroughBlockEntity master() {
        Level lvl = this.level;
        if (lvl == null || (this.offsetX == 0 && this.offsetZ == 0)) {
            return this;
        }
        BlockPos masterPos = this.worldPosition.offset(this.offsetX, 0, this.offsetZ);
        if (lvl.getBlockEntity(masterPos) instanceof TroughBlockEntity other && !other.removing) {
            return other;
        }
        return this;
    }

    public void setMasterFillAmount(int value) {
        int clamped = Math.max(0, Math.min(maxFill(), value));
        if (this.fillAmount != clamped) {
            this.fillAmount = clamped;
            setChanged();
            refreshGroupStates();
        }
    }

    public boolean canFill(ItemStack held) {
        if (held == null || held.isEmpty() || !held.is(HfTags.ANIMAL_FOOD_GRASS)) {
            return false;
        }
        TroughBlockEntity master = master();
        return master.fillAmount + FILL_PER_ITEM <= master.maxFill();
    }

    public boolean tryFill(ItemStack held) {
        if (!canFill(held)) {
            return false;
        }
        TroughBlockEntity master = master();
        master.setMasterFillAmount(master.fillAmount + FILL_PER_ITEM);
        return true;
    }

    public boolean feedAnimal(Animal animal) {
        return feedAnimal(animal, true);
    }

    public boolean feedAnimal(Animal animal, boolean withSound) {
        if (animal == null || !AnimalContent.isManaged(animal)) {
            return false;
        }
        TroughBlockEntity master = master();
        if (master.fillAmount <= 0) {
            return false;
        }
        AnimalStats stats = AnimalContent.getStats(animal);
        if (!stats.species().isLivestock() || stats.hasEaten()) {
            return false;
        }
        AnimalStats.ActionOutcome outcome = stats.feed();
        if (!outcome.changed()) {
            return false;
        }
        master.setMasterFillAmount(master.fillAmount - 1);
        AnimalContent.setStats(animal, outcome.stats());
        AnimalNetwork.syncToTracking(animal, outcome.stats());
        if (outcome.happinessDelta() != 0) {
            AnimalNetwork.broadcastHappiness(animal, outcome.happinessDelta());
        }
        if (withSound && animal.level() instanceof ServerLevel sl) {
            sl.playSound(
                    null,
                    animal.blockPosition(),
                    SoundEvents.GENERIC_EAT.value(),
                    SoundSource.NEUTRAL,
                    0.6F,
                    0.9F + animal.getRandom().nextFloat() * 0.2F);
        }
        return true;
    }

    public void newDay(ServerLevel level, long cycle) {
        if (cycle <= 0L || cycle <= this.lastProcessedCycle) {
            return;
        }
        this.lastProcessedCycle = cycle;
        setChanged();
        if (master() == this) {
            feedNearby(level);
        }
    }

    public void feedNearby(ServerLevel level) {
        TroughBlockEntity master = master();
        if (master.fillAmount <= 0) {
            return;
        }
        AABB box = new AABB(master.worldPosition).inflate(32.0D, 5.0D, 32.0D);
        for (Animal animal : level.getEntitiesOfClass(Animal.class, box, Animal::isAlive)) {
            if (master.fillAmount <= 0) {
                break;
            }
            master.feedAnimal(animal, false);
        }
    }

    public void onPlaced() {
        Level lvl = this.level;
        if (lvl == null || lvl.isClientSide()) {
            return;
        }
        this.offsetX = 0;
        this.offsetZ = 0;
        this.connectedSize = 1;
        this.fillAmount = 0;

        // Collect distinct adjacent groups keyed by master position.
        Map<BlockPos, TroughBlockEntity> adjacentMasters = new LinkedHashMap<>();
        for (Direction dir : new Direction[]{Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST}) {
            BlockPos neighborPos = this.worldPosition.relative(dir);
            if (!(lvl.getBlockEntity(neighborPos) instanceof TroughBlockEntity neighbor) || neighbor.removing) {
                continue;
            }
            BlockPos masterPos = neighborPos.offset(neighbor.offsetX, 0, neighbor.offsetZ);
            if (lvl.getBlockEntity(masterPos) instanceof TroughBlockEntity m && !m.removing && m != this) {
                adjacentMasters.putIfAbsent(masterPos, m);
            }
        }

        List<TroughBlockEntity> masterList = new ArrayList<>(adjacentMasters.values());
        List<Integer> groupSizes = new ArrayList<>(masterList.size());
        for (TroughBlockEntity m : masterList) {
            groupSizes.add(m.connectedSize);
        }

        List<Integer> selected = selectGroupsToMerge(groupSizes, MAX_WIDTH);
        if (selected.isEmpty()) {
            setChanged();
            refreshGroupStates();
            return;
        }

        List<TroughBlockEntity> merged = new ArrayList<>();
        int totalFill = 0;
        TroughBlockEntity newMaster = null;
        for (int idx : selected) {
            TroughBlockEntity oldMaster = masterList.get(idx);
            if (newMaster == null) {
                newMaster = oldMaster;
            }
            totalFill += oldMaster.fillAmount;
            merged.addAll(collectGroupMembersByMasterPos(lvl, oldMaster.worldPosition, null));
        }
        merged.add(this);

        BlockPos newMasterPos = newMaster.worldPosition;
        int clampedFill = Math.max(0, Math.min(merged.size() * CAPACITY_PER_BLOCK, totalFill));
        for (TroughBlockEntity member : merged) {
            if (member == newMaster) {
                member.offsetX = 0;
                member.offsetZ = 0;
                member.connectedSize = merged.size();
                member.fillAmount = clampedFill;
            } else {
                member.offsetX = newMasterPos.getX() - member.worldPosition.getX();
                member.offsetZ = newMasterPos.getZ() - member.worldPosition.getZ();
                member.connectedSize = 1;
                member.fillAmount = 0;
            }
            member.setChanged();
        }
        newMaster.refreshGroupStates();
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        Level lvl = this.level;
        if (lvl == null || lvl.isClientSide() || this.removing) {
            return;
        }
        // Capture old master and fill BEFORE marking this block as removing.
        BlockPos oldMasterPos = this.worldPosition.offset(this.offsetX, 0, this.offsetZ);
        int preservedFill = (lvl.getBlockEntity(oldMasterPos) instanceof TroughBlockEntity om)
                ? om.fillAmount
                : this.fillAmount;
        this.removing = true;

        List<TroughBlockEntity> remaining = collectGroupMembersByMasterPos(lvl, oldMasterPos, this.worldPosition);
        if (remaining.isEmpty()) {
            return;
        }

        Map<BlockPos, TroughBlockEntity> byPos = new HashMap<>(remaining.size());
        List<BlockPos> remainingPositions = new ArrayList<>(remaining.size());
        for (TroughBlockEntity t : remaining) {
            byPos.put(t.worldPosition, t);
            remainingPositions.add(t.worldPosition);
        }

        List<List<BlockPos>> components = splitConnectedComponents(remainingPositions);
        if (components.size() == 1) {
            assignComponentGroup(byPos, components.get(0), preservedFill);
        } else {
            int[] split = splitFillOnMiddleBreak(preservedFill);
            for (int i = 0; i < components.size(); i++) {
                int fill = i < split.length ? split[i] : 0;
                assignComponentGroup(byPos, components.get(i), fill);
            }
        }
    }

    private static void assignComponentGroup(
            Map<BlockPos, TroughBlockEntity> byPos, List<BlockPos> component, int preservedFill) {
        if (component.isEmpty()) {
            return;
        }
        BlockPos newMasterPos = component.get(0);
        TroughBlockEntity newMaster = byPos.get(newMasterPos);
        if (newMaster == null) {
            return;
        }
        int clampedFill = Math.max(0, Math.min(component.size() * CAPACITY_PER_BLOCK, preservedFill));
        for (BlockPos memberPos : component) {
            TroughBlockEntity member = byPos.get(memberPos);
            if (member == null) {
                continue;
            }
            if (member == newMaster) {
                member.offsetX = 0;
                member.offsetZ = 0;
                member.connectedSize = component.size();
                member.fillAmount = clampedFill;
            } else {
                member.offsetX = newMasterPos.getX() - memberPos.getX();
                member.offsetZ = newMasterPos.getZ() - memberPos.getZ();
                member.connectedSize = 1;
                member.fillAmount = 0;
            }
            member.setChanged();
        }
        newMaster.refreshGroupStates();
    }

    /** Matches group members purely by stored master coordinate so removal of the master never breaks discovery. */
    private static List<TroughBlockEntity> collectGroupMembersByMasterPos(
            Level lvl, BlockPos masterPos, @Nullable BlockPos excludePos) {
        List<TroughBlockEntity> list = new ArrayList<>();
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                BlockPos p = masterPos.offset(x, 0, z);
                if (p.equals(excludePos)) {
                    continue;
                }
                if (lvl.getBlockEntity(p) instanceof TroughBlockEntity t
                        && !t.removing
                        && p.offset(t.offsetX, 0, t.offsetZ).equals(masterPos)) {
                    list.add(t);
                }
            }
        }
        return list;
    }

    public void refreshGroupStates() {
        Level lvl = this.level;
        if (lvl == null || lvl.isClientSide()) {
            return;
        }
        TroughBlockEntity master = master();
        BlockPos masterPos = master.worldPosition;
        List<TroughBlockEntity> members = collectGroupMembersByMasterPos(lvl, masterPos, null);
        Set<BlockPos> memberPositions = new HashSet<>(members.size());
        for (TroughBlockEntity member : members) {
            memberPositions.add(member.worldPosition);
        }
        int fillLevel = computeFillLevel(master.fillAmount, master.maxFill());
        for (TroughBlockEntity member : members) {
            BlockPos p = member.worldPosition;
            BlockState state = lvl.getBlockState(p);
            if (!(state.getBlock() instanceof TroughBlock)) {
                continue;
            }
            BlockState updated = state
                    .setValue(TroughBlock.NORTH, memberPositions.contains(p.north()))
                    .setValue(TroughBlock.EAST, memberPositions.contains(p.east()))
                    .setValue(TroughBlock.SOUTH, memberPositions.contains(p.south()))
                    .setValue(TroughBlock.WEST, memberPositions.contains(p.west()))
                    .setValue(TroughBlock.FILL_LEVEL, fillLevel);
            if (!updated.equals(state)) {
                lvl.setBlock(p, updated, Block.UPDATE_ALL);
            }
            lvl.sendBlockUpdated(p, updated, updated, Block.UPDATE_CLIENTS);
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
        output.putInt("offset_x", this.offsetX);
        output.putInt("offset_z", this.offsetZ);
        output.putInt("connected_size", this.connectedSize);
        output.putInt("fill_amount", this.fillAmount);
        output.putLong("last_processed_cycle", this.lastProcessedCycle);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.offsetX = input.getIntOr("offset_x", 0);
        this.offsetZ = input.getIntOr("offset_z", 0);
        this.connectedSize = Math.max(1, Math.min(MAX_WIDTH, input.getIntOr("connected_size", 1)));
        this.fillAmount = Math.max(0, Math.min(MAX_WIDTH * CAPACITY_PER_BLOCK, input.getIntOr("fill_amount", 0)));
        this.lastProcessedCycle = Math.max(0L, input.getLongOr("last_processed_cycle", 0L));
    }
}
