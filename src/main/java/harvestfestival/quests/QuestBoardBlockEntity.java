package harvestfestival.quests;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Block entity tracking loaded quest boards so the ACTIVE property stays synced with the town daily quest. */
public final class QuestBoardBlockEntity extends BlockEntity {
    public QuestBoardBlockEntity(BlockPos pos, BlockState state) {
        super(QuestContent.QUEST_BOARD_BE.get(), pos, state);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (this.level instanceof ServerLevel serverLevel) {
            DailyQuestService.registerLoadedBoard(serverLevel, this.worldPosition);
        }
    }

    @Override
    public void setRemoved() {
        if (this.level instanceof ServerLevel serverLevel) {
            DailyQuestService.unregisterLoadedBoard(serverLevel, this.worldPosition);
        }
        super.setRemoved();
    }
}
