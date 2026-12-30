package harvestfestival.quests;

import java.util.Optional;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;

/**
 * Decoupled bridge allowing {@code harvestfestival.quests} to inspect and transform
 * HF tools without depending on {@code harvestfestival.tools} or {@code harvestfestival.mining}.
 */
public interface ToolServiceBridge {
    record RepairSpec(long goldCost, Identifier materialId) {}

    record UpgradeSpec(long goldCost, Identifier materialId, int materialCount, ItemStack resultTool) {}

    record JadeTradeSpec(Identifier rewardItemId, String dialogueKey) {}

    ToolServiceBridge DEFAULT_NOOP = new ToolServiceBridge() {
        @Override
        public Optional<RepairSpec> resolveBlacksmithRepair(ItemStack stack) {
            return Optional.empty();
        }

        @Override
        public ItemStack createRepairedCopy(ItemStack stack) {
            return ItemStack.EMPTY;
        }

        @Override
        public double masteryLevel(ItemStack stack) {
            return 0.0D;
        }

        @Override
        public Optional<UpgradeSpec> resolveBlacksmithUpgrade(ItemStack stack) {
            return Optional.empty();
        }

        @Override
        public boolean isCursedTool(ItemStack stack) {
            return false;
        }

        @Override
        public Optional<ItemStack> createBlessedCopy(ItemStack cursedStack) {
            return Optional.empty();
        }

        @Override
        public boolean isDamagedBlessedTool(ItemStack stack) {
            return false;
        }

        @Override
        public Optional<JadeTradeSpec> matchJadeTrade(ItemStack stack) {
            return Optional.empty();
        }

        @Override
        public SoundEvent blessingSound() {
            return SoundEvents.PLAYER_LEVELUP;
        }
    };

    Optional<RepairSpec> resolveBlacksmithRepair(ItemStack stack);

    ItemStack createRepairedCopy(ItemStack stack);

    double masteryLevel(ItemStack stack);

    Optional<UpgradeSpec> resolveBlacksmithUpgrade(ItemStack stack);

    boolean isCursedTool(ItemStack stack);

    Optional<ItemStack> createBlessedCopy(ItemStack cursedStack);

    boolean isDamagedBlessedTool(ItemStack stack);

    Optional<JadeTradeSpec> matchJadeTrade(ItemStack stack);

    SoundEvent blessingSound();
}
