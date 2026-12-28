package harvestfestival.mining;

import harvestfestival.core.BasketContract;
import harvestfestival.core.SmashableContract;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/** Mine ore node block breakable only by Harvest Festival Hammers of matching or higher tier. */
public class OreBlock extends Block implements SmashableContract.Smashable {
    public static final VoxelShape SHAPE = Shapes.box(0.1D, 0.0D, 0.1D, 0.9D, 0.8D, 0.9D);
    public static final VoxelShape ANIMAL_COLLISION_SHAPE = Block.box(0.0D, 0.0D, 0.0D, 16.0D, 24.0D, 16.0D);
    public static final int PINK_DIAMOND_CHANCE = 512;

    private final OreNodeType nodeType;

    public OreBlock(OreNodeType nodeType, Properties properties) {
        super(properties);
        this.nodeType = Objects.requireNonNull(nodeType, "nodeType");
    }

    public OreNodeType nodeType() {
        return nodeType;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return context instanceof EntityCollisionContext entity && entity.getEntity() instanceof Animal
                ? ANIMAL_COLLISION_SHAPE
                : SHAPE;
    }

    @Override
    public SmashableContract.ToolType smashToolType() {
        return SmashableContract.ToolType.HAMMER;
    }

    @Override
    public int requiredSmashTier(BlockState state) {
        return nodeType.requiredSmashTier();
    }

    /** Computes break progress matching BlockOre.getPlayerRelativeBlockHardness (0.0F if not a usable HF hammer of required tier). */
    public static float destroyProgressFor(OreNodeType type, SmashableContract.@Nullable ToolMatch match) {
        if (match == null || !match.usable() || match.type() != SmashableContract.ToolType.HAMMER) {
            return 0.0F;
        }
        int diff = (match.tierLevel() + 2) - type.toolLevel();
        return diff > 0 ? diff * 0.025F : 0.0F;
    }

