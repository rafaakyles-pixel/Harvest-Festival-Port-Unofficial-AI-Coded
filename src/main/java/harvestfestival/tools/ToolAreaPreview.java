package harvestfestival.tools;

import harvestfestival.core.HfTags;
import harvestfestival.core.SmashableContract;
import harvestfestival.core.SoilContract;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Pure target preview calculator aligned 1-to-1 with server {@link ToolArea}, {@link ToolActions}, {@link SickleArea}, {@link SmashingArea}, and {@link HammerArea}. */
public final class ToolAreaPreview {
    public static final int HOE_COLOR = 0xC8F5C452;
    public static final int WATERING_CAN_COLOR = 0xC848B9FF;
    public static final int SICKLE_COLOR = 0xC86EE06C;
    public static final int AXE_COLOR = 0xC8D98A42;
    public static final int HAMMER_COLOR = 0xC8A6B8CC;

    public interface BlockView {
        boolean hasChunkAt(BlockPos pos);
        BlockState stateAt(BlockPos pos);
        boolean isEmptyAt(BlockPos pos);
    }

    public enum Kind {
        NONE,
        HOE,
        WATERING_CAN,
        SICKLE,
        AXE,
        HAMMER
    }

    public record Result(Kind kind, List<BlockPos> targets, int argbColor) {
        public static final Result EMPTY = new Result(Kind.NONE, List.of(), 0);

        public Result {
            Objects.requireNonNull(kind, "kind");
            targets = targets == null ? List.of() : List.copyOf(targets);
        }

        public boolean isEmpty() {
            return kind == Kind.NONE || targets.isEmpty();
        }
    }

    private ToolAreaPreview() {}

    public static Result compute(
            ItemStack stack,
            BlockPos anchor,
            Direction clickedFace,
            Direction playerFacing,
            boolean sneaking,
            boolean usingItem,
            int useElapsedTicks,
            boolean creative,
            BlockView view,
            List<ToolActionRules.Rule> rules) {
        if (stack == null || stack.isEmpty() || anchor == null || clickedFace == null
                || playerFacing == null || view == null || !view.hasChunkAt(anchor)) {
            return Result.EMPTY;
        }
        if (stack.getItem() instanceof HoeItem hoe) {
            return computeHoe(stack, hoe.tier(), anchor, clickedFace, playerFacing,
                    sneaking, usingItem, useElapsedTicks, view, rules);
        }
        if (stack.getItem() instanceof WateringCanItem can) {
            return computeWateringCan(stack, can.tier(), anchor, clickedFace, playerFacing,
                    creative, view, rules);
        }
        if (stack.getItem() instanceof SickleItem sickle) {
            return computeSickle(stack, sickle.tier(), anchor, playerFacing, usingItem, useElapsedTicks, view);
        }
        if (stack.getItem() instanceof AxeItem axe) {
            return computeAxe(stack, axe.tier(), anchor, view);
        }
        if (stack.getItem() instanceof HammerItem hammer) {
            return computeHammer(stack, hammer.tier(), anchor, clickedFace, playerFacing, sneaking, view);
        }
        return Result.EMPTY;
    }

    private static Result computeHoe(
            ItemStack stack,
            ToolTier tier,
            BlockPos anchor,
            Direction clickedFace,
            Direction playerFacing,
            boolean sneaking,
            boolean usingItem,
            int useElapsedTicks,
            BlockView view,
            List<ToolActionRules.Rule> rules) {
        if (clickedFace == Direction.DOWN || !FarmToolTasks.canUse(stack, tier, ToolAction.HOE)) {
            return Result.EMPTY;
        }
        if (tier != ToolTier.BASIC && sneaking && !usingItem) {
            return Result.EMPTY;
        }
        FarmToolState state = FarmToolState.get(stack);
        int effectiveCharge = usingItem
                ? state.charge(tier, Math.max(0, useElapsedTicks)).charge()
                : state.charge();
        if (effectiveCharge <= 0 && !usingItem) {
            return Result.EMPTY;
        }
        List<BlockPos> candidates = ToolArea.positions(
                anchor, playerFacing, ToolAction.HOE, ToolTier.charged(effectiveCharge));
        List<BlockPos> targets = new ArrayList<>();
        for (BlockPos pos : candidates) {
            if (!view.hasChunkAt(pos)) {
                continue;
            }
            if (matchesSingleRule(ToolAction.HOE, pos, view, rules)) {
                targets.add(pos);
            }
        }
        return targets.isEmpty() ? Result.EMPTY : new Result(Kind.HOE, targets, HOE_COLOR);
    }

    private static Result computeWateringCan(
            ItemStack stack,
            ToolTier tier,
            BlockPos anchor,
            Direction clickedFace,
            Direction playerFacing,
            boolean creative,
            BlockView view,
            List<ToolActionRules.Rule> rules) {
        if (clickedFace == Direction.DOWN || !FarmToolTasks.canUse(stack, tier, ToolAction.WATER)) {
            return Result.EMPTY;
        }
        int water = WateringCanState.get(stack).water();
        if (water <= 0) {
            return Result.EMPTY;
        }
        List<BlockPos> candidates = ToolArea.positions(anchor, playerFacing, ToolAction.WATER, tier);
        var targets = new LinkedHashSet<BlockPos>();
        for (BlockPos candidate : candidates) {
            if (!view.hasChunkAt(candidate)) {
                continue;
            }
            BlockPos resolved = ToolActions.resolveTarget(ToolAction.WATER, candidate, view::stateAt);
            if (!view.hasChunkAt(resolved)) {
                continue;
            }
            if (matchesSingleRule(ToolAction.WATER, resolved, view, rules)) {
                targets.add(resolved);
                if (!creative && targets.size() >= water) {
                    break;
                }
            }
        }
        return targets.isEmpty() ? Result.EMPTY : new Result(Kind.WATERING_CAN, List.copyOf(targets), WATERING_CAN_COLOR);
    }

