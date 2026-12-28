package harvestfestival.mining;

import harvestfestival.core.BasketContract;
import harvestfestival.core.HfCore;
import harvestfestival.core.SmashableContract;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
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
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/** Mine ore node block breakable only by Harvest Festival Hammers of matching or higher tier. */
public class OreBlock extends Block implements SmashableContract.Smashable {
    public static final VoxelShape ANIMAL_COLLISION_SHAPE = Block.box(0.0D, 0.0D, 0.0D, 16.0D, 24.0D, 16.0D);
    public static final int PINK_DIAMOND_CHANCE = 512;
    public static final ResourceKey<LootTable> JUNK_LOOT_TABLE = ResourceKey.create(
            Registries.LOOT_TABLE, Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "gameplay/mining/junk"));
    public static final ResourceKey<LootTable> GEMS_LOOT_TABLE = ResourceKey.create(
            Registries.LOOT_TABLE, Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "gameplay/mining/gems"));

    private final OreNodeType nodeType;

    public OreBlock(OreNodeType nodeType, Properties properties) {
        super(properties);
        this.nodeType = Objects.requireNonNull(nodeType, "nodeType");
    }

    public OreNodeType nodeType() {
        return nodeType;
    }

    public VoxelShape shapeFor(BlockState state) {
        return nodeType.shape();
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapeFor(state);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return context instanceof EntityCollisionContext entity && entity.getEntity() instanceof Animal
                ? ANIMAL_COLLISION_SHAPE
                : shapeFor(state);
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

    /** Rolls a mine floor-aware loot table with full origin, entity, and luck context. */
    public static List<ItemStack> rollMineLoot(
            @Nullable ServerLevel level,
            @Nullable Player player,
            BlockPos pos,
            ResourceKey<LootTable> tableKey,
            RandomSource random) {
        if (level == null || level.getServer() == null) {
            return List.of();
        }
        LootTable table = level.getServer().reloadableRegistries().getLootTable(tableKey);
        if (table == LootTable.EMPTY) {
            return List.of();
        }
        LootParams params = new LootParams.Builder(level)
                .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(pos))
                .withOptionalParameter(LootContextParams.THIS_ENTITY, player)
                .withLuck(player != null ? player.getLuck() : 0.0F)
                .create(LootContextParamSets.COMMAND);
        List<ItemStack> raw = table.getRandomItems(params, random);
        List<ItemStack> filtered = new ArrayList<>(raw.size());
        for (ItemStack stack : raw) {
            if (!stack.isEmpty()) {
                filtered.add(stack);
            }
        }
        return List.copyOf(filtered);
    }

    /** Generates raw node drops with full level/player/position context (routes ROCK->junk, GEM->gems). */
    public static List<ItemStack> generateDrops(
            @Nullable ServerLevel level,
            @Nullable Player player,
            BlockPos pos,
            OreNodeType type,
            RandomSource random) {
        return switch (type) {
            case ROCK -> rollMineLoot(level, player, pos, JUNK_LOOT_TABLE, random);
            case GEM -> rollMineLoot(level, player, pos, GEMS_LOOT_TABLE, random);
            default -> generateDrops(type, random);
        };
    }

    /** Generates raw node drops without world context; ROCK and GEM return empty (they require floor loot tables). */
    public static List<ItemStack> generateDrops(OreNodeType type, RandomSource random) {
        ItemStack drop = switch (type) {
            case ROCK, GEM -> ItemStack.EMPTY;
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
        };
        return drop.isEmpty() ? List.of() : List.of(drop);
    }

    @Override
    public List<ItemStack> smashDrops(BlockState state, int toolTierLevel, RandomSource random) {
        return generateDrops(nodeType, random);
    }

    @Override
    public List<ItemStack> smashDrops(
            ServerLevel level,
            ServerPlayer player,
            BlockPos pos,
            BlockState state,
            int toolTierLevel,
            RandomSource random) {
        return generateDrops(level, player, pos, nodeType, random);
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
            List<ItemStack> generated = generateDrops(serverLevel, player, pos, nodeType, serverLevel.getRandom());
            if (generated.isEmpty()) {
                MiningContent.notifyMiningNote(player);
            } else {
                List<ItemStack> leftovers = deliverDrops(player, generated);
                for (ItemStack leftover : leftovers) {
                    Block.popResource(serverLevel, pos, leftover);
                }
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
        if (drops == null || drops.isEmpty()) {
            MiningContent.notifyMiningNote(player);
            return List.of();
        }
        return deliverDrops(player, drops);
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        ItemInstance tool = params.getOptionalParameter(LootContextParams.TOOL);
        if (tool != null && SmashableContract.canSmash(state, tool)) {
            Vec3 origin = params.getOptionalParameter(LootContextParams.ORIGIN);
            BlockPos pos = origin != null ? BlockPos.containing(origin) : BlockPos.ZERO;
            Entity entity = params.getOptionalParameter(LootContextParams.THIS_ENTITY);
            Player player = entity instanceof Player p ? p : null;
            return generateDrops(params.getLevel(), player, pos, nodeType, params.getLevel().getRandom());
        }
        return List.of();
    }
}
