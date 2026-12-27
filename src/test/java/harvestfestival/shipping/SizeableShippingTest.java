package harvestfestival.shipping;

import com.mojang.serialization.JsonOps;
import harvestfestival.animals.AnimalContent;
import harvestfestival.animals.AnimalEvents;
import harvestfestival.animals.AnimalSpecies;
import harvestfestival.animals.SizeableProductItem;
import harvestfestival.core.SizeableSize;
import harvestfestival.crops.CropTestSupport;
import harvestfestival.economy.PlayerGold;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.NonNullList;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.attachment.AttachmentHolder;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class SizeableShippingTest {
    @TempDir Path directory;

    private static final class Holder extends AttachmentHolder {}

    @Test
    void sizedShippingPricesSyncAndMorningSummaryPayExactPerSizeValues() throws Exception {
        CropTestSupport.bindItems();
        List<String> files = List.of(
                "harvestfestival/shipping_prices/items/harvestfestival/egg.json",
                "harvestfestival/shipping_prices/items/harvestfestival/milk.json",
                "harvestfestival/shipping_prices/items/harvestfestival/wool.json",
                "harvestfestival/shipping_prices/items/minecraft/feather.json",
                "harvestfestival/shipping_prices/items/minecraft/leather.json");
        for (String file : files) {
            Path target = directory.resolve("data/" + file);
            Files.createDirectories(target.getParent());
            try (var in = SizeableShippingTest.class.getResourceAsStream("/data/" + file)) {
                assertNotNull(in, "Missing resource: " + file);
                Files.copy(in, target);
            }
        }

        try (var manager = CropTestSupport.manager(directory)) {
            ShippingPrices prices = new ShippingPrices();
            prices.apply(prices.prepare(manager, null), manager, null);

            // Eggs: 50 / 60 / 80
            assertEquals(50L, prices.price(SizeableProductItem.createStack(AnimalContent.EGG.get(), SizeableSize.SMALL, 1)));
            assertEquals(60L, prices.price(SizeableProductItem.createStack(AnimalContent.EGG.get(), SizeableSize.MEDIUM, 1)));
            assertEquals(80L, prices.price(SizeableProductItem.createStack(AnimalContent.EGG.get(), SizeableSize.LARGE, 1)));

            // Milk: 100 / 150 / 200
            assertEquals(100L, prices.price(SizeableProductItem.createStack(AnimalContent.MILK.get(), SizeableSize.SMALL, 1)));
            assertEquals(150L, prices.price(SizeableProductItem.createStack(AnimalContent.MILK.get(), SizeableSize.MEDIUM, 1)));
            assertEquals(200L, prices.price(SizeableProductItem.createStack(AnimalContent.MILK.get(), SizeableSize.LARGE, 1)));

            // Wool: 500 / 750 / 1000
            assertEquals(500L, prices.price(SizeableProductItem.createStack(AnimalContent.WOOL.get(), SizeableSize.SMALL, 1)));
            assertEquals(750L, prices.price(SizeableProductItem.createStack(AnimalContent.WOOL.get(), SizeableSize.MEDIUM, 1)));
            assertEquals(1000L, prices.price(SizeableProductItem.createStack(AnimalContent.WOOL.get(), SizeableSize.LARGE, 1)));

            // Vanilla feather & leather: 30 / 80
            assertEquals(30L, prices.price(new ItemStack(Items.FEATHER)));
            assertEquals(80L, prices.price(new ItemStack(Items.LEATHER)));

            // sizedPriceOf returns SizedPrice for egg/milk/wool and empty for feather
            assertEquals(Optional.of(new SizedPrice(50L, 60L, 80L)),
                    prices.sizedPriceOf(new ItemStack(AnimalContent.EGG.get())));
            assertEquals(Optional.empty(), prices.sizedPriceOf(new ItemStack(Items.FEATHER)));

            // ShippingPriceSync snapshot round-trip + clientPrice resolution
            ShippingPriceSync.Snapshot snapshot = new ShippingPriceSync.Snapshot(
                    Map.of(Identifier.parse("harvestfestival:egg"), 50L),
                    Map.of(Identifier.parse("harvestfestival:egg"), new SizedPrice(50L, 60L, 80L)));
            var json = ShippingPriceSync.Snapshot.CODEC.encodeStart(JsonOps.INSTANCE, snapshot).getOrThrow();
            var decoded = ShippingPriceSync.Snapshot.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
            assertEquals(snapshot, decoded);
            try {
                ShippingPriceSync.setClientForTests(decoded.prices());
                ShippingPriceSync.setClientSizedForTests(decoded.sizedPrices());
                assertEquals(50L, ShippingPriceSync.clientPrice(SizeableProductItem.createStack(AnimalContent.EGG.get(), SizeableSize.SMALL, 1)));
                assertEquals(60L, ShippingPriceSync.clientPrice(SizeableProductItem.createStack(AnimalContent.EGG.get(), SizeableSize.MEDIUM, 1)));
                assertEquals(80L, ShippingPriceSync.clientPrice(SizeableProductItem.createStack(AnimalContent.EGG.get(), SizeableSize.LARGE, 1)));
            } finally {
                ShippingPriceSync.clearClient();
            }

            // Deposit S + M + L egg and verify distinct summary entries + exact total gold (190G)
            Holder player = new Holder();
            assertTrue(PlayerShipping.depositInto(player, SizeableProductItem.createStack(AnimalContent.EGG.get(), SizeableSize.SMALL, 1), prices));
            assertTrue(PlayerShipping.depositInto(player, SizeableProductItem.createStack(AnimalContent.EGG.get(), SizeableSize.MEDIUM, 1), prices));
            assertTrue(PlayerShipping.depositInto(player, SizeableProductItem.createStack(AnimalContent.EGG.get(), SizeableSize.LARGE, 1), prices));

            MorningShippingSummaryPayload summary = PlayerShipping.pay(player).orElseThrow();
            assertEquals(190L, summary.totalGold());
            assertEquals(190L, player.getData(PlayerGold.GOLD.get()));
            assertEquals(3, summary.items().size());
            assertEquals(Optional.of(SizeableSize.SMALL), summary.items().get(0).size());
            assertEquals(Optional.of(SizeableSize.MEDIUM), summary.items().get(1).size());
            assertEquals(Optional.of(SizeableSize.LARGE), summary.items().get(2).size());

            // StreamCodec round-trip with Optional<SizeableSize>
            ByteBuf buf = Unpooled.buffer();
            try {
                MorningShippingSummaryPayload.STREAM_CODEC.encode(buf, summary);
                assertEquals(summary, MorningShippingSummaryPayload.STREAM_CODEC.decode(buf));
                assertEquals(0, buf.readableBytes());
            } finally {
                buf.release();
            }

            // Basket auto-store keeps S/M/L and EGG_RELATIONSHIP in separate slots and pays exact per-size values
            ItemStack basket = new ItemStack(ShippingContent.BASKET_ITEM.get());
            ItemStack eggSmall = SizeableProductItem.createStack(AnimalContent.EGG.get(), SizeableSize.SMALL, 1);
            ItemStack eggSmallRel = SizeableProductItem.createStack(AnimalContent.EGG.get(), SizeableSize.SMALL, 1);
            eggSmallRel.set(AnimalContent.EGG_RELATIONSHIP.get(), 5000);
            ItemStack eggMed = SizeableProductItem.createStack(AnimalContent.EGG.get(), SizeableSize.MEDIUM, 1);
            ItemStack eggLarge = SizeableProductItem.createStack(AnimalContent.EGG.get(), SizeableSize.LARGE, 1);
            ItemStack milkSmall = SizeableProductItem.createStack(AnimalContent.MILK.get(), SizeableSize.SMALL, 1);
            ItemStack milkMed = SizeableProductItem.createStack(AnimalContent.MILK.get(), SizeableSize.MEDIUM, 1);
            ItemStack milkLarge = SizeableProductItem.createStack(AnimalContent.MILK.get(), SizeableSize.LARGE, 1);
            ItemStack woolSmall = SizeableProductItem.createStack(AnimalContent.WOOL.get(), SizeableSize.SMALL, 1);
            ItemStack woolMed = SizeableProductItem.createStack(AnimalContent.WOOL.get(), SizeableSize.MEDIUM, 1);
            ItemStack woolLarge = SizeableProductItem.createStack(AnimalContent.WOOL.get(), SizeableSize.LARGE, 1);

            for (ItemStack s : List.of(
                    eggSmall, eggSmallRel, eggMed, eggLarge,
                    milkSmall, milkMed, milkLarge,
                    woolSmall, woolMed, woolLarge)) {
                assertTrue(BasketInventory.insertIntoItem(basket, s, prices).isEmpty());
            }
            BasketInventory.Summary basketSummary = BasketInventory.summarizeItem(basket);
            assertEquals(10, basketSummary.occupiedSlots());
            assertEquals(10, basketSummary.totalItems());

            Holder basketOwner = new Holder();
            BasketInventory.ShipResult shipResult = BasketInventory.shipAllFromItem(basket, basketOwner, prices);
            assertEquals(10, shipResult.itemCount());
            // (50 + 50 + 60 + 80) + (100 + 150 + 200) + (500 + 750 + 1000) = 240 + 450 + 2250 = 2940
            assertEquals(2940L, shipResult.totalGold());
            assertEquals(0, BasketInventory.summarizeItem(basket).occupiedSlots());

            // Also verify inserting into list preserves egg relationship component
            NonNullList<ItemStack> slots = NonNullList.withSize(BasketInventory.SIZE, ItemStack.EMPTY);
            assertTrue(BasketInventory.insertIntoList(slots, eggSmallRel, prices).isEmpty());
            assertEquals(5000, slots.getFirst().get(AnimalContent.EGG_RELATIONSHIP.get()));

            // Verify careNotesFor mappings for all 3 species
            assertEquals(
                    List.of(AnimalEvents.CARE_COWS_NOTE, AnimalEvents.CARE_HAPPINESS_NOTE, AnimalEvents.CARE_STRESS_NOTE),
                    AnimalEvents.careNotesFor(AnimalSpecies.COW));
            assertEquals(
                    List.of(AnimalEvents.CARE_SHEEP_NOTE, AnimalEvents.CARE_HAPPINESS_NOTE, AnimalEvents.CARE_STRESS_NOTE),
                    AnimalEvents.careNotesFor(AnimalSpecies.SHEEP));
            assertEquals(
                    List.of(AnimalEvents.CARE_CHICKENS_NOTE, AnimalEvents.CARE_HAPPINESS_NOTE, AnimalEvents.CARE_STRESS_NOTE),
                    AnimalEvents.careNotesFor(AnimalSpecies.CHICKEN));
        }
    }
}
