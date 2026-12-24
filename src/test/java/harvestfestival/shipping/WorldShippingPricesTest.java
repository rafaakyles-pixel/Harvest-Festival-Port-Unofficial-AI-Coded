package harvestfestival.shipping;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.attachment.AttachmentHolder;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WorldShippingPricesTest {
    private static final Identifier COAL_ID = Identifier.withDefaultNamespace("coal");
    private static final Identifier STICK_ID = Identifier.withDefaultNamespace("stick");

    @BeforeAll
    static void bindItemComponents() {
        for (Item item : List.of(Items.COAL, Items.STICK)) {
            item.builtInRegistryHolder().bindComponents(
                    DataComponentMap.builder().set(DataComponents.MAX_STACK_SIZE, 64).build());
        }
    }

    @Test
    void codecRoundTripAndOverrideSyncAffectShippingValueAndDeposit() {
        ShippingPrices.clearWorldOverrides();
        try {
            WorldShippingPrices data = new WorldShippingPrices();
            assertEquals(0L, data.getPrice(COAL_ID));
            assertThrows(IllegalArgumentException.class, () -> data.setPrice(COAL_ID, 0L));

            data.setPrice(COAL_ID, 75L);
            data.setPrice(STICK_ID, 10L);
            assertEquals(75L, data.getPrice(COAL_ID));
            assertEquals(75L, ShippingPrices.INSTANCE.price(new ItemStack(Items.COAL)));
            assertEquals(75L, ShippingValueService.get().getSellValue(new ItemStack(Items.COAL)));

            // Newly priced item is accepted by shipping box deposit
            var holder = new AttachmentHolder() {};
            ItemStack coal = new ItemStack(Items.COAL, 2);
            assertTrue(PlayerShipping.depositInto(holder, coal));
            assertEquals(1, coal.getCount());

            // Codec NBT round-trip preserves entries
            Tag encoded = WorldShippingPrices.CODEC.encodeStart(NbtOps.INSTANCE, data).getOrThrow();
            WorldShippingPrices decoded = WorldShippingPrices.CODEC.parse(NbtOps.INSTANCE, encoded).getOrThrow();
            assertEquals(Map.of(COAL_ID, 75L, STICK_ID, 10L), decoded.all());

            // Removing override clears ShippingPrices and stops acceptance
            assertTrue(data.removePrice(COAL_ID));
            assertFalse(data.removePrice(COAL_ID));
            assertEquals(0L, data.getPrice(COAL_ID));
            assertEquals(0L, ShippingPrices.INSTANCE.price(new ItemStack(Items.COAL)));
            assertFalse(PlayerShipping.depositInto(holder, new ItemStack(Items.COAL, 1)));
        } finally {
            ShippingPrices.clearWorldOverrides();
        }
    }

    @Test
    void shippingCommandTranslationsExistInBothLanguages() throws Exception {
        List<String> keys = List.of(
                "commands.harvestfestival.shipping.unknown_item",
                "commands.harvestfestival.shipping.set",
                "commands.harvestfestival.shipping.not_set",
                "commands.harvestfestival.shipping.remove",
                "commands.harvestfestival.shipping.list_empty",
                "commands.harvestfestival.shipping.list_header",
                "commands.harvestfestival.shipping.list_entry"
        );
        for (String langPath : List.of("assets/harvestfestival/lang/en_us.json", "assets/harvestfestival/lang/pt_br.json")) {
            JsonObject lang;
            try (var stream = WorldShippingPricesTest.class.getClassLoader().getResourceAsStream(langPath)) {
                assertNotNull(stream, "Missing resource: " + langPath);
                lang = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
            }
            for (String key : keys) {
                assertTrue(lang.has(key), "Missing translation key " + key + " in " + langPath);
                assertFalse(lang.get(key).getAsString().isBlank(), "Blank translation key " + key + " in " + langPath);
            }
        }
    }

    @Test
    void registersShippingCommandTreeRequiringGamemasters() {
        var dispatcher = new com.mojang.brigadier.CommandDispatcher<net.minecraft.commands.CommandSourceStack>();
        dispatcher.register(ShippingCommands.buildCommand());

        var hfNode = dispatcher.getRoot().getChild("hf");
        assertNotNull(hfNode);
        var shippingNode = hfNode.getChild("shipping");
        assertNotNull(shippingNode);
        assertNotNull(shippingNode.getChild("set").getChild("item").getChild("value").getCommand());
        assertNotNull(shippingNode.getChild("remove").getChild("item").getCommand());
        assertNotNull(shippingNode.getChild("list").getCommand());
        assertThrows(NullPointerException.class, () -> shippingNode.getRequirement().test(null));
    }
}
