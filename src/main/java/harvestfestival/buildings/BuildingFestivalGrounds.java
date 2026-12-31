package harvestfestival.buildings;

import harvestfestival.calendar.FestivalChangedEvent;
import harvestfestival.calendar.FestivalData;
import harvestfestival.calendar.FestivalDefinition;
import harvestfestival.calendar.FestivalRegistry;
import harvestfestival.core.HfCore;
import harvestfestival.town.Town;
import harvestfestival.town.TownBuildingRecord;
import harvestfestival.town.TownSavedData;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.decoration.painting.Painting;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;

/** Manages data-driven festival ground overlays (port of BuildingFestival). */
public final class BuildingFestivalGrounds {
    public static final Identifier FESTIVALS_BUILDING_ID =
            Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "festivals");

    public record RemovalStep(BlockPos worldPos, BlockState replacementState) {}

    private BuildingFestivalGrounds() {}

    /** Resolves which overlay ID applies for the given active festival, falling back to {@code none}. */
    public static Identifier resolveOverlayId(
            Optional<FestivalDefinition> festival,
            Function<Identifier, Optional<FestivalOverlayDefinition>> overlayLookup) {
        if (festival != null && festival.isPresent()) {
            FestivalDefinition def = festival.get();
            if (def.affectsFestivalGrounds() && overlayLookup.apply(def.id()).isPresent()) {
                return def.id();
            }
        }
        return FestivalOverlayRegistry.NONE_ID;
    }

    /**
     * Pure planner for removing a festival overlay in reverse order (DECORATE then BUILD).
     * When {@code baseTemplate} contains a block at the same local position, that rotated base state is
     * restored instead of clearing the position to air.
     */
    public static List<RemovalStep> collectOverlayRemovalPlan(
            BuildingTemplate overlay,
            Optional<BuildingTemplate> baseTemplate,
            BlockPos origin,
            Rotation rotation) {
        Map<BlockPos, BlockState> baseByLocalPos = new LinkedHashMap<>();
        if (baseTemplate != null && baseTemplate.isPresent()) {
            for (BuildingTemplate.BlockEntry baseEntry : baseTemplate.get().blocks()) {
                baseByLocalPos.put(baseEntry.pos(), baseEntry.state());
            }
        }
        Map<BlockPos, RemovalStep> steps = new LinkedHashMap<>();
        for (BuildingStage stage : List.of(BuildingStage.DECORATE, BuildingStage.BUILD)) {
            List<BuildingTemplate.BlockEntry> stageBlocks = overlay.blocksForStage(stage);
            for (int i = stageBlocks.size() - 1; i >= 0; i--) {
                BuildingTemplate.BlockEntry entry = stageBlocks.get(i);
                BlockPos worldPos = BuildingTemplate.transformPos(origin, entry.pos(), rotation);
                if (steps.containsKey(worldPos)) {
                    continue;
                }
                BlockState baseState = baseByLocalPos.get(entry.pos());
                BlockState replacement = baseState != null
                        ? BuildingTemplate.transformState(baseState, rotation)
                        : Blocks.AIR.defaultBlockState();
                steps.put(worldPos, new RemovalStep(worldPos, replacement));
            }
        }
        return List.copyOf(steps.values());
    }

    /** Applies the overlay matching the currently active festival at {@code origin} (or {@code none}) onto a built park. */
    public static void applyActiveOverlay(ServerLevel level, BlockPos origin, Rotation rotation) {
        if (level == null || origin == null) {
            return;
        }
        Optional<FestivalDefinition> active = FestivalData.getActiveAt(level, origin);
        Identifier overlayId = resolveOverlayId(active, FestivalOverlayRegistry.INSTANCE::get);
        FestivalOverlayRegistry.INSTANCE.get(overlayId)
                .ifPresent(overlay -> placeOverlayInWorld(level, overlay.template(), origin, rotation));
    }

    /** Removes the currently active overlay from a park prior to demolishing the park itself. */
    public static void removeActiveOverlayForDemolition(ServerLevel level, TownBuildingRecord record) {
        if (level == null || record == null || !record.built()) {
            return;
        }
        Optional<FestivalDefinition> active = FestivalData.getActiveAt(level, record.origin());
        Identifier overlayId = resolveOverlayId(active, FestivalOverlayRegistry.INSTANCE::get);
        FestivalOverlayRegistry.INSTANCE.get(overlayId).ifPresent(overlay ->
                removeOverlayFromWorld(level, overlay.template(), Optional.empty(), record.origin(), record.rotation()));
    }

    /** Swaps the festival overlay only on built festival grounds belonging to {@code town}. */
    public static void swapTownFestivalOverlay(
            ServerLevel level,
            Town town,
            Optional<FestivalDefinition> previous,
            Optional<FestivalDefinition> current) {
        if (level == null || town == null) {
            return;
        }
        Identifier oldId = resolveOverlayId(previous, FestivalOverlayRegistry.INSTANCE::get);
        Identifier newId = resolveOverlayId(current, FestivalOverlayRegistry.INSTANCE::get);
        if (oldId.equals(newId)) {
            return;
        }
        Optional<FestivalOverlayDefinition> oldOverlay = FestivalOverlayRegistry.INSTANCE.get(oldId);
        Optional<FestivalOverlayDefinition> newOverlay = FestivalOverlayRegistry.INSTANCE.get(newId);
        Optional<BuildingTemplate> baseTemplate = BuildingRegistry.INSTANCE.get(FESTIVALS_BUILDING_ID)
                .map(BuildingDefinition::template);
        for (TownBuildingRecord record : town.buildings(FESTIVALS_BUILDING_ID)) {
            if (!record.built()) {
                continue;
            }
            oldOverlay.ifPresent(overlay -> removeOverlayFromWorld(
                    level, overlay.template(), baseTemplate, record.origin(), record.rotation()));
            newOverlay.ifPresent(overlay -> placeOverlayInWorld(
                    level, overlay.template(), record.origin(), record.rotation()));
        }
    }

    /** Swaps overlays on all built festival grounds in the level when the active festival changes. */
    public static void swapFestivalOverlays(
            ServerLevel level,
            Optional<FestivalDefinition> previous,
            Optional<FestivalDefinition> current) {
        if (level == null) {
            return;
        }
        Identifier oldId = resolveOverlayId(previous, FestivalOverlayRegistry.INSTANCE::get);
        Identifier newId = resolveOverlayId(current, FestivalOverlayRegistry.INSTANCE::get);
        if (oldId.equals(newId)) {
            return;
        }
        TownSavedData townData = TownSavedData.get(level);
        for (Town town : townData.all()) {
            swapTownFestivalOverlay(level, town, previous, current);
        }
    }

    public static void onFestivalChanged(FestivalChangedEvent event) {
        if (event.getServer() == null) {
            return;
        }
        ServerLevel overworld = event.getServer().overworld();
        if (overworld == null) {
            return;
        }
        TownSavedData townData = TownSavedData.get(overworld);
        for (Town town : townData.all()) {
            Optional<FestivalDefinition> townActive = townData.getFestivalData(town.id())
                    .activeFestival()
                    .flatMap(FestivalRegistry.INSTANCE::get);
            Optional<FestivalDefinition> prevForTown = event.getPreviousFestival().isPresent()
                    ? event.getPreviousFestival()
                    : townActive;
            Optional<FestivalDefinition> currForTown = event.getCurrentFestival().isPresent()
                    ? event.getCurrentFestival()
                    : townActive;
            swapTownFestivalOverlay(overworld, town, prevForTown, currForTown);
        }
    }

    private static void placeOverlayInWorld(
            ServerLevel level, BuildingTemplate overlay, BlockPos origin, Rotation rotation) {
        for (BuildingStage stage : List.of(BuildingStage.BUILD, BuildingStage.DECORATE)) {
            for (BuildingTemplate.BlockEntry entry : overlay.blocksForStage(stage)) {
                BuildingPlacer.placeTemplateBlock(level, origin, rotation, entry, false);
            }
        }
        for (BuildingTemplate.DecorationEntityEntry entry : overlay.entities()) {
            BuildingPlacer.spawnDecorationEntity(level, origin, rotation, entry);
        }
    }

    private static void removeOverlayFromWorld(
            ServerLevel level,
            BuildingTemplate overlay,
            Optional<BuildingTemplate> baseTemplate,
            BlockPos origin,
            Rotation rotation) {
        BoundingBox bounds = overlay.worldBounds(origin, rotation);
        AABB box = new AABB(
                bounds.minX(), bounds.minY(), bounds.minZ(),
                bounds.maxX() + 1.0D, bounds.maxY() + 1.0D, bounds.maxZ() + 1.0D).inflate(0.5D);
        for (ItemFrame frame : level.getEntitiesOfClass(ItemFrame.class, box)) {
            frame.setItem(ItemStack.EMPTY, false);
            frame.discard();
        }
        for (Painting painting : level.getEntitiesOfClass(Painting.class, box)) {
            painting.discard();
        }

        for (RemovalStep step : collectOverlayRemovalPlan(overlay, baseTemplate, origin, rotation)) {
            BlockPos pos = step.worldPos();
            if (!level.isLoaded(pos) || !level.isInWorldBounds(pos)) {
                continue;
            }
            BlockState existing = level.getBlockState(pos);
            if (existing.is(BuildingContent.PROTECTED_BLOCKS) || existing.getDestroySpeed(level, pos) < 0.0F) {
                continue;
            }
            if (level.getBlockEntity(pos) instanceof Container container) {
                container.clearContent();
            }
            if (!existing.equals(step.replacementState())) {
                level.setBlock(pos, step.replacementState(), Block.UPDATE_CLIENTS);
            }
        }
    }
}
