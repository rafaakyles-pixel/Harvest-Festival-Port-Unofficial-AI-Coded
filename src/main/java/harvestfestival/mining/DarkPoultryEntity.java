package harvestfestival.mining;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.chicken.ChickenSoundVariant;
import net.minecraft.world.entity.animal.chicken.ChickenSoundVariants;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Shared slow-fall, wing-flap animation, and chicken sounds for DarkChick and DarkChicken. */
public abstract class DarkPoultryEntity extends DarkMobEntity {
    public float flap;
    public float flapSpeed;
    public float oFlapSpeed;
    public float oFlap;
    public float flapping = 1.0F;

    protected DarkPoultryEntity(EntityType<? extends DarkPoultryEntity> type, Level level) {
        super(type, level);
    }

    /** Pure slow-fall damping matching {@code EntityDarkChicken:99-101} and {@code EntityDarkChick:95-97}. */
    public static Vec3 applySlowFall(boolean onGround, Vec3 velocity) {
        if (!onGround && velocity.y < 0.0D) {
            return velocity.multiply(1.0D, 0.6D, 1.0D);
        }
        return velocity;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        this.oFlap = this.flap;
        this.oFlapSpeed = this.flapSpeed;
        this.flapSpeed = Mth.clamp(this.flapSpeed + (this.onGround() ? -1.0F : 4.0F) * 0.3F, 0.0F, 1.0F);
        if (!this.onGround() && this.flapping < 1.0F) {
            this.flapping = 1.0F;
        }
        this.flapping *= 0.9F;
        Vec3 movement = this.getDeltaMovement();
        Vec3 damped = applySlowFall(this.onGround(), movement);
        if (damped != movement) {
            this.setDeltaMovement(damped);
        }
        this.flap += this.flapping * 2.0F;
    }

    @Override
    public boolean causeFallDamage(double fallDistance, float damageModifier, DamageSource damageSource) {
        return false;
    }

    private static ChickenSoundVariant.ChickenSoundSet soundSet() {
        return SoundEvents.CHICKEN_SOUNDS.get(ChickenSoundVariants.SoundSet.CLASSIC).adultSounds();
    }

    protected float stepSoundPitch() {
        return 1.0F;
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
        this.playSound(stepSoundEvent(), 0.15F, this.stepSoundPitch());
    }
}
