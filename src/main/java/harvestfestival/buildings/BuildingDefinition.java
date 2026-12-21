package harvestfestival.buildings;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import harvestfestival.town.Town;
import harvestfestival.town.TownAnchor;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/** Data-driven definition of a town building, including placement offsets, foundation rules, and template. */
public record BuildingDefinition(
        Identifier id,
        String nameKey,
        String tooltipKey,
        int offsetX,
        int offsetY,
        int offsetZ,
        Direction defaultFacing,
        boolean canHaveMultiple,
        long tickTime,
        List<Identifier> inhabitants,
        List<Identifier> requirements,
        Optional<String> entranceAnchor,
        BlockState foundationBlock,
        int maxFoundationDepth,
        BuildingTemplate template) {
    public static final int DEFAULT_MAX_FOUNDATION_DEPTH = 64;
    public static final long DEFAULT_TICK_TIME = 15L;

    public static final Codec<BuildingDefinition> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Identifier.CODEC.fieldOf("id").forGetter(BuildingDefinition::id),
            Codec.STRING.optionalFieldOf("name_key").forGetter(def -> Optional.of(def.nameKey())),
            Codec.STRING.optionalFieldOf("tooltip_key").forGetter(def -> Optional.of(def.tooltipKey())),
            Codec.INT.optionalFieldOf("offset_x", 0).forGetter(BuildingDefinition::offsetX),
            Codec.INT.optionalFieldOf("offset_y", -1).forGetter(BuildingDefinition::offsetY),
            Codec.INT.optionalFieldOf("offset_z", 0).forGetter(BuildingDefinition::offsetZ),
            Direction.CODEC.optionalFieldOf("default_facing", Direction.EAST).forGetter(BuildingDefinition::defaultFacing),
            Codec.BOOL.optionalFieldOf("can_have_multiple", false).forGetter(BuildingDefinition::canHaveMultiple),
            Codec.LONG.optionalFieldOf("tick_time", DEFAULT_TICK_TIME).forGetter(BuildingDefinition::tickTime),
            Identifier.CODEC.listOf().optionalFieldOf("inhabitants", List.of()).forGetter(BuildingDefinition::inhabitants),
            Identifier.CODEC.listOf().optionalFieldOf("requirements", List.of()).forGetter(BuildingDefinition::requirements),
            Codec.STRING.optionalFieldOf("entrance_anchor").forGetter(BuildingDefinition::entranceAnchor),
            BlockState.CODEC.optionalFieldOf("foundation_block", Blocks.COBBLESTONE.defaultBlockState())
                    .forGetter(BuildingDefinition::foundationBlock),
            Codec.intRange(0, 128).optionalFieldOf("max_foundation_depth", DEFAULT_MAX_FOUNDATION_DEPTH)
                    .forGetter(BuildingDefinition::maxFoundationDepth),
            BuildingTemplate.CODEC.fieldOf("template").forGetter(BuildingDefinition::template)
    ).apply(instance, BuildingDefinition::fromCodec));

    private static BuildingDefinition fromCodec(
            Identifier id,
            Optional<String> nameKey,
            Optional<String> tooltipKey,
            int offsetX,
            int offsetY,
            int offsetZ,
            Direction defaultFacing,
            boolean canHaveMultiple,
            long tickTime,
            List<Identifier> inhabitants,
            List<Identifier> requirements,
            Optional<String> entranceAnchor,
            BlockState foundationBlock,
            int maxFoundationDepth,
            BuildingTemplate template) {
        String resolvedNameKey = nameKey.filter(s -> !s.isBlank()).orElseGet(() -> defaultNameKey(id));
        String resolvedTooltipKey = tooltipKey.filter(s -> !s.isBlank()).orElse(resolvedNameKey + ".tooltip");
        return new BuildingDefinition(
                id,
                resolvedNameKey,
                resolvedTooltipKey,
                offsetX,
                offsetY,
                offsetZ,
                defaultFacing,
                canHaveMultiple,
                tickTime,
                inhabitants,
                requirements,
                entranceAnchor,
                foundationBlock,
                maxFoundationDepth,
                template);
    }

    public BuildingDefinition {
        Objects.requireNonNull(id, "Building id cannot be null");
        Objects.requireNonNull(template, "Building template cannot be null");
        nameKey = (nameKey == null || nameKey.isBlank()) ? defaultNameKey(id) : nameKey;
        tooltipKey = (tooltipKey == null || tooltipKey.isBlank()) ? nameKey + ".tooltip" : tooltipKey;
        defaultFacing = TownAnchor.normalizeFacing(defaultFacing);
        if (tickTime < 1L) {
            throw new IllegalArgumentException("Building tickTime must be >= 1: " + tickTime);
        }
        inhabitants = inhabitants == null ? List.of() : List.copyOf(inhabitants);
        requirements = requirements == null ? List.of() : List.copyOf(requirements);
        if (entranceAnchor != null && entranceAnchor.isPresent()) {
            String normalized = Town.normalizeLocation(entranceAnchor.get());
            if (template.anchor(normalized).isEmpty()) {
                throw new IllegalArgumentException(
                        "Entrance anchor '" + normalized + "' does not exist in template for building " + id);
            }
            entranceAnchor = Optional.of(normalized);
        } else {
            entranceAnchor = Optional.empty();
        }
        foundationBlock = foundationBlock == null ? Blocks.COBBLESTONE.defaultBlockState() : foundationBlock;
        if (maxFoundationDepth < 0 || maxFoundationDepth > 128) {
            throw new IllegalArgumentException("maxFoundationDepth must be in 0..128: " + maxFoundationDepth);
        }
    }

    public static String defaultNameKey(Identifier id) {
        return id.getNamespace() + ".structures." + id.getPath();
    }

    public static String defaultTooltipKey(Identifier id) {
        return defaultNameKey(id) + ".tooltip";
    }

    public BoundingBox worldBounds(BlockPos origin, Rotation rotation) {
        return template.worldBounds(origin, rotation);
    }

    public List<BlockPos> worldFootprintBase(BlockPos origin, Rotation rotation) {
        return template.worldFootprintBase(origin, rotation);
    }

    public List<BlockPos> worldPillarBase(BlockPos origin, Rotation rotation) {
        return template.worldPillarBase(origin, rotation);
    }
}
