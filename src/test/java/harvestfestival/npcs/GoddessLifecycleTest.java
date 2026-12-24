package harvestfestival.npcs;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import harvestfestival.calendar.CalendarDate;
import harvestfestival.calendar.Season;
import harvestfestival.player.PlayerRelationships;
import harvestfestival.player.RelationStatus;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Map;
import java.util.Set;
import net.minecraft.SharedConstants;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.neoforged.neoforge.attachment.AttachmentHolder;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class GoddessLifecycleTest {
    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void waterOfferingDecisionRespectsBlacklistSummonRadiusAndDailyLimit() throws Exception {
        assertEquals(GoddessSummoner.WaterOfferingAction.IGNORED,
                GoddessSummoner.evaluateWaterOffering(true, false, true, false));
        assertEquals(GoddessSummoner.WaterOfferingAction.IGNORED,
                GoddessSummoner.evaluateWaterOffering(true, true, true, false));
        assertEquals(GoddessSummoner.WaterOfferingAction.SUMMON_GIFT_AND_DISCARD,
                GoddessSummoner.evaluateWaterOffering(false, false, true, false));
        assertEquals(GoddessSummoner.WaterOfferingAction.SUMMON_AND_DISCARD,
                GoddessSummoner.evaluateWaterOffering(false, false, false, false));
        assertEquals(GoddessSummoner.WaterOfferingAction.SUMMON_AND_DISCARD,
                GoddessSummoner.evaluateWaterOffering(false, false, true, true));
        assertEquals(GoddessSummoner.WaterOfferingAction.IGNORED,
                GoddessSummoner.evaluateWaterOffering(false, true, true, false));
        assertEquals(GoddessSummoner.WaterOfferingAction.IGNORED,
                GoddessSummoner.evaluateWaterOffering(false, true, true, true));
        assertEquals(GoddessSummoner.WaterOfferingAction.IGNORED,
                GoddessSummoner.evaluateWaterOffering(false, true, false, false));

        // Direct gift registry + relationship integration check
        var warnings = new ArrayList<String>();
        GiftRegistry.Loaded loaded = GiftRegistry.read(Map.of(
                Identifier.parse("harvestfestival:gift_preferences/default.json"),
                resource("/data/harvestfestival/gift_preferences/default.json"),
                Identifier.parse("harvestfestival:gift_preferences/harvestfestival/goddess.json"),
                resource("/data/harvestfestival/gift_preferences/harvestfestival/goddess.json")), warnings::add);
        assertTrue(warnings.isEmpty(), () -> "Unexpected gift warnings: " + warnings);

        var holder = new AttachmentHolder() {};
        GiftSubject flower = subject(
                Identifier.parse("harvestfestival:moondrop_flower"),
                Set.of(GiftCategory.FLOWER.tag()));
        GiftSubject blacklisted = subject(
                Identifier.parse("harvestfestival:blueprint"),
                Set.of(GiftRegistry.BLACKLIST_TAG));

        // Resolve via GiftRegistry rules + apply on holder
        assertTrue(GiftRegistry.isBlacklisted(blacklisted));
        assertEquals(GiftQuality.DECENT, GiftRegistry.resolve(
                loaded.defaults(), loaded.byNpc().get(HfNpcEntity.GODDESS_ID), flower));
        assertFalse(GoddessSummoner.applyGoddessWaterGiftOn(holder, blacklisted, CalendarDate.of(1, Season.SPRING, 1)).applied());

        var firstGift = GoddessSummoner.applyGoddessWaterGiftOn(
                holder, flower, CalendarDate.of(1, Season.SPRING, 1));
        assertTrue(firstGift.applied());
        assertTrue(holder.getData(PlayerRelationships.RELATIONSHIPS)
                .hasStatus(HfNpcEntity.GODDESS_ID, RelationStatus.GIFTED));
        // Second gift on the same day is blocked by GIFTED status
        assertFalse(GoddessSummoner.applyGoddessWaterGiftOn(
                holder, flower, CalendarDate.of(1, Season.SPRING, 1)).applied());
    }

    @Test
    void temporaryDespawnTimerPausesInChatDropsFlowerOnlyWhenFromFlowerAndPersists() {
        assertEquals(1200, HfNpcEntity.GODDESS_INITIAL_STAY_TICKS);
        assertEquals(600, HfNpcEntity.GODDESS_POST_TALK_STAY_TICKS);
        assertEquals(24000, HfNpcEntity.GODDESS_RETURNED_FLOWER_LIFESPAN);

        // Auto-trigger hook defaults to empty and forwards cleanly when registered
        NpcChatHooks.reset();
        assertTrue(NpcChatHooks.tryAutoTriggerTalkQuest(null, HfNpcEntity.GODDESS_ID).isEmpty());
        try {
            NpcChatHooks.registerQuestHook(new NpcChatHooks.QuestHook() {
                @Override public boolean isCompleted(net.minecraft.server.level.ServerPlayer player, Identifier questId) { return false; }
                @Override public java.util.Optional<NpcChatHooks.QuestPrompt> selectOffer(net.minecraft.server.level.ServerPlayer player, Identifier npcId) { return java.util.Optional.empty(); }
                @Override public java.util.Optional<String> tryAutoTriggerTalkQuest(net.minecraft.server.level.ServerPlayer player, Identifier npcId) {
                    return HfNpcEntity.GODDESS_ID.equals(npcId) ? java.util.Optional.of("harvestfestival.quest.tutorial_intro.complete") : java.util.Optional.empty();
                }
            });
            assertEquals(java.util.Optional.of("harvestfestival.quest.tutorial_intro.complete"),
                    NpcChatHooks.tryAutoTriggerTalkQuest(null, HfNpcEntity.GODDESS_ID));
            assertTrue(NpcChatHooks.tryAutoTriggerTalkQuest(null, Identifier.parse("harvestfestival:yulif")).isEmpty());
        } finally {
            NpcChatHooks.reset();
        }

        // Non-temporary or non-goddess NPCs never despawn
        assertFalse(HfNpcEntity.stepTemporaryGoddessTimer(false, 1, false, true).shouldDespawn());
        assertFalse(HfNpcEntity.stepTemporaryGoddessTimer(true, -1, false, true).shouldDespawn());

        // Paused while talking
        var paused = HfNpcEntity.stepTemporaryGoddessTimer(true, 10, true, true);
        assertEquals(10, paused.nextTicks());
        assertFalse(paused.shouldDespawn());
        assertFalse(paused.shouldDropFlower());

        // Ticking down normally
        var mid = HfNpcEntity.stepTemporaryGoddessTimer(true, 600, false, true);
        assertEquals(599, mid.nextTicks());
        assertFalse(mid.shouldDespawn());

        // Final tick: drops flower ONLY when fromFlower == true
        var endWithFlower = HfNpcEntity.stepTemporaryGoddessTimer(true, 1, false, true);
        assertEquals(0, endWithFlower.nextTicks());
        assertTrue(endWithFlower.shouldDespawn());
        assertTrue(endWithFlower.shouldDropFlower());

        var endWithoutFlower = HfNpcEntity.stepTemporaryGoddessTimer(true, 1, false, false);
        assertEquals(0, endWithoutFlower.nextTicks());
        assertTrue(endWithoutFlower.shouldDespawn());
        assertFalse(endWithoutFlower.shouldDropFlower());

        // Save/load round-trip preserves FromFlower and TemporaryDespawnTicks
        var registry = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        TagValueOutput out = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registry);
        HfNpcEntity.writeTemporaryGoddessState(out, true, 420);
        CompoundTag tag = out.buildResult();
        assertTrue(tag.getBooleanOr("FromFlower", false));
        assertEquals(420, tag.getIntOr("TemporaryDespawnTicks", -1));

        HfNpcEntity.TemporaryGoddessState loaded =
                HfNpcEntity.readTemporaryGoddessState(TagValueInput.create(ProblemReporter.DISCARDING, registry, tag));
        assertTrue(loaded.fromFlower());
        assertEquals(420, loaded.remainingTicks());

        // Legacy save with FromFlower=true but missing TemporaryDespawnTicks defaults to 1200
        CompoundTag legacyTag = new CompoundTag();
        legacyTag.putBoolean("FromFlower", true);
        HfNpcEntity.TemporaryGoddessState legacy =
                HfNpcEntity.readTemporaryGoddessState(TagValueInput.create(ProblemReporter.DISCARDING, registry, legacyTag));
        assertTrue(legacy.fromFlower());
        assertEquals(HfNpcEntity.GODDESS_INITIAL_STAY_TICKS, legacy.remainingTicks());
    }

    private static GiftSubject subject(Identifier id, Set<TagKey<Item>> tags) {
        return new GiftSubject() {
            @Override
            public Identifier itemId() {
                return id;
            }

            @Override
            public boolean is(TagKey<Item> tag) {
                return tags.contains(tag);
            }

            @Override
            public boolean isDamageable() {
                return false;
            }

            @Override
            public boolean placesBlockEntity() {
                return false;
            }

            @Override
            public boolean hasEffect(Identifier effectId) {
                return false;
            }
        };
    }

    private static Resource resource(String path) throws Exception {
        try (InputStream in = GoddessLifecycleTest.class.getResourceAsStream(path)) {
            assertNotNull(in, "Missing resource: " + path);
            byte[] bytes = in.readAllBytes();
            return new Resource(null, () -> new ByteArrayInputStream(bytes));
        }
    }

    @SuppressWarnings("unused")
    private static JsonObject readJson(String path) throws Exception {
        try (InputStream in = GoddessLifecycleTest.class.getResourceAsStream(path)) {
            assertNotNull(in, "Missing JSON: " + path);
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }
}
