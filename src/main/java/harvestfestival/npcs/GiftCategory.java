package harvestfestival.npcs;

import com.mojang.serialization.Codec;
import harvestfestival.HarvestFestival;
import java.util.Locale;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.Item;

/** Item gift categories mapped to harvestfestival:gifts/<category> item tags. */
public enum GiftCategory implements StringRepresentable {
    VEGETABLE,
    FRUIT,
    MINERAL,
    MEAT,
    JUNK,
    FISH,
    FLOWER,
    BUILDING,
    MONSTER,
    GEM,
    KNOWLEDGE,
    PLANT,
    COOKING,
    MAGIC,
    HERB,
    MUSHROOM,
    WOOL,
    EGG,
    MILK,
    ART,
    MONEY;

    public static final Codec<GiftCategory> CODEC = StringRepresentable.fromEnum(GiftCategory::values);

    private final TagKey<Item> tag;

    GiftCategory() {
        this.tag = TagKey.create(
                Registries.ITEM,
                Identifier.fromNamespaceAndPath(HarvestFestival.MOD_ID, "gifts/" + name().toLowerCase(Locale.ROOT)));
    }

    public TagKey<Item> tag() {
        return tag;
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
