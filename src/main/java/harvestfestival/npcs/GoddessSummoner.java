package harvestfestival.npcs;

import harvestfestival.calendar.CalendarDate;
import harvestfestival.calendar.NpcBirthdays;
import harvestfestival.calendar.WorldCalendar;
import harvestfestival.core.GoddessContract;
import harvestfestival.player.PlayerRelationships;
import harvestfestival.player.RelationStatus;
import harvestfestival.player.RelationshipData;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import org.jspecify.annotations.Nullable;

/** Implements Goddess water summoning, reuse within 32 blocks, and daily water-offering gifts. */
public final class GoddessSummoner implements GoddessContract.NpcBridge {
    public static final GoddessSummoner INSTANCE = new GoddessSummoner();
    public static final double SEARCH_RADIUS = 32.0D;

    public enum WaterOfferingAction {
        IGNORED,
        SUMMON_AND_DISCARD,
        SUMMON_GIFT_AND_DISCARD
    }

    public record WaterGiftOutcome(boolean applied, @Nullable GiftQuality quality) {
        public static final WaterGiftOutcome IGNORED = new WaterGiftOutcome(false, null);
    }

    private GoddessSummoner() {}

    public static WaterOfferingAction evaluateWaterOffering(
            boolean blacklisted,
            boolean goddessPresent,
            boolean hasOnlineThrower,
            boolean alreadyGiftedToday) {
        if (blacklisted || goddessPresent) {
            return WaterOfferingAction.IGNORED;
        }
        if (hasOnlineThrower && !alreadyGiftedToday) {
            return WaterOfferingAction.SUMMON_GIFT_AND_DISCARD;
        }
        return WaterOfferingAction.SUMMON_AND_DISCARD;
    }

    public static Optional<HfNpcEntity> findNearbyGoddess(ServerLevel level, double x, double y, double z) {
        AABB box = new AABB(x - 0.5D, y - 0.5D, z - 0.5D, x + 0.5D, y + 0.5D, z + 0.5D).inflate(SEARCH_RADIUS);
        List<HfNpcEntity> found = level.getEntitiesOfClass(
                HfNpcEntity.class,
                box,
                npc -> npc.isAlive() && !npc.isRemoved() && HfNpcEntity.GODDESS_ID.equals(npc.getNpcId()));
        return found.stream().min(Comparator.comparingDouble(npc -> npc.distanceToSqr(x, y, z)));
    }

    @Override
    public boolean summonGoddess(
            ServerLevel level,
            double x,
            double y,
            double z,
            boolean fromFlower,
            boolean moveExisting) {
        Optional<HfNpcEntity> existingOpt = findNearbyGoddess(level, x, y, z);
        if (existingOpt.isPresent()) {
            HfNpcEntity goddess = existingOpt.get();
            goddess.markTemporarySummon(fromFlower);
            if (moveExisting) {
                goddess.setPos(x, y + 1.0D, z);
            }
            spawnSummonEffects(level, goddess.getX(), goddess.getY(), goddess.getZ());
            return true;
        }
        HfNpcEntity goddess = NpcContent.NPC.get().create(level, EntitySpawnReason.EVENT);
        if (goddess == null) {
            return false;
        }
        goddess.setNpcId(HfNpcEntity.GODDESS_ID.toString());
        goddess.markTemporarySummon(fromFlower);
        goddess.setPos(x, y + 1.0D, z);
        if (level.addFreshEntity(goddess)) {
            spawnSummonEffects(level, goddess.getX(), goddess.getY(), goddess.getZ());
        }
        return false;
    }

    private static void spawnSummonEffects(ServerLevel level, double x, double y, double z) {
        level.sendParticles(ParticleTypes.ENCHANT, x, y + 0.5D, z, 16, 0.2D, 0.2D, 0.2D, 0.05D);
        GoddessContract.playGoddessSpawnSound(level, x, y, z);
    }

