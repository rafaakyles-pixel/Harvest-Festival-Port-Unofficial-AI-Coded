package harvestfestival.buildings;

import com.mojang.serialization.JsonOps;
import harvestfestival.town.Town;
import harvestfestival.town.TownAnchor;
import harvestfestival.town.TownBuildingRecord;
import harvestfestival.town.TownSavedData;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.world.level.block.Rotation;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BuildingDemolitionTest {
    private static final Identifier CARPENTER_ID = Identifier.parse("harvestfestival:carpenter");
    private static final Identifier SUPERMARKET_ID = Identifier.parse("harvestfestival:supermarket");
    private static final Identifier YULIF_ID = Identifier.parse("harvestfestival:yulif");
    private static final Identifier JADE_ID = Identifier.parse("harvestfestival:jade");
    private static final Identifier JENNI_ID = Identifier.parse("harvestfestival:jenni");
    private static final Identifier CANDICE_ID = Identifier.parse("harvestfestival:candice");

    private Resource classpathResource(String classpath) {
        return new Resource(null, () -> {
            InputStream in = getClass().getClassLoader().getResourceAsStream(classpath);
            if (in == null) {
                throw new IOException("Missing resource: " + classpath);
            }
            return in;
        });
    }

    private Map<Identifier, BuildingDefinition> loadRealBuildings() {
        return BuildingRegistry.read(Map.of(
                Identifier.parse("harvestfestival:buildings/carpenter.json"),
                classpathResource("data/harvestfestival/buildings/carpenter.json"),
                Identifier.parse("harvestfestival:buildings/supermarket.json"),
                classpathResource("data/harvestfestival/buildings/supermarket.json")
        ), msg -> fail("Unexpected warning: " + msg));
    }

    @Test
    void demolitionPlanClearsDecorateBeforeBuildAndExcludesSharedAnchorsAndInhabitants() {
        Map<Identifier, BuildingDefinition> defs = loadRealBuildings();
        BuildingDefinition carpenter = defs.get(CARPENTER_ID);
        BuildingDefinition market = defs.get(SUPERMARKET_ID);
        assertNotNull(carpenter);
        assertNotNull(market);

        BlockPos carpOrigin = new BlockPos(0, 64, 0);
        BlockPos marketOrigin = new BlockPos(50, 64, 0);

        for (Rotation rot : Rotation.values()) {
            TownBuildingRecord carpRecord = new TownBuildingRecord(CARPENTER_ID, carpOrigin, rot, true);
            TownBuildingRecord marketRecord = new TownBuildingRecord(SUPERMARKET_ID, marketOrigin, rot, true);
            Town town = new Town(
                    UUID.randomUUID(),
                    carpOrigin,
                    market.template().resolveAnchors(marketOrigin, rot),
                    Map.of(
                            YULIF_ID, Optional.of(UUID.randomUUID()),
                            JADE_ID, Optional.of(UUID.randomUUID()),
                            JENNI_ID, Optional.of(UUID.randomUUID()),
                            CANDICE_ID, Optional.of(UUID.randomUUID())),
                    List.of(carpRecord, marketRecord));

            BuildingPlacer.DemolitionCleanupPlan plan = BuildingPlacer.collectDemolitionCleanupPlan(
                    town, market, marketRecord, id -> Optional.ofNullable(defs.get(id)));

            assertEquals(market.template().blocks().size(), plan.blockPositions().size());
            List<BuildingTemplate.BlockEntry> decorate = market.template().blocksForStage(BuildingStage.DECORATE);
            if (!decorate.isEmpty()) {
                BlockPos expectedFirst = BuildingTemplate.transformPos(
                        marketOrigin, decorate.get(decorate.size() - 1).pos(), rot);
                assertEquals(expectedFirst, plan.blockPositions().get(0));
            }
            assertEquals(market.worldBounds(marketOrigin, rot), plan.entityBounds());
            assertTrue(plan.anchorsToRemove().contains("market.front"));
            assertTrue(plan.anchorsToRemove().contains("jenni"));
            assertTrue(plan.anchorsToRemove().contains("candice"));
            assertEquals(Set.of(CANDICE_ID, JENNI_ID), plan.inhabitantsToRemove());
            assertFalse(plan.inhabitantsToRemove().contains(YULIF_ID));
            assertFalse(plan.inhabitantsToRemove().contains(JADE_ID));
        }

        // If another building shares an anchor/inhabitant, keep both intact
        BuildingDefinition shared = new BuildingDefinition(
                Identifier.parse("harvestfestival:shared_annex"),
                "harvestfestival.structures.carpenter",
                "harvestfestival.structures.carpenter.tooltip",
                0, -1, 0,
                Direction.EAST,
                false,
                15L,
                List.of(JENNI_ID),
                List.of(),
                Optional.of("market.front"),
                market.foundationBlock(),
                64,
                new BuildingTemplate(
                        List.of(market.template().blocks().get(0)),
                        List.of(new BuildingTemplate.AnchorEntry("market.front", BlockPos.ZERO, Direction.EAST, Optional.empty())),
                        List.of()));
        TownBuildingRecord marketRec = new TownBuildingRecord(SUPERMARKET_ID, marketOrigin, Rotation.NONE, true);
        TownBuildingRecord annexRec = new TownBuildingRecord(shared.id(), new BlockPos(100, 64, 0), Rotation.NONE, true);
        Town townWithShared = new Town(
                UUID.randomUUID(), carpOrigin, Map.of(), Map.of(), List.of(marketRec, annexRec));
        Map<Identifier, BuildingDefinition> lookup = Map.of(
                SUPERMARKET_ID, market,
                shared.id(), shared);
        BuildingPlacer.DemolitionCleanupPlan sharedPlan = BuildingPlacer.collectDemolitionCleanupPlan(
                townWithShared, market, marketRec, id -> Optional.ofNullable(lookup.get(id)));
        assertFalse(sharedPlan.anchorsToRemove().contains("market.front"));
        assertFalse(sharedPlan.inhabitantsToRemove().contains(JENNI_ID));
        assertTrue(sharedPlan.inhabitantsToRemove().contains(CANDICE_ID));
    }

    @Test
    void applyTownMetadataDemolitionRemovesRecordAnchorsInhabitantsAndQueuedJobs() {
        Map<Identifier, BuildingDefinition> defs = loadRealBuildings();
        BuildingDefinition market = defs.get(SUPERMARKET_ID);
        BlockPos marketOrigin = new BlockPos(20, 64, 20);
        TownBuildingRecord marketRec = new TownBuildingRecord(SUPERMARKET_ID, marketOrigin, Rotation.NONE, true);

        TownSavedData townData = new TownSavedData();
        Town town = townData.createTown(new BlockPos(0, 64, 0));
        townData.addBuilding(town.id(), marketRec);
        townData.registerInhabitant(town.id(), YULIF_ID, UUID.randomUUID());
        townData.registerInhabitant(town.id(), JENNI_ID, UUID.randomUUID());
        townData.registerInhabitant(town.id(), CANDICE_ID, UUID.randomUUID());
        for (var entry : market.template().resolveAnchors(marketOrigin, Rotation.NONE).entrySet()) {
            townData.setAnchor(town.id(), entry.getKey(), entry.getValue().pos(), entry.getValue().facing());
        }
        townData.setAnchor(town.id(), "carpenter.door", new BlockPos(1, 64, 1), Direction.EAST);

        BuildingQueueSavedData queue = new BuildingQueueSavedData();
        queue.enqueue(BuildingConstructionJob.start(
                town.id(), SUPERMARKET_ID, marketOrigin, Rotation.NONE, List.of()));
        queue.enqueue(BuildingConstructionJob.start(
                town.id(), CARPENTER_ID, new BlockPos(0, 64, 0), Rotation.NONE, List.of()));

        Town refreshed = townData.findById(town.id()).orElseThrow();
        BuildingPlacer.DemolitionCleanupPlan plan = BuildingPlacer.collectDemolitionCleanupPlan(
                refreshed, market, marketRec, id -> Optional.ofNullable(defs.get(id)));
        BuildingPlacer.MetadataDemolitionResult meta = BuildingPlacer.applyTownMetadataDemolition(
                townData, queue, town.id(), marketRec, plan);

        assertEquals(6, meta.removedAnchors());
        assertEquals(2, meta.removedInhabitants());

        Town after = townData.findById(town.id()).orElseThrow();
        assertFalse(after.hasBuilding(SUPERMARKET_ID));
        assertFalse(after.hasInhabitant(JENNI_ID));
        assertFalse(after.hasInhabitant(CANDICE_ID));
        assertTrue(after.hasInhabitant(YULIF_ID));
        assertTrue(after.anchor("carpenter.door").isPresent());
        assertTrue(after.anchor("market.front").isEmpty());
        assertFalse(queue.isBuildingInProgress(town.id(), SUPERMARKET_ID));
        assertTrue(queue.isBuildingInProgress(town.id(), CARPENTER_ID));
    }

    @Test
    void townBuildingRecordPreservesFoundationPositionsAndDemolitionPlanAppendsThemInReverse() {
        List<BlockPos> foundation = List.of(
                new BlockPos(20, 62, 20),
                new BlockPos(20, 63, 20),
                new BlockPos(21, 63, 20));
        TownBuildingRecord withFoundation = new TownBuildingRecord(
                SUPERMARKET_ID, new BlockPos(20, 64, 20), Rotation.NONE, true, foundation);

        var encoded = TownBuildingRecord.CODEC.encodeStart(JsonOps.INSTANCE, withFoundation).getOrThrow();
        TownBuildingRecord decoded = TownBuildingRecord.CODEC.parse(JsonOps.INSTANCE, encoded).getOrThrow();
        assertEquals(foundation, decoded.foundationPositions());

        // Legacy record without foundation_positions decodes cleanly to an empty list
        var legacyJson = encoded.getAsJsonObject();
        legacyJson.remove("foundation_positions");
        TownBuildingRecord legacyDecoded = TownBuildingRecord.CODEC.parse(JsonOps.INSTANCE, legacyJson).getOrThrow();
        assertTrue(legacyDecoded.foundationPositions().isEmpty());

        // Demolition plan appends foundation positions after DECORATE/BUILD in reverse order
        Map<Identifier, BuildingDefinition> defs = loadRealBuildings();
        BuildingDefinition market = defs.get(SUPERMARKET_ID);
        BuildingPlacer.DemolitionCleanupPlan plan = BuildingPlacer.collectDemolitionCleanupPlan(
                null, market, decoded, id -> Optional.ofNullable(defs.get(id)));
        int total = plan.blockPositions().size();
        assertTrue(total >= market.template().blocks().size() + foundation.size());
        assertEquals(new BlockPos(20, 62, 20), plan.blockPositions().get(total - 1));
        assertEquals(new BlockPos(20, 63, 20), plan.blockPositions().get(total - 2));
        assertEquals(new BlockPos(21, 63, 20), plan.blockPositions().get(total - 3));
    }
}
