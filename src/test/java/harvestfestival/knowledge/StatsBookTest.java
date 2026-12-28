package harvestfestival.knowledge;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import harvestfestival.animals.AnimalSpecies;
import harvestfestival.animals.AnimalStats;
import harvestfestival.core.SizeableSize;
import harvestfestival.knowledge.StatsBookModel.CollectionSummary;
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
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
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
        assertEquals("Jade", StatsBookModel.relationDisplayName(jade, k -> "Jade"));

        NpcRelationEntry jenni = relations.stream()
                .filter(r -> r.npcId().equals(Identifier.parse("harvestfestival:jenni")))
                .findFirst().orElseThrow();
        assertEquals(5, jenni.hearts());
        assertTrue(jenni.met());
        assertTrue(jenni.talked());
        assertTrue(jenni.gifted());
        assertFalse(jenni.married());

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
                List.of(new NpcRelationEntry(
                        Identifier.parse("harvestfestival:jenni"),
                        "harvestfestival.npc.jenni.name",
                        15_000,
                        3,
                        true,
                        true,
                        false,
                        false,
                        true)),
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
        assertImageDimensions(cl, "assets/harvestfestival/textures/gui/book_cooking_right.png", 256, 256);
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
        for (String langFile : List.of("assets/harvestfestival/lang/en_us.json", "assets/harvestfestival/lang/pt_br.json")) {
            JsonObject lang = readJson(cl, langFile);
            for (String key : requiredKeys) {
                assertTrue(lang.has(key), "Missing translation key " + key + " in " + langFile);
                assertFalse(lang.get(key).getAsString().isBlank(), "Blank translation key " + key + " in " + langFile);
            }
        }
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

    private static void assertTagContains(ClassLoader cl, String path, String expected) throws Exception {
        JsonObject tag = readJson(cl, path);
        JsonArray values = tag.getAsJsonArray("values");
        List<String> entries = new ArrayList<>();
        values.forEach(element -> entries.add(element.getAsString()));
        assertTrue(entries.contains(expected), "Expected " + expected + " in " + path);
    }
}
