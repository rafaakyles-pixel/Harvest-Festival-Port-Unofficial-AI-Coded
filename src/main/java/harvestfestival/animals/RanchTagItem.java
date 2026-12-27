package harvestfestival.animals;

import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/** Domesticates eligible vanilla animals so they participate in Harvest Festival AnimalStats and daily cycles. */
public class RanchTagItem extends Item {
    public RanchTagItem(Properties properties) {
        super(properties);
    }

    public static InteractionResult tryDomesticate(Player player, Entity target, ItemStack stack) {
        if (!(target instanceof Animal animal)) {
            return InteractionResult.PASS;
        }
        if (AnimalSpecies.isHfEntity(animal) || AnimalContent.isManaged(animal)) {
            if (!player.level().isClientSide()) {
                player.sendOverlayMessage(Component.translatable("harvestfestival.ranch_tag.already_domesticated"));
            }
            return InteractionResult.FAIL;
        }
        Optional<AnimalSpecies> speciesOpt = AnimalSpecies.resolveForEntity(animal);
        if (speciesOpt.isEmpty()) {
            return InteractionResult.PASS;
        }
        if (!player.level().isClientSide()) {
            AnimalSpecies species = speciesOpt.get();
            AnimalStats stats = AnimalStats.createDefault(species, player.getUUID());
            AnimalContent.setStats(animal, stats);
            animal.setPersistenceRequired();
            animal.resetLove();
            AnimalAiHelper.attachGoalsIfNeeded(animal);
            AnimalNetwork.syncToTracking(animal, stats);
            AnimalNetwork.broadcastHappiness(animal, 1);
            AnimalEvents.learnCareNotes(player, species);
            player.level().playSound(
                    null, animal.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.8F, 1.2F);
            player.sendOverlayMessage(Component.translatable(
                    "harvestfestival.ranch_tag.domesticated", animal.getDisplayName()));
            stack.consume(1, player);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            Item.TooltipContext context,
            TooltipDisplay display,
            Consumer<Component> lines,
            TooltipFlag flag) {
        if (!display.hideTooltip()) {
            lines.accept(Component.translatable("tooltip.harvestfestival.ranch_tag").withStyle(ChatFormatting.GRAY));
        }
    }
}
