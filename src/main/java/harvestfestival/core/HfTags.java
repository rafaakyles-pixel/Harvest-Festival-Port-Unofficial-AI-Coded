package harvestfestival.core;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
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

    private HfTags() {}
}
