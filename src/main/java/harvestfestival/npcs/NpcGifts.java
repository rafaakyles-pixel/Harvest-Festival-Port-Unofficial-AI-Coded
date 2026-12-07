package harvestfestival.npcs;

import harvestfestival.calendar.CalendarDate;
import harvestfestival.calendar.NpcBirthdays;
import harvestfestival.calendar.WorldCalendar;
import harvestfestival.player.PlayerRelationships;
import harvestfestival.player.RelationStatus;
import harvestfestival.player.RelationshipData;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;

/** Server-side validation and execution of gifting or proposing with a Blue Feather to an NPC. */
public final class NpcGifts {
    public static final String ALREADY_SPOUSE_DIALOGUE_KEY = "harvestfestival.npc.marriage.already_spouse";
    public static final String ALREADY_MARRIED_DIALOGUE_KEY = "harvestfestival.npc.marriage.already_married";
    private static final double MAX_INTERACT_DISTANCE_SQR = 64.0D;

    public record ProposalOutcome(boolean accepted, boolean consumeItem, String dialogueKey) {}

    private NpcGifts() {}

    public static ProposalOutcome resolveMarriageProposal(NpcDefinition def, RelationshipData relationships) {
        if (!def.marriageCandidate()) {
            return new ProposalOutcome(false, false, NpcRegistry.selectGiftDialogue(def, "no"));
        }
        if (relationships.isMarriedTo(def.id())) {
            return new ProposalOutcome(false, false, ALREADY_SPOUSE_DIALOGUE_KEY);
        }
        if (relationships.isMarried()) {
            return new ProposalOutcome(false, false, ALREADY_MARRIED_DIALOGUE_KEY);
        }
        if (relationships.canPropose(def.id(), true)) {
            String key = NpcRegistry.selectMarriageDialogue(def, true)
                    .orElseGet(() -> NpcRegistry.selectGiftDialogue(def, "no"));
            return new ProposalOutcome(true, true, key);
        }
        String key = NpcRegistry.selectMarriageDialogue(def, false)
                .orElseGet(() -> NpcRegistry.selectGiftDialogue(def, "no"));
        return new ProposalOutcome(false, false, key);
    }

    public static void handle(ServerPlayer player, int entityId) {
        if (player.isSpectator()) {
            return;
        }
        Entity target = player.level().getEntity(entityId);
        if (!(target instanceof HfNpcEntity npc) || !npc.isAlive()) {
            return;
        }
        if (player.distanceToSqr(npc) > MAX_INTERACT_DISTANCE_SQR) {
            return;
        }
        Identifier id = Identifier.tryParse(npc.getNpcIdString());
        if (id == null) {
            return;
        }
        var defOpt = NpcRegistry.INSTANCE.get(id);
        if (defOpt.isEmpty()) {
            return;
        }
        ItemStack held = player.getMainHandItem();
        if (held.isEmpty()) {
            return;
        }
        NpcDefinition def = defOpt.get();
        if (held.is(NpcContent.BLUE_FEATHER.get())) {
            ProposalOutcome outcome = resolveMarriageProposal(def, PlayerRelationships.get(player));
            if (outcome.accepted()) {
                boolean married = PlayerRelationships.propose(player, id, def.marriageCandidate());
                if (married && outcome.consumeItem()) {
                    held.consume(1, player);
                }
            }
            npc.sendChat(player, def, id, outcome.dialogueKey(), "", "", -1, false, false, "", "", "", "");
            return;
        }
        if (HfNpcEntity.GODDESS_ID.equals(id)) {
            return;
        }

        GiftSubject subject = GiftSubject.of(held);
        String suffix;
        if (GiftRegistry.isBlacklisted(subject)) {
            suffix = "no";
        } else if (PlayerRelationships.hasStatus(player, id, RelationStatus.GIFTED)) {
            suffix = "reject";
        } else {
            GiftQuality quality = GiftRegistry.INSTANCE.qualityFor(id, subject);
            var server = player.level().getServer();
            CalendarDate today = server != null ? WorldCalendar.get(server) : null;
            boolean birthday = today != null && NpcBirthdays.INSTANCE.isBirthday(id, today);
            boolean christmas = today != null && RelationshipData.isChristmas(today);
            PlayerRelationships.giveGift(player, id, quality.points(), birthday, christmas);
            held.consume(1, player);
            suffix = quality.getSerializedName();
        }

        npc.sendChat(player, def, id, NpcRegistry.selectGiftDialogue(def, suffix), "", "", -1, false, false, "", "", "", "");
    }
}
