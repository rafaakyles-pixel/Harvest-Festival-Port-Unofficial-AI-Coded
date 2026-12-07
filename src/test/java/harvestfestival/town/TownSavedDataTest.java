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
}
