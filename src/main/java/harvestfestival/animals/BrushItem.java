package harvestfestival.animals;

import harvestfestival.tools.ToolEffort;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Brush tool (512 durability, 1.0F exhaustion) cleaning livestock by +20 up to 127. */
public class BrushItem extends Item {
    public static final int MAX_DURABILITY = 512;
    private static final float EXHAUSTION_COST = 1.0F;

    public BrushItem(Properties properties) {
        super(properties);
    }

    public static boolean tryBrush(Player player, Animal animal, ItemStack stack, InteractionHand hand) {
        if (player == null || animal == null || !AnimalContent.isManaged(animal)) {
            return false;
        }
        AnimalStats stats = AnimalContent.getStats(animal);
        if (!stats.species().isLivestock() || stats.isClean()) {
            return false;
        }
        if (animal.level() instanceof ServerLevel serverLevel) {
            AnimalStats.ActionOutcome outcome = stats.clean();
            if (!outcome.changed()) {
                return false;
            }
            AnimalContent.setStats(animal, outcome.stats());
            AnimalNetwork.syncToTracking(animal, outcome.stats());
            if (outcome.happinessDelta() != 0) {
                AnimalNetwork.broadcastHappiness(animal, outcome.happinessDelta());
            }
            for (int i = 0; i < 30; i++) {
                double x = (animal.getX() - 0.5D) + animal.getRandom().nextFloat();
                double y = (animal.getY() - 0.5D) + animal.getRandom().nextFloat() + 1.0D - 0.125D;
                double z = (animal.getZ() - 0.5D) + animal.getRandom().nextFloat();
                serverLevel.sendParticles(ParticleTypes.MYCELIUM, x, y, z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
            }
            serverLevel.playSound(
                    null, animal.blockPosition(), AnimalContent.BRUSH_SOUND.get(), SoundSource.PLAYERS, 1.5F, 1.0F);
            if (outcome.stats().isClean()) {
                stack.hurtAndBreak(1, player, hand.asEquipmentSlot());
            }
            if (player instanceof ServerPlayer serverPlayer) {
                ToolEffort.consume(serverPlayer, EXHAUSTION_COST);
            }
        }
        return true;
    }
}