    @Override
    protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        return destroyProgressFor(nodeType, SmashableContract.resolveTool(player.getMainHandItem()));
    }

    @Override
    public boolean canHarvestBlock(BlockState state, BlockGetter level, BlockPos pos, Player player) {
        return SmashableContract.canSmash(state, player.getMainHandItem());
    }

    @Override
    public boolean canEntityDestroy(BlockState state, BlockGetter level, BlockPos pos, Entity entity) {
        return false;
    }

    static ItemStack randomMaterialStack(Item item, int bonus, RandomSource random) {
        int current = bonus;
        while (current > 0) {
            if (random.nextInt(current) == 0) {
                return new ItemStack(item, 1 + random.nextInt(current));
            }
            current--;
        }
        return new ItemStack(item, 1);
    }

    static ItemStack randomUniformStack(Item item, int bonus, RandomSource random) {
        return new ItemStack(item, 1 + random.nextInt(bonus));
    }

    private static List<Item> fallbackGemPool() {
        return List.of(
                MiningContent.AGATE.get(),
                Items.AMETHYST_SHARD,
                MiningContent.FLUORITE.get(),
                MiningContent.PERIDOT.get(),
                MiningContent.RUBY.get(),
                MiningContent.TOPAZ.get(),
                MiningContent.MOON_STONE.get(),
                MiningContent.SAND_ROSE.get(),
                MiningContent.JADE.get()
        );
    }

    /** Generates raw node drops matching BlockOre.getDrops (simple fallback for ROCK/GEM until 49-B floor loot tables). */
    public static List<ItemStack> generateDrops(OreNodeType type, RandomSource random) {
        ItemStack drop = switch (type) {
            case ROCK -> new ItemStack(MiningContent.JUNK_ORE.get(), 1);
            case COPPER -> randomMaterialStack(Items.COPPER_INGOT, 5, random);
            case SILVER -> randomMaterialStack(MiningContent.SILVER.get(), 4, random);
            case GOLD -> randomMaterialStack(Items.GOLD_INGOT, 3, random);
            case MYSTRIL -> randomMaterialStack(MiningContent.MYSTRIL.get(), 3, random);
            case EMERALD -> randomUniformStack(Items.EMERALD, 5, random);
            case DIAMOND -> random.nextInt(PINK_DIAMOND_CHANCE) == 0
                    ? new ItemStack(MiningContent.PINK_DIAMOND.get(), 1)
                    : randomUniformStack(Items.DIAMOND, 3, random);
            case RUBY -> randomMaterialStack(MiningContent.RUBY.get(), 4, random);
            case JADE -> randomMaterialStack(MiningContent.JADE.get(), 5, random);
            case AMETHYST -> randomMaterialStack(Items.AMETHYST_SHARD, 3, random);
            case TOPAZ -> randomMaterialStack(MiningContent.TOPAZ.get(), 4, random);
            case GEM -> {
                List<Item> gems = fallbackGemPool();
                yield new ItemStack(gems.get(random.nextInt(gems.size())), 1);
            }
        };
        return List.of(drop);
    }

    @Override
    public List<ItemStack> smashDrops(BlockState state, int toolTierLevel, RandomSource random) {
        return generateDrops(nodeType, random);
    }

    static List<ItemStack> deliverDrops(
            List<ItemStack> drops,
            Consumer<ItemStack> obtainedRecorder,
            UnaryOperator<ItemStack> basketStorer,
            Runnable noteTrigger) {
        if (drops == null || drops.isEmpty()) {
            return List.of();
        }
        List<ItemStack> leftovers = new ArrayList<>(drops.size());
        for (ItemStack raw : drops) {
            if (raw == null || raw.isEmpty()) {
                continue;
            }
            obtainedRecorder.accept(raw);
            ItemStack remaining = basketStorer.apply(raw.copy());
            if (!remaining.isEmpty()) {
                leftovers.add(remaining);
            }
        }
        noteTrigger.run();
        return List.copyOf(leftovers);
    }

    /**
     * Marks drops as obtained BEFORE passing through BasketContract so items auto-stored into a basket
     * still unlock in PlayerTracking / StatsBook, learns the mining note, and returns leftover stacks.
     */
    public static List<ItemStack> deliverDrops(@Nullable Player player, List<ItemStack> drops) {
        if (player == null) {
            return deliverDrops(drops, ignored -> {}, stack -> stack, () -> {});
        }
        return deliverDrops(
                drops,
                stack -> MiningContent.notifyObtained(player, stack),
                stack -> BasketContract.tryAutoStore(player, stack),
                () -> MiningContent.notifyMiningNote(player));
    }

    @Override
    public void playerDestroy(
            Level level,
            Player player,
            BlockPos pos,
            BlockState state,
            @Nullable BlockEntity blockEntity,
            ItemStack destroyedWith) {
        player.awardStat(Stats.BLOCK_MINED.get(this));
        player.causeFoodExhaustion(0.005F);
        if (level instanceof ServerLevel serverLevel && SmashableContract.canSmash(state, destroyedWith)) {
            SmashableContract.ToolMatch match = SmashableContract.resolveTool(destroyedWith);
            int tierLevel = match != null ? match.tierLevel() : 0;
            List<ItemStack> generated = smashDrops(state, tierLevel, serverLevel.getRandom());
            List<ItemStack> leftovers = deliverDrops(player, generated);
            for (ItemStack leftover : leftovers) {
                Block.popResource(serverLevel, pos, leftover);
            }
        }
    }

    @Override
    public List<ItemStack> onSmashedDrops(
            ServerLevel level,
            ServerPlayer player,
            BlockPos pos,
            BlockState state,
            List<ItemStack> drops) {
        level.levelEvent(null, 2001, pos, Block.getId(state));
        return deliverDrops(player, drops);
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        ItemInstance tool = params.getOptionalParameter(LootContextParams.TOOL);
        if (tool != null && SmashableContract.canSmash(state, tool)) {
            SmashableContract.ToolMatch match = SmashableContract.resolveTool(tool);
            return smashDrops(state, match != null ? match.tierLevel() : 0, params.getLevel().getRandom());
        }
        return List.of();
    }
}
