package harvestfestival.crops;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.resources.MultiPackResourceManager;
import net.minecraft.tags.TagKey;
import net.minecraft.tags.TagLoader;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

/** Real bundled resources and registry tags; restores shared registries after each test. */
public final class CropTestSupport implements AutoCloseable {
    public static final String[] RESOURCES = {
        "harvestfestival/crops/tutorial_turnip.json", "harvestfestival/loot_table/crops/tutorial_turnip.json",
        "harvestfestival/tags/item/seeds/tutorial_turnip.json", "c/tags/item/crops/tutorial_turnip.json",
        "harvestfestival/shipping_prices/tags/c/crops/tutorial_turnip.json",
        "harvestfestival/crops/watermelon.json",
        "harvestfestival/loot_table/crops/watermelon.json",
        "harvestfestival/tags/item/seeds/watermelon.json",
        "harvestfestival/crops/pumpkin.json",
        "harvestfestival/loot_table/crops/pumpkin.json",
        "harvestfestival/tags/item/seeds/pumpkin.json",
        "harvestfestival/crops/grass.json",
        "harvestfestival/loot_table/crops/grass.json",
        "harvestfestival/tags/item/seeds/grass.json",
        "c/tags/item/crops/melon_slices.json",
        "harvestfestival/shipping_prices/tags/c/crops/melon_slices.json",
        "c/tags/item/crops/melons.json",
        "harvestfestival/shipping_prices/tags/c/crops/melons.json",
        "c/tags/item/crops/pumpkins.json",
        "harvestfestival/shipping_prices/tags/c/crops/pumpkins.json",
        "c/tags/item/crops/grass.json",
        "harvestfestival/shipping_prices/tags/c/crops/grass.json",
        "harvestfestival/tags/block/fruits/watermelon.json",
        "harvestfestival/tags/block/fruits/pumpkin.json",
        "harvestfestival/recipe/watermelon_seeds_from_hf.json",
        "harvestfestival/recipe/pumpkin_seeds_from_hf.json",
        "harvestfestival/recipe/melon_slices_from_block.json",
        "harvestfestival/crops/green_pepper.json",
        "harvestfestival/loot_table/crops/green_pepper.json",
        "harvestfestival/tags/item/seeds/green_pepper.json",
        "c/tags/item/crops/green_pepper.json",
        "harvestfestival/shipping_prices/tags/c/crops/green_pepper.json",

        "harvestfestival/crops/sweet_potato.json",
        "harvestfestival/loot_table/crops/sweet_potato.json",
        "harvestfestival/tags/item/seeds/sweet_potato.json",
        "c/tags/item/crops/sweet_potato.json",
        "harvestfestival/shipping_prices/tags/c/crops/sweet_potato.json",

        "harvestfestival/crops/corn.json",
        "harvestfestival/loot_table/crops/corn.json",
        "harvestfestival/tags/item/seeds/corn.json",
        "c/tags/item/crops/corn.json",
        "harvestfestival/shipping_prices/tags/c/crops/corn.json",

        "harvestfestival/crops/pineapple.json",
        "harvestfestival/loot_table/crops/pineapple.json",
        "harvestfestival/tags/item/seeds/pineapple.json",
        "c/tags/item/crops/pineapple.json",
        "harvestfestival/shipping_prices/tags/c/crops/pineapple.json",

        "harvestfestival/crops/cabbage.json",
        "harvestfestival/loot_table/crops/cabbage.json",
        "harvestfestival/tags/item/seeds/cabbage.json",
        "c/tags/item/crops/cabbage.json",
        "harvestfestival/shipping_prices/tags/c/crops/cabbage.json",

        "harvestfestival/crops/strawberry.json", "harvestfestival/loot_table/crops/strawberry.json",
        "harvestfestival/tags/item/seeds/strawberry.json", "c/tags/item/crops/strawberry.json",
        "harvestfestival/shipping_prices/tags/c/crops/strawberry.json",
        "harvestfestival/crops/tomato.json", "harvestfestival/loot_table/crops/tomato.json",
        "harvestfestival/tags/item/seeds/tomato.json", "c/tags/item/crops/tomato.json",
        "harvestfestival/shipping_prices/tags/c/crops/tomato.json",
        "harvestfestival/crops/eggplant.json", "harvestfestival/loot_table/crops/eggplant.json",
        "harvestfestival/tags/item/seeds/eggplant.json", "c/tags/item/crops/eggplant.json",
        "harvestfestival/shipping_prices/tags/c/crops/eggplant.json",
        "harvestfestival/crop_settings/vanilla.json",
        "harvestfestival/tags/item/vanilla_crop_seeds.json", "harvestfestival/tags/block/vanilla_crops.json",
        "harvestfestival/tags/block/vanilla_seed_drop_sources.json",
        "harvestfestival/loot_modifiers/vanilla_crop_policy.json",
        "harvestfestival/recipe/wheat_seeds_from_hf.json", "harvestfestival/recipe/beetroot_seeds_from_hf.json",
        "harvestfestival/recipe/wheat_seeds_from_crop.json", "harvestfestival/recipe/beetroot_seeds_from_crop.json",
        "harvestfestival/crops/carrot.json", "harvestfestival/loot_table/crops/carrot.json",
        "harvestfestival/tags/item/seeds/carrot.json", "c/tags/item/crops/carrot.json",
        "harvestfestival/shipping_prices/tags/c/crops/carrot.json",
        "harvestfestival/crops/beetroot.json", "harvestfestival/loot_table/crops/beetroot.json",
        "harvestfestival/tags/item/seeds/beetroot.json", "c/tags/item/crops/beetroot.json",
        "harvestfestival/shipping_prices/tags/c/crops/beetroot.json",
        "harvestfestival/crops/potato.json", "harvestfestival/loot_table/crops/potato.json",
        "harvestfestival/tags/item/seeds/potato.json", "c/tags/item/crops/potato.json",
        "harvestfestival/shipping_prices/tags/c/crops/potato.json", "c/tags/item/crops/poisonous_potato.json",
        "harvestfestival/shipping_prices/tags/c/crops/poisonous_potato.json",
        "harvestfestival/crops/onion.json",
        "harvestfestival/loot_table/crops/onion.json",
        "harvestfestival/tags/item/seeds/onion.json",
        "c/tags/item/crops/onion.json",
        "harvestfestival/shipping_prices/tags/c/crops/onion.json",
        "harvestfestival/crops/spinach.json",
        "harvestfestival/loot_table/crops/spinach.json",
        "harvestfestival/tags/item/seeds/spinach.json",
        "c/tags/item/crops/spinach.json",
        "harvestfestival/shipping_prices/tags/c/crops/spinach.json",

        "harvestfestival/crops/wheat.json", "harvestfestival/loot_table/crops/wheat.json",
        "harvestfestival/tags/item/seeds/wheat.json", "harvestfestival/tags/item/sickles.json",
        "harvestfestival/shipping_prices/tags/c/crops/wheat.json", "harvestfestival/tool_settings/sickle.json",
        "harvestfestival/crops/cucumber.json", "harvestfestival/loot_table/crops/cucumber.json",
        "harvestfestival/tags/item/seeds/cucumber.json", "c/tags/item/crops/cucumber.json",
        "harvestfestival/shipping_prices/tags/c/crops/cucumber.json",
        "minecraft/tags/block/maintains_farmland.json", "harvestfestival/crops/turnip.json", "harvestfestival/loot_table/crops/turnip.json",
        "harvestfestival/tags/block/crops.json", "harvestfestival/tags/block/crop_soils.json",
        "harvestfestival/tags/block/waterable.json", "harvestfestival/tags/block/tillable.json",
        "harvestfestival/tags/item/seeds/turnip.json", "harvestfestival/tags/item/watering_cans.json", "harvestfestival/tags/item/hoes.json",
        "c/tags/item/crops/turnip.json", "c/tags/item/crops.json", "c/tags/item/seeds.json",
        "harvestfestival/shipping_prices/tags/c/crops/turnip.json",
        "harvestfestival/tool_actions/water.json", "harvestfestival/tool_actions/hoe.json"
    };
    public final MultiPackResourceManager manager;
    private final Map<TagKey<Block>, List<Holder<Block>>> blocks;
    private final Map<TagKey<Item>, List<Holder<Item>>> items;
    public CropTestSupport(Path path) throws Exception {
        bindItems();
        var files = new java.util.ArrayList<>(List.of(RESOURCES));
        for (String tag : List.of("dead_crop_wood", "dead_crop_rock", "dead_crop_weeds", "weed_soils", "sickle_weeds"))
            files.add("harvestfestival/tags/block/" + tag + ".json");
        for (String name : FieldResources.ALL.keySet()) {
            files.add("harvestfestival/loot_table/blocks/" + name + ".json");
            files.add("harvestfestival/tags/item/field_resources/" + name + ".json");
            files.add("harvestfestival/shipping_prices/tags/harvestfestival/field_resources/" + name + ".json");
        }
        files.add("harvestfestival/tags/item/leaf_shears.json");
        files.add("harvestfestival/tags/block/tree_soils.json");
        files.add("harvestfestival/tags/block/greenhouse_glass.json");
        files.add("harvestfestival/tags/block/tree_leaf_supports.json");
        files.add("harvestfestival/tags/block/tree_leaves.json");
        files.add("minecraft/tags/block/leaves.json");
        files.add("minecraft/tags/item/leaves.json");
        files.add("harvestfestival/tags/item/axes.json");
        files.add("harvestfestival/tags/item/hammers.json");
        files.add("harvestfestival/tags/block/smashable/axe.json");
        files.add("harvestfestival/tags/block/smashable/hammer.json");
        files.add("harvestfestival/tags/block/hammer_mineable_stone.json");
        files.add("minecraft/tags/item/axes.json");
        files.add("minecraft/tags/item/hoes.json");
        files.add("minecraft/tags/item/pickaxes.json");
        files.add("minecraft/tags/block/mineable/axe.json");
        files.add("minecraft/tags/block/mineable/pickaxe.json");
        files.add("minecraft/tags/block/needs_stone_tool.json");
        files.add("minecraft/tags/block/needs_iron_tool.json");
        files.add("minecraft/tags/block/needs_diamond_tool.json");
        for (String species : OrchardContent.TREES.keySet()) {
            for (String suffix : List.of("fruit_trees/", "tags/item/seeds/")) files.add("harvestfestival/" + suffix + species + ".json");
            files.add("c/tags/item/crops/" + species + ".json");
            files.add("harvestfestival/shipping_prices/tags/c/crops/" + species + ".json");
        }
        for (var file : files) {
            var target = path.resolve("data/" + file);
            Files.createDirectories(target.getParent());
            try (var stream = CropContent.class.getResourceAsStream("/data/" + file)) {
                if (stream == null) throw new IllegalStateException(file);
                Files.copy(stream, target);
            }
        }
        blocks = BuiltInRegistries.BLOCK.listTags().collect(Collectors.toMap(HolderSet.Named::key, tag -> tag.stream().toList()));
        items = BuiltInRegistries.ITEM.listTags().collect(Collectors.toMap(HolderSet.Named::key, tag -> tag.stream().toList()));
        manager = manager(path);
        BuiltInRegistries.BLOCK.prepareTagReload(new TagLoader.LoadResult<>(Registries.BLOCK,
                TagLoader.loadTagsForRegistry(manager, Registries.BLOCK, (id, required) -> BuiltInRegistries.BLOCK.get(id)))).apply();
        var itemTags = new java.util.HashMap<>(TagLoader.loadTagsForRegistry(manager, Registries.ITEM, (id, required) -> BuiltInRegistries.ITEM.get(id)));
        // Supplied by NeoForge's common tags in the real game; this fixture loads only mod resources.
        itemTags.put(TagKey.create(Registries.ITEM, net.minecraft.resources.Identifier.parse("c:crops/wheat")),
                List.of(net.minecraft.world.item.Items.WHEAT.builtInRegistryHolder()));
        BuiltInRegistries.ITEM.prepareTagReload(new TagLoader.LoadResult<>(Registries.ITEM, itemTags)).apply();
        CropDefinitions.INSTANCE.apply(CropDefinitions.INSTANCE.prepare(manager, null), manager, null);
        TreeDefinitions.INSTANCE.apply(TreeDefinitions.INSTANCE.prepare(manager, null), manager, null);
    }
    public static void bindItems() {
        for (var item : List.of(
                harvestfestival.animals.AnimalContent.EGG.get(),
                harvestfestival.animals.AnimalContent.MILK.get(),
                harvestfestival.animals.AnimalContent.WOOL.get())) {
            item.builtInRegistryHolder()
                    .bindComponents(DataComponentMap.builder()
                            .set(DataComponents.MAX_STACK_SIZE, 64)
                            .set(harvestfestival.core.SizeableContract.SIZE.get(), harvestfestival.core.SizeableSize.SMALL)
                            .build());
        }
        for (var item : List.of(
                harvestfestival.animals.AnimalContent.MILKER.get(),
                harvestfestival.animals.AnimalContent.BRUSH.get())) {
            item.builtInRegistryHolder()
                    .bindComponents(DataComponentMap.builder()
                            .set(DataComponents.MAX_STACK_SIZE, 1)
                            .set(DataComponents.MAX_DAMAGE, 512)
                            .set(DataComponents.DAMAGE, 0)
                            .build());
        }
        for (var item : List.of(
                harvestfestival.animals.AnimalContent.COW_SPAWNER.get(),
                harvestfestival.animals.AnimalContent.SHEEP_SPAWNER.get(),
                harvestfestival.animals.AnimalContent.CHICKEN_SPAWNER.get(),
                harvestfestival.animals.AnimalContent.RANCH_TAG.get(),
                harvestfestival.animals.AnimalContent.MEDICINE.get(),
                harvestfestival.animals.AnimalContent.MIRACLE_POTION.get(),
                harvestfestival.animals.AnimalContent.CHICKEN_FEED.get(),
                harvestfestival.animals.AnimalContent.TREAT_GENERIC.get(),
                harvestfestival.animals.AnimalContent.TREAT_COW.get(),
                harvestfestival.animals.AnimalContent.TREAT_SHEEP.get(),
                harvestfestival.animals.AnimalContent.TREAT_CHICKEN.get(),
                harvestfestival.animals.AnimalContent.TROUGH_ITEM.get(),
                harvestfestival.animals.AnimalContent.FEEDING_TRAY_ITEM.get(),
                harvestfestival.animals.AnimalContent.NEST_ITEM.get(),
                harvestfestival.animals.AnimalContent.INCUBATOR_ITEM.get(),
                net.minecraft.world.item.Items.FEATHER,
                net.minecraft.world.item.Items.LEATHER)) {
            item.builtInRegistryHolder()
                    .bindComponents(DataComponentMap.builder().set(DataComponents.MAX_STACK_SIZE, 64).build());
        }
        for (var flower : harvestfestival.gathering.GatheringContent.ALL_FLOWERS) {
            flower.get().asItem().builtInRegistryHolder()
                    .bindComponents(DataComponentMap.builder().set(DataComponents.MAX_STACK_SIZE, 64).build());
        }
        for (var nature : harvestfestival.gathering.GatheringContent.ALL_NATURE) {
            nature.get().asItem().builtInRegistryHolder()
                    .bindComponents(DataComponentMap.builder().set(DataComponents.MAX_STACK_SIZE, 64).build());
        }
        for (var block : FieldResources.ALL.values()) block.get().asItem().builtInRegistryHolder()
                .bindComponents(DataComponentMap.builder().set(DataComponents.MAX_STACK_SIZE, 64).build());
        for (var item : harvestfestival.mining.MiningContent.ALL_MATERIALS.values()) item.get().builtInRegistryHolder()
                .bindComponents(DataComponentMap.builder().set(DataComponents.MAX_STACK_SIZE, 64).build());
        for (var block : harvestfestival.mining.MiningContent.ALL_ORES.values()) block.get().asItem().builtInRegistryHolder()
                .bindComponents(DataComponentMap.builder().set(DataComponents.MAX_STACK_SIZE, 64).build());
        for (var block : harvestfestival.mining.MiningContent.ALL_STONES.values()) block.get().asItem().builtInRegistryHolder()
                .bindComponents(DataComponentMap.builder().set(DataComponents.MAX_STACK_SIZE, 64).build());
        for (var block : harvestfestival.mining.MiningContent.ALL_DIRTS.values()) block.get().asItem().builtInRegistryHolder()
                .bindComponents(DataComponentMap.builder().set(DataComponents.MAX_STACK_SIZE, 64).build());
        for (var item : List.of(
                harvestfestival.mining.MiningContent.MINE_PORTAL.get().asItem(),
                harvestfestival.mining.MiningContent.MINE_LADDER.get().asItem(),
                harvestfestival.mining.MiningContent.MINE_LADDER_DECORATIVE.get().asItem(),
                harvestfestival.mining.MiningContent.ESCAPE_ROPE.get(),
                harvestfestival.mining.MiningContent.ELEVATOR_CABLE.get(),
                harvestfestival.mining.MiningContent.BLACK_FEATHER.get(),
                harvestfestival.mining.MiningContent.BLACK_LEATHER.get(),
                harvestfestival.mining.MiningContent.DARK_COW_SPAWNER.get(),
                harvestfestival.mining.MiningContent.DARK_SHEEP_SPAWNER.get(),
                harvestfestival.mining.MiningContent.DARK_CHICKEN_SPAWNER.get(),
                harvestfestival.mining.MiningContent.DARK_CHICK_SPAWNER.get(),
                net.minecraft.world.item.Items.CHICKEN,
                net.minecraft.world.item.Items.BEEF,
                net.minecraft.world.item.Items.WOOL.gray(),
                net.minecraft.world.item.Items.MUTTON)) {
            item.builtInRegistryHolder().bindComponents(DataComponentMap.builder().set(DataComponents.MAX_STACK_SIZE, 64).build());
        }
        harvestfestival.mining.MiningContent.MINE_ELEVATOR_ITEM.get().builtInRegistryHolder()
                .bindComponents(DataComponentMap.builder().set(DataComponents.MAX_STACK_SIZE, 1).build());
        for (var item : List.of(
                net.minecraft.world.item.Items.COPPER_INGOT,
                net.minecraft.world.item.Items.GOLD_INGOT,
                net.minecraft.world.item.Items.AMETHYST_SHARD,
                net.minecraft.world.item.Items.DIAMOND,
                net.minecraft.world.item.Items.EMERALD)) {
            item.builtInRegistryHolder().bindComponents(DataComponentMap.builder().set(DataComponents.MAX_STACK_SIZE, 64).build());
        }
        for (var tree : OrchardContent.TREES.values()) for (var item : List.of(tree.seed().get(), tree.product().get(), tree.leaves().get().asItem()))
            item.builtInRegistryHolder().bindComponents(DataComponentMap.builder().set(DataComponents.MAX_STACK_SIZE, 64).build());
        OrchardContent.OLD.get().asItem().builtInRegistryHolder().bindComponents(DataComponentMap.builder().set(DataComponents.MAX_STACK_SIZE, 64).build());
        OrchardContent.IRON.get().asItem().builtInRegistryHolder().bindComponents(DataComponentMap.builder().set(DataComponents.MAX_STACK_SIZE, 64).build());
        for (var item : List.of(CropContent.TUTORIAL_TURNIP.get(), CropContent.TUTORIAL_TURNIP_SEEDS.get(), CropContent.WATERMELON_SEEDS.get(), CropContent.PUMPKIN_SEEDS.get(),
                CropContent.GRASS_SEEDS.get(), CropContent.GRASS.get(), net.minecraft.world.item.Items.MELON,
                net.minecraft.world.item.Items.MELON_SLICE, net.minecraft.world.item.Items.PUMPKIN,
                net.minecraft.world.item.Items.MELON_SEEDS, net.minecraft.world.item.Items.PUMPKIN_SEEDS)) {
            item.builtInRegistryHolder().bindComponents(DataComponentMap.builder().set(DataComponents.MAX_STACK_SIZE, 64).build());
        }
        for (var item : List.of(CropContent.GREEN_PEPPER.get(), CropContent.GREEN_PEPPER_SEEDS.get())) {
            item.builtInRegistryHolder().bindComponents(DataComponentMap.builder().set(DataComponents.MAX_STACK_SIZE, 64).build());
        }
        for (var item : List.of(CropContent.SWEET_POTATO.get(), CropContent.SWEET_POTATO_SEEDS.get())) {
            item.builtInRegistryHolder().bindComponents(DataComponentMap.builder().set(DataComponents.MAX_STACK_SIZE, 64).build());
        }
        for (var item : List.of(CropContent.CORN.get(), CropContent.CORN_SEEDS.get())) {
            item.builtInRegistryHolder().bindComponents(DataComponentMap.builder().set(DataComponents.MAX_STACK_SIZE, 64).build());
        }
        for (var item : List.of(CropContent.PINEAPPLE.get(), CropContent.PINEAPPLE_SEEDS.get())) {
            item.builtInRegistryHolder().bindComponents(DataComponentMap.builder().set(DataComponents.MAX_STACK_SIZE, 64).build());
        }
        for (var item : List.of(CropContent.CABBAGE.get(), CropContent.CABBAGE_SEEDS.get())) {
            item.builtInRegistryHolder().bindComponents(DataComponentMap.builder().set(DataComponents.MAX_STACK_SIZE, 64).build());
        }
        for (var item : List.of(CropContent.STRAWBERRY.get(), CropContent.STRAWBERRY_SEEDS.get(),
                CropContent.TOMATO.get(), CropContent.TOMATO_SEEDS.get(), CropContent.EGGPLANT.get(), CropContent.EGGPLANT_SEEDS.get())) {
            item.builtInRegistryHolder().bindComponents(DataComponentMap.builder().set(DataComponents.MAX_STACK_SIZE, 64).build());
        }
        for (var item : List.of(CropContent.CARROT_SEEDS.get(), CropContent.BEETROOT_SEEDS.get(), CropContent.POTATO_SEEDS.get(),
                net.minecraft.world.item.Items.CARROT, net.minecraft.world.item.Items.BEETROOT, net.minecraft.world.item.Items.BEETROOT_SEEDS,
                net.minecraft.world.item.Items.POTATO, net.minecraft.world.item.Items.POISONOUS_POTATO)) {
            item.builtInRegistryHolder().bindComponents(DataComponentMap.builder().set(DataComponents.MAX_STACK_SIZE, 64).build());
        }
        for (var item : List.of(CropContent.ONION.get(), CropContent.ONION_SEEDS.get(), CropContent.SPINACH.get(), CropContent.SPINACH_SEEDS.get(), CropContent.TURNIP.get(), CropContent.TURNIP_SEEDS.get(),
                CropContent.CUCUMBER.get(), CropContent.CUCUMBER_SEEDS.get(),
                CropContent.WHEAT_SEEDS.get(), net.minecraft.world.item.Items.WHEAT, net.minecraft.world.item.Items.WHEAT_SEEDS,
                harvestfestival.shipping.ShippingContent.SHIPPING_BOX.get().asItem(),
                harvestfestival.knowledge.KnowledgeContent.CALENDAR_ITEM.get(),
                harvestfestival.tools.ToolContent.WATERING_CAN.get(), harvestfestival.tools.ToolContent.HOE.get())) {
            item.builtInRegistryHolder().bindComponents(DataComponentMap.builder().set(DataComponents.MAX_STACK_SIZE, 64).build());
        }
        harvestfestival.tools.ToolContent.SICKLE.get().builtInRegistryHolder().bindComponents(DataComponentMap.builder()
                .set(DataComponents.MAX_STACK_SIZE, 1).set(DataComponents.MAX_DAMAGE, 128).set(DataComponents.DAMAGE, 0).build());
        for (var sickle : List.of(
                harvestfestival.tools.ToolContent.SICKLE_COPPER.get(),
                harvestfestival.tools.ToolContent.SICKLE_SILVER.get(),
                harvestfestival.tools.ToolContent.SICKLE_GOLD.get(),
                harvestfestival.tools.ToolContent.SICKLE_MYSTRIL.get(),
                harvestfestival.tools.ToolContent.SICKLE_CURSED.get(),
                harvestfestival.tools.ToolContent.SICKLE_BLESSED.get(),
                harvestfestival.tools.ToolContent.SICKLE_MYTHIC.get())) {
            sickle.builtInRegistryHolder().bindComponents(DataComponentMap.builder()
                    .set(DataComponents.MAX_STACK_SIZE, 1).set(DataComponents.MAX_DAMAGE, sickle.tier().durability()).set(DataComponents.DAMAGE, 0).build());
        }
        for (var item : List.of(
                harvestfestival.tools.ToolContent.HOE.get(),
                harvestfestival.tools.ToolContent.HOE_COPPER.get(),
                harvestfestival.tools.ToolContent.HOE_SILVER.get(),
                harvestfestival.tools.ToolContent.HOE_GOLD.get(),
                harvestfestival.tools.ToolContent.HOE_MYSTRIL.get(),
                harvestfestival.tools.ToolContent.HOE_CURSED.get(),
                harvestfestival.tools.ToolContent.HOE_BLESSED.get(),
                harvestfestival.tools.ToolContent.HOE_MYTHIC.get())) {
            item.builtInRegistryHolder().bindComponents(DataComponentMap.builder().set(DataComponents.MAX_STACK_SIZE, 1)
                    .set(DataComponents.MAX_DAMAGE, item.tier().durability()).set(DataComponents.DAMAGE, 0).build());
        }
        for (var item : List.of(
                harvestfestival.tools.ToolContent.AXE.get(), harvestfestival.tools.ToolContent.AXE_COPPER.get(),
                harvestfestival.tools.ToolContent.AXE_SILVER.get(), harvestfestival.tools.ToolContent.AXE_GOLD.get(),
                harvestfestival.tools.ToolContent.AXE_MYSTRIL.get(), harvestfestival.tools.ToolContent.AXE_CURSED.get(),
                harvestfestival.tools.ToolContent.AXE_BLESSED.get(), harvestfestival.tools.ToolContent.AXE_MYTHIC.get())) {
            var modifiers = net.minecraft.world.item.component.ItemAttributeModifiers.builder()
                    .add(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE,
                            new net.minecraft.world.entity.ai.attributes.AttributeModifier(
                                    net.minecraft.world.item.Item.BASE_ATTACK_DAMAGE_ID, item.tier().axeDamage(),
                                    net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE),
                            net.minecraft.world.entity.EquipmentSlotGroup.MAINHAND)
                    .add(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_SPEED,
                            new net.minecraft.world.entity.ai.attributes.AttributeModifier(
                                    net.minecraft.world.item.Item.BASE_ATTACK_SPEED_ID, item.tier().axeSpeed(),
                                    net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE),
                            net.minecraft.world.entity.EquipmentSlotGroup.MAINHAND)
                    .build();
            item.builtInRegistryHolder().bindComponents(DataComponentMap.builder()
                    .set(DataComponents.MAX_STACK_SIZE, 1)
                    .set(DataComponents.MAX_DAMAGE, item.tier().durability())
                    .set(DataComponents.DAMAGE, 0)
                    .set(DataComponents.ATTRIBUTE_MODIFIERS, modifiers)
                    .build());
        }
        for (var item : List.of(
                harvestfestival.tools.ToolContent.HAMMER.get(), harvestfestival.tools.ToolContent.HAMMER_COPPER.get(),
                harvestfestival.tools.ToolContent.HAMMER_SILVER.get(), harvestfestival.tools.ToolContent.HAMMER_GOLD.get(),
                harvestfestival.tools.ToolContent.HAMMER_MYSTRIL.get(), harvestfestival.tools.ToolContent.HAMMER_CURSED.get(),
                harvestfestival.tools.ToolContent.HAMMER_BLESSED.get(), harvestfestival.tools.ToolContent.HAMMER_MYTHIC.get())) {
            var modifiers = net.minecraft.world.item.component.ItemAttributeModifiers.builder()
                    .add(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE,
                            new net.minecraft.world.entity.ai.attributes.AttributeModifier(
                                    net.minecraft.world.item.Item.BASE_ATTACK_DAMAGE_ID, item.tier().hammerDamage(),
                                    net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE),
                            net.minecraft.world.entity.EquipmentSlotGroup.MAINHAND)
                    .add(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_SPEED,
                            new net.minecraft.world.entity.ai.attributes.AttributeModifier(
                                    net.minecraft.world.item.Item.BASE_ATTACK_SPEED_ID, item.tier().hammerSpeed(),
                                    net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE),
                            net.minecraft.world.entity.EquipmentSlotGroup.MAINHAND)
                    .build();
            item.builtInRegistryHolder().bindComponents(DataComponentMap.builder()
                    .set(DataComponents.MAX_STACK_SIZE, 1)
                    .set(DataComponents.MAX_DAMAGE, item.tier().durability())
                    .set(DataComponents.DAMAGE, 0)
                    .set(DataComponents.ATTRIBUTE_MODIFIERS, modifiers)
                    .build());
        }
        for (var item : List.of(
                net.minecraft.world.item.Items.OAK_LOG, net.minecraft.world.item.Items.STONE,
                net.minecraft.world.item.Items.WOODEN_AXE, net.minecraft.world.item.Items.STONE_AXE,
                net.minecraft.world.item.Items.IRON_AXE, net.minecraft.world.item.Items.GOLDEN_AXE,
                net.minecraft.world.item.Items.DIAMOND_AXE, net.minecraft.world.item.Items.IRON_PICKAXE,
                harvestfestival.quests.QuestContent.QUEST_BOARD_ITEM.get())) {
            item.builtInRegistryHolder().bindComponents(DataComponentMap.builder().set(DataComponents.MAX_STACK_SIZE, 64).build());
        }
        for (var item : List.of(harvestfestival.tools.ToolContent.WATERING_CAN.get(), harvestfestival.tools.ToolContent.WATERING_CAN_COPPER.get(),
                harvestfestival.tools.ToolContent.WATERING_CAN_SILVER.get(), harvestfestival.tools.ToolContent.WATERING_CAN_GOLD.get(), harvestfestival.tools.ToolContent.WATERING_CAN_MYSTRIL.get(),
                harvestfestival.tools.ToolContent.WATERING_CAN_CURSED.get(), harvestfestival.tools.ToolContent.WATERING_CAN_BLESSED.get(), harvestfestival.tools.ToolContent.WATERING_CAN_MYTHIC.get(),
                harvestfestival.npcs.NpcContent.BLUE_FEATHER.get(),
                harvestfestival.knowledge.KnowledgeContent.STATS_BOOK.get(),
                harvestfestival.knowledge.KnowledgeContent.MAILBOX_ITEM.get(),
                harvestfestival.buildings.BuildingContent.BLUEPRINT.get(),
                harvestfestival.shipping.ShippingContent.BASKET_ITEM.get())) {
            item.builtInRegistryHolder().bindComponents(DataComponentMap.builder().set(DataComponents.MAX_STACK_SIZE, 1).build());
        }
    }
    public static MultiPackResourceManager manager(Path... paths) {
        return new MultiPackResourceManager(PackType.SERVER_DATA, java.util.Arrays.stream(paths)
                .<net.minecraft.server.packs.PackResources>map(path -> new PathPackResources(
                        new PackLocationInfo(path.toString(), Component.literal("Crop test"), PackSource.DEFAULT, Optional.empty()), path)).toList());
    }
    public static CropDefinition turnip() { return CropDefinitions.INSTANCE.get(net.minecraft.resources.Identifier.parse("harvestfestival:turnip")); }
    public static CropDefinition cucumber() { return CropDefinitions.INSTANCE.get(net.minecraft.resources.Identifier.parse("harvestfestival:cucumber")); }
    public void close() {
        TreeDefinitions.INSTANCE.apply(new TreeDefinitions.Data(Map.of(), OrchardSettings.DEFAULT), null, null);
        CropDefinitions.INSTANCE.apply(Map.of(), null, null);
        BuiltInRegistries.BLOCK.prepareTagReload(new TagLoader.LoadResult<>(Registries.BLOCK, blocks)).apply();
        BuiltInRegistries.ITEM.prepareTagReload(new TagLoader.LoadResult<>(Registries.ITEM, items)).apply();
        manager.close();
    }
}
