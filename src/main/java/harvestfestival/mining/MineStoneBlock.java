package harvestfestival.mining;

import java.util.Objects;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** Mine wall block variants matching original BlockStone.Type (real, 6 decorative walls, and ladder hole). */
public class MineStoneBlock extends Block {
    public static final String LADDER_HOLE_WHISPER_KEY = "harvestfestival.stone.ladder.hole.whisper";

    public enum Variant {
        REAL("mine_stone", false),
        DECORATIVE_BLANK("mine_stone_decorative_blank", true),
        DECORATIVE_PURPLE("mine_stone_decorative_purple", true),
        DECORATIVE_SILVER("mine_stone_decorative_silver", true),
        DECORATIVE_GREEN("mine_stone_decorative_green", true),
        DECORATIVE_BLUE("mine_stone_decorative_blue", true),
        DECORATIVE_RED("mine_stone_decorative_red", true),
        LADDER_HOLE("mine_ladder_hole", false);

        private final String blockId;
        private final boolean decorative;

        Variant(String blockId, boolean decorative) {
            this.blockId = blockId;
            this.decorative = decorative;
        }

        public String blockId() {
            return blockId;
        }

        public boolean decorative() {
            return decorative;
        }
    }

    private final Variant variant;

    public MineStoneBlock(Variant variant, Properties properties) {
        super(properties);
        this.variant = Objects.requireNonNull(variant, "variant");
    }

    public Variant variant() {
        return variant;
    }

    @Override
    public boolean canEntityDestroy(BlockState state, BlockGetter level, BlockPos pos, Entity entity) {
        return variant.decorative();
    }

    @Override
    protected InteractionResult useWithoutItem(
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            BlockHitResult hitResult) {
        if (variant == Variant.LADDER_HOLE) {
            if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer) {
                serverPlayer.sendSystemMessage(
                        Component.translatable(LADDER_HOLE_WHISPER_KEY).withStyle(ChatFormatting.ITALIC));
            }
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }
}
