package harvestfestival.tools;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

public final class ToolEffortEvents {
    public static final int CURSED_INTERVAL_TICKS = 200;
    public static final int CURSED_DURATION_TICKS = 205;
    public static final int MAX_CURSED_STACKS = 3;

    private ToolEffortEvents() {}
    public static void register() {
        var bus = NeoForge.EVENT_BUS;
        bus.addListener(ToolEffortSettings::register);
        bus.addListener(ToolEffortEvents::beforeTick);
        bus.addListener(ToolEffortEvents::afterTick);
        bus.addListener(ToolEffortEvents::finishedUsing);
        bus.addListener(ToolEffortEvents::attack);
        bus.addListener(ToolEffortEvents::drops);
        bus.addListener(ToolEffortEvents::damage);
        bus.addListener(ToolSleep::canSleep);
        bus.addListener(ToolSleep::continueSleeping);
        bus.addListener(ToolSleep::finished);
        bus.addListener(ToolSleep::woke);
    }
    static void randomBlindness(ServerPlayer player) {
        if (ToolEffortSettings.INSTANCE.rule() != null && player.hasEffect(ToolEffects.EXHAUSTION)
                && player.getRandom().nextInt(256) == 0)
            ToolEffort.addLegacyEffect(player, MobEffects.BLINDNESS, 300, 0, true, false);
    }
    static int countDistinctCursedTools(Iterable<ItemStack> stacks) {
        Set<Item> found = new HashSet<>();
        for (ItemStack stack : stacks) {
            if (!stack.isEmpty() && ToolContent.tierOf(stack) == ToolTier.CURSED) {
                found.add(stack.getItem());
                if (found.size() >= MAX_CURSED_STACKS) {
                    return MAX_CURSED_STACKS;
                }
            }
        }
        return found.size();
    }

    static int cursedAmplifier(Iterable<ItemStack> stacks) {
        int count = countDistinctCursedTools(stacks);
        return count == 0 ? -1 : Math.min(MAX_CURSED_STACKS, count) - 1;
    }

    static void applyCursedTools(ServerPlayer player) {
        if (player.isCreative() || player.isSpectator()) {
            return;
        }
        Inventory inventory = player.getInventory();
        List<ItemStack> stacks = new ArrayList<>(Inventory.INVENTORY_SIZE + 1);
        for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) {
            stacks.add(inventory.getItem(i));
        }
        stacks.add(player.getOffhandItem());
        int amplifier = cursedAmplifier(stacks);
        if (amplifier >= 0) {
            var existing = player.getEffect(ToolEffects.CURSED);
            if (existing != null && existing.getAmplifier() != amplifier) {
                player.removeEffect(ToolEffects.CURSED);
            }
            player.addEffect(new MobEffectInstance(
                    ToolEffects.CURSED, CURSED_DURATION_TICKS, amplifier, true, false, true));
        }
    }

    public static void beforeTick(PlayerTickEvent.Pre event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            long gameTime = player.level().getGameTime();
            if (gameTime % 20 == 0) {
                randomBlindness(player);
            }
            if (gameTime % CURSED_INTERVAL_TICKS == 0) {
                applyCursedTools(player);
            }
        }
    }
    public static void afterTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player) randomBlindness(player);
    }
    public static void finishedUsing(LivingEntityUseItemEvent.Finish event) {
        if (ToolEffortSettings.INSTANCE.rule() == null || !(event.getEntity() instanceof ServerPlayer player)) return;
        int food = player.getFoodData().getFoodLevel();
        if (food > 2) player.removeEffect(ToolEffects.EXHAUSTION);
        if (food > 6) player.removeEffect(ToolEffects.FATIGUE);
    }
    public static void attack(AttackEntityEvent event) {
        var rule = ToolEffortSettings.INSTANCE.rule();
        if (rule != null && rule.attackFainting() && event.getEntity() instanceof ServerPlayer player) ToolEffort.consume(player, 0);
    }
    public static void drops(BlockDropsEvent event) {
        var rule = ToolEffortSettings.INSTANCE.rule();
        if (rule != null && rule.blockFainting() && event.getBreaker() instanceof ServerPlayer player) ToolEffort.consume(player, 0);
    }
    public static void damage(LivingIncomingDamageEvent event) {
        var rule = ToolEffortSettings.INSTANCE.rule();
        if (rule != null && rule.sleepHandlerEnabled() && event.getEntity() instanceof ServerPlayer player
                && player.isSleeping() && event.getSource().is(DamageTypes.STARVE)) event.setCanceled(true);
    }
}
