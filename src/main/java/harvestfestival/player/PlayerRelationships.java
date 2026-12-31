package harvestfestival.player;

import harvestfestival.core.EventTrigger;
import harvestfestival.core.HfCore;
import harvestfestival.core.OwnerAttachmentSync;
import harvestfestival.calendar.CalendarDate;
import harvestfestival.calendar.NewDayEvent;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.jspecify.annotations.Nullable;

/** Persistent per-player attachment storing NPC relationship points and daily/permanent statuses. */
public final class PlayerRelationships {
    public static final int FRIEND_THRESHOLD = RelationshipData.POINTS_PER_HEART;

    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, HfCore.MOD_ID);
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
        OwnerAttachmentSync.registerForRefresh(RELATIONSHIPS);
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

    public static Optional<Identifier> getSpouseId(Player player) {
        return get(player).spouseId();
    }

    public static boolean isMarried(Player player) {
        return get(player).isMarried();
    }

    public static boolean isMarriedTo(Player player, Identifier npcId) {
        return get(player).isMarriedTo(npcId);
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
        return giveGift(player, npcId, qualityPoints, npcBirthday, false);
    }

    /** Applies an accepted gift with birthday or Christmas bonus, returning true if GIFTED was newly marked today. */
    public static boolean giveGift(
            ServerPlayer player, Identifier npcId, int qualityPoints, boolean npcBirthday, boolean christmas) {
        return giveGiftOn(player, npcId, qualityPoints, npcBirthday, christmas);
    }

    /** Proposes marriage to an NPC on the server, returning true if the player newly married them. */
    public static boolean propose(ServerPlayer player, Identifier npcId, boolean marriageCandidate) {
        return proposeOn(player, npcId, marriageCandidate);
    }

    public static void newDay(NewDayEvent event) {
        CalendarDate previous = event.getPreviousDate();
        CalendarDate current = event.getCurrentDate();
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            resetDailyOn(player, previous, current);
        }
    }

    public static boolean isFriendThresholdReached(int points) {
        return points >= FRIEND_THRESHOLD;
    }

    private static Consumer<String> defaultEventSink(IAttachmentHolder holder) {
        return event -> {
            if (holder instanceof ServerPlayer serverPlayer) {
                EventTrigger.trigger(serverPlayer, event);
            }
        };
    }

    private static void notifyFriend(
            Identifier npcId, RelationshipData updated, @Nullable Consumer<String> eventSink) {
        if (eventSink != null && isFriendThresholdReached(updated.points(npcId))) {
            eventSink.accept(EventTrigger.MAKE_FRIEND);
        }
    }

    static void setPointsOn(IAttachmentHolder holder, Identifier npcId, int points) {
        setPointsOn(holder, npcId, points, defaultEventSink(holder));
    }

    public static void setPointsOn(
            IAttachmentHolder holder, Identifier npcId, int points, @Nullable Consumer<String> eventSink) {
        RelationshipData current = holder.getData(RELATIONSHIPS);
        RelationshipData updated = current.withPoints(npcId, points);
        if (!updated.equals(current)) {
            holder.setData(RELATIONSHIPS, updated);
        }
        notifyFriend(npcId, updated, eventSink);
    }

    static void addPointsOn(IAttachmentHolder holder, Identifier npcId, int delta) {
        addPointsOn(holder, npcId, delta, defaultEventSink(holder));
    }

    public static void addPointsOn(
            IAttachmentHolder holder, Identifier npcId, int delta, @Nullable Consumer<String> eventSink) {
        RelationshipData current = holder.getData(RELATIONSHIPS);
        RelationshipData updated = current.addPoints(npcId, delta);
        if (!updated.equals(current)) {
            holder.setData(RELATIONSHIPS, updated);
        }
        notifyFriend(npcId, updated, eventSink);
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
        return talkToOn(holder, npcId, defaultEventSink(holder));
    }

    public static boolean talkToOn(
            IAttachmentHolder holder, Identifier npcId, @Nullable Consumer<String> eventSink) {
        RelationshipData current = holder.getData(RELATIONSHIPS);
        boolean newlyTalked = !current.hasStatus(npcId, RelationStatus.TALKED);
        RelationshipData updated = current.talkTo(npcId);
        if (!updated.equals(current)) {
            holder.setData(RELATIONSHIPS, updated);
        }
        notifyFriend(npcId, updated, eventSink);
        return newlyTalked;
    }

    static boolean giveGiftOn(IAttachmentHolder holder, Identifier npcId, int qualityPoints, boolean npcBirthday) {
        return giveGiftOn(holder, npcId, qualityPoints, npcBirthday, false, defaultEventSink(holder));
    }

    static boolean giveGiftOn(
            IAttachmentHolder holder, Identifier npcId, int qualityPoints, boolean npcBirthday, boolean christmas) {
        return giveGiftOn(holder, npcId, qualityPoints, npcBirthday, christmas, defaultEventSink(holder));
    }

    public static boolean giveGiftOn(
            IAttachmentHolder holder,
            Identifier npcId,
            int qualityPoints,
            boolean npcBirthday,
            boolean christmas,
            @Nullable Consumer<String> eventSink) {
        RelationshipData current = holder.getData(RELATIONSHIPS);
        boolean canGift = !current.hasStatus(npcId, RelationStatus.GIFTED);
        RelationshipData updated = current.giveGift(npcId, qualityPoints, npcBirthday, christmas);
        if (!updated.equals(current)) {
            holder.setData(RELATIONSHIPS, updated);
        }
        notifyFriend(npcId, updated, eventSink);
        return canGift && updated.hasStatus(npcId, RelationStatus.GIFTED);
    }

    static boolean proposeOn(IAttachmentHolder holder, Identifier npcId, boolean marriageCandidate) {
        RelationshipData current = holder.getData(RELATIONSHIPS);
        boolean canPropose = current.canPropose(npcId, marriageCandidate);
        RelationshipData updated = current.propose(npcId, marriageCandidate);
        if (!updated.equals(current)) {
            holder.setData(RELATIONSHIPS, updated);
        }
        return canPropose && updated.isMarriedTo(npcId);
    }

    static void resetDailyOn(IAttachmentHolder holder, CalendarDate previous, CalendarDate currentDate) {
        RelationshipData current = holder.getData(RELATIONSHIPS);
        RelationshipData updated = current.resetDaily(previous, currentDate);
        if (!updated.equals(current)) {
            holder.setData(RELATIONSHIPS, updated);
        }
    }
}
