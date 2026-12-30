package harvestfestival.quests;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import harvestfestival.calendar.CalendarDate;
import harvestfestival.calendar.Season;
import harvestfestival.crops.CropTestSupport;
import harvestfestival.knowledge.NoteVisualModel;
import harvestfestival.mining.MineMath;
import harvestfestival.mining.MiningContent;
import harvestfestival.npcs.NpcDialogueText;
import harvestfestival.player.PlayerTracking;
import harvestfestival.quests.NpcToolServices.ServiceEffect;
import harvestfestival.quests.NpcToolServices.ServiceOutcome;
import harvestfestival.quests.ToolServiceOrdersData.PendingOrder;
import harvestfestival.tools.FarmToolState;
import harvestfestival.tools.SickleState;
import harvestfestival.tools.ToolContent;
import harvestfestival.tools.ToolServiceOps;
import harvestfestival.tools.ToolServiceOps.ToolFamily;
import harvestfestival.tools.ToolTier;
import harvestfestival.tools.WateringCanState;
import io.netty.buffer.Unpooled;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.DayOfWeek;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagLoader;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.ProblemReporter;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.attachment.AttachmentHolder;
import net.neoforged.neoforge.attachment.AttachmentInternals;
import net.neoforged.neoforge.attachment.AttachmentType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

/** Comprehensive tests for Fatia 50-B: Daniel blacksmithing, Thomas blessing/repair, Jade tool trades, and assets. */
class ToolServicesTest {
    @TempDir Path directory;

    @BeforeEach
    void setUp() {
        CropTestSupport.bindItems();
        NpcToolServices.setBridge(createRealBridge());
    }

    @AfterEach
    void tearDown() {
        NpcToolServices.resetBridge();
        MiningContent.resetObtainedCheck();
    }

