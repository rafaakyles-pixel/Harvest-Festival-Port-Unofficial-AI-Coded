package harvestfestival.knowledge;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.tree.CommandNode;
import harvestfestival.calendar.CalendarDate;
import harvestfestival.calendar.Season;
import harvestfestival.crops.CropTestSupport;
import harvestfestival.knowledge.LetterService.ActionResult;
import harvestfestival.knowledge.LetterService.PendingLetter;
import harvestfestival.town.Town;
import harvestfestival.town.TownSavedData;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagLoader;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.attachment.AttachmentHolder;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class MailboxAndLettersTest {
    private static final List<String> FESTIVAL_LETTERS = List.of(
            "new_years", "cooking", "chicken", "cow", "harvest", "sheep", "starry_night", "new_years_eve");
    private static final Map<String, Season> EXPECTED_SEASONS = Map.of(
            "new_years", Season.SPRING,
            "cooking", Season.SPRING,
            "chicken", Season.SUMMER,
            "cow", Season.SUMMER,
            "harvest", Season.AUTUMN,
            "sheep", Season.AUTUMN,
            "starry_night", Season.WINTER,
            "new_years_eve", Season.WINTER);
    private static final List<String> LEGACY_NAMES = List.of(
            "Déborah", "Jéssica", "Jonas", "Mônica", "Rafael", "Gustavo", "Helena", "Clara");

    @TempDir Path tempDir;

    @Test
    void mailboxPlacementRequiresSneakHorizontalFaceAndFenceTagAndMatchesShapes() {
        var oldTags = BuiltInRegistries.BLOCK.listTags()
                .collect(java.util.stream.Collectors.toMap(HolderSet.Named::key, t -> t.stream().toList()));
        try {
            BuiltInRegistries.BLOCK.prepareTagReload(new TagLoader.LoadResult<>(
                    Registries.BLOCK,
                    Map.of(BlockTags.FENCES, List.of(Blocks.OAK_FENCE.builtInRegistryHolder())))).apply();

            BlockState fence = Blocks.OAK_FENCE.defaultBlockState();
            BlockState stone = Blocks.STONE.defaultBlockState();

            for (Direction horizontal : Direction.Plane.HORIZONTAL) {
                assertTrue(MailboxBlock.canPlaceOnFence(fence, horizontal, true));
                assertFalse(MailboxBlock.canPlaceOnFence(fence, horizontal, false));
                assertFalse(MailboxBlock.canPlaceOnFence(stone, horizontal, true));
            }
            assertFalse(MailboxBlock.canPlaceOnFence(fence, Direction.UP, true));
            assertFalse(MailboxBlock.canPlaceOnFence(fence, Direction.DOWN, true));
            assertFalse(MailboxBlock.canPlaceOnFence(null, Direction.NORTH, true));
            assertFalse(MailboxBlock.canPlaceOnFence(fence, null, true));

            assertEquals(MailboxBlock.NORTH_SHAPE, MailboxBlock.shapeFor(Direction.NORTH));
            assertEquals(MailboxBlock.SOUTH_SHAPE, MailboxBlock.shapeFor(Direction.SOUTH));
            assertEquals(MailboxBlock.EAST_SHAPE, MailboxBlock.shapeFor(Direction.EAST));
            assertEquals(MailboxBlock.WEST_SHAPE, MailboxBlock.shapeFor(Direction.WEST));

            assertEquals(0.2D, MailboxBlock.NORTH_SHAPE.bounds().minX, 1e-6);
            assertEquals(0.6D, MailboxBlock.NORTH_SHAPE.bounds().minZ, 1e-6);
            assertEquals(1.4D, MailboxBlock.NORTH_SHAPE.bounds().maxZ, 1e-6);
            assertEquals(-0.4D, MailboxBlock.SOUTH_SHAPE.bounds().minZ, 1e-6);
            assertEquals(0.4D, MailboxBlock.SOUTH_SHAPE.bounds().maxZ, 1e-6);
            assertEquals(-0.4D, MailboxBlock.EAST_SHAPE.bounds().minX, 1e-6);
            assertEquals(0.4D, MailboxBlock.EAST_SHAPE.bounds().maxX, 1e-6);
            assertEquals(0.6D, MailboxBlock.WEST_SHAPE.bounds().minX, 1e-6);
            assertEquals(1.4D, MailboxBlock.WEST_SHAPE.bounds().maxX, 1e-6);
        } finally {
            BuiltInRegistries.BLOCK.prepareTagReload(new TagLoader.LoadResult<>(Registries.BLOCK, oldTags)).apply();
        }
    }

    @Test
    void loadsAllEightFestivalLettersWithTranslationsAndRejectsInvalidOrDuplicateDefinitions() throws Exception {
        Map<Identifier, Resource> resources = new LinkedHashMap<>();
        for (String name : FESTIVAL_LETTERS) {
            byte[] bytes = readBytes("data/harvestfestival/letters/" + name + ".json");
            resources.put(
                    Identifier.parse("harvestfestival:letters/" + name + ".json"),
                    new Resource((PackResources) null, () -> new ByteArrayInputStream(bytes)));
        }

        List<String> warnings = new ArrayList<>();
        LetterRegistry.Table table = LetterRegistry.read(resources, warnings::add);
        assertTrue(warnings.isEmpty(), () -> "Unexpected letter warnings: " + warnings);
        assertEquals(8, table.ordered().size());

        JsonObject enUs = readJson("assets/harvestfestival/lang/en_us.json");
        JsonObject ptBr = readJson("assets/harvestfestival/lang/pt_br.json");

        for (String name : FESTIVAL_LETTERS) {
            Identifier id = Identifier.parse("harvestfestival:" + name);
            LetterDefinition def = table.byId().get(id);
            assertNotNull(def, "Missing letter: " + id);
            assertEquals(LetterPriority.NORMAL, def.priority());
            assertTrue(def.townLetter());
            assertTrue(def.rejectable());
            assertTrue(def.festival().isPresent());
            assertEquals(id, def.festival().get().id());
            assertEquals(EXPECTED_SEASONS.get(name), def.festival().get().season());
            assertEquals("harvestfestival.letter." + name, def.textKey());

            assertTrue(enUs.has(def.textKey()), "Missing en_us key: " + def.textKey());
            assertTrue(ptBr.has(def.textKey()), "Missing pt_br key: " + def.textKey());
            String ptText = ptBr.get(def.textKey()).getAsString();
            assertFalse(ptText.isBlank());
            for (String legacy : LEGACY_NAMES) {
                assertFalse(ptText.contains(legacy), "Found legacy NPC name " + legacy + " in " + def.textKey());
            }
        }

        // Invalid / duplicate isolation
        Map<Identifier, Resource> mixed = new LinkedHashMap<>();
        mixed.put(Identifier.parse("harvestfestival:letters/01_valid.json"), jsonResource("""
                { "id": "harvestfestival:custom_hi", "priority": "high", "expiry_days": 5 }
                """));
        mixed.put(Identifier.parse("harvestfestival:letters/02_broken.json"), jsonResource("{"));
        mixed.put(Identifier.parse("harvestfestival:letters/03_dup.json"), jsonResource("""
                { "id": "harvestfestival:custom_hi", "priority": "low" }
                """));
        mixed.put(Identifier.parse("harvestfestival:letters/04_neg_expiry.json"), jsonResource("""
                { "id": "harvestfestival:neg", "expiry_days": -1 }
                """));
        mixed.put(Identifier.parse("harvestfestival:letters/05_bad_prio.json"), jsonResource("""
                { "id": "harvestfestival:bad_prio", "priority": "urgent" }
                """));

        List<String> mixedWarnings = new ArrayList<>();
        LetterRegistry.Table mixedTable = LetterRegistry.read(mixed, mixedWarnings::add);
        assertEquals(1, mixedTable.ordered().size());
        assertEquals(4, mixedWarnings.size());
        LetterDefinition custom = mixedTable.byId().get(Identifier.parse("harvestfestival:custom_hi"));
        assertNotNull(custom);
        assertEquals(LetterPriority.HIGH, custom.priority());
        assertEquals("harvestfestival.letter.custom_hi", custom.textKey());
        assertFalse(custom.townLetter());
        assertFalse(custom.rejectable());
        assertEquals(Optional.of(5), custom.expiryDays());
    }

    @Test
    void letterDataRoundTripsCompressedNbtAndPriorityActionsAndExpiryWork() throws Exception {
        Identifier highId = Identifier.parse("harvestfestival:alpha_high");
        Identifier normalPersonalId = Identifier.parse("harvestfestival:beta_personal");
        Identifier festivalSpringId = Identifier.parse("harvestfestival:new_years");
        Identifier lowId = Identifier.parse("harvestfestival:zeta_low");
        Identifier unknownId = Identifier.parse("harvestfestival:ghost");

        LetterDefinition highDef = new LetterDefinition(
                highId, "t.high", LetterPriority.HIGH, false, false, Optional.of(3), Optional.empty());
        LetterDefinition normalPersonalDef = new LetterDefinition(
                normalPersonalId, "t.beta", LetterPriority.NORMAL, false, true, Optional.of(30), Optional.empty());
        LetterDefinition festivalSpringDef = new LetterDefinition(
                festivalSpringId, "t.ny", LetterPriority.NORMAL, true, true, Optional.empty(),
                Optional.of(new LetterDefinition.FestivalLink(festivalSpringId, Season.SPRING)));
        LetterDefinition lowDef = new LetterDefinition(
                lowId, "t.low", LetterPriority.LOW, false, true, Optional.empty(), Optional.empty());

        Map<Identifier, LetterDefinition> registry = Map.of(
                highId, highDef,
                normalPersonalId, normalPersonalDef,
                festivalSpringId, festivalSpringDef,
                lowId, lowDef);
        java.util.function.Function<Identifier, Optional<LetterDefinition>> lookup =
                id -> Optional.ofNullable(registry.get(id));

        // Compressed NBT round-trip
        LetterData original = LetterData.EMPTY.withAdded(highId).withAdded(lowId);
        Tag encoded = LetterData.CODEC.encodeStart(NbtOps.INSTANCE, original).getOrThrow();
        CompoundTag wrapper = new CompoundTag();
        wrapper.put("data", encoded);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        NbtIo.writeCompressed(wrapper, out);
        CompoundTag readBack = NbtIo.readCompressed(new ByteArrayInputStream(out.toByteArray()), NbtAccounter.unlimitedHeap());
        LetterData decoded = LetterData.CODEC.parse(NbtOps.INSTANCE, readBack.get("data")).getOrThrow();
        assertEquals(original, decoded);

        // Priority selection ignores unknown IDs
        var holder = new AttachmentHolder() {};
        PlayerLetters.addOn(holder, unknownId);
        PlayerLetters.addOn(holder, lowId);
        PlayerLetters.addOn(holder, highId);
        PlayerLetters.addOn(holder, normalPersonalId);

        TownSavedData townData = new TownSavedData();
        Town town = townData.createTown(BlockPos.ZERO);
        townData.addLetter(town.id(), festivalSpringId);

        PendingLetter first = LetterService.selectHighestPriority(
                holder.getData(PlayerLetters.LETTERS), townData.getLetters(town.id()), Optional.of(town.id()), lookup)
                .orElseThrow();
        assertEquals(highId, first.definition().id());
        assertFalse(first.fromTown());

        // Rejecting non-rejectable letter fails and keeps it
        assertEquals(ActionResult.NOT_REJECTABLE, LetterService.applyActionOn(
                holder, townData, Optional.of(town.id()), highId, false, lookup, null, null));
        assertTrue(holder.getData(PlayerLetters.LETTERS).contains(highId));

        // Unknown / missing letter refused
        assertEquals(ActionResult.UNKNOWN_LETTER, LetterService.applyActionOn(
                holder, townData, Optional.of(town.id()), unknownId, true, lookup, null, null));
        Identifier absentId = Identifier.parse("harvestfestival:absent_letter");
        LetterDefinition absentDef = new LetterDefinition(
                absentId, "t.absent", LetterPriority.NORMAL, false, true, Optional.empty(), Optional.empty());
        assertEquals(ActionResult.NOT_PRESENT, LetterService.applyActionOn(
                holder, townData, Optional.of(town.id()), absentId, true,
                id -> absentId.equals(id) ? Optional.of(absentDef) : Optional.empty(), null, null));

        // Accept high letter triggers callback and removes it
        AtomicReference<Identifier> acceptedId = new AtomicReference<>();
        assertEquals(ActionResult.ACCEPTED, LetterService.applyActionOn(
                holder, townData, Optional.of(town.id()), highId, true, lookup,
                (def, tid) -> acceptedId.set(def.id()), null));
        assertEquals(highId, acceptedId.get());
        assertFalse(holder.getData(PlayerLetters.LETTERS).contains(highId));

        // Reject town festival letter removes it from town and passes townId
        AtomicReference<Optional<UUID>> rejectedTown = new AtomicReference<>();
        assertEquals(ActionResult.REJECTED, LetterService.applyActionOn(
                holder, townData, Optional.of(town.id()), festivalSpringId, false, lookup,
                null, (def, tid) -> rejectedTown.set(tid)));
        assertEquals(Optional.of(town.id()), rejectedTown.get());
        assertFalse(townData.hasLetters(town.id()));

        // Scaled expiry days (30, 60, 300)
        assertEquals(3, LetterDefinition.scaledExpiryDays(3, 30));
        assertEquals(6, LetterDefinition.scaledExpiryDays(3, 60));
        assertEquals(30, LetterDefinition.scaledExpiryDays(3, 300));
        assertEquals(60, LetterDefinition.scaledExpiryDays(30, 60));

        // Personal expiry by scaled days_per_season = 60 (3 base days -> 6 scaled days)
        var expiryHolder = new AttachmentHolder() {};
        PlayerLetters.addOn(expiryHolder, highId);
        CalendarDate spring60 = new CalendarDate(1, 60);
        for (int i = 1; i <= 5; i++) {
            PlayerLetters.advanceDayOn(expiryHolder, spring60, lookup);
            assertTrue(expiryHolder.getData(PlayerLetters.LETTERS).contains(highId), "Should persist on day " + i);
        }
        PlayerLetters.advanceDayOn(expiryHolder, spring60, lookup);
        assertFalse(expiryHolder.getData(PlayerLetters.LETTERS).contains(highId), "Should expire on day 6");

        // Town festival letter expires on season change (Spring -> Summer)
        townData.addLetter(town.id(), festivalSpringId);
        assertTrue(LetterService.advanceTownsDay(townData, new CalendarDate(5, 30), lookup));
        assertTrue(townData.hasLetters(town.id()));
        assertTrue(LetterService.advanceTownsDay(townData, new CalendarDate(31, 30), lookup));
        assertFalse(townData.hasLetters(town.id()));

        // copyOnDeath is configured on attachment
        var copyFlag = net.neoforged.neoforge.attachment.AttachmentType.class.getDeclaredField("copyOnDeath");
        copyFlag.setAccessible(true);
        assertTrue(copyFlag.getBoolean(PlayerLetters.LETTERS.get()));
    }

    @Test
    void payloadsRoundTripAndDispatchClientHandlers() {
        Identifier cowId = Identifier.parse("harvestfestival:cow");
        LetterSnapshot snapshot = new LetterSnapshot(cowId, "harvestfestival.letter.cow", true, true);

        AtomicReference<OpenLetterPayload> opened = new AtomicReference<>();
        OpenLetterPayload.setClientHandler(opened::set);
        try {
            ByteBuf buf = Unpooled.buffer();
            try {
                OpenLetterPayload orig = new OpenLetterPayload(snapshot);
                OpenLetterPayload.STREAM_CODEC.encode(buf, orig);
                OpenLetterPayload decoded = OpenLetterPayload.STREAM_CODEC.decode(buf);
                assertEquals(orig, decoded);
                assertEquals(0, buf.readableBytes());
                OpenLetterPayload.dispatchClient(decoded);
                assertEquals(orig, opened.get());
            } finally {
                buf.release();
            }
        } finally {
            OpenLetterPayload.setClientHandler(null);
        }

        AtomicReference<SyncTownMailboxPayload> synced = new AtomicReference<>();
        SyncTownMailboxPayload.setClientHandler(synced::set);
        try {
            ByteBuf buf = Unpooled.buffer();
            try {
                SyncTownMailboxPayload orig = new SyncTownMailboxPayload(true);
                SyncTownMailboxPayload.STREAM_CODEC.encode(buf, orig);
                SyncTownMailboxPayload decoded = SyncTownMailboxPayload.STREAM_CODEC.decode(buf);
                assertEquals(orig, decoded);
                assertEquals(0, buf.readableBytes());
                SyncTownMailboxPayload.dispatchClient(decoded);
                assertEquals(orig, synced.get());
            } finally {
                buf.release();
            }
        } finally {
            SyncTownMailboxPayload.setClientHandler(null);
        }

        ByteBuf actionBuf = Unpooled.buffer();
        try {
            LetterActionPayload orig = new LetterActionPayload(cowId, false);
            LetterActionPayload.STREAM_CODEC.encode(actionBuf, orig);
            LetterActionPayload decoded = LetterActionPayload.STREAM_CODEC.decode(actionBuf);
            assertEquals(orig, decoded);
            assertEquals(0, actionBuf.readableBytes());
        } finally {
            actionBuf.release();
        }
    }

    @Test
    void letterCommandTreeExposesRequiredBranchesAndRequiresOp2() {
        CommandDispatcher<CommandSourceStack> dispatcher = new CommandDispatcher<>();
        dispatcher.register(LetterCommands.buildCommand());

        CommandNode<CommandSourceStack> hf = dispatcher.getRoot().getChild("hf");
        assertNotNull(hf);
        CommandNode<CommandSourceStack> letter = hf.getChild("letter");
        assertNotNull(letter);

        assertNotNull(letter.getChild("send"));
        assertNotNull(letter.getChild("send").getChild("id").getCommand());
        assertNotNull(letter.getChild("list").getCommand());
        assertNotNull(letter.getChild("clear").getCommand());

        CommandNode<CommandSourceStack> playerArg = letter.getChild("player");
        assertNotNull(playerArg);
        assertNotNull(playerArg.getChild("send"));
        assertNotNull(playerArg.getChild("send").getChild("id").getCommand());
        assertNotNull(playerArg.getChild("list").getCommand());
        assertNotNull(playerArg.getChild("clear").getCommand());

        assertNotNull(letter.getRequirement());
        assertThrows(NullPointerException.class, () -> letter.getRequirement().test(null));
    }

    @Test
    void mailboxMitAssetsAndJsonResourcesAreValidAndMatchReferenceSha256() throws Exception {
        CropTestSupport.bindItems();
        assertEquals(1, KnowledgeContent.MAILBOX_ITEM.get().getDefaultMaxStackSize());

        Path root = findProjectRoot();
        Path refTex = root.resolve("reference/original-1.12.2/src/main/resources/assets/harvestfestival/textures");
        Path dstTex = root.resolve("src/main/resources/assets/harvestfestival/textures");

        Map<String, String> copies = Map.of(
                "models/mailbox1.png", "block/mailbox1.png",
                "models/mailbox2.png", "block/mailbox2.png",
                "items/mail.png", "item/mail.png",
                "gui/letter.png", "gui/letter.png");
        for (var entry : copies.entrySet()) {
            Path src = refTex.resolve(entry.getKey());
            Path dst = dstTex.resolve(entry.getValue());
            assertTrue(Files.isRegularFile(src), "Missing reference texture: " + src);
            assertTrue(Files.isRegularFile(dst), "Missing ported texture: " + dst);
            assertEquals(sha256(src), sha256(dst), "SHA-256 mismatch for " + entry.getValue());
        }

        JsonObject model = readJson("assets/harvestfestival/models/block/mailbox.json");
        assertEquals("harvestfestival:block/mailbox1", model.getAsJsonObject("textures").get("texture").getAsString());
        assertEquals("harvestfestival:block/mailbox2", model.getAsJsonObject("textures").get("particle").getAsString());
        assertEquals(5, model.getAsJsonArray("elements").size());

        JsonObject blockstate = readJson("assets/harvestfestival/blockstates/mailbox.json");
        JsonObject variants = blockstate.getAsJsonObject("variants");
        assertEquals(4, variants.size());
        assertFalse(variants.getAsJsonObject("facing=north").has("y"));
        assertEquals(90, variants.getAsJsonObject("facing=east").get("y").getAsInt());
        assertEquals(180, variants.getAsJsonObject("facing=south").get("y").getAsInt());
        assertEquals(270, variants.getAsJsonObject("facing=west").get("y").getAsInt());

        JsonObject itemJson = readJson("assets/harvestfestival/items/mailbox.json");
        assertEquals("harvestfestival:block/mailbox", itemJson.getAsJsonObject("model").get("model").getAsString());

        JsonObject loot = readJson("data/harvestfestival/loot_table/blocks/mailbox.json");
        assertEquals("minecraft:block", loot.get("type").getAsString());

        Path axeTagPath = findProjectRoot().resolve("src/main/resources/data/minecraft/tags/block/mineable/axe.json");
        JsonObject axeTag = JsonParser.parseString(Files.readString(axeTagPath, StandardCharsets.UTF_8)).getAsJsonObject();
        assertJsonArrayContains(axeTag.getAsJsonArray("values"), "harvestfestival:mailbox");
        assertJsonArrayContains(readJson("data/harvestfestival/tags/item/gifts/blacklist.json").getAsJsonArray("values"),
                "harvestfestival:mailbox");
    }

    private static void assertJsonArrayContains(JsonArray arr, String expected) {
        for (JsonElement elem : arr) {
            if (elem.isJsonPrimitive() && expected.equals(elem.getAsString())) {
                return;
            }
        }
        fail("Expected JSON array to contain " + expected);
    }

    private static String sha256(Path path) throws Exception {
        byte[] bytes = Files.readAllBytes(path);
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
    }

    private static Path findProjectRoot() {
        Path dir = Path.of("").toAbsolutePath().normalize();
        while (dir != null) {
            if (Files.isDirectory(dir.resolve("reference/original-1.12.2"))
                    && Files.isDirectory(dir.resolve("src/main/resources"))) {
                return dir;
            }
            dir = dir.getParent();
        }
        fail("Could not locate project root");
        return null;
    }

    private static byte[] readBytes(String path) throws Exception {
        try (var stream = MailboxAndLettersTest.class.getClassLoader().getResourceAsStream(path)) {
            assertNotNull(stream, "Missing resource: " + path);
            return stream.readAllBytes();
        }
    }

    private static JsonObject readJson(String path) throws Exception {
        try (var stream = MailboxAndLettersTest.class.getClassLoader().getResourceAsStream(path)) {
            assertNotNull(stream, "Missing resource: " + path);
            return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    private static Resource jsonResource(String json) {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        return new Resource((PackResources) null, () -> new ByteArrayInputStream(bytes));
    }
}
