package harvestfestival.animals;

import harvestfestival.core.HfTags;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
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
import net.minecraft.world.entity.animal.cow.AbstractCow;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.PathType;

/** Harvest Festival cow entity extending AbstractCow to avoid dynamic vanilla variant lookups. */
public class HfCowEntity extends AbstractCow {
    static final EntityDimensions ADULT_DIMENSIONS =
            EntityDimensions.scalable(0.9F, 1.4F).withEyeHeight(1.4F * 0.65F);
    static final EntityDimensions BABY_DIMENSIONS =
            EntityDimensions.scalable(0.45F, 0.7F).withEyeHeight(0.7F * 0.65F);

    public HfCowEntity(EntityType<? extends HfCowEntity> type, Level level) {
        super(type, level);
        this.setPathfindingMalus(PathType.WATER, 0.0F);
        if (!AnimalContent.isManaged(this)) {
            AnimalContent.setStats(this, AnimalStats.createDefault(AnimalSpecies.COW, null));
        }
    }

    public static AttributeSupplier.Builder createAttributes() {
        return AbstractCow.createAttributes().add(Attributes.MAX_HEALTH, 50.0D);
    }

    @Override
    protected void registerGoals() {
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
    @Nullable
    public ItemStack getPickResult() {
        return new ItemStack(AnimalContent.COW_SPAWNER.get());
    }

    @Override
    @Nullable
    public HfCowEntity getBreedOffspring(ServerLevel level, AgeableMob partner) {
        return new HfCowEntity(AnimalContent.COW.get(), level);
    }

    @Override
    public EntityDimensions getDefaultDimensions(Pose pose) {
        return this.isBaby() ? BABY_DIMENSIONS : ADULT_DIMENSIONS;
    }
}
