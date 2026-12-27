package harvestfestival.animals;

import harvestfestival.core.SizeableContract;
import harvestfestival.core.SizeableSize;
import javax.annotation.Nullable;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.level.Level;

/** Single-item animal product backed by the {@code harvestfestival:size} DataComponent. */
public class SizeableProductItem extends Item {
    public enum ProductType {
        EGG,
        MILK,
        WOOL
    }

    private final ProductType productType;

    public SizeableProductItem(ProductType productType, Properties properties) {
        super(properties);
        this.productType = productType;
    }

    public ProductType productType() {
        return this.productType;
    }

    @Nullable
    public static FoodProperties foodPropertiesFor(ProductType type, SizeableSize size) {
        SizeableSize resolved = size == null ? SizeableSize.SMALL : size;
        return switch (type) {
            case EGG -> new FoodProperties.Builder()
                    .nutrition(3 + resolved.ordinal())
                    .saturationModifier(0.8F)
                    .build();
            case MILK -> new FoodProperties.Builder()
                    .nutrition(2 + resolved.ordinal())
                    .saturationModifier(0.6F)
                    .build();
            case WOOL -> null;
        };
    }

    public static ItemStack createStack(SizeableProductItem item, SizeableSize size, int count) {
        ItemStack stack = new ItemStack(item, Math.max(1, count));
        SizeableSize resolved = size == null ? SizeableSize.SMALL : size;
        SizeableContract.withSize(stack, resolved);
        applyFoodComponent(stack, item.productType(), resolved);
        return stack;
    }

    public static void applyFoodComponent(ItemStack stack, ProductType type, SizeableSize size) {
        FoodProperties food = foodPropertiesFor(type, size);
        if (food != null) {
            stack.set(DataComponents.FOOD, food);
            stack.set(DataComponents.CONSUMABLE, Consumables.DEFAULT_FOOD);
        }
    }

    private void syncFoodComponent(ItemStack stack) {
        if (this.productType != ProductType.WOOL) {
            applyFoodComponent(stack, this.productType, SizeableContract.getSize(stack));
        }
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        syncFoodComponent(player.getItemInHand(hand));
        return super.use(level, player, hand);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity livingEntity) {
        syncFoodComponent(stack);
        return super.finishUsingItem(stack, level, livingEntity);
    }

    @Override
    public Component getName(ItemStack stack) {
        SizeableSize size = SizeableContract.getSize(stack);
        return Component.translatable(
                "harvestfestival.sizeable.format",
                Component.translatable("harvestfestival.sizeable." + size.getSerializedName()),
                Component.translatable(this.getDescriptionId()));
    }
}
