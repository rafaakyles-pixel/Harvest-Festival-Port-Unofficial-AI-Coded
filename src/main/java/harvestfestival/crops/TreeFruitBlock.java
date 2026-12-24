package harvestfestival.crops;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public final class TreeFruitBlock extends Block {
    private final String species;
    public TreeFruitBlock(String species, Properties properties) { super(properties); this.species = species; }
    public String species() { return species; }
    @Override public ItemStack getCloneItemStack(net.minecraft.world.level.LevelReader level, BlockPos pos,
            BlockState state, boolean includeData, Player player) {
        return new ItemStack(OrchardContent.TREES.get(species).product().get());
    }
    @Override protected net.minecraft.world.phys.shapes.VoxelShape getShape(BlockState state,
            net.minecraft.world.level.BlockGetter level, BlockPos pos, net.minecraft.world.phys.shapes.CollisionContext context) {
        // Cross model: 0.8..15.2, rotated 45 degrees with rescale; bounds of opaque pixels in current block textures.
        return switch (species) {
            case "banana" -> Block.box(0.8, 1.0, 0.8, 15.2, 16.0, 15.2);
            case "grape" -> Block.box(1.7, 0.0, 1.7, 14.3, 15.0, 14.3);
            case "orange" -> Block.box(1.7, 0.0, 1.7, 13.4, 16.0, 13.4);
            case "peach" -> Block.box(1.7, 1.0, 1.7, 14.3, 15.0, 14.3);
            default -> Block.box(2.6, 1.0, 2.6, 13.4, 15.0, 13.4);
        };
    }
    static boolean collect(BlockState state, Level level, BlockPos pos) {
        if (level.isClientSide() || level.captureBlockSnapshots || level.restoringBlockSnapshots) return false;
        return collect(state, () -> level.getBlockState(pos), () -> level.removeBlock(pos, false),
                stack -> popResource(level, pos, stack));
    }
    static boolean collect(BlockState state, java.util.function.Supplier<BlockState> current,
            java.util.function.BooleanSupplier remove, java.util.function.Consumer<ItemStack> drop) {
        if (!current.get().equals(state) || !(state.getBlock() instanceof TreeFruitBlock fruit) || !remove.getAsBoolean()) return false;
        drop.accept(new ItemStack(OrchardContent.TREES.get(fruit.species).product().get()));
        return true;
    }
    @Override protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) { return harvest(state, level, pos, player, stack, hit); }
    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) { return harvest(state, level, pos, player, ItemStack.EMPTY, hit); }
    private InteractionResult harvest(BlockState state, Level level, BlockPos pos, Player player, ItemStack held, BlockHitResult hit) {
        if (!level.mayInteract(player, pos) || !player.mayUseItemAt(pos, hit.getDirection(), held)) return InteractionResult.PASS;
        collect(state, level, pos);
        return InteractionResult.SUCCESS;
    }
}
