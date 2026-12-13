package harvestfestival.knowledge;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

/** Calendar item that places onto horizontal wall faces or opens the calendar screen when used in air. */
public final class CalendarBlockItem extends BlockItem {
    public CalendarBlockItem(Block block, Item.Properties properties) {
        super(block, properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (player.isShiftKeyDown()) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            KnowledgeNetwork.sendOpenCalendar(serverPlayer);
        }
        return InteractionResult.SUCCESS;
    }
}
