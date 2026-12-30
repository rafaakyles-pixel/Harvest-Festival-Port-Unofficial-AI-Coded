package harvestfestival;

import harvestfestival.animals.AnimalContent;
import harvestfestival.core.SizeableContract;
import harvestfestival.core.SizeableSize;
import harvestfestival.crops.CropContent;
import harvestfestival.crops.CropTestSupport;
import harvestfestival.mining.MiningContent;
import harvestfestival.tools.SickleState;
import harvestfestival.tools.ToolContent;
import harvestfestival.tools.WateringCanState;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class CreativeTabsTest {
    @TempDir Path directory;

    @Test
    void exactContentsOrderAcrossAllFourTabsUseOrdinaryStacks() throws Exception {
        try (var resources = new CropTestSupport(directory)) {
            var visible = new ArrayList<ItemStack>();
            var searchOnly = new ArrayList<ItemStack>();
            CreativeModeTab.Output output = (stack, visibility) -> {
                assertEquals(1, stack.getCount());
                if (visibility == CreativeModeTab.TabVisibility.SEARCH_TAB_ONLY) {
                    searchOnly.add(stack);
                } else {
                    visible.add(stack);
                }
            };

            // 1. Seeds (25 items)
            CreativeTabs.seeds(output);
            assertEquals(List.of(
                    "turnip_seeds", "cucumber_seeds", "wheat_seeds", "onion_seeds", "spinach_seeds",
                    "carrot_seeds", "beetroot_seeds", "potato_seeds", "strawberry_seeds", "tomato_seeds",
                    "eggplant_seeds", "cabbage_seeds", "pineapple_seeds", "corn_seeds", "sweet_potato_seeds",
                    "green_pepper_seeds", "watermelon_seeds", "pumpkin_seeds", "grass_seeds", "tutorial_turnip_seeds",
                    "peach_seeds", "orange_seeds", "banana_seeds", "apple_seeds", "grape_seeds"), ids(visible));
            assertTrue(searchOnly.isEmpty());

            // 2. Tools & Blocks (50 items)
            visible.clear();
            CreativeTabs.toolsAndBlocks(output);
            assertEquals(List.of(
                    "hoe", "hoe_copper", "hoe_silver", "hoe_gold", "hoe_mystril", "hoe_cursed", "hoe_blessed", "hoe_mythic",
                    "watering_can", "watering_can_copper", "watering_can_silver", "watering_can_gold", "watering_can_mystril",
                    "watering_can_cursed", "watering_can_blessed", "watering_can_mythic",
                    "sickle", "sickle_copper", "sickle_silver", "sickle_gold", "sickle_mystril",
                    "sickle_cursed", "sickle_blessed", "sickle_mythic",
                    "axe", "axe_copper", "axe_silver", "axe_gold", "axe_mystril", "axe_cursed", "axe_blessed", "axe_mythic",
                    "hammer", "hammer_copper", "hammer_silver", "hammer_gold", "hammer_mystril",
                    "hammer_cursed", "hammer_blessed", "hammer_mythic",
                    "shipping_box", "basket", "old_sprinkler", "iron_sprinkler",
                    "blue_feather", "calendar", "stats_book", "mailbox", "quest_board", "blueprint"), ids(visible));
            assertEquals(50, ids(visible).stream().distinct().count());
            assertTrue(searchOnly.isEmpty());

            for (var stack : visible) {
                if (stack.getItem() instanceof harvestfestival.tools.WateringCanItem) {
                    assertEquals(0, WateringCanState.get(stack).water());
                }
                if (stack.getItem() instanceof harvestfestival.tools.SickleItem) {
                    assertEquals(0, stack.getDamageValue());
                    assertEquals(SickleState.NEW, SickleState.get(stack));
                }
                if (stack.getItem() instanceof harvestfestival.tools.SmashingToolItem) {
                    assertEquals(0, stack.getDamageValue());
                    assertEquals(harvestfestival.tools.FarmToolState.NEW, harvestfestival.tools.FarmToolState.get(stack));
                }
            }
            WateringCanState.fill(visible.stream()
                    .filter(stack -> stack.getItem() instanceof harvestfestival.tools.WateringCanItem)
                    .findFirst().orElseThrow());
            visible.clear();
            CreativeTabs.toolsAndBlocks(output);
            assertEquals(0, WateringCanState.get(visible.stream()
                    .filter(stack -> stack.getItem() instanceof harvestfestival.tools.WateringCanItem)
                    .findFirst().orElseThrow()).water());

            // 3. Farming & Gathering (47 items)
            visible.clear();
            CreativeTabs.farming(output);
            assertEquals(List.of(
                    "turnip", "cucumber", "onion", "spinach", "strawberry", "tomato", "eggplant",
                    "cabbage", "pineapple", "corn", "sweet_potato", "green_pepper", "grass", "tutorial_turnip",
                    "peach", "peach_leaves", "orange", "orange_leaves", "banana", "banana_leaves",
                    "apple_leaves", "grape", "grape_leaves",
                    "goddess_flower", "moondrop_flower", "toy_flower", "pinkcat_flower",
                    "blue_magic_flower", "red_magic_flower",
                    "matsutake", "bamboo", "mint", "chamomile", "lavender",
                    "branch_small", "branch_medium", "branch_large",
                    "stump_small", "stump_medium", "stump_large",
                    "stone_small", "stone_medium", "stone_large",
                    "boulder_small", "boulder_medium", "boulder_large",
                    "weed"), ids(visible));
            assertEquals(47, ids(visible).stream().distinct().count());
            assertTrue(searchOnly.isEmpty());

            // 4. Animals (26 entries: 3 spawners + ranch_tag + egg/milk/wool S/M/L + 9 tools/treats + 4 blocks)
            visible.clear();
            CreativeTabs.animals(output);
            assertEquals(List.of(
                    "cow_spawner", "sheep_spawner", "chicken_spawner", "ranch_tag",
                    "egg", "egg", "egg",
                    "milk", "milk", "milk",
                    "wool", "wool", "wool",
                    "milker", "brush", "medicine", "miracle_potion", "chicken_feed",
                    "treat_generic", "treat_cow", "treat_sheep", "treat_chicken",
                    "trough", "feeding_tray", "nest", "incubator"), ids(visible));
            assertEquals(SizeableSize.SMALL, SizeableContract.getSize(visible.get(4)));
            assertEquals(SizeableSize.MEDIUM, SizeableContract.getSize(visible.get(5)));
            assertEquals(SizeableSize.LARGE, SizeableContract.getSize(visible.get(6)));
            assertEquals(SizeableSize.SMALL, SizeableContract.getSize(visible.get(7)));
            assertEquals(SizeableSize.MEDIUM, SizeableContract.getSize(visible.get(8)));
            assertEquals(SizeableSize.LARGE, SizeableContract.getSize(visible.get(9)));
            assertEquals(SizeableSize.SMALL, SizeableContract.getSize(visible.get(10)));
            assertEquals(SizeableSize.MEDIUM, SizeableContract.getSize(visible.get(11)));
            assertEquals(SizeableSize.LARGE, SizeableContract.getSize(visible.get(12)));
            assertTrue(searchOnly.isEmpty());

            // 5. Mining (51 entries: 19 materials + 12 ores + 8 stones + 2 dirts + mine_ladder_decorative + escape_rope + mine_elevator + elevator_cable + 2 dark drops + 4 dark spawners)
            visible.clear();
            CreativeTabs.mining(output);
            List<String> miningIds = ids(visible);
            assertEquals(List.of(
                    "junk_ore", "silver", "mystril", "mythic_stone",
                    "adamantite", "agate", "alexandrite", "fluorite", "moon_stone",
                    "orichalc", "peridot", "pink_diamond", "ruby", "sand_rose", "topaz", "jade",
                    "coin_copper", "coin_silver", "coin_gold",
                    "ore_rock", "ore_copper", "ore_silver", "ore_gold", "ore_mystril", "ore_gem",
                    "ore_emerald", "ore_diamond", "ore_ruby", "ore_amethyst", "ore_topaz", "ore_jade",
                    "mine_stone",
                    "mine_stone_decorative_blank", "mine_stone_decorative_purple", "mine_stone_decorative_silver",
                    "mine_stone_decorative_green", "mine_stone_decorative_blue", "mine_stone_decorative_red",
                    "mine_ladder_hole",
                    "mine_dirt", "mine_dirt_decorative",
                    "mine_ladder_decorative", "escape_rope",
                    "mine_elevator", "elevator_cable",
                    "black_feather", "black_leather",
                    "dark_cow_spawner", "dark_sheep_spawner", "dark_chicken_spawner", "dark_chick_spawner"), miningIds);
            assertEquals(51, miningIds.stream().distinct().count());
            assertFalse(miningIds.contains("mine_portal"));
            assertFalse(miningIds.contains("mine_ladder"));
            assertTrue(searchOnly.isEmpty());
        }
    }

    @Test
    void registeredTabsHaveExistingIconsAndDistinctTitles() {
        assertTrue(CreativeTabs.SEEDS.get().getIconItem().is(CropContent.TURNIP_SEEDS.get()));
        assertTrue(CreativeTabs.TOOLS_AND_BLOCKS.get().getIconItem().is(ToolContent.HOE.get()));
        assertTrue(CreativeTabs.FARMING.get().getIconItem().is(CropContent.STRAWBERRY.get()));
        assertTrue(CreativeTabs.ANIMALS.get().getIconItem().is(AnimalContent.EGG.get()));
        assertEquals(SizeableSize.SMALL, SizeableContract.getSize(CreativeTabs.ANIMALS.get().getIconItem()));
        assertTrue(CreativeTabs.MINING.get().getIconItem().is(MiningContent.ADAMANTITE.get()));

        var titles = List.of(
                CreativeTabs.SEEDS.get().getDisplayName(),
                CreativeTabs.TOOLS_AND_BLOCKS.get().getDisplayName(),
                CreativeTabs.FARMING.get().getDisplayName(),
                CreativeTabs.ANIMALS.get().getDisplayName(),
                CreativeTabs.MINING.get().getDisplayName());
        assertEquals(5, titles.stream().distinct().count());
        assertEquals("seeds", CreativeTabs.SEEDS.getId().getPath());
        assertEquals("tools_and_blocks", CreativeTabs.TOOLS_AND_BLOCKS.getId().getPath());
        assertEquals("farming", CreativeTabs.FARMING.getId().getPath());
        assertEquals("animals", CreativeTabs.ANIMALS.getId().getPath());
        assertEquals("mining", CreativeTabs.MINING.getId().getPath());
    }

    private static List<String> ids(List<ItemStack> stacks) {
        return stacks.stream().map(s -> BuiltInRegistries.ITEM.getKey(s.getItem()).getPath()).toList();
    }
}
