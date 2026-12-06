package harvestfestival.crops;

import java.util.ArrayList;
import java.util.function.IntUnaryOperator;
import java.util.function.BooleanSupplier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

public final class CropDeath {
    public enum Result { WITHERED, WOOD, ROCK, WEED }
    private CropDeath() {}

    public static Result roll(IntUnaryOperator random) {
        return CropDeathRules.INSTANCE.weights().roll(random);
    }

    public static boolean eligible(CropState before, CropState next, CropDefinition definition) {
        return definition != null && !before.dead() && next.dead()
                && before.crop().equals(definition.id()) && before.crop().equals(next.crop());
    }

    static boolean replace(ServerLevel level, CropBlockEntity entity, CropDefinition definition, CropState next) {
        var before = entity.crop();
        if (!eligible(before, next, definition) || entity.isRemoved()) return false;
        var replacement = select(roll(level.getRandom()::nextInt), level.getRandom()::nextInt);
        if (replacement == null) return false;
        var pos = entity.getBlockPos();
        return commit(entity, definition, next, () -> level.getBlockEntity(pos) == entity
                && level.setBlock(pos, replacement, Block.UPDATE_ALL)
                && level.getBlockState(pos).equals(replacement));
    }

    static boolean commit(CropBlockEntity entity, CropDefinition definition, CropState next, BooleanSupplier replace) {
        var before = entity.crop();
        return eligible(before, next, definition) && entity.commitHarvest(before, null, replace);
    }

    static BlockState select(Result result, IntUnaryOperator random) {
        TagKey<Block> tag = switch (result) {
            case WITHERED -> null;
            case WOOD -> FieldResources.WOOD;
            case ROCK -> FieldResources.ROCK;
            case WEED -> FieldResources.WEEDS;
        };
        if (tag == null) return null;
        var candidates = new ArrayList<Block>();
        BuiltInRegistries.BLOCK.getTagOrEmpty(tag).forEach(holder -> candidates.add(holder.value()));
        return candidates.isEmpty() ? null : candidates.get(candidates.size() == 1 ? 0
                : random.applyAsInt(candidates.size())).defaultBlockState();
    }
}
