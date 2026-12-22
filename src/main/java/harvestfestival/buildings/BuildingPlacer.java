package harvestfestival.buildings;

import harvestfestival.core.HfCore;
import harvestfestival.npcs.HfNpcEntity;
import harvestfestival.npcs.NpcDefinition;
import harvestfestival.npcs.NpcRegistry;
import harvestfestival.npcs.NpcSchedule;
import harvestfestival.npcs.NpcTownRespawn;
import harvestfestival.town.Town;
import harvestfestival.town.TownAnchor;
import harvestfestival.town.TownSavedData;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.decoration.painting.Painting;
import net.minecraft.world.entity.decoration.painting.PaintingVariant;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;

/** Unified block/entity placement, progressive stepping, anchor binding, and inhabitant spawning. */
public final class BuildingPlacer {
    public static final Identifier CARPENTER_ID =
            Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "carpenter");
    public static final Identifier YULIF_ID =
            Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "yulif");

    private static final int MAX_SKIP_PER_STEP = 64;

    private static final List<Block> POTTED_PLANTS = List.of(
            Blocks.POTTED_POPPY,
            Blocks.POTTED_DANDELION,
            Blocks.POTTED_OAK_SAPLING,
            Blocks.POTTED_SPRUCE_SAPLING,
            Blocks.POTTED_BIRCH_SAPLING,
            Blocks.POTTED_JUNGLE_SAPLING,
            Blocks.POTTED_RED_MUSHROOM,
            Blocks.POTTED_BROWN_MUSHROOM,
            Blocks.POTTED_CACTUS,
            Blocks.POTTED_DEAD_BUSH,
            Blocks.POTTED_FERN,
            Blocks.POTTED_ACACIA_SAPLING,
            Blocks.POTTED_DARK_OAK_SAPLING
    );

    public record SpawnTarget(BlockPos pos, Optional<Direction> facing) {}

    public record StepResult(BuildingConstructionJob nextJob, boolean placedSomething, boolean finished) {}

    private BuildingPlacer() {}

    public static boolean placeFoundationBlock(
            ServerLevel level, BlockPos pos, BlockState state, boolean playEffect) {
        if (!level.isLoaded(pos) || !level.isInWorldBounds(pos)) {
            return false;
        }
        BlockState existing = level.getBlockState(pos);
        if (existing.is(BuildingContent.PROTECTED_BLOCKS) || existing.getDestroySpeed(level, pos) < 0.0F) {
            return false;
        }
        if (existing.equals(state)) {
            return false;
        }
        if (playEffect) {
            level.levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, pos, Block.getId(state));
        }
        return level.setBlock(pos, state, Block.UPDATE_CLIENTS);
    }

    public static boolean placeTemplateBlock(
            ServerLevel level,
            BlockPos origin,
            Rotation rotation,
            BuildingTemplate.BlockEntry entry,
            boolean playEffect) {
        BlockPos worldPos = BuildingTemplate.transformPos(origin, entry.pos(), rotation);
        if (!level.isLoaded(worldPos) || !level.isInWorldBounds(worldPos)) {
            return false;
        }
        BlockState existing = level.getBlockState(worldPos);
        if (existing.is(BuildingContent.PROTECTED_BLOCKS) || existing.getDestroySpeed(level, worldPos) < 0.0F) {
            return false;
        }
        RandomSource random = level.getRandom();
        BlockState targetState;
        if (entry.randomCobweb() && random.nextInt(3) != 0) {
            targetState = Blocks.AIR.defaultBlockState();
        } else if (entry.randomFlowerPot()) {
            targetState = POTTED_PLANTS.get(random.nextInt(POTTED_PLANTS.size())).defaultBlockState();
        } else {
            targetState = BuildingTemplate.transformState(entry.state(), rotation);
        }

        boolean hasMetadata = !entry.signLines().isEmpty() || entry.lootTable().isPresent();
        if (existing.equals(targetState) && !hasMetadata && !entry.randomFlowerPot() && !entry.randomCobweb()) {
            return false;
        }
        if (playEffect && !targetState.isAir()) {
            level.levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, worldPos, Block.getId(targetState));
        }
        boolean changed = level.setBlock(worldPos, targetState, Block.UPDATE_CLIENTS);
        if (!targetState.isAir()) {
            applyBlockEntityData(level, worldPos, entry, random);
        }
        return changed || hasMetadata;
    }

    public static void applyBlockEntityData(
            ServerLevel level, BlockPos worldPos, BuildingTemplate.BlockEntry entry, RandomSource random) {
        if (!entry.signLines().isEmpty() && level.getBlockEntity(worldPos) instanceof SignBlockEntity sign) {
            List<String> lines = entry.signLines();
            sign.updateText(text -> {
                var updated = text;
                for (int i = 0; i < 4; i++) {
                    String line = i < lines.size() ? lines.get(i) : "";
                    Component component = line.isBlank() ? Component.empty() : Component.translatable(line);
                    updated = updated.setMessage(i, component);
                }
                return updated;
            }, true);
        }
        if (entry.lootTable().isPresent()
                && level.getBlockEntity(worldPos) instanceof RandomizableContainerBlockEntity container) {
            container.setLootTable(ResourceKey.create(Registries.LOOT_TABLE, entry.lootTable().get()));
            container.setLootTableSeed(random.nextLong());
        }
    }

    public static boolean spawnDecorationEntity(
            ServerLevel level,
            BlockPos origin,
            Rotation rotation,
            BuildingTemplate.DecorationEntityEntry entry) {
        BlockPos worldPos = BuildingTemplate.transformPos(origin, entry.pos(), rotation);
        if (!level.isLoaded(worldPos)) {
            return false;
        }
        Direction facing = BuildingTemplate.transformFacing(entry.facing(), rotation);
        if (BuildingTemplate.DecorationEntityEntry.KIND_ITEM_FRAME.equals(entry.kind())) {
            ItemFrame frame = new ItemFrame(level, worldPos, facing);
            ItemStack displayStack = ItemStack.EMPTY;
            if (entry.lootTable().isPresent() && level.getServer() != null) {
                ResourceKey<LootTable> lootKey = ResourceKey.create(Registries.LOOT_TABLE, entry.lootTable().get());
                LootTable table = level.getServer().reloadableRegistries().getLootTable(lootKey);
                if (table != LootTable.EMPTY) {
                    LootParams params = new LootParams.Builder(level).create(LootContextParamSets.EMPTY);
                    for (ItemStack rolled : table.getRandomItems(params, level.getRandom())) {
                        if (!rolled.isEmpty()) {
                            displayStack = rolled;
                            break;
                        }
                    }
                }
            }
            if (displayStack.isEmpty() && entry.item().isPresent()) {
                Item item = BuiltInRegistries.ITEM.getValue(entry.item().get());
                if (item != net.minecraft.world.item.Items.AIR) {
                    displayStack = new ItemStack(item);
                }
            }
            if (!displayStack.isEmpty()) {
                frame.setItem(displayStack, false);
            }
            frame.setRotation(entry.rotation());
            return level.addFreshEntity(frame);
        }
        if (BuildingTemplate.DecorationEntityEntry.KIND_PAINTING.equals(entry.kind())) {
            if (entry.paintingVariant().isEmpty()) {
                return false;
            }
            var lookup = level.registryAccess().lookupOrThrow(Registries.PAINTING_VARIANT);
            ResourceKey<PaintingVariant> key = ResourceKey.create(Registries.PAINTING_VARIANT, entry.paintingVariant().get());
            Optional<Holder.Reference<PaintingVariant>> variant = lookup.get(key);
            if (variant.isEmpty()) {
                return false;
            }
            Painting painting = new Painting(level, worldPos, facing, variant.get());
            return level.addFreshEntity(painting);
        }
        return false;
    }

    /** Executes one progressive construction step, skipping up to MAX_SKIP_PER_STEP already-matching blocks. */
    public static StepResult stepConstruction(
            ServerLevel level, BuildingConstructionJob job, BuildingDefinition def) {
        List<BuildingTemplate.BlockEntry> buildBlocks = def.template().blocksForStage(BuildingStage.BUILD);
        List<BuildingTemplate.BlockEntry> decorateBlocks = def.template().blocksForStage(BuildingStage.DECORATE);
        List<BuildingTemplate.DecorationEntityEntry> entities = def.template().entities();

        BuildingConstructionJob current = job.normalize(def);
        int skipped = 0;
        while (!current.isFinished() && skipped < MAX_SKIP_PER_STEP) {
            switch (current.phase()) {
                case FOUNDATION -> {
                    BlockPos target = current.foundationPositions().get(current.stepIndex());
                    if (!level.isLoaded(target)) {
                        return new StepResult(current, false, false);
                    }
                    boolean placed = placeFoundationBlock(level, target, def.foundationBlock(), true);
                    current = current.advance(buildBlocks.size(), decorateBlocks.size(), entities.size());
                    if (placed) {
                        return new StepResult(current, true, current.isFinished());
                    }
                    skipped++;
                }
                case BUILD -> {
                    BuildingTemplate.BlockEntry entry = buildBlocks.get(current.stepIndex());
                    BlockPos target = BuildingTemplate.transformPos(current.origin(), entry.pos(), current.rotation());
                    if (!level.isLoaded(target)) {
                        return new StepResult(current, false, false);
                    }
                    boolean placed = placeTemplateBlock(level, current.origin(), current.rotation(), entry, true);
                    current = current.advance(buildBlocks.size(), decorateBlocks.size(), entities.size());
                    if (placed) {
                        return new StepResult(current, true, current.isFinished());
                    }
                    skipped++;
                }
                case DECORATE -> {
                    BuildingTemplate.BlockEntry entry = decorateBlocks.get(current.stepIndex());
                    BlockPos target = BuildingTemplate.transformPos(current.origin(), entry.pos(), current.rotation());
                    if (!level.isLoaded(target)) {
                        return new StepResult(current, false, false);
                    }
                    boolean placed = placeTemplateBlock(level, current.origin(), current.rotation(), entry, true);
                    current = current.advance(buildBlocks.size(), decorateBlocks.size(), entities.size());
                    if (placed) {
                        return new StepResult(current, true, current.isFinished());
                    }
                    skipped++;
                }
                case ENTITIES -> {
                    BuildingTemplate.DecorationEntityEntry entry = entities.get(current.stepIndex());
                    BlockPos target = BuildingTemplate.transformPos(current.origin(), entry.pos(), current.rotation());
                    if (!level.isLoaded(target)) {
                        return new StepResult(current, false, false);
                    }
                    spawnDecorationEntity(level, current.origin(), current.rotation(), entry);
                    current = current.advance(buildBlocks.size(), decorateBlocks.size(), entities.size());
                    return new StepResult(current, true, current.isFinished());
                }
                case MOVE_IN -> {
                    BuildingConstructionJob moveInJob = current;
                    TownSavedData townData = TownSavedData.get(level);
                    townData.findById(moveInJob.townId()).ifPresent(town -> {
                        bindAnchorsAndInhabitants(level, townData, town, def, moveInJob.origin(), moveInJob.rotation());
                        townData.setBuildingBuilt(town.id(), def.id(), moveInJob.origin(), true);
                    });
                    BuildingSync.broadcastTowns(level);
                    current = moveInJob.advance(buildBlocks.size(), decorateBlocks.size(), entities.size());
                    return new StepResult(current, true, true);
                }
                case FINISHED -> {
                    return new StepResult(current, false, true);
                }
            }
        }
        return new StepResult(current, false, current.isFinished());
    }

    /** Writes all rotated building anchors into the town and ensures/spawns its inhabitants. */
    public static void bindAnchorsAndInhabitants(
            ServerLevel level,
            TownSavedData townData,
            Town town,
            BuildingDefinition definition,
            BlockPos origin,
            Rotation rotation) {
        if (CARPENTER_ID.equals(definition.id())) {
            townData.setCenter(town.id(), origin);
        }
        Map<String, TownAnchor> resolvedAnchors = definition.template().resolveAnchors(origin, rotation);
        for (var entry : resolvedAnchors.entrySet()) {
            TownAnchor anchor = entry.getValue();
            townData.setAnchor(town.id(), entry.getKey(), anchor.pos(), anchor.facing());
        }

        Set<Identifier> inhabitants = new LinkedHashSet<>(definition.inhabitants());
        for (BuildingTemplate.AnchorEntry anchor : definition.template().anchors()) {
            anchor.npcId().ifPresent(inhabitants::add);
        }

        Town refreshed = townData.findById(town.id()).orElse(town);
        for (Identifier npcId : inhabitants) {
            if (HfNpcEntity.isInvulnerableNpc(npcId)) {
                continue;
            }
            Optional<HfNpcEntity> existing = NpcTownRespawn.findLivingInhabitant(level, refreshed, npcId);
            if (existing.isPresent()) {
                townData.registerInhabitant(refreshed.id(), npcId, existing.get().getUUID());
                continue;
            }
            Optional<String> scheduleDefault = NpcRegistry.INSTANCE.get(npcId)
                    .flatMap(NpcDefinition::schedule)
                    .flatMap(NpcSchedule::defaultTarget)
                    .map(NpcSchedule.Target::location);
            SpawnTarget spawnTarget = resolveInhabitantSpawnAnchor(
                    definition, resolvedAnchors, npcId, scheduleDefault, origin, rotation);
            NpcTownRespawn.spawnInhabitantAt(
                    level, townData, refreshed, npcId, spawnTarget.pos(), spawnTarget.facing());
            refreshed = townData.findById(town.id()).orElse(refreshed);
        }
    }

    /** Spawns Yulif near the construction site if he is not already alive in town and not awaiting morning respawn. */
    public static Optional<HfNpcEntity> ensureBuilderPresent(
            ServerLevel level, TownSavedData townData, Town town, BlockPos nearPos) {
        Optional<HfNpcEntity> existing = NpcTownRespawn.findLivingInhabitant(level, town, YULIF_ID);
        if (existing.isPresent()) {
            return existing;
        }
        if (town.hasInhabitant(YULIF_ID) && town.inhabitantUuid(YULIF_ID).isEmpty()) {
            return Optional.empty();
        }
        BlockPos spawnBase = nearPos != null ? nearPos.above() : town.center().above();
        return NpcTownRespawn.spawnInhabitantAt(
                level, townData, town, YULIF_ID, spawnBase, Optional.empty());
    }

    /**
     * Pure spawn anchor resolution order:
     * 1. Template anchor tagged with this NPC's ID;
     * 2. NPC's schedule default location present in this building's anchors;
     * 3. Building's entrance anchor;
     * 4. One block above building origin.
     */
    public static SpawnTarget resolveInhabitantSpawnAnchor(
            BuildingDefinition definition,
            Map<String, TownAnchor> resolvedAnchors,
            Identifier npcId,
            Optional<String> scheduleDefaultLocation,
            BlockPos origin,
            Rotation rotation) {
        for (BuildingTemplate.AnchorEntry entry : definition.template().anchors()) {
            if (entry.npcId().filter(npcId::equals).isPresent()) {
                TownAnchor anchor = resolvedAnchors.get(entry.name());
                if (anchor != null) {
                    return new SpawnTarget(anchor.pos(), Optional.of(anchor.facing()));
                }
                return new SpawnTarget(
                        BuildingTemplate.transformPos(origin, entry.pos(), rotation),
                        Optional.of(BuildingTemplate.transformFacing(entry.facing(), rotation)));
            }
        }
        if (scheduleDefaultLocation != null && scheduleDefaultLocation.isPresent()) {
            TownAnchor anchor = resolvedAnchors.get(Town.normalizeLocation(scheduleDefaultLocation.get()));
            if (anchor != null) {
                return new SpawnTarget(anchor.pos(), Optional.of(anchor.facing()));
            }
        }
        if (definition.entranceAnchor().isPresent()) {
            TownAnchor entrance = resolvedAnchors.get(definition.entranceAnchor().get());
            if (entrance != null) {
                return new SpawnTarget(entrance.pos(), Optional.of(entrance.facing()));
            }
        }
        return new SpawnTarget(origin.above(), Optional.empty());
    }
}
