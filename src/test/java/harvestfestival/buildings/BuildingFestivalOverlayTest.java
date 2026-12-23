package harvestfestival.buildings;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import harvestfestival.calendar.FestivalChangedEvent;
import harvestfestival.calendar.FestivalDefinition;
import harvestfestival.calendar.Season;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BuildingFestivalOverlayTest {
    private static final List<String> OVERLAY_NAMES = List.of(
            "none", "chicken", "cooking", "cow", "harvest",
            "new_years", "new_years_eve", "sheep", "starry_night");

    @Test
    void loadsAllNineFestivalOverlaysAndResolvesSwapAndDemolitionPlans() throws IOException {
        List<String> warnings = new ArrayList<>();
        Map<Identifier, Resource> resources = new LinkedHashMap<>();
        for (String name : OVERLAY_NAMES) {
            resources.put(
                    Identifier.parse("harvestfestival:festival_overlays/" + name + ".json"),
                    classpathResource("data/harvestfestival/festival_overlays/" + name + ".json"));
        }

        Map<Identifier, FestivalOverlayDefinition> overlays =
                FestivalOverlayRegistry.read(resources, warnings::add);
        assertTrue(warnings.isEmpty(), "Unexpected warnings loading festival overlays: " + warnings);
        assertEquals(9, overlays.size());

        // Verify expected block counts and vanilla substitutions
        assertEquals(93, overlays.get(FestivalOverlayRegistry.NONE_ID).template().blocks().size());
        assertEquals(488, overlays.get(Identifier.parse("harvestfestival:cooking")).template().blocks().size());
        assertEquals(711, overlays.get(Identifier.parse("harvestfestival:cow")).template().blocks().size());
        assertEquals(1052, overlays.get(Identifier.parse("harvestfestival:sheep")).template().blocks().size());
        assertEquals(24, overlays.get(Identifier.parse("harvestfestival:chicken")).template().blocks().size());

        assertEquals(4L, overlays.get(Identifier.parse("harvestfestival:cooking")).template().blocks().stream()
                .filter(e -> e.state().is(Blocks.HEAVY_WEIGHTED_PRESSURE_PLATE)).count());
        for (int x = 8; x <= 11; x++) {
            BlockPos counterPos = new BlockPos(x, 2, 22);
            BlockState counterState = overlays.get(Identifier.parse("harvestfestival:cooking")).template().blocks().stream()
                    .filter(e -> e.pos().equals(counterPos))
                    .findFirst().orElseThrow().state();
            assertTrue(counterState.is(Blocks.SPRUCE_PLANKS), "Expected spruce_planks at " + counterPos);
        }
        assertEquals(4L, overlays.get(Identifier.parse("harvestfestival:cow")).template().blocks().stream()
                .filter(e -> e.state().is(Blocks.COMPOSTER)).count());
        assertEquals(4L, overlays.get(Identifier.parse("harvestfestival:sheep")).template().blocks().stream()
                .filter(e -> e.state().is(Blocks.COMPOSTER)).count());

        // Load real festivals base template
        List<String> baseWarnings = new ArrayList<>();
        Map<Identifier, BuildingDefinition> baseDefs = BuildingRegistry.read(
                Map.of(Identifier.parse("harvestfestival:buildings/festivals.json"),
                        classpathResource("data/harvestfestival/buildings/festivals.json")),
                baseWarnings::add);
        assertTrue(baseWarnings.isEmpty(), "Unexpected warnings loading festivals.json: " + baseWarnings);
        BuildingTemplate baseTemplate = baseDefs.get(BuildingFestivalGrounds.FESTIVALS_BUILDING_ID).template();

        // resolveOverlayId behavior
        FestivalDefinition cookingDef = new FestivalDefinition(
                Identifier.parse("harvestfestival:cooking"), Season.SPRING, 22, "harvestfestival.festival.cooking");
        FestivalDefinition noGroundsDef = new FestivalDefinition(
                Identifier.parse("harvestfestival:cooking"), Season.SPRING, 22, "harvestfestival.festival.cooking", false, false);
        FestivalDefinition missingOverlayDef = new FestivalDefinition(
                Identifier.parse("harvestfestival:unlisted"), Season.WINTER, 1, "harvestfestival.festival.unlisted");
        assertTrue(cookingDef.affectsFestivalGrounds());
        assertEquals(FestivalOverlayRegistry.NONE_ID,
                BuildingFestivalGrounds.resolveOverlayId(Optional.empty(), id -> Optional.ofNullable(overlays.get(id))));
        assertEquals(Identifier.parse("harvestfestival:cooking"),
                BuildingFestivalGrounds.resolveOverlayId(Optional.of(cookingDef), id -> Optional.ofNullable(overlays.get(id))));
        assertEquals(FestivalOverlayRegistry.NONE_ID,
                BuildingFestivalGrounds.resolveOverlayId(Optional.of(noGroundsDef), id -> Optional.ofNullable(overlays.get(id))));
        assertEquals(FestivalOverlayRegistry.NONE_ID,
                BuildingFestivalGrounds.resolveOverlayId(Optional.of(missingOverlayDef), id -> Optional.ofNullable(overlays.get(id))));

        // Swap removal plan restores overlapping base blocks for 'none' (5 dark_oak_log) and 'sheep' (2 leaves)
        BlockPos origin = new BlockPos(50, 64, 50);
        BuildingTemplate noneTemplate = overlays.get(FestivalOverlayRegistry.NONE_ID).template();
        BuildingTemplate sheepTemplate = overlays.get(Identifier.parse("harvestfestival:sheep")).template();
        for (Rotation rot : Rotation.values()) {
            List<BuildingFestivalGrounds.RemovalStep> noneSwap =
                    BuildingFestivalGrounds.collectOverlayRemovalPlan(noneTemplate, Optional.of(baseTemplate), origin, rot);
            assertEquals(noneTemplate.blocks().size(), noneSwap.size());
            long restoredNone = noneSwap.stream().filter(step -> !step.replacementState().isAir()).count();
            assertEquals(5L, restoredNone, "Expected 5 overlapping dark_oak_log blocks restored for none rot " + rot);

            // First block removed must be the last DECORATE block
            List<BuildingTemplate.BlockEntry> noneDecor = noneTemplate.blocksForStage(BuildingStage.DECORATE);
            assertEquals(
                    BuildingTemplate.transformPos(origin, noneDecor.getLast().pos(), rot),
                    noneSwap.getFirst().worldPos());

            // Demolition plan (no base template) clears everything to AIR
            List<BuildingFestivalGrounds.RemovalStep> noneDemo =
                    BuildingFestivalGrounds.collectOverlayRemovalPlan(noneTemplate, Optional.empty(), origin, rot);
            assertTrue(noneDemo.stream().allMatch(step -> step.replacementState().isAir()));

            List<BuildingFestivalGrounds.RemovalStep> sheepSwap =
                    BuildingFestivalGrounds.collectOverlayRemovalPlan(sheepTemplate, Optional.of(baseTemplate), origin, rot);
            assertEquals(sheepTemplate.blocks().size(), sheepSwap.size());
            long restoredSheep = sheepSwap.stream().filter(step -> !step.replacementState().isAir()).count();
            assertEquals(2L, restoredSheep, "Expected 2 overlapping leaf blocks restored for sheep rot " + rot);
        }

        // Verify FestivalDefinition CODEC supports affects_festival_grounds with default true
        JsonObject defaultJson = JsonParser.parseString("""
                {
                  "id": "harvestfestival:custom",
                  "season": "spring",
                  "day": 5,
                  "name_key": "harvestfestival.festival.custom"
                }
                """).getAsJsonObject();
        assertTrue(FestivalDefinition.CODEC.parse(JsonOps.INSTANCE, defaultJson).getOrThrow().affectsFestivalGrounds());
        defaultJson.addProperty("affects_festival_grounds", false);
        assertFalse(FestivalDefinition.CODEC.parse(JsonOps.INSTANCE, defaultJson).getOrThrow().affectsFestivalGrounds());

        // Verify FestivalChangedEvent carries previous and current festivals
        FestivalChangedEvent evt = new FestivalChangedEvent(null, Optional.empty(), Optional.of(cookingDef));
        assertTrue(evt.getPreviousFestival().isEmpty());
        assertEquals(Optional.of(cookingDef), evt.getCurrentFestival());

        // Sanity check that real festival JSON files still parse
        try (InputStream in = getClass().getClassLoader().getResourceAsStream("data/harvestfestival/festivals/cooking.json")) {
            assertNotNull(in);
            JsonObject cookJson = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            assertTrue(FestivalDefinition.CODEC.parse(JsonOps.INSTANCE, cookJson).getOrThrow().affectsFestivalGrounds());
        }
    }

    private Resource classpathResource(String classpath) {
        return new Resource(DummyPack.INSTANCE, () -> {
            InputStream in = getClass().getClassLoader().getResourceAsStream(classpath);
            if (in == null) {
                throw new IOException("Missing resource: " + classpath);
            }
            return in;
        });
    }

    private static final class DummyPack implements PackResources {
        static final DummyPack INSTANCE = new DummyPack();

        @Override public net.minecraft.server.packs.resources.IoSupplier<InputStream> getRootResource(String... paths) { return null; }
        @Override public net.minecraft.server.packs.resources.IoSupplier<InputStream> getResource(net.minecraft.server.packs.PackType type, Identifier location) { return null; }
        @Override public void listResources(net.minecraft.server.packs.PackType type, String namespace, String path, ResourceOutput output) {}
        @Override public Set<String> getNamespaces(net.minecraft.server.packs.PackType type) { return Set.of("harvestfestival"); }
        @Override public <T> T getMetadataSection(net.minecraft.server.packs.metadata.MetadataSectionType<T> serializer) { return null; }
        @Override public net.minecraft.server.packs.PackLocationInfo location() { return new net.minecraft.server.packs.PackLocationInfo("test", Component.literal("test"), net.minecraft.server.packs.repository.PackSource.DEFAULT, Optional.empty()); }
        @Override public void close() {}
    }
}
