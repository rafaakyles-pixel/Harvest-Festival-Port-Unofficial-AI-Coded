package harvestfestival.mining;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.cow.CowSoundVariant;
import net.minecraft.world.entity.animal.cow.CowSoundVariants;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/** Ported from {@code EntityDarkCow} (hitbox aligned to 0.9x1.4 to navigate mine corridors). */
public class DarkCowEntity extends DarkMobEntity {
    public static final double MELEE_SPEED = 1.05D;

    public DarkCowEntity(EntityType<? extends DarkCowEntity> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 30.0D)
                .add(Attributes.ATTACK_DAMAGE, 5.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.20D);
    }

    @Override
    public DarkMobType darkMobType() {
        return DarkMobType.COW;
    }

    @Override
    protected double meleeSpeedModifier() {
        return MELEE_SPEED;
    }

    private static CowSoundVariant soundSet() {
        return SoundEvents.COW_SOUNDS.get(CowSoundVariants.SoundSet.CLASSIC);
    }

    SoundEvent stepSoundEvent() {
        return soundSet().stepSound().value();
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return soundSet().ambientSound().value();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return soundSet().hurtSound().value();
    }

    @Override
    protected SoundEvent getDeathSound() {
        return soundSet().deathSound().value();
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        this.playSound(stepSoundEvent(), 0.15F, 1.0F);
    }

    @Override
    protected float getSoundVolume() {
        return 0.4F;
    }

    @Override
    public @Nullable ItemStack getPickResult() {
        return new ItemStack(MiningContent.DARK_COW_SPAWNER.get());
    }
}
