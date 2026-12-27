package harvestfestival.shipping;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import harvestfestival.core.BasketContract;
import harvestfestival.crops.CropBlock;
import harvestfestival.economy.PlayerGold;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.attachment.AttachmentHolder;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BasketTest {
    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        bindMaxStack(ShippingContent.BASKET_ITEM.get(), 1);
        bindMaxStack(Items.CARROT, 64);
        bindMaxStack(Items.APPLE, 64);
        bindMaxStack(Items.DIRT, 64);
    }

    private static void bindMaxStack(Item item, int max) {
        item.builtInRegistryHolder().bindComponents(
                DataComponentMap.builder().set(DataComponents.MAX_STACK_SIZE, max).build());
    }

    @Test
    void basketMetadataAssetsLootTableMineableTagAndTranslationsAreComplete() throws Exception {
        assertEquals(Identifier.parse("harvestfestival:basket"),
                BuiltInRegistries.BLOCK.getKey(ShippingContent.BASKET.get()));
        assertEquals(Identifier.parse("harvestfestival:basket"),
                BuiltInRegistries.ITEM.getKey(ShippingContent.BASKET_ITEM.get()));
        assertEquals(Identifier.parse("harvestfestival:basket"),
                BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(ShippingContent.BASKET_ENTITY.get()));
        assertEquals(Identifier.parse("harvestfestival:basket"),
                BuiltInRegistries.MENU.getKey(ShippingContent.BASKET_MENU.get()));

        assertFalse(ShippingContent.BASKET_ITEM.get().canFitInsideContainerItems());
        assertEquals(1, new ItemStack(ShippingContent.BASKET_ITEM.get()).getMaxStackSize());

        // Hitbox matches original BlockStorage.BASKET_AABB (0.2..0.8 x 0..0.5)
        var bounds = BasketBlock.SHAPE.bounds();
        assertEquals(0.2D, bounds.minX, 1e-6);
        assertEquals(0.0D, bounds.minY, 1e-6);
        assertEquals(0.2D, bounds.minZ, 1e-6);
        assertEquals(0.8D, bounds.maxX, 1e-6);
        assertEquals(0.5D, bounds.maxY, 1e-6);
        assertEquals(0.8D, bounds.maxZ, 1e-6);

        // Assets
        assertResourceExists("assets/harvestfestival/textures/block/basket.png");
        assertResourceExists("assets/harvestfestival/textures/gui/basket.png");
        assertResourceExists("assets/harvestfestival/blockstates/basket.json");
        assertResourceExists("assets/harvestfestival/models/block/basket.json");
        assertResourceExists("assets/harvestfestival/models/item/basket.json");
        assertResourceExists("assets/harvestfestival/items/basket.json");

        // Loot table preserves custom_name & container components via copy_components
        JsonObject loot = readJson("data/harvestfestival/loot_table/blocks/basket.json");
        JsonObject entry = loot.getAsJsonArray("pools").get(0).getAsJsonObject()
                .getAsJsonArray("entries").get(0).getAsJsonObject();
        assertEquals("harvestfestival:basket", entry.get("name").getAsString());
        JsonObject fn = entry.getAsJsonArray("functions").get(0).getAsJsonObject();
        assertEquals("minecraft:copy_components", fn.get("function").getAsString());
        assertEquals("block_entity", fn.get("source").getAsString());
        List<String> includes = new ArrayList<>();
        for (JsonElement el : fn.getAsJsonArray("include")) {
            includes.add(el.getAsString());
        }
        assertTrue(includes.contains("minecraft:container"));
        assertTrue(includes.contains("minecraft:custom_name"));

        // Mineable with axe (scan all classpath resources so mod override is checked alongside vanilla)
        List<String> axeBlocks = new ArrayList<>();
        var axeUrls = BasketTest.class.getClassLoader().getResources("data/minecraft/tags/block/mineable/axe.json");
        while (axeUrls.hasMoreElements()) {
            try (InputStream in = axeUrls.nextElement().openStream()) {
                JsonObject axeTag = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
                for (JsonElement el : axeTag.getAsJsonArray("values")) {
                    axeBlocks.add(el.isJsonPrimitive() ? el.getAsString() : el.getAsJsonObject().get("id").getAsString());
                }
            }
        }
        assertTrue(axeBlocks.contains("harvestfestival:basket"), "Missing harvestfestival:basket in mineable/axe tag");

        // Translations in both en_us and pt_br
        List<String> keys = List.of(
                "block.harvestfestival.basket",
                "item.harvestfestival.basket",
                BasketBlockItem.TOOLTIP_KEY,
                BasketBlockItem.CONTENTS_TOOLTIP_KEY,
                BasketBlockItem.SHIPPED_MESSAGE_KEY,
                BasketBlockItem.EMPTY_MESSAGE_KEY);
        for (String langPath : List.of("assets/harvestfestival/lang/en_us.json", "assets/harvestfestival/lang/pt_br.json")) {
            JsonObject lang = readJson(langPath);
            for (String key : keys) {
                assertTrue(lang.has(key), "Missing key " + key + " in " + langPath);
                assertFalse(lang.get(key).getAsString().isBlank(), "Blank key " + key + " in " + langPath);
            }
        }
    }

    @Test
    void basketInventoryEnforcesEligibilityStacksPersistsInComponentsAndShipsAll() {
        ShippingValueService prices = stack -> {
            if (stack.is(Items.CARROT)) return 160L;
            if (stack.is(Items.APPLE)) return 100L;
            return 0L;
        };

        ItemStack basket = new ItemStack(ShippingContent.BASKET_ITEM.get());
        assertTrue(BasketInventory.isBasketItem(basket));
        assertFalse(BasketInventory.isEligible(basket, prices), "Basket must never be stored inside a basket");
        assertFalse(BasketInventory.isEligible(new ItemStack(Items.DIRT), prices), "Unshippable item rejected");
        assertTrue(BasketInventory.isEligible(new ItemStack(Items.CARROT), prices));

        // Unshippable item returns untouched and does not attach container component
        ItemStack dirtRem = BasketInventory.insertIntoItem(basket, new ItemStack(Items.DIRT, 5), prices);
        assertEquals(5, dirtRem.getCount());
        assertNull(basket.get(DataComponents.CONTAINER));

        // Insert shippable items -> merges stacks across calls
        assertTrue(BasketInventory.insertIntoItem(basket, new ItemStack(Items.CARROT, 40), prices).isEmpty());
        assertTrue(BasketInventory.insertIntoItem(basket, new ItemStack(Items.CARROT, 30), prices).isEmpty());
        assertTrue(BasketInventory.insertIntoItem(basket, new ItemStack(Items.APPLE, 5), prices).isEmpty());

        BasketInventory.Summary summary = BasketInventory.summarizeItem(basket);
        assertEquals(75, summary.totalItems());
        assertEquals(3, summary.occupiedSlots()); // 64 carrots + 6 carrots + 5 apples

        // Tooltip reports tooltip text + contents summary
        List<Component> tooltip = new ArrayList<>();
        ShippingContent.BASKET_ITEM.get().appendHoverText(
                basket, Item.TooltipContext.EMPTY, TooltipDisplay.DEFAULT, tooltip::add, TooltipFlag.NORMAL);
        assertTrue(tooltip.stream().anyMatch(c -> c.toString().contains(BasketBlockItem.TOOLTIP_KEY)));
        assertTrue(tooltip.stream().anyMatch(c -> c.toString().contains(BasketBlockItem.CONTENTS_TOOLTIP_KEY)));

        // Bulk ship into player shipping queue + morning payout
        var holder = new AttachmentHolder() {};
        BasketInventory.ShipResult result = BasketInventory.shipAllFromItem(basket, holder, prices);
        assertTrue(result.hasShipped());
        assertEquals(75, result.itemCount());
        assertEquals(70L * 160L + 5L * 100L, result.totalGold());
        assertNull(basket.get(DataComponents.CONTAINER), "Empty basket should clear container component");

        var paid = PlayerShipping.pay(holder);
        assertTrue(paid.isPresent());
        assertEquals(11700L, paid.get().totalGold());
        assertEquals(11700L, holder.getData(PlayerGold.GOLD).longValue());
    }

    @Test
    void basketBlockEntityPersistsContentsThroughNbtAndComponents() {
        var registries = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        BlockPos pos = new BlockPos(12, 65, -4);
        BasketBlockEntity entity = new BasketBlockEntity(pos, ShippingContent.BASKET.get().defaultBlockState());
        entity.setItem(0, new ItemStack(Items.CARROT, 12));
        entity.setItem(26, new ItemStack(Items.APPLE, 3));

        // preRemoveSideEffects must NOT drop or clear contents
        entity.preRemoveSideEffects(pos, ShippingContent.BASKET.get().defaultBlockState());
        assertFalse(entity.isEmpty());

        // NBT save/load round-trip
        CompoundTag savedTag = entity.saveWithFullMetadata(registries);
        BlockEntity loaded = BlockEntity.loadStatic(pos, ShippingContent.BASKET.get().defaultBlockState(), savedTag, registries);
        assertInstanceOf(BasketBlockEntity.class, loaded);
        BasketBlockEntity restored = (BasketBlockEntity) loaded;
        assertEquals(12, restored.getItem(0).getCount());
        assertTrue(restored.getItem(0).is(Items.CARROT));
        assertEquals(3, restored.getItem(26).getCount());
        assertTrue(restored.getItem(26).is(Items.APPLE));

        // BlockEntity -> ItemStack components -> new BlockEntity round-trip (break & re-place)
        ItemStack dropped = new ItemStack(ShippingContent.BASKET_ITEM.get());
        dropped.applyComponents(restored.collectComponents());
        BasketInventory.Summary summary = BasketInventory.summarizeItem(dropped);
        assertEquals(15, summary.totalItems());
        assertEquals(2, summary.occupiedSlots());

        BasketBlockEntity placedAgain = new BasketBlockEntity(pos.above(), ShippingContent.BASKET.get().defaultBlockState());
        placedAgain.applyComponentsFromItemStack(dropped);
        assertEquals(12, placedAgain.getItem(0).getCount());
        assertEquals(3, placedAgain.getItem(26).getCount());
    }

    @Test
    void basketAutoCollectionOverflowCrop1x3AndMenuEligibilityWorkAsSpecified() {
        ShippingValueService prices = stack -> stack.is(Items.CARROT) ? 160L : 0L;

        // Fill first basket completely (27 * 64 carrots)
        ItemStack fullBasket = new ItemStack(ShippingContent.BASKET_ITEM.get());
        NonNullList<ItemStack> fullSlots = NonNullList.withSize(BasketInventory.SIZE, ItemStack.EMPTY);
        for (int i = 0; i < BasketInventory.SIZE; i++) {
            fullSlots.set(i, new ItemStack(Items.CARROT, 64));
        }
        BasketInventory.saveToItem(fullBasket, fullSlots);

        // Second basket has 1 free slot
        ItemStack almostFullBasket = new ItemStack(ShippingContent.BASKET_ITEM.get());
        NonNullList<ItemStack> almostSlots = NonNullList.withSize(BasketInventory.SIZE, ItemStack.EMPTY);
        for (int i = 0; i < BasketInventory.SIZE - 1; i++) {
            almostSlots.set(i, new ItemStack(Items.CARROT, 64));
        }
        almostSlots.set(BasketInventory.SIZE - 1, new ItemStack(Items.CARROT, 60));
        BasketInventory.saveToItem(almostFullBasket, almostSlots);

        List<ItemStack> carried = List.of(fullBasket, almostFullBasket);
        assertTrue(BasketHandler.hasBasketInStacks(carried));

        // Partial pickup: 10 carrots -> 4 fit into second basket, 6 remain for normal inventory!
        ItemStack remainder = BasketHandler.tryAutoStoreIntoStacks(carried, new ItemStack(Items.CARROT, 10), prices);
        assertEquals(6, remainder.getCount());
        assertEquals(27 * 64, BasketInventory.summarizeItem(almostFullBasket).totalItems());

        // CropBlock 1x3 lateral harvest positions match original BlockHFCrops (perpendicular to facing)
        BlockPos center = new BlockPos(10, 64, 10);
        assertEquals(List.of(center), CropBlock.harvestPositions(center, Direction.NORTH, false));
        assertEquals(List.of(center, center.west(), center.east()),
                CropBlock.harvestPositions(center, Direction.NORTH, true));
        assertEquals(List.of(center, center.west(), center.east()),
                CropBlock.harvestPositions(center, Direction.SOUTH, true));
        assertEquals(List.of(center, center.north(), center.south()),
                CropBlock.harvestPositions(center, Direction.EAST, true));
        assertEquals(List.of(center, center.north(), center.south()),
                CropBlock.harvestPositions(center, Direction.WEST, true));

        // BasketContract default no-op & registration reset cleanly
        BasketContract.reset();
        assertFalse(BasketContract.hasBasket(null));
        assertEquals(3, BasketContract.tryAutoStore(null, new ItemStack(Items.CARROT, 3)).getCount());

        // Menu slot eligibility, locked basket slot, quickMoveStack, and HeldBasketContainer component sync
        var playerInv = new net.minecraft.world.entity.player.Inventory(
                null, new net.minecraft.world.entity.EntityEquipment());
        ItemStack heldBasket = new ItemStack(ShippingContent.BASKET_ITEM.get());
        playerInv.setItem(0, heldBasket); // hotbar slot 0 holds the open basket
        playerInv.setItem(1, new ItemStack(Items.CARROT, 12)); // shippable
        playerInv.setItem(2, new ItemStack(Items.DIRT, 8)); // non-shippable

        BasketMenu menu = BasketMenu.forHeldItem(1, playerInv, 0, prices);
        assertEquals(63, menu.slots.size());
        assertEquals(0, menu.lockedPlayerSlot());
        assertTrue(menu.stillValid(null));

        // Basket slots accept shippable items, reject dirt and baskets
        assertTrue(menu.slots.get(0).mayPlace(new ItemStack(Items.CARROT)));
        assertFalse(menu.slots.get(0).mayPlace(new ItemStack(Items.DIRT)));
        assertFalse(menu.slots.get(0).mayPlace(new ItemStack(ShippingContent.BASKET_ITEM.get())));

        // Hotbar slot 0 (menu index 27 + 27 + 0 = 54) is locked so the open basket cannot be taken/duped
        assertFalse(menu.slots.get(54).mayPickup(null));
        assertTrue(menu.slots.get(55).mayPickup(null));

        // Quick-move carrots (slot 55) -> moves into basket slot 0 and persists to DataComponents.CONTAINER
        menu.quickMoveStack(null, 55);
        assertTrue(playerInv.getItem(1).isEmpty());
        assertEquals(12, menu.slots.get(0).getItem().getCount());
        assertEquals(12, BasketInventory.summarizeItem(heldBasket).totalItems());

        // Quick-move dirt (slot 56) -> stays out of basket (moves to main player inventory instead)
        menu.quickMoveStack(null, 56);
        assertEquals(12, BasketInventory.summarizeItem(heldBasket).totalItems());
        assertTrue(menu.slots.get(1).getItem().isEmpty());

        // Quick-move carrots back out from basket slot 0 -> returns to player inventory and clears container component
        menu.quickMoveStack(null, 0);
        assertEquals(0, BasketInventory.summarizeItem(heldBasket).totalItems());
        assertNull(heldBasket.get(DataComponents.CONTAINER));

        // Replacing slot 0 with air invalidates stillValid
        playerInv.setItem(0, ItemStack.EMPTY);
        assertFalse(menu.stillValid(null));
    }

    private static void assertResourceExists(String path) throws Exception {
        try (InputStream in = BasketTest.class.getClassLoader().getResourceAsStream(path)) {
            assertNotNull(in, "Missing resource: " + path);
            assertTrue(in.readAllBytes().length > 0, "Empty resource: " + path);
        }
    }

    private static JsonObject readJson(String path) throws Exception {
        try (InputStream in = BasketTest.class.getClassLoader().getResourceAsStream(path)) {
            assertNotNull(in, "Missing JSON resource: " + path);
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }
}
