package harvestfestival.knowledge;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;

/** Book of Statistics item that opens StatsBookScreen when used without sneaking. */
public final class StatsBookItem extends Item {
    public StatsBookItem(Item.Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (player.isShiftKeyDown()) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            KnowledgeNetwork.sendOpenStatsBook(serverPlayer);
        }
        return InteractionResult.SUCCESS;
    }
}
