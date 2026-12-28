package harvestfestival.mining;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/** Harvest Festival mining material item with optional display name color (e.g. green for mythic_stone). */
public class MiningMaterialItem extends Item {
    private final @Nullable ChatFormatting nameColor;

    public MiningMaterialItem(Properties properties) {
        this(properties, null);
    }

    public MiningMaterialItem(Properties properties, @Nullable ChatFormatting nameColor) {
        super(properties);
        this.nameColor = nameColor;
    }

    public @Nullable ChatFormatting nameColor() {
        return nameColor;
    }

    @Override
    public Component getName(ItemStack stack) {
        Component base = super.getName(stack);
        return nameColor != null ? base.copy().withStyle(nameColor) : base;
    }
}
