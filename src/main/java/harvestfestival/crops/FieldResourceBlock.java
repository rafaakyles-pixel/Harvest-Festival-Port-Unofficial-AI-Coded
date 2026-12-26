package harvestfestival.crops;

import harvestfestival.core.SmashableContract;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class FieldResourceBlock extends Block implements SmashableContract.Smashable {
    private final VoxelShape shape;
    private final SmashableContract.ToolType toolType;
    private final int requiredTier;
    private final Supplier<? extends Item> smashDrop;
    private final int smashDropCount;

    public FieldResourceBlock(
            Properties properties,
            VoxelShape shape,
            SmashableContract.ToolType toolType,
            int requiredTier,
            Supplier<? extends Item> smashDrop,
            int smashDropCount) {
        super(properties);
        this.shape = shape;
        this.toolType = toolType;
        this.requiredTier = requiredTier;
        this.smashDrop = smashDrop;
        this.smashDropCount = smashDropCount;
    }

    @Override
    public SmashableContract.ToolType smashToolType() {
        return toolType;
    }

    @Override
    public int requiredSmashTier(BlockState state) {
        return requiredTier;
    }

    @Override
    public List<ItemStack> smashDrops(BlockState state, int toolTierLevel, RandomSource random) {
        return List.of(new ItemStack(smashDrop.get(), smashDropCount));
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        ItemInstance tool = params.getOptionalParameter(LootContextParams.TOOL);
        if (tool != null && SmashableContract.canSmash(state, tool)) {
            SmashableContract.ToolMatch match = SmashableContract.resolveTool(tool);
            return smashDrops(state, match.tierLevel(), params.getLevel().getRandom());
        }
        return super.getDrops(state, params);
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shape;
    }
    @Override protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return context instanceof EntityCollisionContext entity && entity.getEntity() instanceof Animal
                ? Block.box(0, 0, 0, 16, 24, 16) : shape;
    }
}
