package harvestfestival.animals;

import harvestfestival.core.BasketContract;
import harvestfestival.core.HfTags;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowParentGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.PathType;

/** Harvest Festival sheep entity with sizeable wool shearing driven by AnimalStats. */
public class HfSheepEntity extends Sheep {
    private static final EntityDimensions ADULT_DIMENSIONS =
            EntityDimensions.scalable(0.9F, 1.0F).withEyeHeight(1.0F * 0.65F);
    private static final EntityDimensions BABY_DIMENSIONS =
            EntityDimensions.scalable(0.45F, 0.5F).withEyeHeight(0.5F * 0.65F);

    public HfSheepEntity(EntityType<? extends HfSheepEntity> type, Level level) {
        super(type, level);
        this.setPathfindingMalus(PathType.WATER, 0.0F);
        if (!AnimalContent.isManaged(this)) {
            AnimalContent.setStats(this, AnimalStats.createDefault(AnimalSpecies.SHEEP, null));
        }
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Sheep.createAttributes().add(Attributes.MAX_HEALTH, 60.0D);
    }

    @Override
    protected void registerGoals() {
        // Initialize vanilla Sheep's private eatBlockGoal (read by customServerAiStep), then replace goals with HF's.
        super.registerGoals();
        this.goalSelector.removeAllGoals(goal -> true);
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new PanicGoal(this, 2.0D));
        this.goalSelector.addGoal(2, new TemptGoal(this, 1.25D, stack -> stack.is(HfTags.ANIMAL_FOOD_GRASS), false));
        this.goalSelector.addGoal(3, new FollowParentGoal(this, 1.25D));
        this.goalSelector.addGoal(4, new AnimalEatGoal(this));
        this.goalSelector.addGoal(5, new AnimalFindShelterOrSunGoal(this));
        this.goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 1.0D));
        this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 6.0F));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
    }

    @Override
    public boolean isFood(ItemStack stack) {
        return false;
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        return InteractionResult.PASS;
    }

    @Override
    public boolean isShearable(@Nullable Player player, ItemStack item, Level level, BlockPos pos) {
        AnimalStats stats = AnimalContent.getStats(this);
        return !this.isBaby() && !this.isSheared() && stats.canProduce();
    }

    @Override
    public List<ItemStack> onSheared(@Nullable Player player, ItemStack item, Level level, BlockPos pos) {
        if (this.isBaby() || this.isSheared()) {
            return List.of();
        }
        AnimalStats stats = AnimalContent.getStats(this);
        if (!stats.canProduce()) {
            return List.of();
        }
        ItemStack wool = SizeableProductItem.createStack(
                AnimalContent.WOOL.get(), stats.rollProductSize(this.random), stats.productsPerDay());
        if (!level.isClientSide()) {
            this.setSheared(true);
            AnimalStats updated = stats.recordProduced(stats.productsPerDay());
            AnimalContent.setStats(this, updated);
            AnimalNetwork.syncToTracking(this, updated);
            AnimalNetwork.broadcastHappiness(this, AnimalSpecies.SHEEP.relationshipBonus(AnimalAction.CLAIM_PRODUCT));
            level.playSound(null, this, SoundEvents.SHEEP_SHEAR, SoundSource.PLAYERS, 1.0F, 1.0F);
            if (player != null) {
                ItemStack leftover = BasketContract.tryAutoStore(player, wool);
                return leftover.isEmpty() ? List.of() : List.of(leftover);
            }
        }
        return List.of(wool);
    }

    @Override
    @Nullable
    public ItemStack getPickResult() {
        return new ItemStack(AnimalContent.SHEEP_SPAWNER.get());
    }

    @Override
    @Nullable
    public HfSheepEntity getBreedOffspring(ServerLevel level, AgeableMob partner) {
        return new HfSheepEntity(AnimalContent.SHEEP.get(), level);
    }

    @Override
    public EntityDimensions getDefaultDimensions(Pose pose) {
        return this.isBaby() ? BABY_DIMENSIONS : ADULT_DIMENSIONS;
    }
}
