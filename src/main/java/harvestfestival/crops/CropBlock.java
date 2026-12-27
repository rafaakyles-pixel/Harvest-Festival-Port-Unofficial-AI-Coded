package harvestfestival.crops;

import com.mojang.serialization.MapCodec;
import harvestfestival.calendar.Season;
import harvestfestival.calendar.SeasonService;
import harvestfestival.core.HfTags;
import harvestfestival.core.SickleContract;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class CropBlock extends BaseEntityBlock implements BonemealableBlock {
    public static final MapCodec<CropBlock> CODEC = simpleCodec(CropBlock::new);
    // Visual cache only. Logical stage lives in the block entity and has no blockstate bound.
    public static final IntegerProperty APPEARANCE = IntegerProperty.create("appearance", 0, 109);
    public static final net.minecraft.world.level.block.state.properties.BooleanProperty WITHERED =
            net.minecraft.world.level.block.state.properties.BooleanProperty.create("withered");
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 8, 16);
    public CropBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(APPEARANCE, 0).setValue(WITHERED, false));
    }
    @Override protected MapCodec<CropBlock> codec() { return CODEC; }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(APPEARANCE, WITHERED); }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new CropBlockEntity(pos, state); }
    @Override public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData, Player player) {
        return pickSeed(state, pos, false, level::getBlockEntity);
    }
    static ItemStack pickSeed(BlockState state, BlockPos pos, boolean top, java.util.function.Function<BlockPos, BlockEntity> entities) {
        if (!top && state.getValue(WITHERED)) return new ItemStack(Blocks.DEAD_BUSH);
        if (!(entities.apply(top ? pos.below() : pos) instanceof CropBlockEntity entity)) return new ItemStack(Blocks.DEAD_BUSH);
        var definition = CropDefinitions.INSTANCE.get(entity.crop().crop());
        if (definition == null) return new ItemStack(Blocks.DEAD_BUSH);
        var seeds = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(definition.seedTag())
                .stream().flatMap(net.minecraft.core.HolderSet::stream).limit(2).toList();
        // Do not guess between incompatible datapack seed mappings.
        return seeds.size() == 1 ? new ItemStack(seeds.getFirst().value()) : ItemStack.EMPTY;
    }
    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        int appearance = state.getValue(APPEARANCE);
        if (appearance >= 96 && appearance <= 106) return Block.box(0, 0, 0, 16, Math.min(1, .5 + (appearance - 96) * .1) * 16, 16);
        return SHAPE;
    }
    @Override protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        return destroyProgress(player.getDestroySpeed(state, pos), state.getValue(APPEARANCE) == 3 || state.getValue(WITHERED),
                player.getMainHandItem().is(HfTags.SICKLES));
    }
    public static float destroyProgress(float speed, boolean dead, boolean sickle) {
        return speed / (dead ? 0.5F : 0.1F) / (sickle ? 10F : 100F);
    }
    @Override protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof CropBlockEntity crop) {
            var definition = CropDefinitions.INSTANCE.get(crop.crop().crop());
            if (definition != null) return level.getBlockState(pos.below()).is(definition.soilTag());
        }
        return level.getBlockState(pos.below()).is(CropContent.SOILS);
    }
    @Override protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks,
            BlockPos pos, Direction direction, BlockPos neighbor, BlockState neighborState, RandomSource random) {
        // Authority is server-side: definitions are not a client-side catalog.
        if (level instanceof ServerLevel && direction == Direction.DOWN && !canSurvive(state, level, pos)) return Blocks.AIR.defaultBlockState();
        return state;
    }
    @Override protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level,
            BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.is(CropContent.WATERING_CANS)) return InteractionResult.PASS;
        return harvest(state, level, pos, player, stack, hit);
    }
    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return harvest(state, level, pos, player, ItemStack.EMPTY, hit);
    }
    static boolean canClientHarvest(BlockState state, CropState crop, CropTooltipInfo info) {
        if (state.getValue(WITHERED) || crop.dead() || info == null) return false;
        if (info.requiresSickle() || info.transforms() || crop.harvests() >= info.maxHarvests()) return false;
        return info.maturity() <= 0 || crop.stage() >= info.maturity();
    }

    public static List<BlockPos> harvestPositions(BlockPos center, Direction playerFacing, boolean hasBasket) {
        if (!hasBasket || playerFacing == null) {
            return List.of(center);
        }
        return switch (playerFacing.getAxis()) {
            case Z -> List.of(center, center.west(), center.east());
            case X -> List.of(center, center.north(), center.south());
            default -> List.of(center);
        };
    }

    private InteractionResult harvest(BlockState state, Level level, BlockPos pos, Player player, ItemStack held, BlockHitResult hit) {
        if (player.isShiftKeyDown() || !level.mayInteract(player, pos)
                || !player.mayUseItemAt(pos, hit.getDirection(), held)) return InteractionResult.PASS;
        if (!(level.getBlockEntity(pos) instanceof CropBlockEntity crop)) return InteractionResult.PASS;
        if (!(level instanceof ServerLevel server)) {
            return canClientHarvest(state, crop.crop(), CropTooltipSync.clientById(crop.crop().crop()))
                    ? InteractionResult.SUCCESS : InteractionResult.PASS;
        }
        boolean hasBasket = harvestfestival.core.BasketContract.hasBasket(player);
        boolean anyHarvested = false;
        for (BlockPos targetPos : harvestPositions(pos, player.getDirection(), hasBasket)) {
            if (!level.mayInteract(player, targetPos) || !player.mayUseItemAt(targetPos, hit.getDirection(), held)) {
                continue;
            }
            BlockState targetState = server.getBlockState(targetPos);
            if (!(targetState.getBlock() instanceof CropBlock)) {
                continue;
            }
            if (!(server.getBlockEntity(targetPos) instanceof CropBlockEntity targetCrop)) {
                continue;
            }
            var expected = targetCrop.crop();
            boolean harvested = harvestOnce(expected, CropDefinitions.INSTANCE.get(expected.crop()),
                    () -> Block.getDrops(targetState, server, targetPos, targetCrop),
                    next -> server.getBlockEntity(targetPos) == targetCrop && targetCrop.commitHarvest(expected, next,
                            () -> server.setBlock(targetPos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL)),
                    stack -> {
                        ItemStack remainder = harvestfestival.core.BasketContract.tryAutoStore(player, stack);
                        if (!remainder.isEmpty()) {
                            Block.popResource(server, targetPos, remainder);
                        }
                    });
            if (harvested) {
                anyHarvested = true;
            }
        }
        return anyHarvested ? InteractionResult.SUCCESS : InteractionResult.PASS;
    }
    public static boolean harvestOnce(CropState crop, CropDefinition definition, Supplier<List<ItemStack>> drops,
            Predicate<CropState> commit, Consumer<ItemStack> output) {
        if (!CropLifecycle.canHarvest(crop, definition) || definition.requiresTool()) return false;
        var items = drops.get().stream().filter(stack -> !stack.isEmpty()).toList();
        if (items.isEmpty() && definition.emptyHarvestPolicy() == CropDefinition.EmptyHarvestPolicy.PRESERVE) return false;
        if (!commit.test(CropLifecycle.afterHarvest(crop, definition))) return false;
        items.forEach(output);
        return true;
    }

    /** Breaking never retains a regrowing plant, even with a sickle or an empty loot result. */
    public static boolean breakOnce(CropState crop, CropDefinition definition, Supplier<List<ItemStack>> drops,
            BooleanSupplier remove, Consumer<ItemStack> output) {
        return breakOnce(crop, definition, ItemStack.EMPTY, drops, remove, output);
    }
    public static boolean breakOnce(CropState crop, CropDefinition definition, ItemStack tool, Supplier<List<ItemStack>> drops,
            BooleanSupplier remove, Consumer<ItemStack> output) {
        var items = CropLifecycle.canHarvest(crop, definition) && definition.acceptsTool(tool) ? drops.get() : List.<ItemStack>of();
        if (!remove.getAsBoolean()) return false;
        items.stream().filter(stack -> !stack.isEmpty()).forEach(output);
        return true;
    }

    @Override public boolean onDestroyedByPlayer(BlockState state, Level level, BlockPos pos, Player player,
            ItemStack tool, boolean willHarvest, FluidState fluid) {
        if (level instanceof ServerLevel server)
            return SickleContract.creativeBreak(server, pos, player, tool,
                    () -> removeByPlayer(state, level, pos, player, tool, willHarvest, fluid));
        return removeByPlayer(state, level, pos, player, tool, willHarvest, fluid);
    }
    private boolean removeByPlayer(BlockState state, Level level, BlockPos pos, Player player,
            ItemStack tool, boolean willHarvest, FluidState fluid) {
        // Legacy single-harvest crops keep their existing vanilla drop path.
        if (level instanceof ServerLevel server && level.getBlockEntity(pos) instanceof CropBlockEntity crop) {
            if (!CropPair.permitted(server, pos, player, tool)) return false;
            var expected = crop.crop();
            var definition = CropDefinitions.INSTANCE.get(expected.crop());
            if (definition != null && (definition.regrowStage() > 0 || definition.requiresTool() || definition.harvestOnPlayerBreak())) {
                return breakOnce(expected, definition, tool, () -> Block.getDrops(state, server, pos, crop, player, tool),
                        () -> server.getBlockEntity(pos) == crop && crop.commitHarvest(expected, null,
                                () -> server.removeBlock(pos, false)),
                        stack -> Block.popResource(server, pos, stack));
            }
        }
        return super.onDestroyedByPlayer(state, level, pos, player, tool, willHarvest, fluid);
    }
    @Override protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean moved) {
        if (level.getBlockState(pos.above()).is(CropContent.CROP_TOP.get())) level.removeBlock(pos.above(), false);
    }
    @Override protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block,
            net.minecraft.world.level.redstone.Orientation orientation, boolean moved) {
        if (level instanceof ServerLevel && level.getBlockEntity(pos) instanceof CropBlockEntity crop) {
            var definition = CropDefinitions.INSTANCE.get(crop.crop().crop());
            if (definition != null && definition.form().transforms()) crop.setCrop(crop.crop());
        }
    }
    @Override public void playerDestroy(Level level, Player player, BlockPos pos, BlockState state, BlockEntity entity, ItemStack tool) {
        // Original mature grass harvest returns false after its own removal: no vanilla exhaustion pass.
        if (state.getValue(APPEARANCE) >= 101 && !state.getValue(WITHERED) && tool.is(HfTags.SICKLES)) return;
        super.playerDestroy(level, player, pos, state, entity, tool);
    }
    @Override protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(WITHERED) || TreeDefinitions.INSTANCE.settings().daily()) return;
        int lightAbove = level.getMaxLocalRawBrightness(pos.above());
        if (lightAbove < 9 || random.nextInt(20) != 0) return;
        if (!(level.getBlockEntity(pos) instanceof CropBlockEntity entity)) return;
        CropState crop = entity.crop();
        CropDefinition definition = CropDefinitions.INSTANCE.get(crop.crop());
        Season season = CropDailyUpdates.seasonForDimension(level.dimension(), SeasonService.get().getSeason(level.getServer()));
        boolean greenhouse = Greenhouse.isProtected(level, pos, season);
        if (!CropLifecycle.canRandomGrow(crop, definition, season, lightAbove, false, 0, greenhouse)) return;
        CropState next = CropLifecycle.advanceOneStage(crop, definition);
        if (next != null) CropGrowth.advance(level, entity, definition, next);
    }

    static boolean canClientBonemealSeason(Season season, java.util.Collection<Season> allowedSeasons, boolean greenhouse) {
        return season != null && (greenhouse || allowedSeasons.contains(season));
    }

    static boolean canPlaceOrKeepTop(LevelReader level, BlockPos above) {
        if (level.isOutsideBuildHeight(above)) return false;
        if (level instanceof Level world && !world.isInWorldBounds(above)) return false;
        if (level instanceof ServerLevel server && !server.hasChunkAt(above)) return false;
        BlockState existing = level.getBlockState(above);
        return existing.isAir() || existing.is(CropContent.CROP_TOP.get());
    }

    @Override public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state) {
        if (state.getValue(WITHERED)) return false;
        if (!(level.getBlockEntity(pos) instanceof CropBlockEntity entity)) return false;
        CropState crop = entity.crop();
        if (crop.dead()) return false;
        if (level instanceof Level world && world.isClientSide()) {
            var sync = OrchardSync.client();
            if (!sync.bonemeal()) return false;
            var info = CropTooltipSync.clientById(crop.crop());
            if (info == null) return false;
            if (info.maturity() > 0 && crop.stage() >= info.maturity()) return false;
            if (sync.seasonalBonemeal()) {
                var season = SeasonService.get().getAgriculturalSeason(world).orElse(null);
                boolean greenhouse = Greenhouse.isProtected(world, pos, season);
                if (!canClientBonemealSeason(season, info.seasons(), greenhouse)) return false;
            }
            return info.doubleFrom() <= 0 || crop.stage() + 1 < info.doubleFrom()
                    || canPlaceOrKeepTop(level, pos.above());
        }
        if (level instanceof ServerLevel server) {
            var definition = CropDefinitions.INSTANCE.get(crop.crop());
            var settings = TreeDefinitions.INSTANCE.settings();
            var season = CropDailyUpdates.seasonForDimension(server.dimension(),
                    SeasonService.get().getSeason(server.getServer()));
            boolean greenhouse = Greenhouse.isProtected(server, pos, season);
            if (!CropLifecycle.canBonemeal(crop, definition, season, state.getValue(WITHERED),
                    settings.bonemeal(), settings.seasonalBonemeal(), greenhouse)) {
                return false;
            }
            return !definition.form().doubled() || crop.stage() + 1 < definition.form().doubleFrom()
                    || canPlaceOrKeepTop(server, pos.above());
        }
        return false;
    }

    @Override public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state) {
        return true;
    }

    @Override public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state) {
        if (state.getValue(WITHERED)) return;
        if (!(level.getBlockEntity(pos) instanceof CropBlockEntity entity)) return;
        CropState crop = entity.crop();
        CropDefinition definition = CropDefinitions.INSTANCE.get(crop.crop());
        OrchardSettings settings = TreeDefinitions.INSTANCE.settings();
        Season season = CropDailyUpdates.seasonForDimension(level.dimension(),
                SeasonService.get().getSeason(level.getServer()));
        boolean greenhouse = Greenhouse.isProtected(level, pos, season);
        if (!CropLifecycle.canBonemeal(crop, definition, season, state.getValue(WITHERED),
                settings.bonemeal(), settings.seasonalBonemeal(), greenhouse)) {
            return;
        }
        CropState next = CropLifecycle.advanceOneStage(crop, definition);
        if (next != null) CropGrowth.advance(level, entity, definition, next);
    }

    @Override protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        if (!(params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof CropBlockEntity crop)) return List.of();
        var definition = CropDefinitions.INSTANCE.get(crop.crop().crop());
        if (!CropLifecycle.canHarvest(crop.crop(), definition)) return List.of();
        var tool = params.getOptionalParameter(LootContextParams.TOOL);
        if (!definition.acceptsTool(tool == null ? ItemStack.EMPTY : tool)) return List.of();
        var loot = params.withParameter(LootContextParams.BLOCK_STATE, state).create(LootContextParamSets.BLOCK);
        return params.getLevel().getServer().reloadableRegistries()
                .getLootTable(ResourceKey.create(Registries.LOOT_TABLE, definition.harvestLoot())).getRandomItems(loot);
    }
}
