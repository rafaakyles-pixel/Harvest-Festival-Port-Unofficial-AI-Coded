package harvestfestival.npcs;

import harvestfestival.calendar.NpcBirthdays;
import harvestfestival.calendar.WorldCalendar;
import harvestfestival.player.PlayerRelationships;
import harvestfestival.player.RelationStatus;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;

/** Server-side validation and execution of gifting an item to an NPC. */
public final class NpcGifts {
    private static final double MAX_INTERACT_DISTANCE_SQR = 64.0D;

    private NpcGifts() {}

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
        if (id == null || HfNpcEntity.GODDESS_ID.equals(id)) {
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

        GiftSubject subject = GiftSubject.of(held);
        String suffix;
        if (GiftRegistry.isBlacklisted(subject)) {
            suffix = "no";
        } else if (PlayerRelationships.hasStatus(player, id, RelationStatus.GIFTED)) {
            suffix = "reject";
        } else {
            GiftQuality quality = GiftRegistry.INSTANCE.qualityFor(id, subject);
            var server = player.level().getServer();
            boolean birthday = server != null
                    && NpcBirthdays.INSTANCE.isBirthday(id, WorldCalendar.get(server));
            PlayerRelationships.giveGift(player, id, quality.points(), birthday);
            held.consume(1, player);
            suffix = quality.getSerializedName();
        }

        NpcDefinition def = defOpt.get();
        npc.sendChat(player, def, id, NpcRegistry.selectGiftDialogue(def, suffix), "", "", -1, false, false, "", "", "", "");
    }
}
