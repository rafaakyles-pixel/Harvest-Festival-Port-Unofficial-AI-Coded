package harvestfestival.npcs;

import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import javax.imageio.ImageIO;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraft.world.level.storage.TagValueInput;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NpcContentTest {
    @Test void spawnPacketPreservesIdentityUuidAndPositionForEachObserver() {
        var registries = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        var uuid = java.util.UUID.randomUUID();
        var packet = new net.minecraft.network.protocol.game.ClientboundAddEntityPacket(
                24, uuid, 12.5, 70, -4.5, 0, 90, NpcContent.JAMIE.get(), 0,
                net.minecraft.world.phys.Vec3.ZERO, 90);
        for (int observer = 0; observer < 2; observer++) {
            var buffer = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), registries,
                    net.neoforged.neoforge.network.connection.ConnectionType.NEOFORGE);
            try {
                var codec = net.minecraft.network.protocol.game.ClientboundAddEntityPacket.STREAM_CODEC;
                codec.encode(buffer, packet);
                var decoded = codec.decode(buffer);
                assertSame(NpcContent.JAMIE.get(), decoded.getType());
                assertEquals(uuid, decoded.getUUID());
                assertEquals(24, decoded.getId());
                assertEquals(12.5, decoded.getX());
                assertEquals(70, decoded.getY());
                assertEquals(-4.5, decoded.getZ());
                assertEquals(0, buffer.readableBytes());
            } finally {
                buffer.release();
            }
        }
    }

    @Test void registeredTypeIsSerializableSummonableAndHasAttributes() {
        var jamie = NpcContent.JAMIE.get();
        assertEquals(Identifier.fromNamespaceAndPath("harvestfestival", "jamie"), EntityType.getKey(jamie));
        assertTrue(jamie.canSerialize());
        assertTrue(jamie.canSummon());
        assertTrue(DefaultAttributes.hasSupplier(jamie));
        assertEquals(0.6F, jamie.getDimensions().width());
        assertEquals(1.6F, jamie.getDimensions().height());
        assertEquals(5, jamie.clientTrackingRange());
        assertEquals(3, jamie.updateInterval());
    }

    @Test void savedIdentityUsesTheRealRegistryCodecAndRejectsUnknownOrMissingIds() {
        var registries = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        var tag = new CompoundTag();
        tag.put("id", EntityType.CODEC.encodeStart(NbtOps.INSTANCE, NpcContent.JAMIE.get()).getOrThrow());
        assertSame(NpcContent.JAMIE.get(), EntityType.by(
                TagValueInput.create(ProblemReporter.DISCARDING, registries, tag)).orElseThrow());
        for (String invalid : new String[]{"harvestfestival:missing_npc", "INVALID ID"}) {
            tag.putString("id", invalid);
            assertTrue(EntityType.by(TagValueInput.create(ProblemReporter.DISCARDING, registries, tag)).isEmpty());
        }
        tag.remove("id");
        assertTrue(EntityType.by(TagValueInput.create(ProblemReporter.DISCARDING, registries, tag)).isEmpty());
    }

    @Test void bundledSkinIsOriginalAndNamesExistInBothLanguages() throws Exception {
        byte[] skin;
        try (var stream = getClass().getResourceAsStream("/assets/harvestfestival/textures/entity/jamie.png")) {
            assertNotNull(stream);
            skin = stream.readAllBytes();
        }
        assertEquals("f01c5119e3e66cae3f64c35bac93719d4d5dafb0a8d97b40c3b3445c8892f841",
                HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(skin)));
        var image = ImageIO.read(new java.io.ByteArrayInputStream(skin));
        assertEquals(64, image.getWidth());
        assertEquals(64, image.getHeight());
        for (String language : new String[]{"en_us", "pt_br"}) {
            try (var stream = getClass().getResourceAsStream("/assets/harvestfestival/lang/" + language + ".json")) {
                assertNotNull(stream);
                var json = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
                assertEquals("Mayor Jeimmi",
                        json.get("entity.harvestfestival.jamie").getAsString());
            }
        }
    }
}
