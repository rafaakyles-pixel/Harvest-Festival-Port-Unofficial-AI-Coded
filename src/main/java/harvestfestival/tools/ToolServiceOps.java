package harvestfestival.tools;

import java.util.List;
import java.util.Optional;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ShearsItem;

/**
 * Single source of truth for HF tool families, repair/upgrade/blessing tables,
 * component-preserving conversions, and Jade's initial vanilla tool trades.
 */
public final class ToolServiceOps {
    public static final Identifier JUNK_ORE = Identifier.parse("harvestfestival:junk_ore");
    public static final Identifier COPPER_INGOT = Identifier.withDefaultNamespace("copper_ingot");
    public static final Identifier SILVER = Identifier.parse("harvestfestival:silver");
    public static final Identifier GOLD_INGOT = Identifier.withDefaultNamespace("gold_ingot");
    public static final Identifier MYSTRIL = Identifier.parse("harvestfestival:mystril");
    public static final Identifier MYTHIC_STONE = Identifier.parse("harvestfestival:mythic_stone");

    public static final Identifier BASIC_HOE_ID = Identifier.parse("harvestfestival:hoe");
    public static final Identifier BASIC_WATERING_CAN_ID = Identifier.parse("harvestfestival:watering_can");
    public static final Identifier BASIC_SICKLE_ID = Identifier.parse("harvestfestival:sickle");

    public static final double UPGRADE_REQUIRED_LEVEL = 100.0D;

    /** The 5 active HF tool families (ordered to match NoteRender cycling without fishing_rod). */
    public enum ToolFamily {
        HAMMER,
        WATERING_CAN,
        AXE,
        HOE,
        SICKLE;

        public static final List<ToolFamily> ALL = List.of(HAMMER, WATERING_CAN, AXE, HOE, SICKLE);

        public Item itemFor(ToolTier tier) {
            return switch (this) {
                case HAMMER -> switch (tier) {
                    case BASIC -> ToolContent.HAMMER.get();
                    case COPPER -> ToolContent.HAMMER_COPPER.get();
                    case SILVER -> ToolContent.HAMMER_SILVER.get();
                    case GOLD -> ToolContent.HAMMER_GOLD.get();
                    case MYSTRIL -> ToolContent.HAMMER_MYSTRIL.get();
                    case CURSED -> ToolContent.HAMMER_CURSED.get();
                    case BLESSED -> ToolContent.HAMMER_BLESSED.get();
                    case MYTHIC -> ToolContent.HAMMER_MYTHIC.get();
                };
                case WATERING_CAN -> switch (tier) {
                    case BASIC -> ToolContent.WATERING_CAN.get();
                    case COPPER -> ToolContent.WATERING_CAN_COPPER.get();
                    case SILVER -> ToolContent.WATERING_CAN_SILVER.get();
                    case GOLD -> ToolContent.WATERING_CAN_GOLD.get();
                    case MYSTRIL -> ToolContent.WATERING_CAN_MYSTRIL.get();
                    case CURSED -> ToolContent.WATERING_CAN_CURSED.get();
                    case BLESSED -> ToolContent.WATERING_CAN_BLESSED.get();
                    case MYTHIC -> ToolContent.WATERING_CAN_MYTHIC.get();
                };
                case AXE -> switch (tier) {
                    case BASIC -> ToolContent.AXE.get();
                    case COPPER -> ToolContent.AXE_COPPER.get();
                    case SILVER -> ToolContent.AXE_SILVER.get();
                    case GOLD -> ToolContent.AXE_GOLD.get();
                    case MYSTRIL -> ToolContent.AXE_MYSTRIL.get();
                    case CURSED -> ToolContent.AXE_CURSED.get();
                    case BLESSED -> ToolContent.AXE_BLESSED.get();
                    case MYTHIC -> ToolContent.AXE_MYTHIC.get();
                };
                case HOE -> switch (tier) {
                    case BASIC -> ToolContent.HOE.get();
                    case COPPER -> ToolContent.HOE_COPPER.get();
                    case SILVER -> ToolContent.HOE_SILVER.get();
                    case GOLD -> ToolContent.HOE_GOLD.get();
                    case MYSTRIL -> ToolContent.HOE_MYSTRIL.get();
                    case CURSED -> ToolContent.HOE_CURSED.get();
                    case BLESSED -> ToolContent.HOE_BLESSED.get();
                    case MYTHIC -> ToolContent.HOE_MYTHIC.get();
                };
                case SICKLE -> switch (tier) {
                    case BASIC -> ToolContent.SICKLE.get();
                    case COPPER -> ToolContent.SICKLE_COPPER.get();
                    case SILVER -> ToolContent.SICKLE_SILVER.get();
                    case GOLD -> ToolContent.SICKLE_GOLD.get();
                    case MYSTRIL -> ToolContent.SICKLE_MYSTRIL.get();
                    case CURSED -> ToolContent.SICKLE_CURSED.get();
                    case BLESSED -> ToolContent.SICKLE_BLESSED.get();
                    case MYTHIC -> ToolContent.SICKLE_MYTHIC.get();
                };
            };
        }
    }

