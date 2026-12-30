package harvestfestival.tools;

import harvestfestival.core.SmashableContract;
import java.util.function.Consumer;
import java.util.function.IntUnaryOperator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.block.state.BlockState;

/** Base class for non-chargeable smashing tools (Axe and Hammer), faithful to 1.12.2 ItemToolSmashing. */
public abstract class SmashingToolItem extends Item {
    private final ToolTier tier;

    protected SmashingToolItem(Properties properties, ToolTier tier, float attackDamage, float attackSpeed) {
        super(properties.attributes(ItemAttributeModifiers.builder()
                .add(Attributes.ATTACK_DAMAGE, new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID,
                        attackDamage, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                .add(Attributes.ATTACK_SPEED, new AttributeModifier(Item.BASE_ATTACK_SPEED_ID,
                        attackSpeed, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                .build()));
        this.tier = tier;
    }

    public ToolTier tier() {
        return tier;
    }

    public abstract SmashableContract.ToolType smashToolType();

    public abstract boolean isEffectiveOn(BlockState state);

    public static boolean canUse(ItemStack stack) {
        return !stack.isEmpty()
                && stack.getItem() instanceof SmashingToolItem tool
                && canUse(stack, tool.tier);
    }

    public static boolean canUse(ItemStack stack, ToolTier tier) {
        return !stack.isEmpty()
                && FarmToolState.get(stack).validFor(tier)
                && stack.getDamageValue() < tier.durability();
    }

    public static SmashableContract.ToolMatch resolve(ItemInstance tool) {
        if (tool == null || !(tool.typeHolder().value() instanceof SmashingToolItem smashing)) {
            return null;
        }
        int damage = tool.getOrDefault(DataComponents.DAMAGE, 0);
        FarmToolState state = tool.getOrDefault(ToolContent.FARM_TOOL_STATE.get(), FarmToolState.NEW);
        boolean usable = state.validFor(smashing.tier) && damage < smashing.tier.durability();
        return new SmashableContract.ToolMatch(smashing.smashToolType(), smashing.tier.toolLevel(), usable);
    }

    public static boolean allowsTierHarvest(ToolTier tier, BlockState state) {
        return switch (tier) {
            case BASIC -> !state.is(BlockTags.INCORRECT_FOR_STONE_TOOL);
            case COPPER -> !state.is(BlockTags.INCORRECT_FOR_IRON_TOOL);
            case SILVER -> !state.is(BlockTags.INCORRECT_FOR_DIAMOND_TOOL);
            case GOLD, MYSTRIL, CURSED, BLESSED, MYTHIC -> !state.is(BlockTags.INCORRECT_FOR_NETHERITE_TOOL);
        };
    }

    public float efficiency(ItemStack stack) {
        float base = tier.efficiency();
        double level = FarmToolState.get(stack).level();
        return (float) Math.max(base, ((level + 1.0D) / 50.0D) * base);
    }

    @Override
    public float getDestroySpeed(ItemStack stack, BlockState state) {
        if (!canUse(stack, tier)) {
            return 0.05F;
        }
        return isEffectiveOn(state) ? efficiency(stack) : 1.0F;
    }

    @Override
    public boolean isCorrectToolForDrops(ItemStack stack, BlockState state) {
        return canUse(stack, tier) && isEffectiveOn(state) && allowsTierHarvest(tier, state);
    }

    public static boolean performTask(
            ItemStack stack,
            ToolTier tier,
            boolean creative,
            ToolEffortSettings.Rule rule,
            IntUnaryOperator durabilityChange,
            Consumer<Float> exhaustion) {
        if (!canUse(stack, tier)) {
            return false;
        }
        if (creative) {
            return true;
        }
        stack.set(ToolContent.FARM_TOOL_STATE.get(), FarmToolState.get(stack).advance(tier));
        if (rule == null || !rule.consumeHunger()) {
            return true;
        }
        exhaustion.accept(4F / rule.actionsPerHalfHaunch() * tier.smashingEffort());
        // Keep broken tool in inventory at max damage (never call hurtAndBreak).
        int delta = Math.max(0, durabilityChange.applyAsInt(1));
        stack.setDamageValue(Math.min(tier.durability(), stack.getDamageValue() + delta));
        return true;
    }

    protected boolean mineOrdinaryBlock(
            ItemStack stack,
            ServerLevel level,
            ServerPlayer player,
            BlockState state,
            BlockPos pos) {
        if (player.isCreative() || !canUse(stack, tier)) {
            return true;
        }
        if (isEffectiveOn(state)) {
            stack.set(ToolContent.FARM_TOOL_STATE.get(), FarmToolState.get(stack).advance(tier));
        }
        if (state.getDestroySpeed(level, pos) != 0.0F) {
            int delta = Math.max(0, EnchantmentHelper.processDurabilityChange(level, stack, 1));
            stack.setDamageValue(Math.min(tier.durability(), stack.getDamageValue() + delta));
        }
        return true;
    }
}
