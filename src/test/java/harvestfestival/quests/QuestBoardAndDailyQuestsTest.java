package harvestfestival.quests;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import harvestfestival.calendar.CalendarDate;
import harvestfestival.calendar.Season;
import harvestfestival.crops.CropCatalog;
import harvestfestival.crops.CropTestSupport;
import harvestfestival.quests.QuestWorldBridge.DailyQuestInstance;
import harvestfestival.quests.QuestWorldBridge.DailyQuestType;
import harvestfestival.quests.QuestWorldBridge.TownBoardState;
import harvestfestival.shops.ShopDefinition;
import harvestfestival.shops.ShopRegistry;
import harvestfestival.shops.ShopTransactions;
import io.netty.buffer.Unpooled;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class QuestBoardAndDailyQuestsTest {
    @TempDir
    Path directory;

    private static byte[] readClasspath(String path) throws Exception {
        try (InputStream stream = QuestBoardAndDailyQuestsTest.class.getResourceAsStream(path)) {
            assertNotNull(stream, "Missing classpath resource: " + path);
            return stream.readAllBytes();
        }
    }

    private static String sha256(byte[] bytes) throws Exception {
        return HexFormat.of().withUpperCase().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
    }

    @Test
    void questBoardShapesAssetsBlacklistAndMitTextureHashesMatchOriginal() throws Exception {
        try (var support = new CropTestSupport(directory)) {
            QuestBoardBlock block = QuestContent.QUEST_BOARD.get();
            assertEquals(1.5F, block.defaultDestroyTime());
            assertFalse(block.defaultBlockState().getValue(QuestBoardBlock.ACTIVE));
            assertEquals(Direction.NORTH, block.defaultBlockState().getValue(QuestBoardBlock.FACING));

            assertEquals(new AABB(0.0, 0.0, 0.8, 1.0, 1.0, 1.0), QuestBoardBlock.shapeFor(Direction.NORTH).bounds());
            assertEquals(new AABB(0.0, 0.0, 0.0, 1.0, 1.0, 0.2), QuestBoardBlock.shapeFor(Direction.SOUTH).bounds());
            assertEquals(new AABB(0.0, 0.0, 0.0, 0.2, 1.0, 1.0), QuestBoardBlock.shapeFor(Direction.EAST).bounds());
            assertEquals(new AABB(0.8, 0.0, 0.0, 1.0, 1.0, 1.0), QuestBoardBlock.shapeFor(Direction.WEST).bounds());
        }

        // Verify axe mineable tag and gift blacklist
        Gson gson = new Gson();
        JsonObject axeTag = gson.fromJson(
                new String(readClasspath("/data/minecraft/tags/block/mineable/axe.json"), StandardCharsets.UTF_8),
                JsonObject.class);
        assertTrue(containsString(axeTag.getAsJsonArray("values"), "harvestfestival:quest_board"));

        JsonObject blacklist = gson.fromJson(
                new String(readClasspath("/data/harvestfestival/tags/item/gifts/blacklist.json"), StandardCharsets.UTF_8),
                JsonObject.class);
        assertTrue(containsString(blacklist.getAsJsonArray("values"), "harvestfestival:quest_board"));

        // Verify blockstate, models, item model, and loot table reference block/sign_* (never models/sign_*)
        JsonObject blockstate = gson.fromJson(
                new String(readClasspath("/assets/harvestfestival/blockstates/quest_board.json"), StandardCharsets.UTF_8),
                JsonObject.class);
        assertEquals(8, blockstate.getAsJsonObject("variants").size());

        String normalModelRaw = new String(
                readClasspath("/assets/harvestfestival/models/block/quest_board.json"), StandardCharsets.UTF_8);
        String activeModelRaw = new String(
                readClasspath("/assets/harvestfestival/models/block/quest_board_active.json"), StandardCharsets.UTF_8);
        assertTrue(normalModelRaw.contains("harvestfestival:block/sign_front"));
        assertTrue(normalModelRaw.contains("harvestfestival:block/sign_back"));
        assertFalse(normalModelRaw.contains("models/sign_"));
        assertTrue(activeModelRaw.contains("harvestfestival:block/sign_active"));
        assertTrue(activeModelRaw.contains("harvestfestival:block/sign_back"));
        assertFalse(activeModelRaw.contains("models/sign_"));

        assertNotNull(readClasspath("/assets/harvestfestival/items/quest_board.json"));
        assertNotNull(readClasspath("/data/harvestfestival/loot_table/blocks/quest_board.json"));

        // Verify SHA-256 parity against reference MIT textures
        Path refRoot = Path.of("reference/original-1.12.2/src/main/resources/assets/harvestfestival");
        Map<String, String> textureMap = Map.of(
                "/assets/harvestfestival/textures/gui/sign.png", "textures/gui/sign.png",
                "/assets/harvestfestival/textures/block/sign_active.png", "textures/models/sign_active.png",
                "/assets/harvestfestival/textures/block/sign_back.png", "textures/models/sign_back.png",
                "/assets/harvestfestival/textures/block/sign_front.png", "textures/models/sign_front.png");
        for (var entry : textureMap.entrySet()) {
            byte[] portedBytes = readClasspath(entry.getKey());
            Path refPath = refRoot.resolve(entry.getValue());
            if (Files.isRegularFile(refPath)) {
                assertEquals(sha256(Files.readAllBytes(refPath)), sha256(portedBytes),
                        "SHA-256 mismatch for " + entry.getKey());
            }
        }
    }

    @Test
    void dailyQuestRollingRespectsWinterInhabitantsCooldownsAndActiveQuests() {
        RandomSource rng = RandomSource.create(42L);
        Identifier yulif = DailyQuestType.COLLECT_MATERIALS.npcId();
        Identifier katlin = DailyQuestType.COLLECT_CROPS.npcId();
        Identifier brandon = DailyQuestType.SLAY.npcId();

        // Winter excludes collect_crops even when Katlin is present
        for (int i = 0; i < 40; i++) {
            TownBoardState rolled = DailyQuestService.rollDailyQuest(
                    TownBoardState.EMPTY,
                    Season.WINTER,
                    10L,
                    npc -> true,
                    CropCatalog.collectableCropsForSeason(Season.WINTER),
                    rng);
            assertTrue(rolled.offered().isPresent());
            assertNotEquals(DailyQuestType.COLLECT_CROPS, rolled.offered().get().type());
        }

        // Only Katlin present in winter -> no quest offered
        TownBoardState noneInWinter = DailyQuestService.rollDailyQuest(
                TownBoardState.EMPTY, Season.WINTER, 10L, katlin::equals, List.of(), rng);
        assertTrue(noneInWinter.offered().isEmpty());

        // Only Katlin present in spring -> always collect_crops from spring catalog
        List<Identifier> springCrops = CropCatalog.collectableCropsForSeason(Season.SPRING);
        assertFalse(springCrops.contains(Identifier.parse("harvestfestival:grass")));
        assertFalse(springCrops.contains(Identifier.parse("minecraft:wheat")));
        assertFalse(springCrops.contains(Identifier.parse("harvestfestival:tutorial_turnip")));
        TownBoardState springCrop = DailyQuestService.rollDailyQuest(
                TownBoardState.EMPTY, Season.SPRING, 10L, katlin::equals, springCrops, rng);
        assertEquals(DailyQuestType.COLLECT_CROPS, springCrop.offered().orElseThrow().type());
        assertTrue(springCrops.contains(Identifier.parse(springCrop.offered().get().targetId())));

        // Slay cooldown is strictly 3 days (blocked on +0, +1, +2; eligible on +3)
        TownBoardState afterSlay = new TownBoardState(
                Optional.empty(), List.of(), Map.of(DailyQuestType.SLAY, 10L));
        for (long day : new long[]{10L, 11L, 12L}) {
            TownBoardState blocked = DailyQuestService.rollDailyQuest(
                    afterSlay, Season.SPRING, day, brandon::equals, springCrops, rng);
            assertTrue(blocked.offered().isEmpty(), "Slay must be on cooldown on day " + day);
        }
        TownBoardState eligibleAgain = DailyQuestService.rollDailyQuest(
                afterSlay, Season.SPRING, 13L, brandon::equals, springCrops, rng);
        assertEquals(DailyQuestType.SLAY, eligibleAgain.offered().orElseThrow().type());
        assertTrue(DailyQuestService.DARK_MOBS.contains(Identifier.parse(eligibleAgain.offered().get().targetId())));

        // Active quest type cannot be rolled again
        TownBoardState activeMaterials = new TownBoardState(
                Optional.empty(),
                List.of(new DailyQuestInstance(DailyQuestType.COLLECT_MATERIALS, 16, 0, true, false, "", 1L)),
                Map.of());
        TownBoardState skipped = DailyQuestService.rollDailyQuest(
                activeMaterials, Season.SPRING, 5L, yulif::equals, springCrops, rng);
        assertTrue(skipped.offered().isEmpty());

        // Silver variant check across rolls & reward formulas
        assertEquals(160L, DailyQuestService.materialsGoldReward(true, 16));
        assertEquals(320L, DailyQuestService.materialsGoldReward(false, 16));
        assertEquals(5000L, DailyQuestService.slayGoldReward(5));
        assertTrue(DailyQuestService.KATLIN_MEAL_REWARDS.contains(DailyQuestService.pickKatlinMeal(rng)));
        int count = DailyQuestService.katlinMealCount(rng);
        assertTrue(count == 3 || count == 10);
    }

    @Test
    void boardStateTransitionsSlayTrackingAntiDuplicationAndPayloadsRoundTrip() {
        // Accepting moves offered -> active and clears offered; second accept is idempotent no-op
        var slayOffer = new DailyQuestInstance(
                DailyQuestType.SLAY, 2, 0, false, false, "harvestfestival:dark_cow", 5L);
        TownBoardState offeredState = new TownBoardState(Optional.of(slayOffer), List.of(), Map.of());
        TownBoardState accepted = offeredState.withAccepted();
        assertFalse(accepted.hasOffer());
        assertEquals(1, accepted.active().size());
        assertEquals(accepted, accepted.withAccepted());

        // Kill tracking ignores kills when slay is NOT active and ignores wrong mob IDs
        TownBoardState noSlayKill = TownBoardState.EMPTY.withIncrementedSlay(Identifier.parse("harvestfestival:dark_cow"));
        assertEquals(TownBoardState.EMPTY, noSlayKill);
        assertEquals(accepted, accepted.withIncrementedSlay(Identifier.parse("harvestfestival:dark_sheep")));

        // Matching kills advance progress and cap at targetAmount
        TownBoardState oneKill = accepted.withIncrementedSlay(Identifier.parse("harvestfestival:dark_cow"));
        assertEquals(1, oneKill.activeOf(DailyQuestType.SLAY).orElseThrow().progress());
        assertFalse(oneKill.activeOf(DailyQuestType.SLAY).orElseThrow().isReady());
        TownBoardState twoKills = oneKill.withIncrementedSlay(Identifier.parse("harvestfestival:dark_cow"));
        assertTrue(twoKills.activeOf(DailyQuestType.SLAY).orElseThrow().isReady());
        assertEquals(twoKills, twoKills.withIncrementedSlay(Identifier.parse("harvestfestival:dark_cow")));

        // Completion removes active quest and records lastCompletedDay; second completion is rejected (same object)
        TownBoardState completed = twoKills.withCompleted(DailyQuestType.SLAY, 5L);
        assertTrue(completed.active().isEmpty());
        assertTrue(completed.isOnCooldown(DailyQuestType.SLAY, 7L));
        assertFalse(completed.isOnCooldown(DailyQuestType.SLAY, 8L));
        assertEquals(completed, completed.withCompleted(DailyQuestType.SLAY, 5L));

        // Payload STREAM_CODEC round-trips
        OpenQuestBoardPayload boardPayload = DailyQuestService.formatBoardPayload(
                new BlockPos(12, 65, -8), Optional.of(slayOffer));
        assertTrue(boardPayload.hasQuest());
        assertEquals("harvestfestival.quest.slay.task", boardPayload.bodyKey());
        FriendlyByteBuf buf1 = new FriendlyByteBuf(Unpooled.buffer());
        OpenQuestBoardPayload.STREAM_CODEC.encode(buf1, boardPayload);
        assertEquals(boardPayload, OpenQuestBoardPayload.STREAM_CODEC.decode(buf1));

        AcceptDailyQuestPayload acceptPayload = new AcceptDailyQuestPayload(new BlockPos(12, 65, -8));
        FriendlyByteBuf buf2 = new FriendlyByteBuf(Unpooled.buffer());
        AcceptDailyQuestPayload.STREAM_CODEC.encode(buf2, acceptPayload);
        assertEquals(acceptPayload, AcceptDailyQuestPayload.STREAM_CODEC.decode(buf2));
    }

    @Test
    void seedUnlockQuestsGateGeneralShopListingsProperly() throws Exception {
        String generalRaw = new String(readClasspath("/data/harvestfestival/shops/general.json"), StandardCharsets.UTF_8);
        JsonObject generalJson = new Gson().fromJson(generalRaw, JsonObject.class);
        ShopDefinition general = ShopDefinition.CODEC.parse(JsonOps.INSTANCE, generalJson).getOrThrow();

        CalendarDate spring = CalendarDate.of(1, Season.SPRING, 1);
        CalendarDate summer = CalendarDate.of(2, Season.SUMMER, 1);
        CalendarDate autumn = CalendarDate.of(4, Season.AUTUMN, 1);

        // Without seed quests completed, all 5 listings are rejected with QUEST_REQUIRED
        Set<Identifier> onlyMeetJenni = Set.of(Identifier.parse("harvestfestival:meet_jenni"));
        assertEquals(ShopTransactions.RejectionReason.QUEST_REQUIRED, ShopTransactions.validatePurchase(
                general, general.findListing("cabbage_seeds").orElseThrow(),
                spring, 10_000L, 0, 10_000L, 1, onlyMeetJenni::contains).reason());
        assertEquals(ShopTransactions.RejectionReason.QUEST_REQUIRED, ShopTransactions.validatePurchase(
                general, general.findListing("pineapple_seeds").orElseThrow(),
                summer, 10_000L, 0, 10_000L, 1, onlyMeetJenni::contains).reason());
        assertEquals(ShopTransactions.RejectionReason.QUEST_REQUIRED, ShopTransactions.validatePurchase(
                general, general.findListing("watermelon_seeds").orElseThrow(),
                summer, 10_000L, 0, 10_000L, 1, onlyMeetJenni::contains).reason());
        assertEquals(ShopTransactions.RejectionReason.QUEST_REQUIRED, ShopTransactions.validatePurchase(
                general, general.findListing("sweet_potato_seeds").orElseThrow(),
                autumn, 10_000L, 0, 10_000L, 1, onlyMeetJenni::contains).reason());
        assertEquals(ShopTransactions.RejectionReason.QUEST_REQUIRED, ShopTransactions.validatePurchase(
                general, general.findListing("beetroot_seeds").orElseThrow(),
                autumn, 10_000L, 0, 10_000L, 1, onlyMeetJenni::contains).reason());

        // With seed quests completed, all 5 listings unlock in their matching seasons
        Set<Identifier> unlocked = Set.of(
                Identifier.parse("harvestfestival:meet_jenni"),
                Identifier.parse("harvestfestival:seeds_cabbage"),
                Identifier.parse("harvestfestival:seeds_pineapple"),
                Identifier.parse("harvestfestival:seeds_sweet_potato"),
                Identifier.parse("harvestfestival:seeds_progress"));
        assertEquals(ShopTransactions.RejectionReason.OK, ShopTransactions.validatePurchase(
                general, general.findListing("cabbage_seeds").orElseThrow(),
                spring, 10_000L, 0, 10_000L, 1, unlocked::contains).reason());
        assertEquals(ShopTransactions.RejectionReason.OK, ShopTransactions.validatePurchase(
                general, general.findListing("pineapple_seeds").orElseThrow(),
                summer, 10_000L, 0, 10_000L, 1, unlocked::contains).reason());
        assertEquals(ShopTransactions.RejectionReason.OK, ShopTransactions.validatePurchase(
                general, general.findListing("watermelon_seeds").orElseThrow(),
                summer, 10_000L, 0, 10_000L, 1, unlocked::contains).reason());
        assertEquals(ShopTransactions.RejectionReason.OK, ShopTransactions.validatePurchase(
                general, general.findListing("sweet_potato_seeds").orElseThrow(),
                autumn, 10_000L, 0, 10_000L, 1, unlocked::contains).reason());
        assertEquals(ShopTransactions.RejectionReason.OK, ShopTransactions.validatePurchase(
                general, general.findListing("beetroot_seeds").orElseThrow(),
                autumn, 10_000L, 0, 10_000L, 1, unlocked::contains).reason());

        // QuestEngine enforces season + worldConditions for seeds_cabbage and seeds_progress
        byte[] cabbageQuestBytes = readClasspath("/data/harvestfestival/quests/seeds_cabbage.json");
        byte[] progressQuestBytes = readClasspath("/data/harvestfestival/quests/seeds_progress.json");
        var qWarnings = new ArrayList<String>();
        QuestRegistry.Table quests = QuestRegistry.read(Map.of(
                Identifier.parse("harvestfestival:quests/seeds_cabbage.json"),
                new Resource(null, () -> new ByteArrayInputStream(cabbageQuestBytes)),
                Identifier.parse("harvestfestival:quests/seeds_progress.json"),
                new Resource(null, () -> new ByteArrayInputStream(progressQuestBytes))),
                qWarnings::add);
        assertTrue(qWarnings.isEmpty());

        QuestProgressData afterJenni = new QuestProgressData(Set.of(), onlyMeetJenni);
        QuestDefinition cabbageQuest = quests.byId().get(Identifier.parse("harvestfestival:seeds_cabbage"));
        assertNotNull(cabbageQuest);
        assertFalse(QuestEngine.isEligible(cabbageQuest, afterJenni, 0, Season.SUMMER, 30L, q -> true));
        assertFalse(QuestEngine.isEligible(cabbageQuest, afterJenni, 0, Season.SPRING, 0L, q -> false));
        assertTrue(QuestEngine.isEligible(cabbageQuest, afterJenni, 0, Season.SPRING, 0L, q -> true));

        QuestDefinition progressQuest = quests.byId().get(Identifier.parse("harvestfestival:seeds_progress"));
        assertNotNull(progressQuest);
        assertFalse(QuestEngine.isEligible(progressQuest, afterJenni, 0, Season.SPRING, 0L, q -> true));
        assertFalse(QuestEngine.isEligible(progressQuest, afterJenni, 0, Season.WINTER, 90L, q -> true));
        assertFalse(QuestEngine.isEligible(progressQuest, afterJenni, 0, Season.SUMMER, 30L, q -> false));
        assertTrue(QuestEngine.isEligible(progressQuest, afterJenni, 0, Season.SUMMER, 30L, q -> true));
        assertTrue(QuestEngine.isEligible(progressQuest, afterJenni, 0, Season.AUTUMN, 60L, q -> true));
    }

    @Test
    void allNewQuestBoardAndDailyQuestTranslationsExistInEnUsAndPtBr() throws Exception {
        Gson gson = new Gson();
        JsonObject en = gson.fromJson(
                new String(readClasspath("/assets/harvestfestival/lang/en_us.json"), StandardCharsets.UTF_8),
                JsonObject.class);
        JsonObject pt = gson.fromJson(
                new String(readClasspath("/assets/harvestfestival/lang/pt_br.json"), StandardCharsets.UTF_8),
                JsonObject.class);

        List<String> keys = List.of(
                "block.harvestfestival.quest_board",
                "harvestfestival.quest.board.screen.title",
                "harvestfestival.quest.board.accept",
                "harvestfestival.quest.board.accepted",
                "harvestfestival.quest.none",
                "harvestfestival.npc.tooltip.daily.deliver",
                "harvestfestival.npc.tooltip.daily.complete",
                "harvestfestival.npc.tooltip.daily.progress",
                "harvestfestival.quest.collect.materials.title",
                "harvestfestival.quest.collect.materials.desc",
                "harvestfestival.quest.collect.materials.wood",
                "harvestfestival.quest.collect.materials.stone",
                "harvestfestival.quest.collect.materials.axe",
                "harvestfestival.quest.collect.materials.pick",
                "harvestfestival.quest.collect.materials.axe.silver",
                "harvestfestival.quest.collect.materials.pick.silver",
                "harvestfestival.quest.collect.materials.task",
                "harvestfestival.quest.collect.materials.complete1",
                "harvestfestival.quest.collect.materials.complete2",
                "harvestfestival.quest.collect.materials.complete3",
                "harvestfestival.quest.collect.crops.title",
                "harvestfestival.quest.collect.crops.desc",
                "harvestfestival.quest.collect.crops.task",
                "harvestfestival.quest.collect.crops.complete1",
                "harvestfestival.quest.collect.crops.complete2",
                "harvestfestival.quest.collect.crops.complete3",
                "harvestfestival.quest.slay.title",
                "harvestfestival.quest.slay.desc",
                "harvestfestival.quest.slay.talk",
                "harvestfestival.quest.slay.task",
                "harvestfestival.quest.slay.complete1",
                "harvestfestival.quest.slay.complete2",
                "harvestfestival.quest.slay.complete3",
                "commands.harvestfestival.quest.board.no_town",
                "commands.harvestfestival.quest.board.rolled",
                "commands.harvestfestival.quest.board.none_available",
                "commands.harvestfestival.quest.board.cleared",
                "commands.harvestfestival.quest.board.info_offered",
                "commands.harvestfestival.quest.board.info_empty",
                "commands.harvestfestival.quest.board.info_active");
        for (String key : keys) {
            assertTrue(en.has(key), "Missing en_us key: " + key);
            assertTrue(pt.has(key), "Missing pt_br key: " + key);
        }
    }

    private static boolean containsString(JsonArray array, String target) {
        for (JsonElement elem : array) {
            if (target.equals(elem.getAsString())) {
                return true;
            }
        }
        return false;
    }
}
