package harvestfestival.core;

import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.neoforged.neoforge.attachment.AttachmentHolder;
import net.neoforged.neoforge.attachment.AttachmentType;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HfCoreTest {
    @Test void modIdMatchesCanonicalNamespace() {
        assertEquals("harvestfestival", HfCore.MOD_ID);
    }

    @Test void ownerSyncSuppressesInitialWriteAndRoundTripsFilteredUpdates() {
        var sync = new OwnerAttachmentSync<>(ByteBufCodecs.VAR_LONG);
        var holder = new AttachmentHolder() {};
        assertFalse(sync.sendToPlayer(holder, null));

        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        try {
            buffer.writeBoolean(true);
            int beforeInitial = buffer.writerIndex();
            sync.write(buffer, 42L, true);
            assertEquals(beforeInitial, buffer.writerIndex());

            buffer.clear();
            sync.write(buffer, 987654321L, false);
            assertEquals(987654321L, sync.read(holder, buffer, null));
            assertFalse(buffer.isReadable());
        } finally {
            buffer.release();
        }
    }

    @Test void refreshRegistrationIsIdempotentAndRejectsNull() {
        Supplier<AttachmentType<Long>> sample = () -> AttachmentType.builder(() -> 0L).build();
        Supplier<AttachmentType<Long>> unregistered = () -> AttachmentType.builder(() -> 1L).build();

        assertThrows(NullPointerException.class, () -> OwnerAttachmentSync.registerForRefresh(null));
        assertThrows(NullPointerException.class, () -> OwnerAttachmentSync.isRegisteredForRefresh(null));

        OwnerAttachmentSync.registerForRefresh(sample);
        OwnerAttachmentSync.registerForRefresh(sample);

        assertTrue(OwnerAttachmentSync.isRegisteredForRefresh(sample));
        assertFalse(OwnerAttachmentSync.isRegisteredForRefresh(unregistered));

        List<Supplier<? extends AttachmentType<?>>> visited = new ArrayList<>();
        OwnerAttachmentSync.syncAll(visited::add);
        long occurrences = visited.stream().filter(s -> s == sample).count();
        assertEquals(1L, occurrences);

        assertDoesNotThrow(() -> OwnerAttachmentSync.register());
        assertDoesNotThrow(() -> OwnerAttachmentSync.register());
    }
}
