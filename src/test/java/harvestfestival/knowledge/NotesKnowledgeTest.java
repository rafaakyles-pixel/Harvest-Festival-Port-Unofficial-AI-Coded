package harvestfestival.knowledge;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import harvestfestival.knowledge.StatsBookModel.MainTab;
import harvestfestival.knowledge.StatsBookModel.PageSlice;
import harvestfestival.knowledge.StatsBookSnapshot.NoteEntry;
import harvestfestival.mining.MiningContent;
import harvestfestival.mining.OreBlock;
import harvestfestival.player.PlayerTracking;
import harvestfestival.player.TrackingData;
import harvestfestival.quests.QuestActions;
import harvestfestival.quests.QuestDefinition;
import harvestfestival.shops.ShopDefinition;
import harvestfestival.shops.ShopListing;
import harvestfestival.shops.ShopTransactions;
import harvestfestival.shipping.PlayerShipping;
import harvestfestival.shipping.ShippingValueService;
import harvestfestival.tools.AxeItem;
import harvestfestival.tools.HammerItem;
import harvestfestival.tools.SickleItem;
import harvestfestival.tools.ToolActions;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.io.ByteArrayInputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.attachment.AttachmentHolder;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NotesKnowledgeTest {
    private static final List<String> NOTE_FILES = List.of(
            "goddess", "farming", "sickle", "blueprints", "trees", "shops", "shipping", "mailbox", "supermarket",
            "care_cows", "care_sheep", "care_chickens", "care_happiness", "care_stress",
            "hammer", "axe", "mining", "elevator",
            "upgrading", "repairing", "secret_cursed",
            "festival_new_years", "festival_cooking", "festival_chicken", "festival_cow",
            "festival_harvest", "festival_sheep", "festival_starry_night", "festival_new_years_eve"
    );

    @Test
    void loadsAllSeventeenRealNotesAndRejectsInvalidOrDuplicateDefinitions() throws Exception {
        Map<Identifier, Resource> entries = new LinkedHashMap<>();
        for (String name : NOTE_FILES) {
            byte[] bytes = readBytes("data/harvestfestival/notes/" + name + ".json");
            entries.put(
                    Identifier.parse("harvestfestival:notes/" + name + ".json"),
                    new Resource((PackResources) null, () -> new ByteArrayInputStream(bytes)));
        }

        List<String> warnings = new ArrayList<>();
        NoteRegistry.Table table = NoteRegistry.read(entries, warnings::add);
        assertTrue(warnings.isEmpty(), () -> "Unexpected note warnings: " + warnings);
        assertEquals(29, table.ordered().size());
        assertEquals(29, table.byId().size());

        NoteDefinition goddess = table.byId().get(Identifier.parse("harvestfestival:goddess"));
        assertNotNull(goddess);
        assertEquals(NoteCategory.OTHER, goddess.category());
        assertEquals(NoteIcon.Kind.ITEM, goddess.icon().kind());
        assertEquals(Identifier.parse("harvestfestival:goddess_flower"), goddess.icon().itemId());
        assertFalse(goddess.secret());

        NoteDefinition blueprints = table.byId().get(Identifier.parse("harvestfestival:blueprints"));
        assertNotNull(blueprints);
        assertEquals(NoteCategory.TOWNSHIP, blueprints.category());
        assertEquals(NoteIcon.Kind.ITEM, blueprints.icon().kind());
        assertEquals(Identifier.parse("harvestfestival:blueprint"), blueprints.icon().itemId());
        assertFalse(blueprints.secret());

        NoteDefinition farming = table.byId().get(Identifier.parse("harvestfestival:farming"));
        assertNotNull(farming);
        assertEquals(NoteCategory.FARMING, farming.category());
        assertEquals(NoteIcon.Kind.ITEM, farming.icon().kind());
        assertEquals(Identifier.parse("minecraft:carrot"), farming.icon().itemId());
        assertFalse(farming.secret());

        NoteDefinition sickle = table.byId().get(Identifier.parse("harvestfestival:sickle"));
        assertNotNull(sickle);
        assertEquals(NoteCategory.FARMING, sickle.category());
        assertEquals(NoteIcon.Kind.ITEM, sickle.icon().kind());
        assertEquals(Identifier.parse("harvestfestival:sickle"), sickle.icon().itemId());

        NoteDefinition trees = table.byId().get(Identifier.parse("harvestfestival:trees"));
        assertNotNull(trees);
        assertEquals(NoteCategory.FARMING, trees.category());
        assertEquals(NoteIcon.Kind.GUI, trees.icon().kind());
        assertEquals(NoteIcon.DEFAULT_TEXTURE, trees.icon().texture());
        assertEquals(0, trees.icon().u());
        assertEquals(64, trees.icon().v());

        NoteDefinition shops = table.byId().get(Identifier.parse("harvestfestival:shops"));
        assertNotNull(shops);
        assertEquals(NoteCategory.TOWNSHIP, shops.category());
        assertEquals(NoteIcon.PAPER, shops.icon());

        NoteDefinition shipping = table.byId().get(Identifier.parse("harvestfestival:shipping"));
        assertNotNull(shipping);
        assertEquals(NoteCategory.TOWNSHIP, shipping.category());
        assertEquals(Identifier.parse("harvestfestival:shipping_box"), shipping.icon().itemId());

        NoteDefinition mailbox = table.byId().get(Identifier.parse("harvestfestival:mailbox"));
        assertNotNull(mailbox);
        assertEquals(NoteCategory.TOWNSHIP, mailbox.category());
        assertEquals(Identifier.parse("harvestfestival:mailbox"), mailbox.icon().itemId());
        assertFalse(mailbox.secret());

        NoteDefinition supermarket = table.byId().get(Identifier.parse("harvestfestival:supermarket"));
        assertNotNull(supermarket);
        assertEquals(NoteCategory.TOWNSHIP, supermarket.category());
        assertEquals(Identifier.parse("harvestfestival:cucumber_seeds"), supermarket.icon().itemId());

        NoteDefinition careCows = table.byId().get(Identifier.parse("harvestfestival:care_cows"));
        assertNotNull(careCows);
        assertEquals(NoteCategory.FARMING, careCows.category());
        assertEquals(Identifier.parse("harvestfestival:cow_spawner"), careCows.icon().itemId());
        assertFalse(careCows.secret());

        NoteDefinition careSheep = table.byId().get(Identifier.parse("harvestfestival:care_sheep"));
        assertNotNull(careSheep);
        assertEquals(NoteCategory.FARMING, careSheep.category());
        assertEquals(Identifier.parse("harvestfestival:sheep_spawner"), careSheep.icon().itemId());

        NoteDefinition careChickens = table.byId().get(Identifier.parse("harvestfestival:care_chickens"));
        assertNotNull(careChickens);
        assertEquals(NoteCategory.FARMING, careChickens.category());
        assertEquals(Identifier.parse("harvestfestival:chicken_spawner"), careChickens.icon().itemId());

        for (String paperNoteId : List.of("care_happiness", "care_stress")) {
            NoteDefinition note = table.byId().get(Identifier.parse("harvestfestival:" + paperNoteId));
            assertNotNull(note);
            assertEquals(NoteCategory.FARMING, note.category());
            assertEquals(NoteIcon.PAPER, note.icon());
            assertFalse(note.secret());
        }

        NoteDefinition hammerNote = table.byId().get(Identifier.parse("harvestfestival:hammer"));
        assertNotNull(hammerNote);
        assertEquals(NoteCategory.ACTIVITIES, hammerNote.category());
        assertEquals(NoteIcon.Kind.ITEM, hammerNote.icon().kind());
        assertEquals(Identifier.parse("harvestfestival:hammer"), hammerNote.icon().itemId());
        assertFalse(hammerNote.secret());

        NoteDefinition axeNote = table.byId().get(Identifier.parse("harvestfestival:axe"));
        assertNotNull(axeNote);
        assertEquals(NoteCategory.ACTIVITIES, axeNote.category());
        assertEquals(NoteIcon.Kind.ITEM, axeNote.icon().kind());
        assertEquals(Identifier.parse("harvestfestival:axe"), axeNote.icon().itemId());
        assertFalse(axeNote.secret());

        NoteDefinition miningNote = table.byId().get(Identifier.parse("harvestfestival:mining"));
        assertNotNull(miningNote);
        assertEquals(NoteCategory.ACTIVITIES, miningNote.category());
        assertEquals(NoteIcon.Kind.ITEM, miningNote.icon().kind());
        assertEquals(Identifier.parse("harvestfestival:ore_copper"), miningNote.icon().itemId());
        assertFalse(miningNote.secret());

        NoteDefinition elevatorNote = table.byId().get(Identifier.parse("harvestfestival:elevator"));
        assertNotNull(elevatorNote);
        assertEquals(NoteCategory.ACTIVITIES, elevatorNote.category());
        assertEquals(NoteIcon.Kind.ITEM, elevatorNote.icon().kind());
        assertEquals(Identifier.parse("harvestfestival:mine_elevator"), elevatorNote.icon().itemId());
        assertFalse(elevatorNote.secret());

        NoteDefinition upgradingNote = table.byId().get(NoteVisualModel.UPGRADING_NOTE_ID);
        assertNotNull(upgradingNote);
        assertEquals(NoteCategory.TOWNSHIP, upgradingNote.category());
        assertEquals(NoteIcon.Kind.GUI, upgradingNote.icon().kind());
        assertEquals(0, upgradingNote.icon().u());
        assertEquals(48, upgradingNote.icon().v());
        assertFalse(upgradingNote.secret());

        NoteDefinition repairingNote = table.byId().get(NoteVisualModel.REPAIRING_NOTE_ID);
        assertNotNull(repairingNote);
        assertEquals(NoteCategory.TOWNSHIP, repairingNote.category());
        assertEquals(NoteIcon.Kind.ITEM, repairingNote.icon().kind());
        assertEquals(Identifier.withDefaultNamespace("anvil"), repairingNote.icon().itemId());
        assertFalse(repairingNote.secret());

        NoteDefinition secretCursedNote = table.byId().get(NoteVisualModel.SECRET_CURSED_NOTE_ID);
        assertNotNull(secretCursedNote);
        assertEquals(NoteCategory.ACTIVITIES, secretCursedNote.category());
        assertEquals(NoteIcon.Kind.ITEM, secretCursedNote.icon().kind());
        assertEquals(Identifier.parse("harvestfestival:sickle_cursed"), secretCursedNote.icon().itemId());
        assertTrue(secretCursedNote.secret());

        // Verify NoteVisualModel diagrams: 5 families (no fishing_rod), 5 upgrade rows, 6 repair rows, 5 cursed tools
        assertEquals(5, NoteVisualModel.cycledFamilies().size());
        for (var family : NoteVisualModel.cycledFamilies()) {
            assertEquals(5, NoteVisualModel.upgradeRows(family).size());
            assertEquals(6, NoteVisualModel.repairRows(family).size());
        }
        assertEquals(5, NoteVisualModel.cursedToolRow().size());

        // Invalid / duplicate isolation
        Map<Identifier, Resource> mixed = new LinkedHashMap<>();
        mixed.put(Identifier.parse("harvestfestival:notes/01_valid.json"), jsonResource("""
                { "id": "harvestfestival:alpha", "category": "other", "secret": true }
                """));
        mixed.put(Identifier.parse("harvestfestival:notes/02_broken.json"), jsonResource("{"));
        mixed.put(Identifier.parse("harvestfestival:notes/03_bad_cat.json"), jsonResource("""
                { "id": "harvestfestival:bad_cat", "category": "unknown" }
                """));
        mixed.put(Identifier.parse("harvestfestival:notes/04_dup.json"), jsonResource("""
                { "id": "harvestfestival:alpha", "category": "farming" }
                """));
        mixed.put(Identifier.parse("harvestfestival:notes/05_bad_uv.json"), jsonResource("""
                { "id": "harvestfestival:bad_uv", "category": "activities", "icon": { "type": "gui", "u": 999, "v": 0 } }
                """));

        List<String> mixedWarnings = new ArrayList<>();
        NoteRegistry.Table mixedTable = NoteRegistry.read(mixed, mixedWarnings::add);
        assertEquals(1, mixedTable.ordered().size());
        assertEquals(4, mixedWarnings.size());
        NoteDefinition alpha = mixedTable.byId().get(Identifier.parse("harvestfestival:alpha"));
        assertNotNull(alpha);
        assertTrue(alpha.secret());
        assertEquals(NoteCategory.OTHER, alpha.category());
        assertEquals("harvestfestival.note.alpha.title", alpha.titleKey());
        assertEquals("harvestfestival.note.alpha.description", alpha.textKey());
    }

    @Test
    void allSixLearningTriggersGrantExpectedNotesIdempotently() throws Exception {
        var holder = new AttachmentHolder() {};

        // 1. Opening any shop teaches harvestfestival:shops
        assertTrue(ShopTransactions.recordShopOpened(holder));
        assertFalse(ShopTransactions.recordShopOpened(holder));
        assertTrue(holder.getData(PlayerTracking.TRACKING).hasLearnedNote(Identifier.parse("harvestfestival:shops")));

        // 2 & 3. Starting tutorial_crops teaches farming; completing it teaches sickle
        QuestDefinition tutorialCrops = QuestDefinition.CODEC.parse(
                JsonOps.INSTANCE, readJson("data/harvestfestival/quests/tutorial_crops.json")).getOrThrow();
        assertTrue(QuestActions.grantStartNoteRewards(holder, tutorialCrops));
        assertFalse(QuestActions.grantStartNoteRewards(holder, tutorialCrops));
        assertTrue(QuestActions.grantNoteRewards(holder, tutorialCrops));
        assertFalse(QuestActions.grantNoteRewards(holder, tutorialCrops));
        assertTrue(holder.getData(PlayerTracking.TRACKING).hasLearnedNote(Identifier.parse("harvestfestival:farming")));
        assertTrue(holder.getData(PlayerTracking.TRACKING).hasLearnedNote(Identifier.parse("harvestfestival:sickle")));

        // 7 & 8. tutorial_intro teaches goddess; tutorial_carpenter teaches blueprints
        QuestDefinition tutorialIntro = QuestDefinition.CODEC.parse(
                JsonOps.INSTANCE, readJson("data/harvestfestival/quests/tutorial_intro.json")).getOrThrow();
        assertTrue(QuestActions.grantNoteRewards(holder, tutorialIntro));
        assertFalse(QuestActions.grantNoteRewards(holder, tutorialIntro));
        assertTrue(holder.getData(PlayerTracking.TRACKING).hasLearnedNote(Identifier.parse("harvestfestival:goddess")));

        QuestDefinition tutorialCarpenter = QuestDefinition.CODEC.parse(
                JsonOps.INSTANCE, readJson("data/harvestfestival/quests/tutorial_carpenter.json")).getOrThrow();
        assertTrue(QuestActions.grantNoteRewards(holder, tutorialCarpenter));
        assertFalse(QuestActions.grantNoteRewards(holder, tutorialCarpenter));
        assertTrue(holder.getData(PlayerTracking.TRACKING).hasLearnedNote(Identifier.parse("harvestfestival:blueprints")));

        // 4. Completing meet_jenni teaches supermarket
        QuestDefinition meetJenni = QuestDefinition.CODEC.parse(
                JsonOps.INSTANCE, readJson("data/harvestfestival/quests/meet_jenni.json")).getOrThrow();
        assertTrue(QuestActions.grantNoteRewards(holder, meetJenni));
        assertFalse(QuestActions.grantNoteRewards(holder, meetJenni));
        assertTrue(holder.getData(PlayerTracking.TRACKING).hasLearnedNote(Identifier.parse("harvestfestival:supermarket")));

        // 5. Buying any tree seeds teaches trees (and buying regular turnip seeds teaches nothing)
        ShopDefinition general = ShopDefinition.CODEC.parse(
                JsonOps.INSTANCE, readJson("data/harvestfestival/shops/general.json")).getOrThrow();
        assertFalse(ShopTransactions.recordPurchasedNotes(holder, general.findListing("turnip_seeds").orElseThrow()));
        for (String treeId : List.of("banana_seeds", "orange_seeds", "peach_seeds", "apple_seeds", "grape_seeds")) {
            var treeHolder = new AttachmentHolder() {};
            ShopListing listing = general.findListing(treeId).orElseThrow();
            assertTrue(ShopTransactions.recordPurchasedNotes(treeHolder, listing),
                    "Expected tree note trigger on " + treeId);
            assertTrue(treeHolder.getData(PlayerTracking.TRACKING)
                    .hasLearnedNote(Identifier.parse("harvestfestival:trees")));
        }

        // 6. Buying shipping_box or mailbox from carpenter teaches shipping / mailbox
        ShopDefinition carpenter = ShopDefinition.CODEC.parse(
                JsonOps.INSTANCE, readJson("data/harvestfestival/shops/carpenter.json")).getOrThrow();
        assertTrue(ShopTransactions.recordPurchasedNotes(holder, carpenter.findListing("shipping_box").orElseThrow()));
        assertFalse(ShopTransactions.recordPurchasedNotes(holder, carpenter.findListing("shipping_box").orElseThrow()));
        assertTrue(holder.getData(PlayerTracking.TRACKING).hasLearnedNote(Identifier.parse("harvestfestival:shipping")));
        assertTrue(ShopTransactions.recordPurchasedNotes(holder, carpenter.findListing("mailbox").orElseThrow()));
        assertFalse(ShopTransactions.recordPurchasedNotes(holder, carpenter.findListing("mailbox").orElseThrow()));
        assertTrue(holder.getData(PlayerTracking.TRACKING).hasLearnedNote(Identifier.parse("harvestfestival:mailbox")));

        // 7. Buying cow, sheep, or chicken teaches species + happiness + stress notes
        ShopDefinition barn = ShopDefinition.CODEC.parse(
                JsonOps.INSTANCE, readJson("data/harvestfestival/shops/barn.json")).getOrThrow();
        var cowHolder = new AttachmentHolder() {};
        assertTrue(ShopTransactions.recordPurchasedNotes(cowHolder, barn.findListing("cow").orElseThrow()));
        assertTrue(cowHolder.getData(PlayerTracking.TRACKING).hasLearnedNote(Identifier.parse("harvestfestival:care_cows")));
        assertTrue(cowHolder.getData(PlayerTracking.TRACKING).hasLearnedNote(Identifier.parse("harvestfestival:care_happiness")));
        assertTrue(cowHolder.getData(PlayerTracking.TRACKING).hasLearnedNote(Identifier.parse("harvestfestival:care_stress")));

        var sheepHolder = new AttachmentHolder() {};
        assertTrue(ShopTransactions.recordPurchasedNotes(sheepHolder, barn.findListing("sheep").orElseThrow()));
        assertTrue(sheepHolder.getData(PlayerTracking.TRACKING).hasLearnedNote(Identifier.parse("harvestfestival:care_sheep")));
        assertTrue(sheepHolder.getData(PlayerTracking.TRACKING).hasLearnedNote(Identifier.parse("harvestfestival:care_happiness")));
        assertTrue(sheepHolder.getData(PlayerTracking.TRACKING).hasLearnedNote(Identifier.parse("harvestfestival:care_stress")));

        ShopDefinition poultry = ShopDefinition.CODEC.parse(
                JsonOps.INSTANCE, readJson("data/harvestfestival/shops/poultry.json")).getOrThrow();
        var chickenHolder = new AttachmentHolder() {};
        assertTrue(ShopTransactions.recordPurchasedNotes(chickenHolder, poultry.findListing("chicken").orElseThrow()));
        assertTrue(chickenHolder.getData(PlayerTracking.TRACKING).hasLearnedNote(Identifier.parse("harvestfestival:care_chickens")));
        assertTrue(chickenHolder.getData(PlayerTracking.TRACKING).hasLearnedNote(Identifier.parse("harvestfestival:care_happiness")));
        assertTrue(chickenHolder.getData(PlayerTracking.TRACKING).hasLearnedNote(Identifier.parse("harvestfestival:care_stress")));

        // 8. Mining declarative note triggers (meet_brandon, general axe/hammer, miner mine_elevator)
        QuestDefinition meetBrandon = QuestDefinition.CODEC.parse(
                JsonOps.INSTANCE, readJson("data/harvestfestival/quests/meet_brandon.json")).getOrThrow();
        var brandonHolder = new AttachmentHolder() {};
        assertTrue(QuestActions.grantStartNoteRewards(brandonHolder, meetBrandon));
        assertTrue(brandonHolder.getData(PlayerTracking.TRACKING).hasLearnedNote(Identifier.parse("harvestfestival:hammer")));
        assertTrue(QuestActions.grantNoteRewards(brandonHolder, meetBrandon));
        assertTrue(brandonHolder.getData(PlayerTracking.TRACKING).hasLearnedNote(Identifier.parse("harvestfestival:mining")));

        var axeHolder = new AttachmentHolder() {};
        assertTrue(ShopTransactions.recordPurchasedNotes(axeHolder, general.findListing("axe").orElseThrow()));
        assertTrue(axeHolder.getData(PlayerTracking.TRACKING).hasLearnedNote(Identifier.parse("harvestfestival:axe")));
        var hammerHolder = new AttachmentHolder() {};
        assertTrue(ShopTransactions.recordPurchasedNotes(hammerHolder, general.findListing("hammer").orElseThrow()));
        assertTrue(hammerHolder.getData(PlayerTracking.TRACKING).hasLearnedNote(Identifier.parse("harvestfestival:hammer")));

        ShopDefinition miner = ShopDefinition.CODEC.parse(
                JsonOps.INSTANCE, readJson("data/harvestfestival/shops/miner.json")).getOrThrow();
        var elevHolder = new AttachmentHolder() {};
        assertTrue(ShopTransactions.recordPurchasedNotes(elevHolder, miner.findListing("mine_elevator").orElseThrow()));
        assertTrue(elevHolder.getData(PlayerTracking.TRACKING).hasLearnedNote(Identifier.parse("harvestfestival:elevator")));

        // 9. Daniel quests teach upgrading/repairing and secret_cursed
        QuestDefinition meetDaniel = QuestDefinition.CODEC.parse(
                JsonOps.INSTANCE, readJson("data/harvestfestival/quests/meet_daniel.json")).getOrThrow();
        var danielHolder = new AttachmentHolder() {};
        assertTrue(QuestActions.grantNoteRewards(danielHolder, meetDaniel));
        assertTrue(danielHolder.getData(PlayerTracking.TRACKING).hasLearnedNote(NoteVisualModel.UPGRADING_NOTE_ID));
        assertTrue(danielHolder.getData(PlayerTracking.TRACKING).hasLearnedNote(NoteVisualModel.REPAIRING_NOTE_ID));

        QuestDefinition danielCursed = QuestDefinition.CODEC.parse(
                JsonOps.INSTANCE, readJson("data/harvestfestival/quests/daniel_cursed_notes.json")).getOrThrow();
        assertTrue(QuestActions.grantNoteRewards(danielHolder, danielCursed));
        assertTrue(danielHolder.getData(PlayerTracking.TRACKING).hasLearnedNote(NoteVisualModel.SECRET_CURSED_NOTE_ID));

        // Verify chat notification formatting for normal vs secret note
        Component normalMsg = NoteDefinition.buildLearnedMessage(
                Identifier.parse("harvestfestival:farming"),
                Optional.of(new NoteDefinition(
                        Identifier.parse("harvestfestival:farming"),
                        NoteCategory.FARMING,
                        "harvestfestival.note.farming.title",
                        "harvestfestival.note.farming.description",
                        NoteIcon.PAPER,
                        false,
                        0)));
        assertTrue(normalMsg.toString().contains("harvestfestival.note.learnt"));
        assertTrue(normalMsg.getSiblings().stream()
                .anyMatch(c -> TextColor.fromLegacyFormat(ChatFormatting.YELLOW).equals(c.getStyle().getColor())));

        Component secretMsg = NoteDefinition.buildLearnedMessage(
                Identifier.parse("harvestfestival:secret_example"),
                Optional.of(new NoteDefinition(
                        Identifier.parse("harvestfestival:secret_example"),
                        NoteCategory.ACTIVITIES,
                        "harvestfestival.note.secret_example.title",
                        "harvestfestival.note.secret_example.description",
                        NoteIcon.PAPER,
                        true,
                        0)));
        assertTrue(secretMsg.toString().contains("harvestfestival.note.discovered"));
        assertTrue(secretMsg.getSiblings().stream()
                .anyMatch(c -> TextColor.fromLegacyFormat(ChatFormatting.AQUA).equals(c.getStyle().getColor())));
    }

    @Test
    void notesModelFiltersCategoriesHidesSecretsMasksLockedTracksUnreadAndPaginates() {
        assertTrue(List.of(MainTab.values()).contains(MainTab.NOTES));
        assertEquals(
                List.of(NoteCategory.FARMING, NoteCategory.ACTIVITIES, NoteCategory.TOWNSHIP, NoteCategory.OTHER),
                StatsBookModel.noteCategories());

        Identifier farmingId = Identifier.parse("harvestfestival:farming");
        Identifier sickleId = Identifier.parse("harvestfestival:sickle");
        Identifier shopsId = Identifier.parse("harvestfestival:shops");
        Identifier secretLockedId = Identifier.parse("harvestfestival:secret_locked");
        Identifier secretKnownId = Identifier.parse("harvestfestival:secret_known");

        List<NoteDefinition> defs = List.of(
                new NoteDefinition(farmingId, NoteCategory.FARMING, "t.farming", "d.farming",
                        NoteIcon.item(Identifier.parse("minecraft:carrot")), false, 1),
                new NoteDefinition(sickleId, NoteCategory.FARMING, "t.sickle", "d.sickle",
                        NoteIcon.PAPER, false, 2),
                new NoteDefinition(shopsId, NoteCategory.TOWNSHIP, "t.shops", "d.shops",
                        NoteIcon.PAPER, false, 3),
                new NoteDefinition(secretLockedId, NoteCategory.FARMING, "t.secret1", "d.secret1",
                        NoteIcon.PAPER, true, 4),
                new NoteDefinition(secretKnownId, NoteCategory.ACTIVITIES, "t.secret2", "d.secret2",
                        NoteIcon.PAPER, true, 5)
        );

        TrackingData tracking = TrackingData.EMPTY
                .learnNote(farmingId)
                .learnNote(secretKnownId)
                .markNoteRead(secretKnownId);

        List<NoteEntry> built = StatsBookSnapshot.buildNotes(defs, tracking);
        // Secret unlearned note is omitted; normal unlearned notes remain visible as ???
        assertEquals(4, built.size());
        assertTrue(built.stream().noneMatch(e -> e.id().equals(secretLockedId)));

        List<NoteEntry> farmingCat = StatsBookModel.filterNotesByCategory(built, NoteCategory.FARMING);
        assertEquals(2, farmingCat.size());
        NoteEntry farmingEntry = farmingCat.get(0);
        NoteEntry sickleEntry = farmingCat.get(1);
        assertTrue(farmingEntry.learned());
        assertTrue(farmingEntry.isUnread());
        assertEquals("Crop Farming", StatsBookModel.noteDisplayTitle(farmingEntry, k -> "Crop Farming"));

        assertFalse(sickleEntry.learned());
        assertFalse(sickleEntry.isUnread());
        assertEquals(StatsBookModel.LOCKED_NOTE_TITLE, StatsBookModel.noteDisplayTitle(sickleEntry, k -> "ShouldHide"));

        assertEquals(1, StatsBookModel.unreadNoteCount(built));
        assertEquals(1, StatsBookModel.unreadNoteCount(built, NoteCategory.FARMING));
        assertEquals(0, StatsBookModel.unreadNoteCount(built, NoteCategory.TOWNSHIP));
        assertEquals(0, StatsBookModel.unreadNoteCount(built, NoteCategory.ACTIVITIES));

        // Pagination of note grid (56 per page) and note body text (14 lines per page)
        List<NoteEntry> manyNotes = new ArrayList<>();
        for (int i = 0; i < 65; i++) {
            manyNotes.add(new NoteEntry(
                    Identifier.parse("harvestfestival:n_" + i),
                    NoteCategory.OTHER,
                    "t." + i,
                    "d." + i,
                    NoteIcon.PAPER,
                    false,
                    true,
                    false));
        }
        PageSlice<NoteEntry> grid0 = StatsBookModel.paginate(manyNotes, 0, StatsBookModel.NOTES_GRID_PAGE_SIZE);
        assertEquals(56, grid0.items().size());
        assertEquals(2, grid0.totalPages());
        assertTrue(grid0.hasNext());
        PageSlice<NoteEntry> grid1 = StatsBookModel.paginate(manyNotes, 1, StatsBookModel.NOTES_GRID_PAGE_SIZE);
        assertEquals(9, grid1.items().size());
        assertFalse(grid1.hasNext());

        List<String> lines = new ArrayList<>();
        for (int i = 0; i < 35; i++) {
            lines.add("line " + i);
        }
        PageSlice<String> text0 = StatsBookModel.paginateNoteLines(lines, 0);
        assertEquals(14, text0.items().size());
        assertEquals(3, text0.totalPages());
        assertTrue(text0.hasNext());
        PageSlice<String> text2 = StatsBookModel.paginateNoteLines(lines, 99);
        assertEquals(7, text2.items().size());
        assertEquals(2, text2.page());
        assertTrue(text2.hasPrevious());
        assertFalse(text2.hasNext());
    }

    @Test
    void markNoteReadValidatesLearnedOwnershipAndPayloadsRoundTrip() {
        Identifier learnedId = Identifier.parse("harvestfestival:farming");
        Identifier unlearnedId = Identifier.parse("harvestfestival:shops");

        var holder = new AttachmentHolder() {};
        PlayerTracking.learnNoteOn(holder, learnedId);

        // Server validation rejects unlearned notes and accepts learned notes
        assertFalse(NoteReadSelection.tryMarkReadOn(holder, unlearnedId));
        assertFalse(holder.getData(PlayerTracking.TRACKING).hasReadNote(unlearnedId));

        assertTrue(NoteReadSelection.tryMarkReadOn(holder, learnedId));
        assertTrue(holder.getData(PlayerTracking.TRACKING).hasReadNote(learnedId));
        // Second call is an idempotent no-op
        assertFalse(NoteReadSelection.tryMarkReadOn(holder, learnedId));

        // MarkNoteReadPayload STREAM_CODEC round-trip
        ByteBuf buf = Unpooled.buffer();
        try {
            MarkNoteReadPayload original = new MarkNoteReadPayload(learnedId);
            MarkNoteReadPayload.STREAM_CODEC.encode(buf, original);
            assertEquals(original, MarkNoteReadPayload.STREAM_CODEC.decode(buf));
            assertEquals(0, buf.readableBytes());
        } finally {
            buf.release();
        }

        // OpenStatsBookPayload STREAM_CODEC round-trip with NoteEntry variants + optimistic mark read
        StatsBookSnapshot snapshot = new StatsBookSnapshot(
                List.of(),
                List.of(),
                List.of(),
                List.of(
                        new NoteEntry(learnedId, NoteCategory.FARMING, "t.farming", "d.farming",
                                NoteIcon.item(Identifier.parse("minecraft:carrot")), false, true, false),
                        new NoteEntry(Identifier.parse("harvestfestival:trees"), NoteCategory.FARMING, "t.trees", "d.trees",
                                NoteIcon.gui(NoteIcon.DEFAULT_TEXTURE, 0, 64), false, true, true),
                        new NoteEntry(unlearnedId, NoteCategory.TOWNSHIP, "t.shops", "d.shops",
                                NoteIcon.PAPER, false, false, false)
                ));
        StatsBookSnapshot marked = snapshot.withNoteMarkedRead(learnedId);
        assertTrue(marked.notes().getFirst().read());
        assertSame(marked, marked.withNoteMarkedRead(unlearnedId));

        ByteBuf snapBuf = Unpooled.buffer();
        try {
            OpenStatsBookPayload original = new OpenStatsBookPayload(marked);
            OpenStatsBookPayload.STREAM_CODEC.encode(snapBuf, original);
            OpenStatsBookPayload decoded = OpenStatsBookPayload.STREAM_CODEC.decode(snapBuf);
            assertEquals(original, decoded);
            assertEquals(0, snapBuf.readableBytes());
        } finally {
            snapBuf.release();
        }
    }

    @Test
    void noteTranslationsAndQuestMeetJadeTranslationsExistInBothLanguages() throws Exception {
        List<String> keys = new ArrayList<>(List.of(
                "harvestfestival.stats.tab.notes",
                "harvestfestival.stats.notes.category.farming",
                "harvestfestival.stats.notes.category.activities",
                "harvestfestival.stats.notes.category.township",
                "harvestfestival.stats.notes.category.other",
                "harvestfestival.stats.notes.locked",
                "harvestfestival.stats.notes.unread",
                "harvestfestival.stats.notes.unread_count",
                "harvestfestival.stats.notes.empty",
                "harvestfestival.stats.notes.select_prompt",
                "harvestfestival.note.learnt",
                "harvestfestival.note.discovered",
                "harvestfestival.quest.meet_jade.title",
                "harvestfestival.quest.meet_jade.complete"
        ));
        for (String note : NOTE_FILES) {
            keys.add("harvestfestival.note." + note + ".title");
            keys.add("harvestfestival.note." + note + ".description");
        }

        for (String langPath : List.of("assets/harvestfestival/lang/en_us.json", "assets/harvestfestival/lang/pt_br.json")) {
            JsonObject lang = readJson(langPath);
            for (String key : keys) {
                assertTrue(lang.has(key), "Missing translation key " + key + " in " + langPath);
                assertFalse(lang.get(key).getAsString().isBlank(), "Blank translation key " + key + " in " + langPath);
            }
        }
    }

    @Test
    void practicalToolAndShippingActionsLearnCorrespondingNotes() {
        var holder = new AttachmentHolder() {};
        assertTrue(ToolActions.recordFarmingNote(holder));
        assertFalse(ToolActions.recordFarmingNote(holder));
        assertTrue(holder.getData(PlayerTracking.TRACKING).hasLearnedNote(ToolActions.FARMING_NOTE_ID));

        assertTrue(SickleItem.recordSickleNote(holder));
        assertFalse(SickleItem.recordSickleNote(holder));
        assertTrue(holder.getData(PlayerTracking.TRACKING).hasLearnedNote(SickleItem.SICKLE_NOTE_ID));

        assertTrue(HammerItem.recordHammerNote(holder));
        assertFalse(HammerItem.recordHammerNote(holder));
        assertTrue(holder.getData(PlayerTracking.TRACKING).hasLearnedNote(HammerItem.HAMMER_NOTE_ID));

        assertTrue(AxeItem.recordAxeNote(holder));
        assertFalse(AxeItem.recordAxeNote(holder));
        assertTrue(holder.getData(PlayerTracking.TRACKING).hasLearnedNote(AxeItem.AXE_NOTE_ID));

        MiningContent.setMiningNoteListener(player ->
                PlayerTracking.learnNoteOn(holder, MiningContent.MINING_NOTE_ID));
        try {
            MiningContent.notifyMiningNote(null);
            // OreBlock.deliverDrops triggers mining note listener when player != null; verify direct listener hook too
            List<ItemStack> delivered = OreBlock.deliverDrops(null, List.of());
            assertTrue(delivered.isEmpty());
            MiningContent.setMiningNoteListener(player -> {});
            assertTrue(PlayerTracking.learnNoteOn(holder, MiningContent.MINING_NOTE_ID));
            assertTrue(holder.getData(PlayerTracking.TRACKING).hasLearnedNote(MiningContent.MINING_NOTE_ID));
        } finally {
            MiningContent.resetMiningNoteListener();
        }

        MiningContent.setElevatorNoteListener(player ->
                PlayerTracking.learnNoteOn(holder, MiningContent.ELEVATOR_NOTE_ID));
        try {
            MiningContent.notifyElevatorNote(null);
            assertFalse(holder.getData(PlayerTracking.TRACKING).hasLearnedNote(MiningContent.ELEVATOR_NOTE_ID));
            assertTrue(PlayerTracking.learnNoteOn(holder, MiningContent.ELEVATOR_NOTE_ID));
            assertTrue(holder.getData(PlayerTracking.TRACKING).hasLearnedNote(MiningContent.ELEVATOR_NOTE_ID));
        } finally {
            MiningContent.resetElevatorNoteListener();
        }

        Items.STICK.builtInRegistryHolder().bindComponents(
                DataComponentMap.builder().set(DataComponents.MAX_STACK_SIZE, 64).build());
        Identifier shippingNoteId = Identifier.parse("harvestfestival:shipping");
        PlayerShipping.DepositListener listener = (target, stack, count) ->
                PlayerTracking.learnNoteOn(target, shippingNoteId);
        PlayerShipping.addDepositListener(listener);
        try {
            ItemStack stick = new ItemStack(Items.STICK, 2);
            ShippingValueService fixedPrice = stack -> stack.is(Items.STICK) ? 25L : 0L;
            assertTrue(PlayerShipping.depositInto(holder, stick, fixedPrice));
            assertEquals(1, stick.getCount());
            assertTrue(holder.getData(PlayerTracking.TRACKING).hasLearnedNote(shippingNoteId));
        } finally {
            PlayerShipping.removeDepositListener(listener);
        }
    }

    private static byte[] readBytes(String path) throws Exception {
        try (var stream = NotesKnowledgeTest.class.getClassLoader().getResourceAsStream(path)) {
            assertNotNull(stream, "Missing resource: " + path);
            return stream.readAllBytes();
        }
    }

    private static JsonObject readJson(String path) throws Exception {
        try (var stream = NotesKnowledgeTest.class.getClassLoader().getResourceAsStream(path)) {
            assertNotNull(stream, "Missing resource: " + path);
            return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    private static Resource jsonResource(String json) {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        return new Resource((PackResources) null, () -> new ByteArrayInputStream(bytes));
    }
}
