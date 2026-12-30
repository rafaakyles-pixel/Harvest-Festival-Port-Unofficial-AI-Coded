package harvestfestival.mining;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/** Spawns a Harvest Festival dark mine creature on the targeted block face. */
public class DarkSpawnerItem extends Item {
    private final DarkMobType mobType;

    public DarkSpawnerItem(DarkMobType mobType, Properties properties) {
        super(properties);
        this.mobType = mobType;
    }

    public DarkMobType mobType() {
        return this.mobType;
    }

    private DarkMobEntity createEntity(Level level) {
        return switch (this.mobType) {
            case COW -> new DarkCowEntity(MiningContent.DARK_COW.get(), level);
            case SHEEP -> new DarkSheepEntity(MiningContent.DARK_SHEEP.get(), level);
            case CHICKEN -> new DarkChickenEntity(MiningContent.DARK_CHICKEN.get(), level);
            case CHICK -> new DarkChickEntity(MiningContent.DARK_CHICK.get(), level);
        };
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        if (!(level instanceof ServerLevel serverLevel)) {
            return InteractionResult.SUCCESS;
        }
        if (serverLevel.getDifficulty() == Difficulty.PEACEFUL) {
            return InteractionResult.FAIL;
        }
        BlockPos clicked = context.getClickedPos();
        BlockPos spawnPos = level.getBlockState(clicked).getCollisionShape(level, clicked).isEmpty()
                ? clicked
                : clicked.relative(context.getClickedFace());
        DarkMobEntity entity = createEntity(serverLevel);
        entity.setPos(spawnPos.getX() + 0.5D, spawnPos.getY(), spawnPos.getZ() + 0.5D);
        if (!serverLevel.addFreshEntity(entity)) {
            return InteractionResult.FAIL;
        }
        if (player != null) {
            context.getItemInHand().consume(1, player);
        }
        return InteractionResult.SUCCESS_SERVER;
    }
}
