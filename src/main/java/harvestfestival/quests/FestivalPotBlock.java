package harvestfestival.quests;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/** Communal soup pot placed on the Harvest Festival banquet table (port of BlockStand.POT). */
public final class FestivalPotBlock extends Block implements EntityBlock {
    public static final MapCodec<FestivalPotBlock> CODEC = simpleCodec(FestivalPotBlock::new);
    public static final VoxelShape SHAPE = Shapes.box(0.0625D, 0.0D, 0.0625D, 0.9375D, 0.625D, 0.9375D);

    public FestivalPotBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<FestivalPotBlock> codec() {
        return CODEC;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected InteractionResult useItemOn(
            ItemStack stack,
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            InteractionHand hand,
            BlockHitResult hitResult) {
        if (!(player instanceof ServerPlayer serverPlayer) || stack.isEmpty()) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (!(level.getBlockEntity(pos) instanceof FestivalPotBlockEntity pot)) {
            return InteractionResult.PASS;
        }
        if (pot.isTastingFinished()) {
            serverPlayer.sendOverlayMessage(Component.translatable("harvestfestival.festival.harvest.pot.finished"));
            return InteractionResult.SUCCESS;
        }
        if (pot.hasContributed(serverPlayer.getUUID())) {
            serverPlayer.sendOverlayMessage(Component.translatable("harvestfestival.festival.harvest.pot.already"));
            return InteractionResult.SUCCESS;
        }
        Component itemName = stack.getHoverName().copy();
        if (pot.addIngredient(serverPlayer.getUUID(), stack)) {
            if (!serverPlayer.getAbilities().instabuild) {
                stack.shrink(1);
            }
            if (level instanceof ServerLevel serverLevel) {
                serverLevel.playSound(null, pos, SoundEvents.GENERIC_SPLASH, SoundSource.BLOCKS, 0.9F, 1.0F);
                double cx = pos.getX() + 0.5D;
                double cz = pos.getZ() + 0.5D;
                serverLevel.sendParticles(
                        ParticleTypes.SPLASH, cx, pos.getY() + 0.75D, cz, 20, 0.25D, 0.20D, 0.25D, 0.06D);
                serverLevel.sendParticles(
                        ParticleTypes.CAMPFIRE_COSY_SMOKE, cx, pos.getY() + 0.85D, cz, 10, 0.15D, 0.10D, 0.15D, 0.02D);
                serverLevel.sendParticles(
                        ParticleTypes.HAPPY_VILLAGER, cx, pos.getY() + 0.85D, cz, 8, 0.30D, 0.20D, 0.30D, 0.05D);
            }
            serverPlayer.sendOverlayMessage(Component.translatable("harvestfestival.festival.harvest.pot.added", itemName));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(
            BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (player instanceof ServerPlayer serverPlayer
                && level.getBlockEntity(pos) instanceof FestivalPotBlockEntity pot) {
            if (pot.isTastingFinished()) {
                serverPlayer.sendOverlayMessage(Component.translatable("harvestfestival.festival.harvest.pot.finished"));
            } else {
                serverPlayer.sendOverlayMessage(Component.translatable(
                        "harvestfestival.festival.harvest.pot.status", pot.contributionCount()));
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new FestivalPotBlockEntity(pos, state);
    }
}
