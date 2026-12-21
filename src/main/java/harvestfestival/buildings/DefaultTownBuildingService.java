package harvestfestival.buildings;

import harvestfestival.town.Town;
import harvestfestival.town.TownBuildingRecord;
import harvestfestival.town.TownSavedData;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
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
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

final class DefaultTownBuildingService implements TownBuildingService {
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

    @Override
    public Optional<BuildingDefinition> getDefinition(Identifier buildingId) {
        return BuildingRegistry.INSTANCE.resolve(buildingId);
    }

    @Override
    public Collection<BuildingDefinition> allDefinitions() {
        return BuildingRegistry.INSTANCE.all();
    }

    @Override
    public BuildingPlacementValidator.ValidationResult validatePlacement(
            ServerLevel level, Identifier buildingId, BlockPos origin, Rotation rotation) {
        Optional<BuildingDefinition> defOpt = BuildingRegistry.INSTANCE.resolve(buildingId);
        BuildingTerrainView terrain = BuildingTerrainView.forLevel(level);
        TownSavedData townData = TownSavedData.get(level);
        return BuildingPlacementValidator.validate(
                defOpt,
                level.dimension(),
                origin,
                rotation == null ? Rotation.NONE : rotation,
                terrain,
                townData.all(),
                BuildingRegistry.INSTANCE::get);
    }

    @Override
    public PlacementResult placeInstant(
            ServerLevel level, Identifier buildingId, BlockPos origin, Rotation rotation) {
        Rotation effectiveRotation = rotation == null ? Rotation.NONE : rotation;
        Optional<BuildingDefinition> defOpt = BuildingRegistry.INSTANCE.resolve(buildingId);
        BuildingTerrainView terrain = BuildingTerrainView.forLevel(level);
        TownSavedData townData = TownSavedData.get(level);

        BuildingPlacementValidator.ValidationResult validation = BuildingPlacementValidator.validate(
                defOpt,
                level.dimension(),
                origin,
                effectiveRotation,
                terrain,
                townData.all(),
                BuildingRegistry.INSTANCE::get);
        if (!validation.isValid() || defOpt.isEmpty()) {
            return new PlacementResult(false, validation.errors(), Optional.empty(), Optional.empty(), 0, 0, 0);
        }

        BuildingDefinition definition = defOpt.get();
        BuildingFoundation.FoundationPlan foundation =
                BuildingFoundation.compute(definition, origin, effectiveRotation, terrain);
        int foundationPlaced = 0;
        for (BlockPos foundationPos : foundation.positions()) {
            if (level.setBlock(foundationPos, foundation.block(), Block.UPDATE_CLIENTS)) {
                foundationPlaced++;
            }
        }

        int blocksPlaced = 0;
        RandomSource random = level.getRandom();
        for (BuildingStage stage : List.of(BuildingStage.BUILD, BuildingStage.DECORATE)) {
            for (BuildingTemplate.BlockEntry entry : definition.template().blocksForStage(stage)) {
                BlockPos worldPos = BuildingTemplate.transformPos(origin, entry.pos(), effectiveRotation);
                BlockState state = entry.randomFlowerPot()
                        ? POTTED_PLANTS.get(random.nextInt(POTTED_PLANTS.size())).defaultBlockState()
                        : BuildingTemplate.transformState(entry.state(), effectiveRotation);
                if (level.setBlock(worldPos, state, Block.UPDATE_CLIENTS)) {
                    blocksPlaced++;
                }
                applyBlockEntityData(level, worldPos, entry, random);
            }
        }

        int entitiesPlaced = 0;
        for (BuildingTemplate.DecorationEntityEntry entry : definition.template().entities()) {
            if (spawnDecorationEntity(level, origin, effectiveRotation, entry)) {
                entitiesPlaced++;
            }
        }

        Town town = townData.getOrCreateTown(origin);
        TownBuildingRecord record = new TownBuildingRecord(definition.id(), origin, effectiveRotation, true);
        townData.addBuilding(town.id(), record);

        return new PlacementResult(
                true,
                List.of(),
                Optional.of(town.id()),
                Optional.of(record),
                blocksPlaced,
                foundationPlaced,
                entitiesPlaced);
    }

    private static void applyBlockEntityData(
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

    private static boolean spawnDecorationEntity(
            ServerLevel level,
            BlockPos origin,
            Rotation rotation,
            BuildingTemplate.DecorationEntityEntry entry) {
        BlockPos worldPos = BuildingTemplate.transformPos(origin, entry.pos(), rotation);
        Direction facing = BuildingTemplate.transformFacing(entry.facing(), rotation);
        if (BuildingTemplate.DecorationEntityEntry.KIND_ITEM_FRAME.equals(entry.kind())) {
            ItemFrame frame = new ItemFrame(level, worldPos, facing);
            if (entry.item().isPresent()) {
                Item item = BuiltInRegistries.ITEM.getValue(entry.item().get());
                if (item != net.minecraft.world.item.Items.AIR) {
                    frame.setItem(new ItemStack(item), false);
                }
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

    @Override
    public List<TownBuildingRecord> getTownBuildings(ServerLevel level, BlockPos pos) {
        return TownSavedData.get(level).findClosest(pos).map(Town::buildings).orElse(List.of());
    }

    @Override
    public boolean hasBuilding(ServerLevel level, BlockPos pos, Identifier buildingId) {
        return TownSavedData.get(level).findClosest(pos)
                .map(town -> town.hasBuilding(buildingId))
                .orElse(false);
    }
}
