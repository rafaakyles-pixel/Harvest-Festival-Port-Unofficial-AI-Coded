package harvestfestival.buildings;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import harvestfestival.town.Town;
import harvestfestival.town.TownAnchor;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/** Data-driven building structure template with blocks, named anchors, and decorative entities. */
public record BuildingTemplate(
        List<BlockEntry> blocks,
        List<AnchorEntry> anchors,
        List<DecorationEntityEntry> entities) {
    public static final Codec<BuildingTemplate> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            BlockEntry.CODEC.listOf().fieldOf("blocks").forGetter(BuildingTemplate::blocks),
            AnchorEntry.CODEC.listOf().optionalFieldOf("anchors", List.of()).forGetter(BuildingTemplate::anchors),
            DecorationEntityEntry.CODEC.listOf().optionalFieldOf("entities", List.of()).forGetter(BuildingTemplate::entities)
    ).apply(instance, BuildingTemplate::new));

    public BuildingTemplate {
        if (blocks == null || blocks.isEmpty()) {
            throw new IllegalArgumentException("Building template must contain at least one block");
        }
        Set<BlockPos> seenPositions = new HashSet<>();
        for (BlockEntry entry : blocks) {
            Objects.requireNonNull(entry, "Block entry cannot be null");
            if (!seenPositions.add(entry.pos())) {
                throw new IllegalArgumentException("Duplicate block position in building template: " + entry.pos());
            }
        }
        blocks = List.copyOf(blocks);

        Set<String> seenAnchors = new HashSet<>();
        if (anchors != null) {
            for (AnchorEntry anchor : anchors) {
                Objects.requireNonNull(anchor, "Anchor entry cannot be null");
                if (!seenAnchors.add(anchor.name())) {
                    throw new IllegalArgumentException("Duplicate anchor name in building template: " + anchor.name());
                }
            }
            anchors = List.copyOf(anchors);
        } else {
            anchors = List.of();
        }

        if (entities != null) {
            for (DecorationEntityEntry entity : entities) {
                Objects.requireNonNull(entity, "Decoration entity entry cannot be null");
            }
            entities = List.copyOf(entities);
        } else {
            entities = List.of();
        }
    }

    public static BlockPos transformPos(BlockPos origin, BlockPos relativePos, Rotation rotation) {
        Objects.requireNonNull(origin, "Origin cannot be null");
        Objects.requireNonNull(relativePos, "Relative position cannot be null");
        Rotation effective = rotation == null ? Rotation.NONE : rotation;
        return origin.offset(relativePos.rotate(effective));
    }

    public static BlockState transformState(BlockState state, Rotation rotation) {
        Objects.requireNonNull(state, "Block state cannot be null");
        Rotation effective = rotation == null ? Rotation.NONE : rotation;
        return state.rotate(effective);
    }

    public static Direction transformFacing(Direction facing, Rotation rotation) {
        Direction effectiveFacing = facing == null ? Direction.NORTH : facing;
        Rotation effectiveRotation = rotation == null ? Rotation.NONE : rotation;
        return effectiveRotation.rotate(effectiveFacing);
    }

    public int minY() {
        int min = Integer.MAX_VALUE;
        for (BlockEntry entry : blocks) {
            min = Math.min(min, entry.pos().getY());
        }
        return min;
    }

    public BoundingBox localBounds() {
        return boundsFor(BlockPos.ZERO, Rotation.NONE);
    }

    public BoundingBox worldBounds(BlockPos origin, Rotation rotation) {
        return boundsFor(origin, rotation);
    }

    private BoundingBox boundsFor(BlockPos origin, Rotation rotation) {
        int minX = Integer.MAX_VALUE;
        int minY = Integer.MAX_VALUE;
        int minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int maxY = Integer.MIN_VALUE;
        int maxZ = Integer.MIN_VALUE;
        for (BlockEntry entry : blocks) {
            BlockPos worldPos = transformPos(origin, entry.pos(), rotation);
            minX = Math.min(minX, worldPos.getX());
            minY = Math.min(minY, worldPos.getY());
            minZ = Math.min(minZ, worldPos.getZ());
            maxX = Math.max(maxX, worldPos.getX());
            maxY = Math.max(maxY, worldPos.getY());
            maxZ = Math.max(maxZ, worldPos.getZ());
        }
        return new BoundingBox(minX, minY, minZ, maxX, maxY, maxZ);
    }

    /** Returns unique world-space base positions at the template's lowest layer requiring solid support. */
    public List<BlockPos> worldFootprintBase(BlockPos origin, Rotation rotation) {
        return worldFootprintBase(origin, rotation, minY());
    }

    /** Returns unique world-space base positions per column up to maxBaseY, preserving each column's local Y. */
    public List<BlockPos> worldFootprintBase(BlockPos origin, Rotation rotation, int maxBaseY) {
        List<BlockPos> result = new ArrayList<>();
        for (BlockPos local : localFootprintBase(maxBaseY)) {
            result.add(transformPos(origin, local, rotation));
        }
        return List.copyOf(result);
    }

    /** Returns unique local-space base positions at the template's lowest layer requiring solid support. */
    public List<BlockPos> localFootprintBase() {
        return localFootprintBase(minY());
    }

    /**
     * Returns unique local-space base positions per column up to maxBaseY requiring solid support.
     * Columns that already have any template block (including air, e.g. tunnel interiors) below their
     * lowest solid BUILD block are skipped so foundation blocks never invade open interior cavities.
     */
    public List<BlockPos> localFootprintBase(int maxBaseY) {
        int lowestY = minY();
        int effectiveMaxY = Math.max(lowestY, maxBaseY);

        Map<Long, Integer> minAnyYByColumn = new LinkedHashMap<>();
        for (BlockEntry entry : blocks) {
            long columnKey = columnKey(entry.pos().getX(), entry.pos().getZ());
            minAnyYByColumn.merge(columnKey, entry.pos().getY(), Math::min);
        }

        Map<Long, BlockPos> selected = new LinkedHashMap<>();
        for (BlockEntry entry : blocks) {
            int y = entry.pos().getY();
            if (y <= effectiveMaxY && entry.stage() == BuildingStage.BUILD && !entry.state().isAir()) {
                long columnKey = columnKey(entry.pos().getX(), entry.pos().getZ());
                int colMinAny = minAnyYByColumn.getOrDefault(columnKey, y);
                if (y != colMinAny) {
                    continue;
                }
                BlockPos existing = selected.get(columnKey);
                if (existing == null || y < existing.getY()) {
                    selected.put(columnKey, new BlockPos(entry.pos().getX(), y, entry.pos().getZ()));
                }
            }
        }
        if (selected.isEmpty()) {
            for (BlockEntry entry : blocks) {
                int y = entry.pos().getY();
                if (y <= effectiveMaxY && !entry.state().isAir()) {
                    long columnKey = columnKey(entry.pos().getX(), entry.pos().getZ());
                    int colMinAny = minAnyYByColumn.getOrDefault(columnKey, y);
                    if (y != colMinAny) {
                        continue;
                    }
                    BlockPos existing = selected.get(columnKey);
                    if (existing == null || y < existing.getY()) {
                        selected.put(columnKey, new BlockPos(entry.pos().getX(), y, entry.pos().getZ()));
                    }
                }
            }
        }
        return List.copyOf(selected.values());
    }

    /**
     * Returns deterministic, rotation-invariant local pillar columns beneath the footprint:
     * all perimeter corners/buttresses plus evenly spaced mid-edge supports on straight edges of length >= 5.
     */
    public List<BlockPos> localPillarBase() {
        return localPillarBase(minY());
    }

    /**
     * Returns deterministic, rotation-invariant local pillar columns beneath the footprint up to maxBaseY,
     * preserving each column's actual local Y.
     */
    public List<BlockPos> localPillarBase(int maxBaseY) {
        List<BlockPos> base = localFootprintBase(maxBaseY);
        Set<Long> occupied = new HashSet<>();
        for (BlockPos pos : base) {
            occupied.add(columnKey(pos.getX(), pos.getZ()));
        }

        Set<Long> pillars = new LinkedHashSet<>();
        for (BlockPos pos : base) {
            int x = pos.getX();
            int z = pos.getZ();
            boolean exposedX = !occupied.contains(columnKey(x - 1, z)) || !occupied.contains(columnKey(x + 1, z));
            boolean exposedZ = !occupied.contains(columnKey(x, z - 1)) || !occupied.contains(columnKey(x, z + 1));
            if (exposedX && exposedZ) {
                pillars.add(columnKey(x, z));
            }
        }

        // Collect contiguous straight non-corner perimeter runs along each exposed side
        Map<Integer, List<Integer>> northByZ = new LinkedHashMap<>();
        Map<Integer, List<Integer>> southByZ = new LinkedHashMap<>();
        Map<Integer, List<Integer>> westByX = new LinkedHashMap<>();
        Map<Integer, List<Integer>> eastByX = new LinkedHashMap<>();
        for (BlockPos pos : base) {
            int x = pos.getX();
            int z = pos.getZ();
            if (pillars.contains(columnKey(x, z))) {
                continue;
            }
            if (!occupied.contains(columnKey(x, z - 1))) {
                northByZ.computeIfAbsent(z, ignored -> new ArrayList<>()).add(x);
            }
            if (!occupied.contains(columnKey(x, z + 1))) {
                southByZ.computeIfAbsent(z, ignored -> new ArrayList<>()).add(x);
            }
            if (!occupied.contains(columnKey(x - 1, z))) {
                westByX.computeIfAbsent(x, ignored -> new ArrayList<>()).add(z);
            }
            if (!occupied.contains(columnKey(x + 1, z))) {
                eastByX.computeIfAbsent(x, ignored -> new ArrayList<>()).add(z);
            }
        }

        addEdgeMidPillarsHorizontal(northByZ, pillars);
        addEdgeMidPillarsHorizontal(southByZ, pillars);
        addEdgeMidPillarsVertical(westByX, pillars);
        addEdgeMidPillarsVertical(eastByX, pillars);

        List<BlockPos> result = new ArrayList<>(pillars.size());
        for (BlockPos pos : base) {
            if (pillars.contains(columnKey(pos.getX(), pos.getZ()))) {
                result.add(pos);
            }
        }
        return List.copyOf(result);
    }

    /** Returns world-space pillar base positions transformed by origin and rotation. */
    public List<BlockPos> worldPillarBase(BlockPos origin, Rotation rotation) {
        return worldPillarBase(origin, rotation, minY());
    }

    /** Returns world-space pillar base positions up to maxBaseY, preserving each column's local Y. */
    public List<BlockPos> worldPillarBase(BlockPos origin, Rotation rotation, int maxBaseY) {
        List<BlockPos> result = new ArrayList<>();
        for (BlockPos local : localPillarBase(maxBaseY)) {
            result.add(transformPos(origin, local, rotation));
        }
        return List.copyOf(result);
    }

    private static void addEdgeMidPillarsHorizontal(Map<Integer, List<Integer>> byZ, Set<Long> pillars) {
        for (var entry : byZ.entrySet()) {
            int z = entry.getKey();
            List<Integer> xs = entry.getValue();
            xs.sort(Comparator.naturalOrder());
            int start = 0;
            while (start < xs.size()) {
                int end = start;
                while (end + 1 < xs.size() && xs.get(end + 1) == xs.get(end) + 1) {
                    end++;
                }
                int length = end - start + 1;
                if (length >= 5) {
                    int count = length / 4;
                    for (int j = 1; j <= count; j++) {
                        int idx = start + (int) Math.round(j * (length - 1) / (double) (count + 1));
                        pillars.add(columnKey(xs.get(idx), z));
                    }
                }
                start = end + 1;
            }
        }
    }

    private static void addEdgeMidPillarsVertical(Map<Integer, List<Integer>> byX, Set<Long> pillars) {
        for (var entry : byX.entrySet()) {
            int x = entry.getKey();
            List<Integer> zs = entry.getValue();
            zs.sort(Comparator.naturalOrder());
            int start = 0;
            while (start < zs.size()) {
                int end = start;
                while (end + 1 < zs.size() && zs.get(end + 1) == zs.get(end) + 1) {
                    end++;
                }
                int length = end - start + 1;
                if (length >= 5) {
                    int count = length / 4;
                    for (int j = 1; j <= count; j++) {
                        int idx = start + (int) Math.round(j * (length - 1) / (double) (count + 1));
                        pillars.add(columnKey(x, zs.get(idx)));
                    }
                }
                start = end + 1;
            }
        }
    }

    private static long columnKey(int x, int z) {
        return (((long) x) << 32) ^ (z & 0xFFFFFFFFL);
    }

    public List<BlockEntry> blocksForStage(BuildingStage stage) {
        List<BlockEntry> filtered = new ArrayList<>();
        for (BlockEntry entry : blocks) {
            if (entry.stage() == stage) {
                filtered.add(entry);
            }
        }
        return List.copyOf(filtered);
    }

    public Optional<AnchorEntry> anchor(String name) {
        if (name == null || name.isBlank()) {
            return Optional.empty();
        }
        String normalized = name.trim().toLowerCase(Locale.ROOT);
        for (AnchorEntry entry : anchors) {
            if (entry.name().equals(normalized)) {
                return Optional.of(entry);
            }
        }
        return Optional.empty();
    }

    public Map<String, TownAnchor> resolveAnchors(BlockPos origin, Rotation rotation) {
        Map<String, TownAnchor> resolved = new LinkedHashMap<>();
        for (AnchorEntry entry : anchors) {
            BlockPos worldPos = transformPos(origin, entry.pos(), rotation);
            Direction worldFacing = transformFacing(entry.facing(), rotation);
            resolved.put(entry.name(), new TownAnchor(worldPos, worldFacing));
        }
        return Map.copyOf(resolved);
    }

    public record BlockEntry(
            BlockPos pos,
            BlockState state,
            BuildingStage stage,
            List<String> signLines,
            Optional<Identifier> lootTable,
            boolean randomFlowerPot,
            boolean randomCobweb) {
        public static final Codec<BlockEntry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockPos.CODEC.fieldOf("pos").forGetter(BlockEntry::pos),
                BlockState.CODEC.fieldOf("state").forGetter(BlockEntry::state),
                BuildingStage.CODEC.optionalFieldOf("stage", BuildingStage.BUILD).forGetter(BlockEntry::stage),
                Codec.STRING.listOf().optionalFieldOf("sign_lines", List.of()).forGetter(BlockEntry::signLines),
                Identifier.CODEC.optionalFieldOf("loot_table").forGetter(BlockEntry::lootTable),
                Codec.BOOL.optionalFieldOf("random_flower_pot", false).forGetter(BlockEntry::randomFlowerPot),
                Codec.BOOL.optionalFieldOf("random_cobweb", false).forGetter(BlockEntry::randomCobweb)
        ).apply(instance, BlockEntry::new));

        public BlockEntry(
                BlockPos pos,
                BlockState state,
                BuildingStage stage,
                List<String> signLines,
                Optional<Identifier> lootTable,
                boolean randomFlowerPot) {
            this(pos, state, stage, signLines, lootTable, randomFlowerPot, false);
        }

        public BlockEntry {
            Objects.requireNonNull(pos, "Block entry pos cannot be null");
            Objects.requireNonNull(state, "Block entry state cannot be null");
            Objects.requireNonNull(stage, "Block entry stage cannot be null");
            signLines = signLines == null ? List.of() : List.copyOf(signLines);
            if (signLines.size() > 4) {
                throw new IllegalArgumentException("Sign entry cannot have more than 4 lines: " + signLines.size());
            }
            lootTable = lootTable == null ? Optional.empty() : lootTable;
        }
    }

    public record AnchorEntry(String name, BlockPos pos, Direction facing, Optional<Identifier> npcId) {
        public static final Codec<AnchorEntry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.STRING.fieldOf("name").forGetter(AnchorEntry::name),
                BlockPos.CODEC.fieldOf("pos").forGetter(AnchorEntry::pos),
                Direction.CODEC.optionalFieldOf("facing", Direction.EAST).forGetter(AnchorEntry::facing),
                Identifier.CODEC.optionalFieldOf("npc").forGetter(AnchorEntry::npcId)
        ).apply(instance, AnchorEntry::new));

        public AnchorEntry {
            name = Town.normalizeLocation(name);
            Objects.requireNonNull(pos, "Anchor pos cannot be null");
            facing = TownAnchor.normalizeFacing(facing);
            npcId = npcId == null ? Optional.empty() : npcId;
        }
    }

    public record DecorationEntityEntry(
            String kind,
            BlockPos pos,
            Direction facing,
            Optional<Identifier> item,
            int rotation,
            Optional<Identifier> paintingVariant,
            Optional<Identifier> lootTable) {
        public static final String KIND_ITEM_FRAME = "item_frame";
        public static final String KIND_PAINTING = "painting";

        public static final Codec<DecorationEntityEntry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.STRING.fieldOf("kind").forGetter(DecorationEntityEntry::kind),
                BlockPos.CODEC.fieldOf("pos").forGetter(DecorationEntityEntry::pos),
                Direction.CODEC.optionalFieldOf("facing", Direction.NORTH).forGetter(DecorationEntityEntry::facing),
                Identifier.CODEC.optionalFieldOf("item").forGetter(DecorationEntityEntry::item),
                Codec.intRange(0, 7).optionalFieldOf("rotation", 0).forGetter(DecorationEntityEntry::rotation),
                Identifier.CODEC.optionalFieldOf("painting_variant").forGetter(DecorationEntityEntry::paintingVariant),
                Identifier.CODEC.optionalFieldOf("loot_table").forGetter(DecorationEntityEntry::lootTable)
        ).apply(instance, DecorationEntityEntry::new));

        public DecorationEntityEntry(
                String kind,
                BlockPos pos,
                Direction facing,
                Optional<Identifier> item,
                int rotation,
                Optional<Identifier> paintingVariant) {
            this(kind, pos, facing, item, rotation, paintingVariant, Optional.empty());
        }

        public DecorationEntityEntry {
            Objects.requireNonNull(kind, "Entity kind cannot be null");
            kind = kind.trim().toLowerCase(Locale.ROOT);
            if (!KIND_ITEM_FRAME.equals(kind) && !KIND_PAINTING.equals(kind)) {
                throw new IllegalArgumentException("Unsupported decoration entity kind: " + kind);
            }
            Objects.requireNonNull(pos, "Entity pos cannot be null");
            facing = TownAnchor.normalizeFacing(facing);
            item = item == null ? Optional.empty() : item;
            if (rotation < 0 || rotation > 7) {
                throw new IllegalArgumentException("Item frame rotation must be in 0..7: " + rotation);
            }
            paintingVariant = paintingVariant == null ? Optional.empty() : paintingVariant;
            lootTable = lootTable == null ? Optional.empty() : lootTable;
        }
    }
}
