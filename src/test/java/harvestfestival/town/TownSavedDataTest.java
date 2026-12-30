package harvestfestival.town;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Rotation;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TownSavedDataTest {
    @Test
    void codecRoundTripsTownsCentersAndAnchorsAcrossNbtAndJson() {
        var data = new TownSavedData();
        Town first = data.createTown(new BlockPos(10, 64, -20));
        assertTrue(data.setAnchor(first.id(), "Carpenter.Door", new BlockPos(15, 64, -18), Direction.EAST));
        assertTrue(data.setAnchor(first.id(), "park.centre", new BlockPos(-5, 65, 12), Direction.SOUTH));

        Town second = data.createTown(new BlockPos(600, 70, 600));
        assertTrue(data.setAnchor(second.id(), "pond.pier", new BlockPos(612, 63, 595), Direction.WEST));

        Tag nbtTag = TownSavedData.CODEC.encodeStart(NbtOps.INSTANCE, data).getOrThrow();
        TownSavedData decodedNbt = TownSavedData.CODEC.parse(NbtOps.INSTANCE, nbtTag).getOrThrow();
        assertEquals(2, decodedNbt.all().size());

        Town decodedFirst = decodedNbt.findById(first.id()).orElseThrow();
        assertEquals(new BlockPos(10, 64, -20), decodedFirst.center());
        assertEquals(new TownAnchor(new BlockPos(15, 64, -18), Direction.EAST),
                decodedFirst.anchor("carpenter.door").orElseThrow());
        assertEquals(new TownAnchor(new BlockPos(-5, 65, 12), Direction.SOUTH),
                decodedFirst.anchor("PARK.CENTRE").orElseThrow());

        var json = TownSavedData.CODEC.encodeStart(JsonOps.INSTANCE, decodedNbt).getOrThrow();
        TownSavedData decodedJson = TownSavedData.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
        Town decodedSecond = decodedJson.findById(second.id()).orElseThrow();
        assertEquals(new BlockPos(600, 70, 600), decodedSecond.center());
        assertEquals(new TownAnchor(new BlockPos(612, 63, 595), Direction.WEST),
                decodedSecond.anchor("pond.pier").orElseThrow());
    }

    @Test
    void findClosestRespectsRangeLimitAndBreaksTiesByDistance() {
        var data = new TownSavedData();
        Town nearOrigin = data.createTown(new BlockPos(0, 64, 0));
        Town eastTown = data.createTown(new BlockPos(300, 64, 0));

        assertEquals(Optional.of(nearOrigin), data.findClosest(new BlockPos(100, 64, 0)));
        assertEquals(Optional.of(nearOrigin), data.findClosest(new BlockPos(0, 64, 256)));
        assertEquals(Optional.of(eastTown), data.findClosest(new BlockPos(200, 64, 0)));
        assertTrue(data.findClosest(new BlockPos(0, 64, 257)).isEmpty());

        assertSame(nearOrigin, data.getOrCreateTown(new BlockPos(10, 64, 10)));
        Town createdFar = data.getOrCreateTown(new BlockPos(1000, 64, 1000));
        assertEquals(3, data.all().size());
        assertEquals(new BlockPos(1000, 64, 1000), createdFar.center());
    }

    @Test
    void anchorMutationsNormalizeKeysClampVerticalFacingAndUpdateCenter() {
        var data = new TownSavedData();
        Town town = data.createTown(new BlockPos(0, 64, 0));

        assertTrue(data.setAnchor(town.id(), "  Market.Front ", new BlockPos(4, 65, 8), Direction.UP));
        assertEquals(new TownAnchor(new BlockPos(4, 65, 8), Direction.NORTH),
                data.findById(town.id()).orElseThrow().anchor("market.front").orElseThrow());

        assertTrue(data.setCenter(town.id(), new BlockPos(12, 66, -4)));
        assertEquals(new BlockPos(12, 66, -4), data.findById(town.id()).orElseThrow().center());
        assertTrue(data.findById(town.id()).orElseThrow().anchor("market.front").isPresent());

        assertTrue(data.removeAnchor(town.id(), "MARKET.FRONT"));
        assertFalse(data.removeAnchor(town.id(), "market.front"));
        assertTrue(data.findById(town.id()).orElseThrow().anchors().isEmpty());

        assertFalse(data.setAnchor(UUID.randomUUID(), "missing", BlockPos.ZERO, Direction.NORTH));
        assertThrows(IllegalArgumentException.class, () -> Town.normalizeLocation("   "));
        assertThrows(IllegalArgumentException.class, () -> Town.normalizeLocation("bad name"));
    }

    @Test
    void inhabitantsPersistAcrossCodecsPreserveOnAnchorEditsAndTrackDeath() {
        var data = new TownSavedData();
        Town town = data.createTown(new BlockPos(20, 64, 30));
        Identifier yulif = Identifier.parse("harvestfestival:yulif");
        Identifier jade = Identifier.parse("harvestfestival:jade");
        UUID yulifUuid = UUID.randomUUID();
        UUID jadeUuid = UUID.randomUUID();
        UUID wrongUuid = UUID.randomUUID();

        assertTrue(data.registerInhabitant(town.id(), yulif, yulifUuid));
        assertFalse(data.registerInhabitant(town.id(), yulif, yulifUuid));
        assertTrue(data.registerInhabitant(town.id(), jade, jadeUuid));

        // Wrong UUID must not mark living inhabitant dead
        assertFalse(data.markInhabitantDead(town.id(), yulif, wrongUuid));
        assertTrue(data.markInhabitantDead(town.id(), jade, jadeUuid));
        assertFalse(data.markInhabitantDead(town.id(), jade, jadeUuid));

        // Mutating center/anchors must preserve inhabitants
        assertTrue(data.setAnchor(town.id(), "carpenter.downstairs", new BlockPos(25, 64, 32), Direction.NORTH));
        assertTrue(data.setCenter(town.id(), new BlockPos(22, 64, 31)));
        assertTrue(data.removeAnchor(town.id(), "carpenter.downstairs"));

        Tag nbtTag = TownSavedData.CODEC.encodeStart(NbtOps.INSTANCE, data).getOrThrow();
        TownSavedData decodedNbt = TownSavedData.CODEC.parse(NbtOps.INSTANCE, nbtTag).getOrThrow();
        JsonElement json = TownSavedData.CODEC.encodeStart(JsonOps.INSTANCE, decodedNbt).getOrThrow();
        TownSavedData decodedJson = TownSavedData.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();

        Town reloaded = decodedJson.findById(town.id()).orElseThrow();
        assertTrue(reloaded.hasInhabitant(yulif));
        assertEquals(Optional.of(yulifUuid), reloaded.inhabitantUuid(yulif));
        assertTrue(reloaded.hasInhabitant(jade));
        assertEquals(Optional.empty(), reloaded.inhabitantUuid(jade));

        assertTrue(decodedJson.removeInhabitant(town.id(), jade));
        assertFalse(decodedJson.findById(town.id()).orElseThrow().hasInhabitant(jade));

        // Legacy saves without "inhabitants" still decode cleanly
        var legacyJson = new Gson().fromJson(
                "{\"towns\":[{\"id\":\"" + UUID.randomUUID() + "\",\"center\":[0,64,0],\"anchors\":{}}]}",
                JsonElement.class);
        TownSavedData legacyDecoded = TownSavedData.CODEC.parse(JsonOps.INSTANCE, legacyJson).getOrThrow();
        assertEquals(1, legacyDecoded.all().size());
        assertTrue(legacyDecoded.all().iterator().next().inhabitants().isEmpty());
    }

    @Test
    void buildingsPersistAcrossCodecsPreserveOnEditsAndStayBackwardCompatible() {
        var data = new TownSavedData();
        Town town = data.createTown(new BlockPos(0, 64, 0));
        Identifier carpenter = Identifier.parse("harvestfestival:carpenter");
        Identifier supermarket = Identifier.parse("harvestfestival:supermarket");
        Identifier yulif = Identifier.parse("harvestfestival:yulif");

        assertTrue(data.setAnchor(town.id(), "carpenter.entrance", new BlockPos(8, 64, 3), Direction.EAST));
        assertTrue(data.registerInhabitant(town.id(), yulif, UUID.randomUUID()));

        var builtCarpenter = new TownBuildingRecord(carpenter, new BlockPos(0, 63, 0), Rotation.CLOCKWISE_90, true);
        var queuedMarket = new TownBuildingRecord(supermarket, new BlockPos(20, 63, 0), Rotation.CLOCKWISE_180, false);

        assertTrue(data.addBuilding(town.id(), builtCarpenter));
        assertFalse(data.addBuilding(town.id(), builtCarpenter));
        assertTrue(data.addBuilding(town.id(), queuedMarket));

        Town snapshot = data.findById(town.id()).orElseThrow();
        assertTrue(snapshot.hasBuilding(carpenter));
        assertTrue(snapshot.hasBuiltBuilding(carpenter));
        assertFalse(snapshot.isBuildingInProgress(carpenter));
        assertTrue(snapshot.hasBuilding(supermarket));
        assertFalse(snapshot.hasBuiltBuilding(supermarket));
        assertTrue(snapshot.isBuildingInProgress(supermarket));

        assertTrue(data.setBuildingBuilt(town.id(), supermarket, new BlockPos(20, 63, 0), true));
        assertFalse(data.setBuildingBuilt(town.id(), supermarket, new BlockPos(20, 63, 0), true));
        assertTrue(data.findById(town.id()).orElseThrow().hasBuiltBuilding(supermarket));

        // Mutating center/anchors/inhabitants must preserve buildings
        assertTrue(data.setCenter(town.id(), new BlockPos(4, 64, 4)));
        assertTrue(data.setAnchor(town.id(), "park.centre", new BlockPos(10, 64, 10), Direction.SOUTH));
        assertTrue(data.removeAnchor(town.id(), "park.centre"));
        assertTrue(data.markInhabitantDead(town.id(), yulif, null));
        assertTrue(data.removeInhabitant(town.id(), yulif));
        assertEquals(2, data.findById(town.id()).orElseThrow().buildings().size());

        // Round-trip through NBT and JSON codecs
        Tag nbtTag = TownSavedData.CODEC.encodeStart(NbtOps.INSTANCE, data).getOrThrow();
        TownSavedData decodedNbt = TownSavedData.CODEC.parse(NbtOps.INSTANCE, nbtTag).getOrThrow();
        JsonElement json = TownSavedData.CODEC.encodeStart(JsonOps.INSTANCE, decodedNbt).getOrThrow();
        TownSavedData decodedJson = TownSavedData.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();

        Town reloaded = decodedJson.findById(town.id()).orElseThrow();
        assertEquals(2, reloaded.buildings().size());
        assertEquals(builtCarpenter, reloaded.building(carpenter).orElseThrow());
        assertEquals(Rotation.CLOCKWISE_180, reloaded.building(supermarket).orElseThrow().rotation());
        assertTrue(reloaded.building(supermarket).orElseThrow().built());

        assertTrue(decodedJson.removeBuilding(town.id(), supermarket));
        assertFalse(decodedJson.removeBuilding(town.id(), supermarket));
        assertEquals(1, decodedJson.findById(town.id()).orElseThrow().buildings().size());

        // Legacy saves without "buildings" field still decode cleanly
        var legacyJson = new Gson().fromJson(
                "{\"towns\":[{\"id\":\"" + UUID.randomUUID() + "\",\"center\":[0,64,0],\"anchors\":{},\"inhabitants\":[]}]}",
                JsonElement.class);
        TownSavedData legacyDecoded = TownSavedData.CODEC.parse(JsonOps.INSTANCE, legacyJson).getOrThrow();
        assertEquals(1, legacyDecoded.all().size());
        assertTrue(legacyDecoded.all().iterator().next().buildings().isEmpty());

        // ensureInhabitant adds empty slot only when missing without overwriting existing UUID
        UUID liveUuid = UUID.randomUUID();
        assertTrue(data.ensureInhabitant(town.id(), yulif));
        assertFalse(data.ensureInhabitant(town.id(), yulif));
        assertTrue(data.findById(town.id()).orElseThrow().hasInhabitant(yulif));
        assertTrue(data.findById(town.id()).orElseThrow().inhabitantUuid(yulif).isEmpty());
        assertTrue(data.registerInhabitant(town.id(), yulif, liveUuid));
        assertFalse(data.ensureInhabitant(town.id(), yulif));
        assertEquals(Optional.of(liveUuid), data.findById(town.id()).orElseThrow().inhabitantUuid(yulif));
    }

    @Test
    void mineIdsPersistSequentiallyRequireBuildingAndStayBackwardCompatible() {
        var data = new TownSavedData();
        Town first = data.createTown(new BlockPos(0, 64, 0));
        Town second = data.createTown(new BlockPos(600, 64, 0));

        assertEquals(0, data.findMineId(first.id()).orElse(-1));
        assertEquals(1, data.findMineId(second.id()).orElse(-1));
        assertEquals(Optional.of(first.id()), data.findTownIdByMineId(0));
        assertEquals(Optional.of(second), data.findTownByMineId(1));
        assertEquals(0, data.getOrAssignMineId(first.id()));
        assertEquals(-1, data.getOrAssignMineId(UUID.randomUUID()));

        Identifier miningHill = Identifier.parse("harvestfestival:mining_hill");
        assertEquals(-1, data.getMineIdForBuilding(new BlockPos(5, 64, 5), miningHill));
        assertTrue(data.addBuilding(first.id(), new TownBuildingRecord(miningHill, new BlockPos(5, 64, 5), Rotation.NONE, true)));
        assertEquals(0, data.getMineIdForBuilding(new BlockPos(5, 64, 5), miningHill));
        assertEquals(-1, data.getMineIdForBuilding(new BlockPos(605, 64, 5), miningHill));
        assertEquals(-1, data.getMineIdForBuilding(new BlockPos(300, 64, 300), miningHill));

        Tag nbtTag = TownSavedData.CODEC.encodeStart(NbtOps.INSTANCE, data).getOrThrow();
        TownSavedData decodedNbt = TownSavedData.CODEC.parse(NbtOps.INSTANCE, nbtTag).getOrThrow();
        assertEquals(0, decodedNbt.findMineId(first.id()).orElse(-1));
        assertEquals(1, decodedNbt.findMineId(second.id()).orElse(-1));
        assertEquals(Optional.of(second.id()), decodedNbt.findTownIdByMineId(1));

        // Legacy save without "mine_ids" still decodes cleanly and assigns on demand
        UUID legacyId = UUID.randomUUID();
        var legacyJson = new Gson().fromJson(
                "{\"towns\":[{\"id\":\"" + legacyId + "\",\"center\":[0,64,0],\"anchors\":{}}]}",
                JsonElement.class);
        TownSavedData legacyDecoded = TownSavedData.CODEC.parse(JsonOps.INSTANCE, legacyJson).getOrThrow();
        assertTrue(legacyDecoded.findMineId(legacyId).isEmpty());
        assertEquals(0, legacyDecoded.getOrAssignMineId(legacyId));
        assertEquals(Optional.of(legacyId), legacyDecoded.findTownIdByMineId(0));
    }

    @Test
    void townLettersPersistAcrossCodecsAndStayBackwardCompatible() {
        var data = new TownSavedData();
        Town first = data.createTown(new BlockPos(0, 64, 0));
        Town second = data.createTown(new BlockPos(600, 64, 0));
        Identifier newYears = Identifier.parse("harvestfestival:new_years");
        Identifier harvest = Identifier.parse("harvestfestival:harvest");

        assertFalse(data.hasLetters(first.id()));
        assertFalse(data.addLetter(UUID.randomUUID(), newYears));
        assertTrue(data.addLetter(first.id(), newYears));
        assertTrue(data.addLetter(first.id(), harvest));
        assertTrue(data.hasLetters(first.id()));
        assertEquals(0, data.getLetters(first.id()).get(newYears));
        assertFalse(data.hasLetters(second.id()));

        assertTrue(data.updateLetters(first.id(), java.util.Map.of(newYears, 2, harvest, 5)));
        assertFalse(data.updateLetters(first.id(), java.util.Map.of(newYears, 2, harvest, 5)));

        // Editing town properties must preserve letters stored in TownSavedData
        assertTrue(data.setCenter(first.id(), new BlockPos(4, 65, 4)));
        assertTrue(data.setAnchor(first.id(), "park.centre", new BlockPos(8, 64, 8), Direction.SOUTH));
        assertEquals(2, data.getLetters(first.id()).get(newYears));

        Tag nbtTag = TownSavedData.CODEC.encodeStart(NbtOps.INSTANCE, data).getOrThrow();
        TownSavedData decodedNbt = TownSavedData.CODEC.parse(NbtOps.INSTANCE, nbtTag).getOrThrow();
        assertEquals(java.util.Map.of(newYears, 2, harvest, 5), decodedNbt.getLetters(first.id()));
        assertTrue(decodedNbt.getLetters(second.id()).isEmpty());

        JsonElement json = TownSavedData.CODEC.encodeStart(JsonOps.INSTANCE, decodedNbt).getOrThrow();
        TownSavedData decodedJson = TownSavedData.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
        assertEquals(java.util.Map.of(newYears, 2, harvest, 5), decodedJson.getLetters(first.id()));

        assertTrue(decodedJson.removeLetter(first.id(), newYears));
        assertFalse(decodedJson.removeLetter(first.id(), newYears));
        assertEquals(1, decodedJson.getLetters(first.id()).size());
        assertTrue(decodedJson.clearLetters(first.id()));
        assertFalse(decodedJson.hasLetters(first.id()));
        assertFalse(decodedJson.clearLetters(first.id()));

        // Legacy save without "town_letters" still decodes cleanly
        UUID legacyId = UUID.randomUUID();
        var legacyJson = new Gson().fromJson(
                "{\"towns\":[{\"id\":\"" + legacyId + "\",\"center\":[0,64,0],\"anchors\":{}}]}",
                JsonElement.class);
        TownSavedData legacyDecoded = TownSavedData.CODEC.parse(JsonOps.INSTANCE, legacyJson).getOrThrow();
        assertFalse(legacyDecoded.hasLetters(legacyId));
        assertTrue(legacyDecoded.getLetters(legacyId).isEmpty());
    }

    @Test
    void dailyQuestDataPersistsAcrossCodecsAndStaysBackwardCompatible() {
        var data = new TownSavedData();
        Town town = data.createTown(new BlockPos(0, 64, 0));
        assertEquals(TownDailyQuestData.EMPTY, data.getDailyQuestData(town.id()));

        var offered = new TownDailyQuestData.Entry("collect_materials", 64, 0, true, false, "", 12L);
        var activeSlay = new TownDailyQuestData.Entry("slay", 5, 2, false, false, "harvestfestival:dark_cow", 10L);
        var questData = new TownDailyQuestData(
                Optional.of(offered),
                java.util.List.of(activeSlay),
                java.util.Map.of("collect_crops", 11L, "slay", 8L));

        assertTrue(data.setDailyQuestData(town.id(), questData));
        assertFalse(data.setDailyQuestData(town.id(), questData));
        assertFalse(data.setDailyQuestData(UUID.randomUUID(), questData));

        // Mutating town properties must preserve daily_quests
        assertTrue(data.setCenter(town.id(), new BlockPos(5, 65, 5)));
        assertTrue(data.setAnchor(town.id(), "townhall.door", new BlockPos(10, 64, 10), Direction.EAST));
        assertEquals(questData, data.getDailyQuestData(town.id()));

        Tag nbtTag = TownSavedData.CODEC.encodeStart(NbtOps.INSTANCE, data).getOrThrow();
        TownSavedData decodedNbt = TownSavedData.CODEC.parse(NbtOps.INSTANCE, nbtTag).getOrThrow();
        assertEquals(questData, decodedNbt.getDailyQuestData(town.id()));

        JsonElement json = TownSavedData.CODEC.encodeStart(JsonOps.INSTANCE, decodedNbt).getOrThrow();
        TownSavedData decodedJson = TownSavedData.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
        assertEquals(questData, decodedJson.getDailyQuestData(town.id()));

        assertTrue(decodedJson.clearDailyQuestData(town.id()));
        assertFalse(decodedJson.clearDailyQuestData(town.id()));
        assertTrue(decodedJson.getDailyQuestData(town.id()).isEmpty());

        // Legacy save without "daily_quests" still decodes cleanly
        UUID legacyId = UUID.randomUUID();
        var legacyJson = new Gson().fromJson(
                "{\"towns\":[{\"id\":\"" + legacyId + "\",\"center\":[0,64,0],\"anchors\":{}}]}",
                JsonElement.class);
        TownSavedData legacyDecoded = TownSavedData.CODEC.parse(JsonOps.INSTANCE, legacyJson).getOrThrow();
        assertTrue(legacyDecoded.getDailyQuestData(legacyId).isEmpty());
    }
}
