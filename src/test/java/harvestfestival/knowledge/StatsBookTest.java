package harvestfestival.knowledge;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import harvestfestival.animals.AnimalSpecies;
import harvestfestival.animals.AnimalStats;
import harvestfestival.calendar.Season;
import harvestfestival.core.SizeableSize;
import harvestfestival.knowledge.StatsBookLayout.RelationCardMetrics;
import harvestfestival.knowledge.StatsBookLayout.SplitListMetrics;
import harvestfestival.knowledge.StatsBookModel.CollectionSummary;
import harvestfestival.knowledge.StatsBookModel.ScrollbarMetrics;
import harvestfestival.knowledge.StatsBookModel.PageSlice;
import harvestfestival.knowledge.StatsBookModel.QuestSubTab;
import harvestfestival.knowledge.StatsBookModel.RelationsSubTab;
import harvestfestival.knowledge.StatsBookSnapshot.ActiveQuestEntry;
import harvestfestival.knowledge.StatsBookSnapshot.AnimalRelationEntry;
import harvestfestival.knowledge.StatsBookSnapshot.CollectionCategorySnapshot;
import harvestfestival.knowledge.StatsBookSnapshot.CollectionItemEntry;
import harvestfestival.knowledge.StatsBookSnapshot.NoteEntry;
import harvestfestival.knowledge.StatsBookSnapshot.NpcRelationEntry;
import harvestfestival.npcs.NpcDefinition;
import harvestfestival.player.RelationStatus;
import harvestfestival.player.RelationshipData;
import harvestfestival.player.TrackingData;
import harvestfestival.quests.QuestDefinition;
import harvestfestival.shipping.ShippingPrices;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;
import javax.imageio.ImageIO;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class StatsBookTest {
    @Test
    void tagDrivenCollectionsSearchSummaryAndPagination() {
        TagKey<Item> cropsTag = TagKey.create(Registries.ITEM, Identifier.parse("c:crops"));
        TagKey<Item> excludedTag = TagKey.create(Registries.ITEM, Identifier.parse("harvestfestival:hidden_stats"));

        List<String> warnings = new ArrayList<>();
        Map<Identifier, Resource> resources = Map.of(
                Identifier.parse("harvestfestival:stats_collections/shipping.json"),
                jsonResource("""
                        {
                          "id": "harvestfestival:shipping",
                          "title_key": "harvestfestival.stats.collection.shipping",
                          "icon": "harvestfestival:strawberry",
                          "order": 0,
                          "include_priced_items": true,
                          "item_tags": []
                        }
                        """),
                Identifier.parse("harvestfestival:stats_collections/custom_crops.json"),
                jsonResource("""
                        {
                          "id": "harvestfestival:custom_crops",
                          "icon": "harvestfestival:turnip",
                          "order": 1,
                          "include_priced_items": false,
                          "item_tags": ["#c:crops"],
                          "exclude_tags": ["#harvestfestival:hidden_stats"]
                        }
                        """),
                Identifier.parse("harvestfestival:stats_collections/broken.json"),
                jsonResource("{ not valid json")
        );

        List<StatsCollectionCategory> loaded = StatsCollectionRegistry.read(resources, warnings::add);
        assertEquals(2, loaded.size());
        assertEquals(1, warnings.size());
        assertEquals(Identifier.parse("harvestfestival:shipping"), loaded.get(0).id());
        assertEquals(Identifier.parse("harvestfestival:custom_crops"), loaded.get(1).id());
        assertEquals("harvestfestival.stats.collection.custom_crops", loaded.get(1).titleKey());

        record FakeItem(Identifier id, long price, Set<TagKey<Item>> tags) {}
        List<FakeItem> catalog = List.of(
                new FakeItem(Identifier.parse("harvestfestival:turnip"), 60L, Set.of(cropsTag)),
                new FakeItem(Identifier.parse("harvestfestival:strawberry"), 50L, Set.of(cropsTag)),
                new FakeItem(Identifier.parse("harvestfestival:secret_crop"), 999L, Set.of(cropsTag, excludedTag)),
                new FakeItem(Identifier.parse("minecraft:wheat"), 100L, Set.of(cropsTag)),
                new FakeItem(Identifier.parse("minecraft:cobblestone"), 0L, Set.of())
        );

        TrackingData tracking = TrackingData.EMPTY
                .markObtained(Identifier.parse("harvestfestival:turnip"))
                .recordShipped(Identifier.parse("harvestfestival:strawberry"), 12L);

        List<CollectionCategorySnapshot> built = StatsBookSnapshot.buildCategories(
                loaded,
                catalog,
                FakeItem::id,
                (item, tag) -> item.tags().contains(tag),
                FakeItem::price,
                tracking);

        assertEquals(2, built.size());
        CollectionCategorySnapshot shipping = built.get(0);
        // Sorted lexicographically: secret_crop, strawberry, turnip, wheat (all priced > 0)
        assertEquals(
                List.of(
                        Identifier.parse("harvestfestival:secret_crop"),
                        Identifier.parse("harvestfestival:strawberry"),
                        Identifier.parse("harvestfestival:turnip"),
                        Identifier.parse("minecraft:wheat")),
                shipping.items().stream().map(CollectionItemEntry::itemId).toList());

        CollectionSummary summary = StatsBookModel.collectionSummary(shipping);
        assertEquals(2, summary.obtainedCount());
        assertEquals(4, summary.totalCount());
        assertEquals(12L, summary.totalShipped());

        // Custom category excludes secret_crop and excludes unpriced cobblestone
        CollectionCategorySnapshot custom = built.get(1);
        assertEquals(3, custom.items().size());
        assertFalse(custom.items().stream()
                .anyMatch(i -> i.itemId().equals(Identifier.parse("harvestfestival:secret_crop"))));

        // Unshipped items keep sell value hidden until shippedCount > 0 (D4)
        CollectionItemEntry strawberryEntry = shipping.items().stream()
                .filter(e -> e.itemId().equals(Identifier.parse("harvestfestival:strawberry")))
                .findFirst().orElseThrow();
        CollectionItemEntry turnipEntry = shipping.items().stream()
                .filter(e -> e.itemId().equals(Identifier.parse("harvestfestival:turnip")))
                .findFirst().orElseThrow();
        assertTrue(StatsBookModel.isPriceRevealed(strawberryEntry));
        assertFalse(StatsBookModel.isPriceRevealed(turnipEntry));

        // Blank search returns all (including unobtained); non-blank search hides unobtained wheat/secret_crop
        // and numeric price queries ignore items whose price is still unrevealed (unshipped turnip).
        Map<Identifier, String> names = Map.of(
                Identifier.parse("harvestfestival:secret_crop"), "Secret Crop",
                Identifier.parse("harvestfestival:strawberry"), "Strawberry",
                Identifier.parse("harvestfestival:turnip"), "Turnip",
                Identifier.parse("minecraft:wheat"), "Wheat");
        assertEquals(4, StatsBookModel.filterCollection(shipping.items(), "", e -> names.get(e.itemId())).size());
        assertTrue(StatsBookModel.filterCollection(shipping.items(), "=60", e -> names.get(e.itemId())).isEmpty());
        assertEquals(
                List.of(Identifier.parse("harvestfestival:strawberry")),
                StatsBookModel.filterCollection(shipping.items(), "<=50", e -> names.get(e.itemId()))
                        .stream().map(CollectionItemEntry::itemId).toList());
        assertTrue(StatsBookModel.filterCollection(shipping.items(), ">50", e -> names.get(e.itemId())).isEmpty());

        // Once turnip is shipped, its sell value is revealed and numeric searches match it
        TrackingData bothShipped = tracking.recordShipped(Identifier.parse("harvestfestival:turnip"), 1L);
        CollectionCategorySnapshot shippingAfterTurnip = StatsBookSnapshot.buildCategories(
                loaded, catalog, FakeItem::id, (item, tag) -> item.tags().contains(tag), FakeItem::price, bothShipped)
                .getFirst();
        assertEquals(
                List.of(Identifier.parse("harvestfestival:turnip")),
                StatsBookModel.filterCollection(shippingAfterTurnip.items(), "=60", e -> names.get(e.itemId()))
                        .stream().map(CollectionItemEntry::itemId).toList());
        assertEquals(
                List.of(Identifier.parse("harvestfestival:turnip")),
                StatsBookModel.filterCollection(shippingAfterTurnip.items(), ">50", e -> names.get(e.itemId()))
                        .stream().map(CollectionItemEntry::itemId).toList());

        assertEquals(
                List.of(Identifier.parse("harvestfestival:strawberry"), Identifier.parse("harvestfestival:turnip")),
                StatsBookModel.filterCollection(shipping.items(), "@harvestfestival", e -> names.get(e.itemId()))
                        .stream().map(CollectionItemEntry::itemId).toList());
        assertTrue(StatsBookModel.filterCollection(shipping.items(), "wheat", e -> names.get(e.itemId())).isEmpty());
        assertEquals(
                List.of(Identifier.parse("harvestfestival:strawberry")),
                StatsBookModel.filterCollection(shipping.items(), "straw", e -> names.get(e.itemId()))
                        .stream().map(CollectionItemEntry::itemId).toList());

        // World shipping override immediately populates include_priced_items collection (A3)
        Items.COAL.builtInRegistryHolder().bindComponents(
                DataComponentMap.builder().set(DataComponents.MAX_STACK_SIZE, 64).build());
        Identifier coalId = Identifier.withDefaultNamespace("coal");
        try {
            ShippingPrices.setWorldOverrides(Map.of(coalId, 45L));
            List<CollectionCategorySnapshot> withOverride = StatsBookSnapshot.buildCategories(
                    List.of(loaded.getFirst()),
                    List.of(Items.COAL),
                    item -> Identifier.withDefaultNamespace("coal"),
                    (item, tag) -> false,
                    item -> ShippingPrices.INSTANCE.price(new ItemStack(item)),
                    TrackingData.EMPTY);
            assertEquals(1, withOverride.getFirst().items().size());
            assertEquals(coalId, withOverride.getFirst().items().getFirst().itemId());
            assertEquals(45L, withOverride.getFirst().items().getFirst().sellValue());
        } finally {
            ShippingPrices.clearWorldOverrides();
        }

        // 112-item pagination + clamping
        List<CollectionItemEntry> many = new ArrayList<>();
        for (int i = 0; i < 120; i++) {
            many.add(new CollectionItemEntry(Identifier.parse("harvestfestival:item_" + i), 10L, true, 0L));
        }
        PageSlice<CollectionItemEntry> page0 = StatsBookModel.paginate(many, 0, StatsBookModel.COLLECTION_PAGE_SIZE);
        assertEquals(112, page0.items().size());
        assertEquals(2, page0.totalPages());
        assertFalse(page0.hasPrevious());
        assertTrue(page0.hasNext());

        PageSlice<CollectionItemEntry> page1 = StatsBookModel.paginate(many, 99, StatsBookModel.COLLECTION_PAGE_SIZE);
        assertEquals(8, page1.items().size());
        assertEquals(1, page1.page());
        assertTrue(page1.hasPrevious());
        assertFalse(page1.hasNext());
    }

    @Test
    void relationsModelMasksUnmetNpcsCalculatesHeartsAndPaginates() {
        List<NpcDefinition> defs = new ArrayList<>();
        RelationshipData rel = RelationshipData.EMPTY
                .withPoints(Identifier.parse("harvestfestival:jenni"), 25_000)
                .talkTo(Identifier.parse("harvestfestival:jenni"))
                .giveGift(Identifier.parse("harvestfestival:jenni"), 500, false)
                .withPoints(Identifier.parse("harvestfestival:jade"), 50_000)
                .propose(Identifier.parse("harvestfestival:jade"), true);

        defs.add(npc("harvestfestival:jade", true));
        defs.add(npc("harvestfestival:jenni", true));
        for (int i = 0; i < 15; i++) {
            defs.add(npc("harvestfestival:villager_" + String.format("%02d", i), false));
        }

        List<NpcRelationEntry> relations = StatsBookSnapshot.buildRelations(defs, rel);
        assertEquals(17, relations.size());

        NpcRelationEntry jade = relations.stream()
                .filter(r -> r.npcId().equals(Identifier.parse("harvestfestival:jade")))
                .findFirst().orElseThrow();
        assertEquals(10, jade.hearts());
        assertTrue(jade.met());
        assertTrue(jade.married());
        assertFalse(jade.talked());
        assertEquals(Identifier.parse("harvestfestival:textures/entity/npc/jenni.png"), jade.texture());
        assertEquals("Jade", StatsBookModel.relationDisplayName(jade, k -> "Jade"));

        NpcRelationEntry jenni = relations.stream()
                .filter(r -> r.npcId().equals(Identifier.parse("harvestfestival:jenni")))
                .findFirst().orElseThrow();
        assertEquals(5, jenni.hearts());
        assertTrue(jenni.met());
        assertTrue(jenni.talked());
        assertTrue(jenni.gifted());
        assertFalse(jenni.married());
        assertEquals(Identifier.parse("harvestfestival:textures/entity/npc/jenni.png"), jenni.texture());

        // Backwards-compatible 9-arg constructor falls back to DEFAULT_TEXTURE
        NpcRelationEntry legacyCtor = new NpcRelationEntry(
                Identifier.parse("harvestfestival:legacy"),
                "harvestfestival.npc.legacy.name",
                1000,
                0,
                true,
                false,
                false,
                false,
                false);
        assertEquals(NpcRelationEntry.DEFAULT_TEXTURE, legacyCtor.texture());

        NpcRelationEntry unmet = relations.stream()
                .filter(r -> r.npcId().equals(Identifier.parse("harvestfestival:villager_00")))
                .findFirst().orElseThrow();
        assertFalse(unmet.met());
        assertEquals(0, unmet.hearts());
        assertEquals("???????", StatsBookModel.relationDisplayName(unmet, k -> "ShouldBeHidden"));

        PageSlice<NpcRelationEntry> page0 = StatsBookModel.paginate(relations, 0, StatsBookModel.RELATIONS_PAGE_SIZE);
        assertEquals(14, page0.items().size());
        assertEquals(2, page0.totalPages());
        assertTrue(page0.hasNext());

        PageSlice<NpcRelationEntry> page1 = StatsBookModel.paginate(relations, 1, StatsBookModel.RELATIONS_PAGE_SIZE);
        assertEquals(3, page1.items().size());
        assertFalse(page1.hasNext());
    }

    @Test
    void questsModelHandlesEmptyStateActiveQuestsAndPagination() {
        PageSlice<ActiveQuestEntry> empty = StatsBookModel.paginate(
                List.of(), 0, StatsBookModel.QUESTS_PAGE_SIZE);
        assertTrue(empty.items().isEmpty());
        assertEquals(0, empty.page());
        assertEquals(1, empty.totalPages());
        assertFalse(empty.hasPrevious());
        assertFalse(empty.hasNext());

        List<QuestDefinition> defs = new ArrayList<>();
        for (int i = 0; i < 15; i++) {
            Identifier id = Identifier.parse("harvestfestival:quest_" + String.format("%02d", i));
            defs.add(new QuestDefinition(
                    id,
                    Identifier.parse("harvestfestival:jenni"),
                    "harvestfestival.quest." + i + ".title",
                    List.of(),
                    0,
                    new QuestDefinition.Objective(QuestDefinition.ObjectiveType.TALK, Optional.empty(), 0),
                    new QuestDefinition.Dialogues(Optional.of("start"), Optional.of("reminder." + i), "complete"),
                    QuestDefinition.Reward.NONE));
        }

        List<ActiveQuestEntry> built = StatsBookSnapshot.buildQuests(
                defs,
                npcId -> npcId.getNamespace() + ".npc." + npcId.getPath() + ".name",
                def -> Identifier.withDefaultNamespace("feather"));
        assertEquals(15, built.size());
        assertEquals("reminder.0", built.getFirst().descriptionKey());

        PageSlice<ActiveQuestEntry> page0 = StatsBookModel.paginate(built, 0, StatsBookModel.QUESTS_PAGE_SIZE);
        assertEquals(12, page0.items().size());
        assertEquals(2, page0.totalPages());
        assertTrue(page0.hasNext());

        PageSlice<ActiveQuestEntry> page1 = StatsBookModel.paginate(built, 1, StatsBookModel.QUESTS_PAGE_SIZE);
        assertEquals(3, page1.items().size());
        assertTrue(page1.hasPrevious());
        assertFalse(page1.hasNext());

        QuestDefinition meetingNonReal = new QuestDefinition(
                Identifier.parse("harvestfestival:meet_fake"),
                Identifier.parse("harvestfestival:yulif"),
                "harvestfestival.quest.meet_fake.title",
                List.of(),
                0,
                new QuestDefinition.Objective(QuestDefinition.ObjectiveType.TALK, Optional.empty(), 0),
                new QuestDefinition.Dialogues(Optional.empty(), Optional.empty(), "complete.meet"),
                QuestDefinition.Reward.NONE,
                false);
        List<QuestDefinition> completedInput = new ArrayList<>(defs.subList(0, 2));
        completedInput.add(meetingNonReal);
        List<ActiveQuestEntry> completedBuilt = StatsBookSnapshot.buildCompletedQuests(
                completedInput,
                npcId -> npcId.getNamespace() + ".npc." + npcId.getPath() + ".name",
                def -> Identifier.withDefaultNamespace("feather"));
        assertEquals(2, completedBuilt.size());
        assertEquals("complete", completedBuilt.getFirst().descriptionKey());
        assertTrue(completedBuilt.stream().noneMatch(e -> e.questId().equals(meetingNonReal.id())));

        StatsBookSnapshot questSnapshot = new StatsBookSnapshot(
                List.of(), List.of(), built, List.of(), completedBuilt);
        assertEquals(15, StatsBookModel.selectQuests(questSnapshot, QuestSubTab.ACTIVE).size());
        assertEquals(2, StatsBookModel.selectQuests(questSnapshot, QuestSubTab.COMPLETED).size());
    }

    @Test
    void openStatsBookPayloadRoundTripAndClientDispatch() {
        StatsBookSnapshot snapshot = new StatsBookSnapshot(
                List.of(new CollectionCategorySnapshot(
                        Identifier.parse("harvestfestival:shipping"),
                        "harvestfestival.stats.collection.shipping",
                        Identifier.parse("harvestfestival:strawberry"),
                        List.of(new CollectionItemEntry(
                                Identifier.parse("harvestfestival:turnip"), 60L, true, 15L)))),
                List.of(
                        new NpcRelationEntry(
                                Identifier.parse("harvestfestival:jenni"),
                                "harvestfestival.npc.jenni.name",
                                15_000,
                                3,
                                true,
                                true,
                                false,
                                false,
                                true),
                        new NpcRelationEntry(
                                Identifier.parse("harvestfestival:jade"),
                                "harvestfestival.npc.jade.name",
                                50_000,
                                10,
                                true,
                                true,
                                true,
                                true,
                                true,
                                Identifier.parse("harvestfestival:textures/entity/jade.png"))),
                List.of(new ActiveQuestEntry(
                        Identifier.parse("harvestfestival:meet_jenni"),
                        Identifier.parse("harvestfestival:jenni"),
                        "harvestfestival.npc.jenni.name",
                        "harvestfestival.quest.meet_jenni.title",
                        "harvestfestival.quest.meet_jenni.reminder",
                        Identifier.withDefaultNamespace("feather"))),
                List.of(new NoteEntry(
                        Identifier.parse("harvestfestival:farming"),
                        NoteCategory.FARMING,
                        "harvestfestival.note.farming.title",
                        "harvestfestival.note.farming.description",
                        NoteIcon.PAPER,
                        false,
                        true,
                        false)),
                List.of(new ActiveQuestEntry(
                        Identifier.parse("harvestfestival:meet_jade"),
                        Identifier.parse("harvestfestival:jade"),
                        "harvestfestival.npc.jade.name",
                        "harvestfestival.quest.meet_jade.title",
                        "harvestfestival.quest.meet_jade.complete",
                        Identifier.withDefaultNamespace("wheat_seeds")))
        );

        ByteBuf buf = Unpooled.buffer();
        try {
            OpenStatsBookPayload original = new OpenStatsBookPayload(snapshot);
            OpenStatsBookPayload.STREAM_CODEC.encode(buf, original);
            OpenStatsBookPayload decoded = OpenStatsBookPayload.STREAM_CODEC.decode(buf);
            assertEquals(original, decoded);
            assertEquals(NpcRelationEntry.DEFAULT_TEXTURE, decoded.snapshot().relations().get(0).texture());
            assertEquals(Identifier.parse("harvestfestival:textures/entity/jade.png"),
                    decoded.snapshot().relations().get(1).texture());
            assertEquals(0, buf.readableBytes());
        } finally {
            buf.release();
        }

        List<StatsBookSnapshot> dispatched = new ArrayList<>();
        try {
            OpenStatsBookPayload.setClientHandler(payload -> dispatched.add(payload.snapshot()));
            OpenStatsBookPayload.dispatchClient(new OpenStatsBookPayload(snapshot));
            assertEquals(List.of(snapshot), dispatched);
        } finally {
            OpenStatsBookPayload.setClientHandler(null);
        }
    }

    @Test
    void bundledResourcesTexturesTagsAndTranslationsAreValid() throws Exception {
        ClassLoader cl = StatsBookTest.class.getClassLoader();

        assertEquals(1, KnowledgeContent.STATS_BOOK.get().components().get(DataComponents.MAX_STACK_SIZE));

        assertImageDimensions(cl, "assets/harvestfestival/textures/item/stats_book.png", 16, 16);
        assertImageDimensions(cl, "assets/harvestfestival/textures/gui/book_cooking_left.png", 256, 256);
        assertNull(cl.getResource("assets/harvestfestival/textures/gui/book_cooking_right.png"),
                "Orphaned book_cooking_right.png must be removed");
        assertImageDimensions(cl, "assets/harvestfestival/textures/gui/icons.png", 256, 256);

        JsonObject itemModel = readJson(cl, "assets/harvestfestival/models/item/stats_book.json");
        assertEquals("harvestfestival:item/stats_book",
                itemModel.getAsJsonObject("textures").get("layer0").getAsString());

        JsonObject itemDefinition = readJson(cl, "assets/harvestfestival/items/stats_book.json");
        assertEquals("harvestfestival:item/stats_book",
                itemDefinition.getAsJsonObject("model").get("model").getAsString());

        JsonObject defaultCollection = readJson(cl, "data/harvestfestival/stats_collections/shipping.json");
        assertEquals("harvestfestival:shipping", defaultCollection.get("id").getAsString());
        assertTrue(defaultCollection.get("include_priced_items").getAsBoolean());
        assertEquals("#harvestfestival:materials", defaultCollection.getAsJsonArray("exclude_tags").get(0).getAsString());

        JsonObject miningCollection = readJson(cl, "data/harvestfestival/stats_collections/mining.json");
        assertEquals("harvestfestival:mining", miningCollection.get("id").getAsString());
        assertFalse(miningCollection.get("include_priced_items").getAsBoolean());
        assertEquals("harvestfestival:adamantite", miningCollection.get("icon").getAsString());
        assertEquals("#harvestfestival:materials", miningCollection.getAsJsonArray("item_tags").get(0).getAsString());

        // Verify shipping excludes #harvestfestival:materials while mining includes them
        List<StatsCollectionCategory> realCollections = StatsCollectionRegistry.read(
                Map.of(
                        Identifier.parse("harvestfestival:stats_collections/shipping.json"),
                        jsonResource(defaultCollection.toString()),
                        Identifier.parse("harvestfestival:stats_collections/mining.json"),
                        jsonResource(miningCollection.toString())),
                new ArrayList<String>()::add);
        assertEquals(2, realCollections.size());
        TagKey<Item> materialsTag = TagKey.create(Registries.ITEM, Identifier.parse("harvestfestival:materials"));
        record TestItem(Identifier id, long price, boolean isMaterial) {}
        List<CollectionCategorySnapshot> realBuilt = StatsBookSnapshot.buildCategories(
                realCollections,
                List.of(
                        new TestItem(Identifier.parse("harvestfestival:turnip"), 60L, false),
                        new TestItem(Identifier.parse("harvestfestival:silver"), 20L, true),
                        new TestItem(Identifier.withDefaultNamespace("copper_ingot"), 15L, true)),
                TestItem::id,
                (item, tag) -> tag.equals(materialsTag) && item.isMaterial(),
                TestItem::price,
                TrackingData.EMPTY);
        assertEquals(List.of(Identifier.parse("harvestfestival:turnip")),
                realBuilt.get(0).items().stream().map(CollectionItemEntry::itemId).toList());
        assertEquals(List.of(
                        Identifier.parse("harvestfestival:silver"),
                        Identifier.withDefaultNamespace("copper_ingot")),
                realBuilt.get(1).items().stream().map(CollectionItemEntry::itemId).toList());

        assertTagContains(cl, "data/harvestfestival/tags/item/gifts/blacklist.json", "harvestfestival:stats_book");

        List<String> requiredKeys = List.of(
                "item.harvestfestival.stats_book",
                "harvestfestival.stats.tab.collections",
                "harvestfestival.stats.tab.relations",
                "harvestfestival.stats.tab.quests",
                "harvestfestival.stats.collection.shipping",
                "harvestfestival.stats.collection.mining",
                "harvestfestival.stats.next",
                "harvestfestival.stats.previous",
                "harvestfestival.stats.page",
                "harvestfestival.stats.close",
                "harvestfestival.stats.search.hint",
                "harvestfestival.stats.collection.unknown",
                "harvestfestival.stats.collection.value",
                "harvestfestival.stats.collection.value_hidden",
                "harvestfestival.stats.collection.shipped",
                "harvestfestival.stats.collection.obtained",
                "harvestfestival.stats.collection.unobtained",
                "harvestfestival.stats.collection.empty",
                "harvestfestival.stats.relations.unknown",
                "harvestfestival.stats.relations.hearts",
                "harvestfestival.stats.relations.status.talked",
                "harvestfestival.stats.relations.status.gifted",
                "harvestfestival.stats.relations.status.married",
                "harvestfestival.stats.relations.status.unmet",
                "harvestfestival.stats.relations.empty",
                "harvestfestival.stats.quests.empty",
                "harvestfestival.stats.quests.completed_empty",
                "harvestfestival.stats.quests.tab.active",
                "harvestfestival.stats.quests.tab.completed",
                "harvestfestival.stats.quests.npc");
        Set<String> enStatsKeys = new TreeSet<>();
        Set<String> ptStatsKeys = new TreeSet<>();
        for (String langFile : List.of("assets/harvestfestival/lang/en_us.json", "assets/harvestfestival/lang/pt_br.json")) {
            JsonObject lang = readJson(cl, langFile);
            for (String key : requiredKeys) {
                assertTrue(lang.has(key), "Missing translation key " + key + " in " + langFile);
                assertFalse(lang.get(key).getAsString().isBlank(), "Blank translation key " + key + " in " + langFile);
            }
            Set<String> target = langFile.endsWith("en_us.json") ? enStatsKeys : ptStatsKeys;
            lang.keySet().stream().filter(k -> k.startsWith("harvestfestival.stats.")).forEach(target::add);
        }
        assertEquals(enStatsKeys, ptStatsKeys, "Stats translation keys must match between en_us.json and pt_br.json");
    }

    @Test
    void journalSpritesAreMigratedValidHaveActiveConsumersAndNoFarmjournalLeftovers() throws Exception {
        ClassLoader cl = StatsBookTest.class.getClassLoader();
        String base = "assets/harvestfestival/textures/gui/sprites/journal/";

        Map<String, int[]> expectedPngs = new LinkedHashMap<>();
        expectedPngs.put("panel_frame.png", new int[]{32, 32});
        expectedPngs.put("title_plaque.png", new int[]{32, 22});
        expectedPngs.put("counter_pill.png", new int[]{20, 16});
        expectedPngs.put("inner_container.png", new int[]{24, 24});
        expectedPngs.put("search_box.png", new int[]{24, 18});
        expectedPngs.put("item_slot.png", new int[]{22, 22});
        expectedPngs.put("item_slot_locked.png", new int[]{22, 22});
        expectedPngs.put("btn_close.png", new int[]{16, 16});
        expectedPngs.put("btn_close_highlighted.png", new int[]{16, 16});
        expectedPngs.put("page_prev.png", new int[]{14, 14});
        expectedPngs.put("page_prev_highlighted.png", new int[]{14, 14});
        expectedPngs.put("page_prev_disabled.png", new int[]{14, 14});
        expectedPngs.put("page_next.png", new int[]{14, 14});
        expectedPngs.put("page_next_highlighted.png", new int[]{14, 14});
        expectedPngs.put("page_next_disabled.png", new int[]{14, 14});
        expectedPngs.put("tabs/tab_left.png", new int[]{26, 26});
        expectedPngs.put("tabs/tab_left_selected.png", new int[]{26, 26});
        expectedPngs.put("tabs/tab_right.png", new int[]{26, 26});
        expectedPngs.put("tabs/tab_right_selected.png", new int[]{26, 26});
        expectedPngs.put("icons/tab_trophy.png", new int[]{16, 16});
        expectedPngs.put("icons/tab_heart.png", new int[]{16, 16});
        expectedPngs.put("icons/tab_notes.png", new int[]{16, 16});
        expectedPngs.put("icons/sub_activities.png", new int[]{16, 16});
        expectedPngs.put("icons/sub_town.png", new int[]{16, 16});
        expectedPngs.put("icons/sub_other.png", new int[]{16, 16});
        expectedPngs.put("icons/sub_quests_done.png", new int[]{16, 16});
        expectedPngs.put("status/search_icon.png", new int[]{10, 10});
        expectedPngs.put("npc_card.png", new int[]{24, 24});
        expectedPngs.put("npc_card_unknown.png", new int[]{24, 24});
        expectedPngs.put("portrait_frame.png", new int[]{28, 28});
        expectedPngs.put("portraits/portrait_unknown.png", new int[]{24, 24});
        expectedPngs.put("status/talk_done.png", new int[]{12, 12});
        expectedPngs.put("status/talk_pending.png", new int[]{12, 12});
        expectedPngs.put("status/gift_done.png", new int[]{12, 12});
        expectedPngs.put("status/gift_pending.png", new int[]{12, 12});
        expectedPngs.put("list_row.png", new int[]{24, 22});
        expectedPngs.put("list_row_selected.png", new int[]{24, 22});
        expectedPngs.put("detail_card.png", new int[]{24, 24});
        expectedPngs.put("scrollbar_track.png", new int[]{8, 24});
        expectedPngs.put("scrollbar_thumb.png", new int[]{8, 18});

        List<String> nineSliceSprites = List.of(
                "panel_frame.png",
                "title_plaque.png",
                "counter_pill.png",
                "inner_container.png",
                "search_box.png",
                "item_slot.png",
                "item_slot_locked.png",
                "npc_card.png",
                "npc_card_unknown.png",
                "portrait_frame.png",
                "list_row.png",
                "list_row_selected.png",
                "detail_card.png",
                "scrollbar_track.png",
                "scrollbar_thumb.png");

        assertEquals(40, expectedPngs.size());
        assertEquals(15, nineSliceSprites.size());

        for (var entry : expectedPngs.entrySet()) {
            String rel = entry.getKey();
            int[] dim = entry.getValue();
            assertImageDimensions(cl, base + rel, dim[0], dim[1]);
        }

        for (String rel : nineSliceSprites) {
            int[] dim = expectedPngs.get(rel);
            try (var stream = cl.getResourceAsStream(base + rel + ".mcmeta")) {
                assertNotNull(stream, "Missing mcmeta for " + rel);
                JsonObject meta = JsonParser.parseReader(
                        new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
                JsonObject scaling = meta.getAsJsonObject("gui").getAsJsonObject("scaling");
                assertEquals("nine_slice", scaling.get("type").getAsString(), "Invalid scaling type for " + rel);
                assertEquals(dim[0], scaling.get("width").getAsInt(), "mcmeta width mismatch for " + rel);
                assertEquals(dim[1], scaling.get("height").getAsInt(), "mcmeta height mismatch for " + rel);
            }
        }

        // Seasonal corners reused by StatsBookScreen must exist for all 4 seasons + null fallback.
        assertEquals("calendar/seasons/spring/corner_tl",
                StatsBookLayout.seasonalCornerSpritePath("corner_tl", null));
        for (Season season : Season.values()) {
            for (String corner : List.of("corner_tl", "corner_tr", "corner_bl", "corner_br")) {
                String path = "assets/harvestfestival/textures/gui/sprites/"
                        + StatsBookLayout.seasonalCornerSpritePath(corner, season) + ".png";
                assertNotNull(cl.getResource(path), "Missing seasonal corner sprite: " + path);
            }
        }

        Path projectRoot = findProjectRoot();
        Path journalDir = projectRoot.resolve("src/main/resources/" + base);
        Set<String> actualPngs = new TreeSet<>();
        Set<String> actualMcmetas = new TreeSet<>();
        try (Stream<Path> walk = Files.walk(journalDir)) {
            for (Path p : walk.filter(Files::isRegularFile).toList()) {
                String rel = journalDir.relativize(p).toString().replace('\\', '/');
                if (rel.endsWith(".png")) {
                    actualPngs.add(rel);
                } else if (rel.endsWith(".png.mcmeta")) {
                    actualMcmetas.add(rel.substring(0, rel.length() - ".mcmeta".length()));
                } else {
                    fail("Unexpected non-sprite file in journal resources: " + rel);
                }
            }
        }
        assertEquals(new TreeSet<>(expectedPngs.keySet()), actualPngs,
                "Journal sprites directory must match exact active PNG set");
        assertEquals(new TreeSet<>(nineSliceSprites), actualMcmetas,
                "Journal sprites directory must match exact active mcmeta set");
        assertTrue(actualPngs.stream().noneMatch(p -> p.startsWith("status/heart_")),
                "Custom status/heart_*.png sprites must not be migrated; use vanilla hearts");

        // All 19 NPC textures declared in data/harvestfestival/npcs/*.json must exist as 64x64 PNGs.
        Path npcsDir = projectRoot.resolve("src/main/resources/data/harvestfestival/npcs");
        int npcCount = 0;
        try (Stream<Path> walk = Files.walk(npcsDir)) {
            for (Path p : walk.filter(f -> Files.isRegularFile(f) && f.toString().endsWith(".json")).sorted().toList()) {
                JsonObject npcJson = JsonParser.parseString(Files.readString(p, StandardCharsets.UTF_8)).getAsJsonObject();
                Identifier texture = Identifier.parse(npcJson.get("texture").getAsString());
                assertImageDimensions(cl, "assets/" + texture.getNamespace() + "/" + texture.getPath(), 64, 64);
                npcCount++;
            }
        }
        assertEquals(19, npcCount, "Expected 19 NPC JSON definitions with 64x64 skins");

        assertFalse(Files.exists(projectRoot.resolve("ui-staging/farm_journal_sprites_26_2")),
                "ui-staging/farm_journal_sprites_26_2 must be removed in 53-C3");

        Path resourcesDir = projectRoot.resolve("src/main/resources");
        try (Stream<Path> walk = Files.walk(resourcesDir)) {
            for (Path p : walk.toList()) {
                String fileName = p.getFileName().toString();
                assertFalse(fileName.contains("farmjournal"), "Unexpected farmjournal path in resources: " + p);
                if (Files.isRegularFile(p) && (fileName.endsWith(".json") || fileName.endsWith(".mcmeta"))) {
                    String content = Files.readString(p, StandardCharsets.UTF_8);
                    assertFalse(content.contains("farmjournal:"), "Unexpected farmjournal: reference in " + p);
                }
            }
        }
    }

    @Test
    void adaptiveLayoutCoversResolutionAndScaleMatrixWithoutOverlap() {
        int[][] resolutions = {
                {854, 480},
                {1280, 720},
                {1366, 768},
                {1920, 1080}
        };
        int[] scales = {1, 2, 3, 4, 0}; // 0 = Auto

        for (int[] res : resolutions) {
            for (int requestedScale : scales) {
                int[] logical = logicalViewport(res[0], res[1], requestedScale);
                String label = res[0] + "x" + res[1] + " scale=" + requestedScale
                        + " logical=" + logical[0] + "x" + logical[1];
                assertValidLayout(logical[0], logical[1], label);
            }
        }

        for (int[] logical : new int[][]{{320, 240}, {427, 240}, {427, 248}, {427, 249}, {456, 256}, {480, 270}}) {
            assertValidLayout(logical[0], logical[1], "edge logical=" + logical[0] + "x" + logical[1]);
        }

        // Dynamic collection pagination preserves backwards-compatible COLLECTION_PAGE_SIZE = 112.
        assertEquals(112, StatsBookModel.COLLECTION_PAGE_SIZE);
        StatsBookLayout standard = StatsBookLayout.compute(640, 360);
        assertEquals(12, standard.collectionCols());
        assertEquals(6, standard.collectionRows());
        assertEquals(72, standard.collectionPageSize());

        List<CollectionItemEntry> many = new ArrayList<>();
        for (int i = 0; i < 150; i++) {
            many.add(new CollectionItemEntry(Identifier.parse("harvestfestival:item_" + i), 10L, true, 1L));
        }
        PageSlice<CollectionItemEntry> dynamicSlice = StatsBookModel.paginate(many, 0, standard.collectionPageSize());
        assertEquals(72, dynamicSlice.items().size());
        assertEquals(3, dynamicSlice.totalPages());
        PageSlice<CollectionItemEntry> lastDynamic = StatsBookModel.paginate(many, 2, standard.collectionPageSize());
        assertEquals(6, lastDynamic.items().size());

        // Dynamic Relations card pagination preserves backwards-compatible RELATIONS_PAGE_SIZE = 14.
        assertEquals(14, StatsBookModel.RELATIONS_PAGE_SIZE);
        assertEquals(8, standard.relationsPageSize());
        assertEquals(4, standard.relationsRowsPerColumn());
        List<NpcRelationEntry> nineteenNpcs = new ArrayList<>();
        for (int i = 0; i < 19; i++) {
            nineteenNpcs.add(new NpcRelationEntry(
                    Identifier.parse("harvestfestival:npc_" + i),
                    "harvestfestival.npc." + i + ".name",
                    i * 1000,
                    Math.min(10, i),
                    true,
                    false,
                    false,
                    false,
                    false));
        }
        PageSlice<NpcRelationEntry> relPage0 = StatsBookModel.paginate(nineteenNpcs, 0, standard.relationsPageSize());
        assertEquals(8, relPage0.items().size());
        assertEquals(3, relPage0.totalPages());
        PageSlice<NpcRelationEntry> relPage1 = StatsBookModel.paginate(nineteenNpcs, 1, standard.relationsPageSize());
        assertEquals(8, relPage1.items().size());
        PageSlice<NpcRelationEntry> relPage2 = StatsBookModel.paginate(nineteenNpcs, 2, standard.relationsPageSize());
        assertEquals(3, relPage2.items().size());

        // Scrollbar math helpers for Notes and Quests split list.
        assertEquals(0, StatsBookModel.clampScrollOffset(5, 4, 6));
        assertEquals(0, StatsBookModel.clampScrollOffset(-3, 12, 6));
        assertEquals(6, StatsBookModel.clampScrollOffset(99, 12, 6));

        ScrollbarMetrics fullTrack = StatsBookModel.computeScrollbar(100, 142, 4, 6, 0, 18);
        assertEquals(100, fullTrack.thumbY());
        assertEquals(142, fullTrack.thumbHeight());
        assertEquals(0, StatsBookModel.scrollOffsetForThumbDrag(100, 142, 4, 6, 18, 150.0D));

        ScrollbarMetrics topThumb = StatsBookModel.computeScrollbar(100, 142, 20, 6, 0, 18);
        assertEquals(100, topThumb.thumbY());
        assertTrue(topThumb.thumbHeight() >= 18 && topThumb.thumbHeight() < 142);

        ScrollbarMetrics bottomThumb = StatsBookModel.computeScrollbar(100, 142, 20, 6, 14, 18);
        assertEquals(100 + 142 - bottomThumb.thumbHeight(), bottomThumb.thumbY());

        assertEquals(0, StatsBookModel.scrollOffsetForThumbDrag(100, 142, 20, 6, 18, 90.0D));
        assertEquals(14, StatsBookModel.scrollOffsetForThumbDrag(100, 142, 20, 6, 18, 260.0D));
        int midOffset = StatsBookModel.scrollOffsetForThumbDrag(100, 142, 20, 6, 18, 171.0D);
        assertTrue(midOffset >= 6 && midOffset <= 8, "expected midpoint scroll offset ~7, got " + midOffset);

        ScrollbarMetrics minThumb = StatsBookModel.computeScrollbar(50, 142, 500, 6, 0, 18);
        assertEquals(18, minThumb.thumbHeight());
    }

    @Test
    void animalRelationsModelSortingPaginationCodecAndTranslationsWork() throws Exception {
        assertEquals(List.of(RelationsSubTab.NPCS, RelationsSubTab.ANIMALS), List.of(RelationsSubTab.values()));

        // Hearts & highestUnlockedSize thresholds
        assertEquals(0, AnimalRelationEntry.computeHearts(0));
        assertEquals(3, AnimalRelationEntry.computeHearts(9_000));
        assertEquals(6, AnimalRelationEntry.computeHearts(18_000));
        assertEquals(10, AnimalRelationEntry.computeHearts(AnimalStats.MAX_HAPPINESS));

        AnimalStats cowStats = AnimalStats.createDefault(AnimalSpecies.COW, null)
                .affectHappiness(18_500).stats()
                .feed().stats()
                .pet().stats();
        AnimalRelationEntry cowEntry = AnimalRelationEntry.fromStats(12, "Bessie", false, false, cowStats);
        assertEquals(SizeableSize.LARGE, cowEntry.highestUnlockedSize());
        assertTrue(cowEntry.needsCleaning());
        assertFalse(cowEntry.hasCollectedAllProducts());
        assertEquals("Bessie", StatsBookModel.animalDisplayName(cowEntry, k -> "Fallback"));

        AnimalStats medStats = AnimalStats.createDefault(AnimalSpecies.SHEEP, null).affectHappiness(9_000).stats();
        AnimalRelationEntry sheepEntry = AnimalRelationEntry.fromStats(5, "", false, true, medStats);
        assertEquals(SizeableSize.MEDIUM, sheepEntry.highestUnlockedSize());
        assertEquals("Sheep", StatsBookModel.animalDisplayName(sheepEntry, k -> k.endsWith(".sheep") ? "Sheep" : k));

        AnimalStats babyChickenStats = AnimalStats.createDefault(AnimalSpecies.CHICKEN, null);
        AnimalRelationEntry chickEntry = AnimalRelationEntry.fromStats(2, "Pip", true, false, babyChickenStats);
        assertEquals(SizeableSize.SMALL, chickEntry.highestUnlockedSize());
        assertFalse(chickEntry.needsCleaning());
        assertFalse(chickEntry.hasCollectedAllProducts());

        // Sorting: species ordinal (COW < SHEEP < CHICKEN), then customName case-insensitive, then entityId
        List<AnimalRelationEntry> sorted = StatsBookSnapshot.buildAnimalRelations(List.of(
                chickEntry,
                sheepEntry,
                AnimalRelationEntry.fromStats(99, "alpha", false, false, AnimalStats.createDefault(AnimalSpecies.COW, null)),
                cowEntry));
        assertEquals(List.of("alpha", "Bessie", "", "Pip"), sorted.stream().map(AnimalRelationEntry::customName).toList());

        // Pagination by 14
        List<AnimalRelationEntry> many = new ArrayList<>();
        for (int i = 0; i < 16; i++) {
            many.add(AnimalRelationEntry.fromStats(i + 1, "Cow " + i, false, false, cowStats));
        }
        PageSlice<AnimalRelationEntry> page0 = StatsBookModel.paginate(many, 0, StatsBookModel.RELATIONS_PAGE_SIZE);
        assertEquals(14, page0.items().size());
        assertEquals(2, page0.totalPages());
        assertTrue(page0.hasNext());
        PageSlice<AnimalRelationEntry> page1 = StatsBookModel.paginate(many, 1, StatsBookModel.RELATIONS_PAGE_SIZE);
        assertEquals(2, page1.items().size());
        assertFalse(page1.hasNext());

        // OpenStatsBookPayload round-trip & withNoteMarkedRead preserves animals
        Identifier noteId = Identifier.parse("harvestfestival:care_cows");
        StatsBookSnapshot snap = new StatsBookSnapshot(
                List.of(),
                List.of(),
                List.of(),
                List.of(new NoteEntry(noteId, NoteCategory.FARMING, "t", "d", NoteIcon.PAPER, false, true, false)),
                List.of(),
                sorted);
        StatsBookSnapshot marked = snap.withNoteMarkedRead(noteId);
        assertEquals(sorted, marked.animals());
        assertTrue(marked.notes().getFirst().read());

        ByteBuf buf = Unpooled.buffer();
        try {
            OpenStatsBookPayload original = new OpenStatsBookPayload(marked);
            OpenStatsBookPayload.STREAM_CODEC.encode(buf, original);
            OpenStatsBookPayload decoded = OpenStatsBookPayload.STREAM_CODEC.decode(buf);
            assertEquals(original, decoded);
            assertEquals(0, buf.readableBytes());
        } finally {
            buf.release();
        }

        // Translation parity for PageAnimals keys
        ClassLoader cl = StatsBookTest.class.getClassLoader();
        List<String> animalKeys = List.of(
                "harvestfestival.stats.relations.tab.npcs",
                "harvestfestival.stats.relations.tab.animals",
                "harvestfestival.stats.relations.animals.empty",
                "harvestfestival.stats.relations.animals.empty_hint",
                "harvestfestival.stats.relations.animals.baby",
                "harvestfestival.stats.relations.animals.ranch_tag",
                "harvestfestival.stats.relations.animals.happiness",
                "harvestfestival.stats.relations.animals.max_size",
                "harvestfestival.stats.relations.animals.fed",
                "harvestfestival.stats.relations.animals.loved",
                "harvestfestival.stats.relations.animals.cleaned",
                "harvestfestival.stats.relations.animals.treated",
                "harvestfestival.stats.relations.animals.yes",
                "harvestfestival.stats.relations.animals.no",
                "harvestfestival.stats.relations.animals.treat_progress",
                "harvestfestival.stats.relations.animals.products",
                "harvestfestival.stats.relations.animals.products_baby",
                "harvestfestival.stats.relations.animals.products_sick",
                "harvestfestival.stats.relations.animals.sick_warning",
                "harvestfestival.stats.relations.animals.pregnant");
        for (String langFile : List.of("assets/harvestfestival/lang/en_us.json", "assets/harvestfestival/lang/pt_br.json")) {
            JsonObject lang = readJson(cl, langFile);
            for (String key : animalKeys) {
                assertTrue(lang.has(key), "Missing translation key " + key + " in " + langFile);
                assertFalse(lang.get(key).getAsString().isBlank(), "Blank translation key " + key + " in " + langFile);
            }
        }
    }

    private static NpcDefinition npc(String id, boolean marriageCandidate) {
        return new NpcDefinition(
                Identifier.parse(id),
                NpcDefinition.Age.ADULT,
                1.0F,
                0.0F,
                Optional.empty(),
                false,
                Identifier.parse("harvestfestival:textures/entity/npc/jenni.png"),
                List.of(),
                Optional.empty(),
                marriageCandidate);
    }

    private static Resource jsonResource(String json) {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        return new Resource((PackResources) null, () -> new ByteArrayInputStream(bytes));
    }

    private static void assertImageDimensions(ClassLoader cl, String path, int width, int height) throws Exception {
        try (var stream = cl.getResourceAsStream(path)) {
            assertNotNull(stream, "Missing texture: " + path);
            BufferedImage image = ImageIO.read(stream);
            assertNotNull(image, "Unreadable texture: " + path);
            assertEquals(width, image.getWidth(), "Unexpected width for " + path);
            assertEquals(height, image.getHeight(), "Unexpected height for " + path);
        }
    }

    private static JsonObject readJson(ClassLoader cl, String path) throws Exception {
        try (var stream = cl.getResourceAsStream(path)) {
            assertNotNull(stream, "Missing resource: " + path);
            return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    private static void assertValidLayout(int screenW, int screenH, String label) {
        StatsBookLayout l = StatsBookLayout.compute(screenW, screenH);
        boolean expectedCompact = screenH <= StatsBookLayout.COMPACT_HEIGHT_THRESHOLD;
        assertEquals(expectedCompact, l.compact(), "compact flag mismatch for " + label);

        if (screenW >= 640 && screenH >= 360) {
            assertEquals(StatsBookLayout.MAX_PANEL_WIDTH, l.panelW(), "panel should not stretch for " + label);
            assertEquals((screenW - l.panelW()) / 2, l.panelX(), "panel should be horizontally centered for " + label);
        }

        // Panel, overhanging title plaque, and protruding tabs strictly inside viewport.
        assertTrue(l.panelX() >= 0 && l.panelX() + l.panelW() <= screenW, "panel X out of bounds for " + label);
        assertTrue(l.leftTabX() >= 0, "left tabs clipped at left edge for " + label);
        assertTrue(l.rightTabX() + StatsBookLayout.TAB_SIZE <= screenW, "right tabs clipped at right edge for " + label);
        assertTrue(l.titlePlaqueY() >= 0, "title plaque clipped at top for " + label);
        assertTrue(l.panelBottom() <= screenH, "panel clipped at bottom for " + label);

        int plaqueW = l.titlePlaqueWidth(200);
        Rect titlePlaque = new Rect(l.titlePlaqueX(plaqueW), l.titlePlaqueY(), plaqueW, StatsBookLayout.TITLE_PLAQUE_HEIGHT);
        Rect closeBtn = new Rect(l.closeX(), l.closeY(),
                StatsBookLayout.CLOSE_BUTTON_SIZE, StatsBookLayout.CLOSE_BUTTON_SIZE);
        Rect searchBox = new Rect(l.searchBoxX(), l.searchBoxY(), l.searchBoxW(), StatsBookLayout.SEARCH_BOX_HEIGHT);
        Rect inner = new Rect(l.innerX(), l.innerY(), l.innerW(), l.innerH());
        Rect content = new Rect(l.contentX(), l.contentY(), l.contentW(), l.contentH());
        Rect grid = new Rect(l.collectionGridX(), l.collectionGridY(), l.collectionGridW(), l.collectionGridH());
        Rect prevBtn = new Rect(l.pagePrevX(), l.footerY(),
                StatsBookLayout.PAGE_BUTTON_SIZE, StatsBookLayout.PAGE_BUTTON_SIZE);
        Rect nextBtn = new Rect(l.pageNextX(), l.footerY(),
                StatsBookLayout.PAGE_BUTTON_SIZE, StatsBookLayout.PAGE_BUTTON_SIZE);

        assertFalse(titlePlaque.intersects(closeBtn), "title plaque overlaps close button for " + label);
        assertFalse(titlePlaque.intersects(searchBox), "title plaque overlaps search box for " + label);
        assertFalse(closeBtn.intersects(searchBox), "close button overlaps search box for " + label);
        assertFalse(searchBox.intersects(inner), "search box overlaps inner container for " + label);
        assertFalse(prevBtn.intersects(inner), "prev button overlaps inner container for " + label);
        assertFalse(nextBtn.intersects(inner), "next button overlaps inner container for " + label);
        assertFalse(prevBtn.intersects(nextBtn), "pagination buttons overlap for " + label);
        assertTrue(prevBtn.y() + prevBtn.h() <= l.panelBottom() - 8, "pagination crowds bottom border for " + label);
        assertTrue(inner.contains(content), "content escapes inner container for " + label);
        assertTrue(inner.contains(grid), "collection grid escapes inner container for " + label);
        assertTrue(l.collectionCols() >= 9 && l.collectionRows() >= 6,
                "collection grid too small (" + l.collectionCols() + "x" + l.collectionRows() + ") for " + label);

        for (int textW : new int[]{16, 60, 140}) {
            int pillW = l.counterPillWidth(textW);
            Rect counterPill = new Rect(l.counterPillX(), l.counterPillY(), pillW, StatsBookLayout.COUNTER_PILL_HEIGHT);
            assertFalse(counterPill.intersects(titlePlaque), "counter pill overlaps title plaque for " + label);
            assertFalse(counterPill.intersects(searchBox), "counter pill overlaps search box for " + label);
            assertFalse(counterPill.intersects(inner), "counter pill overlaps inner container for " + label);
            assertFalse(counterPill.intersects(closeBtn), "counter pill overlaps close button for " + label);
        }

        // Tabs stay strictly between upper and lower seasonal corners.
        int topCornerBottom = l.panelY() - 12 + 48;
        int bottomCornerTop = l.panelY() + l.panelH() - 38;
        for (int i = 0; i < 4; i++) {
            int ly = l.leftTabY(i);
            assertTrue(ly >= topCornerBottom, "left tab " + i + " overlaps top corner for " + label);
            assertTrue(ly + StatsBookLayout.TAB_SIZE <= bottomCornerTop,
                    "left tab " + i + " overlaps bottom corner for " + label);
        }

        // Flush 26x26 tabs preserve the 2px outer shadow against panel_frame and center 16x16 icons inside 19x16 parchment.
        assertEquals(0, StatsBookLayout.TAB_OVERLAP, "tabs must sit flush against panel_frame");
        for (boolean leftSide : new boolean[]{true, false}) {
            int tabX = leftSide ? l.leftTabX() : l.rightTabX();
            int tabY = l.tabsStartY();
            Rect parchment = leftSide
                    ? new Rect(tabX + 5, tabY + 5, 19, 16)
                    : new Rect(tabX + 2, tabY + 5, 19, 16);
            Rect hover = new Rect(
                    StatsBookLayout.tabHoverX(tabX, leftSide),
                    StatsBookLayout.tabHoverY(tabY),
                    StatsBookLayout.tabHoverW(),
                    StatsBookLayout.tabHoverH());
            assertEquals(parchment, hover, "tab hover must match exact parchment interior for leftSide=" + leftSide);
            Rect icon = new Rect(
                    StatsBookLayout.tabIconX(tabX, leftSide),
                    StatsBookLayout.tabIconY(tabY),
                    StatsBookLayout.TAB_ICON_SIZE,
                    StatsBookLayout.TAB_ICON_SIZE);
            assertTrue(parchment.contains(icon), "tab icon escapes parchment interior for leftSide=" + leftSide);
            int expectedLeftMargin = leftSide ? 2 : 1;
            int expectedRightMargin = leftSide ? 1 : 2;
            assertEquals(expectedLeftMargin, icon.x() - parchment.x(),
                    "tab icon left margin mismatch for leftSide=" + leftSide);
            assertEquals(expectedRightMargin, parchment.right() - icon.right(),
                    "tab icon right margin mismatch for leftSide=" + leftSide);
            Rect unread = new Rect(
                    StatsBookLayout.tabUnreadX(tabX, leftSide),
                    StatsBookLayout.tabUnreadY(tabY),
                    StatsBookLayout.TAB_UNREAD_SIZE,
                    StatsBookLayout.TAB_UNREAD_SIZE);
            assertTrue(parchment.contains(unread), "tab unread badge escapes parchment interior for leftSide=" + leftSide);
        }

        // Preserved two-column tabs fit strictly inside content area without overlapping divider.
        Rect leftCol = new Rect(l.leftColumnX(), l.contentY(), l.columnWidth(), l.contentH());
        Rect rightCol = new Rect(l.rightColumnX(), l.contentY(), l.columnWidth(), l.contentH());
        assertTrue(content.contains(leftCol), "left column escapes content for " + label);
        assertTrue(content.contains(rightCol), "right column escapes content for " + label);
        assertFalse(leftCol.intersects(rightCol), "columns overlap for " + label);
        assertTrue(l.dividerX() >= leftCol.right() && l.dividerX() < rightCol.x(),
                "divider out of column gap for " + label);

        // Relations 2x4 card grid geometry and internal non-overlap guarantees.
        RelationCardMetrics cards = l.relationCards();
        assertEquals(2, cards.cols(), "relations cols must be 2 for " + label);
        assertEquals(4, cards.rows(), "relations rows must be 4 for " + label);
        assertEquals(8, cards.pageSize(), "relations pageSize must be 8 for " + label);
        assertEquals(cards.rows(), l.relationsRowsPerColumn(), "relationsRowsPerColumn mismatch for " + label);
        assertEquals(cards.pageSize(), l.relationsPageSize(), "relationsPageSize mismatch for " + label);

        Rect relGrid = new Rect(cards.gridX(), cards.gridY(), cards.gridW(), cards.gridH());
        assertTrue(inner.contains(relGrid), "relations card grid escapes inner container for " + label);

        List<Rect> cardRects = new ArrayList<>(cards.pageSize());
        for (int row = 0; row < cards.rows(); row++) {
            for (int col = 0; col < cards.cols(); col++) {
                int cx = cards.cardX(col);
                int cy = cards.cardY(row);
                Rect card = new Rect(cx, cy, cards.cardW(), cards.cardH());
                assertTrue(inner.contains(card), "relation card (" + col + "," + row + ") escapes inner for " + label);
                for (Rect prev : cardRects) {
                    assertFalse(card.intersects(prev), "relation cards overlap for " + label);
                }
                cardRects.add(card);

                Rect frame = new Rect(
                        cards.portraitFrameX(cx),
                        cards.portraitFrameY(cy),
                        cards.portraitFrameSize(),
                        cards.portraitFrameSize());
                assertTrue(card.contains(frame), "portrait frame escapes card for " + label);

                int pInnerSize = cards.portraitInnerSize();
                assertTrue(pInnerSize >= 16, "portrait inner size too small for " + label);
                Rect pInner = new Rect(cards.portraitInnerX(cx), cards.portraitInnerY(cy), pInnerSize, pInnerSize);
                assertTrue(frame.contains(pInner), "portrait inner escapes frame for " + label);

                Rect animalIcon = new Rect(cards.animalIconX(cx), cards.animalIconY(cy), 16, 16);
                assertTrue(frame.contains(animalIcon), "animal icon escapes frame for " + label);

                Rect giftIcon = new Rect(
                        cards.giftIconX(cx),
                        cards.statusIconY(cy),
                        StatsBookLayout.STATUS_ICON_SIZE,
                        StatsBookLayout.STATUS_ICON_SIZE);
                Rect talkIcon = new Rect(
                        cards.talkIconX(cx),
                        cards.statusIconY(cy),
                        StatsBookLayout.STATUS_ICON_SIZE,
                        StatsBookLayout.STATUS_ICON_SIZE);
                Rect marriedBadge = new Rect(
                        cards.marriedBadgeX(cx),
                        cards.statusIconY(cy) + 2,
                        StatsBookLayout.ANIMAL_BADGE_SIZE,
                        StatsBookLayout.ANIMAL_BADGE_SIZE);
                Rect hearts = new Rect(
                        cards.infoX(cx),
                        cards.heartsY(cy),
                        cards.heartsTotalWidth(RelationshipData.MAX_HEARTS),
                        StatsBookLayout.HEART_SIZE);

                assertTrue(card.contains(giftIcon), "gift icon escapes card for " + label);
                assertTrue(card.contains(talkIcon), "talk icon escapes card for " + label);
                assertTrue(card.contains(marriedBadge), "married badge escapes card for " + label);
                assertTrue(card.contains(hearts), "hearts escape card for " + label);
                assertTrue(hearts.x() >= cards.infoX(cx) && hearts.right() <= cards.infoRight(cx),
                        "hearts exceed info bounds for " + label);
                assertFalse(giftIcon.intersects(talkIcon), "gift and talk icons overlap for " + label);
                assertFalse(talkIcon.intersects(marriedBadge), "talk icon and married badge overlap for " + label);
                assertFalse(frame.intersects(hearts), "portrait frame overlaps hearts for " + label);
                assertFalse(frame.intersects(marriedBadge), "portrait frame overlaps married badge for " + label);
                assertFalse(giftIcon.intersects(hearts), "gift icon overlaps hearts for " + label);
                assertFalse(talkIcon.intersects(hearts), "talk icon overlaps hearts for " + label);
                assertFalse(marriedBadge.intersects(hearts), "married badge overlaps hearts for " + label);
                assertTrue(cards.npcNameMaxWidth(false) >= 24, "npc name width too narrow for " + label);
                assertTrue(cards.npcNameMaxWidth(true) >= 24, "married npc name width too narrow for " + label);

                // All 6 simultaneous animal badges (F, ♥, T, C, !, ★) leave >= 20px for name without colliding.
                int cursorX = cards.infoRight(cx) - StatsBookLayout.ANIMAL_BADGE_SIZE;
                int leftmostAnimalBadgeX = cursorX - 5 * cards.animalBadgeStride();
                Rect allAnimalBadges = new Rect(
                        leftmostAnimalBadgeX,
                        cards.animalBadgeY(cy),
                        (cards.infoRight(cx) - leftmostAnimalBadgeX),
                        StatsBookLayout.ANIMAL_BADGE_SIZE);
                assertTrue(card.contains(allAnimalBadges), "animal badges escape card for " + label);
                assertFalse(frame.intersects(allAnimalBadges), "portrait frame overlaps animal badges for " + label);
                assertFalse(hearts.intersects(allAnimalBadges), "hearts overlap animal badges for " + label);
                assertTrue(leftmostAnimalBadgeX - 3 - cards.infoX(cx) >= 20,
                        "animal name width too narrow with 6 badges for " + label);
            }
        }

        // Master-detail split list geometry shared by Notes and Quests.
        SplitListMetrics split = l.splitList();
        assertTrue(split.visibleRows() >= 6, "split list visibleRows too small for " + label);
        assertTrue(split.rowW() >= 88, "split list rowW too narrow for " + label);
        assertTrue(split.detailInnerW() >= 118, "detail inner width too narrow for NoteVisualRenderer in " + label);
        assertTrue(split.detailInnerH() >= 136, "detail inner height too short for " + label);

        Rect leftRows = new Rect(split.listX(), split.listY(), split.rowW(), split.listHeight());
        Rect track = new Rect(split.trackX(), split.trackY(), StatsBookLayout.SCROLLBAR_WIDTH, split.trackH());
        Rect detailCard = new Rect(split.detailX(), split.detailY(), split.detailW(), split.detailH());
        assertTrue(inner.contains(leftRows), "split list rows escape inner container for " + label);
        assertTrue(inner.contains(track), "scrollbar track escapes inner container for " + label);
        assertTrue(inner.contains(detailCard), "detail card escapes inner container for " + label);
        assertFalse(leftRows.intersects(track), "split list rows overlap scrollbar track for " + label);
        assertFalse(leftRows.intersects(detailCard), "split list rows overlap detail card for " + label);
        assertFalse(track.intersects(detailCard), "scrollbar track overlaps detail card for " + label);
        assertEquals(split.listHeight(), split.trackH(), "scrollbar track height must match list height for " + label);

        for (int row = 0; row < split.visibleRows(); row++) {
            Rect r = new Rect(split.listX(), split.rowY(row), split.rowW(), StatsBookLayout.LIST_ROW_HEIGHT);
            assertTrue(leftRows.contains(r), "split list row " + row + " escapes list bounds for " + label);
        }

        Rect detailPrev = new Rect(split.detailPrevX(), l.footerY(),
                StatsBookLayout.PAGE_BUTTON_SIZE, StatsBookLayout.PAGE_BUTTON_SIZE);
        Rect detailNext = new Rect(split.detailNextX(), l.footerY(),
                StatsBookLayout.PAGE_BUTTON_SIZE, StatsBookLayout.PAGE_BUTTON_SIZE);
        assertFalse(detailPrev.intersects(detailNext), "detail pagination buttons overlap for " + label);
        assertFalse(detailPrev.intersects(inner), "detail prev overlaps inner container for " + label);
        assertFalse(detailNext.intersects(inner), "detail next overlaps inner container for " + label);
        assertTrue(detailPrev.y() + detailPrev.h() <= l.panelBottom() - 8,
                "detail pagination crowds bottom border for " + label);
    }

    /** Exact MC 26.2 {@code Window.calculateScale(requestedScale, false)} + {@code ceil} viewport size. */
    private static int[] logicalViewport(int fbWidth, int fbHeight, int requestedScale) {
        int scale = 1;
        while (scale != requestedScale
                && scale < fbWidth
                && scale < fbHeight
                && fbWidth / (scale + 1) >= 320
                && fbHeight / (scale + 1) >= 240) {
            scale++;
        }
        int logicalW = (int) Math.ceil((double) fbWidth / scale);
        int logicalH = (int) Math.ceil((double) fbHeight / scale);
        return new int[]{logicalW, logicalH};
    }

    private static Path findProjectRoot() {
        Path dir = Path.of("").toAbsolutePath().normalize();
        while (dir != null) {
            if (Files.isDirectory(dir.resolve("src/main/resources/assets/harvestfestival"))) {
                return dir;
            }
            dir = dir.getParent();
        }
        fail("Could not locate project root from " + Path.of("").toAbsolutePath());
        return null;
    }

    private record Rect(int x, int y, int w, int h) {
        int right() {
            return x + w;
        }

        int bottom() {
            return y + h;
        }

        boolean intersects(Rect other) {
            return x < other.right() && right() > other.x && y < other.bottom() && bottom() > other.y;
        }

        boolean contains(Rect other) {
            return x <= other.x && y <= other.y && right() >= other.right() && bottom() >= other.bottom();
        }
    }

    private static void assertTagContains(ClassLoader cl, String path, String expected) throws Exception {
        JsonObject tag = readJson(cl, path);
        JsonArray values = tag.getAsJsonArray("values");
        List<String> entries = new ArrayList<>();
        values.forEach(element -> entries.add(element.getAsString()));
        assertTrue(entries.contains(expected), "Expected " + expected + " in " + path);
    }
}
