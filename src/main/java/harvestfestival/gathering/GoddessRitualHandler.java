package harvestfestival.gathering;

import harvestfestival.core.GoddessContract;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.TriState;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.item.ItemExpireEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Handles the stick-on-pot Goddess Flower ritual and water-toss Goddess summoning. */
public final class GoddessRitualHandler {
    private static final CopyOnWriteArrayList<Consumer<ServerPlayer>> RITUAL_SUCCESS_LISTENERS =
            new CopyOnWriteArrayList<>();
    private static volatile long lastRitualSuccessMs = 0L;

    private GoddessRitualHandler() {}

    public static void addRitualSuccessListener(Consumer<ServerPlayer> listener) {
        if (listener != null) {
            RITUAL_SUCCESS_LISTENERS.addIfAbsent(listener);
        }
    }

    public static void removeRitualSuccessListener(Consumer<ServerPlayer> listener) {
        RITUAL_SUCCESS_LISTENERS.remove(listener);
    }

    public static void resetCooldownForTest() {
        lastRitualSuccessMs = 0L;
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(GoddessRitualHandler::onRightClickBlock);
        NeoForge.EVENT_BUS.addListener(GoddessRitualHandler::onItemExpire);
    }

    private static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!event.getItemStack().is(Items.STICK)) {
            return;
        }
        Level level = event.getLevel();
        BlockPos pos = event.getPos();
        BlockState clicked = level.getBlockState(pos);
        if (!GoddessRitualRules.isFilledFlowerPot(clicked)) {
            return;
        }
        int waterCount = 0;
        int plantCount = 0;
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            if (level.getFluidState(pos.below().relative(dir)).is(FluidTags.WATER)) {
                waterCount++;
            }
            if (GoddessRitualRules.isPlantlike(level.getBlockState(pos.relative(dir)))) {
                plantCount++;
            }
        }
        if (!GoddessRitualRules.shouldCancelPotInteraction(true, true, waterCount, plantCount)) {
            return;
        }

        // Cancel on both client and server so FlowerPotBlock never pops out/duplicates the flower.
        event.setUseBlock(TriState.FALSE);
        event.setUseItem(TriState.FALSE);
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);

        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        long now = System.currentTimeMillis();
        if (!GoddessRitualRules.canTriggerRitual(true, true, waterCount, plantCount, now, lastRitualSuccessMs)) {
            return;
        }

        serverLevel.levelEvent(LevelEvent.PARTICLES_AND_SOUND_PLANT_GROWTH, pos, 0);
        if (GoddessRitualRules.shouldConvertPot(serverLevel.getRandom())) {
            serverLevel.setBlock(pos, GatheringContent.GODDESS_FLOWER.get().defaultBlockState(), Block.UPDATE_ALL);
            var player = event.getEntity();
            GoddessContract.playGoddessSpawnSound(serverLevel, player.getX(), player.getY(), player.getZ());
            lastRitualSuccessMs = now;
            if (player instanceof ServerPlayer serverPlayer) {
                for (Consumer<ServerPlayer> listener : RITUAL_SUCCESS_LISTENERS) {
                    listener.accept(serverPlayer);
                }
            }
        }
    }

    private static void onItemExpire(ItemExpireEvent event) {
        ItemEntity entity = event.getEntity();
        if (entity.level().isClientSide() || !(entity.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        ItemStack stack = entity.getItem();
        if (!stack.is(GatheringContent.GODDESS_FLOWER.get().asItem())) {
            return;
        }
        boolean inWater = entity.isInWater() || serverLevel.getFluidState(entity.blockPosition()).is(FluidTags.WATER);
        switch (GoddessRitualRules.evaluateFlowerExpire(inWater, entity.lifespan)) {
            case SUMMON_GODDESS -> {
                GoddessContract.summonGoddess(serverLevel, entity.getX(), entity.getY(), entity.getZ(), true, true);
                if (stack.getCount() > 1) {
                    ItemStack remaining = stack.copy();
                    remaining.shrink(1);
                    entity.setItem(remaining);
                    event.addExtraLife(GoddessRitualRules.extraLifeToNormal(entity.lifespan));
                }
            }
            case EXTEND_TO_NORMAL -> event.addExtraLife(GoddessRitualRules.extraLifeToNormal(entity.lifespan));
            case EXPIRE -> {}
        }
    }
}