    @Test
    void danielHoursPriorityCostsDeadlinesPersistenceAndCollection() throws Exception {
        // Hours: 10000..16000 inclusive, closed all day Thursday
        CalendarDate monday = findWeekday(DayOfWeek.MONDAY);
        CalendarDate tuesday = findWeekday(DayOfWeek.TUESDAY);
        CalendarDate wednesday = findWeekday(DayOfWeek.WEDNESDAY);
        CalendarDate thursday = findWeekday(DayOfWeek.THURSDAY);

        assertFalse(NpcToolServices.isBlacksmithOpen(monday, 9_999L));
        assertTrue(NpcToolServices.isBlacksmithOpen(monday, 10_000L));
        assertTrue(NpcToolServices.isBlacksmithOpen(monday, 16_000L));
        assertFalse(NpcToolServices.isBlacksmithOpen(monday, 16_001L));
        assertFalse(NpcToolServices.isBlacksmithOpen(thursday, 12_000L));

        assertEquals(1, NpcToolServices.blacksmithRepairDays(DayOfWeek.MONDAY));
        assertEquals(2, NpcToolServices.blacksmithRepairDays(DayOfWeek.WEDNESDAY));
        assertEquals(3, NpcToolServices.blacksmithUpgradeDays(DayOfWeek.MONDAY));
        assertEquals(4, NpcToolServices.blacksmithUpgradeDays(DayOfWeek.TUESDAY));
        assertEquals(4, NpcToolServices.blacksmithUpgradeDays(DayOfWeek.WEDNESDAY));
        assertEquals(3, NpcToolServices.blacksmithUpgradeDays(DayOfWeek.FRIDAY));

        // Repair costs/materials across all 6 repairable tiers (CURSED and BLESSED excluded)
        assertEquals(250L, ToolServiceOps.repairCost(ToolTier.BASIC));
        assertEquals(500L, ToolServiceOps.repairCost(ToolTier.COPPER));
        assertEquals(1_000L, ToolServiceOps.repairCost(ToolTier.SILVER));
        assertEquals(2_000L, ToolServiceOps.repairCost(ToolTier.GOLD));
        assertEquals(4_000L, ToolServiceOps.repairCost(ToolTier.MYSTRIL));
        assertEquals(20_000L, ToolServiceOps.repairCost(ToolTier.MYTHIC));
        assertEquals(0L, ToolServiceOps.repairCost(ToolTier.CURSED));
        assertEquals(0L, ToolServiceOps.repairCost(ToolTier.BLESSED));

        assertEquals(Optional.of(ToolServiceOps.JUNK_ORE), ToolServiceOps.repairMaterial(ToolTier.BASIC));
        assertEquals(Optional.of(ToolServiceOps.COPPER_INGOT), ToolServiceOps.repairMaterial(ToolTier.COPPER));
        assertEquals(Optional.of(ToolServiceOps.SILVER), ToolServiceOps.repairMaterial(ToolTier.SILVER));
        assertEquals(Optional.of(ToolServiceOps.GOLD_INGOT), ToolServiceOps.repairMaterial(ToolTier.GOLD));
        assertEquals(Optional.of(ToolServiceOps.MYSTRIL), ToolServiceOps.repairMaterial(ToolTier.MYSTRIL));
        assertEquals(Optional.of(ToolServiceOps.MYTHIC_STONE), ToolServiceOps.repairMaterial(ToolTier.MYTHIC));
        assertTrue(ToolServiceOps.repairMaterial(ToolTier.CURSED).isEmpty());
        assertTrue(ToolServiceOps.repairMaterial(ToolTier.BLESSED).isEmpty());

        // Upgrade costs/materials/counts across all 5 upgradeable tiers
        assertEquals(2_500L, ToolServiceOps.upgradeCost(ToolTier.BASIC));
        assertEquals(5_000L, ToolServiceOps.upgradeCost(ToolTier.COPPER));
        assertEquals(10_000L, ToolServiceOps.upgradeCost(ToolTier.SILVER));
        assertEquals(20_000L, ToolServiceOps.upgradeCost(ToolTier.GOLD));
        assertEquals(100_000L, ToolServiceOps.upgradeCost(ToolTier.BLESSED));
        assertEquals(0L, ToolServiceOps.upgradeCost(ToolTier.MYSTRIL));
        assertEquals(0L, ToolServiceOps.upgradeCost(ToolTier.CURSED));
        assertEquals(0L, ToolServiceOps.upgradeCost(ToolTier.MYTHIC));

        assertEquals(10, ToolServiceOps.upgradeMaterialCount(ToolTier.BASIC));
        assertEquals(10, ToolServiceOps.upgradeMaterialCount(ToolTier.COPPER));
        assertEquals(10, ToolServiceOps.upgradeMaterialCount(ToolTier.SILVER));
        assertEquals(5, ToolServiceOps.upgradeMaterialCount(ToolTier.GOLD));
        assertEquals(1, ToolServiceOps.upgradeMaterialCount(ToolTier.BLESSED));

        // Watering can is never repairable, but IS upgradeable
        ItemStack can = new ItemStack(ToolContent.WATERING_CAN.get());
        assertFalse(ToolServiceOps.canBlacksmithRepair(can));
        assertTrue(ToolServiceOps.canUpgradeTier(can));

        // Closed rejection on repair
        var holder = new SavedHolder();
        ItemStack damagedHoe = new ItemStack(ToolContent.HOE_COPPER.get());
        damagedHoe.setDamageValue(42);
        damagedHoe.set(ToolContent.FARM_TOOL_STATE.get(), new FarmToolState(100.0D, 1, false));
        damagedHoe.set(DataComponents.CUSTOM_NAME, Component.literal("Lucky Hoe"));
        var inv = new ArrayList<ItemStack>(List.of(new ItemStack(Items.COPPER_INGOT, 10)));

        ServiceOutcome closedRepair = NpcToolServices.evaluateBlacksmithRepair(
                holder, damagedHoe, inv, 10_000L, thursday, 12_000L);
        assertTrue(closedRepair.handled());
        assertEquals("harvestfestival.quest.trade.upgrade.closed.start", closedRepair.dialogueKey());
        assertEquals(1, damagedHoe.getCount());
        assertTrue(holder.getData(PlayerToolOrders.ORDERS).blacksmithOrder().isEmpty());

        // Priority: damaged tool at 100% rejects upgrade (repair comes first)
        ServiceOutcome upgradeBlockedByDamage = NpcToolServices.evaluateBlacksmithUpgrade(
                holder, damagedHoe, inv, 10_000L, wednesday, 12_000L);
        assertFalse(upgradeBlockedByDamage.handled());

        // Repair accepted on Wednesday -> 2-day deadline, preserves mastery/charge/custom name, clears damage
        ServiceOutcome repairOk = NpcToolServices.evaluateBlacksmithRepair(
                holder, damagedHoe, inv, 10_000L, wednesday, 12_000L);
        assertTrue(repairOk.handled());
        assertEquals(-500L, repairOk.goldDelta());
        assertEquals(0, damagedHoe.getCount());
        assertEquals(9, inv.getFirst().getCount());

        PendingOrder pendingRepair = holder.getData(PlayerToolOrders.ORDERS).blacksmithOrder().orElseThrow();
        assertEquals(2, pendingRepair.requiredDays());
        assertEquals(0, pendingRepair.resultTool().getDamageValue());
        assertEquals(100.0D, FarmToolState.get(pendingRepair.resultTool()).level());
        assertEquals(1, FarmToolState.get(pendingRepair.resultTool()).charge());
        assertEquals("Lucky Hoe", pendingRepair.resultTool().get(DataComponents.CUSTOM_NAME).getString());

        // Wait after 1 day
        ServiceOutcome waitOutcome = NpcToolServices.evaluateBlacksmithCollect(
                holder, new CalendarDate(wednesday.elapsedDays() + 1), 12_000L);
        assertTrue(waitOutcome.dialogueKey().startsWith("harvestfestival.quest.trade.upgrade.wait|1"));
        assertTrue(holder.getData(PlayerToolOrders.ORDERS).blacksmithOrder().isPresent());

        // Closed collection check on ready day does NOT deliver or clear order
        CalendarDate readyDay = new CalendarDate(wednesday.elapsedDays() + 2);
        ServiceOutcome closedCollect = NpcToolServices.evaluateBlacksmithCollect(holder, readyDay, 9_000L);
        assertEquals("harvestfestival.quest.trade.upgrade.closed.start", closedCollect.dialogueKey());
        assertTrue(holder.getData(PlayerToolOrders.ORDERS).blacksmithOrder().isPresent());

        // Persist through compressed NBT + copyOnDeath + reopen
        SavedHolder reopened = reopen(holder);
        assertEquals(holder.getData(PlayerToolOrders.ORDERS), reopened.getData(PlayerToolOrders.ORDERS));
        assertCopyOnDeath(reopened);

        // Open collection delivers repaired tool, marks obtained, grants 5 XP, and clears order
        ServiceOutcome collectOk = NpcToolServices.evaluateBlacksmithCollect(reopened, readyDay, 12_000L);
        assertEquals(ServiceEffect.BLACKSMITH_COMPLETE, collectOk.effect());
        assertEquals(5, collectOk.xpReward());
        assertTrue(collectOk.markObtained());
        assertTrue(reopened.getData(PlayerToolOrders.ORDERS).blacksmithOrder().isEmpty());
        assertTrue(reopened.getData(PlayerTracking.TRACKING)
                .hasObtained(Identifier.parse("harvestfestival:hoe_copper")));

        // Upgrade requires 100% level; Tuesday deadline is 4 days; returns fresh 0%/0-damage next tier
        ItemStack basicSickle = new ItemStack(ToolContent.SICKLE.get());
        basicSickle.set(ToolContent.SICKLE_STATE.get(), new SickleState(99.5D, 0, false));
        var upgradeInv = new ArrayList<ItemStack>(List.of(new ItemStack(Items.COPPER_INGOT, 10)));
        ServiceOutcome levelLow = NpcToolServices.evaluateBlacksmithUpgrade(
                reopened, basicSickle, upgradeInv, 5_000L, tuesday, 10_000L);
        assertEquals("harvestfestival.quest.trade.upgrade.level", levelLow.dialogueKey());

        basicSickle.set(ToolContent.SICKLE_STATE.get(), new SickleState(100.0D, 0, false));
        ServiceOutcome upgradeOk = NpcToolServices.evaluateBlacksmithUpgrade(
                reopened, basicSickle, upgradeInv, 5_000L, tuesday, 10_000L);
        assertEquals("harvestfestival.quest.trade.upgrade.accept", upgradeOk.dialogueKey());
        assertEquals(-2_500L, upgradeOk.goldDelta());
        assertEquals(0, upgradeInv.getFirst().getCount());

        PendingOrder upgradeOrder = reopened.getData(PlayerToolOrders.ORDERS).blacksmithOrder().orElseThrow();
        assertEquals(4, upgradeOrder.requiredDays());
        assertTrue(upgradeOrder.resultTool().is(ToolContent.SICKLE_COPPER.get()));
        assertEquals(0.0D, SickleState.get(upgradeOrder.resultTool()).level());
        assertEquals(0, upgradeOrder.resultTool().getDamageValue());
    }

