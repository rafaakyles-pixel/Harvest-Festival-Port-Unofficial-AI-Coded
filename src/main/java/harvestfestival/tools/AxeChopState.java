package harvestfestival.tools;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;

/** Persistent per-stack chop counter for Harvest Festival axes targeting a specific tree trunk block. */
public record AxeChopState(BlockPos pos, int hits) {
    public static final Codec<AxeChopState> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            BlockPos.CODEC.fieldOf("pos").forGetter(AxeChopState::pos),
            Codec.intRange(1, 100).fieldOf("hits").forGetter(AxeChopState::hits)
    ).apply(instance, AxeChopState::new));

    public AxeChopState {
        pos = pos.immutable();
        if (hits < 1 || hits > 100) {
            throw new IllegalArgumentException("hits must be in 1..100");
        }
    }

    public static AxeChopState get(ItemStack stack) {
        return stack.get(ToolContent.AXE_CHOP_STATE.get());
    }

    public static void set(ItemStack stack, AxeChopState state) {
        stack.set(ToolContent.AXE_CHOP_STATE.get(), state);
    }

    public static void clear(ItemStack stack) {
        stack.remove(ToolContent.AXE_CHOP_STATE.get());
    }

    public static int hit(ItemStack stack, BlockPos target) {
        BlockPos immutable = target.immutable();
        AxeChopState current = get(stack);
        int nextHits = current != null && current.pos().equals(immutable)
                ? Math.min(100, current.hits() + 1)
                : 1;
        set(stack, new AxeChopState(immutable, nextHits));
        return nextHits;
    }
}
