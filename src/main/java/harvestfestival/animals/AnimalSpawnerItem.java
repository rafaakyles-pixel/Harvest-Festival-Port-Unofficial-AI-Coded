package harvestfestival.animals;

import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/** Spawns Harvest Festival cow, sheep, or chicken entities; holding shift spawns a baby. */
public class AnimalSpawnerItem extends Item {
    private final AnimalSpecies species;

    public AnimalSpawnerItem(AnimalSpecies species, Properties properties) {
        super(properties);
        this.species = species;
    }

    public AnimalSpecies species() {
        return this.species;
    }

    private Animal createEntity(Level level) {
        return switch (this.species) {
            case COW -> new HfCowEntity(AnimalContent.COW.get(), level);
            case SHEEP -> new HfSheepEntity(AnimalContent.SHEEP.get(), level);
            case CHICKEN -> new HfChickenEntity(AnimalContent.CHICKEN.get(), level);
        };
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        if (!(level instanceof ServerLevel serverLevel)) {
            return InteractionResult.SUCCESS;
        }
        Direction face = context.getClickedFace();
        BlockPos clicked = context.getClickedPos();
        BlockPos spawnPos = level.getBlockState(clicked).getCollisionShape(level, clicked).isEmpty()
                ? clicked
                : clicked.relative(face);

        Animal entity = createEntity(serverLevel);
        entity.setPos(spawnPos.getX() + 0.5D, spawnPos.getY(), spawnPos.getZ() + 0.5D);
        if (player != null && player.isShiftKeyDown()) {
            entity.setAge(AnimalStats.BABY_SPAWN_AGE_TICKS);
        }
        AnimalStats stats = AnimalStats.createDefault(this.species, player != null ? player.getUUID() : null);
        AnimalContent.setStats(entity, stats);
        entity.setPersistenceRequired();

        if (!serverLevel.addFreshEntity(entity)) {
            return InteractionResult.FAIL;
        }
        AnimalNetwork.syncToTracking(entity, stats);
        if (player != null) {
            AnimalEvents.learnCareNotes(player, this.species);
            context.getItemInHand().consume(1, player);
        }
        return InteractionResult.SUCCESS_SERVER;
    }

    @Override
    public void appendHoverText(
            ItemStack stack,
            Item.TooltipContext context,
            TooltipDisplay display,
            Consumer<Component> lines,
            TooltipFlag flag) {
        if (!display.hideTooltip()) {
            lines.accept(Component.translatable("harvestfestival.spawner.tooltip").withStyle(ChatFormatting.AQUA));
        }
    }
}
