package harvestfestival.animals;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Miracle Potion impregnating adult non-pregnant livestock (gives birth after 7 days). */
public class MiraclePotionItem extends Item {
    public MiraclePotionItem(Properties properties) {
        super(properties);
    }

    public static boolean tryImpregnate(Player player, Animal animal, ItemStack stack) {
        if (player == null || animal == null || !AnimalContent.isManaged(animal)) {
            return false;
        }
        AnimalStats stats = AnimalContent.getStats(animal);
        if (animal.isBaby() || !stats.species().isLivestock() || stats.pregnant()) {
            return false;
        }
        if (animal.level() instanceof ServerLevel serverLevel) {
            AnimalStats.ActionOutcome outcome = stats.impregnate(animal.isBaby());
            if (!outcome.changed()) {
                return false;
            }
            AnimalContent.setStats(animal, outcome.stats());
            AnimalNetwork.syncToTracking(animal, outcome.stats());
            serverLevel.sendParticles(
                    ParticleTypes.HEART,
                    animal.getX(), animal.getY() + animal.getBbHeight() * 0.8D, animal.getZ(),
                    5, 0.3D, 0.3D, 0.3D, 0.0D);
            serverLevel.playSound(
                    null, animal.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.6F, 1.4F);
            stack.consume(1, player);
        }
        return true;
    }

    @Override
    public Component getName(ItemStack stack) {
        return Component.translatable(this.getDescriptionId()).withStyle(ChatFormatting.AQUA);
    }
}
