package harvestfestival.player;

import harvestfestival.economy.PlayerGold;
import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Predicate;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelData;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.neoforged.neoforge.attachment.AttachmentHolder;
import net.neoforged.neoforge.attachment.AttachmentInternals;
import net.neoforged.neoforge.attachment.AttachmentType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class PlayerBedMemoryTest {
    private static final ResourceKey<Level> OTHER = ResourceKey.create(net.minecraft.core.registries.Registries.DIMENSION,
            Identifier.parse("test:unavailable"));
    private static final BlockPos BED = new BlockPos(12, 70, -34);
    @TempDir Path directory;

    @Test void oldSaveDoesNotImportRespawnOrLoseOtherAttachments() throws Exception {
        var holder = new SavedHolder();
        holder.setData(PlayerGold.GOLD, 123L);
        var tag = new CompoundTag();
        tag.put("neoforge:attachments", holder.save());
        tag.put("respawn", ServerPlayer.RespawnConfig.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE,
                config(Level.OVERWORLD, BED)).getOrThrow());
        var loaded = new SavedHolder();
        loaded.load(tag.getCompoundOrEmpty("neoforge:attachments"));
        assertTrue(loaded.getData(PlayerBedMemory.BEDS).isEmpty());
        assertEquals(123L, loaded.getData(PlayerGold.GOLD));
        assertEquals(config(Level.OVERWORLD, BED), ServerPlayer.RespawnConfig.CODEC
                .parse(net.minecraft.nbt.NbtOps.INSTANCE, tag.get("respawn")).getOrThrow());
        assertTrue(reopen(loaded).getData(PlayerBedMemory.BEDS).isEmpty());
    }

    @Test void replacingOneDimensionPreservesOthersAndPlayerIsolation() {
        var first = new SavedHolder();
        var second = new SavedHolder();
        PlayerBedMemory.rememberOn(first, Level.OVERWORLD, BED);
        PlayerBedMemory.rememberOn(first, OTHER, BED.above());
        PlayerBedMemory.rememberOn(first, OTHER, BED.below());
        assertEquals(Map.of(Level.OVERWORLD, BED, OTHER, BED.below()), first.getData(PlayerBedMemory.BEDS));
        assertTrue(second.getData(PlayerBedMemory.BEDS).isEmpty());
        PlayerBedMemory.rememberOn(second, Level.OVERWORLD, BlockPos.ZERO);
        assertEquals(BED, first.getData(PlayerBedMemory.BEDS).get(Level.OVERWORLD));
    }

    @Test void immutablePositionsAndSnapshotsCannotBeChangedByCallers() {
        var holder = new SavedHolder();
        var mutable = new BlockPos.MutableBlockPos(12, 70, -34);
        PlayerBedMemory.rememberOn(holder, Level.OVERWORLD, mutable);
        var snapshot = holder.getData(PlayerBedMemory.BEDS);
        mutable.set(0, 0, 0);
        PlayerBedMemory.rememberOn(holder, OTHER, BlockPos.ZERO);
        assertEquals(Map.of(Level.OVERWORLD, BED), snapshot);
        assertThrows(UnsupportedOperationException.class, () -> snapshot.clear());
    }

    @Test void allDimensionsIncludingUnavailableSurviveCompressedSaveAndReload() throws Exception {
        var holder = new SavedHolder();
        PlayerBedMemory.rememberOn(holder, Level.OVERWORLD, BED);
        PlayerBedMemory.rememberOn(holder, OTHER, BED.above());
        var loaded = reopen(holder);
        assertEquals(holder.getData(PlayerBedMemory.BEDS), loaded.getData(PlayerBedMemory.BEDS));
        PlayerBedMemory.rememberOn(loaded, Level.OVERWORLD, BED.below());
        assertEquals(BED.above(), reopen(loaded).getData(PlayerBedMemory.BEDS).get(OTHER));
    }

    @Test void storedCoordinatesDoNotConsultBedStateOrFallback() {
        var holder = new SavedHolder();
        PlayerBedMemory.rememberOn(holder, Level.OVERWORLD, BED);
        assertEquals(BED, PlayerBedMemory.destination(holder, Level.OVERWORLD, () -> {
            fail("Stored coordinates must bypass fallback, even after bed destruction"); return null;
        }));
        assertEquals(BlockPos.ZERO, PlayerBedMemory.destination(holder, OTHER, () -> BlockPos.ZERO));
        assertEquals(Map.of(Level.OVERWORLD, BED), holder.getData(PlayerBedMemory.BEDS));
    }

    @Test void acceptedBedDefinitionIsCapturedEvenWhenSameCoordinatesAreRedefined() {
        var holder = new SavedHolder();
        var requested = config(Level.OVERWORLD, BED);
        var actual = new AtomicReference<>(config(Level.OVERWORLD, BED));
        PlayerBedMemory.capture(holder, requested, true, () -> actual.set(requested), actual::get);
        assertEquals(BED, holder.getData(PlayerBedMemory.BEDS).get(Level.OVERWORLD));
    }

    @Test void canceledDefinitionWithEqualCoordinatesDoesNotCreateMemory() {
        var holder = new SavedHolder();
        var requested = config(Level.OVERWORLD, BED);
        var previous = config(Level.OVERWORLD, BED);
        PlayerBedMemory.capture(holder, requested, true, () -> {}, () -> previous);
        assertTrue(holder.getData(PlayerBedMemory.BEDS).isEmpty());
        PlayerBedMemory.rememberOn(holder, Level.OVERWORLD, BED.below());
        PlayerBedMemory.capture(holder, requested, true, () -> {}, () -> previous);
        assertEquals(BED.below(), holder.getData(PlayerBedMemory.BEDS).get(Level.OVERWORLD));
    }

    @Test void nonBedAndFailedDefinitionsDoNotChangeMemory() {
        var holder = new SavedHolder();
        var requested = config(Level.OVERWORLD, BED);
        PlayerBedMemory.capture(holder, requested, false, () -> {}, () -> requested);
        assertTrue(holder.getData(PlayerBedMemory.BEDS).isEmpty());
        assertThrows(IllegalStateException.class, () -> PlayerBedMemory.capture(holder, requested, true,
                () -> { throw new IllegalStateException(); }, () -> requested));
        assertTrue(holder.getData(PlayerBedMemory.BEDS).isEmpty());
    }

    @Test void deathCopyUsesNeoForgeFlagAndPreservesIndependentSnapshots() throws Exception {
        var flag = AttachmentType.class.getDeclaredField("copyOnDeath");
        flag.setAccessible(true);
        assertTrue(flag.getBoolean(PlayerBedMemory.BEDS.get()));
        var method = AttachmentInternals.class.getDeclaredMethod("copyAttachments", HolderLookup.Provider.class,
                AttachmentHolder.class, AttachmentHolder.class, Predicate.class);
        method.setAccessible(true);
        Predicate<AttachmentType<?>> filter = type -> {
            try { return flag.getBoolean(type); }
            catch (IllegalAccessException ex) { throw new AssertionError(ex); }
        };
        var original = new SavedHolder();
        PlayerBedMemory.rememberOn(original, Level.OVERWORLD, BED);
        PlayerBedMemory.rememberOn(original, OTHER, BED.above());
        var replacement = new SavedHolder();
        method.invoke(null, HolderLookup.Provider.create(Stream.empty()), original, replacement, filter);
        assertEquals(original.getData(PlayerBedMemory.BEDS), replacement.getData(PlayerBedMemory.BEDS));
        PlayerBedMemory.rememberOn(replacement, OTHER, BlockPos.ZERO);
        assertEquals(BED.above(), original.getData(PlayerBedMemory.BEDS).get(OTHER));
    }

    @Test void bedCaptureMixinAppliesToExactServerPlayerClass() {
        assertTrue(Stream.of(ServerPlayer.class.getDeclaredMethods())
                .anyMatch(method -> method.getName().contains("harvestfestival$rememberBed")));
    }

    private static ServerPlayer.RespawnConfig config(ResourceKey<Level> dimension, BlockPos pos) {
        return new ServerPlayer.RespawnConfig(LevelData.RespawnData.of(dimension, pos, 0, 0), false);
    }

    private SavedHolder reopen(SavedHolder holder) throws Exception {
        var file = directory.resolve("beds.dat");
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
            deserializeAttachments(TagValueInput.create(ProblemReporter.DISCARDING,
                    HolderLookup.Provider.create(Stream.empty()), tag));
        }
    }
}
