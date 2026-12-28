package harvestfestival.core;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

/** Shared gameplay tag keys with zero system-level dependencies. */
public final class HfTags {
    public static final TagKey<Block> CROPS = TagKey.create(
            Registries.BLOCK, Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "crops"));
    public static final TagKey<Block> CROP_SOILS = TagKey.create(
            Registries.BLOCK, Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "crop_soils"));
    public static final TagKey<Block> GREENHOUSE_GLASS = TagKey.create(
            Registries.BLOCK, Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "greenhouse_glass"));
    public static final TagKey<Item> SICKLES = TagKey.create(
            Registries.ITEM, Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "sickles"));
    public static final TagKey<Item> AXES = TagKey.create(
            Registries.ITEM, Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "axes"));
    public static final TagKey<Item> HAMMERS = TagKey.create(
            Registries.ITEM, Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "hammers"));
    public static final TagKey<Block> SMASHABLE_AXE = TagKey.create(
            Registries.BLOCK, Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "smashable/axe"));
    public static final TagKey<Block> SMASHABLE_HAMMER = TagKey.create(
            Registries.BLOCK, Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "smashable/hammer"));
    public static final TagKey<Block> HAMMER_MINEABLE_STONE = TagKey.create(
            Registries.BLOCK, Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "hammer_mineable_stone"));
    public static final TagKey<Block> NATURE_BLOCKS = TagKey.create(
            Registries.BLOCK, Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "nature"));
    public static final TagKey<Item> NATURE_ITEMS = TagKey.create(
            Registries.ITEM, Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "nature"));
    public static final TagKey<Block> GATHERING_SPAWN_SOIL = TagKey.create(
            Registries.BLOCK, Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "gathering_spawn_soil"));
    public static final TagKey<Item> ANIMAL_FOOD_GRASS = TagKey.create(
            Registries.ITEM, Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "animal_food/grass"));
    public static final TagKey<Block> ANIMAL_EDIBLE_GRASS = TagKey.create(
            Registries.BLOCK, Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "animal_edible_grass"));
    public static final TagKey<Item> ANIMAL_FOOD_SEED = TagKey.create(
            Registries.ITEM, Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "animal_food/seed"));
    public static final TagKey<EntityType<?>> DOMESTICATABLE_COWS = TagKey.create(
            Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "domesticatable/cow"));
    public static final TagKey<EntityType<?>> DOMESTICATABLE_SHEEP = TagKey.create(
            Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "domesticatable/sheep"));
    public static final TagKey<EntityType<?>> DOMESTICATABLE_CHICKENS = TagKey.create(
            Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "domesticatable/chicken"));
    public static final TagKey<Item> ORES = TagKey.create(
            Registries.ITEM, Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "ores"));
    public static final TagKey<Item> MATERIALS = TagKey.create(
            Registries.ITEM, Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "materials"));
    public static final TagKey<Item> UPGRADE_COPPER = TagKey.create(
            Registries.ITEM, Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "upgrade_materials/copper"));
    public static final TagKey<Item> UPGRADE_SILVER = TagKey.create(
            Registries.ITEM, Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "upgrade_materials/silver"));
    public static final TagKey<Item> UPGRADE_GOLD = TagKey.create(
            Registries.ITEM, Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "upgrade_materials/gold"));
    public static final TagKey<Item> UPGRADE_MYSTRIL = TagKey.create(
            Registries.ITEM, Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "upgrade_materials/mystril"));
    public static final TagKey<Item> UPGRADE_MYTHIC = TagKey.create(
            Registries.ITEM, Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "upgrade_materials/mythic"));

    private HfTags() {}
}
