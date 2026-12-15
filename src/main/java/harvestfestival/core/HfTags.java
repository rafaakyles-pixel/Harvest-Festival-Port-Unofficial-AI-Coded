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
    public static final TagKey<Item> SICKLES = TagKey.create(
            Registries.ITEM, Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "sickles"));

    private HfTags() {}
}
