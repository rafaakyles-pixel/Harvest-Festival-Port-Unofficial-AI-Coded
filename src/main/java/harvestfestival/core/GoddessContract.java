package harvestfestival.core;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/** Decoupled bridge contract connecting gathering (flowers, water, ritual) with the Goddess NPC without cyclic imports. */
public final class GoddessContract {
    public record WaterOfferingResult(boolean accepted, boolean discardEntity) {
        public static final WaterOfferingResult IGNORED = new WaterOfferingResult(false, false);
        public static final WaterOfferingResult SUMMONED_AND_DISCARD = new WaterOfferingResult(true, true);
        public static final WaterOfferingResult SUMMONED_GIFTED_AND_DISCARD = new WaterOfferingResult(true, true);
    }

    public interface NpcBridge {
        WaterOfferingResult onItemInGoddessWater(
                ServerLevel level,
                double x,
                double y,
                double z,
                @Nullable ServerPlayer thrower,
                ItemStack stack);

        /** Returns true when an existing Goddess instance was reused; false when a new one was spawned. */
        boolean summonGoddess(
                ServerLevel level,
                double x,
                double y,
                double z,
                boolean fromFlower,
                boolean moveExisting);
    }

    public interface GatheringBridge {
        ItemStack createGoddessFlowerStack();

        void playGoddessSpawnSound(ServerLevel level, double x, double y, double z);
    }

    private static final NpcBridge DEFAULT_NPC_BRIDGE = new NpcBridge() {
        @Override
        public WaterOfferingResult onItemInGoddessWater(
                ServerLevel level,
                double x,
                double y,
                double z,
                @Nullable ServerPlayer thrower,
                ItemStack stack) {
            return WaterOfferingResult.IGNORED;
        }

        @Override
        public boolean summonGoddess(
                ServerLevel level,
                double x,
                double y,
                double z,
                boolean fromFlower,
                boolean moveExisting) {
            return false;
        }
    };

    private static final GatheringBridge DEFAULT_GATHERING_BRIDGE = new GatheringBridge() {
        @Override
        public ItemStack createGoddessFlowerStack() {
            return ItemStack.EMPTY;
        }

        @Override
        public void playGoddessSpawnSound(ServerLevel level, double x, double y, double z) {}
    };

    private static final AtomicReference<NpcBridge> NPC_BRIDGE = new AtomicReference<>(DEFAULT_NPC_BRIDGE);
    private static final AtomicReference<GatheringBridge> GATHERING_BRIDGE = new AtomicReference<>(DEFAULT_GATHERING_BRIDGE);

    private GoddessContract() {}

    public static void registerNpcBridge(NpcBridge bridge) {
        NPC_BRIDGE.set(Objects.requireNonNull(bridge, "bridge"));
    }

    public static void registerGatheringBridge(GatheringBridge bridge) {
        GATHERING_BRIDGE.set(Objects.requireNonNull(bridge, "bridge"));
    }

    public static void reset() {
        NPC_BRIDGE.set(DEFAULT_NPC_BRIDGE);
        GATHERING_BRIDGE.set(DEFAULT_GATHERING_BRIDGE);
    }

    public static WaterOfferingResult onItemInGoddessWater(
            ServerLevel level,
            double x,
            double y,
            double z,
            @Nullable ServerPlayer thrower,
            ItemStack stack) {
        return NPC_BRIDGE.get().onItemInGoddessWater(level, x, y, z, thrower, stack);
    }

    public static boolean summonGoddess(
            ServerLevel level,
            double x,
            double y,
            double z,
            boolean fromFlower,
            boolean moveExisting) {
        return NPC_BRIDGE.get().summonGoddess(level, x, y, z, fromFlower, moveExisting);
    }

    public static ItemStack createGoddessFlowerStack() {
        return GATHERING_BRIDGE.get().createGoddessFlowerStack();
    }

    public static void playGoddessSpawnSound(ServerLevel level, double x, double y, double z) {
        GATHERING_BRIDGE.get().playGoddessSpawnSound(level, x, y, z);
    }
}
