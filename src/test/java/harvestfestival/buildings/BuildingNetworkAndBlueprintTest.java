package harvestfestival.buildings;

import harvestfestival.crops.CropTestSupport;
import harvestfestival.town.Town;
import harvestfestival.town.TownBuildingRecord;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Rotation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class BuildingNetworkAndBlueprintTest {
    @TempDir
    Path directory;

    @Test
    void payloadsRoundTripRealBuildingDefinitionsTownsAndRequests() throws IOException {
        List<String> warnings = new ArrayList<>();
        Map<Identifier, Resource> resources = new LinkedHashMap<>();
        resources.put(
                Identifier.parse("harvestfestival:buildings/carpenter.json"),
                classpathResource("data/harvestfestival/buildings/carpenter.json"));
        resources.put(
                Identifier.parse("harvestfestival:buildings/supermarket.json"),
                classpathResource("data/harvestfestival/buildings/supermarket.json"));
        resources.put(
                Identifier.parse("harvestfestival:buildings/festivals.json"),
                classpathResource("data/harvestfestival/buildings/festivals.json"));
        resources.put(
                Identifier.parse("harvestfestival:buildings/church.json"),
                classpathResource("data/harvestfestival/buildings/church.json"));
        resources.put(
                Identifier.parse("harvestfestival:buildings/townhall.json"),
                classpathResource("data/harvestfestival/buildings/townhall.json"));
        Map<Identifier, BuildingDefinition> loaded = BuildingRegistry.read(resources, warnings::add);
        assertTrue(warnings.isEmpty(), "Unexpected warnings: " + warnings);

        List<BuildingDefinition> definitions = List.copyOf(loaded.values());
        SyncBuildingsPayload originalDefs = new SyncBuildingsPayload(definitions);
        ByteBuf defsBuf = Unpooled.buffer();
        try {
            SyncBuildingsPayload.STREAM_CODEC.encode(defsBuf, originalDefs);
            SyncBuildingsPayload decodedDefs = SyncBuildingsPayload.STREAM_CODEC.decode(defsBuf);
            assertEquals(originalDefs.definitions(), decodedDefs.definitions());
            assertEquals(0, defsBuf.readableBytes());
        } finally {
            defsBuf.release();
        }

        // SyncTownBuildingsPayload round-trip
        Town town = new Town(
                UUID.randomUUID(),
                new BlockPos(10, 64, 20),
                Map.of(),
                Map.of(),
                List.of(new TownBuildingRecord(
                        Identifier.parse("harvestfestival:carpenter"),
                        new BlockPos(12, 63, 24),
                        Rotation.CLOCKWISE_90,
                        true)));
        SyncTownBuildingsPayload originalTowns = new SyncTownBuildingsPayload(List.of(town));
        ByteBuf townsBuf = Unpooled.buffer();
        try {
            SyncTownBuildingsPayload.STREAM_CODEC.encode(townsBuf, originalTowns);
            SyncTownBuildingsPayload decodedTowns = SyncTownBuildingsPayload.STREAM_CODEC.decode(townsBuf);
            assertEquals(originalTowns.towns(), decodedTowns.towns());
            assertEquals(0, townsBuf.readableBytes());
        } finally {
            townsBuf.release();
        }

        // PlaceBuildingRequestPayload round-trip
        PlaceBuildingRequestPayload originalReq = new PlaceBuildingRequestPayload(
                InteractionHand.OFF_HAND,
                Identifier.parse("harvestfestival:supermarket"),
                new BlockPos(-42, 70, 128),
                Rotation.COUNTERCLOCKWISE_90);
        ByteBuf reqBuf = Unpooled.buffer();
        try {
            PlaceBuildingRequestPayload.STREAM_CODEC.encode(reqBuf, originalReq);
            PlaceBuildingRequestPayload decodedReq = PlaceBuildingRequestPayload.STREAM_CODEC.decode(reqBuf);
            assertEquals(originalReq, decodedReq);
            assertEquals(0, reqBuf.readableBytes());
        } finally {
            reqBuf.release();
        }

        // BuildingPlacementResponsePayload round-trip
        BuildingPlacementResponsePayload originalResp = new BuildingPlacementResponsePayload(
                false,
                Identifier.parse("harvestfestival:supermarket"),
                List.of(BuildingPlacementError.LATERAL_OBSTRUCTION, BuildingPlacementError.PROTECTED_OBSTRUCTION));
        ByteBuf respBuf = Unpooled.buffer();
        try {
            BuildingPlacementResponsePayload.STREAM_CODEC.encode(respBuf, originalResp);
            BuildingPlacementResponsePayload decodedResp = BuildingPlacementResponsePayload.STREAM_CODEC.decode(respBuf);
            assertEquals(originalResp, decodedResp);
            assertEquals(0, respBuf.readableBytes());
        } finally {
            respBuf.release();
        }

        // BuildingSync client mirror lifecycle
        try {
            AtomicInteger updatedCount = new AtomicInteger();
            BuildingSync.setDefinitionsUpdatedHandler(updatedCount::incrementAndGet);
            BuildingSync.applyClientDefinitions(definitions);
            BuildingSync.applyClientTowns(List.of(town));
            assertTrue(BuildingSync.isSynced());
            assertEquals(1, updatedCount.get());
            assertTrue(BuildingSync.resolveForClient(Identifier.parse("harvestfestival:supermarket")).isPresent());
            assertTrue(BuildingSync.resolveForClient(Identifier.parse("minecraft:carpenter")).isPresent());
            assertEquals(1, BuildingSync.clientTowns().size());

            BuildingSync.clearClient();
            assertFalse(BuildingSync.isSynced());
            assertEquals(2, updatedCount.get());
            assertTrue(BuildingSync.clientTowns().isEmpty());
        } finally {
            BuildingSync.setDefinitionsUpdatedHandler(null);
            BuildingSync.clearClient();
        }
    }

    @Test
    void placementHandlerConsumesBlueprintOnlyWhenAcceptedInSurvival() throws Exception {
        try (var support = new CropTestSupport(directory)) {
            Identifier marketId = Identifier.parse("harvestfestival:supermarket");
            Identifier carpenterId = Identifier.parse("harvestfestival:carpenter");

            // Accepted in survival -> consumes 1 blueprint
            ItemStack survivalStack = BlueprintItem.createStack(marketId);
            var acceptedSurvival = BuildingPlacementHandler.executePlacement(
                    survivalStack, marketId, false, true, true,
                    () -> new TownBuildingService.PlacementResult(
                            true, List.of(), Optional.of(UUID.randomUUID()), Optional.empty(), 100, 10, 5));
            assertTrue(acceptedSurvival.success());
            assertTrue(survivalStack.isEmpty());

            // Accepted in creative -> keeps blueprint
            ItemStack creativeStack = BlueprintItem.createStack(marketId);
            var acceptedCreative = BuildingPlacementHandler.executePlacement(
                    creativeStack, marketId, true, true, true,
                    () -> new TownBuildingService.PlacementResult(
                            true, List.of(), Optional.of(UUID.randomUUID()), Optional.empty(), 100, 10, 5));
            assertTrue(acceptedCreative.success());
            assertEquals(1, creativeStack.getCount());

            // Rejected by validator -> keeps blueprint and returns errors
            ItemStack rejectedStack = BlueprintItem.createStack(marketId);
            var rejected = BuildingPlacementHandler.executePlacement(
                    rejectedStack, marketId, false, true, true,
                    () -> new TownBuildingService.PlacementResult(
                            false, List.of(BuildingPlacementError.LATERAL_OBSTRUCTION),
                            Optional.empty(), Optional.empty(), 0, 0, 0));
            assertFalse(rejected.success());
            assertEquals(List.of(BuildingPlacementError.LATERAL_OBSTRUCTION), rejected.errors());
            assertEquals(1, rejectedStack.getCount());

            // Out of range -> does not invoke place action or consume
            AtomicInteger calls = new AtomicInteger();
            ItemStack rangeStack = BlueprintItem.createStack(marketId);
            var outOfRange = BuildingPlacementHandler.executePlacement(
                    rangeStack, marketId, false, false, true,
                    () -> {
                        calls.incrementAndGet();
                        return new TownBuildingService.PlacementResult(true, List.of(), Optional.empty(), Optional.empty(), 0, 0, 0);
                    });
            assertFalse(outOfRange.success());
            assertEquals(0, calls.get());
            assertEquals(1, rangeStack.getCount());

            // No permission -> does not invoke place action or consume
            ItemStack permStack = BlueprintItem.createStack(marketId);
            var noPerm = BuildingPlacementHandler.executePlacement(
                    permStack, marketId, false, true, false,
                    () -> {
                        calls.incrementAndGet();
                        return new TownBuildingService.PlacementResult(true, List.of(), Optional.empty(), Optional.empty(), 0, 0, 0);
                    });
            assertFalse(noPerm.success());
            assertEquals(0, calls.get());
            assertEquals(1, permStack.getCount());

            // Mismatched blueprint ID or non-blueprint item -> rejected without calling placeAction
            ItemStack mismatchStack = BlueprintItem.createStack(carpenterId);
            var mismatch = BuildingPlacementHandler.executePlacement(
                    mismatchStack, marketId, false, true, true,
                    () -> {
                        calls.incrementAndGet();
                        return new TownBuildingService.PlacementResult(true, List.of(), Optional.empty(), Optional.empty(), 0, 0, 0);
                    });
            assertFalse(mismatch.success());
            assertEquals(0, calls.get());
            assertEquals(1, mismatchStack.getCount());

            ItemStack wrongItem = new ItemStack(harvestfestival.crops.CropContent.TURNIP.get());
            var notBlueprint = BuildingPlacementHandler.executePlacement(
                    wrongItem, marketId, false, true, true,
                    () -> {
                        calls.incrementAndGet();
                        return new TownBuildingService.PlacementResult(true, List.of(), Optional.empty(), Optional.empty(), 0, 0, 0);
                    });
            assertFalse(notBlueprint.success());
            assertEquals(0, calls.get());

            var emptyItem = BuildingPlacementHandler.executePlacement(
                    ItemStack.EMPTY, marketId, false, true, true,
                    () -> {
                        calls.incrementAndGet();
                        return new TownBuildingService.PlacementResult(true, List.of(), Optional.empty(), Optional.empty(), 0, 0, 0);
                    });
            assertFalse(emptyItem.success());
            assertEquals(0, calls.get());
        }
    }

    private Resource classpathResource(String classpath) {
        return new Resource(null, () -> {
            InputStream in = getClass().getClassLoader().getResourceAsStream(classpath);
            if (in == null) {
                throw new IOException("Missing resource: " + classpath);
            }
            return in;
        });
    }
}
