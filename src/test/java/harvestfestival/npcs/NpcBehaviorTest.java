package harvestfestival.npcs;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import harvestfestival.player.RelationshipData;
import harvestfestival.town.Town;
import harvestfestival.town.TownAnchor;
import io.netty.buffer.Unpooled;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeMap;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NpcBehaviorTest {
    @BeforeAll
    static void bootstrapRegistries() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void npcAttributesProvideOriginalMovementSpeedAndThirtyTwoBlockFollowRange() {
        AttributeSupplier supplier = HfNpcEntity.createAttributes().build();
        assertEquals(20.0D, supplier.getBaseValue(Attributes.MAX_HEALTH));
        assertEquals(0.5D, supplier.getBaseValue(Attributes.MOVEMENT_SPEED));
        assertEquals(32.0D, supplier.getBaseValue(Attributes.FOLLOW_RANGE));
    }

    @Test
    void wanderGoalParametersKeepGroundedNpcsActiveWithoutIdleFreeze() {
        assertEquals(0.55D, NpcWanderGoal.WANDER_SPEED);
        assertEquals(50, NpcWanderGoal.WANDER_INTERVAL);
        assertFalse(NpcWanderGoal.shouldWanderForScheduleDistance(1.0D));
        assertFalse(NpcWanderGoal.shouldWanderForScheduleDistance(3.0D));
        assertFalse(NpcWanderGoal.shouldWanderForScheduleDistance(4.0D));
        assertTrue(NpcWanderGoal.shouldWanderForScheduleDistance(5.0D));
        assertTrue(NpcWanderGoal.maxWanderDistanceSqr(5.0D) < 5.0D);
        assertEquals(3.75D, NpcWanderGoal.maxWanderDistanceSqr(5.0D));
        assertEquals(0.80D, NpcAvoidHostilesGoal.WALK_SPEED_MODIFIER);
        assertEquals(1.00D, NpcAvoidHostilesGoal.SPRINT_SPEED_MODIFIER);
    }

    @Test
    void normalizeBaseAttributesUpgradesLegacySaveValuesWithoutDowngradingHigherOnes() {
        AttributeMap legacyMap = new AttributeMap(HfNpcEntity.createAttributes().build());
        AttributeInstance legacySpeed = legacyMap.getInstance(Attributes.MOVEMENT_SPEED);
        AttributeInstance legacyFollow = legacyMap.getInstance(Attributes.FOLLOW_RANGE);
        assertNotNull(legacySpeed);
        assertNotNull(legacyFollow);
        legacySpeed.setBaseValue(0.25D);
        legacyFollow.setBaseValue(16.0D);

        HfNpcEntity.normalizeBaseAttributes(legacySpeed, legacyFollow);
        assertEquals(HfNpcEntity.DEFAULT_MOVEMENT_SPEED, legacySpeed.getBaseValue());
        assertEquals(HfNpcEntity.DEFAULT_FOLLOW_RANGE, legacyFollow.getBaseValue());

        legacySpeed.setBaseValue(0.7D);
        legacyFollow.setBaseValue(48.0D);
        HfNpcEntity.normalizeBaseAttributes(legacySpeed, legacyFollow);
        assertEquals(0.7D, legacySpeed.getBaseValue());
        assertEquals(48.0D, legacyFollow.getBaseValue());
    }

    @Test
    void closeNpcChatPayloadRoundTripsAndAvoidsHostileInterfaceCoversMonsters() {
        var buffer = Unpooled.buffer();
        try {
            var payload = new CloseNpcChatPayload(987);
            CloseNpcChatPayload.STREAM_CODEC.encode(buffer, payload);
            assertEquals(payload, CloseNpcChatPayload.STREAM_CODEC.decode(buffer));
            assertFalse(buffer.isReadable());
        } finally {
            buffer.release();
        }
        assertTrue(Enemy.class.isAssignableFrom(Monster.class));
    }

    @Test
    void brandonIsGroundedWithoutScheduleWhileGoddessFloats() throws Exception {
        Map<Identifier, NpcDefinition> loaded = NpcRegistry.read(
                Map.of(
                        Identifier.parse("harvestfestival:npcs/harvestfestival/brandon.json"),
                        resource("/data/harvestfestival/npcs/harvestfestival/brandon.json"),
                        Identifier.parse("harvestfestival:npcs/harvestfestival/goddess.json"),
                        resource("/data/harvestfestival/npcs/harvestfestival/goddess.json")),
                msg -> fail("Unexpected warning: " + msg));

        NpcDefinition brandon = loaded.get(Identifier.parse("harvestfestival:brandon"));
        assertNotNull(brandon);
        assertEquals(0.0F, brandon.offset());
        assertTrue(brandon.schedule().isEmpty());

        NpcDefinition goddess = loaded.get(Identifier.parse("harvestfestival:goddess"));
        assertNotNull(goddess);
        assertTrue(goddess.offset() > 0.0F);
        assertTrue(goddess.schedule().isEmpty());

        // Sanity check on JSON structure
        var json = new Gson().fromJson(
                new String(NpcBehaviorTest.class.getResourceAsStream("/data/harvestfestival/npcs/harvestfestival/candice.json").readAllBytes(), StandardCharsets.UTF_8),
                JsonObject.class);
        assertTrue(NpcDefinition.CODEC.parse(JsonOps.INSTANCE, json).isSuccess());
    }

    @Test
    void damageRulesProtectOnlyGoddessApplyRegenMinusTenRpAndInWallEscape() {
        Identifier goddessId = Identifier.parse("harvestfestival:goddess");
        Identifier yulifId = Identifier.parse("harvestfestival:yulif");

        assertTrue(HfNpcEntity.isInvulnerableNpc(goddessId));
        assertFalse(HfNpcEntity.isInvulnerableNpc(yulifId));

        assertFalse(HfNpcEntity.shouldApplyHurtReactions(goddessId, false));
        assertFalse(HfNpcEntity.shouldApplyHurtReactions(goddessId, true));
        assertFalse(HfNpcEntity.shouldApplyHurtReactions(yulifId, true));
        assertTrue(HfNpcEntity.shouldApplyHurtReactions(yulifId, false));

        MobEffectInstance regen = HfNpcEntity.createHurtRegenerationEffect();
        assertEquals(MobEffects.REGENERATION, regen.getEffect());
        assertEquals(200, regen.getDuration());
        assertEquals(0, regen.getAmplifier());
        assertTrue(regen.isAmbient());
        assertFalse(regen.isVisible());

        assertEquals(-10, HfNpcEntity.PLAYER_ATTACK_RP_PENALTY);
        RelationshipData initial = RelationshipData.EMPTY.withPoints(yulifId, 100);
        RelationshipData penalized = initial.addPoints(yulifId, HfNpcEntity.PLAYER_ATTACK_RP_PENALTY);
        assertEquals(90, penalized.points(yulifId));
        assertEquals(0, RelationshipData.EMPTY.addPoints(yulifId, HfNpcEntity.PLAYER_ATTACK_RP_PENALTY).points(yulifId));

        RandomSource random = RandomSource.create(42L);
        for (int i = 0; i < 32; i++) {
            Vec3 target = HfNpcEntity.computeInWallEscapeTarget(10.0D, 64.0D, -5.0D, random);
            assertTrue(target.x >= 0.0D && target.x <= 19.0D);
            assertTrue(target.y >= 64.0D && target.y <= 66.0D);
            assertTrue(target.z >= -15.0D && target.z <= 4.0D);
        }
    }

    @Test
    void townRespawnDeduplicatesNonGoddessAndResolvesDefaultAnchorOrCenter() throws Exception {
        Identifier goddessId = Identifier.parse("harvestfestival:goddess");
        Identifier yulifId = Identifier.parse("harvestfestival:yulif");
        Identifier jadeId = Identifier.parse("harvestfestival:jade");
        Identifier brandonId = Identifier.parse("harvestfestival:brandon");
        UUID yulifUuid = UUID.randomUUID();
        UUID jadeUuid = UUID.randomUUID();
        UUID otherCandidateUuid = UUID.randomUUID();

        Town town = new Town(
                UUID.randomUUID(),
                new BlockPos(100, 64, 100),
                Map.of("carpenter.downstairs", new TownAnchor(new BlockPos(112, 65, 96), Direction.SOUTH)),
                Map.of(
                        goddessId, Optional.empty(),
                        yulifId, Optional.of(yulifUuid),
                        jadeId, Optional.of(jadeUuid),
                        brandonId, Optional.empty()));

        assertTrue(NpcTownRespawn.isDuplicateInhabitant(yulifId, otherCandidateUuid, town, yulifUuid::equals));
        assertFalse(NpcTownRespawn.isDuplicateInhabitant(yulifId, yulifUuid, town, yulifUuid::equals));
        assertFalse(NpcTownRespawn.isDuplicateInhabitant(yulifId, otherCandidateUuid, town, id -> false));
        assertFalse(NpcTownRespawn.isDuplicateInhabitant(goddessId, otherCandidateUuid, town, id -> true));

        List<Identifier> toRespawn = NpcTownRespawn.selectInhabitantsToRespawn(town, yulifUuid::equals);
        assertEquals(List.of(brandonId, jadeId), toRespawn);
        assertFalse(toRespawn.contains(goddessId));

        Map<Identifier, NpcDefinition> loaded = NpcRegistry.read(
                Map.of(
                        Identifier.parse("harvestfestival:npcs/harvestfestival/yulif.json"),
                        resource("/data/harvestfestival/npcs/harvestfestival/yulif.json"),
                        Identifier.parse("harvestfestival:npcs/harvestfestival/jade.json"),
                        resource("/data/harvestfestival/npcs/harvestfestival/jade.json"),
                        Identifier.parse("harvestfestival:npcs/harvestfestival/brandon.json"),
                        resource("/data/harvestfestival/npcs/harvestfestival/brandon.json")),
                msg -> fail("Unexpected warning: " + msg));

        assertEquals(
                new BlockPos(112, 65, 96),
                NpcTownRespawn.resolveRespawnPos(town, loaded.get(yulifId)));
        assertEquals(
                Optional.of(Direction.SOUTH),
                NpcTownRespawn.resolveRespawnFacing(town, loaded.get(yulifId)));
        assertEquals(
                new BlockPos(100, 64, 100),
                NpcTownRespawn.resolveRespawnPos(town, loaded.get(jadeId)));
        assertEquals(
                new BlockPos(100, 64, 100),
                NpcTownRespawn.resolveRespawnPos(town, loaded.get(brandonId)));
    }

    private static Resource resource(String path) throws Exception {
        try (InputStream stream = NpcBehaviorTest.class.getResourceAsStream(path)) {
            assertNotNull(stream, "Missing classpath resource: " + path);
            byte[] bytes = stream.readAllBytes();
            return new Resource(null, () -> new ByteArrayInputStream(bytes));
        }
    }
}