    public record JadeTradeMatch(Identifier rewardItemId, String dialogueKey) {}

    private ToolServiceOps() {}

    public static Optional<ToolFamily> familyOf(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return Optional.empty();
        }
        return switch (stack.getItem()) {
            case HammerItem ignored -> Optional.of(ToolFamily.HAMMER);
            case WateringCanItem ignored -> Optional.of(ToolFamily.WATERING_CAN);
            case AxeItem ignored -> Optional.of(ToolFamily.AXE);
            case HoeItem ignored -> Optional.of(ToolFamily.HOE);
            case SickleItem ignored -> Optional.of(ToolFamily.SICKLE);
            default -> Optional.empty();
        };
    }

    public static boolean isDamageableTool(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        return switch (stack.getItem()) {
            case HoeItem ignored -> true;
            case SickleItem ignored -> true;
            case AxeItem ignored -> true;
            case HammerItem ignored -> true;
            default -> false;
        };
    }

    public static double masteryLevel(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return 0.0D;
        }
        if (stack.getItem() instanceof SickleItem sickle) {
            SickleState state = SickleState.get(stack);
            return state.validFor(sickle.tier()) ? state.level() : 0.0D;
        }
        ToolTier tier = ToolContent.tierOf(stack);
        if (tier == null) {
            return 0.0D;
        }
        FarmToolState state = FarmToolState.get(stack);
        return state.validFor(tier) ? state.level() : 0.0D;
    }

    public static long repairCost(ToolTier tier) {
        if (tier == null) {
            return 0L;
        }
        return switch (tier) {
            case BASIC -> 250L;
            case COPPER -> 500L;
            case SILVER -> 1000L;
            case GOLD -> 2000L;
            case MYSTRIL -> 4000L;
            case MYTHIC -> 20000L;
            case CURSED, BLESSED -> 0L;
        };
    }

    public static Optional<Identifier> repairMaterial(ToolTier tier) {
        if (tier == null) {
            return Optional.empty();
        }
        return switch (tier) {
            case BASIC -> Optional.of(JUNK_ORE);
            case COPPER -> Optional.of(COPPER_INGOT);
            case SILVER -> Optional.of(SILVER);
            case GOLD -> Optional.of(GOLD_INGOT);
            case MYSTRIL -> Optional.of(MYSTRIL);
            case MYTHIC -> Optional.of(MYTHIC_STONE);
            case CURSED, BLESSED -> Optional.empty();
        };
    }

    public static boolean canBlacksmithRepair(ItemStack stack) {
        if (!isDamageableTool(stack) || stack.getDamageValue() <= 0) {
            return false;
        }
        ToolTier tier = ToolContent.tierOf(stack);
        return tier != null && repairCost(tier) > 0L && repairMaterial(tier).isPresent();
    }

    public static ItemStack createRepairedCopy(ItemStack stack) {
        ItemStack copy = stack.copyWithCount(1);
        copy.setDamageValue(0);
        return copy;
    }

    public static Optional<ToolTier> nextUpgradeTier(ToolTier tier) {
        if (tier == null) {
            return Optional.empty();
        }
        return switch (tier) {
            case BASIC -> Optional.of(ToolTier.COPPER);
            case COPPER -> Optional.of(ToolTier.SILVER);
            case SILVER -> Optional.of(ToolTier.GOLD);
            case GOLD -> Optional.of(ToolTier.MYSTRIL);
            case BLESSED -> Optional.of(ToolTier.MYTHIC);
            case MYSTRIL, CURSED, MYTHIC -> Optional.empty();
        };
    }

    public static long upgradeCost(ToolTier tier) {
        if (tier == null) {
            return 0L;
        }
        return switch (tier) {
            case BASIC -> 2500L;
            case COPPER -> 5000L;
            case SILVER -> 10000L;
            case GOLD -> 20000L;
            case BLESSED -> 100000L;
            case MYSTRIL, CURSED, MYTHIC -> 0L;
        };
    }

    public static Optional<Identifier> upgradeMaterial(ToolTier tier) {
        if (tier == null) {
            return Optional.empty();
        }
        return switch (tier) {
            case BASIC -> Optional.of(COPPER_INGOT);
            case COPPER -> Optional.of(SILVER);
            case SILVER -> Optional.of(GOLD_INGOT);
            case GOLD -> Optional.of(MYSTRIL);
            case BLESSED -> Optional.of(MYTHIC_STONE);
            case MYSTRIL, CURSED, MYTHIC -> Optional.empty();
        };
    }

    public static int upgradeMaterialCount(ToolTier tier) {
        if (tier == null) {
            return 0;
        }
        return switch (tier) {
            case BASIC, COPPER, SILVER -> 10;
            case GOLD -> 5;
            case BLESSED -> 1;
            case MYSTRIL, CURSED, MYTHIC -> 0;
        };
    }

    public static boolean canUpgradeTier(ItemStack stack) {
        ToolTier tier = ToolContent.tierOf(stack);
        return tier != null
                && familyOf(stack).isPresent()
                && nextUpgradeTier(tier).isPresent()
                && upgradeCost(tier) > 0L
                && upgradeMaterialCount(tier) > 0
                && upgradeMaterial(tier).isPresent();
    }

    public static Optional<ItemStack> createUpgradedTool(ItemStack stack) {
        Optional<ToolFamily> family = familyOf(stack);
        ToolTier tier = ToolContent.tierOf(stack);
        if (family.isEmpty() || tier == null) {
            return Optional.empty();
        }
        Optional<ToolTier> next = nextUpgradeTier(tier);
        return next.map(target -> new ItemStack(family.get().itemFor(target), 1));
    }

    public static boolean isCursedTool(ItemStack stack) {
        return !stack.isEmpty() && ToolContent.tierOf(stack) == ToolTier.CURSED;
    }

    /**
     * Converts a CURSED HF tool into its BLESSED counterpart while preserving only the
     * item's component patch (level, charge, water, damage, enchantments, custom name),
     * never overwriting the target item's default ITEM_NAME, ITEM_MODEL, or attributes.
     */
    public static Optional<ItemStack> createBlessedCopy(ItemStack cursedStack) {
        if (!isCursedTool(cursedStack)) {
            return Optional.empty();
        }
        Optional<ToolFamily> family = familyOf(cursedStack);
        if (family.isEmpty()) {
            return Optional.empty();
        }
        Item blessedItem = family.get().itemFor(ToolTier.BLESSED);
        ItemStack blessed = new ItemStack(blessedItem, 1);
        blessed.applyComponents(cursedStack.getComponentsPatch());
        return Optional.of(blessed);
    }

    public static boolean isDamagedBlessedTool(ItemStack stack) {
        return isDamageableTool(stack)
                && ToolContent.tierOf(stack) == ToolTier.BLESSED
                && stack.getDamageValue() > 0;
    }

    /** Matches Jade's initial vanilla tool trades (hoe, empty bucket, shears). */
    public static Optional<JadeTradeMatch> matchJadeTrade(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return Optional.empty();
        }
        if (ToolContent.tierOf(stack) != null) {
            return Optional.empty();
        }
        if (stack.is(ItemTags.HOES)) {
            return Optional.of(new JadeTradeMatch(BASIC_HOE_ID, "harvestfestival.quest.trade.tools.hoe"));
        }
        if (stack.is(Items.BUCKET)) {
            return Optional.of(new JadeTradeMatch(BASIC_WATERING_CAN_ID, "harvestfestival.quest.trade.tools.wateringcan"));
        }
        if (stack.is(Items.SHEARS) || stack.getItem() instanceof ShearsItem) {
            return Optional.of(new JadeTradeMatch(BASIC_SICKLE_ID, "harvestfestival.quest.trade.tools.sickle"));
        }
        return Optional.empty();
    }
}
