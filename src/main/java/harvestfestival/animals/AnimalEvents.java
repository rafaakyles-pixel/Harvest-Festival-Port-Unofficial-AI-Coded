package harvestfestival.animals;

import harvestfestival.core.BasketContract;
import harvestfestival.core.HfCore;
import harvestfestival.player.PlayerTracking;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.chicken.Chicken;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ShearsItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** Handles player interactions, animal tools/treats, poultry carrying, damage protection, and tracking sync. */
public final class AnimalEvents {
    public static final Identifier CARE_COWS_NOTE =
            Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "care_cows");
    public static final Identifier CARE_SHEEP_NOTE =
            Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "care_sheep");
    public static final Identifier CARE_CHICKENS_NOTE =
            Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "care_chickens");
    public static final Identifier CARE_HAPPINESS_NOTE =
            Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "care_happiness");
    public static final Identifier CARE_STRESS_NOTE =
            Identifier.fromNamespaceAndPath(HfCore.MOD_ID, "care_stress");

    private static final int HURT_REGENERATION_TICKS = 200;
    private static final TagKey<Item> COMMON_SHEARS =
            TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("c", "tools/shear"));

    private AnimalEvents() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener(AnimalEvents::onEntityInteract);
        NeoForge.EVENT_BUS.addListener(AnimalEvents::onRightClickBlock);
        NeoForge.EVENT_BUS.addListener(AnimalEvents::onEntityAttackedByPlayer);
        NeoForge.EVENT_BUS.addListener(AnimalEvents::onIncomingDamage);
        NeoForge.EVENT_BUS.addListener(AnimalEvents::onStartTracking);
        NeoForge.EVENT_BUS.addListener(AnimalEvents::onEntityJoinLevel);
        NeoForge.EVENT_BUS.addListener(AnimalEvents::onEntityTick);
        NeoForge.EVENT_BUS.addListener(AnimalEvents::onPlayerLoggedOut);
        NeoForge.EVENT_BUS.addListener(AnimalEvents::onPlayerChangedDimension);
        NeoForge.EVENT_BUS.addListener(AnimalEvents::onLivingDeath);
    }

    public static boolean isShears(ItemStack stack) {
        return stack != null && !stack.isEmpty()
                && (stack.is(Items.SHEARS) || stack.getItem() instanceof ShearsItem || stack.is(COMMON_SHEARS));
    }

    public static boolean canShearManagedSheep(boolean isBaby, boolean isSheared, AnimalStats stats) {
        return !isBaby && !isSheared && stats != null && stats.canProduce();
    }

    public static List<Identifier> careNotesFor(AnimalSpecies species) {
        if (species == null) {
            return List.of();
        }
        Identifier speciesNote = switch (species) {
            case COW -> CARE_COWS_NOTE;
            case SHEEP -> CARE_SHEEP_NOTE;
            case CHICKEN -> CARE_CHICKENS_NOTE;
        };
        return List.of(speciesNote, CARE_HAPPINESS_NOTE, CARE_STRESS_NOTE);
    }

    public static void learnCareNotes(Player player, AnimalSpecies species) {
        if (player instanceof ServerPlayer serverPlayer && species != null) {
            PlayerTracking.learnNotes(serverPlayer, careNotesFor(species));
        }
    }

    /** Spawns a shop-purchased animal at the player: poultry carried on head, livestock leashed. */
    public static boolean spawnPurchasedAnimal(ServerPlayer player, Identifier entityId) {
        if (player == null || entityId == null || !(player.level() instanceof ServerLevel serverLevel)) {
            return false;
        }
        Entity entity;
        if (entityId.equals(BuiltInRegistries.ENTITY_TYPE.getKey(AnimalContent.COW.get()))) {
            entity = new HfCowEntity(AnimalContent.COW.get(), serverLevel);
        } else if (entityId.equals(BuiltInRegistries.ENTITY_TYPE.getKey(AnimalContent.SHEEP.get()))) {
            entity = new HfSheepEntity(AnimalContent.SHEEP.get(), serverLevel);
        } else if (entityId.equals(BuiltInRegistries.ENTITY_TYPE.getKey(AnimalContent.CHICKEN.get()))) {
            entity = new HfChickenEntity(AnimalContent.CHICKEN.get(), serverLevel);
        } else {
            Optional<EntityType<?>> typeOpt = BuiltInRegistries.ENTITY_TYPE.getOptional(entityId);
            if (typeOpt.isEmpty()) {
                return false;
            }
            entity = typeOpt.get().create(serverLevel, EntitySpawnReason.EVENT);
        }
        if (entity == null) {
            return false;
        }
        entity.setPos(player.getX(), player.getY(), player.getZ());
        if (entity instanceof Mob mob) {
            mob.setPersistenceRequired();
        }
        Optional<AnimalSpecies> speciesOpt = AnimalSpecies.resolveForEntity(entity);
        AnimalStats stats = null;
        if (speciesOpt.isPresent()) {
            stats = AnimalStats.createDefault(speciesOpt.get(), player.getUUID());
            AnimalContent.setStats(entity, stats);
        }
        if (!serverLevel.addFreshEntity(entity)) {
            return false;
        }
        if (entity instanceof Animal animal && stats != null) {
            AnimalNetwork.syncToTracking(animal, stats);
            if (stats.species().isPoultry()) {
                if (!CarriedPoultry.isCarrying(player)) {
                    CarriedPoultry.tryPickup(player, animal);
                }
            } else if (animal.canBeLeashed()) {
                animal.setLeashedTo(player, true);
            }
        } else if (entity instanceof Leashable leashable && leashable.canBeLeashed()) {
            leashable.setLeashedTo(player, true);
        }
        return true;
    }

    private static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        Player player = event.getEntity();
        Entity target = event.getTarget();
        ItemStack stack = event.getItemStack();

        // Intercept shearing on domesticated vanilla sheep (both hands) so they drop HF sizeable wool.
        if (target instanceof Sheep sheep
                && !AnimalSpecies.isHfEntity(sheep)
                && AnimalContent.isManaged(sheep)
                && isShears(stack)) {
            AnimalStats stats = AnimalContent.getStats(sheep);
            if (!canShearManagedSheep(sheep.isBaby(), sheep.isSheared(), stats)) {
                event.setCancellationResult(InteractionResult.PASS);
                event.setCanceled(true);
                return;
            }
            if (sheep.level() instanceof ServerLevel serverLevel) {
                ItemStack wool = SizeableProductItem.createStack(
                        AnimalContent.WOOL.get(), stats.rollProductSize(sheep.getRandom()), stats.productsPerDay());
                ItemStack leftover = BasketContract.tryAutoStore(player, wool);
                if (!leftover.isEmpty()) {
                    ItemEntity dropped = sheep.spawnAtLocation(serverLevel, leftover, 1.0F);
                    if (dropped != null) {
                        dropped.setDeltaMovement(dropped.getDeltaMovement().add(
                                (sheep.getRandom().nextFloat() - sheep.getRandom().nextFloat()) * 0.1F,
                                sheep.getRandom().nextFloat() * 0.05F,
                                (sheep.getRandom().nextFloat() - sheep.getRandom().nextFloat()) * 0.1F));
                    }
                }
                sheep.setSheared(true);
                sheep.gameEvent(GameEvent.SHEAR, player);
                stack.hurtAndBreak(1, player, event.getHand().asEquipmentSlot());
                AnimalStats updated = stats.recordProduced(stats.productsPerDay());
                AnimalContent.setStats(sheep, updated);
                AnimalNetwork.syncToTracking(sheep, updated);
                AnimalNetwork.broadcastHappiness(sheep, AnimalSpecies.SHEEP.relationshipBonus(AnimalAction.CLAIM_PRODUCT));
                serverLevel.playSound(null, sheep, SoundEvents.SHEEP_SHEAR, SoundSource.PLAYERS, 1.0F, 1.0F);
            }
            event.setCancellationResult(InteractionResult.SUCCESS);
            event.setCanceled(true);
            return;
        }

        if (event.getHand() != InteractionHand.MAIN_HAND) {
            return;
        }

        if (stack.getItem() instanceof RanchTagItem) {
            InteractionResult result = RanchTagItem.tryDomesticate(player, target, stack);
            if (result != InteractionResult.PASS) {
                event.setCancellationResult(result);
                event.setCanceled(true);
            }
            return;
        }

        if (!(target instanceof Animal animal) || !AnimalContent.isManaged(animal)) {
            return;
        }
        AnimalStats stats = AnimalContent.getStats(animal);

        // Animal tools and treats
        if (stack.getItem() instanceof MilkerItem) {
            if (MilkerItem.startMilking(player, animal, event.getHand())) {
                event.setCancellationResult(InteractionResult.CONSUME);
                event.setCanceled(true);
            }
            return;
        }
        if (stack.getItem() instanceof BrushItem) {
            if (BrushItem.tryBrush(player, animal, stack, event.getHand())) {
                event.setCancellationResult(InteractionResult.SUCCESS);
                event.setCanceled(true);
            }
            return;
        }
        if (stack.getItem() instanceof AnimalMedicineItem) {
            if (AnimalMedicineItem.tryHeal(player, animal, stack)) {
                event.setCancellationResult(InteractionResult.SUCCESS);
                event.setCanceled(true);
            }
            return;
        }
        if (stack.getItem() instanceof MiraclePotionItem) {
            if (MiraclePotionItem.tryImpregnate(player, animal, stack)) {
                event.setCancellationResult(InteractionResult.SUCCESS);
                event.setCanceled(true);
            }
            return;
        }
        if (stack.getItem() instanceof AnimalTreatItem) {
            if (AnimalTreatItem.tryTreat(player, animal, stack)) {
                event.setCancellationResult(InteractionResult.SUCCESS);
                event.setCanceled(true);
            }
            return;
        }

        if (!stack.isEmpty() && stack.is(stats.species().foodTag())) {
            boolean fed = tryFeed(animal, player, stack);
            event.setCancellationResult(fed ? InteractionResult.SUCCESS : InteractionResult.PASS);
            event.setCanceled(true);
            return;
        }

        // Prevent alternate vanilla breeding foods from putting domesticated vanilla animals in love.
        if (!stack.isEmpty() && !AnimalSpecies.isHfEntity(animal) && animal.isFood(stack)) {
            event.setCancellationResult(InteractionResult.PASS);
            event.setCanceled(true);
            return;
        }

        // Ignore interactions targeting a poultry already carried on someone's head
        if (CarriedPoultry.isCarried(animal)) {
            return;
        }

        // Carry managed poultry on player's head (replaces Entity.startRiding, blocked by EntityTypes.PLAYER.noSave())
        if (stats.species().isPoultry()
                && !player.isShiftKeyDown()
                && !blocksChickenPickup(player)
                && !CarriedPoultry.isCarrying(player)) {
            if (player instanceof ServerPlayer serverPlayer) {
                CarriedPoultry.tryPickup(serverPlayer, animal);
            }
            event.setCancellationResult(InteractionResult.SUCCESS);
            event.setCanceled(true);
            return;
        }

        if (stack.isEmpty() && !player.isShiftKeyDown()) {
            boolean petted = tryPet(animal, player);
            if (petted) {
                event.setCancellationResult(InteractionResult.SUCCESS);
                event.setCanceled(true);
            }
        }
    }

    private static boolean blocksChickenPickup(Player player) {
        return blocksChickenPickupStack(player.getMainHandItem())
                || blocksChickenPickupStack(player.getOffhandItem());
    }

    private static boolean blocksChickenPickupStack(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        return stack.is(AnimalContent.CHICKEN_FEED.get())
                || stack.is(AnimalContent.MEDICINE.get())
                || stack.is(AnimalContent.RANCH_TAG.get())
                || stack.is(Items.NAME_TAG)
                || stack.getItem() instanceof AnimalTreatItem;
    }

    private static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND) {
            return;
        }
        Player player = event.getEntity();
        if (!CarriedPoultry.isCarrying(player)) {
            return;
        }
        Block block = player.level().getBlockState(event.getPos()).getBlock();
        if (isAnimalOrShippingBlock(block)) {
            return;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            Direction face = event.getFace() != null ? event.getFace() : Direction.UP;
            BlockPos target = event.getPos().relative(face);
            Vec3 dropPos = player.level().getBlockState(target).getCollisionShape(player.level(), target).isEmpty()
                    ? Vec3.atBottomCenterOf(target)
                    : null;
            boolean dismounted = CarriedPoultry.dismount(serverPlayer, dropPos, true);
            event.setCancellationResult(dismounted ? InteractionResult.SUCCESS : InteractionResult.PASS);
            event.setCanceled(true);
        } else {
            event.setCancellationResult(InteractionResult.SUCCESS);
            event.setCanceled(true);
        }
    }

    private static boolean isAnimalOrShippingBlock(Block block) {
        if (block instanceof TroughBlock
                || block instanceof FeederBlock
                || block instanceof NestBlock
                || block instanceof IncubatorBlock) {
            return true;
        }
        Identifier id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block);
        return id != null && id.getNamespace().equals(harvestfestival.core.HfCore.MOD_ID)
                && (id.getPath().equals("shipping_box") || id.getPath().equals("basket"));
    }

    private static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        Player player = event.getEntity();
        MilkerItem.clearTarget(player.getUUID());
        if (player instanceof ServerPlayer serverPlayer) {
            CarriedPoultry.dismount(serverPlayer, null, false);
        }
    }

    private static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer serverPlayer) {
            CarriedPoultry.dismount(serverPlayer, null, false);
        }
    }

    private static void onLivingDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer serverPlayer) {
            CarriedPoultry.dismount(serverPlayer, null, false);
        }
    }

    private static void onEntityJoinLevel(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide() && event.getEntity() instanceof Animal animal) {
            AnimalAiHelper.attachGoalsIfNeeded(animal);
            if (AnimalContent.isManaged(animal)
                    && AnimalContent.getStats(animal).species().isPoultry()
                    && !CarriedPoultry.isCarried(animal)
                    && (animal.isNoGravity() || animal.isInvulnerable())) {
                animal.setNoGravity(false);
                animal.setInvulnerable(false);
                animal.noPhysics = false;
            }
        }
    }

    private static void onEntityTick(EntityTickEvent.Post event) {
        if (event.getEntity().level().isClientSide()) {
            return;
        }
        if (event.getEntity() instanceof Animal animal
                && !AnimalSpecies.isHfEntity(animal)
                && AnimalContent.isManaged(animal)) {
            if (animal.isInLove()) {
                animal.resetLove();
            }
            if (animal instanceof Chicken chicken) {
                chicken.eggTime = Integer.MAX_VALUE;
            }
        }
    }

    /** Attempts manual feeding of a managed animal; returns true if the item was consumed. */
    public static boolean tryFeed(Animal animal, Player player, ItemStack stack) {
        if (animal == null || stack == null || stack.isEmpty()) {
            return false;
        }
        AnimalStats stats = AnimalContent.getStats(animal);
        if (!stats.domesticated() || !stack.is(stats.species().foodTag()) || stats.hasEaten()) {
            return false;
        }
        if (!animal.level().isClientSide()) {
            AnimalStats.ActionOutcome outcome = stats.feed();
            if (!outcome.changed()) {
                return false;
            }
            AnimalContent.setStats(animal, outcome.stats());
            AnimalNetwork.syncToTracking(animal, outcome.stats());
            AnimalNetwork.broadcastHappiness(animal, outcome.happinessDelta());
            if (player != null) {
                stack.consume(1, player);
            } else {
                stack.shrink(1);
            }
        }
        return true;
    }

    /** Attempts empty-hand petting of a managed animal; returns true if the animal received love today. */
    public static boolean tryPet(Animal animal, Player player) {
        if (animal == null) {
            return false;
        }
        AnimalStats stats = AnimalContent.getStats(animal);
        if (!stats.domesticated() || stats.beenLoved()) {
            return false;
        }
        if (!animal.level().isClientSide()) {
            AnimalStats.ActionOutcome outcome = stats.pet();
            if (!outcome.changed()) {
                return false;
            }
            AnimalContent.setStats(animal, outcome.stats());
            AnimalNetwork.syncToTracking(animal, outcome.stats());
            AnimalNetwork.broadcastHappiness(animal, outcome.happinessDelta());
            learnCareNotes(player, stats.species());
            SoundEvent ambient = ambientSoundFor(stats.species());
            if (ambient != null) {
                animal.level().playSound(null, animal.blockPosition(), ambient, SoundSource.NEUTRAL, 2.0F, 1.0F);
            }
        }
        return true;
    }

    private static SoundEvent ambientSoundFor(AnimalSpecies species) {
        return switch (species) {
            case COW -> SoundEvents.COW_SOUNDS.get(
                    net.minecraft.world.entity.animal.cow.CowSoundVariants.SoundSet.CLASSIC).ambientSound().value();
            case SHEEP -> SoundEvents.SHEEP_AMBIENT;
            case CHICKEN -> SoundEvents.CHICKEN_SOUNDS.get(
                    net.minecraft.world.entity.animal.chicken.ChickenSoundVariants.SoundSet.CLASSIC)
                    .adultSounds().ambientSound().value();
        };
    }

    private static void onEntityAttackedByPlayer(AttackEntityEvent event) {
        Entity target = event.getTarget();
        if (target.level().isClientSide() || !(target instanceof Animal animal) || !AnimalContent.isManaged(animal)) {
            return;
        }
        AnimalStats stats = AnimalContent.getStats(animal);
        AnimalStats.ActionOutcome outcome = stats.hurt();
        if (outcome.changed()) {
            AnimalContent.setStats(animal, outcome.stats());
            AnimalNetwork.syncToTracking(animal, outcome.stats());
            AnimalNetwork.broadcastHappiness(animal, outcome.happinessDelta());
        }
    }

    private static void onIncomingDamage(LivingIncomingDamageEvent event) {
        Entity target = event.getEntity();
        if (target.level().isClientSide() || !(target instanceof Animal animal) || !AnimalContent.isManaged(animal)) {
            return;
        }
        AnimalStats stats = AnimalContent.getStats(animal);
        if (stats.hasDied() || event.getSource().is(DamageTypes.STARVE)) {
            return;
        }
        animal.addEffect(new MobEffectInstance(MobEffects.REGENERATION, HURT_REGENERATION_TICKS, 0, true, false));
    }

    private static void onStartTracking(PlayerEvent.StartTracking event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (event.getTarget() instanceof Animal animal && AnimalContent.isManaged(animal)) {
            AnimalNetwork.syncToPlayer(player, animal, AnimalContent.getStats(animal));
        } else if (event.getTarget() instanceof ServerPlayer tracked) {
            CarriedPoultry.syncToViewer(player, tracked);
        }
    }
}
