package harvestfestival.quests;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import harvestfestival.calendar.Season;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class IntroQuestChainTest {
    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        Items.PAPER.builtInRegistryHolder().bindComponents(
                DataComponentMap.builder().set(DataComponents.MAX_STACK_SIZE, 1).build());
    }

    @Test
    void fullSurvivalIntroChainProgressesRepeatsTradeAndResolvesSeasonalAndBlueprintRewards() throws Exception {
        QuestDefinition intro = loadQuest("tutorial_intro");
        QuestDefinition carpenter = loadQuest("tutorial_carpenter");
        QuestDefinition tradeCarpenter = loadQuest("trade_carpenter");
        QuestDefinition crops = loadQuest("tutorial_crops");
        QuestDefinition tradeSeeds = loadQuest("trade_seeds");

        assertTrue(intro.autoTrigger());
        List<QuestDefinition> goddessQuests = List.of(intro, carpenter, tradeCarpenter);
        List<QuestDefinition> jadeQuests = List.of(crops, tradeSeeds);
        QuestProgressData progress = QuestProgressData.EMPTY;

        // 1. First meeting with Goddess offers tutorial_intro
        var introOffer = QuestEngine.selectOffer(goddessQuests, progress, 0, q -> false).orElseThrow();
        assertEquals(intro.id(), introOffer.questId());
        var introComplete = QuestEngine.evaluateAction(intro, progress, 0, false);
        assertEquals(QuestEngine.TransitionResultKind.COMPLETED, introComplete.kind());
        assertTrue(introComplete.markCompleted());
        assertTrue(introComplete.shouldGrantRewards());
        progress = progress.complete(intro.id());

        // 2. Next Goddess offer is tutorial_carpenter (deliver 24 logs -> Blueprint + 1000G + blueprints note)
        var carpOffer = QuestEngine.selectOffer(goddessQuests, progress, 0, q -> false).orElseThrow();
        assertEquals(carpenter.id(), carpOffer.questId());
        assertEquals(QuestEngine.ActionKind.ACCEPT, carpOffer.kind());
        var carpStart = QuestEngine.evaluateAction(carpenter, progress, 0, false);
        assertEquals(QuestEngine.TransitionResultKind.STARTED, carpStart.kind());
        progress = progress.start(carpenter.id());
        var carpComplete = QuestEngine.evaluateAction(carpenter, progress, 0, true);
        assertEquals(QuestEngine.TransitionResultKind.COMPLETED, carpComplete.kind());
        assertTrue(carpComplete.shouldConsumeItems());
        assertTrue(carpComplete.shouldGrantRewards());
        assertTrue(carpComplete.markCompleted());
        progress = progress.complete(carpenter.id());

        // Blueprint factory hook test
        try {
            var captured = new java.util.ArrayList<Identifier>();
            QuestActions.setBlueprintStackFactory(id -> {
                captured.add(id);
                return new ItemStack(Items.PAPER);
            });
            ItemStack rewardStack = QuestActions.buildRewardStack(carpenter.reward().items().getFirst());
            assertFalse(rewardStack.isEmpty());
            assertEquals(List.of(Identifier.parse("harvestfestival:carpenter")), captured);
        } finally {
            QuestActions.setBlueprintStackFactory(null);
        }

        // 3. Repeatable trade_carpenter unlocks and can be completed multiple times without locking
        var tradeOffer1 = QuestEngine.selectOffer(goddessQuests, progress, 0, q -> true).orElseThrow();
        assertEquals(tradeCarpenter.id(), tradeOffer1.questId());
        assertEquals(QuestEngine.ActionKind.DELIVER, tradeOffer1.kind());
        var tradeRun1 = QuestEngine.evaluateAction(tradeCarpenter, progress, 0, true);
        assertEquals(QuestEngine.TransitionResultKind.COMPLETED, tradeRun1.kind());
        assertTrue(tradeRun1.shouldConsumeItems());
        assertTrue(tradeRun1.shouldGrantRewards());
        assertFalse(tradeRun1.markCompleted());
        progress = progress.revoke(tradeCarpenter.id());

        assertTrue(QuestEngine.isEligible(tradeCarpenter, progress, 0));
        var tradeRun2 = QuestEngine.evaluateAction(tradeCarpenter, progress, 0, true);
        assertEquals(QuestEngine.TransitionResultKind.COMPLETED, tradeRun2.kind());

        // 4. Jade tutorial_crops grants start_reward once, does NOT consume 9 hardy turnips, and resolves seasonal seeds
        var cropsOffer = QuestEngine.selectOffer(jadeQuests, progress, 0, q -> false).orElseThrow();
        assertEquals(crops.id(), cropsOffer.questId());
        var cropsStart = QuestEngine.evaluateAction(crops, progress, 0, false);
        assertEquals(QuestEngine.TransitionResultKind.STARTED, cropsStart.kind());
        assertTrue(cropsStart.shouldGrantStartRewards());
        progress = progress.start(crops.id());

        var cropsComplete = QuestEngine.evaluateAction(crops, progress, 0, true);
        assertEquals(QuestEngine.TransitionResultKind.COMPLETED, cropsComplete.kind());
        assertFalse(cropsComplete.shouldConsumeItems());
        assertTrue(cropsComplete.shouldGrantRewards());
        assertTrue(cropsComplete.markCompleted());

        assertEquals(Identifier.parse("harvestfestival:turnip_seeds"),
                QuestActions.resolveRewardItems(crops.reward(), Season.SPRING).get(1).item());
        assertEquals(Identifier.parse("harvestfestival:onion_seeds"),
                QuestActions.resolveRewardItems(crops.reward(), Season.SUMMER).get(1).item());
        assertEquals(Identifier.parse("harvestfestival:spinach_seeds"),
                QuestActions.resolveRewardItems(crops.reward(), Season.AUTUMN).get(1).item());
        assertEquals(Identifier.parse("harvestfestival:turnip_seeds"),
                QuestActions.resolveRewardItems(crops.reward(), Season.WINTER).get(1).item());
        progress = progress.complete(crops.id());

        // 5. Post-crops: Jade offers repeatable trade_seeds (5 flowers -> 1 seasonal seed)
        // Blocked in winter, limited to 10 uses per 5-day cooldown (starts at 3 used), disabled after meet_jenni
        var seedTradeOffer = QuestEngine.selectOffer(
                jadeQuests, progress, 0, q -> true, Season.SPRING, 1L).orElseThrow();
        assertEquals(tradeSeeds.id(), seedTradeOffer.questId());
        assertEquals(QuestEngine.ActionKind.DELIVER, seedTradeOffer.kind());
        assertTrue(QuestEngine.selectOffer(jadeQuests, progress, 0, q -> true, Season.WINTER, 1L).isEmpty());

        var seedTradeResult = QuestEngine.evaluateAction(tradeSeeds, progress, 0, true, Season.SPRING, 1L);
        assertEquals(QuestEngine.TransitionResultKind.COMPLETED, seedTradeResult.kind());
        assertTrue(seedTradeResult.shouldConsumeItems());
        assertFalse(seedTradeResult.markCompleted());
        assertEquals(Identifier.parse("harvestfestival:turnip_seeds"),
                QuestActions.resolveRewardItems(tradeSeeds.reward(), Season.SPRING).getFirst().item());
        assertEquals(Identifier.parse("harvestfestival:onion_seeds"),
                QuestActions.resolveRewardItems(tradeSeeds.reward(), Season.SUMMER).getFirst().item());
        assertEquals(Identifier.parse("harvestfestival:spinach_seeds"),
                QuestActions.resolveRewardItems(tradeSeeds.reward(), Season.AUTUMN).getFirst().item());
        assertTrue(QuestActions.resolveRewardItems(tradeSeeds.reward(), Season.WINTER).isEmpty());

        // Consume remaining 7 initial uses (initial_used = 3, max_uses = 10)
        var limit = tradeSeeds.tradeLimit().orElseThrow();
        assertEquals(7, progress.remainingTradeUses(tradeSeeds.id(), limit, 1L));
        for (int i = 0; i < 7; i++) {
            progress = progress.recordTradeUse(tradeSeeds.id(), limit, 1L);
        }
        assertEquals(0, progress.remainingTradeUses(tradeSeeds.id(), limit, 5L));
        assertFalse(QuestEngine.isEligible(tradeSeeds, progress, 0, Season.SPRING, 5L));
        assertEquals(10, progress.remainingTradeUses(tradeSeeds.id(), limit, 6L));
        assertTrue(QuestEngine.isEligible(tradeSeeds, progress, 0, Season.SPRING, 6L));

        // Disabled once meet_jenni is completed
        var afterJenni = progress.complete(Identifier.parse("harvestfestival:meet_jenni"));
        assertFalse(QuestEngine.isEligible(tradeSeeds, afterJenni, 0, Season.SPRING, 6L));
    }

    @Test
    void activeTradeSeedsRespectsQuotaSeasonAndBlockingQuestForExistingSaves() throws Exception {
        QuestDefinition tradeSeeds = loadQuest("trade_seeds");
        var limit = tradeSeeds.tradeLimit().orElseThrow();
        List<QuestDefinition> jadeQuests = List.of(tradeSeeds);
        Identifier meetJenniId = Identifier.parse("harvestfestival:meet_jenni");
        Identifier cropsId = Identifier.parse("harvestfestival:tutorial_crops");

        // Simulate existing save where trade_seeds is already stuck inside active
        QuestProgressData progress = QuestProgressData.EMPTY.complete(cropsId).start(tradeSeeds.id());
        assertTrue(progress.isActive(tradeSeeds.id()));

        // Blocked in winter even when already active
        assertTrue(QuestEngine.selectOffer(jadeQuests, progress, 0, q -> true, Season.WINTER, 1L).isEmpty());
        assertEquals(QuestEngine.TransitionResultKind.IGNORED,
                QuestEngine.evaluateAction(tradeSeeds, progress, 0, true, Season.WINTER, 1L).kind());

        // Blocked once meet_jenni is completed even when already active
        QuestProgressData blockedByJenni = progress.complete(meetJenniId);
        assertTrue(QuestEngine.selectOffer(jadeQuests, blockedByJenni, 0, q -> true, Season.SPRING, 1L).isEmpty());
        assertEquals(QuestEngine.TransitionResultKind.IGNORED,
                QuestEngine.evaluateAction(tradeSeeds, blockedByJenni, 0, true, Season.SPRING, 1L).kind());

        // Active trade_seeds can be turned in 7 times (initial_used = 3, max_uses = 10); first turn-in clears active
        for (int i = 0; i < 7; i++) {
            var offer = QuestEngine.selectOffer(jadeQuests, progress, 0, q -> true, Season.SPRING, 1L).orElseThrow();
            assertEquals(tradeSeeds.id(), offer.questId());
            var result = QuestEngine.evaluateAction(tradeSeeds, progress, 0, true, Season.SPRING, 1L);
            assertEquals(QuestEngine.TransitionResultKind.COMPLETED, result.kind());
            progress = progress.recordTradeUse(tradeSeeds.id(), limit, 1L);
            assertFalse(progress.isActive(tradeSeeds.id()));
        }

        // Re-inject trade_seeds into active after quota exhaustion (stale save / manual tampering)
        QuestProgressData staleExhausted = progress.start(tradeSeeds.id());
        assertEquals(0, staleExhausted.remainingTradeUses(tradeSeeds.id(), limit, 5L));
        assertTrue(QuestEngine.selectOffer(jadeQuests, staleExhausted, 0, q -> true, Season.SPRING, 5L).isEmpty());
        assertEquals(QuestEngine.TransitionResultKind.IGNORED,
                QuestEngine.evaluateAction(tradeSeeds, staleExhausted, 0, true, Season.SPRING, 5L).kind());

        // Cooldown expires after 5 days
        assertEquals(10, staleExhausted.remainingTradeUses(tradeSeeds.id(), limit, 6L));
        assertTrue(QuestEngine.selectOffer(jadeQuests, staleExhausted, 0, q -> true, Season.SPRING, 6L).isPresent());
    }

    @Test
    void tagDeliveryIconPrioritizesHeldItemAndUsesTagLabelWhenEmpty() throws Exception {
        QuestDefinition tradeSeeds = loadQuest("trade_seeds");
        var flowerTag = tradeSeeds.objective().item().orElseThrow().tag().orElseThrow();

        Items.POPPY.builtInRegistryHolder().bindComponents(
                DataComponentMap.builder().set(DataComponents.MAX_STACK_SIZE, 64).build());
        Items.BLUE_ORCHID.builtInRegistryHolder().bindComponents(
                DataComponentMap.builder().set(DataComponents.MAX_STACK_SIZE, 64).build());
        Items.ALLIUM.builtInRegistryHolder().bindComponents(
                DataComponentMap.builder().set(DataComponents.MAX_STACK_SIZE, 64).build());
        var previousTags = new java.util.HashMap<net.minecraft.tags.TagKey<net.minecraft.world.item.Item>,
                List<net.minecraft.core.Holder<net.minecraft.world.item.Item>>>();
        net.minecraft.core.registries.BuiltInRegistries.ITEM.getTags().forEach(named ->
                previousTags.put(named.key(), named.stream().toList()));
        var nextTags = new java.util.HashMap<>(previousTags);
        nextTags.put(flowerTag, List.of(
                Items.POPPY.builtInRegistryHolder(),
                Items.BLUE_ORCHID.builtInRegistryHolder(),
                Items.ALLIUM.builtInRegistryHolder()));
        net.minecraft.core.registries.BuiltInRegistries.ITEM.prepareTagReload(
                new net.minecraft.tags.TagLoader.LoadResult<>(net.minecraft.core.registries.Registries.ITEM, nextTags)).apply();

        try {
            ItemStack poppy = new ItemStack(Items.POPPY);
            ItemStack orchid = new ItemStack(Items.BLUE_ORCHID);
            ItemStack allium = new ItemStack(Items.ALLIUM);

            assertEquals(Identifier.parse("minecraft:poppy"),
                    QuestActions.resolveRequirementIconItem(tradeSeeds, poppy, orchid, List.of(allium)).orElseThrow());
            assertEquals(Identifier.parse("minecraft:blue_orchid"),
                    QuestActions.resolveRequirementIconItem(tradeSeeds, ItemStack.EMPTY, orchid, List.of(allium)).orElseThrow());
            assertEquals(Identifier.parse("minecraft:allium"),
                    QuestActions.resolveRequirementIconItem(tradeSeeds, ItemStack.EMPTY, ItemStack.EMPTY, List.of(allium)).orElseThrow());
            assertEquals("tag.item.minecraft.flowers", QuestActions.resolveRequirementLabelKey(tradeSeeds, 0));
            assertEquals("", QuestActions.resolveRequirementLabelKey(tradeSeeds, 5));
        } finally {
            net.minecraft.core.registries.BuiltInRegistries.ITEM.prepareTagReload(
                    new net.minecraft.tags.TagLoader.LoadResult<>(net.minecraft.core.registries.Registries.ITEM, previousTags)).apply();
        }

        for (String langFile : List.of("assets/harvestfestival/lang/en_us.json", "assets/harvestfestival/lang/pt_br.json")) {
            try (InputStream in = IntroQuestChainTest.class.getClassLoader().getResourceAsStream(langFile)) {
                assertNotNull(in, "Missing lang file: " + langFile);
                var lang = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
                assertTrue(lang.has("tag.item.minecraft.flowers"), "Missing tag.item.minecraft.flowers in " + langFile);
            }
        }
    }

    private static QuestDefinition loadQuest(String name) throws Exception {
        try (InputStream in = IntroQuestChainTest.class.getClassLoader()
                .getResourceAsStream("data/harvestfestival/quests/" + name + ".json")) {
            assertNotNull(in, "Missing quest: " + name);
            var json = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            return QuestDefinition.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
        }
    }
}
