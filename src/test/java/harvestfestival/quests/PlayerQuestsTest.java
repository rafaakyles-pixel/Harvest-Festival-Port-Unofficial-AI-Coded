package harvestfestival.quests;

import io.netty.buffer.Unpooled;
import java.nio.file.Path;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Stream;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.neoforged.neoforge.attachment.AttachmentHolder;
import net.neoforged.neoforge.attachment.AttachmentInternals;
import net.neoforged.neoforge.attachment.AttachmentType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class PlayerQuestsTest {
    private static final Identifier QUEST_A = Identifier.parse("harvestfestival:meet_jenni");
    private static final Identifier QUEST_B = Identifier.parse("harvestfestival:open_wednesdays");
    private static final Identifier QUEST_C = Identifier.parse("harvestfestival:deliver_turnips");

    @TempDir Path directory;

    @Test
    void emptyByDefaultAndAfterLoadingMissingData() {
        var holder = new SavedHolder();
        assertEquals(QuestProgressData.EMPTY, holder.getData(PlayerQuests.QUESTS));
        holder = new SavedHolder();
        holder.load(new CompoundTag());
        assertEquals(QuestProgressData.EMPTY, holder.getData(PlayerQuests.QUESTS));
        assertFalse(holder.getData(PlayerQuests.QUESTS).isActive(QUEST_A));
        assertFalse(holder.getData(PlayerQuests.QUESTS).isCompleted(QUEST_A));
    }

    @Test
    void codecAndCompressedNbtRoundTripPreservesActiveAndCompletedDisjointInvariant() throws Exception {
        var holder = new SavedHolder();
        assertTrue(PlayerQuests.startOn(holder, QUEST_C));
        assertTrue(PlayerQuests.startOn(holder, QUEST_A));
        assertTrue(PlayerQuests.completeOn(holder, QUEST_A));
        // Completing an already completed quest is a no-op; starting a completed quest is ignored.
        assertFalse(PlayerQuests.startOn(holder, QUEST_A));
        assertFalse(PlayerQuests.completeOn(holder, QUEST_A));

        SavedHolder reopened = reopen(holder);
        QuestProgressData data = reopened.getData(PlayerQuests.QUESTS);
        assertTrue(data.isActive(QUEST_C));
        assertFalse(data.isCompleted(QUEST_C));
        assertFalse(data.isActive(QUEST_A));
        assertTrue(data.isCompleted(QUEST_A));

        // Direct construction enforces active/completed disjointness.
        var normalized = new QuestProgressData(Set.of(QUEST_A, QUEST_C), Set.of(QUEST_A));
        assertEquals(Set.of(QUEST_C), normalized.active());
        assertEquals(Set.of(QUEST_A), normalized.completed());

        assertTrue(PlayerQuests.revokeOn(reopened, QUEST_C));
        assertFalse(reopened.getData(PlayerQuests.QUESTS).isActive(QUEST_C));
        assertTrue(PlayerQuests.purgeOn(reopened));
        assertEquals(QuestProgressData.EMPTY, reopened.getData(PlayerQuests.QUESTS));
        assertFalse(PlayerQuests.purgeOn(reopened));
    }

    @Test
    void holdersRemainIndependentAndCopyOnDeathUsesNeoForgeSerialization() throws Exception {
        var first = new SavedHolder();
        var second = new SavedHolder();
        PlayerQuests.startOn(first, QUEST_C);
        PlayerQuests.completeOn(first, QUEST_A);

        assertEquals(QuestProgressData.EMPTY, second.getData(PlayerQuests.QUESTS));

        var flag = AttachmentType.class.getDeclaredField("copyOnDeath");
        flag.setAccessible(true);
        assertTrue(flag.getBoolean(PlayerQuests.QUESTS.get()));
        var method = AttachmentInternals.class.getDeclaredMethod(
                "copyAttachments",
                HolderLookup.Provider.class,
                AttachmentHolder.class,
                AttachmentHolder.class,
                Predicate.class
        );
        method.setAccessible(true);
        Predicate<AttachmentType<?>> deathFilter = type -> {
            try {
                return flag.getBoolean(type);
            } catch (IllegalAccessException ex) {
                throw new AssertionError(ex);
            }
        };

        var replacement = new SavedHolder();
        method.invoke(null, HolderLookup.Provider.create(Stream.empty()), first, replacement, deathFilter);
        assertEquals(first.getData(PlayerQuests.QUESTS), replacement.getData(PlayerQuests.QUESTS));
    }

    @Test
    void streamCodecsRoundTripProgressDataAndQuestActionPayload() {
        var populated = new QuestProgressData(Set.of(QUEST_C), Set.of(QUEST_A, QUEST_B));
        var buf = Unpooled.buffer();
        try {
            for (QuestProgressData value : java.util.List.of(QuestProgressData.EMPTY, populated)) {
                QuestProgressData.STREAM_CODEC.encode(buf, value);
                assertEquals(value, QuestProgressData.STREAM_CODEC.decode(buf));
                assertFalse(buf.isReadable());
            }

            var action = new QuestActionPayload(123, QUEST_B);
            QuestActionPayload.STREAM_CODEC.encode(buf, action);
            assertEquals(action, QuestActionPayload.STREAM_CODEC.decode(buf));
            assertFalse(buf.isReadable());
        } finally {
            buf.release();
        }
    }

    private SavedHolder reopen(SavedHolder holder) throws Exception {
        var file = directory.resolve("quests.dat");
        NbtIo.writeCompressed(holder.save(), file);
        var loaded = new SavedHolder();
        loaded.load(NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap()));
        return loaded;
    }

    private static final class SavedHolder extends AttachmentHolder {
        CompoundTag save() {
            var output = TagValueOutput.createWithoutContext(ProblemReporter.DISCARDING);
            serializeAttachments(output);
            return output.buildResult();
        }

        void load(CompoundTag tag) {
            deserializeAttachments(TagValueInput.create(
                    ProblemReporter.DISCARDING,
                    HolderLookup.Provider.create(Stream.empty()),
                    tag
            ));
        }
    }
}