    private static Result computeSickle(
            ItemStack stack,
            ToolTier tier,
            BlockPos anchor,
            Direction playerFacing,
            boolean usingItem,
            int useElapsedTicks,
            BlockView view) {
        if (!SickleItem.canUse(stack) || !SickleArea.isTarget(view.stateAt(anchor))) {
            return Result.EMPTY;
        }
        SickleState state = SickleState.get(stack);
        int effectiveCharge = usingItem
                ? state.charge(tier, Math.max(0, useElapsedTicks)).charge()
                : state.charge();
        if (effectiveCharge <= 0 && !usingItem) {
            return Result.EMPTY;
        }
        List<BlockPos> candidates = SickleArea.positions(
                anchor, playerFacing, ToolTier.charged(effectiveCharge));
        List<BlockPos> targets = new ArrayList<>();
        for (BlockPos pos : candidates) {
            if (view.hasChunkAt(pos) && SickleArea.isTarget(view.stateAt(pos))) {
                targets.add(pos);
            }
        }
        return targets.isEmpty() ? Result.EMPTY : new Result(Kind.SICKLE, targets, SICKLE_COLOR);
    }

    private static Result computeAxe(ItemStack stack, ToolTier tier, BlockPos anchor, BlockView view) {
        if (tier == ToolTier.BASIC || !SmashingToolItem.canUse(stack, tier)) {
            return Result.EMPTY;
        }
        if (!SmashableContract.canSmash(view.stateAt(anchor), stack)) {
            return Result.EMPTY;
        }
        List<BlockPos> targets = new ArrayList<>();
        for (BlockPos pos : SmashingArea.positions(anchor, tier)) {
            if (view.hasChunkAt(pos) && SmashableContract.canSmash(view.stateAt(pos), stack)) {
                targets.add(pos);
            }
        }
        return targets.isEmpty() ? Result.EMPTY : new Result(Kind.AXE, targets, AXE_COLOR);
    }

    private static Result computeHammer(
            ItemStack stack,
            ToolTier tier,
            BlockPos anchor,
            Direction clickedFace,
            Direction playerFacing,
            boolean sneaking,
            BlockView view) {
        if (tier == ToolTier.BASIC || !SmashingToolItem.canUse(stack, tier)) {
            return Result.EMPTY;
        }
        BlockState anchorState = view.stateAt(anchor);
        if (SmashableContract.canSmash(anchorState, stack) || SoilContract.managed(anchorState)) {
            List<BlockPos> targets = new ArrayList<>();
            for (BlockPos pos : SmashingArea.positions(anchor, tier)) {
                if (!view.hasChunkAt(pos)) {
                    continue;
                }
                BlockState state = view.stateAt(pos);
                if (SmashableContract.canSmash(state, stack)) {
                    targets.add(pos);
                } else if (SoilContract.managed(state)
                        && (!view.hasChunkAt(pos.above()) || !view.stateAt(pos.above()).is(BlockTags.MAINTAINS_FARMLAND))) {
                    targets.add(pos);
                }
            }
            return targets.isEmpty() ? Result.EMPTY : new Result(Kind.HAMMER, targets, HAMMER_COLOR);
        }
        if (!sneaking && anchorState.is(HfTags.HAMMER_MINEABLE_STONE)) {
            List<BlockPos> targets = new ArrayList<>();
            for (BlockPos pos : HammerArea.positions(anchor, clickedFace, playerFacing, tier)) {
                if (view.hasChunkAt(pos) && view.stateAt(pos).is(HfTags.HAMMER_MINEABLE_STONE)) {
                    targets.add(pos);
                }
            }
            return targets.isEmpty() ? Result.EMPTY : new Result(Kind.HAMMER, targets, HAMMER_COLOR);
        }
        return Result.EMPTY;
    }

    private static boolean matchesSingleRule(
            ToolAction action,
            BlockPos pos,
            BlockView view,
            List<ToolActionRules.Rule> rules) {
        if (rules == null || rules.isEmpty()) {
            return false;
        }
        BlockState state = view.stateAt(pos);
        ToolActions.Target target = new ToolActions.Target() {
            @Override
            public BlockState state() {
                return state;
            }

            @Override
            public boolean matches(TagKey<Block> tag) {
                return state.is(tag);
            }

            @Override
            public boolean airAbove() {
                return view.isEmptyAt(pos.above());
            }

            @Override
            public boolean canEdit() {
                return true;
            }

            @Override
            public boolean set(BlockState next) {
                return false;
            }
        };
        ToolActionRules.Rule match = null;
        for (ToolActionRules.Rule rule : rules) {
            if (!rule.matches(action, target)) {
                continue;
            }
            if (match != null) {
                return false;
            }
            match = rule;
        }
        if (match == null) {
            return false;
        }
        if (match.requiresAir() && !target.airAbove()) {
            return false;
        }
        return !match.result().equals(state);
    }
}