    @Test
    void thomasBlessingPreservesComponentsUnlocksMythicStoneAndRepairsAtUnifiedCost() throws Exception {
        CalendarDate thursday = findWeekday(DayOfWeek.THURSDAY);
        var holder = new SavedHolder();

        // Discount checks
        assertEquals(50_000L, NpcToolServices.priestBlessingCost(false));
        assertEquals(25_000L, NpcToolServices.priestBlessingCost(true));
        assertEquals(5_000L, NpcToolServices.priestRepairCost(false));
        assertEquals(2_500L, NpcToolServices.priestRepairCost(true));

        // Cursed watering can preserves water/level/charge/custom name across blessing WITHOUT keeping cursed item name
        ItemStack cursedCan = new ItemStack(ToolContent.WATERING_CAN_CURSED.get());
        cursedCan.set(ToolContent.FARM_TOOL_STATE.get(), new FarmToolState(64.0D, 3, false));
        cursedCan.set(ToolContent.WATER_STATE.get(), new WateringCanState(77));
        cursedCan.set(DataComponents.CUSTOM_NAME, Component.literal("My Can"));

        // Insufficient gold at full price on Thursday (no schedule restriction!)
        ServiceOutcome noGold = NpcToolServices.evaluatePriestBless(holder, cursedCan, 49_999L, false, thursday);
        assertEquals("harvestfestival.quest.trade.cursed.gold|50000", noGold.dialogueKey());
        assertEquals(1, cursedCan.getCount());

        // Succeeds with 15K discount on Thursday at 25000G
        ServiceOutcome blessOk = NpcToolServices.evaluatePriestBless(holder, cursedCan, 25_000L, true, thursday);
        assertEquals("harvestfestival.quest.trade.cursed.accept", blessOk.dialogueKey());
        assertEquals(-25_000L, blessOk.goldDelta());
        assertEquals(0, cursedCan.getCount());

        PendingOrder order = holder.getData(PlayerToolOrders.ORDERS).blessingOrder().orElseThrow();
        assertEquals(3, order.requiredDays());
        ItemStack blessedResult = order.resultTool();
        assertTrue(blessedResult.is(ToolContent.WATERING_CAN_BLESSED.get()));
        assertEquals(64.0D, FarmToolState.get(blessedResult).level());
        assertEquals(3, FarmToolState.get(blessedResult).charge());
        assertEquals(77, WateringCanState.get(blessedResult).water());
        assertEquals("My Can", blessedResult.get(DataComponents.CUSTOM_NAME).getString());

        // Default name check without custom name: must be blessed item's descriptionId, not cursed
        ItemStack plainCursedHoe = new ItemStack(ToolContent.HOE_CURSED.get());
        plainCursedHoe.setDamageValue(123);
        ItemStack plainBlessedHoe = ToolServiceOps.createBlessedCopy(plainCursedHoe).orElseThrow();
        assertTrue(plainBlessedHoe.is(ToolContent.HOE_BLESSED.get()));
        assertEquals(ToolContent.HOE_BLESSED.get().getDescriptionId(), plainBlessedHoe.getItem().getDescriptionId());
        assertEquals(123, plainBlessedHoe.getDamageValue());
        assertNull(plainBlessedHoe.get(DataComponents.ITEM_NAME));

        // Wait 2 days, ready on day 3
        assertTrue(NpcToolServices.evaluatePriestCollect(holder, new CalendarDate(thursday.elapsedDays() + 2))
                .dialogueKey().startsWith("harvestfestival.quest.trade.cursed.wait|1"));
        ServiceOutcome collected = NpcToolServices.evaluatePriestCollect(
                holder, new CalendarDate(thursday.elapsedDays() + 3));
        assertEquals(ServiceEffect.PRIEST_COMPLETE, collected.effect());
        assertEquals(5, collected.xpReward());
        assertTrue(holder.getData(PlayerTracking.TRACKING)
                .hasObtained(Identifier.parse("harvestfestival:watering_can_blessed")));

        // Instant blessed repair: unified 5000G (normal) / 2500G (discounted)
        plainBlessedHoe.setDamageValue(50);
        ServiceOutcome repairNoGold = NpcToolServices.evaluatePriestRepair(plainBlessedHoe, 4_999L, false);
        assertEquals("harvestfestival.quest.trade.bless.gold|5000", repairNoGold.dialogueKey());
        assertEquals(50, plainBlessedHoe.getDamageValue());

        ServiceOutcome repairNormal = NpcToolServices.evaluatePriestRepair(plainBlessedHoe, 5_000L, false);
        assertEquals(-5_000L, repairNormal.goldDelta());
        assertEquals(0, plainBlessedHoe.getDamageValue());
        assertEquals(5, repairNormal.xpReward());
        assertEquals(ServiceEffect.PRIEST_COMPLETE, repairNormal.effect());

        plainBlessedHoe.setDamageValue(75);
        ServiceOutcome repairNoGoldDisc = NpcToolServices.evaluatePriestRepair(plainBlessedHoe, 2_499L, true);
        assertEquals("harvestfestival.quest.trade.bless.gold|2500", repairNoGoldDisc.dialogueKey());
        assertEquals(75, plainBlessedHoe.getDamageValue());

        ServiceOutcome repairDisc = NpcToolServices.evaluatePriestRepair(plainBlessedHoe, 2_500L, true);
        assertEquals(-2_500L, repairDisc.goldDelta());
        assertEquals(0, plainBlessedHoe.getDamageValue());

        // Real loot-table verification: collecting all 5 *_blessed via Thomas unlocks mythic_stone in junk.json
        var collector = new SavedHolder();
        long day = 10L;
        for (ToolFamily family : ToolFamily.ALL) {
            ItemStack cursed = new ItemStack(family.itemFor(ToolTier.CURSED));
            assertTrue(NpcToolServices.evaluatePriestBless(
                    collector, cursed, 50_000L, false, new CalendarDate(day)).handled());
            ServiceOutcome done = NpcToolServices.evaluatePriestCollect(
                    collector, new CalendarDate(day + 3));
            assertTrue(done.markObtained());
            day += 4L;
        }
        MiningContent.setObtainedCheck((p, id) -> collector.getData(PlayerTracking.TRACKING).hasObtained(id));
        var registry = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        var ops = RegistryOps.create(com.mojang.serialization.JsonOps.INSTANCE, registry);
        Path root = findProjectRoot();
        LootTable junkTable = LootTable.DIRECT_CODEC.parse(ops,
                readJson(root.resolve("src/main/resources/data/harvestfestival/loot_table/gameplay/mining/junk.json"))).getOrThrow();
        Set<Item> rolled = new HashSet<>();
        int chunkIndex = (255 - 1) / MineMath.MAX_FLOORS;
        int floorIndex = 255 - (chunkIndex * MineMath.MAX_FLOORS);
        BlockPos floor255Pos = new BlockPos(chunkIndex * MineMath.SECTION_SIZE, (MineMath.MAX_FLOORS - floorIndex) * MineMath.FLOOR_HEIGHT + 1, 0);
        assertEquals(255, MineMath.getFloor(floor255Pos));
        ServerPlayer dummyPlayer = allocateDummyServerPlayer();
        var lootCtor = LootContext.class.getDeclaredConstructor(LootParams.class, RandomSource.class, HolderGetter.Provider.class);
        lootCtor.setAccessible(true);
        RandomSource rng = RandomSource.create(123456L);
        for (int i = 0; i < 600; i++) {
            LootParams floorParams = new LootParams.Builder(null)
                    .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(floor255Pos))
                    .withOptionalParameter(LootContextParams.THIS_ENTITY, dummyPlayer)
                    .create(LootContextParamSets.COMMAND);
            LootContext ctx = lootCtor.newInstance(floorParams, rng, registry);
            junkTable.getRandomItemsRaw(ctx, stack -> {
                if (!stack.isEmpty()) {
                    rolled.add(stack.getItem());
                }
            });
        }
        assertTrue(rolled.contains(MiningContent.MYTHIC_STONE.get()),
                "Collecting all 5 *_blessed tools from Thomas must unlock mythic_stone in junk.json");
    }

    @Test
    void jadeToolTraderGatesByQuestsAndPerformsAllThreeStarterTrades() {
        DataComponentMap singleStack = DataComponentMap.builder().set(DataComponents.MAX_STACK_SIZE, 1).build();
        for (Item item : List.of(Items.WOODEN_HOE, Items.IRON_HOE, Items.BUCKET, Items.WATER_BUCKET, Items.SHEARS)) {
            item.builtInRegistryHolder().bindComponents(singleStack);
        }
        var previousTags = BuiltInRegistries.ITEM.getTags()
                .collect(java.util.stream.Collectors.toMap(
                        named -> named.key(),
                        named -> named.stream().toList()));
        var nextTags = new java.util.HashMap<>(previousTags);
        nextTags.put(ItemTags.HOES, List.of(Items.WOODEN_HOE.builtInRegistryHolder(), Items.IRON_HOE.builtInRegistryHolder()));
        BuiltInRegistries.ITEM.prepareTagReload(new TagLoader.LoadResult<>(Registries.ITEM, nextTags)).apply();
        try {
            QuestProgressData beforeTutorial = QuestProgressData.EMPTY;
            QuestProgressData activeWindow = QuestProgressData.EMPTY.complete(NpcToolServices.TUTORIAL_CROPS_ID);
            QuestProgressData afterJenni = activeWindow.complete(NpcToolServices.MEET_JENNI_ID);

            assertFalse(NpcToolServices.isJadeToolTradeActive(beforeTutorial));
            assertTrue(NpcToolServices.isJadeToolTradeActive(activeWindow));
            assertFalse(NpcToolServices.isJadeToolTradeActive(afterJenni));

            // Blocked before tutorial_crops and after meet_jenni
            assertFalse(NpcToolServices.evaluateJadeTrade(beforeTutorial, new ItemStack(Items.WOODEN_HOE), ItemStack.EMPTY).handled());
            assertFalse(NpcToolServices.evaluateJadeTrade(afterJenni, new ItemStack(Items.WOODEN_HOE), ItemStack.EMPTY).handled());

            // Rejects HF hoe and water bucket
            assertFalse(NpcToolServices.evaluateJadeTrade(activeWindow, new ItemStack(ToolContent.HOE.get()), ItemStack.EMPTY).handled());
            assertFalse(NpcToolServices.evaluateJadeTrade(activeWindow, new ItemStack(Items.WATER_BUCKET), ItemStack.EMPTY).handled());

            // 1. Vanilla hoe -> basic HF hoe
            ItemStack vanillaHoe = new ItemStack(Items.IRON_HOE);
            ServiceOutcome hoeTrade = NpcToolServices.evaluateJadeTrade(activeWindow, vanillaHoe, ItemStack.EMPTY);
            assertTrue(hoeTrade.handled());
            assertEquals(0, vanillaHoe.getCount());
            assertTrue(hoeTrade.deliveredTool().is(ToolContent.HOE.get()));
            assertEquals("harvestfestival.quest.trade.tools.hoe", hoeTrade.dialogueKey());

            // 2. Empty bucket -> basic HF watering can
            ItemStack bucket = new ItemStack(Items.BUCKET);
            ServiceOutcome canTrade = NpcToolServices.evaluateJadeTrade(activeWindow, bucket, ItemStack.EMPTY);
            assertTrue(canTrade.handled());
            assertEquals(0, bucket.getCount());
            assertTrue(canTrade.deliveredTool().is(ToolContent.WATERING_CAN.get()));
            assertEquals("harvestfestival.quest.trade.tools.wateringcan", canTrade.dialogueKey());

            // 3. Shears (in offhand) -> basic HF sickle
            ItemStack shears = new ItemStack(Items.SHEARS);
            ServiceOutcome sickleTrade = NpcToolServices.evaluateJadeTrade(activeWindow, ItemStack.EMPTY, shears);
            assertTrue(sickleTrade.handled());
            assertEquals(0, shears.getCount());
            assertTrue(sickleTrade.deliveredTool().is(ToolContent.SICKLE.get()));
            assertEquals("harvestfestival.quest.trade.tools.sickle", sickleTrade.dialogueKey());
        } finally {
            BuiltInRegistries.ITEM.prepareTagReload(new TagLoader.LoadResult<>(Registries.ITEM, previousTags)).apply();
        }
    }

    @Test
    void blessingSoundStreamCodecDialogueFormattingAndTranslationsMatchContract() throws Exception {
        // StreamCodec round-trip for ToolServiceOrdersData
        ItemStack blessedTool = new ItemStack(ToolContent.HOE_BLESSED.get());
        blessedTool.set(ToolContent.FARM_TOOL_STATE.get(), new FarmToolState(25.0D, 2, false));
        ToolServiceOrdersData populated = ToolServiceOrdersData.EMPTY
                .withBlacksmithOrder(new PendingOrder(new ItemStack(ToolContent.AXE_SILVER.get()), 12L, 4))
                .withBlessingOrder(new PendingOrder(blessedTool, 15L, 3));
        var buf = new RegistryFriendlyByteBuf(
                Unpooled.buffer(), RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY));
        try {
            ToolServiceOrdersData.STREAM_CODEC.encode(buf, populated);
            assertEquals(populated, ToolServiceOrdersData.STREAM_CODEC.decode(buf));
            assertFalse(buf.isReadable());
        } finally {
            buf.release();
        }

        // Multi-arg NpcDialogueText formatting
        String twoArg = NpcDialogueText.formatKeyWithOptionalArg(
                "mat|10|copper",
                key -> switch (key) {
                    case "mat" -> "Need %1$s %2$s.";
                    case "copper" -> "Copper Ingot";
                    default -> key;
                },
                0L, "", "", "Steve", "Danieru");
        assertEquals("Need 10 Copper Ingot.", twoArg);

        String oneArg = NpcDialogueText.formatKeyWithOptionalArg(
                "gold|5000",
                key -> "gold".equals(key) ? "Costs %sG." : key,
                0L, "", "", "Steve", "Tomas");
        assertEquals("Costs 5000G.", oneArg);

        // blessing.ogg byte-for-byte SHA-256 parity with 1.12.2 MIT original
        Path root = findProjectRoot();
        Path origSound = root.resolve("reference/original-1.12.2/src/main/resources/assets/harvestfestival/sounds/blessing.ogg");
        Path portSound = root.resolve("src/main/resources/assets/harvestfestival/sounds/blessing.ogg");
        assertTrue(Files.isRegularFile(portSound));
        assertEquals(sha256(origSound), sha256(portSound));

        // sounds.json preserves all 6 existing sound events and adds blessing
        JsonObject soundsJson = readJson(root.resolve("src/main/resources/assets/harvestfestival/sounds.json"));
        for (String event : List.of("goddess_spawn", "smash_wood", "smash_rock", "tree_chop", "tree_fall", "brush", "blessing")) {
            assertTrue(soundsJson.has(event), "Missing sound event in sounds.json: " + event);
        }

        // Translations parity in en_us and pt_br
        List<String> keys = List.of(
                "harvestfestival.npc.daniel.shop",
                "subtitles.harvestfestival.blessing",
                "harvestfestival.npc.tooltip.blacksmith.repair",
                "harvestfestival.npc.tooltip.blacksmith.upgrade",
                "harvestfestival.npc.tooltip.blacksmith.collect",
                "harvestfestival.npc.tooltip.blacksmith.status",
                "harvestfestival.npc.tooltip.priest.bless",
                "harvestfestival.npc.tooltip.priest.collect",
                "harvestfestival.npc.tooltip.priest.status",
                "harvestfestival.npc.tooltip.priest.repair",
                "harvestfestival.npc.tooltip.jade.trade_tool",
                "harvestfestival.quest.trade.upgrade.closed.start",
                "harvestfestival.quest.trade.upgrade.closed.finish",
                "harvestfestival.quest.trade.upgrade.level",
                "harvestfestival.quest.trade.upgrade.gold",
                "harvestfestival.quest.trade.upgrade.material",
                "harvestfestival.quest.trade.upgrade.accept",
                "harvestfestival.quest.trade.upgrade.done",
                "harvestfestival.quest.trade.upgrade.wait",
                "harvestfestival.quest.trade.upgrade.repair.gold",
                "harvestfestival.quest.trade.upgrade.repair.material",
                "harvestfestival.quest.trade.upgrade.repair.start",
                "harvestfestival.quest.trade.cursed.reminder",
                "harvestfestival.quest.trade.cursed.accept",
                "harvestfestival.quest.trade.cursed.gold",
                "harvestfestival.quest.trade.cursed.wait",
                "harvestfestival.quest.trade.cursed.done",
                "harvestfestival.quest.trade.bless.reminder",
                "harvestfestival.quest.trade.bless.gold",
                "harvestfestival.quest.trade.bless.done",
                "harvestfestival.quest.trade.tools.hoe",
                "harvestfestival.quest.trade.tools.wateringcan",
                "harvestfestival.quest.trade.tools.sickle",
                "harvestfestival.quest.trade.tools.reminder",
                "harvestfestival.note.upgrading.title",
                "harvestfestival.note.upgrading.description",
                "harvestfestival.note.repairing.title",
                "harvestfestival.note.repairing.description",
                "harvestfestival.note.secret_cursed.title",
                "harvestfestival.note.secret_cursed.description"
        );
        for (String langFile : List.of("en_us.json", "pt_br.json")) {
            JsonObject lang = readJson(root.resolve("src/main/resources/assets/harvestfestival/lang/" + langFile));
            for (String key : keys) {
                assertTrue(lang.has(key) && !lang.get(key).getAsString().isBlank(),
                        "Missing or blank key " + key + " in " + langFile);
            }
        }
    }

    private static ToolServiceBridge createRealBridge() {
        return new ToolServiceBridge() {
            @Override
            public Optional<RepairSpec> resolveBlacksmithRepair(ItemStack stack) {
                if (!ToolServiceOps.canBlacksmithRepair(stack)) {
                    return Optional.empty();
                }
                ToolTier tier = ToolContent.tierOf(stack);
                return ToolServiceOps.repairMaterial(tier)
                        .map(mat -> new RepairSpec(ToolServiceOps.repairCost(tier), mat));
            }

            @Override
            public ItemStack createRepairedCopy(ItemStack stack) {
                return ToolServiceOps.createRepairedCopy(stack);
            }

            @Override
            public double masteryLevel(ItemStack stack) {
                return ToolServiceOps.masteryLevel(stack);
            }

            @Override
            public Optional<UpgradeSpec> resolveBlacksmithUpgrade(ItemStack stack) {
                if (!ToolServiceOps.canUpgradeTier(stack)) {
                    return Optional.empty();
                }
                ToolTier tier = ToolContent.tierOf(stack);
                var matOpt = ToolServiceOps.upgradeMaterial(tier);
                var resultOpt = ToolServiceOps.createUpgradedTool(stack);
                if (matOpt.isEmpty() || resultOpt.isEmpty()) {
                    return Optional.empty();
                }
                return Optional.of(new UpgradeSpec(
                        ToolServiceOps.upgradeCost(tier),
                        matOpt.get(),
                        ToolServiceOps.upgradeMaterialCount(tier),
                        resultOpt.get()));
            }

            @Override
            public boolean isCursedTool(ItemStack stack) {
                return ToolServiceOps.isCursedTool(stack);
            }

            @Override
            public Optional<ItemStack> createBlessedCopy(ItemStack cursedStack) {
                return ToolServiceOps.createBlessedCopy(cursedStack);
            }

            @Override
            public boolean isDamagedBlessedTool(ItemStack stack) {
                return ToolServiceOps.isDamagedBlessedTool(stack);
            }

            @Override
            public Optional<JadeTradeSpec> matchJadeTrade(ItemStack stack) {
                return ToolServiceOps.matchJadeTrade(stack)
                        .map(m -> new JadeTradeSpec(m.rewardItemId(), m.dialogueKey()));
            }

            @Override
            public SoundEvent blessingSound() {
                return ToolContent.BLESSING_SOUND.get();
            }
        };
    }

    private static CalendarDate findWeekday(DayOfWeek target) {
        for (int day = 1; day <= 14; day++) {
            CalendarDate candidate = CalendarDate.of(day, Season.SPRING, 1);
            if (candidate.weekday() == target) {
                return candidate;
            }
        }
        throw new AssertionError("Weekday not found: " + target);
    }

    private SavedHolder reopen(SavedHolder holder) throws Exception {
        var file = directory.resolve("orders.dat");
        NbtIo.writeCompressed(holder.save(), file);
        var loaded = new SavedHolder();
        loaded.load(NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap()));
        return loaded;
    }

    private static void assertCopyOnDeath(SavedHolder source) throws Exception {
        var flag = AttachmentType.class.getDeclaredField("copyOnDeath");
        flag.setAccessible(true);
        assertTrue(flag.getBoolean(PlayerToolOrders.ORDERS.get()));
        var method = AttachmentInternals.class.getDeclaredMethod(
                "copyAttachments",
                HolderLookup.Provider.class,
                AttachmentHolder.class,
                AttachmentHolder.class,
                Predicate.class);
        method.setAccessible(true);
        Predicate<AttachmentType<?>> deathFilter = type -> {
            try {
                return flag.getBoolean(type);
            } catch (IllegalAccessException ex) {
                throw new AssertionError(ex);
            }
        };
        var replacement = new SavedHolder();
        method.invoke(null, RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY), source, replacement, deathFilter);
        assertEquals(source.getData(PlayerToolOrders.ORDERS), replacement.getData(PlayerToolOrders.ORDERS));
    }

    private static ServerPlayer allocateDummyServerPlayer() throws Exception {
        Class<?> unsafeClass = Class.forName("sun.misc.Unsafe");
        var field = unsafeClass.getDeclaredField("theUnsafe");
        field.setAccessible(true);
        Object unsafe = field.get(null);
        return (ServerPlayer) unsafeClass
                .getMethod("allocateInstance", Class.class)
                .invoke(unsafe, ServerPlayer.class);
    }

    private static Path findProjectRoot() {
        Path dir = Path.of("").toAbsolutePath().normalize();
        while (dir != null) {
            if (Files.isDirectory(dir.resolve("src/main/resources"))) {
                return dir;
            }
            dir = dir.getParent();
        }
        throw new AssertionError("Could not locate project root");
    }

    private static JsonObject readJson(Path path) throws Exception {
        try (var reader = new InputStreamReader(Files.newInputStream(path), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }

    private static String sha256(Path path) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try (InputStream in = Files.newInputStream(path)) {
            digest.update(in.readAllBytes());
        }
        return HexFormat.of().formatHex(digest.digest());
    }

    private static final class SavedHolder extends AttachmentHolder {
        CompoundTag save() {
            var output = TagValueOutput.createWithContext(
                    ProblemReporter.DISCARDING,
                    RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY));
            serializeAttachments(output);
            return output.buildResult();
        }

        void load(CompoundTag tag) {
            deserializeAttachments(TagValueInput.create(
                    ProblemReporter.DISCARDING,
                    RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY),
                    tag));
        }
    }
}
