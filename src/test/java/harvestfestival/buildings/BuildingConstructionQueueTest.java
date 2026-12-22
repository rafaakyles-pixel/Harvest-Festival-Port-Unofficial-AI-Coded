package harvestfestival.buildings;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import harvestfestival.npcs.NpcDialogueText;
import harvestfestival.town.TownAnchor;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BuildingConstructionQueueTest {
    private static BuildingDefinition sampleDefinition() {
        List<BuildingTemplate.BlockEntry> blocks = List.of(
                new BuildingTemplate.BlockEntry(new BlockPos(0, 0, 0), Blocks.STONE.defaultBlockState(), BuildingStage.BUILD, List.of(), Optional.empty(), false),
                new BuildingTemplate.BlockEntry(new BlockPos(0, 1, 0), Blocks.OAK_PLANKS.defaultBlockState(), BuildingStage.BUILD, List.of(), Optional.empty(), false),
                new BuildingTemplate.BlockEntry(new BlockPos(0, 2, 0), Blocks.TORCH.defaultBlockState(), BuildingStage.DECORATE, List.of(), Optional.empty(), false)
        );
        List<BuildingTemplate.AnchorEntry> anchors = List.of(
                new BuildingTemplate.AnchorEntry("test.door", new BlockPos(0, 1, 0), Direction.EAST, Optional.empty()),
                new BuildingTemplate.AnchorEntry("test.npc", new BlockPos(1, 1, 0), Direction.NORTH, Optional.of(Identifier.parse("harvestfestival:jade")))
        );
        List<BuildingTemplate.DecorationEntityEntry> entities = List.of(
                new BuildingTemplate.DecorationEntityEntry(
                        BuildingTemplate.DecorationEntityEntry.KIND_ITEM_FRAME,
                        new BlockPos(0, 1, 1),
                        Direction.SOUTH,
                        Optional.of(Identifier.parse("minecraft:oak_trapdoor")),
                        0,
                        Optional.empty())
        );
        return new BuildingDefinition(
                Identifier.parse("harvestfestival:test_build"),
                "harvestfestival.structures.carpenter",
                "harvestfestival.structures.carpenter.tooltip",
                0, -1, 0,
                Direction.EAST,
                false,
                15L,
                List.of(Identifier.parse("harvestfestival:yulif"), Identifier.parse("harvestfestival:jade")),
                List.of(),
                Optional.of("test.door"),
                Blocks.COBBLESTONE.defaultBlockState(),
                64,
                new BuildingTemplate(blocks, anchors, entities));
    }

    @Test
    void jobAdvancesThroughAllPhasesSkipsEmptyPhasesAndComputesProgressAndReach() {
        UUID townId = UUID.randomUUID();
        BuildingDefinition def = sampleDefinition();
        BlockPos origin = new BlockPos(10, 64, 20);

        // With foundation -> starts at FOUNDATION
        BuildingConstructionJob job = BuildingConstructionJob.start(
                townId, def.id(), origin, Rotation.NONE, List.of(new BlockPos(10, 63, 20)));
        assertEquals(BuildingConstructionPhase.FOUNDATION, job.phase());
        assertEquals(0, job.stepIndex());
        assertEquals(6, job.totalSteps(def)); // 1 foundation + 2 build + 1 decorate + 1 entity + 1 move_in
        assertEquals(0, job.progressPercent(def));
        assertEquals(new BlockPos(10, 63, 20), job.currentTargetPos(def));
        assertEquals(BuildingConstructionJob.FLOOR_REACH_DISTANCE_SQR, job.reachDistanceSqr(def));

        job = job.advance(2, 1, 1);
        assertEquals(BuildingConstructionPhase.BUILD, job.phase());
        assertEquals(0, job.stepIndex());
        assertEquals(new BlockPos(10, 64, 20), job.currentTargetPos(def));
        assertEquals(BuildingConstructionJob.FLOOR_REACH_DISTANCE_SQR, job.reachDistanceSqr(def));

        job = job.advance(2, 1, 1);
        assertEquals(BuildingConstructionPhase.BUILD, job.phase());
        assertEquals(1, job.stepIndex());
        assertEquals(BuildingConstructionJob.FLOOR_REACH_DISTANCE_SQR, job.reachDistanceSqr(def)); // localY=1 <= -(-1)

        job = job.advance(2, 1, 1);
        assertEquals(BuildingConstructionPhase.DECORATE, job.phase());
        assertEquals(0, job.stepIndex());
        assertEquals(BuildingConstructionJob.UPPER_REACH_DISTANCE_SQR, job.reachDistanceSqr(def)); // localY=2 > 1

        job = job.advance(2, 1, 1);
        assertEquals(BuildingConstructionPhase.ENTITIES, job.phase());
        assertEquals(0, job.stepIndex());

        job = job.advance(2, 1, 1);
        assertEquals(BuildingConstructionPhase.MOVE_IN, job.phase());
        assertEquals(0, job.stepIndex());
        assertEquals(83, job.progressPercent(def));

        job = job.advance(2, 1, 1);
        assertTrue(job.isFinished());
        assertEquals(100, job.progressPercent(def));

        // Without foundation, decorate, or entities -> skips empty phases straight to MOVE_IN
        BuildingConstructionJob flatJob = BuildingConstructionJob.start(
                townId, def.id(), origin, Rotation.NONE, List.of());
        assertEquals(BuildingConstructionPhase.BUILD, flatJob.phase());
        flatJob = flatJob.advance(1, 0, 0);
        assertEquals(BuildingConstructionPhase.MOVE_IN, flatJob.phase());
        flatJob = flatJob.advance(1, 0, 0);
        assertTrue(flatJob.isFinished());
    }

    @Test
    void queueSavedDataAndJobRoundTripCodecsAndManageFifoOrder() {
        UUID townA = UUID.randomUUID();
        UUID townB = UUID.randomUUID();
        BuildingConstructionJob job1 = BuildingConstructionJob.start(
                townA, Identifier.parse("harvestfestival:carpenter"),
                new BlockPos(0, 64, 0), Rotation.CLOCKWISE_90, List.of(new BlockPos(0, 63, 0)));
        BuildingConstructionJob job2 = BuildingConstructionJob.start(
                townA, Identifier.parse("harvestfestival:supermarket"),
                new BlockPos(30, 64, 0), Rotation.NONE, List.of());
        BuildingConstructionJob jobOther = BuildingConstructionJob.start(
                townB, Identifier.parse("harvestfestival:carpenter"),
                new BlockPos(500, 64, 0), Rotation.CLOCKWISE_180, List.of());

        BuildingQueueSavedData queue = new BuildingQueueSavedData();
        assertTrue(queue.enqueue(job1));
        assertFalse(queue.enqueue(job1), "Duplicate job for same town/building/origin must be ignored");
        assertTrue(queue.enqueue(job2));
        assertTrue(queue.enqueue(jobOther));

        assertTrue(queue.hasActiveJob(townA));
        assertTrue(queue.isBuildingInProgress(townA, Identifier.parse("harvestfestival:supermarket")));
        assertEquals(job1, queue.currentJob(townA).orElseThrow());
        assertEquals(2, queue.jobsForTown(townA).size());

        Tag nbt = BuildingQueueSavedData.CODEC.encodeStart(NbtOps.INSTANCE, queue).getOrThrow();
        BuildingQueueSavedData decodedNbt = BuildingQueueSavedData.CODEC.parse(NbtOps.INSTANCE, nbt).getOrThrow();
        assertEquals(queue.all(), decodedNbt.all());

        var json = BuildingQueueSavedData.CODEC.encodeStart(JsonOps.INSTANCE, queue).getOrThrow();
        BuildingQueueSavedData decodedJson = BuildingQueueSavedData.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
        assertEquals(queue.all(), decodedJson.all());

        // Advance and complete job1 -> job2 becomes current for townA while townB stays intact
        BuildingConstructionJob updated = job1.withStep(BuildingConstructionPhase.DECORATE, 5);
        assertTrue(decodedNbt.updateCurrentJob(townA, updated));
        assertEquals(updated, decodedNbt.currentJob(townA).orElseThrow());
        assertTrue(decodedNbt.completeCurrentJob(townA));
        assertEquals(job2, decodedNbt.currentJob(townA).orElseThrow());
        assertEquals(jobOther, decodedNbt.currentJob(townB).orElseThrow());
    }

    @Test
    void builderGoalHelpersSpawnAnchorResolutionAndTranslationsAreValid() throws IOException {
        // Cadence and teleport thresholds
        assertTrue(BuildingBuilderGoal.shouldStepOnTick(0, 15L, 1));
        assertFalse(BuildingBuilderGoal.shouldStepOnTick(1, 15L, 1));
        assertTrue(BuildingBuilderGoal.shouldStepOnTick(15, 15L, 1));
        assertTrue(BuildingBuilderGoal.shouldStepOnTick(2, 5L, 3));

        assertFalse(BuildingBuilderGoal.shouldTeleportToSite(199, 4095.0D, 32.0D));
        assertTrue(BuildingBuilderGoal.shouldTeleportToSite(200, 10.0D, 0.0D));
        assertTrue(BuildingBuilderGoal.shouldTeleportToSite(0, 4096.0D, 0.0D));
        assertTrue(BuildingBuilderGoal.shouldTeleportToSite(0, 10.0D, 32.1D));

        // Dialogue key formatting with optional building argument
        Map<String, String> lookup = Map.of(
                "harvestfestival.npc.builder.build", "Building %s!",
                "harvestfestival.structures.supermarket", "General Store"
        );
        assertEquals("Building General Store!", NpcDialogueText.formatKeyWithOptionalArg(
                "harvestfestival.npc.builder.build|harvestfestival.structures.supermarket",
                key -> lookup.getOrDefault(key, key), 0L, "", "", "Player", "Yulif"));
        assertEquals("harvestfestival.npc.yulif.greeting1", NpcDialogueText.formatKeyWithOptionalArg(
                "harvestfestival.npc.yulif.greeting1",
                key -> lookup.getOrDefault(key, key), 0L, "", "", "Player", "Yulif"));

        // Spawn anchor resolution against real carpenter & supermarket across all 4 rotations
        Map<Identifier, BuildingDefinition> loaded = BuildingRegistry.read(Map.of(
                Identifier.parse("harvestfestival:buildings/carpenter.json"),
                classpathResource("data/harvestfestival/buildings/carpenter.json"),
                Identifier.parse("harvestfestival:buildings/supermarket.json"),
                classpathResource("data/harvestfestival/buildings/supermarket.json")
        ), msg -> fail("Unexpected warning: " + msg));

        BuildingDefinition carpenter = loaded.get(Identifier.parse("harvestfestival:carpenter"));
        BuildingDefinition market = loaded.get(Identifier.parse("harvestfestival:supermarket"));
        BlockPos origin = new BlockPos(100, 64, 200);

        for (Rotation rot : Rotation.values()) {
            Map<String, TownAnchor> carpAnchors = carpenter.template().resolveAnchors(origin, rot);
            var yulifSpawn = BuildingPlacer.resolveInhabitantSpawnAnchor(
                    carpenter, carpAnchors, BuildingPlacer.YULIF_ID, Optional.of("carpenter.downstairs"), origin, rot);
            assertEquals(carpAnchors.get("carpenter.downstairs").pos(), yulifSpawn.pos());
            var jadeSpawn = BuildingPlacer.resolveInhabitantSpawnAnchor(
                    carpenter, carpAnchors, Identifier.parse("harvestfestival:jade"), Optional.of("jade"), origin, rot);
            assertEquals(carpAnchors.get("jade").pos(), jadeSpawn.pos());

            Map<String, TownAnchor> marketAnchors = market.template().resolveAnchors(origin, rot);
            var jenniSpawn = BuildingPlacer.resolveInhabitantSpawnAnchor(
                    market, marketAnchors, Identifier.parse("harvestfestival:jenni"), Optional.of("market.bedroom"), origin, rot);
            assertEquals(marketAnchors.get("jenni").pos(), jenniSpawn.pos());
            var candiceSpawn = BuildingPlacer.resolveInhabitantSpawnAnchor(
                    market, marketAnchors, Identifier.parse("harvestfestival:candice"), Optional.of("candice"), origin, rot);
            assertEquals(marketAnchors.get("candice").pos(), candiceSpawn.pos());
        }

        // Translation parity en_us / pt_br
        JsonObject en = readJson("assets/harvestfestival/lang/en_us.json");
        JsonObject pt = readJson("assets/harvestfestival/lang/pt_br.json");
        List<String> keys = List.of(
                "harvestfestival.building.preview.queued",
                "harvestfestival.npc.builder.build",
                "harvestfestival.npc.builder.paint",
                "harvestfestival.npc.builder.decorate",
                "harvestfestival.npc.builder.movein",
                "commands.harvestfestival.building.queued",
                "commands.harvestfestival.building.status_empty",
                "commands.harvestfestival.building.status_header",
                "commands.harvestfestival.building.status_entry",
                "commands.harvestfestival.building.no_town"
        );
        for (String key : keys) {
            assertTrue(en.has(key), "Missing en_us key: " + key);
            assertTrue(pt.has(key), "Missing pt_br key: " + key);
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

    private JsonObject readJson(String classpath) throws IOException {
        try (InputStream in = getClass().getClassLoader().getResourceAsStream(classpath)) {
            assertNotNull(in, "Missing resource: " + classpath);
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }
}
