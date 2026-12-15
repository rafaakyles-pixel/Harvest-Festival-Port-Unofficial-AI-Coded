package harvestfestival.core;

import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Decoupled sickle area-cut and paired-block coordination contract. */
public final class SickleContract {
    @FunctionalInterface
    public interface CreativeBreakHandler {
        boolean creativeBreak(ServerLevel level, BlockPos pos, Player owner, ItemStack tool, BooleanSupplier remove);
    }

    public interface PairedBlockHandler {
        BlockPos partner(ServerLevel level, BlockPos pos);

        boolean permitted(ServerLevel level, BlockPos pos, Player player, ItemStack tool);
    }

    private static final CreativeBreakHandler DEFAULT_CREATIVE_BREAK =
            (level, pos, owner, tool, remove) -> remove.getAsBoolean();

    private static final AtomicReference<CreativeBreakHandler> CREATIVE_BREAK =
            new AtomicReference<>(DEFAULT_CREATIVE_BREAK);
    private static final CopyOnWriteArrayList<PairedBlockHandler> PAIRED_HANDLERS =
            new CopyOnWriteArrayList<>();

    private SickleContract() {}

    public static void setCreativeBreakHandler(CreativeBreakHandler handler) {
        CREATIVE_BREAK.set(Objects.requireNonNull(handler, "handler"));
    }

    public static void resetCreativeBreakHandler() {
        CREATIVE_BREAK.set(DEFAULT_CREATIVE_BREAK);
    }

    public static boolean creativeBreak(
            ServerLevel level, BlockPos pos, Player owner, ItemStack tool, BooleanSupplier remove) {
        return CREATIVE_BREAK.get().creativeBreak(level, pos, owner, tool, remove);
    }

    public static void registerPairedBlockHandler(PairedBlockHandler handler) {
        PAIRED_HANDLERS.addIfAbsent(Objects.requireNonNull(handler, "handler"));
    }

    public static void clearPairedBlockHandlers() {
        PAIRED_HANDLERS.clear();
    }

    public static BlockPos partner(ServerLevel level, BlockPos pos) {
        for (PairedBlockHandler handler : PAIRED_HANDLERS) {
            BlockPos partner = handler.partner(level, pos);
            if (partner != null && !partner.equals(pos)) {
                return partner;
            }
        }
        return pos;
    }

    public static boolean permitted(ServerLevel level, BlockPos pos, Player player, ItemStack tool) {
        for (PairedBlockHandler handler : PAIRED_HANDLERS) {
            if (!handler.permitted(level, pos, player, tool)) {
                return false;
            }
        }
        return true;
    }

    public static void reset() {
        resetCreativeBreakHandler();
        clearPairedBlockHandlers();
    }
}