    @Override
    public GoddessContract.WaterOfferingResult onItemInGoddessWater(
            ServerLevel level,
            double x,
            double y,
            double z,
            @Nullable ServerPlayer thrower,
            ItemStack stack) {
        GiftSubject subject = GiftSubject.of(stack);
        if (GiftRegistry.isBlacklisted(subject)) {
            return GoddessContract.WaterOfferingResult.IGNORED;
        }
        Optional<HfNpcEntity> existingOpt = findNearbyGoddess(level, x, y, z);
        boolean alreadyGifted = thrower != null
                && PlayerRelationships.hasStatus(thrower, HfNpcEntity.GODDESS_ID, RelationStatus.GIFTED);
        WaterOfferingAction action = evaluateWaterOffering(
                false, existingOpt.isPresent(), thrower != null, alreadyGifted);
        return switch (action) {
            case SUMMON_AND_DISCARD -> {
                summonGoddess(level, x, y, z, false, false);
                yield GoddessContract.WaterOfferingResult.SUMMONED_AND_DISCARD;
            }
            case SUMMON_GIFT_AND_DISCARD -> {
                // Original BlockGoddessWater + GoddessHandler: only when absent does tossing an item
                // summon her, count as the daily gift (if eligible), and discard the entire stack.
                summonGoddess(level, x, y, z, false, false);
                Optional<HfNpcEntity> goddessOpt = findNearbyGoddess(level, x, y, z);
                var server = level.getServer();
                CalendarDate today = server != null ? WorldCalendar.get(server) : null;
                WaterGiftOutcome outcome = applyGoddessWaterGiftOn(thrower, subject, today);
                if (outcome.applied() && goddessOpt.isPresent()) {
                    HfNpcEntity goddess = goddessOpt.get();
                    GiftQuality quality = outcome.quality();
                    if (quality != null) {
                        NpcRegistry.INSTANCE.get(HfNpcEntity.GODDESS_ID).ifPresent(def -> goddess.sendChat(
                                thrower,
                                def,
                                HfNpcEntity.GODDESS_ID,
                                NpcRegistry.selectGiftDialogue(def, quality.getSerializedName()),
                                "",
                                "",
                                -1,
                                false,
                                false,
                                "",
                                "",
                                "",
                                ""));
                    }
                }
                yield GoddessContract.WaterOfferingResult.SUMMONED_GIFTED_AND_DISCARD;
            }
            case IGNORED -> GoddessContract.WaterOfferingResult.IGNORED;
        };
    }

    public static WaterGiftOutcome applyGoddessWaterGiftOn(
            IAttachmentHolder holder, GiftSubject subject, @Nullable CalendarDate today) {
        return applyGoddessWaterGiftOn(holder, subject, today, GiftRegistry.INSTANCE);
    }

    public static WaterGiftOutcome applyGoddessWaterGiftOn(
            IAttachmentHolder holder,
            GiftSubject subject,
            @Nullable CalendarDate today,
            GiftRegistry registry) {
        if (holder == null || subject == null || GiftRegistry.isBlacklisted(subject)) {
            return WaterGiftOutcome.IGNORED;
        }
        RelationshipData current = holder.getData(PlayerRelationships.RELATIONSHIPS);
        if (current.hasStatus(HfNpcEntity.GODDESS_ID, RelationStatus.GIFTED)) {
            return WaterGiftOutcome.IGNORED;
        }
        GiftQuality quality = registry.qualityFor(HfNpcEntity.GODDESS_ID, subject);
        boolean birthday = today != null && NpcBirthdays.INSTANCE.isBirthday(HfNpcEntity.GODDESS_ID, today);
        boolean christmas = today != null && RelationshipData.isChristmas(today);
        RelationshipData updated = current.giveGift(
                HfNpcEntity.GODDESS_ID, quality.points(), birthday, christmas);
        if (updated.equals(current)) {
            return WaterGiftOutcome.IGNORED;
        }
        holder.setData(PlayerRelationships.RELATIONSHIPS, updated);
        return new WaterGiftOutcome(true, quality);
    }
}
