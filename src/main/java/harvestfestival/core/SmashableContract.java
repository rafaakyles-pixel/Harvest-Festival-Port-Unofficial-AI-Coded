package harvestfestival.core;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/** Decoupled contract for blocks smashable by Harvest Festival axes or hammers. */
public final class SmashableContract {
    public enum ToolType {
        AXE,
        HAMMER
    }

    public record ToolMatch(ToolType type, int tierLevel, boolean usable) {
        public ToolMatch {
            Objects.requireNonNull(type, "type");
        }
    }

    public interface Smashable {
        ToolType smashToolType();

        /** Minimum tool tier ordinal required (0=BASIC..4=MYSTRIL). */
        int requiredSmashTier(BlockState state);

        List<ItemStack> smashDrops(BlockState state, int toolTierLevel, RandomSource random);

        default List<ItemStack> smashDrops(
                ServerLevel level,
                ServerPlayer player,
                BlockPos pos,
                BlockState state,
                int toolTierLevel,
                RandomSource random) {
            return smashDrops(state, toolTierLevel, random);
        }

        default boolean canSmashWith(BlockState state, ToolType type, int toolTierLevel) {
            return smashToolType() == type && toolTierLevel >= requiredSmashTier(state);
        }

        default List<ItemStack> onSmashedDrops(
                ServerLevel level,
                ServerPlayer player,
                BlockPos pos,
                BlockState state,
                List<ItemStack> drops) {
            return drops;
        }
    }

    @FunctionalInterface
    public interface ToolResolver {
        ToolMatch resolve(ItemInstance tool);
    }

    private static final ToolResolver DEFAULT_RESOLVER = tool -> null;
    private static final AtomicReference<ToolResolver> RESOLVER = new AtomicReference<>(DEFAULT_RESOLVER);

    private SmashableContract() {}

    public static void registerToolResolver(ToolResolver resolver) {
        RESOLVER.set(Objects.requireNonNull(resolver, "resolver"));
    }

    public static void resetToolResolver() {
        RESOLVER.set(DEFAULT_RESOLVER);
    }

    public static void reset() {
        resetToolResolver();
    }

    public static ToolMatch resolveTool(ItemInstance tool) {
        if (tool == null) {
            return null;
        }
        return RESOLVER.get().resolve(tool);
    }

    public static Smashable asSmashable(BlockState state) {
        return state != null && state.getBlock() instanceof Smashable smashable ? smashable : null;
    }

    public static boolean canSmash(BlockState state, ItemInstance tool) {
        Smashable smashable = asSmashable(state);
        if (smashable == null || tool == null) {
            return false;
        }
        ToolMatch match = resolveTool(tool);
        return match != null && match.usable() && smashable.canSmashWith(state, match.type(), match.tierLevel());
    }
}
