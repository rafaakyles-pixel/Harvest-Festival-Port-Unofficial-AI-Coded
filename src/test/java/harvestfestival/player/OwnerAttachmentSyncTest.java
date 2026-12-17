package harvestfestival.player;

import harvestfestival.calendar.BirthdayDate;
import harvestfestival.calendar.Season;
import harvestfestival.core.OwnerAttachmentSync;
import harvestfestival.economy.PlayerGold;
import harvestfestival.quests.PlayerQuests;
import harvestfestival.quests.QuestProgressData;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.attachment.AttachmentHolder;
import net.neoforged.neoforge.attachment.AttachmentSyncHandler;
import net.neoforged.neoforge.attachment.AttachmentType;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class OwnerAttachmentSyncTest {
    @Test void goldNeverEntersUnfilteredInitialPacketButUpdatesRemainComplete() throws Exception {
        verify(PlayerGold.GOLD.get(), List.of(100L, -1L, Long.MAX_VALUE, 0L));
    }

    @Test void birthdayNeverEntersUnfilteredInitialPacketAndClearIsEncoded() throws Exception {
        verify(PlayerBirthday.BIRTHDAY.get(), List.of(
                Optional.of(new BirthdayDate(Season.WINTER, 20)), Optional.empty()));
    }

    @Test void relationshipsNeverEntersUnfilteredInitialPacketButUpdatesRemainComplete() throws Exception {
        Identifier npc = Identifier.parse("harvestfestival:tiberius");
        verify(PlayerRelationships.RELATIONSHIPS.get(), List.of(
                RelationshipData.EMPTY,
                new RelationshipData(
                        Map.of(npc, 12_500),
                        Map.of(npc, Set.of(RelationStatus.MET, RelationStatus.TALKED))
                )
        ));
    }

    @Test void questsNeverEntersUnfilteredInitialPacketButUpdatesRemainComplete() throws Exception {
        Identifier activeQuest = Identifier.parse("harvestfestival:deliver_turnips");
        Identifier completedQuest = Identifier.parse("harvestfestival:meet_jenni");
        verify(PlayerQuests.QUESTS.get(), List.of(
                QuestProgressData.EMPTY,
                new QuestProgressData(Set.of(activeQuest), Set.of(completedQuest))
        ));
    }

    @Test void trackingNeverEntersUnfilteredInitialPacketButUpdatesRemainComplete() throws Exception {
        Identifier turnip = Identifier.parse("harvestfestival:turnip");
        Identifier apple = Identifier.parse("minecraft:apple");
        Identifier farmingNote = Identifier.parse("harvestfestival:farming");
        Identifier shopsNote = Identifier.parse("harvestfestival:shops");
        verify(PlayerTracking.TRACKING.get(), List.of(
                TrackingData.EMPTY,
                new TrackingData(
                        Set.of(turnip, apple),
                        Map.of(turnip, 12L),
                        Set.of(farmingNote, shopsNote),
                        Set.of(farmingNote))
        ));
    }

    @Test void allFiveOwnerSyncedAttachmentsAreRegisteredForLifecycleRefresh() {
        assertTrue(OwnerAttachmentSync.isRegisteredForRefresh(PlayerGold.GOLD));
        assertTrue(OwnerAttachmentSync.isRegisteredForRefresh(PlayerBirthday.BIRTHDAY));
        assertTrue(OwnerAttachmentSync.isRegisteredForRefresh(PlayerRelationships.RELATIONSHIPS));
        assertTrue(OwnerAttachmentSync.isRegisteredForRefresh(PlayerQuests.QUESTS));
        assertTrue(OwnerAttachmentSync.isRegisteredForRefresh(PlayerTracking.TRACKING));
    }

    private static <T> void verify(AttachmentType<T> type, List<T> values) throws Exception {
        // Inspect the registered handler, not a separately constructed test substitute.
        var field = AttachmentType.class.getDeclaredField("syncHandler");
        field.setAccessible(true);
        @SuppressWarnings("unchecked")
        var handler = (AttachmentSyncHandler<T>) field.get(type);
        var holder = new AttachmentHolder() {};
        assertFalse(handler.sendToPlayer(holder, null));
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        try {
            for (T value : values) {
                // NeoForge omits this attachment when initial write adds no bytes.
                buffer.writeBoolean(true);
                int start = buffer.writerIndex();
                handler.write(buffer, value, true);
                assertEquals(start, buffer.writerIndex());
                buffer.clear();
                handler.write(buffer, value, false);
                assertEquals(value, handler.read(holder, buffer, null));
                assertFalse(buffer.isReadable());
                buffer.clear();
            }
        } finally { buffer.release(); }
    }
}
