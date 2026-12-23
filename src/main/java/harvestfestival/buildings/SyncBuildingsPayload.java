package harvestfestival.buildings;

import harvestfestival.core.HfCore;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.state.BlockState;

/** Synchronizes server-loaded building definitions and templates to clients using a compact per-template palette. */
public record SyncBuildingsPayload(List<BuildingDefinition> definitions) implements CustomPacketPayload {
    public static final Type<SyncBuildingsPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "buildings_sync"));

    private static final StreamCodec<ByteBuf, BlockState> BLOCK_STATE_CODEC =
            ByteBufCodecs.fromCodec(BlockState.CODEC);

    private static final int FLAG_DECORATE = 1;
    private static final int FLAG_RANDOM_FLOWER_POT = 1 << 1;
    private static final int FLAG_RANDOM_COBWEB = 1 << 2;
    private static final int FLAG_HAS_SIGN_LINES = 1 << 3;
    private static final int FLAG_HAS_LOOT_TABLE = 1 << 4;

    public static final StreamCodec<ByteBuf, SyncBuildingsPayload> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public SyncBuildingsPayload decode(ByteBuf buf) {
            int count = ByteBufCodecs.VAR_INT.decode(buf);
            List<BuildingDefinition> definitions = new ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                definitions.add(decodeDefinition(buf));
            }
            return new SyncBuildingsPayload(definitions);
        }

        @Override
        public void encode(ByteBuf buf, SyncBuildingsPayload value) {
            ByteBufCodecs.VAR_INT.encode(buf, value.definitions().size());
            for (BuildingDefinition definition : value.definitions()) {
                encodeDefinition(buf, definition);
            }
        }
    };

    public SyncBuildingsPayload {
        definitions = definitions == null ? List.of() : List.copyOf(definitions);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    private static void encodeDefinition(ByteBuf buf, BuildingDefinition def) {
        Identifier.STREAM_CODEC.encode(buf, def.id());
        ByteBufCodecs.STRING_UTF8.encode(buf, def.nameKey());
        ByteBufCodecs.STRING_UTF8.encode(buf, def.tooltipKey());
        ByteBufCodecs.VAR_INT.encode(buf, def.offsetX());
        ByteBufCodecs.VAR_INT.encode(buf, def.offsetY());
        ByteBufCodecs.VAR_INT.encode(buf, def.offsetZ());
        ByteBufCodecs.VAR_INT.encode(buf, def.defaultFacing().ordinal());
        ByteBufCodecs.BOOL.encode(buf, def.canHaveMultiple());
        ByteBufCodecs.VAR_LONG.encode(buf, def.tickTime());
        encodeIdList(buf, def.inhabitants());
        encodeIdList(buf, def.requirements());
        encodeIdList(buf, def.requirementsAny());
        ByteBufCodecs.VAR_INT.encode(buf, def.minBuildings());
        ByteBufCodecs.VAR_INT.encode(buf, def.minInhabitants());
        encodeOptionalString(buf, def.entranceAnchor());
        BLOCK_STATE_CODEC.encode(buf, def.foundationBlock());
        ByteBufCodecs.VAR_INT.encode(buf, def.maxFoundationDepth());
        encodeTemplate(buf, def.template());
    }

    private static BuildingDefinition decodeDefinition(ByteBuf buf) {
        Identifier id = Identifier.STREAM_CODEC.decode(buf);
        String nameKey = ByteBufCodecs.STRING_UTF8.decode(buf);
        String tooltipKey = ByteBufCodecs.STRING_UTF8.decode(buf);
        int offsetX = ByteBufCodecs.VAR_INT.decode(buf);
        int offsetY = ByteBufCodecs.VAR_INT.decode(buf);
        int offsetZ = ByteBufCodecs.VAR_INT.decode(buf);
        Direction defaultFacing = decodeDirection(buf);
        boolean canHaveMultiple = ByteBufCodecs.BOOL.decode(buf);
        long tickTime = ByteBufCodecs.VAR_LONG.decode(buf);
        List<Identifier> inhabitants = decodeIdList(buf);
        List<Identifier> requirements = decodeIdList(buf);
        List<Identifier> requirementsAny = decodeIdList(buf);
        int minBuildings = ByteBufCodecs.VAR_INT.decode(buf);
        int minInhabitants = ByteBufCodecs.VAR_INT.decode(buf);
        Optional<String> entranceAnchor = decodeOptionalString(buf);
        BlockState foundationBlock = BLOCK_STATE_CODEC.decode(buf);
        int maxFoundationDepth = ByteBufCodecs.VAR_INT.decode(buf);
        BuildingTemplate template = decodeTemplate(buf);
        return new BuildingDefinition(
                id,
                nameKey,
                tooltipKey,
                offsetX,
                offsetY,
                offsetZ,
                defaultFacing,
                canHaveMultiple,
                tickTime,
                inhabitants,
                requirements,
                requirementsAny,
                minBuildings,
                minInhabitants,
                entranceAnchor,
                foundationBlock,
                maxFoundationDepth,
                template);
    }

    private static void encodeTemplate(ByteBuf buf, BuildingTemplate template) {
        Map<BlockState, Integer> paletteIndex = new LinkedHashMap<>();
        List<BlockState> palette = new ArrayList<>();
        for (BuildingTemplate.BlockEntry entry : template.blocks()) {
            paletteIndex.computeIfAbsent(entry.state(), state -> {
                int idx = palette.size();
                palette.add(state);
                return idx;
            });
        }

        ByteBufCodecs.VAR_INT.encode(buf, palette.size());
        for (BlockState state : palette) {
            BLOCK_STATE_CODEC.encode(buf, state);
        }

        ByteBufCodecs.VAR_INT.encode(buf, template.blocks().size());
        for (BuildingTemplate.BlockEntry entry : template.blocks()) {
            BlockPos.STREAM_CODEC.encode(buf, entry.pos());
            ByteBufCodecs.VAR_INT.encode(buf, paletteIndex.get(entry.state()));
            int flags = 0;
            if (entry.stage() == BuildingStage.DECORATE) {
                flags |= FLAG_DECORATE;
            }
            if (entry.randomFlowerPot()) {
                flags |= FLAG_RANDOM_FLOWER_POT;
            }
            if (entry.randomCobweb()) {
                flags |= FLAG_RANDOM_COBWEB;
            }
            if (!entry.signLines().isEmpty()) {
                flags |= FLAG_HAS_SIGN_LINES;
            }
            if (entry.lootTable().isPresent()) {
                flags |= FLAG_HAS_LOOT_TABLE;
            }
            buf.writeByte(flags);
            if (!entry.signLines().isEmpty()) {
                ByteBufCodecs.VAR_INT.encode(buf, entry.signLines().size());
                for (String line : entry.signLines()) {
                    ByteBufCodecs.STRING_UTF8.encode(buf, line);
                }
            }
            entry.lootTable().ifPresent(table -> Identifier.STREAM_CODEC.encode(buf, table));
        }

        ByteBufCodecs.VAR_INT.encode(buf, template.anchors().size());
        for (BuildingTemplate.AnchorEntry anchor : template.anchors()) {
            ByteBufCodecs.STRING_UTF8.encode(buf, anchor.name());
            BlockPos.STREAM_CODEC.encode(buf, anchor.pos());
            ByteBufCodecs.VAR_INT.encode(buf, anchor.facing().ordinal());
            encodeOptionalId(buf, anchor.npcId());
        }

        ByteBufCodecs.VAR_INT.encode(buf, template.entities().size());
        for (BuildingTemplate.DecorationEntityEntry entity : template.entities()) {
            ByteBufCodecs.STRING_UTF8.encode(buf, entity.kind());
            BlockPos.STREAM_CODEC.encode(buf, entity.pos());
            ByteBufCodecs.VAR_INT.encode(buf, entity.facing().ordinal());
            encodeOptionalId(buf, entity.item());
            ByteBufCodecs.VAR_INT.encode(buf, entity.rotation());
            encodeOptionalId(buf, entity.paintingVariant());
            encodeOptionalId(buf, entity.lootTable());
        }
    }

    private static BuildingTemplate decodeTemplate(ByteBuf buf) {
        int paletteSize = ByteBufCodecs.VAR_INT.decode(buf);
        List<BlockState> palette = new ArrayList<>(paletteSize);
        for (int i = 0; i < paletteSize; i++) {
            palette.add(BLOCK_STATE_CODEC.decode(buf));
        }

        int blockCount = ByteBufCodecs.VAR_INT.decode(buf);
        List<BuildingTemplate.BlockEntry> blocks = new ArrayList<>(blockCount);
        for (int i = 0; i < blockCount; i++) {
            BlockPos pos = BlockPos.STREAM_CODEC.decode(buf);
            int idx = ByteBufCodecs.VAR_INT.decode(buf);
            int flags = buf.readUnsignedByte();
            BuildingStage stage = (flags & FLAG_DECORATE) != 0 ? BuildingStage.DECORATE : BuildingStage.BUILD;
            boolean randomFlowerPot = (flags & FLAG_RANDOM_FLOWER_POT) != 0;
            boolean randomCobweb = (flags & FLAG_RANDOM_COBWEB) != 0;
            List<String> signLines = List.of();
            if ((flags & FLAG_HAS_SIGN_LINES) != 0) {
                int lineCount = ByteBufCodecs.VAR_INT.decode(buf);
                List<String> decodedLines = new ArrayList<>(lineCount);
                for (int j = 0; j < lineCount; j++) {
                    decodedLines.add(ByteBufCodecs.STRING_UTF8.decode(buf));
                }
                signLines = decodedLines;
            }
            Optional<Identifier> lootTable = (flags & FLAG_HAS_LOOT_TABLE) != 0
                    ? Optional.of(Identifier.STREAM_CODEC.decode(buf))
                    : Optional.empty();
            blocks.add(new BuildingTemplate.BlockEntry(
                    pos, palette.get(idx), stage, signLines, lootTable, randomFlowerPot, randomCobweb));
        }

        int anchorCount = ByteBufCodecs.VAR_INT.decode(buf);
        List<BuildingTemplate.AnchorEntry> anchors = new ArrayList<>(anchorCount);
        for (int i = 0; i < anchorCount; i++) {
            String name = ByteBufCodecs.STRING_UTF8.decode(buf);
            BlockPos pos = BlockPos.STREAM_CODEC.decode(buf);
            Direction facing = decodeDirection(buf);
            Optional<Identifier> npcId = decodeOptionalId(buf);
            anchors.add(new BuildingTemplate.AnchorEntry(name, pos, facing, npcId));
        }

        int entityCount = ByteBufCodecs.VAR_INT.decode(buf);
        List<BuildingTemplate.DecorationEntityEntry> entities = new ArrayList<>(entityCount);
        for (int i = 0; i < entityCount; i++) {
            String kind = ByteBufCodecs.STRING_UTF8.decode(buf);
            BlockPos pos = BlockPos.STREAM_CODEC.decode(buf);
            Direction facing = decodeDirection(buf);
            Optional<Identifier> item = decodeOptionalId(buf);
            int rotation = ByteBufCodecs.VAR_INT.decode(buf);
            Optional<Identifier> paintingVariant = decodeOptionalId(buf);
            Optional<Identifier> lootTable = decodeOptionalId(buf);
            entities.add(new BuildingTemplate.DecorationEntityEntry(
                    kind, pos, facing, item, rotation, paintingVariant, lootTable));
        }

        return new BuildingTemplate(blocks, anchors, entities);
    }

    private static void encodeIdList(ByteBuf buf, List<Identifier> ids) {
        ByteBufCodecs.VAR_INT.encode(buf, ids.size());
        for (Identifier id : ids) {
            Identifier.STREAM_CODEC.encode(buf, id);
        }
    }

    private static List<Identifier> decodeIdList(ByteBuf buf) {
        int count = ByteBufCodecs.VAR_INT.decode(buf);
        List<Identifier> ids = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            ids.add(Identifier.STREAM_CODEC.decode(buf));
        }
        return ids;
    }

    private static void encodeOptionalString(ByteBuf buf, Optional<String> opt) {
        ByteBufCodecs.BOOL.encode(buf, opt.isPresent());
        opt.ifPresent(value -> ByteBufCodecs.STRING_UTF8.encode(buf, value));
    }

    private static Optional<String> decodeOptionalString(ByteBuf buf) {
        return ByteBufCodecs.BOOL.decode(buf)
                ? Optional.of(ByteBufCodecs.STRING_UTF8.decode(buf))
                : Optional.empty();
    }

    private static void encodeOptionalId(ByteBuf buf, Optional<Identifier> opt) {
        ByteBufCodecs.BOOL.encode(buf, opt.isPresent());
        opt.ifPresent(value -> Identifier.STREAM_CODEC.encode(buf, value));
    }

    private static Optional<Identifier> decodeOptionalId(ByteBuf buf) {
        return ByteBufCodecs.BOOL.decode(buf)
                ? Optional.of(Identifier.STREAM_CODEC.decode(buf))
                : Optional.empty();
    }

    private static Direction decodeDirection(ByteBuf buf) {
        int ordinal = ByteBufCodecs.VAR_INT.decode(buf);
        Direction[] values = Direction.values();
        return (ordinal >= 0 && ordinal < values.length) ? values[ordinal] : Direction.EAST;
    }
}
