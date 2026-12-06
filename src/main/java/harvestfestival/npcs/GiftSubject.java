package harvestfestival.npcs;

import java.util.Objects;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.block.EntityBlock;

/** Minimal view of a gifted ItemStack for pure evaluation and unit testing. */
public interface GiftSubject {
    Identifier itemId();

    boolean is(TagKey<Item> tag);

    boolean isDamageable();

    boolean placesBlockEntity();

    boolean hasEffect(Identifier effectId);

    static GiftSubject of(ItemStack stack) {
        Objects.requireNonNull(stack, "stack");
        return new GiftSubject() {
            @Override
            public Identifier itemId() {
                return BuiltInRegistries.ITEM.getKey(stack.getItem());
            }

            @Override
            public boolean is(TagKey<Item> tag) {
                return stack.is(tag);
            }

            @Override
            public boolean isDamageable() {
                return stack.isDamageableItem();
            }

            @Override
            public boolean placesBlockEntity() {
                return stack.getItem() instanceof BlockItem blockItem && blockItem.getBlock() instanceof EntityBlock;
            }

            @Override
            public boolean hasEffect(Identifier effectId) {
                PotionContents contents = stack.get(DataComponents.POTION_CONTENTS);
                if (contents == null) {
                    return false;
                }
                for (MobEffectInstance effect : contents.getAllEffects()) {
                    if (effect.getEffect().is(effectId)) {
                        return true;
                    }
                }
                return false;
            }
        };
    }
}
