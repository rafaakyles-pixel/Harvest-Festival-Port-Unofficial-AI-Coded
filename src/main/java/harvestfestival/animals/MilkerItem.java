package harvestfestival.animals;

import harvestfestival.core.BasketContract;
import harvestfestival.tools.ToolEffort;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.level.Level;

/** Reusable milking tool (512 durability, 32-tick hold, 4.0F exhaustion) producing sizeable HF milk. */
public class MilkerItem extends Item {
    public static final int MAX_DURABILITY = 512;
    private static final int USE_DURATION_TICKS = 32;
    private static final float EXHAUSTION_COST = 4.0F;
    private static final double MAX_DISTANCE_SQR = 64.0D;
    private static final Map<UUID, Integer> MILKING_TARGETS = new ConcurrentHashMap<>();

    public MilkerItem(Properties properties) {
        super(properties);
    }

    public static void clearTarget(UUID playerId) {
        if (playerId != null) {
            MILKING_TARGETS.remove(playerId);
        }
    }

    public static void clearAllTargets() {
        MILKING_TARGETS.clear();
    }

    public static boolean canMilk(boolean isBaby, AnimalStats stats) {
        return !isBaby && stats != null && stats.species().isMilkable() && stats.canProduce();
    }

    public static boolean startMilking(Player player, Animal animal, InteractionHand hand) {
        if (player == null || animal == null || !AnimalContent.isManaged(animal)) {
            return false;
        }
        AnimalStats stats = AnimalContent.getStats(animal);
        if (!canMilk(animal.isBaby(), stats)) {
            return false;
        }
        if (!player.level().isClientSide()) {
            MILKING_TARGETS.put(player.getUUID(), animal.getId());
        }
        player.startUsingItem(hand);
        return true;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return USE_DURATION_TICKS;
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return ItemUseAnimation.BOW;
    }

    @Override
    public boolean releaseUsing(ItemStack stack, Level level, LivingEntity livingEntity, int remainingTime) {
        clearTarget(livingEntity.getUUID());
        return false;
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity livingEntity) {
        if (!(livingEntity instanceof ServerPlayer player)) {
            return stack;
        }
        Integer targetId = MILKING_TARGETS.remove(player.getUUID());
        if (targetId == null) {
            return stack;
        }
        Entity entity = level.getEntity(targetId);
        if (!(entity instanceof Animal animal) || !animal.isAlive() || !AnimalContent.isManaged(animal)) {
            return stack;
        }
        if (player.distanceToSqr(animal) > MAX_DISTANCE_SQR) {
            return stack;
        }
        AnimalStats stats = AnimalContent.getStats(animal);
        if (!canMilk(animal.isBaby(), stats)) {
            return stack;
        }
        int amount = stats.productsPerDay();
        ItemStack product = SizeableProductItem.createStack(
                AnimalContent.MILK.get(), stats.rollProductSize(animal.getRandom()), amount);
        ItemStack leftover = BasketContract.tryAutoStore(player, product);
        if (!leftover.isEmpty()) {
            player.getInventory().placeItemBackInInventory(leftover);
        }
        AnimalStats updated = stats.recordProduced(amount);
        AnimalContent.setStats(animal, updated);
        AnimalNetwork.syncToTracking(animal, updated);
        AnimalNetwork.broadcastHappiness(animal, stats.species().relationshipBonus(AnimalAction.CLAIM_PRODUCT));
        level.playSound(null, animal.blockPosition(), SoundEvents.COW_MILK, SoundSource.PLAYERS, 1.0F, 1.0F);
        stack.hurtAndBreak(1, player, player.getUsedItemHand().asEquipmentSlot());
        ToolEffort.consume(player, EXHAUSTION_COST);
        return stack;
    }
}
