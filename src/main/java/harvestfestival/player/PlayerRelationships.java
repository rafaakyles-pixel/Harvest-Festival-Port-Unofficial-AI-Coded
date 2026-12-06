package harvestfestival.player;

import harvestfestival.HarvestFestival;
import harvestfestival.calendar.CalendarDate;
import harvestfestival.calendar.NewDayEvent;
import java.util.function.Supplier;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Persistent per-player attachment storing NPC relationship points and daily/permanent statuses. */
public final class PlayerRelationships {
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, HarvestFestival.MOD_ID);
    public static final Supplier<AttachmentType<RelationshipData>> RELATIONSHIPS = ATTACHMENTS.register(
            "relationships",
            () -> AttachmentType.builder(() -> RelationshipData.EMPTY)
                    .serialize(RelationshipData.MAP_CODEC)
                    .copyOnDeath()
                    .sync(new OwnerAttachmentSync<>(RelationshipData.STREAM_CODEC))
                    .build()
    );

    private PlayerRelationships() {}

    public static void register(IEventBus modBus) {
        ATTACHMENTS.register(modBus);
    }

    /** On the client, reads the owner's server-synchronized relationship data. */
    public static RelationshipData get(Player player) {
        return player.getData(RELATIONSHIPS);
    }

    public static int getPoints(Player player, Identifier npcId) {
        return get(player).points(npcId);
    }

    public static int getHearts(Player player, Identifier npcId) {
        return get(player).hearts(npcId);
    }

    public static boolean hasStatus(Player player, Identifier npcId, RelationStatus status) {
        return get(player).hasStatus(npcId, status);
    }

    public static void setPoints(ServerPlayer player, Identifier npcId, int points) {
        setPointsOn(player, npcId, points);
    }

    public static void addPoints(ServerPlayer player, Identifier npcId, int delta) {
        addPointsOn(player, npcId, delta);
    }

    public static void clearPoints(ServerPlayer player, Identifier npcId) {
        clearPointsOn(player, npcId);
    }

    public static void clearAllPoints(ServerPlayer player) {
        clearAllPointsOn(player);
    }

    /** Records a conversation with an NPC, returning true if the daily talk bonus was awarded. */
    public static boolean talkTo(ServerPlayer player, Identifier npcId) {
        return talkToOn(player, npcId);
    }

    /** Applies an accepted gift to an NPC, returning true if GIFTED was newly marked today. */
    public static boolean giveGift(ServerPlayer player, Identifier npcId, int qualityPoints, boolean npcBirthday) {
        return giveGiftOn(player, npcId, qualityPoints, npcBirthday);
    }

    public static void newDay(NewDayEvent event) {
        CalendarDate previous = event.getPreviousDate();
        CalendarDate current = event.getCurrentDate();
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            resetDailyOn(player, previous, current);
        }
    }

    static void setPointsOn(IAttachmentHolder holder, Identifier npcId, int points) {
        RelationshipData current = holder.getData(RELATIONSHIPS);
        RelationshipData updated = current.withPoints(npcId, points);
        if (!updated.equals(current)) {
            holder.setData(RELATIONSHIPS, updated);
        }
    }

    static void addPointsOn(IAttachmentHolder holder, Identifier npcId, int delta) {
        RelationshipData current = holder.getData(RELATIONSHIPS);
        RelationshipData updated = current.addPoints(npcId, delta);
        if (!updated.equals(current)) {
            holder.setData(RELATIONSHIPS, updated);
        }
    }

    static void clearPointsOn(IAttachmentHolder holder, Identifier npcId) {
        RelationshipData current = holder.getData(RELATIONSHIPS);
        RelationshipData updated = current.clearPoints(npcId);
        if (!updated.equals(current)) {
            holder.setData(RELATIONSHIPS, updated);
        }
    }

    static void clearAllPointsOn(IAttachmentHolder holder) {
        RelationshipData current = holder.getData(RELATIONSHIPS);
        RelationshipData updated = current.clearAllPoints();
        if (!updated.equals(current)) {
            holder.setData(RELATIONSHIPS, updated);
        }
    }

    static boolean talkToOn(IAttachmentHolder holder, Identifier npcId) {
        RelationshipData current = holder.getData(RELATIONSHIPS);
        boolean newlyTalked = !current.hasStatus(npcId, RelationStatus.TALKED);
        RelationshipData updated = current.talkTo(npcId);
        if (!updated.equals(current)) {
            holder.setData(RELATIONSHIPS, updated);
        }
        return newlyTalked;
    }

    static boolean giveGiftOn(IAttachmentHolder holder, Identifier npcId, int qualityPoints, boolean npcBirthday) {
        RelationshipData current = holder.getData(RELATIONSHIPS);
        boolean canGift = !current.hasStatus(npcId, RelationStatus.GIFTED);
        RelationshipData updated = current.giveGift(npcId, qualityPoints, npcBirthday);
        if (!updated.equals(current)) {
            holder.setData(RELATIONSHIPS, updated);
        }
        return canGift && updated.hasStatus(npcId, RelationStatus.GIFTED);
    }

    static void resetDailyOn(IAttachmentHolder holder, CalendarDate previous, CalendarDate currentDate) {
        RelationshipData current = holder.getData(RELATIONSHIPS);
        RelationshipData updated = current.resetDaily(previous, currentDate);
        if (!updated.equals(current)) {
            holder.setData(RELATIONSHIPS, updated);
        }
    }
}
